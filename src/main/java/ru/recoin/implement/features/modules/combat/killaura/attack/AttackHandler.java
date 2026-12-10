package ru.recoin.implement.features.modules.combat.killaura.attack;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.item.ItemStack;
import net.minecraft.item.MaceItem;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.network.packet.s2c.common.KeepAliveS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.*;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.core.listener.impl.EventListener;
import ru.recoin.implement.events.item.UsingItemEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.TriggerBot;
import ru.recoin.mixins.HeldItemRendererAccessor;
import ru.recoin.implement.features.modules.combat.BackTrack;
import ru.recoin.implement.features.modules.combat.killaura.rotation.*;
import ru.recoin.implement.features.modules.movement.AutoSprint;
import ru.recoin.implement.features.modules.movement.AirStuck;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

@Setter
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AttackHandler implements QuickImports {
    private final StopWatch attackTimer = new StopWatch(), shieldWatch = new StopWatch(), cpsTimer = new StopWatch();
    private final DamageAccessorySwap damageAccessorySwap = new DamageAccessorySwap();
    private long nextCpsDelay = 100L;
    private final ClickScheduler clickScheduler = new ClickScheduler();
    private int count;
    private transient int ticksSinceAttack = 20;
    private transient boolean equipDipDeferred;
    private transient boolean heldItemsUpdated;
    private boolean packetPositionKnown;
    private boolean packetOnGround = true;
    private double packetX, packetY, packetZ, packetVelocityY;
    private float packetFallDistance;
    private boolean packetSprintResetActive;
    private boolean packetSprintWasActive;
    private boolean funTimeSprintRestorePending;
    private transient int legitSprintTicks;
    private transient ru.recoin.api.feature.module.Module legitSprintOwner;
    private transient int legitAutoSprintHits;
    private transient int ultraSprintTicks;
    private transient ru.recoin.api.feature.module.Module ultraSprintOwner;
    private final Object adaptiveLock = new Object();
    private final Thread adaptiveThread = createAdaptiveThread();
    private volatile boolean adaptiveAttackPending;
    private volatile boolean adaptiveAttackReady;
    private volatile long adaptiveDeadline;
    private volatile AttackPerpetrator.AttackPerpetratorConfigurable adaptiveConfig;
    private volatile long adaptiveTickAnchor;
    private volatile long adaptiveLastPulse;
    private volatile double adaptivePing;

    void tick() {
        damageAccessorySwap.tick();
        if (mc.player != null && ticksSinceAttack < 20) ticksSinceAttack++;
        if (ultraSprintTicks > 0 && --ultraSprintTicks == 0) ultraSprintOwner = null;
        AttackPerpetrator.AttackPerpetratorConfigurable config = null;
        synchronized (adaptiveLock) {
            if (adaptiveAttackPending && adaptiveAttackReady) {
                config = adaptiveConfig;
                adaptiveAttackPending = false;
                adaptiveAttackReady = false;
                adaptiveConfig = null;
                adaptiveDeadline = 0L;
            }
        }
        if (config != null) {
            executeAdaptiveAttack(config);
        }
    }

    void onPacket(PacketEvent e) {
        Packet<?> packet = e.getPacket();
        if (!e.isSend() && (packet instanceof GameJoinS2CPacket || packet instanceof PlayerRespawnS2CPacket)) {
            ticksSinceAttack = 20;
            clearLegitSprintReset();
            clearFunTimeSprintReset();
            clearUltraSprintReset();
            resetPacketState();
            resetAdaptiveTiming();
        } else if (e.isSend() && packet instanceof PlayerMoveC2SPacket move) {
            trackMovementPacket(move);
        }
        if (!e.isSend() && packet instanceof WorldTimeUpdateS2CPacket) {
            updateAdaptivePulse(true);
        } else if (!e.isSend() && packet instanceof KeepAliveS2CPacket) {
            updateAdaptivePulse(false);
        }
        if (packet instanceof HandSwingC2SPacket) {
            clickScheduler.recalculate();
        }
    }

    void onUsingItem(UsingItemEvent e) {
        if (e.getType() == EventType.START && !shieldWatch.finished(50)) {
            e.cancel();
        }
    }

    public void handleAttack(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        damageAccessorySwap.tick();
        AirStuck airStuck = AirStuck.getInstance();
        if (airStuck != null && !airStuck.isRakejTestAttackReady()) {
            damageAccessorySwap.restore();
            restorePacketSprintReset();
            restoreManualSprintKey(config);
            return;
        }
        Aura aura = auraOwner(config);
        if (isItemActionReserved()) {
            damageAccessorySwap.restore();
            restorePacketSprintReset();
            restoreManualSprintKey(config);
            return;
        }
        if (!isWithinAttackRange(config)) {
            if (aura != null) damageAccessorySwap.restore();
            restorePacketSprintReset();
            restoreManualSprintKey(config);
            return;
        }
        if (aura != null && aura.getPvpMode().isSelected("1.8")) {
            if (rayTraceTarget(config) && canCrit(config, 0)) {
                attackEntity(config);
            }
            return;
        }

        boolean resetEnabled = config.isSprintReset();
        if (config.isAdaptiveTiming() && adaptiveAttackPending) {
            return;
        }
        boolean aimedAtTarget = rayTraceTarget(config);
        if (!aimedAtTarget) {
            if (aura != null) damageAccessorySwap.restore();
            restorePacketSprintReset();
            restoreManualSprintKey(config);
            return;
        }
        if (aura != null && aura.getMaxDamage().isValue() && !damageAccessorySwap.matches(aura, config.getTarget())
                && canAttack(config, 2)) {
            damageAccessorySwap.prepare(aura, config.getTarget());
        }
        if (config.isLegitSprintReset()) {
            if (canAttack(config, 0)) {
                preAttackEntity(config);
                if (EventListener.serverSprint && canCritSprintReset()) {
                    mc.player.setSprinting(false);
                    if (legitSprintTicks == 0) {
                        legitSprintTicks = 1;
                        legitSprintOwner = config.getAttackOwner();
                    }
                    return;
                }
                if (config.isAdaptiveTiming()) {
                    runOrScheduleAdaptiveAttack(config);
                } else if (attackEntity(config)) {
                    onLegitPostAttack(config);
                }
            }
            return;
        }
        if (config.isFunTimeSprintReset()) {
            if (canAttack(config, 0)) {
                preAttackEntity(config);
                beginFunTimeSprintReset();
                if (config.isAdaptiveTiming()) {
                    runOrScheduleAdaptiveAttack(config);
                } else {
                    attackEntity(config);
                }
            }
            return;
        }
        if (canAttack(config, 0)) preAttackEntity(config);
        if (canAttack(config, 0)
                && (!resetEnabled || !isSprinting())) {
            if (config.isAdaptiveTiming()) {
                runOrScheduleAdaptiveAttack(config);
            } else {
                attackEntity(config);
                restorePacketSprintReset();
                restoreManualSprintKey(config);
            }
        }
    }

    public void attackPrepared(AttackPerpetrator.AttackPerpetratorConfigurable config, BooleanSupplier canCommit) {
        boolean packetReset = config.isPacketSprintReset();
        try {
            if (packetReset) preAttackEntity(config);
            if (config.isFunTimeSprintReset()) beginFunTimeSprintReset();
            if (canCommit.getAsBoolean()) attackEntity(config);
        } finally {
            if (packetReset) {
                restorePacketSprintReset();
                restoreManualSprintKey(config);
            }
        }
    }

    public boolean handleRecordedAttack(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (isItemActionReserved()) return false;
        if (config == null || config.getTarget() == null || !config.getTarget().isAlive()
                || mc.player == null || mc.world == null || mc.interactionManager == null) {
            return false;
        }
        if (!isWithinAttackRange(config)) {
            return false;
        }
        if (!canCrit(config, 0) || !rayTraceTarget(config)) {
            return false;
        }
        return attackEntity(config);
    }

    public void preAttackEntity(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (isItemActionReserved()) return;
        if (!isWithinAttackRange(config)) return;
        if (config.isShouldUnPressShield() && mc.player.isUsingItem() && mc.player.getActiveItem().getItem().equals(Items.SHIELD)) {
            mc.interactionManager.stopUsingItem(mc.player);
            shieldWatch.reset();
        }

        if (!config.isSprintReset() || isInWater()) {
            return;
        }

        if (config.isLegitSprintReset() || config.isFunTimeSprintReset()) {
            return;
        }

        if (config.isPacketSprintReset()) {
            beginPacketSprintReset();
            return;
        }

        if (config.isNewSprintReset()) {
            mc.player.setSprinting(false);
            return;
        }

        if (config.isUltraSprintReset()) {
            beginUltraSprintReset(config);
        }
    }

    private void restoreManualSprintKey(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (config == null || !config.isSprintReset()
                || config.isLegitSprintReset() || config.isFunTimeSprintReset()
                || AutoSprint.getInstance().isState() || mc.getWindow() == null) {
            return;
        }
        mc.options.sprintKey.setPressed(InputUtil.isKeyPressed(
                mc.getWindow(), mc.options.sprintKey.getDefaultKey().getCode()));
    }

    private void beginPacketSprintReset() {
        if (packetSprintResetActive || mc.player == null || mc.player.networkHandler == null) {
            return;
        }
        packetSprintWasActive = mc.player.isSprinting() || EventListener.serverSprint;
        if (!packetSprintWasActive) {
            return;
        }
        packetSprintResetActive = true;
        mc.options.sprintKey.setPressed(false);
        mc.player.setSprinting(false);
        mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(
                mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
    }

    private void restorePacketSprintReset() {
        if (!packetSprintResetActive) {
            return;
        }
        boolean restore = packetSprintWasActive;
        packetSprintResetActive = false;
        packetSprintWasActive = false;
        if (restore && mc.player != null && mc.player.networkHandler != null) {
            mc.player.setSprinting(true);
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(
                    mc.player, ClientCommandC2SPacket.Mode.START_SPRINTING));
        }
    }

    public void clearPacketSprintReset() {
        restorePacketSprintReset();
    }

    private void beginFunTimeSprintReset() {
        if (EventListener.serverSprint && canCritSprintReset() && mc.player.networkHandler != null) {
            mc.player.setSprinting(false);
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(
                    mc.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            funTimeSprintRestorePending = true;
        }
    }

    /**
     * Port of Celestial Beta 1.16.5 Funtime sprint reset POST restore (rrnD_2.id_class(AttackAura, q_1)):
     * restores server and client sprint right after the attack tick's movement packet is sent.
     */
    void onPostMotion() {
        if (!funTimeSprintRestorePending) return;
        funTimeSprintRestorePending = false;
        if (mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(
                    mc.player, ClientCommandC2SPacket.Mode.START_SPRINTING));
            mc.player.setSprinting(true);
        }
    }

    public void clearFunTimeSprintReset() {
        funTimeSprintRestorePending = false;
    }

    private void beginUltraSprintReset(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        ultraSprintOwner = config.getAttackOwner();
        if (mc.player.isSprinting() || EventListener.serverSprint) {
            mc.options.sprintKey.setPressed(false);
            mc.player.setSprinting(false);
            ultraSprintTicks = 2 + ThreadLocalRandom.current().nextInt(3);
        } else {
            ultraSprintTicks = Math.max(ultraSprintTicks, 2);
        }
    }

    public boolean isUltraSprintResetActive() {
        if (ultraSprintTicks <= 0 || ultraSprintOwner == null || !ultraSprintOwner.isState()) return false;
        if (ultraSprintOwner instanceof Aura aura) return aura.getSprintResetMode().isSelected("Ультра");
        if (ultraSprintOwner instanceof TriggerBot triggerBot) return triggerBot.getSprintResetMode().isSelected("Ультра");
        return false;
    }

    public boolean isSprintHoldActive() {
        Aura aura = Aura.getInstance();
        return isLegitSprintResetActive() || isUltraSprintResetActive()
                || aura != null && aura.getFunTimeCombat().holdsSprint(aura);
    }

    /**
     * Port of Celestial Beta 1.16.5 Legit sprint reset (rrnK_2.id_class + rrnD_2.id_case):
     * stops client sprint 1 tick before a critical hit without sending manual sprint packets.
     */
    public void updateLegitSprintReset(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (legitSprintTicks > 0) {
            legitSprintTicks--;
            if (legitSprintTicks == 0) legitSprintOwner = null;
        }
        if (config == null || !config.isLegitSprintReset() || mc.player == null || mc.world == null) return;
        if (config.getAttackOwner() instanceof Aura aura && aura.getAimMode().isSelected("FunTime")) return;
        if (EventListener.serverSprint && canCritSprintReset()
                && isWithinAttackRange(config)
                && canAttack(config, 1)
                && (config.isMaceAttack() ? isMaceCooldownReady(config, 1) : clickScheduler.isCooldownCompleteWithin(50L))) {
            mc.player.setSprinting(false);
            legitSprintTicks = 1;
            legitSprintOwner = config.getAttackOwner();
        }
    }

    public boolean isLegitSprintResetActive() {
        if (legitSprintTicks <= 0 || legitSprintOwner == null || !legitSprintOwner.isState()) return false;
        if (legitSprintOwner instanceof Aura aura) return aura.getSprintResetMode().isSelected("Legit");
        if (legitSprintOwner instanceof TriggerBot triggerBot) return triggerBot.getSprintResetMode().isSelected("Legit");
        return false;
    }

    private boolean canCritSprintReset() {
        if (mc.player == null || mc.world == null) return false;
        if (mc.player.isOnGround()) return false;
        if (mc.player.isGliding()
                || mc.player.getAbilities().flying
                || mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                || mc.player.hasStatusEffect(StatusEffects.LEVITATION)
                || mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING)
                || mc.player.isInLava()
                || mc.player.isClimbing()
                || mc.player.hasVehicle()
                || isInWater()
                || PlayerIntersectionUtil.isBoxInBlock(mc.player.getBoundingBox().expand(-1e-3), Blocks.COBWEB)) {
            return false;
        }
        return true;
    }

    private void onLegitPostAttack(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (AutoSprint.getInstance().isState()) {
            legitAutoSprintHits++;
            if (legitAutoSprintHits >= 1) {
                legitAutoSprintHits = 0;
                legitSprintTicks = 1;
                legitSprintOwner = config.getAttackOwner();
            }
        }
    }

    public void clearLegitSprintReset() {
        legitSprintTicks = 0;
        legitSprintOwner = null;
        legitAutoSprintHits = 0;
    }

    public void clearLegitSprintReset(ru.recoin.api.feature.module.Module owner) {
        if (legitSprintOwner == owner) clearLegitSprintReset();
    }

    public void clearUltraSprintReset() {
        ultraSprintTicks = 0;
        ultraSprintOwner = null;
    }

    private Thread createAdaptiveThread() {
        Thread thread = new Thread(this::adaptiveLoop, "Recoin Adaptive Tick Edge");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private void updateAdaptivePulse(boolean serverTick) {
        long now = System.nanoTime();
        adaptiveLastPulse = now;
        if (serverTick || adaptiveTickAnchor == 0L) {
            adaptiveTickAnchor = now;
        }
        if (mc.player != null && mc.getNetworkHandler() != null) {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            if (entry != null && entry.getLatency() > 0 && entry.getLatency() <= 2000) {
                adaptivePing = adaptivePing <= 0.0D
                        ? entry.getLatency()
                        : adaptivePing + (entry.getLatency() - adaptivePing) * 0.15D;
            }
        }
    }

    private boolean hasAdaptivePulse(long now) {
        return adaptiveTickAnchor > 0L && adaptiveLastPulse > 0L
                && now >= adaptiveTickAnchor && now - adaptiveLastPulse <= 5_000_000_000L;
    }

    private double adaptivePhase(long now) {
        double phase = (now - adaptiveTickAnchor) * 1.0E-6D + adaptivePing * 0.3D;
        phase %= 50.0D;
        return phase < 0.0D ? phase + 50.0D : phase;
    }

    private void runOrScheduleAdaptiveAttack(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        long now = System.nanoTime();
        if (!hasAdaptivePulse(now)) {
            queueAdaptiveAttack(config, now);
            return;
        }

        double phase = adaptivePhase(now);
        double untilTickEnd = 50.0D - phase;
        if (untilTickEnd <= 4.5D || phase >= 45.0D && phase <= 49.2D) {
            queueAdaptiveAttack(config, now);
            return;
        }

        long delay = (long) ((45.0D - phase + (phase > 45.0D ? 50.0D : 0.0D)) * 1_000_000.0D);
        if (delay <= 250_000L) {
            queueAdaptiveAttack(config, now);
            return;
        }

        queueAdaptiveAttack(config, now + delay);
    }

    private void queueAdaptiveAttack(AttackPerpetrator.AttackPerpetratorConfigurable config, long deadline) {
        synchronized (adaptiveLock) {
            if (adaptiveAttackPending) {
                return;
            }
            adaptiveConfig = config;
            adaptiveDeadline = deadline;
            adaptiveAttackPending = true;
            adaptiveAttackReady = deadline <= System.nanoTime();
        }
        LockSupport.unpark(adaptiveThread);
    }

    private void adaptiveLoop() {
        while (true) {
            if (!adaptiveAttackPending) {
                LockSupport.park();
                continue;
            }

            long deadline = adaptiveDeadline;
            long remaining = deadline - System.nanoTime();
            if (remaining > 120_000L) {
                LockSupport.parkNanos(remaining - 120_000L);
                continue;
            }
            while (adaptiveAttackPending && adaptiveDeadline == deadline && System.nanoTime() < deadline) {
                Thread.onSpinWait();
            }

            synchronized (adaptiveLock) {
                if (!adaptiveAttackPending || adaptiveDeadline != deadline) {
                    continue;
                }
                adaptiveAttackReady = true;
            }
            LockSupport.park();
        }
    }

    private void executeAdaptiveAttack(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        LivingEntity target = config == null ? null : config.getTarget();
        boolean validOwner = config != null && config.getAttackOwner() != null && config.getAttackOwner().isState();
        boolean validTarget = config != null && (config.getAttackOwner() instanceof Aura aura && aura.getTarget() == target
                || config.getAttackOwner() instanceof TriggerBot triggerBot && triggerBot.getTarget() == target);
        if (target == null || !target.isAlive() || target.isRemoved()
                || mc.player == null || !mc.player.isAlive() || mc.world == null || mc.interactionManager == null
                || !config.isAdaptiveTiming() || !validOwner || !validTarget
                || !isWithinAttackRange(config)) {
            restorePacketSprintReset();
            restoreManualSprintKey(config);
            return;
        }
        if (config.isSprintReset() && !config.isFunTimeSprintReset() && isSprinting()) {
            restorePacketSprintReset();
            restoreManualSprintKey(config);
            return;
        }
        attackEntity(config);
        restorePacketSprintReset();
        restoreManualSprintKey(config);
    }

    private void resetAdaptiveTiming() {
        synchronized (adaptiveLock) {
            adaptiveAttackPending = false;
            adaptiveAttackReady = false;
            adaptiveConfig = null;
            adaptiveDeadline = 0L;
        }
        adaptiveTickAnchor = 0L;
        adaptiveLastPulse = 0L;
        adaptivePing = 0.0D;
        LockSupport.unpark(adaptiveThread);
    }

    public boolean attackEntity(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        damageAccessorySwap.tick();
        if (isItemActionReserved()) return false;
        AirStuck airStuck = AirStuck.getInstance();
        if (airStuck != null && airStuck.isRakejTestActive()
                && (!airStuck.isRakejTestAttackReady() || !rayTraceTarget(config) || !isWithinAttackRange(config))) {
            return false;
        }
        Aura wallOwner = auraOwner(config);
        if (wallOwner != null && wallOwner.getMaxDamage().isValue()) {
            damageAccessorySwap.prepare(wallOwner, config.getTarget());
            if (damageAccessorySwap.isWaiting(wallOwner, config.getTarget())) return false;
        }

        Aura aura = Aura.getInstance();
        if (!attack(config)) return false;
        breakShield(config);
        attackTimer.reset();
        if (aura != null && config.getAttackOwner() == aura) {
            aura.onRotationAttack(config.getTarget());
        }
        clickScheduler.recalculate();
        ticksSinceAttack = 0;
        Aura cpsOwner = auraOwner(config);
        if (cpsOwner != null && cpsOwner.getPvpMode().isSelected("1.8")) {
            cpsTimer.reset();
            float min = Math.min(cpsOwner.getMinCps().getValue(), cpsOwner.getMaxCps().getValue());
            float max = Math.max(cpsOwner.getMinCps().getValue(), cpsOwner.getMaxCps().getValue());
            float cps = min + java.util.concurrent.ThreadLocalRandom.current().nextFloat() * (max - min);
            nextCpsDelay = (long) (1000.0F / Math.max(1.0F, cps));
        }
        count++;
        return true;
    }

    private boolean isItemActionReserved() {
        if (PlayerInventoryComponent.isInventoryActionBusy()) return true;
        var clickAction = ru.recoin.implement.features.modules.misc.ClickAction.getInstance();
        return clickAction != null && clickAction.isSilentWindChargeActive();
    }

    public void restoreDamageAccessory() {
        damageAccessorySwap.restore();
    }

    private boolean isWeaponLikeHeld() {
        ItemStack stack = mc.player.getMainHandStack();

        return stack.isIn(ItemTags.SWORDS)
                || stack.getItem() instanceof AxeItem
                || stack.getItem() instanceof MaceItem;
    }

    private void breakShield(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        LivingEntity target = config.getTarget();
        Angle angleToPlayer = AngleUtil.fromVec3d(mc.player.getBoundingBox().getCenter().subtract(target.getEyePos()));
        boolean targetOnShield = target.isUsingItem() && target.getActiveItem().getItem().equals(Items.SHIELD);
        boolean angle = Math.abs(RotationController.computeAngleDifference(target.getYaw(), angleToPlayer.getYaw())) < 90;
        Slot axe = PlayerInventoryUtil.getSlot(s -> s.getStack().getItem() instanceof AxeItem);

        if (config.isShouldBreakShield() && targetOnShield && axe != null && angle && PlayerInventoryComponent.script.isFinished()) {
            int hotbar = hotbarIndex(axe);
            if (hotbar >= 0) {
                withHeldSlot(hotbar, () -> attack(config));
            } else if (canClickInventoryNow()) {
                PlayerInventoryUtil.swapHand(axe, Hand.MAIN_HAND, false);
                PlayerInventoryUtil.closeScreen(true);
                attack(config);
                PlayerInventoryUtil.swapHand(axe, Hand.MAIN_HAND, false, true);
                PlayerInventoryUtil.closeScreen(true);
            }
        }
    }

    private Aura auraOwner(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        return config != null && config.getAttackOwner() instanceof Aura aura && aura.isState() ? aura : null;
    }

    public void onClientTickStart() {
        heldItemsUpdated = false;
    }

    public boolean onHeldItemsUpdate() {
        heldItemsUpdated = true;
        boolean deferred = equipDipDeferred;
        equipDipDeferred = false;
        return deferred;
    }

    private boolean isSmoothSwing(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (config.getAttackOwner() instanceof Aura aura) return aura.getSwingMode().isSelected("Smooth");
        if (config.getAttackOwner() instanceof TriggerBot triggerBot) return triggerBot.getSwingMode().isSelected("Smooth");
        return false;
    }

    private void applySwingMode(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (isSmoothSwing(config)) {
            equipDipDeferred = !heldItemsUpdated;
            return;
        }
        equipDipDeferred = false;
        if (!heldItemsUpdated || mc.gameRenderer == null) return;
        HeldItemRendererAccessor renderer = (HeldItemRendererAccessor) mc.gameRenderer.firstPersonRenderer;
        renderer.recoin$setEquipProgressMainHand(Math.max(0.0F, renderer.recoin$getEquipProgressMainHand() - 0.4F));
    }

    private boolean attack(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        Aura owner = auraOwner(config);
        AirStuck airStuck = AirStuck.getInstance();
        if (airStuck != null && airStuck.isRakejTestActive()) {
            Angle angle = RotationController.INSTANCE.getRotation();
            if (!RaytracingUtil.rayTrace(angle.toVector(), config.getMaximumRange(), config.getBox(), config.isPartialBlocksOnly())
                    || !airStuck.beginRakejTestAttack(angle)) {
                return false;
            }
        }
        boolean restoreAccessory = damageAccessorySwap.matches(owner, config.getTarget());
        try {
            mc.interactionManager.attackEntity(mc.player, config.getTarget());
        } finally {
            if (restoreAccessory) damageAccessorySwap.restore();
            if (airStuck != null) airStuck.endRakejTestAttack();
        }
        mc.player.swingHand(Hand.MAIN_HAND);
        applySwingMode(config);
        if (owner != null) owner.notifyRotationAttack();
        return true;
    }

    private boolean canClickInventoryNow() {
        return !ru.recoin.common.util.entity.MovingUtil.hasPlayerMovement() && !mc.player.isSprinting()
                && !mc.player.isSneaking() && !mc.options.jumpKey.isPressed()
                && !ru.recoin.core.listener.impl.EventListener.serverSprint;
    }

    private int hotbarIndex(Slot slot) {
        if (slot == null || PlayerInventoryUtil.isBundleBackedSlot(slot)
                || slot.inventory != mc.player.getInventory()) return -1;
        int index = slot.getIndex();
        return index >= 0 && index < 9 ? index : -1;
    }

    private void withHeldSlot(int hotbar, Runnable action) {
        int selected = mc.player.getInventory().getSelectedSlot();
        if (hotbar == selected) {
            action.run();
            return;
        }
        mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(hotbar));
        try {
            action.run();
        } finally {
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(selected));
        }
    }

    private boolean isInWater() {
        return mc.player.isTouchingWater()
                || mc.player.isSubmergedInWater()
                || mc.player.isSwimming();
    }

    public boolean canAttack(AttackPerpetrator.AttackPerpetratorConfigurable config, int ticks) {
        Aura aura = auraOwner(config);
        if (aura != null && aura.getPvpMode().isSelected("1.8")) {
            return canCrit(config, 0);
        }
        for (int i = 0;i <= ticks;i++) {
            if (canCrit(config, i)) {
                return true;
            }
        }
        return false;
    }

    public boolean shouldPauseSprint(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (isItemActionReserved()) return false;
        if (config != null && config.isLegitSprintReset()) return isLegitSprintResetActive();
        if (config != null && config.isFunTimeSprintReset()) return false;
        if (config != null && config.isNewSprintReset() && shouldNewSprintReset(config)) return true;
        if (!isWithinAttackRange(config) || !canAttack(config, 0)
                || !rayTraceTarget(config)) {
            return false;
        }
        return (config.isMaceAttack() ? isMaceCooldownReady(config, 1) : clickScheduler.isCooldownCompleteWithin(60L))
                && !mc.player.isSubmergedInWater()
                && (mc.player.isOnGround() || mc.player.getVelocity().y <= 0.20D);
    }

    public boolean shouldNewSprintReset(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (config == null || !config.isNewSprintReset() || mc.player == null || isItemActionReserved()) {
            return false;
        }
        return isWithinAttackRange(config)
                && !mc.player.isOnGround()
                && !mc.player.isSubmergedInWater()
                && !isInWater()
                && mc.player.getVelocity().y <= 0.16477328182606651D
                && canAttack(config, 3);
    }

    public boolean isWithinAttackRange(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (mc.player == null || config == null || config.getTarget() == null
                || !config.getTarget().isAlive() || config.getTarget().isRemoved() || config.getBox() == null) {
            return false;
        }
        BackTrack backTrack = BackTrack.getInstance();
        boolean syncBackTrack = auraOwner(config) != null && backTrack != null && backTrack.isSync();
        if (syncBackTrack) {
            Box ghost = backTrack.box(config.getTarget());
            if (ghost == null || !ghost.equals(config.getBox())) return false;
        }
        Box box = config.getBox();
        double range = syncBackTrack ? Math.min(config.getMaximumRange(), backTrack.getRange()) : config.getMaximumRange();
        if (usesMaceSmashRange(config)) {
            double maceRange = config.getMaximumRange();
            double dx = mc.player.getX() - Math.clamp(mc.player.getX(), box.minX, box.maxX);
            double dz = mc.player.getZ() - Math.clamp(mc.player.getZ(), box.minZ, box.maxZ);
            return dx * dx + dz * dz <= maceRange * maceRange && mc.player.getY() - config.getTarget().getY() >= -1.0D;
        }
        Vec3d eye = mc.player.getEyePos();
        double x = eye.x - Math.clamp(eye.x, box.minX, box.maxX);
        double y = eye.y - Math.clamp(eye.y, box.minY, box.maxY);
        double z = eye.z - Math.clamp(eye.z, box.minZ, box.maxZ);
        return x * x + y * y + z * z <= range * range;
    }

    private AirStuck activeAirStuck(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        Aura aura = auraOwner(config);
        AirStuck airStuck = AirStuck.getInstance();
        return aura != null && config.getTarget() == aura.getTarget() && airStuck != null
                && !airStuck.isRakejTestActive() && airStuck.isFrozen()
                ? airStuck : null;
    }

    private boolean isSprinting() {
        return EventListener.serverSprint && !mc.player.isGliding() && !mc.player.isTouchingWater();
    }

    public boolean canCrit(AttackPerpetrator.AttackPerpetratorConfigurable config, int ticks) {
        if (config == null || config.getTarget() == null || !config.getTarget().isAlive()) {
            return false;
        }
        if (config.isNoAttackInContainers() && isContainerScreen(mc.currentScreen)) {
            return false;
        }
        if (mc.player.isUsingItem() && !mc.player.getActiveItem().getItem().equals(Items.SHIELD) && config.isEatAndAttack()) {
            return false;
        }

        Aura aura = auraOwner(config);
        if (aura != null && aura.getPvpMode().isSelected("1.8")) {
            if (!cpsTimer.finished(nextCpsDelay - ticks * 50L)) return false;
            if (!requiresFullMaceCooldown(config)) return true;
        }

        if (config.isMaceAttack()) {
            if (!isMaceCooldownReady(config, ticks)) {
                return false;
            }
            if (activeAirStuck(config) != null) {
                return isMaceSmashReady();
            }
            return isMaceSmashReady() && mc.player.getVelocity().y < 0.0D
                    && ru.recoin.implement.features.modules.combat.MaceUtil.isSmashMoment(mc.player, config.getTarget(), ticks);
        } else if (!clickScheduler.isCooldownComplete(ticks)) {
            return false;
        }

        if (activeAirStuck(config) != null) {
            return true;
        }

        CriticalState criticalState = resolveCriticalState(ticks);
        if (config.isOnlyCritical() && !hasMovementRestrictions(criticalState)) {
            if (config.isCritsOnlySpace()
                    && criticalState.onGround
                    && !mc.options.jumpKey.isPressed()) {
                return true;
            }
            return !mc.player.isTouchingWater()
                    && isPlayerInCriticalState(criticalState, ticks, config.isRandomizeHits());
        }

        return true;
    }

    private boolean hasMovementRestrictions(CriticalState state) {
        return mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                || mc.player.hasStatusEffect(StatusEffects.LEVITATION)
                || PlayerIntersectionUtil.isBoxInBlock(state.box.expand(-1e-3), Blocks.COBWEB)
                || mc.player.isSubmergedInWater()
                || mc.player.isSwimming()
                || mc.player.isInLava()
                || mc.player.isClimbing()
                || mc.player.isGliding()
                || mc.player.getAbilities().flying;
    }

    private boolean isPlayerInCriticalState(CriticalState state, int ticks, boolean randomizeHits) {
        if (state == null) {
            return false;
        }

        boolean constrained = state.horizontalCollision
                || !mc.world.isSpaceEmpty(mc.player, state.box.expand(0.22D, 0.0D, 0.22D).contract(1.0E-7D));
        boolean hurtOrSlowed = mc.player.hurtTime > 0 || mc.player.hasStatusEffect(StatusEffects.SLOWNESS);
        float fallThreshold = constrained
                ? 0.00F
                : (randomizeHits ? java.util.concurrent.ThreadLocalRandom.current().nextFloat(0.01F, 0.08F) : 0.01F);
        double velocityThreshold = constrained ? -0.00D : -0.00D;
        if (hurtOrSlowed) {
            fallThreshold = Math.min(fallThreshold, constrained ? 0.008F : 0.012F);
            velocityThreshold = Math.max(velocityThreshold, constrained ? -0.012D : -0.018D);
        }

        return !state.onGround
                && state.fallDistance > fallThreshold
                && state.velocityY < velocityThreshold;
    }

    private CriticalState resolveCriticalState(int ticks) {
        AirStuck airStuck = AirStuck.getInstance();
        AirStuck.FrozenMotion frozenMotion = airStuck == null ? null : airStuck.getRakejTestMotion();
        if (frozenMotion != null) {
            return new CriticalState(frozenMotion.onGround(), (float) frozenMotion.fallDistance(),
                    frozenMotion.velocityY(), mc.player.getBoundingBox(), mc.player.horizontalCollision);
        }
        boolean onGround = packetPositionKnown ? packetOnGround : mc.player.isOnGround();
        float fallDistance = packetPositionKnown ? packetFallDistance : (float) mc.player.fallDistance;
        double velocityY = packetPositionKnown ? packetVelocityY : mc.player.getVelocity().y;
        Box box = mc.player.getBoundingBox();
        double gravity = Math.max(0.0D, mc.player.getAttributeValue(EntityAttributes.GRAVITY));

        for (int i = 0; i < Math.max(0, ticks); i++) {
            if (onGround && mc.options.jumpKey.isPressed()) {
                onGround = false;
                velocityY = 0.42D;
            } else if (!onGround) {
                velocityY = (velocityY - gravity) * 0.98D;
                if (velocityY < 0.0D) {
                    fallDistance += (float) -velocityY;
                }
            }
            box = box.offset(0.0D, velocityY, 0.0D);
        }
        return new CriticalState(onGround, fallDistance, velocityY, box, mc.player.horizontalCollision);
    }

    private void trackMovementPacket(PlayerMoveC2SPacket move) {
        boolean onGround = move.isOnGround();
        if (move.changesPosition()) {
            double x = move.getX(packetX);
            double y = move.getY(packetY);
            double z = move.getZ(packetZ);
            if (packetPositionKnown) {
                packetVelocityY = y - packetY;
                if (onGround) {
                    packetFallDistance = 0.0F;
                } else if (packetVelocityY < -1.0E-7D) {
                    packetFallDistance += (float) -packetVelocityY;
                }
            } else {
                packetPositionKnown = true;
                packetFallDistance = 0.0F;
                packetVelocityY = 0.0D;
            }
            packetX = x;
            packetY = y;
            packetZ = z;
        } else if (onGround) {
            packetFallDistance = 0.0F;
        }
        packetOnGround = onGround;
    }

    private void resetPacketState() {
        packetPositionKnown = false;
        packetOnGround = true;
        packetX = packetY = packetZ = packetVelocityY = 0.0D;
        packetFallDistance = 0.0F;
    }

    private record CriticalState(boolean onGround, float fallDistance, double velocityY, Box box,
                                 boolean horizontalCollision) {
    }
    private boolean isMaceSmashReady() {
        return ru.recoin.implement.features.modules.combat.MaceUtil.isSmashReady(mc.player);
    }

    private boolean usesMaceSmashRange(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        return config.isMaceAttack() && isMaceSmashReady()
                && (activeAirStuck(config) == null || config.getBox().minY <= mc.player.getY());
    }

    private boolean rayTraceTarget(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        if (usesMaceSmashRange(config)) {
            return RaytracingUtil.rayTrace(RotationController.INSTANCE.getRotation().toVector(), 1000.0D,
                    config.getBox(), config.isPartialBlocksOnly());
        }
        return RaytracingUtil.rayTrace(config);
    }

    private boolean requiresFullMaceCooldown(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        Aura aura = auraOwner(config);
        if (!config.isMaceAttack() || aura == null) return false;
        AirStuck airStuck = activeAirStuck(config);
        return airStuck != null ? airStuck.isFullMaceCooldownRequired() : aura.getFullMaceCooldown().isValue();
    }

    private boolean isMaceCooldownReady(AttackPerpetrator.AttackPerpetratorConfigurable config, int ticks) {
        if (mc.player.getItemCooldownManager().isCoolingDown(mc.player.getMainHandStack())) {
            return false;
        }
        int leadTicks = Math.max(0, ticks);
        if (requiresFullMaceCooldown(config)) {
            return mc.player.getAttackCooldownProgress(0.5F + leadTicks) >= 1.0F;
        }
        if (isMaceSmashReady()) {
            return true;
        }
        if (mc.player.fallDistance >= 0.5D) {
            return ticksSinceAttack > 3 - leadTicks;
        }
        return mc.player.getAttackCooldownProgress(0.5F + leadTicks) >= 0.9F;
    }

    private boolean isContainerScreen(net.minecraft.client.gui.screen.Screen screen) {
        if (screen == null) return false;
        if (screen instanceof ru.recoin.implement.screens.menu.MenuScreen
                || screen instanceof net.minecraft.client.gui.screen.GameMenuScreen
                || screen instanceof net.minecraft.client.gui.screen.ChatScreen) {
            return false;
        }
        return screen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen<?>;
    }
}
