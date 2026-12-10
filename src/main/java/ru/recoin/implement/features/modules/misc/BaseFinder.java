package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.mining.*;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.screens.menu.BaseFinderScreen;

import java.util.*;

public final class BaseFinder extends Module {
    public final BooleanSetting flightEnabled = new BooleanSetting("Полёт", "Полёт при наличии разрешения сервера").setValue(true);
    public final ValueSetting flightSpeed = new ValueSetting("Скорость полёта", "Скорость движения").setValue(1).range(0.5F, 4).step(0.05F).visible(flightEnabled::isValue);
    public final ValueSetting scanSpeed = new ValueSetting("Скорость скана", "Секций за тик").setValue(4).range(1, 32).step(1);
    public final BooleanSetting hudEnabled = new BooleanSetting("HUD", "Статистика поиска").setValue(false);
    public final BooleanSetting espEnabled = new BooleanSetting("ЕСП", "Подсветка находок").setValue(true);
    public final BooleanSetting tracersEnabled = new BooleanSetting("Трейсеры", "Линии к найденным базам").setValue(false);
    public final BooleanSetting debug = new BooleanSetting("Дебаг", "Сообщения о сканировании").setValue(true);
    private final TextSetting targetIds = new TextSetting("Цели поиска", "Идентификаторы целей")
            .setText(String.join(",", BaseFinderTarget.defaultTargetIds())).hidden();
    private final TextSetting heightRanges = new TextSetting("Диапазоны высот", "Высоты для каждой цели").setText("").hidden();
    private final ButtonSetting menu = new ButtonSetting("Меню", "Цели поиска и сохранённые базы")
            .setButtonName("Открыть").setRunnable(() -> mc.setScreen(new BaseFinderScreen(this)));
    private final Map<Block, BaseFinderTarget> blockTargets = new HashMap<>();
    private final Map<Block, BaseFinderTarget> blockEntityTargets = new HashMap<>();
    private final Map<String, int[]> ranges = new HashMap<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private final Set<Long> scanned = new HashSet<>();
    private final Set<Long> queued = new HashSet<>();
    private final Set<UUID> seenEntities = new HashSet<>();
    private final Deque<SectionScan> sections = new ArrayDeque<>();
    private final List<BlockPos> pendingBasalt = new ArrayList<>();
    private final List<BlockPos> confirmedBasalt = new ArrayList<>();
    private ClientWorld world;
    private String context = "";
    private String fingerprint = "";
    private BaseFinderTarget oddBasalt;
    private long lastChunkScan;
    private long lastCacheRefresh;
    private int lastChunkX = Integer.MIN_VALUE;
    private int lastChunkZ = Integer.MIN_VALUE;
    private long sectionsScanned;
    private boolean flightOwned;
    private boolean previousFlying;
    private float previousFlightSpeed;
    private boolean missingFlightNotice;
    private List<BaseFinderBaseStore.Base> renderBases = List.of();
    private long lastRenderRefresh;

    public BaseFinder() {
        super("BaseFinder", "Base Finder", ModuleCategory.MISC);
        setup(menu, flightEnabled, flightSpeed, scanSpeed, hudEnabled, espEnabled, tracersEnabled, debug, targetIds, heightRanges);
    }

    @Override
    public void activate() {
        clearScanState();
        syncTargets();
    }

    @Override
    public void deactivate() {
        restoreFlight();
        clearScanState();
        BaseFinderBaseStore.flush();
        BaseFinderChunkStore.flush();
    }

    private void clearScanState() {
        scanned.clear();
        queued.clear();
        sections.clear();
        seenEntities.clear();
        pendingBasalt.clear();
        confirmedBasalt.clear();
        sectionsScanned = 0;
        lastChunkScan = lastCacheRefresh = 0;
        lastChunkX = lastChunkZ = Integer.MIN_VALUE;
        world = null;
        context = "";
        missingFlightNotice = false;
        renderBases = List.of();
        lastRenderRefresh = 0;
    }

    public void syncTargets() {
        String next = targetIds.getText() + "|" + heightRanges.getText();
        if (next.equals(fingerprint)) return;
        fingerprint = next;
        selected.clear();
        blockTargets.clear();
        blockEntityTargets.clear();
        ranges.clear();
        oddBasalt = null;
        for (String id : targetIds.getText().split(",")) {
            BaseFinderTarget target = BaseFinderTarget.byId(id.trim());
            if (target == null) continue;
            selected.add(target.id());
            if (target.special() == BaseFinderTarget.Special.ODD_BASALT) oddBasalt = target;
            else for (Block block : target.blocks()) {
                (target.isBlockEntityTarget() ? blockEntityTargets : blockTargets).put(block, target);
            }
        }
        for (String entry : heightRanges.getText().split(";")) {
            String[] parts = entry.split(":");
            if (parts.length < 3) continue;
            try {
                String id = String.join(":", Arrays.copyOf(parts, parts.length - 2));
                int min = Integer.parseInt(parts[parts.length - 2]);
                int max = Integer.parseInt(parts[parts.length - 1]);
                ranges.put(id, new int[]{Math.min(min, max), Math.max(min, max)});
            } catch (NumberFormatException ignored) { }
        }
        scanned.clear(); queued.clear(); sections.clear(); seenEntities.clear();
        lastChunkScan = 0;
    }

    public boolean isTargetSelected(String id) { syncTargets(); return selected.contains(id); }
    public int selectedTargetCount() { syncTargets(); return selected.size(); }
    public void toggleTarget(BaseFinderTarget target) {
        syncTargets();
        if (!selected.remove(target.id())) selected.add(target.id());
        targetIds.setText(String.join(",", selected));
        syncTargets();
    }
    public void restoreDefaultTargets() {
        targetIds.setText(String.join(",", BaseFinderTarget.defaultTargetIds()));
        syncTargets();
    }
    public int[] heightRangeForTarget(BaseFinderTarget target) {
        syncTargets();
        return ranges.getOrDefault(target.id(), new int[]{-64, 320}).clone();
    }
    public void setHeightRange(BaseFinderTarget target, int first, int second) {
        syncTargets();
        first = Math.max(-64, Math.min(320, first));
        second = Math.max(-64, Math.min(320, second));
        ranges.put(target.id(), new int[]{Math.min(first, second), Math.max(first, second)});
        saveRanges();
    }
    public void clearHeightRange(BaseFinderTarget target) { syncTargets(); ranges.remove(target.id()); saveRanges(); }
    private void saveRanges() {
        List<String> entries = new ArrayList<>();
        ranges.forEach((id, range) -> entries.add(id + ":" + range[0] + ":" + range[1]));
        heightRanges.setText(String.join(";", entries));
        syncTargets();
    }
    public String serverKey() {
        String address = mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null
                ? mc.getNetworkHandler().getServerInfo().address : "singleplayer";
        int anarchy = ServerUtil.getAnarchy();
        return address + (anarchy > 0 ? "/an" + anarchy : "");
    }
    public long scannedSectionCount() { return sectionsScanned; }
    public int pendingSectionCount() { return sections.size(); }
    public int visitedChunkCount() { return BaseFinderChunkStore.visitedCount(serverKey()); }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) {
            if (world != null) { BaseFinderBaseStore.flush(); BaseFinderChunkStore.flush(); }
            restoreFlight(); clearScanState(); return;
        }
        String currentContext = serverKey() + "/" + mc.world.getRegistryKey().getValue();
        if (world != mc.world || !context.equals(currentContext)) {
            restoreFlight();
            clearScanState();
            world = mc.world;
            context = currentContext;
        }
        syncTargets();
        int cx = mc.player.getBlockX() >> 4;
        int cz = mc.player.getBlockZ() >> 4;
        int viewRadius = Math.min(8, Math.max(1, mc.options.getViewDistance().getValue()));
        for (int x = -viewRadius; x <= viewRadius; x++) for (int z = -viewRadius; z <= viewRadius; z++) {
            if (mc.world.getChunkManager().getWorldChunk(cx + x, cz + z) != null) {
                BaseFinderChunkStore.markVisited(serverKey(), net.minecraft.util.math.ChunkPos.toLong(cx + x, cz + z));
            }
        }
        long now = System.currentTimeMillis();
        if (cx != lastChunkX || cz != lastChunkZ || now - lastCacheRefresh > 12000) {
            scanned.removeIf(key -> Math.max(Math.abs(net.minecraft.util.math.ChunkPos.getPackedX(key) - cx),
                    Math.abs(net.minecraft.util.math.ChunkPos.getPackedZ(key) - cz)) > 12);
            queued.removeIf(key -> Math.max(Math.abs(net.minecraft.util.math.ChunkPos.getPackedX(key) - cx),
                    Math.abs(net.minecraft.util.math.ChunkPos.getPackedZ(key) - cz)) > 12);
            if (now - lastCacheRefresh > 12000) {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    long key = net.minecraft.util.math.ChunkPos.toLong(cx + x, cz + z);
                    scanned.remove(key); queued.remove(key);
                }
                lastCacheRefresh = now;
            }
            lastChunkX = cx; lastChunkZ = cz;
        }
        if (!selected.isEmpty() && now - lastChunkScan >= 400) {
            lastChunkScan = now;
            int radius = Math.max(viewRadius, 4);
            for (int x = cx - radius; x <= cx + radius; x++) for (int z = cz - radius; z <= cz + radius; z++) {
                WorldChunk chunk = mc.world.getChunkManager().getWorldChunk(x, z);
                if (chunk == null) continue;
                long key = net.minecraft.util.math.ChunkPos.toLong(x, z);
                if (scanned.add(key)) for (var entry : chunk.getBlockEntities().entrySet()) {
                    BaseFinderTarget target = blockEntityTargets.get(mc.world.getBlockState(entry.getKey()).getBlock());
                    if (target != null) record(target, entry.getKey());
                }
                if (Math.max(Math.abs(x - cx), Math.abs(z - cz)) <= 4 && queued.add(key)) queueSections(chunk);
            }
            scanEntities(viewRadius);
        }
        scanSections();
        updateFlight();
        BaseFinderBaseStore.saveIfDue();
        BaseFinderChunkStore.saveIfDue();
    }

    private void queueSections(WorldChunk chunk) {
        ChunkSection[] array = chunk.getSectionArray();
        for (int i = 0; i < array.length; i++) {
            ChunkSection section = array[i];
            if (!section.isEmpty() && section.hasAny(state -> blockTargets.containsKey(state.getBlock())
                    || oddBasalt != null && state.isOf(Blocks.BASALT))) sections.addLast(new SectionScan(chunk, i));
        }
    }

    private void scanSections() {
        int limit = scanSpeed.getInt();
        if (sections.size() > 48) limit = Math.min(limit * 8, limit + sections.size() / 8);
        for (int n = 0; n < limit && !sections.isEmpty(); n++) {
            SectionScan task = sections.removeFirst();
            WorldChunk chunk = task.chunk();
            if (mc.world.getChunkManager().getWorldChunk(chunk.getPos().x, chunk.getPos().z) != chunk) continue;
            ChunkSection section = chunk.getSectionArray()[task.index()];
            int baseY = mc.world.getBottomY() + task.index() * 16;
            int baseX = chunk.getPos().getStartX(), baseZ = chunk.getPos().getStartZ();
            for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                BlockState state = section.getBlockState(x, y, z);
                BaseFinderTarget target = blockTargets.get(state.getBlock());
                if (target != null) record(target, new BlockPos(baseX + x, baseY + y, baseZ + z));
                if (oddBasalt != null && state.isOf(Blocks.BASALT)) {
                    BlockPos pos = new BlockPos(baseX + x, baseY + y, baseZ + z);
                    if (isOddBasalt(pos, state)) recordBasaltCluster(pos);
                }
            }
            sectionsScanned++;
        }
    }

    private void scanEntities(int radius) {
        double distance = (radius + 1) * 16.0;
        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || entity.squaredDistanceTo(mc.player) > distance * distance) continue;
            BaseFinderTarget target = BaseFinderTarget.forEntityType(entity.getType());
            BaseFinderTarget charged = BaseFinderTarget.forSpecial(BaseFinderTarget.Special.CHARGED_CREEPER);
            if (selected.contains(charged.id()) && charged.matchesEntity(entity)) target = charged;
            if (target != null && selected.contains(target.id()) && seenEntities.add(entity.getUuid())) record(target, entity.getBlockPos());
        }
        if (seenEntities.size() > 20000) seenEntities.clear();
    }

    private void record(BaseFinderTarget target, BlockPos pos) {
        int[] range = ranges.getOrDefault(target.id(), new int[]{-64, 320});
        if (pos.getY() < range[0] || pos.getY() > range[1]) return;
        int before = BaseFinderBaseStore.size();
        var base = BaseFinderBaseStore.recordBlock(target, pos, mc.world.getRegistryKey().getValue().toString(), serverKey(), MiningServerContext.accountName());
        if (BaseFinderBaseStore.size() > before) MiningServerContext.message("§a[BaseFinder] Найдена база: §f"
                + base.center().toShortString() + " §7(" + target.displayName() + ")");
    }

    private boolean isOddBasalt(BlockPos pos, BlockState state) {
        var axis = state.get(PillarBlock.AXIS);
        int different = 0;
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && y == 0 && z == 0) continue;
            BlockPos neighbor = pos.add(x, y, z);
            if (!mc.world.isChunkLoaded(neighbor)) continue;
            BlockState other = mc.world.getBlockState(neighbor);
            if (other.isOf(Blocks.BASALT)) {
                if (other.get(PillarBlock.AXIS) == axis) return false;
                different++;
            }
        }
        return different >= 2;
    }

    private void recordBasaltCluster(BlockPos pos) {
        if (confirmedBasalt.contains(pos) || pendingBasalt.contains(pos)) return;
        if (confirmedBasalt.stream().anyMatch(node -> node.getSquaredDistance(pos) <= 64)) {
            confirmedBasalt.add(pos); record(oddBasalt, pos);
        } else {
            List<BlockPos> neighbors = pendingBasalt.stream().filter(node -> node.getSquaredDistance(pos) <= 64).toList();
            if (neighbors.size() < 2) pendingBasalt.add(pos);
            else {
                pendingBasalt.removeAll(neighbors);
                confirmedBasalt.addAll(neighbors);
                confirmedBasalt.add(pos);
                for (BlockPos neighbor : neighbors) record(oddBasalt, neighbor);
                record(oddBasalt, pos);
            }
        }
        while (pendingBasalt.size() > 4000) pendingBasalt.removeFirst();
        while (confirmedBasalt.size() > 4000) confirmedBasalt.removeFirst();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend() || mc.world == null || mc.player == null) return;
        syncTargets();
        if (event.getPacket() instanceof BlockUpdateS2CPacket packet) recordUpdate(packet.getPos(), packet.getState());
        else if (event.getPacket() instanceof ChunkDeltaUpdateS2CPacket packet) packet.visitUpdates(this::recordUpdate);
    }

    private void recordUpdate(BlockPos pos, BlockState state) {
        BaseFinderTarget target = blockTargets.get(state.getBlock());
        if (target == null) target = blockEntityTargets.get(state.getBlock());
        if (target != null && mc.world.isChunkLoaded(pos)) record(target, pos.toImmutable());
    }

    private void updateFlight() {
        if (!flightEnabled.isValue()) { restoreFlight(); return; }
        if (!mc.player.getAbilities().allowFlying && !mc.player.isCreative() && !mc.player.isSpectator()) {
            restoreFlight();
            if (!missingFlightNotice) { missingFlightNotice = true; MiningServerContext.message("§e[BaseFinder] Сервер не даёт полёт — поиск работает при обычном движении"); }
            return;
        }
        missingFlightNotice = false;
        if (mc.player.isOnGround()) return;
        if (!flightOwned) {
            flightOwned = true;
            previousFlying = mc.player.getAbilities().flying;
            previousFlightSpeed = mc.player.getAbilities().getFlySpeed();
        }
        boolean wasFlying = mc.player.getAbilities().flying;
        mc.player.getAbilities().flying = true;
        if (!wasFlying) mc.player.sendAbilitiesUpdate();
        mc.player.getAbilities().setFlySpeed(0);
        var input = mc.player.input.playerInput;
        double forward = (input.forward() ? 1 : 0) - (input.backward() ? 1 : 0);
        double strafe = (input.left() ? 1 : 0) - (input.right() ? 1 : 0);
        double yaw = Math.toRadians(mc.player.getYaw());
        Vec3d horizontal = new Vec3d(strafe * Math.cos(yaw) - forward * Math.sin(yaw), 0,
                forward * Math.cos(yaw) + strafe * Math.sin(yaw));
        if (horizontal.lengthSquared() > 1) horizontal = horizontal.normalize();
        double vertical = (input.jump() ? 1 : 0) - (input.sneak() ? 1 : 0);
        Vec3d velocity = horizontal.add(0, vertical, 0).multiply(flightSpeed.getValue());
        Box moved = mc.player.getBoundingBox().offset(velocity);
        if (!mc.world.isSpaceEmpty(mc.player, moved)) velocity = Vec3d.ZERO;
        mc.player.setVelocity(velocity);
        mc.player.fallDistance = 0;
    }

    private void restoreFlight() {
        if (flightOwned && mc.player != null) {
            mc.player.getAbilities().setFlySpeed(previousFlightSpeed);
            mc.player.getAbilities().flying = previousFlying && mc.player.getAbilities().allowFlying;
            mc.player.sendAbilitiesUpdate();
        }
        flightOwned = false;
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) return;
        String dimension = mc.world.getRegistryKey().getValue().toString();
        String server = serverKey();
        Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
        int rendered = 0;
        long now = System.currentTimeMillis();
        if (now - lastRenderRefresh >= 500) {
            lastRenderRefresh = now;
            renderBases = BaseFinderBaseStore.listByScore();
        }
        for (var base : renderBases) {
            if (!base.dimension().equals(dimension) || !base.anarchy().equals(server)) continue;
            List<BlockPos> positions = new ArrayList<>();
            base.collectNearbyBlocks(mc.player.getX(), mc.player.getY(), mc.player.getZ(), 65536, positions);
            if (positions.isEmpty() && base.center().getSquaredDistance(mc.player.getEntityPos()) <= 65536) positions.add(base.center());
            if (espEnabled.isValue()) for (BlockPos pos : positions) {
                if (++rendered > 2048) break;
                Render3DUtil.drawBox(new Box(pos), 0xFF67E59B, 1, true, false, false);
            }
            if (tracersEnabled.isValue() && !positions.isEmpty()) Render3DUtil.drawLine(eye, Vec3d.ofCenter(base.center()), 0xFF67E59B, 1, false);
            if (rendered >= 2048) break;
        }
    }

    @EventHandler
    public void onHud(DrawEvent event) {
        if (!hudEnabled.isValue() || mc.player == null) return;
        var draw = event.getDrawContext();
        draw.drawTextWithShadow(mc.textRenderer, "BaseFinder · баз " + BaseFinderBaseStore.size() + " · чанков " + visitedChunkCount(), 8, 65, 0xFFFFFFFF);
        draw.drawTextWithShadow(mc.textRenderer, "Целей " + selectedTargetCount() + " · секций " + sectionsScanned + " · очередь " + sections.size(), 8, 77, 0xFFAAAAAA);
    }

    private record SectionScan(WorldChunk chunk, int index) { }
}
