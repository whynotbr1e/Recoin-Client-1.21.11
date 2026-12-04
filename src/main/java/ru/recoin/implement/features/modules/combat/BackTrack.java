package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

public final class BackTrack extends Module {
    private final ValueSetting delay = new ValueSetting("Задержка, мс", "Как долго держится снимок хитбокса цели")
            .setValue(200.0F).range(10.0F, 1000.0F).step(10.0F);
    private final BooleanSetting sync = new BooleanSetting("Синхронизация с Aura",
            "Бить только по снимку хитбокса и на его дальности. Нет снимка — нет удара")
            .setValue(false);
    private final ValueSetting range = new ValueSetting("Дальность удара по бэктреку", "Дальность атаки Aura при синхронизации")
            .setValue(4.0F).range(3.0F, 6.0F).step(0.1F).visible(sync::isValue);
    private final BooleanSetting showGhost = new BooleanSetting("Показывать призрак", "Рисует прошлый хитбокс цели")
            .setValue(true);
    private LivingEntity trackedTarget;
    private ClientWorld trackedWorld;
    private Entity trackedPlayer;
    private Box snapshot;
    private Vec3d snapshotPosition;
    private long capturedAt;

    public BackTrack() {
        super("BackTrack", "BackTrack", ModuleCategory.COMBAT);
        setup(delay, sync, range, showGhost);
    }

    public static BackTrack getInstance() {
        return Instance.get(BackTrack.class);
    }

    @Override
    public void activate() {
        reset();
        super.activate();
    }

    @Override
    public void deactivate() {
        reset();
        super.deactivate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        updateSnapshot();
    }

    @EventHandler(Priority.LOWEST)
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (event.getType() == EventType.PRE && (trackedTarget != currentTarget()
                || trackedWorld != mc.world || trackedPlayer != mc.player)) updateSnapshot();
    }

    private void updateSnapshot() {
        LivingEntity target = currentTarget();
        if (target == null) {
            reset();
            return;
        }
        long now = System.nanoTime();
        if (target != trackedTarget || trackedWorld != mc.world || trackedPlayer != mc.player
                || snapshot == null || now - capturedAt >= (long) (delay.getValue() * 1_000_000L)) {
            trackedTarget = target;
            trackedWorld = mc.world;
            trackedPlayer = mc.player;
            snapshot = target.getBoundingBox();
            snapshotPosition = target.getEntityPos();
            capturedAt = now;
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        LivingEntity target = currentTarget();
        Box ghost = box(target);
        if (!showGhost.isValue() || ghost == null || ghost.equals(target.getBoundingBox())) return;
        int accent = ColorUtil.getClientColor();
        Render3DUtil.drawBox(ghost, ColorUtil.multAlpha(accent, 0.14F / 0.3F), 2.0F, false, true, false);
        Render3DUtil.drawBox(ghost, ColorUtil.multAlpha(accent, 0.85F), 2.0F, true, false, false);
    }

    private LivingEntity currentTarget() {
        if (mc.player == null || mc.world == null || !mc.player.isAlive()) return null;
        Aura aura = Aura.getInstance();
        LivingEntity target = aura != null && aura.isState() ? aura.getTarget() : null;
        return target != null && target.isAlive() && !target.isRemoved()
                && mc.world.getEntityById(target.getId()) == target ? target : null;
    }

    public boolean isSync() {
        return isState() && sync.isValue() && !isPositionFrozen(currentTarget());
    }

    public float getRange() {
        return range.getValue();
    }

    public Box box(Entity target) {
        return isState() && target != null && !isPositionFrozen(target) && target == trackedTarget && target == currentTarget()
                && trackedWorld == mc.world && trackedPlayer == mc.player ? snapshot : null;
    }

    private boolean isPositionFrozen(Entity target) {
        Aura aura = Aura.getInstance();
        return aura != null && aura.isHoldingTargetPosition(target);
    }

    public static Box boundingBox(Entity entity) {
        BackTrack backTrack = getInstance();
        Box box = backTrack == null ? null : backTrack.box(entity);
        return box == null ? entity.getBoundingBox() : box;
    }

    public static Vec3d position(Entity entity) {
        return entity.getEntityPos().add(offset(entity));
    }

    public static Vec3d eyePosition(Entity entity) {
        return entity.getEyePos().add(offset(entity));
    }

    private static Vec3d offset(Entity entity) {
        BackTrack backTrack = getInstance();
        return backTrack != null && backTrack.box(entity) != null
                ? backTrack.snapshotPosition.subtract(entity.getEntityPos()) : Vec3d.ZERO;
    }

    private void reset() {
        trackedTarget = null;
        trackedWorld = null;
        trackedPlayer = null;
        snapshot = null;
        snapshotPosition = null;
        capturedAt = 0L;
    }
}
