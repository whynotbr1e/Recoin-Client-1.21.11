package ru.recoin.implement.features.modules.misc;

import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.SmoothMode;
import ru.recoin.implement.features.modules.player.AncientXRay;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

public final class AncientFarmer extends Module {
    public final SelectSetting searchMode = new SelectSetting("Режим поиска территории", "Высота поиска плотной территории")
            .value("Поиск сверху", "Поиск снизу").selected("Поиск сверху");

    private final ExecutorService scanner = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Recoin-AncientFarmer");
        thread.setDaemon(true);
        return thread;
    });
    private final AtomicBoolean scanning = new AtomicBoolean();
    private final RotationConfig rotation = new RotationConfig(new SmoothMode(), false, true);
    private State state = State.SEARCH;
    private Object baritone;
    private AncientXRay xray;
    private volatile Box territory;
    private BlockPos actionPos;
    private Angle requestedAngle;
    private long mineDelay;
    private int previousSlot = -1;
    private boolean consuming;

    public AncientFarmer() {
        super("AncientFarmer", "Ancient Farmer", ModuleCategory.MISC);
        setup(searchMode);
    }

    public static AncientFarmer getInstance() {
        return Instance.get(AncientFarmer.class);
    }

    @Override
    public void activate() {
        baritone = BaritoneCompat.getPrimaryBaritone();
        xray = AncientXRay.getInstance();
        configure(true);
        territory = null;
        actionPos = null;
        requestedAngle = null;
        state = State.SEARCH;
        mineDelay = System.currentTimeMillis();
    }

    @Override
    public void deactivate() {
        stopConsuming();
        RotationController.INSTANCE.release(this);
        requestedAngle = null;
        actionPos = null;
        territory = null;
        configure(false);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        Requirement missing = firstMissing();
        boolean tntMayBeSpent = missing == Requirement.TNT && state != State.SEARCH;
        if (missing != null && !tntMayBeSpent) {
            message("Для работы модуля " + missing.description + "!");
            setState(false);
            return;
        }

        if (consumeIfNeeded()) {
            BaritoneCompat.pausePathing(baritone);
            return;
        }
        BaritoneCompat.resumePathing(baritone);

        if (xray == null) xray = AncientXRay.getInstance();
        if (xray == null) return;
        if (!xray.isState()) {
            xray.setState(true);
            return;
        }

        List<BlockPos> debris = debris();
        boolean near = territory != null && mc.player.getBlockPos().isWithinDistance(BlockPos.ofFloored(territory.getCenter()), 2.5D);
        boolean primed = !mc.world.getEntitiesByClass(TntEntity.class, mc.player.getBoundingBox().expand(8.0D), entity -> true).isEmpty();
        actionPos = null;

        switch (state) {
            case SEARCH -> search(debris, near);
            case TNT -> handleTnt(primed);
            case RETREAT -> retreat();
            case MINE -> mine(debris);
        }
    }

    @EventHandler
    public void onRotation(RotationUpdateEvent event) {
        if (event.getType() == EventType.PRE && requestedAngle != null) {
            RotationController.INSTANCE.rotateTo(requestedAngle, 2, rotation,
                    TaskPriority.HIGH_IMPORTANCE_1, this);
        }
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        if (actionPos != null) Render3DUtil.drawBox(new Box(actionPos), 0xCCE65A46, 1.0F, true, true, false);
    }

    private void search(List<BlockPos> debris, boolean near) {
        if (!debris.isEmpty()) {
            message("Вскапываем обломки найденные по пути");
            state = State.MINE;
            mineDelay = System.currentTimeMillis();
            return;
        }
        if (territory == null) {
            if (mc.player.age > 20 && scanning.compareAndSet(false, true)) {
                message("Переходим к поиску новой территории.");
                scanner.execute(() -> {
                    Box found = null;
                    try {
                        found = findTerritory();
                    } catch (Throwable ignored) {
                    }
                    Box result = found;
                    mc.execute(() -> {
                        if (isState()) territory = result;
                        scanning.set(false);
                    });
                });
            }
            return;
        }
        if (near) {
            BaritoneCompat.cancelPathing(baritone);
            state = State.TNT;
        } else if (!BaritoneCompat.isPathing(baritone)) {
            BaritoneCompat.goBlock(baritone, BlockPos.ofFloored(territory.getCenter()));
        }
    }

    private void handleTnt(boolean primed) {
        if (primed) {
            state = State.RETREAT;
            return;
        }
        double reach = mc.player.getBlockInteractionRange();
        BlockPos placed = positions(mc.player.getBlockPos(), (int) reach, (int) reach, (int) reach).stream()
                .filter(pos -> mc.world.getBlockState(pos).isOf(Blocks.TNT))
                .min(Comparator.comparingDouble(this::distance)).orElse(null);
        if (placed != null) {
            actionPos = placed;
            BlockHitResult hit = visibleFace(placed, reach);
            if (hit != null && selectHotbar(stack -> stack.isOf(Items.FLINT_AND_STEEL))) interact(hit);
            return;
        }

        Vec3d eye = mc.player.getEyePos();
        BlockPos target = positions(mc.player.getBlockPos(), (int) reach, (int) reach, (int) reach).stream()
                .filter(pos -> mc.world.getBlockState(pos).isAir())
                .filter(pos -> mc.world.getBlockState(pos.down()).isSolidBlock(mc.world, pos.down()))
                .filter(pos -> !mc.player.getBoundingBox().stretch(mc.player.getVelocity()).expand(0.1D).intersects(new Box(pos)))
                .filter(pos -> eye.distanceTo(Vec3d.ofBottomCenter(pos)) <= reach)
                .filter(pos -> Vec3d.ofBottomCenter(pos).subtract(eye).normalize().y <= 0.0D)
                .min(Comparator.comparingDouble(this::distance)).orElse(null);
        actionPos = target;
        if (target != null) {
            BlockHitResult hit = raycastTop(target.down());
            if (hit != null && selectHotbar(stack -> stack.isOf(Items.TNT))) interact(hit);
            return;
        }

        if (!BaritoneCompat.isPathing(baritone)) {
            BlockPos stand = positions(mc.player.getBlockPos(), 16, 8, 16).stream()
                    .filter(pos -> !pos.equals(mc.player.getBlockPos()))
                    .filter(this::canStand)
                    .min(Comparator.comparingDouble(this::distance)).orElse(null);
            if (stand == null) state = State.SEARCH;
            else BaritoneCompat.goBlock(baritone, stand);
        }
    }

    private void retreat() {
        List<TntEntity> burning = mc.world.getEntitiesByClass(TntEntity.class,
                mc.player.getBoundingBox().expand(32.0D), entity -> true);
        if (burning.isEmpty()) {
            message("Ожидаем обломки, и начинаем вскапывать");
            BaritoneCompat.cancelPathing(baritone);
            territory = null;
            state = State.MINE;
            mineDelay = System.currentTimeMillis();
        } else if (!BaritoneCompat.isPathing(baritone)) {
            BaritoneCompat.runAway(baritone, 20.0D,
                    burning.stream().map(TntEntity::getBlockPos).toArray(BlockPos[]::new));
        }
    }

    private void mine(List<BlockPos> debris) {
        if (System.currentTimeMillis() - mineDelay < 1_000L) return;
        if (!debris.isEmpty()) {
            if (!BaritoneCompat.isMining(baritone)) {
                BaritoneCompat.minePositions(baritone, Blocks.ANCIENT_DEBRIS, debris);
                TelegramAPI telegram = TelegramAPI.getInstance();
                if (telegram != null) telegram.sendNotification("⛏️ AncientFarmer — Найдены древние обломки!\n\n📍 Позиций для добычи: " + debris.size());
            }
        } else if (!BaritoneCompat.isMining(baritone)) {
            state = State.SEARCH;
        }
    }

    private Box findTerritory() {
        net.minecraft.client.world.ClientWorld world = mc.world;
        if (mc.player == null || world == null) return null;
        int reach = Math.max(16, (mc.options.getViewDistance().getValue() - 1) * 16);
        BlockPos feet = mc.player.getBlockPos();
        int bottom = searchMode.isSelected("Поиск сверху") ? 90 : 20;
        int top = searchMode.isSelected("Поиск сверху") ? 178 : 60;
        Box best = null;
        double bestScore = -1.0D;
        double bestFill = 0.0D;
        for (int x = feet.getX() - reach; x <= feet.getX() + reach && isState() && mc.world == world; x += 8) {
            for (int z = feet.getZ() - reach; z <= feet.getZ() + reach; z += 8) {
                if (!world.getChunkManager().isChunkLoaded(x >> 4, z >> 4)
                        || !world.getWorldBorder().contains(new BlockPos(x - 20, bottom, z - 20))
                        || !world.getWorldBorder().contains(new BlockPos(x + 20, top, z + 20))) continue;
                for (int y = bottom; y <= top; y += 8) {
                    int solid = 0, total = 0;
                    boolean badBiome = false;
                    for (int dx = -20; dx <= 20 && !badBiome; dx += 4) {
                        for (int dy = -20; dy <= 20 && !badBiome; dy += 4) {
                            for (int dz = -20; dz <= 20; dz += 4) {
                                BlockPos sample = new BlockPos(x + dx, y + dy, z + dz);
                                RegistryEntry<Biome> biome = world.getBiome(sample);
                                if (biome.matchesKey(BiomeKeys.BASALT_DELTAS) || biome.matchesKey(BiomeKeys.SOUL_SAND_VALLEY)) {
                                    badBiome = true;
                                    break;
                                }
                                total++;
                                if (!world.getBlockState(sample).isAir() && world.getBlockState(sample).isSolidBlock(world, sample)) solid++;
                            }
                        }
                    }
                    if (badBiome || total == 0) continue;
                    double fill = (double) solid / total;
                    double score = fill - feet.getSquaredDistance(x, y, z) * 1.0E-9D;
                    BlockPos anchor = firstSolid(world, new BlockPos(x, y, z), 20);
                    if (score > bestScore && anchor != null) {
                        bestScore = score;
                        bestFill = fill;
                        best = new Box(Vec3d.of(anchor.add(-20, -20, -20)), Vec3d.of(anchor.add(20, 20, 20)));
                    }
                }
            }
        }
        if (best != null) {
            long success = Math.round(bestFill * 100.0D);
            long distance = Math.round(Math.sqrt(feet.getSquaredDistance(best.getCenter())));
            String text = "Успешность: §c" + success + "%§7, до неё §c" + distance + "§7 блоков";
            mc.execute(() -> message(text));
        }
        return best;
    }

    private BlockPos firstSolid(net.minecraft.client.world.ClientWorld world, BlockPos center, int radius) {
        for (BlockPos pos : BlockPos.iterate(center.add(-radius, -radius, -radius), center.add(radius, radius, radius))) {
            if (!world.getBlockState(pos).isAir() && world.getBlockState(pos).isSolidBlock(world, pos)) return pos.toImmutable();
        }
        return null;
    }

    private List<BlockPos> debris() {
        if (xray == null) return List.of();
        Set<BlockPos> found = xray.getFoundDebris();
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos pos : found) {
            if (!BaritoneCompat.isMineBlacklisted(baritone, pos)) result.add(pos);
        }
        return result;
    }

    private boolean consumeIfNeeded() {
        StatusEffectInstance fire = mc.player.getStatusEffect(StatusEffects.FIRE_RESISTANCE);
        int slot = -1;
        if (fire == null || fire.getDuration() <= 100) slot = hotbar(this::isFirePotion);
        if (slot == -1 && mc.player.getHungerManager().getFoodLevel() <= 17) {
            slot = hotbar(stack -> stack.get(DataComponentTypes.FOOD) != null);
        }
        if (slot == -1) {
            stopConsuming();
            return false;
        }
        if (!consuming) {
            consuming = true;
            previousSlot = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(slot);
        }
        mc.options.useKey.setPressed(true);
        if (!mc.player.isUsingItem()) {
            ActionResult result = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            if (result.isAccepted()) mc.player.setCurrentHand(Hand.MAIN_HAND);
        }
        return true;
    }

    private void stopConsuming() {
        if (!consuming) return;
        if (mc.options != null) mc.options.useKey.setPressed(false);
        if (mc.player != null && previousSlot >= 0) mc.player.getInventory().setSelectedSlot(previousSlot);
        consuming = false;
        previousSlot = -1;
    }

    private void interact(BlockHitResult hit) {
        requestedAngle = AngleUtil.calculateAngle(hit.getPos());
        Angle delta = AngleUtil.calculateDelta(RotationController.INSTANCE.getServerAngle(), requestedAngle);
        if (Math.abs(delta.getYaw()) > 1.5F || Math.abs(delta.getPitch()) > 1.5F || mc.player.age % 5 != 0) return;
        ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        if (result.isAccepted()) mc.player.swingHand(Hand.MAIN_HAND);
    }

    private BlockHitResult visibleFace(BlockPos pos, double reach) {
        Vec3d eye = mc.player.getEyePos();
        return java.util.Arrays.stream(Direction.values()).map(side -> Vec3d.ofCenter(pos).add(
                        side.getOffsetX() * 0.45D, side.getOffsetY() * 0.45D, side.getOffsetZ() * 0.45D))
                .filter(point -> eye.distanceTo(point) <= reach)
                .map(point -> mc.world.raycast(new RaycastContext(eye, point, RaycastContext.ShapeType.OUTLINE,
                        RaycastContext.FluidHandling.NONE, mc.player)))
                .filter(hit -> hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos))
                .min(Comparator.comparingDouble(hit -> eye.squaredDistanceTo(hit.getPos()))).orElse(null);
    }

    private BlockHitResult raycastTop(BlockPos support) {
        Vec3d point = Vec3d.ofBottomCenter(support.up());
        BlockHitResult hit = mc.world.raycast(new RaycastContext(mc.player.getEyePos(), point,
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(support)
                ? new BlockHitResult(point, Direction.UP, support, false) : null;
    }

    private boolean selectHotbar(Predicate<ItemStack> predicate) {
        int slot = hotbar(predicate);
        if (slot < 0) return false;
        mc.player.getInventory().setSelectedSlot(slot);
        return true;
    }

    private int hotbar(Predicate<ItemStack> predicate) {
        for (int slot = 0; slot < 9; slot++) if (predicate.test(mc.player.getInventory().getStack(slot))) return slot;
        return -1;
    }

    private boolean isFirePotion(ItemStack stack) {
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (StatusEffectInstance effect : contents.getEffects()) {
            if (effect.getEffectType().equals(StatusEffects.FIRE_RESISTANCE)) return true;
        }
        return false;
    }

    private Requirement firstMissing() {
        for (Requirement requirement : Requirement.values()) if (!requirement.available(this)) return requirement;
        return null;
    }

    private List<BlockPos> positions(BlockPos center, int xz, int y, int zRadius) {
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos pos : BlockPos.iterate(center.add(-xz, -y, -zRadius), center.add(xz, y, zRadius))) result.add(pos.toImmutable());
        return result;
    }

    private boolean canStand(BlockPos pos) {
        return mc.world.getBlockState(pos.down()).isSolidBlock(mc.world, pos.down())
                && mc.world.getBlockState(pos).isAir() && mc.world.getBlockState(pos.up()).isAir();
    }

    private double distance(BlockPos pos) {
        return mc.player.getBlockPos().getSquaredDistance(pos);
    }

    private void configure(boolean enabled) {
        if (baritone == null) return;
        BaritoneCompat.cancelMining(baritone);
        BaritoneCompat.cancelPathing(baritone);
        BaritoneCompat.setSetting("blockFreeLook", true);
        BaritoneCompat.setSetting("allowBreak", true);
        BaritoneCompat.setSetting("creative", enabled);
        BaritoneCompat.setSetting("turnSpeed", 60.0F);
        BaritoneCompat.setSetting("randomLooking", 1.0D);
        BaritoneCompat.setSetting("randomLooking113", 1.0D);
        territory = null;
        state = State.SEARCH;
    }

    private void message(String text) {
        if (mc.inGameHud != null) mc.inGameHud.getChatHud().addMessage(
                QuickLogger.clientMessage(Text.literal(text).formatted(Formatting.GRAY)));
    }

    private enum State { SEARCH, TNT, RETREAT, MINE }

    private enum Requirement {
        FLY("необходимо включить режим полёта (/fly)"),
        NETHER("необходимо находиться в Незере"),
        FOOD("в хотбаре должна быть еда"),
        TNT("в хотбаре должен быть динамит"),
        FLINT("в хотбаре должно быть огниво"),
        PICKAXE("в хотбаре должна быть кирка с прочностью больше 5%"),
        FIRE_RESISTANCE("в хотбаре должна быть огнестойкость");

        private final String description;

        Requirement(String description) {
            this.description = description;
        }

        private boolean available(AncientFarmer farmer) {
            return switch (this) {
                case FLY -> farmer.mc.player.getAbilities().flying;
                case NETHER -> farmer.mc.world.getRegistryKey() == World.NETHER;
                case FOOD -> farmer.hotbar(stack -> stack.get(DataComponentTypes.FOOD) != null) >= 0;
                case TNT -> farmer.hotbar(stack -> stack.isOf(Items.TNT)) >= 0;
                case FLINT -> farmer.hotbar(stack -> stack.isOf(Items.FLINT_AND_STEEL)) >= 0;
                case PICKAXE -> farmer.hotbar(stack -> stack.isIn(ItemTags.PICKAXES)
                        && stack.getMaxDamage() - stack.getDamage() > stack.getMaxDamage() * 0.05D) >= 0;
                case FIRE_RESISTANCE -> farmer.hotbar(farmer::isFirePotion) >= 0;
            };
        }
    }
}
