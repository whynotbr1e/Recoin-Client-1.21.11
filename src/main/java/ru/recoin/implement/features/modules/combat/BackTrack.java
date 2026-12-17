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
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.implement.features.modules.render.BlockOverlay;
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
    private static final double MAX_SMOOTH_GAP_SQUARED = 4.0D * 4.0D;

    private final SelectSetting mode = new SelectSetting("Режим BackTrack", "Классика сохраняет прошлую позицию цели. В режиме «Новые» с 2,5 блока плавно задерживаются обновления цели. FunTime задерживает обновления позиции")
            .value("Классика", SMOOTH_MODE, FUNTIME_MODE);
    private final ValueSetting delay = new ValueSetting("Задержка, мс", "Через сколько миллисекунд обновлять сохранённую позицию и область попадания цели")
            .setValue(200.0F).range(10.0F, 1000.0F).step(10.0F).visible(this::isClassicMode);
    private final ValueSetting smoothDelay = new ValueSetting("Задержка движения, мс", "Плавно накапливать задержку движения цели, затем применять обновления по очереди")
            .setValue(300.0F).range(50.0F, 1000.0F).step(10.0F).visible(() -> mode.isSelected(SMOOTH_MODE));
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
    private final SelectSetting ghostStyle = new SelectSetting("Стиль бокса", "Вид контура сохранённой позиции")
            .value("Линии", "Неон", "Без контура").selected("Линии").visible(showGhost::isValue);
    private final BooleanSetting themeGhost = new BooleanSetting("Цвет темы", "Использовать цвет клиента для бокса")
            .setValue(true).visible(showGhost::isValue);
    private final ColorSetting ghostColor = new ColorSetting("Цвет бокса", "Цвет контура и заливки")
            .setColor(0xFF408AFF).visible(() -> showGhost.isValue() && !themeGhost.isValue());
    private final ValueSetting brightness = new ValueSetting("Яркость бокса", "Яркость цвета в процентах")
            .setValue(100).range(0, 200).step(5).visible(showGhost::isValue);
    private final ValueSetting fillOpacity = new ValueSetting("Заливка бокса", "Непрозрачность заливки в процентах")
            .setValue(14).range(0, 100).step(1).visible(showGhost::isValue);
    private final ValueSetting outlineOpacity = new ValueSetting("Непрозрачность контура", "В процентах")
            .setValue(85).range(0, 100).step(1).visible(this::hasOutline);
    private final ValueSetting outlineWidth = new ValueSetting("Толщина контура", "Толщина линий и неоновых трубок")
            .setValue(2).range(0.5F, 5).step(0.1F).visible(this::hasOutline);
    private final ValueSetting neonStrength = new ValueSetting("Свечение неона", "Интенсивность ореола вокруг трубок")
            .setValue(100).range(0, 250).step(5).visible(() -> showGhost.isValue() && ghostStyle.isSelected("Неон"));
    private final BooleanSetting throughWalls = new BooleanSetting("Бокс сквозь стены", "Отображать призрак за блоками")
            .setValue(true).visible(showGhost::isValue);

    private boolean hasOutline() {
        return showGhost.isValue() && !ghostStyle.isSelected("Без контура");
    }

    private LivingEntity trackedTarget;
    private ClientWorld trackedWorld;
    private Entity trackedPlayer;
    private Box snapshot;
    private Box renderedGhost;
    private long lastGhostFrame;
    private float ghostAlpha;
    private Vec3d snapshotPosition;
    private long capturedAt;
    private final FunTimeBackTrackPackets packetQueue = new FunTimeBackTrackPackets();

    public BackTrack() {
        super("BackTrack", "BackTrack", ModuleCategory.COMBAT);
        setup(mode, delay, smoothDelay, funTimeDelay, longHold, holdTime, holdCooldown, funTimeMinRange, funTimeMaxRange, recoil,
                strictReach, onlyAura, onlyRetreating, flushApproach, flushKnockback, sync, range, showGhost,
                ghostStyle, themeGhost, ghostColor, brightness, fillOpacity, outlineOpacity, outlineWidth, neonStrength, throughWalls);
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
        if (mode.isSelected(SMOOTH_MODE)) {
            snapshot = null;
            snapshotPosition = null;
            packetQueue.updateSmooth(target, isState() && !isPositionFrozen(target),
                    TimeUnit.MILLISECONDS.toNanos(smoothDelay.getInt()), this::withinSmoothRange);
            return;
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
        if (!showGhost.isValue() || target == null || target != trackedTarget || isPositionFrozen(target)) {
            resetGhost();
            return;
        }
        Box ghost;
        if (mode.isSelected(SMOOTH_MODE) || isFunTimeMode()) {
            Vec3d actual = packetQueue.realPosition();
            if (actual == null) actual = target.getTrackedPosition().getPos();
            Vec3d lag = actual.subtract(target.getEntityPos());
            ghost = target.getBoundingBox().offset(lag);
        } else {
            ghost = box(target);
            if (ghost == null) {
                resetGhost();
                return;
            }
        }
        ghost = smoothGhost(ghost, target.getBoundingBox());
        if (ghostAlpha < 0.005F) return;
        int base = themeGhost.isValue() ? ColorUtil.getClientColor() : ghostColor.getColor();
        float light = brightness.getValue() / 100.0F;
        int color = ColorUtil.multAlpha(ColorUtil.overCol(base, (base & 0xFF000000) | (light > 1 ? 0xFFFFFF : 0), Math.abs(light - 1)), ghostAlpha);
        float width = outlineWidth.getValue();
        boolean through = throughWalls.isValue();
        if (fillOpacity.getValue() > 0) {
            Render3DUtil.drawBox(null, ghost, color, width, false, true, !through, fillOpacity.getValue() / 100.0F);
        }
        if (!hasOutline() || outlineOpacity.getValue() <= 0) return;
        float alpha = outlineOpacity.getValue() / 100.0F;
        if (ghostStyle.isSelected("Неон")) {
            BlockOverlay.drawNeonBox(event, ghost, color, alpha * (color >>> 24) / 255.0F,
                    width, through, neonStrength.getValue() / 100.0F);
        } else {
            Render3DUtil.drawBox(ghost, ColorUtil.multAlpha(color, alpha), width, true, false, !through);
        }
    }

    // Smooth only the displayed box. Targeting always uses the original snapshot.
    private Box smoothGhost(Box next, Box current) {
        long now = System.nanoTime();
        double dt = (now - lastGhostFrame) * 1.0E-9;
        lastGhostFrame = now;
        if (renderedGhost == null || dt > 0.25
                || renderedGhost.getCenter().squaredDistanceTo(next.getCenter()) > MAX_SMOOTH_GAP_SQUARED) {
            renderedGhost = next;
            ghostAlpha = 0;
            dt = 0.016;
        } else {
            double response = isClassicMode() ? Math.clamp(delay.getValue() * 0.0004, 0.035, 0.15) : 0.045;
            double t = -Math.expm1(-dt / response);
            Box from = renderedGhost;
            renderedGhost = new Box(
                    from.minX + (next.minX - from.minX) * t, from.minY + (next.minY - from.minY) * t,
                    from.minZ + (next.minZ - from.minZ) * t, from.maxX + (next.maxX - from.maxX) * t,
                    from.maxY + (next.maxY - from.maxY) * t, from.maxZ + (next.maxZ - from.maxZ) * t);
        }
        boolean visible = renderedGhost.getCenter().squaredDistanceTo(current.getCenter()) > 1.0E-5;
        ghostAlpha += ((visible ? 1.0F : 0.0F) - ghostAlpha) * (float) -Math.expm1(-dt / 0.055);
        return renderedGhost;
    }

    private void resetGhost() {
        renderedGhost = null;
        lastGhostFrame = 0;
        ghostAlpha = 0;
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

    private boolean withinSmoothRange(Vec3d actual) {
        if (trackedTarget == null || mc.player == null) return false;
        Vec3d gap = actual.subtract(trackedTarget.getEntityPos());
        if (gap.lengthSquared() >= MAX_SMOOTH_GAP_SQUARED) return false;
        if (packetQueue.hasPackets()) return true;
        Aura aura = Aura.getInstance();
        double startRange = aura == null ? 3.0D : aura.getAttackDistance() + 0.5D;
        return mc.player.squaredDistanceTo(trackedTarget) >= SLOWDOWN_DISTANCE_SQUARED
                && trackedTarget.getBoundingBox().squaredMagnitude(mc.player.getEyePos()) <= startRange * startRange;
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
        if (backTrack == null) return Vec3d.ZERO;
        return backTrack.box(entity) != null
                ? backTrack.snapshotPosition.subtract(entity.getEntityPos()) : Vec3d.ZERO;
    }

    private void reset() {
        resetGhost();
        packetQueue.reset();
        trackedTarget = null;
        trackedWorld = null;
        trackedPlayer = null;
        snapshot = null;
        snapshotPosition = null;
        capturedAt = 0L;
    }
}
