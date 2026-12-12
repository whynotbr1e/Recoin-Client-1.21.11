package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.concurrent.TimeUnit;

public final class BackTrack extends Module {
    private static final String SMOOTH_MODE = "Новые";
    private static final String FUNTIME_MODE = "FunTime";
    private static final double SLOWDOWN_DISTANCE_SQUARED = 2.5D * 2.5D;
    private static final double MODEL_LAG_FRACTION = 0.75D;
    private static final double MAX_MODEL_LAG = 1.5D;
    private static final long MAX_RENDER_GAP_NANOS = TimeUnit.MILLISECONDS.toNanos(250);

    private final SelectSetting mode = new SelectSetting("Режим BackTrack", "Классика сохраняет прошлую позицию цели. В режиме «Новые» с 2,5 блока отстаёт только модель удаляющейся цели. FunTime задерживает обновления позиции")
            .value("Классика", SMOOTH_MODE, FUNTIME_MODE);
    private final ValueSetting delay = new ValueSetting("Задержка, мс", "Через сколько миллисекунд обновлять сохранённую позицию и область попадания цели")
            .setValue(200.0F).range(10.0F, 1000.0F).step(10.0F).visible(this::isClassicMode);
    private final ValueSetting funTimeDelay = new ValueSetting("FunTime Packet Delay", "На сколько миллисекунд задерживать обновления позиции цели. При долгом удержании используется отдельное время")
            .setValue(120.0F).range(50.0F, 1500.0F).step(10.0F).visible(this::isFunTimeMode);
    private final ValueSetting funTimeMinRange = new ValueSetting("FunTime Min Range", "Ниже этой дистанции задержка позиции не начинается. Расстояние измеряется до области попадания цели")
            .setValue(0.0F).range(0.0F, 4.0F).step(0.1F).visible(this::isFunTimeMode);
    private final ValueSetting funTimeMaxRange = new ValueSetting("FunTime Max Range", "Предельная дистанция работы задержки. Если цель уходит дальше, её позиция обновляется")
            .setValue(6.0F).range(3.0F, 6.0F).step(0.1F).visible(this::isFunTimeMode);
    private final BooleanSetting longHold = new BooleanSetting("FunTime Long Hold", "Накапливать обновления позиции и применять их вместе после заданного времени вместо постоянной короткой задержки")
            .setValue(false).visible(this::isFunTimeMode);
    private final ValueSetting holdTime = new ValueSetting("FunTime Hold Time", "Сколько секунд максимум накапливать обновления позиции за одно удержание")
            .setValue(5.0F).range(0.5F, 10.0F).step(0.5F).visible(() -> isFunTimeMode() && longHold.isValue());
    private final ValueSetting holdCooldown = new ValueSetting("FunTime Hold Cooldown", "Сколько миллисекунд ждать перед новым долгим удержанием после применения накопленных обновлений")
            .setValue(250.0F).range(50.0F, 1000.0F).step(50.0F).visible(() -> isFunTimeMode() && longHold.isValue());
    private final ValueSetting recoil = new ValueSetting("FunTime Recoil", "Сколько миллисекунд не задерживать цель после коррекции твоей позиции сервером или отбрасывания. Для отбрасывания нужен включённый сброс ниже")
            .setValue(500.0F).range(0.0F, 500.0F).step(20.0F).visible(this::isFunTimeMode);
    private final BooleanSetting strictReach = new BooleanSetting("FunTime Strict Reach", "Начинать задержку, только если отображаемая цель находится примерно в трёх блоках. Выключено — используется максимальная дистанция выше")
            .setValue(true).visible(this::isFunTimeMode);
    private final BooleanSetting flushApproach = new BooleanSetting("FunTime Flush On Approach", "Сразу применять накопленные обновления, если реальная позиция цели приблизилась на расстояние удара")
            .setValue(true).visible(this::isFunTimeMode);
    private final BooleanSetting flushKnockback = new BooleanSetting("FunTime Flush On Knockback", "Сразу применять накопленные обновления цели, когда тебя отбрасывает удар или взрыв; затем выдерживать паузу после толчка")
            .setValue(true).visible(this::isFunTimeMode);
    private final BooleanSetting onlyAura = new BooleanSetting("FunTime Only Aura Target", "Работать только с целью модуля автоатаки. Выключено — при отсутствии такой цели выбирать ближайшую подходящую, отдавая приоритет игрокам")
            .setValue(true).visible(this::isFunTimeMode);
    private final BooleanSetting onlyRetreating = new BooleanSetting("FunTime Only Retreating", "Прерывать задержку, как только реальная позиция цели оказывается ближе отображаемой. Неподвижная цель тоже допускается")
            .setValue(false).visible(this::isFunTimeMode);
    private final BooleanSetting sync = new BooleanSetting("Синхронизация с Aura",
            "В режиме Классика автоатака бьёт по сохранённой области попадания в пределах заданной ниже дальности. Без сохранённой позиции удар не выполняется")
            .setValue(false).visible(this::isClassicMode);
    private final ValueSetting range = new ValueSetting("Дальность удара по бэктреку", "Максимальная дистанция автоатаки до сохранённой области попадания при включённой синхронизации")
            .setValue(4.0F).range(3.0F, 6.0F).step(0.1F).visible(() -> isClassicMode() && sync.isValue());
    private final BooleanSetting showGhost = new BooleanSetting("Показывать призрак", "Классика показывает рамку сохранённой позиции; Новые и FunTime — рамку реальной позиции, если модель отстаёт от неё")
            .setValue(true);
    private LivingEntity trackedTarget;
    private ClientWorld trackedWorld;
    private Entity trackedPlayer;
    private Box snapshot;
    private Vec3d snapshotPosition;
    private long capturedAt;
    private Vec3d lastModelPosition;
    private Vec3d modelOffset = Vec3d.ZERO;
    private long lastModelRenderAt;
    private final FunTimeBackTrackPackets packetQueue = new FunTimeBackTrackPackets();

    public BackTrack() {
        super("BackTrack", "BackTrack", ModuleCategory.COMBAT);
        setup(mode, delay, funTimeDelay, longHold, holdTime, holdCooldown, funTimeMinRange, funTimeMaxRange, recoil,
                strictReach, onlyAura, onlyRetreating, flushApproach, flushKnockback, sync, range, showGhost);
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
    public void clearWorldState() {
        reset();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        updateSnapshot(true);
    }

    @EventHandler(Priority.LOWEST)
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (event.getType() == EventType.PRE && (trackedTarget != currentTarget()
                || trackedWorld != mc.world || trackedPlayer != mc.player)) updateSnapshot(false);
    }

    private void updateSnapshot(boolean chooseFallback) {
        LivingEntity target = currentTarget();
        if (chooseFallback && mc.world != null && mc.player != null && mc.player.isAlive()
                && !mc.player.isSpectator() && isFunTimeMode() && !onlyAura.isValue()) {
            LivingEntity auraTarget = auraTarget();
            if (auraTarget == null && (!packetQueue.hasPackets() || target == null
                    || target.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) > Math.pow(maxFunTimeRange() + 0.5D, 2))) {
                target = findNearbyTarget();
            }
        }
        if (target == null) {
            reset();
            return;
        }
        if (target != trackedTarget || trackedWorld != mc.world || trackedPlayer != mc.player) {
            reset();
            trackedTarget = target;
            trackedWorld = mc.world;
            trackedPlayer = mc.player;
        }
        if (!isClassicMode()) {
            snapshot = null;
            snapshotPosition = null;
            packetQueue.update(target, isState() && isFunTimeMode() && !isPositionFrozen(target), longHold.isValue(),
                    TimeUnit.MILLISECONDS.toNanos(funTimeDelay.getInt()), (long) (holdTime.getValue() * 1_000_000_000L),
                    TimeUnit.MILLISECONDS.toNanos(holdCooldown.getInt()), TimeUnit.MILLISECONDS.toNanos(recoil.getInt()),
                    flushKnockback.isValue(), position -> withinHoldRange(trackedTarget, position, packetQueue.hasPackets()));
            return;
        }
        packetQueue.reset();
        long now = System.nanoTime();
        if (snapshot == null || now - capturedAt >= (long) (delay.getValue() * 1_000_000L)) {
            snapshot = target.getBoundingBox();
            snapshotPosition = target.getEntityPos();
            capturedAt = now;
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        LivingEntity target = currentTarget();
        if (!showGhost.isValue() || target == null) return;
        Box ghost;
        if (mode.isSelected(SMOOTH_MODE)) {
            if (target != trackedTarget || isPositionFrozen(target) || modelOffset.lengthSquared() < 0.0001D) return;
            ghost = target.getBoundingBox();
        } else if (isFunTimeMode()) {
            if (isPositionFrozen(target)) return;
            Vec3d actual = packetQueue.realPosition();
            if (actual == null) actual = target.getTrackedPosition().getPos();
            Vec3d lag = actual.subtract(target.getEntityPos());
            if (lag.lengthSquared() < 1.0E-6D) return;
            ghost = target.getBoundingBox().offset(lag);
        } else {
            ghost = box(target);
            if (ghost == null || ghost.equals(target.getBoundingBox())) return;
        }
        int accent = ColorUtil.getClientColor();
        Render3DUtil.drawBox(ghost, ColorUtil.multAlpha(accent, 0.14F / 0.3F), 2.0F, false, true, false);
        Render3DUtil.drawBox(ghost, ColorUtil.multAlpha(accent, 0.85F), 2.0F, true, false, false);
    }

    private LivingEntity currentTarget() {
        if (mc.player == null || mc.world == null || !mc.player.isAlive()) return null;
        LivingEntity target = auraTarget();
        if (target != null) return target;
        return isFunTimeMode() && !onlyAura.isValue() && validTarget(trackedTarget) ? trackedTarget : null;
    }

    private LivingEntity auraTarget() {
        Aura aura = Aura.getInstance();
        LivingEntity target = aura != null && aura.isState() ? aura.getTarget() : null;
        return validTarget(target) ? target : null;
    }

    private boolean validTarget(LivingEntity target) {
        return target != null && target != mc.player && target.isAlive() && !target.isRemoved()
                && !target.isSpectator() && !(target instanceof ArmorStandEntity)
                && mc.world.getEntityById(target.getId()) == target
                && (!isFunTimeMode() || !(target instanceof PlayerEntity) || !FriendUtils.isFriend(target));
    }

    private LivingEntity findNearbyTarget() {
        double searchRange = maxFunTimeRange() + 1.0D;
        Vec3d eye = mc.player.getEyePos();
        LivingEntity best = null;
        double bestScore = Double.POSITIVE_INFINITY;
        for (LivingEntity nearby : mc.world.getEntitiesByClass(LivingEntity.class,
                mc.player.getBoundingBox().expand(searchRange), this::validTarget)) {
            double distance = Math.sqrt(nearby.getBoundingBox().squaredMagnitude(eye));
            double score = distance - (nearby instanceof PlayerEntity ? 100.0D : 0.0D);
            if (distance <= searchRange && score < bestScore) {
                bestScore = score;
                best = nearby;
            }
        }
        return best;
    }

    public boolean isSync() {
        return isState() && isClassicMode() && sync.isValue() && !isPositionFrozen(currentTarget());
    }

    public float getRange() {
        return range.getValue();
    }

    public Box box(Entity target) {
        return isState() && isClassicMode() && target != null && !isPositionFrozen(target) && target == trackedTarget && target == currentTarget()
                && trackedWorld == mc.world && trackedPlayer == mc.player ? snapshot : null;
    }

    private boolean isClassicMode() {
        return !mode.isSelected(SMOOTH_MODE) && !isFunTimeMode();
    }

    boolean controlsTargetPosition() {
        return isState() && !isClassicMode();
    }

    private boolean isFunTimeMode() {
        return mode.isSelected(FUNTIME_MODE);
    }

    private boolean isTrackedTarget(Entity entity) {
        return isState() && entity == trackedTarget && entity != null && trackedWorld == mc.world
                && trackedPlayer == mc.player && entity == currentTarget() && !isPositionFrozen(entity);
    }

    public Vec3d smoothModelOffset(Entity entity, double x, double y, double z) {
        if (entity != trackedTarget || !isTrackedTarget(entity)) return Vec3d.ZERO;
        if (!mode.isSelected(SMOOTH_MODE)) {
            resetModelOffset();
            return Vec3d.ZERO;
        }

        long now = System.nanoTime();
        long elapsed = now - lastModelRenderAt;
        Vec3d actual = new Vec3d(x, y, z);
        Vec3d previous = lastModelPosition;
        lastModelPosition = actual;
        lastModelRenderAt = now;
        if (previous == null || elapsed > MAX_RENDER_GAP_NANOS
                || previous.squaredDistanceTo(actual) > MAX_MODEL_LAG * MAX_MODEL_LAG) {
            modelOffset = Vec3d.ZERO;
            return modelOffset;
        }

        Vec3d movement = new Vec3d(x - previous.x, 0.0D, z - previous.z);
        Vec3d eye = mc.player.getEyePos();
        Vec3d away = new Vec3d(x - eye.x, 0.0D, z - eye.z);
        boolean retreating = movement.dotProduct(away) > 0.0D;
        if (retreating && mc.player.squaredDistanceTo(entity) >= SLOWDOWN_DISTANCE_SQUARED) {
            modelOffset = modelOffset.subtract(movement.multiply(MODEL_LAG_FRACTION));
            double lag = modelOffset.length();
            if (lag > MAX_MODEL_LAG) modelOffset = modelOffset.multiply(MAX_MODEL_LAG / lag);
        } else {
            modelOffset = modelOffset.multiply(Math.exp(-elapsed / 100_000_000.0D));
            if (modelOffset.lengthSquared() < 0.0001D) modelOffset = Vec3d.ZERO;
        }
        return modelOffset;
    }

    private void resetModelOffset() {
        lastModelPosition = null;
        lastModelRenderAt = 0L;
        modelOffset = Vec3d.ZERO;
    }

    public boolean interceptFunTimePacket(net.minecraft.network.packet.Packet<?> packet,
                                         net.minecraft.network.listener.PacketListener listener) {
        return packetQueue.intercept(packet, listener);
    }

    private boolean withinHoldRange(Entity entity, Vec3d position, boolean alreadyHolding) {
        Vec3d gap = position.subtract(entity.getEntityPos());
        Vec3d eye = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        double displayedDistance = Math.sqrt(box.squaredMagnitude(eye));
        double actualDistance = Math.sqrt(box.offset(gap).squaredMagnitude(eye));
        double min = Math.min(funTimeMinRange.getValue(), funTimeMaxRange.getValue());
        double max = maxFunTimeRange();
        double reach = strictReach.isValue() ? 2.98D : max;
        if (displayedDistance < min && !alreadyHolding || displayedDistance > reach + (alreadyHolding ? 0.2D : 0.0D)
                || displayedDistance > max + 0.5D || actualDistance > max + 0.25D) return false;
        if (!alreadyHolding) return true;
        if (flushApproach.isValue() && actualDistance <= 3.08D && actualDistance + 0.25D < displayedDistance) return false;
        return !onlyRetreating.isValue() || actualDistance + 0.08D >= displayedDistance;
    }

    private double maxFunTimeRange() {
        return Math.max(funTimeMinRange.getValue(), funTimeMaxRange.getValue());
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
        packetQueue.reset();
        resetModelOffset();
        trackedTarget = null;
        trackedWorld = null;
        trackedPlayer = null;
        snapshot = null;
        snapshotPosition = null;
        capturedAt = 0L;
    }
}
