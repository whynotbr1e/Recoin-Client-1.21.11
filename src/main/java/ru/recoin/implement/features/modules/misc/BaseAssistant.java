package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import org.joml.Vector3f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.entity.PickaxeDurabilityGuard;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.events.block.BlockBreakingEvent;
import ru.recoin.implement.events.block.BlockUpdateEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.screens.menu.BaseAssistantScreen;

import java.util.*;

public final class BaseAssistant extends Module {
    public static final int MAX_MARKS = 8192;
    private final TextSetting blockIds = new TextSetting("Выбранные блоки", "Block IDs")
            .setText("minecraft:chest,minecraft:trapped_chest,minecraft:barrel,minecraft:ender_chest,minecraft:shulker_box,minecraft:hopper,minecraft:crafting_table,minecraft:beacon")
            .hidden();
    private final ButtonSetting blocks = new ButtonSetting("Блоки", "Выбор блоков BlockESP без команд в чате")
            .setButtonName("Выбрать блоки").setRunnable(() -> mc.setScreen(new BaseAssistantScreen(this)));
    public final MultiSelectSetting signs = new MultiSelectSetting("Подозрительные блоки", "Ориентация — признак, а не доказательство базы")
            .value("Сланец боком", "Базальт боком").selected("Сланец боком", "Базальт боком");
    public final ValueSetting radius = new ValueSetting("Радиус блоков", "Сканируются только уже загруженные чанки")
            .setValue(96).range(16, 256).step(16);
    public final BooleanSetting protectPickaxe = new BooleanSetting("Беречь кирку", "Запрет добычи при низкой прочности")
            .setValue(true);
    public final ValueSetting durability = new ValueSetting("Остаток прочности %", "Остановить добычу на этом проценте")
            .setValue(3).range(1, 10).step(1).visible(protectPickaxe::isValue);

    private final Set<Block> selected = new HashSet<>();
    private final Map<BlockPos, BlockState> marks = new LinkedHashMap<>();
    private final Deque<SectionTask> scan = new ArrayDeque<>();
    private String loadedIds;
    private String loadedSigns;
    private ClientWorld world;
    private int centerX = Integer.MIN_VALUE, centerZ, lastRadius;
    private long nextScan, nextPrune;

    public BaseAssistant() {
        super("BaseAssistant", "Base Assistant", ModuleCategory.MISC);
        setup(blocks, signs, radius, protectPickaxe, durability, blockIds);
    }

    public static BaseAssistant getInstance() { return Instance.get(BaseAssistant.class); }

    public boolean isBlockSelected(Block block) { syncSelection(); return selected.contains(block); }
    public int selectedCount() { syncSelection(); return selected.size(); }
    public int markedCount() { return marks.size(); }

    public void toggleBlock(Block block) {
        syncSelection();
        if (!selected.remove(block)) selected.add(block);
        blockIds.setText(selected.stream().map(Registries.BLOCK::getId).map(Object::toString).sorted()
                .collect(java.util.stream.Collectors.joining(",")));
        loadedIds = null;
        syncSelection();
        Main.getInstance().getFileController().requestSave();
    }

    private void syncSelection() {
        String ids = blockIds.getText();
        String stateSigns = String.join(",", signs.getSelected());
        if (Objects.equals(ids, loadedIds) && Objects.equals(stateSigns, loadedSigns)) return;
        loadedIds = ids;
        loadedSigns = stateSigns;
        selected.clear();
        if (ids != null) for (String value : ids.split(",")) {
            Identifier id = Identifier.tryParse(value.strip());
            if (id != null && Registries.BLOCK.containsId(id)) {
                Block block = Registries.BLOCK.get(id);
                if (block != Blocks.AIR && block != Blocks.CAVE_AIR && block != Blocks.VOID_AIR) selected.add(block);
            }
        }
        marks.clear();
        scan.clear();
        centerX = Integer.MIN_VALUE;
        nextScan = 0;
    }

    private boolean matches(BlockState state) {
        if (selected.contains(state.getBlock())) return true;
        if (!state.contains(PillarBlock.AXIS) || state.get(PillarBlock.AXIS) == Direction.Axis.Y) return false;
        return state.isOf(Blocks.DEEPSLATE) && signs.isSelected("Сланец боком")
                || state.isOf(Blocks.BASALT) && signs.isSelected("Базальт боком");
    }

    public boolean shouldProtectPickaxe() {
        if (!isState() || !protectPickaxe.isValue() || mc.player == null || mc.player.isCreative()) return false;
        ItemStack stack = mc.player.getMainHandStack();
        return stack.isIn(ItemTags.PICKAXES) && stack.isDamageable()
                && PickaxeDurabilityGuard.shouldStop(stack.getMaxDamage(), stack.getDamage(), durability.getValue());
    }

    @EventHandler(Priority.HIGHEST)
    public void onBreaking(BlockBreakingEvent event) {
        if (shouldProtectPickaxe()) event.cancel();
    }

    @EventHandler(Priority.HIGHEST)
    public void onPacket(PacketEvent event) {
        if (event.isSend() && event.getPacket() instanceof PlayerActionC2SPacket action && shouldProtectPickaxe()
                && (action.getAction() == PlayerActionC2SPacket.Action.START_DESTROY_BLOCK
                || action.getAction() == PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK)) event.cancel();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (world != mc.world) { clearWorldState(); world = mc.world; }
        if (mc.world == null || mc.player == null) return;
        if (shouldProtectPickaxe() && mc.interactionManager != null && mc.interactionManager.isBreakingBlock()) {
            mc.interactionManager.cancelBlockBreaking();
        }
        syncSelection();
        long now = System.currentTimeMillis();
        int cx = mc.player.getBlockX() >> 4, cz = mc.player.getBlockZ() >> 4, range = radius.getInt();
        if (cx != centerX || cz != centerZ || range != lastRadius || scan.isEmpty() && now >= nextScan) {
            queueScan(cx, cz, range);
            nextScan = now + 1500;
        }
        if (now >= nextPrune) {
            marks.entrySet().removeIf(entry -> !inRange(entry.getKey())
                    || world.getChunkManager().getWorldChunk(entry.getKey().getX() >> 4, entry.getKey().getZ() >> 4) == null
                    || !matches(world.getBlockState(entry.getKey())));
            nextPrune = now + 250;
        }
        int matchingSections = 0;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int checked = 0; checked < 64 && matchingSections < 8 && !scan.isEmpty(); checked++) {
            SectionTask task = scan.removeFirst();
            var chunk = world.getChunkManager().getWorldChunk(task.x, task.z);
            if (chunk == null || task.index >= chunk.getSectionArray().length) continue;
            ChunkSection section = chunk.getSectionArray()[task.index];
            if (section.isEmpty() || !section.hasAny(this::matches)) continue;
            matchingSections++;
            int baseY = world.getBottomY() + task.index * 16;
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                BlockState state = section.getBlockState(x, y, z);
                if (!matches(state)) continue;
                pos.set((task.x << 4) + x, baseY + y, (task.z << 4) + z);
                if (inRange(pos) && (marks.size() < MAX_MARKS || marks.containsKey(pos))) marks.put(pos.toImmutable(), state);
            }
        }
    }

    private void queueScan(int cx, int cz, int range) {
        scan.clear();
        centerX = cx; centerZ = cz; lastRadius = range;
        List<SectionTask> tasks = new ArrayList<>();
        int chunks = (range + 15) / 16;
        for (int x = cx - chunks; x <= cx + chunks; x++) for (int z = cz - chunks; z <= cz + chunks; z++) {
            var chunk = world.getChunkManager().getWorldChunk(x, z);
            if (chunk == null) continue;
            for (int index = 0; index < chunk.getSectionArray().length; index++) tasks.add(new SectionTask(x, z, index));
        }
        tasks.sort(Comparator.comparingInt(task -> (task.x - cx) * (task.x - cx) + (task.z - cz) * (task.z - cz)));
        scan.addAll(tasks);
    }

    private boolean inRange(BlockPos pos) {
        double dx = pos.getX() + 0.5 - mc.player.getX(), dz = pos.getZ() + 0.5 - mc.player.getZ();
        return dx * dx + dz * dz <= radius.getValue() * radius.getValue();
    }

    @EventHandler
    public void onBlockUpdate(BlockUpdateEvent event) {
        if (mc.player == null || world == null || world != mc.world) return;
        if (event.type() == BlockUpdateEvent.Type.UNLOAD || !inRange(event.pos()) || !matches(event.state())) marks.remove(event.pos());
        else if (marks.size() < MAX_MARKS || marks.containsKey(event.pos())) marks.put(event.pos().toImmutable(), event.state());
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || world != mc.world) return;
        var frustum = Render3DUtil.getWorldFrustum();
        for (var entry : marks.entrySet()) {
            Box box = new Box(entry.getKey());
            if (frustum == null || frustum.isVisible(box)) Render3DUtil.drawBox(box,
                    selected.contains(entry.getValue().getBlock()) ? 0xFF65E5FF : 0xFFFFAE48, 1.5F, true, false, false);
        }
        var camera = mc.gameRenderer.getCamera();
        Vector3f forward = camera.getRotation().transform(new Vector3f(0, 0, -1));
        Vec3d start = camera.getCameraPos().add(forward.x * 0.15, forward.y * 0.15, forward.z * 0.15);
        float delta = mc.getRenderTickCounter().getTickProgress(false);
        // No entity-type, visibility, friendship or living-entity filter: dropped items are included.
        for (Entity entity : world.getEntities()) {
            if (entity == mc.player || entity == mc.getCameraEntity() || entity.isRemoved()) continue;
            Vec3d end = new Vec3d(MathHelper.lerp(delta, entity.lastRenderX, entity.getX()),
                    MathHelper.lerp(delta, entity.lastRenderY, entity.getY()) + entity.getHeight() * 0.5,
                    MathHelper.lerp(delta, entity.lastRenderZ, entity.getZ()));
            Render3DUtil.drawLine(start, end, entity instanceof ItemEntity ? 0xFFFFC56B : 0xFF8BE9FD, 1.0F, false);
        }
    }

    @Override
    public void clearWorldState() {
        world = null; marks.clear(); scan.clear(); centerX = Integer.MIN_VALUE; nextScan = nextPrune = 0;
    }

    @Override
    public void deactivate() { clearWorldState(); super.deactivate(); }

    private record SectionTask(int x, int z, int index) {}
}
