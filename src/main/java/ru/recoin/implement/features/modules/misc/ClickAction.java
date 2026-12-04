package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.text.Text;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.Box;
import ru.recoin.common.QuickLogger;
import net.minecraft.util.Hand;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.EntityHitResult;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.item.ItemUtil;
import ru.recoin.common.util.other.BooleanSettable;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.task.scripts.Script;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.keyboard.HotBarScrollEvent;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.HotBarUpdateEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.WindChargeSmoothMode;
import ru.recoin.implement.features.modules.render.ProjectilePrediction;
import ru.recoin.implement.features.modules.player.AutoTool;

import java.util.ArrayList;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ClickAction extends Module {
    BindSetting expBind = new BindSetting("EXP Bottle", "Throw Experience Bottle");
    BindSetting friendBind = new BindSetting("Friend Add", "add/remove Friend");
    BooleanSetting windChargeUnderSelf = new BooleanSetting("Wind Charge Under Self", "Throw wind charges straight down").setValue(true);
    SelectSetting windChargeType = new SelectSetting("Wind Charge Type", "Camera turn used for throwing a wind charge at your feet")
            .value("Default", "FunTime").selected("Default").visible(windChargeUnderSelf::isValue);
    BooleanSetting windChargeJump = new BooleanSetting("Wind Charge Jump", "Jump after using wind charge").setValue(true);
    BooleanSetting spookyCeilingCheck = new BooleanSetting("SpookyTime: учитывать потолок",
            "Отменять бросок под ноги, если сверху мало места").setValue(true).visible(windChargeUnderSelf::isValue);
    ValueSetting spookyMinCeiling = new ValueSetting("SpookyTime: мин. потолок",
            "Минимальная высота от ног до потолка в блоках").setValue(5.0F).range(0.0F, 20.0F).step(0.5F)
            .visible(() -> windChargeUnderSelf.isValue() && spookyCeilingCheck.isValue());
    List<KeyBind> keyBindings = new ArrayList<>();
    StopWatch stopWatch = new StopWatch();
    Script script = new Script();
    RotationConfig windChargeRotation = new RotationConfig(new WindChargeSmoothMode(), true, true);
    @NonFinal transient Slot pendingUseSlot;
    @NonFinal transient Angle pendingUseAngle;
    @NonFinal transient boolean pendingUseScheduled;
    @NonFinal transient boolean pendingUseClearAfterMotion;
    @NonFinal transient boolean pendingUseMoveCorrection;
    @NonFinal transient int pendingUseWaitTicks;
    @NonFinal transient boolean windChargeJumpInput;
    @NonFinal transient int spookyStoppedInputs;
    @NonFinal transient boolean windThrowRequested;
    @NonFinal transient boolean windAwaitingUse;
    @NonFinal transient boolean windUseInProgress;
    @NonFinal transient ClientPlayerEntity windTurnPlayer;
    @NonFinal transient float windTurnStartPitch;
    @NonFinal transient float windTurnAppliedPitch;
    @NonFinal transient int windTurnSteps;
    @NonFinal transient int windTurnLastTick = -1;
    @NonFinal transient int windTurnReturnAt = -1;
    @NonFinal transient volatile int windJumpDelayTicks = -1;
    @NonFinal transient long windGroundedSince;
    @NonFinal transient long windThrowDeadline;
    @NonFinal transient long windCameraThrowDeadline;
    @NonFinal transient long windCameraUseDeadline;
    @NonFinal transient boolean windCameraAwaitingUse;
    @NonFinal transient int windCameraRetries;
    BooleanSetting windChargeDebug = new BooleanSetting("Wind Charge Debug", "Print wind charge timing and height to chat").setValue(false);
    @NonFinal transient volatile int windUseTick = -1;
    @NonFinal transient int windRetries;
    @NonFinal transient boolean windCooling;
    @NonFinal transient boolean windLogActive;
    @NonFinal transient volatile int windLogLatency;
    @NonFinal transient int windLogJump;
    @NonFinal transient int windLogTicks;
    @NonFinal transient double windLogBaseY;
    @NonFinal transient double windLogPeakY;

    public static ClickAction getInstance() {
        return Instance.get(ClickAction.class);
    }

    public ClickAction() {
        super("ClickAction", "Click Action", ModuleCategory.MISC);
        keyBindings.add(new KeyBind(Items.ENDER_PEARL, new BindSetting("Ender Pearl", "Throw Ender Pearl"), new BooleanSettable()));
        keyBindings.add(new KeyBind(Items.WIND_CHARGE, new BindSetting("Wind Charge", "Throw Wind Charge"), new BooleanSettable()));
        keyBindings.forEach(bind -> setup(bind.setting));
        setup(expBind, friendBind, windChargeUnderSelf, windChargeType, windChargeJump, spookyCeilingCheck, spookyMinCeiling, windChargeDebug);
    }

    @EventHandler
    public void onHotBarUpdate(HotBarUpdateEvent e) {
        if (!script.isFinished()) e.cancel();
    }

    @EventHandler
    public void onHotBarScroll(HotBarScrollEvent e) {
        if (!script.isFinished()) e.cancel();
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (e.isKeyDown(friendBind.getKey()) && mc.crosshairTarget instanceof EntityHitResult result && result.getEntity() instanceof PlayerEntity player) {
            if (FriendUtils.isFriend(player)) FriendUtils.removeFriend(player);
            else FriendUtils.addFriend(player);
        }
        keyBindings.stream().filter(bind -> e.isKeyDown(bind.setting.getKey())).forEach(this::swapAndUse);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        for (KeyBind bind : keyBindings) {
            if (!PlayerIntersectionUtil.isKey(bind.setting)) continue;
            Slot slot = PlayerInventoryUtil.getSlot(bind.item);
            if (slot != null && !PlayerInventoryUtil.isCoolingDown(slot.getStack())) {
                ProjectilePrediction.getInstance().drawPredictionInHand(e.getStack(), List.of(bind.item.getDefaultStack()), getUseAngle(bind));
            }
        }
    }

    @EventHandler(Priority.HIGHEST)
    public void onWindChargeTick(TickEvent e) {
        if (windTurnPlayer != null && (mc.player != windTurnPlayer || mc.world == null)) {
            clearWindTurn(false);
            windThrowRequested = false;
            windAwaitingUse = false;
        }
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        restoreWindTurn();
        long now = System.currentTimeMillis();
        if (!mc.player.isOnGround()) {
            windGroundedSince = 0L;
        } else if (windGroundedSince == 0L) {
            windGroundedSince = now;
        }

        if (windAwaitingUse && (now > windThrowDeadline || PlayerInventoryUtil.getSlot(Items.WIND_CHARGE) == null)) {
            cancelWindThrow("бросок сорвался");
        }
        if (windThrowRequested && now > windThrowDeadline) {
            if (windCooling) {
                windThrowRequested = false;
                PlayerInventoryUtil.notifyCooldown(Items.WIND_CHARGE, "Wind Charge");
            } else {
                cancelWindThrow("не вышло кинуть");
            }
        }
        if (windJumpDelayTicks > 0) {
            windJumpDelayTicks--;
        }
        updateWindLog();
        tickCameraWindThrow(now);
        if (!windThrowRequested) {
            windCooling = false;
            return;
        }

        Slot slot = PlayerInventoryUtil.getSlot(Items.WIND_CHARGE);
        if (slot == null) {
            windThrowRequested = false;
            clearWindTurn(true);
            PlayerInventoryUtil.notifyUseFail(Items.WIND_CHARGE, "Wind Charge", "нет в инвентаре");
            return;
        }
        windCooling = PlayerInventoryUtil.isCoolingDown(slot.getStack());
        if (!windCooling && !hasWindChargeClearance()) {
            cancelWindThrow("сверху блоки");
        }
    }

    private boolean hasWindChargeClearance() {
        Box bounds = mc.player.getBoundingBox();
        if (!ServerUtil.isSpookyTime()) {
            return mc.world.isSpaceEmpty(mc.player, bounds.stretch(0.0D, 3.0D, 0.0D));
        }
        double requiredTop = bounds.minY + spookyMinCeiling.getValue();
        if (!spookyCeilingCheck.isValue() || requiredTop <= bounds.maxY) return true;
        Box abovePlayer = new Box(bounds.minX, bounds.maxY, bounds.minZ, bounds.maxX, requiredTop, bounds.maxZ);
        return !mc.world.getBlockCollisions(mc.player, abovePlayer).iterator().hasNext();
    }

    @EventHandler(Priority.HIGHEST)
    public void onWindChargeRotation(RotationUpdateEvent event) {
        if (event.getType() != EventType.POST || !windThrowRequested || mc.player == null || mc.world == null) return;
        long now = System.currentTimeMillis();
        if (windCooling || !mc.player.isOnGround() || now - windGroundedSince < 40L
                || PlayerInventoryComponent.isInventoryActionBusy()) return;
        if (ServerUtil.isSpookyTime() && spookyStoppedInputs < 1) return;
        Slot slot = PlayerInventoryUtil.getSlot(Items.WIND_CHARGE);
        if (slot == null) return;
        if (windTurnPlayer != null || windChargeType.isSelected("FunTime")) {
            if (needsAuraUseRotation() || !advanceWindTurn()) return;
        }
        windThrowRequested = false;
        windAwaitingUse = true;
        windThrowDeadline = now + 1500L;
        windGroundedSince = now;
        ScreenWalkInventorySync.swapUseRestore(slot, this::throwWindCharge);
    }

    private boolean advanceWindTurn() {
        if (windTurnPlayer == null) {
            windTurnPlayer = mc.player;
            windTurnStartPitch = mc.player.getPitch();
            windTurnAppliedPitch = windTurnStartPitch;
        }
        if (Math.abs(mc.player.getPitch() - windTurnAppliedPitch) > 1.0F) {
            cancelWindThrow("поворот прерван движением камеры");
            return false;
        }
        if (windTurnLastTick == mc.player.age) return false;
        if (windTurnSteps == 2) return true;
        windTurnLastTick = mc.player.age;
        windTurnSteps++;
        windTurnAppliedPitch = MathHelper.lerp(windTurnSteps * 0.5F, windTurnStartPitch, 90.0F);
        mc.player.setPitch(windTurnAppliedPitch);
        return false;
    }

    private void restoreWindTurn() {
        if (windTurnPlayer == null || windTurnReturnAt < 0 || mc.player.age < windTurnReturnAt) return;
        if (Math.abs(mc.player.getPitch() - windTurnAppliedPitch) > 1.0F) {
            clearWindTurn(false);
            return;
        }
        if (mc.player.age > windTurnReturnAt) {
            clearWindTurn(true);
        } else {
            windTurnAppliedPitch = MathHelper.lerp(0.5F, 90.0F, windTurnStartPitch);
            mc.player.setPitch(windTurnAppliedPitch);
        }
    }

    private void clearWindTurn(boolean restorePitch) {
        if (restorePitch && windTurnPlayer != null && windTurnPlayer == mc.player
                && Math.abs(windTurnPlayer.getPitch() - windTurnAppliedPitch) <= 1.0F) {
            windTurnPlayer.setPitch(windTurnStartPitch);
        }
        windTurnPlayer = null;
        windTurnLastTick = -1;
        windTurnReturnAt = -1;
        windTurnSteps = 0;
    }

    private void tickCameraWindThrow(long now) {
        if (windCameraAwaitingUse && now > windCameraUseDeadline) {
            windCameraAwaitingUse = false;
            PlayerInventoryUtil.notifyUseFail(Items.WIND_CHARGE, "Wind Charge", "бросок сорвался");
        }
        if (windCameraThrowDeadline == 0L) return;
        if (windChargeUnderSelf.isValue()) {
            windCameraThrowDeadline = 0L;
            return;
        }
        Slot slot = PlayerInventoryUtil.getSlot(Items.WIND_CHARGE);
        if (slot == null) {
            windCameraThrowDeadline = 0L;
            PlayerInventoryUtil.notifyUseFail(Items.WIND_CHARGE, "Wind Charge", "нет в инвентаре");
            return;
        }
        boolean cooling = PlayerInventoryUtil.isCoolingDown(slot.getStack());
        if (now > windCameraThrowDeadline) {
            windCameraThrowDeadline = 0L;
            if (cooling) {
                PlayerInventoryUtil.notifyCooldown(Items.WIND_CHARGE, "Wind Charge");
            } else {
                PlayerInventoryUtil.notifyUseFail(Items.WIND_CHARGE, "Wind Charge", "не вышло кинуть");
            }
            return;
        }
        if (cooling || !mc.player.isOnGround() || now - windGroundedSince < 40L
                || PlayerInventoryComponent.isInventoryActionBusy()) return;
        windCameraThrowDeadline = 0L;
        windCameraAwaitingUse = true;
        windCameraUseDeadline = now + 1500L;
        windGroundedSince = now;
        ScreenWalkInventorySync.swapUseRestore(slot, this::throwCameraWindCharge);
    }

    private void throwCameraWindCharge() {
        if (!windCameraAwaitingUse) return;
        windCameraAwaitingUse = false;
        if (!isState() || mc.player == null) return;
        if (!mc.player.isOnGround()) {
            if (windCameraRetries++ < 2) {
                windCameraThrowDeadline = System.currentTimeMillis() + 1500L;
            } else {
                PlayerInventoryUtil.notifyUseFail(Items.WIND_CHARGE, "Wind Charge", "не на земле");
            }
            return;
        }
        interactWindCharge(sentAngle());
    }

    private void throwWindCharge() {
        if (!isState() || mc.player == null || mc.world == null || !windAwaitingUse) return;
        if (ServerUtil.isSpookyTime() && !hasWindChargeClearance()) {
            cancelWindThrow("сверху блоки");
            return;
        }
        if (!mc.player.isOnGround()) {
            windAwaitingUse = false;
            clearWindTurn(true);
            if (windRetries++ < 2) {
                windThrowRequested = true;
                windThrowDeadline = System.currentTimeMillis() + 1500L;
            } else {
                PlayerInventoryUtil.notifyUseFail(Items.WIND_CHARGE, "Wind Charge", "не на земле");
            }
            return;
        }
        if (windTurnPlayer != null) {
            if (mc.player != windTurnPlayer || Math.abs(mc.player.getPitch() - 90.0F) > 1.0F) {
                cancelWindThrow("камера больше не направлена под ноги");
                return;
            }
            windUseInProgress = true;
            try {
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            } finally {
                windUseInProgress = false;
            }
            if (windAwaitingUse) cancelWindThrow("не вышло кинуть");
            return;
        }
        interactWindCharge(getUnderfootWindChargeAngle());
    }

    private void warnWindSurface() {
        var player = mc.player;
        String reason = null;
        if (player.isTouchingWater() || player.isInLava()) {
            reason = "в жидкости подброс будет слабым";
        } else if (mc.world.getBlockState(player.getBlockPos()).isOf(Blocks.COBWEB)) {
            reason = "паутина погасит подброс";
        } else if (mc.world.getBlockState(BlockPos.ofFloored(player.getX(), player.getY() - 0.1D, player.getZ())).isOf(Blocks.HONEY_BLOCK)) {
            reason = "мёд режет прыжок";
        } else if (mc.world.isSpaceEmpty(player, player.getBoundingBox().stretch(0.0D, 3.0D, 0.0D))
                && !mc.world.isSpaceEmpty(player, player.getBoundingBox().stretch(0.0D, 12.0D, 0.0D))) {
            reason = "потолок ниже 12 блоков";
        }
        if (reason != null) PlayerInventoryUtil.notifyUseFail(Items.WIND_CHARGE, "Wind Charge", reason, true);
    }

    private void updateWindLog() {
        if (!windLogActive) return;
        double y = mc.player.getY();
        windLogPeakY = Math.max(windLogPeakY, y);
        windLogTicks++;
        boolean falling = y < windLogPeakY - 0.5D;
        boolean landed = windLogTicks > 25 && mc.player.isOnGround();
        if (!falling && !landed && windLogTicks <= 100) return;
        windLogActive = false;
        if (!windChargeDebug.isValue()) return;
        String explosion = windLogLatency >= 0 ? "взрыв через " + windLogLatency + " т." : "взрыв не пришёл";
        String jump = windLogJump >= 0 ? "прыжок на " + windLogJump + " т." : "без прыжка";
        String height = String.format(java.util.Locale.ROOT, "%.1f", windLogPeakY - windLogBaseY);
        mc.inGameHud.getChatHud().addMessage(QuickLogger.clientMessage(
                Text.literal("Wind Charge: " + explosion + ", " + jump + ", высота " + height)));
    }

    private void cancelWindThrow(String reason) {
        windThrowRequested = false;
        windAwaitingUse = false;
        clearWindTurn(true);
        PlayerInventoryUtil.notifyUseFail(Items.WIND_CHARGE, "Wind Charge", reason);
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) {
            windThrowRequested = false;
            windAwaitingUse = false;
            windJumpDelayTicks = -1;
            windUseTick = -1;
            windLogActive = false;
            return;
        }
        if (PlayerIntersectionUtil.isKey(expBind)) {
            if (PlayerInventoryComponent.isInventoryActionBusy()) return;
            AutoTool autoTool = Instance.get(AutoTool.class);
            if (autoTool != null && autoTool.isHoldingTool()) return;
            if (PlayerInventoryUtil.notifyCooldown(Items.EXPERIENCE_BOTTLE, expBind.getName(), true)) return;
            Slot slot = PlayerInventoryUtil.getSlot(Items.EXPERIENCE_BOTTLE);
            if (slot == null) {
                if (mc.player.getMainHandStack().getItem() != Items.EXPERIENCE_BOTTLE) {
                    PlayerInventoryUtil.notifyUseFail(Items.EXPERIENCE_BOTTLE, expBind.getName(), "нет в инвентаре", true);
                }
                return;
            }

            Angle throwAngle = AngleUtil.pitch(90);
            RotationController.INSTANCE.rotateTo(throwAngle, new RotationConfig(true, false), TaskPriority.HIGH_IMPORTANCE_2, this);
            if (mc.player.getMainHandStack().getItem() != Items.EXPERIENCE_BOTTLE) {
                if (script.isFinished() && stopWatch.every(250)) {
                    int hotbarSlot = mc.player.getInventory().getSelectedSlot();
                    var player = mc.player;
                    ItemStack original = player.getMainHandStack().copy();
                    boolean bundled = PlayerInventoryUtil.isBundleBackedSlot(slot);
                    ScreenWalkInventorySync.swapSlot(slot, hotbarSlot, true, null);
                    script.cleanup().addTickStep(0, () -> {
                        if (mc.player != player) return;
                        if (bundled) {
                            ScreenWalkInventorySync.swapSlot(slot, hotbarSlot, true, null);
                            return;
                        }
                        Slot source = PlayerInventoryUtil.resolveSlot(slot);
                        if (source != null && PlayerInventoryUtil.matchesSwapStack(source.getStack(), original)) {
                            ScreenWalkInventorySync.swapSlot(source, hotbarSlot, true, null);
                        } else {
                            PlayerInventoryUtil.notifyUseFail(Items.EXPERIENCE_BOTTLE, expBind.getName(),
                                    "не удалось вернуть предмет на место — слот занят");
                        }
                    }, () -> !PlayerInventoryComponent.isInventoryActionBusy());
                }
            } else {
                Angle previousAngle = RotationController.getForcedInteractAngle();
                RotationController.setForcedInteractAngle(throwAngle);
                try {
                    PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND, throwAngle);
                } finally {
                    RotationController.setForcedInteractAngle(previousAngle);
                }
                stopWatch.reset();
            }
        } else if (!script.isFinished()) {
            script.update();
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend() && mc.player != null && windUseInProgress
                && event.getPacket() instanceof PlayerInteractItemC2SPacket) {
            windAwaitingUse = false;
            int delay = windChargeJump.isValue() ? 1 : -1;
            if (windTurnPlayer == mc.player) windTurnReturnAt = mc.player.age + (delay >= 0 ? 2 : 1);
            windUseTick = mc.player.age;
            windJumpDelayTicks = delay;
            windLogJump = delay;
            windLogLatency = -1;
            windLogTicks = 0;
            windLogBaseY = mc.player.getY();
            windLogPeakY = windLogBaseY;
            windLogActive = true;
            return;
        }
        if (event.isReceive() && mc.player != null && windUseTick >= 0
                && event.getPacket() instanceof ExplosionS2CPacket explosion
                && explosion.center().squaredDistanceTo(mc.player.getEntityPos()) <= 16.0D) {
            int elapsed = mc.player.age - windUseTick;
            windUseTick = -1;
            if (elapsed >= 1 && elapsed <= 20) {
                windLogLatency = elapsed;
            }
        }
    }

    @EventHandler(Priority.LOWEST)
    public void onInput(InputEvent event) {
        if (windChargeJumpInput) {
            PlayerInventoryComponent.setAutomatedJump(false);
            windChargeJumpInput = false;
        }
        if (windThrowRequested && !windCooling || windAwaitingUse || windJumpDelayTicks > 0) {
            event.setJumping(false);
        }
        if (windAwaitingUse || windJumpDelayTicks > 0
                || ServerUtil.isSpookyTime() && windThrowRequested && !windCooling) {
            event.setDirectional(false, false, false, false);
            if (ServerUtil.isSpookyTime()) {
                spookyStoppedInputs++;
                event.setSprinting(false);
                mc.player.setSprinting(false);
            }
        }
        if (windJumpDelayTicks == 0 && mc.player != null) {
            windJumpDelayTicks = -1;
            mc.player.jumpingCooldown = 0;
            event.setJumping(true);
            windChargeJumpInput = true;
            PlayerInventoryComponent.setAutomatedJump(true);
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (pendingUseSlot == null || pendingUseAngle == null) return;
        if (event.getType() == EventType.PRE && ++pendingUseWaitTicks > 40) {
            if (!pendingUseScheduled) {
                PlayerInventoryUtil.notifyUseFail(pendingUseSlot.getStack(), null, "не удалось повернуться для броска");
            }
            clearPendingUse();
            return;
        }

        if (!pendingUseScheduled && pendingUseSlot.getStack() != null) {
            Item item = pendingUseSlot.getStack().getItem();
            if (PlayerInventoryUtil.notifyCooldown(item, item == Items.WIND_CHARGE ? "Wind Charge" : "Ender Pearl")) {
                clearPendingUse();
                return;
            }
        }

        RotationController.INSTANCE.rotateTo(
                pendingUseAngle,
                1,
                pendingUseMoveCorrection
                        ? windChargeRotation
                        : new RotationConfig(false, true),
                TaskPriority.CRITICAL_FOR_USER_PROTECTION,
                this
        );

        if (event.getType() == EventType.POST && !pendingUseScheduled
                && !PlayerInventoryComponent.isInventoryActionBusy()) {
            float pitchError = Math.abs(RotationController.INSTANCE.getRotation().getPitch() - pendingUseAngle.getPitch());
            float sentPitchError = Math.abs(RotationController.INSTANCE.getServerAngle().getPitch() - pendingUseAngle.getPitch());
            if (pitchError <= 5.0F && sentPitchError <= 5.0F) {
                pendingUseScheduled = true;
                Slot slot = pendingUseSlot;
                Angle angle = pendingUseAngle;
                ScreenWalkInventorySync.swapUseRestore(slot, () -> {
                    try {
                        if (!isState() || pendingUseSlot == null || mc.player == null) return;
                        interactItem(angle);
                    } finally {
                        pendingUseClearAfterMotion = true;
                    }
                });
            }
        }
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent event) {
        if (pendingUseClearAfterMotion && !pendingUseMoveCorrection) {
            clearPendingUse(true);
        }
    }

    public void swapAndUse(KeyBind bind) {
        boolean queuedWind = bind.item == Items.WIND_CHARGE && windChargeUnderSelf.isValue();
        if (!queuedWind && PlayerInventoryUtil.notifyCooldown(bind.item, bind.setting.getName())) return;
        Slot targetSlot = PlayerInventoryUtil.getSlot(bind.item);
        if (targetSlot == null) {
            PlayerInventoryUtil.notifyUseFail(bind.item, bind.setting.getName(), "нет в инвентаре");
            return;
        }
        if (bind.item == Items.WIND_CHARGE) {
            useWindCharge(targetSlot);
            return;
        }

        Angle useAngle = getUseAngle(bind);
        if (bind.item == Items.ENDER_PEARL) {
            usePearlSlot(targetSlot, useAngle);
        } else {
            useSlot(targetSlot, useAngle);
        }
    }

    private Angle getUnderfootWindChargeAngle() {
        return new Angle(mc.player.getYaw(), 90.0F);
    }

    private Angle getUseAngle(KeyBind bind) {
        if (bind.item == Items.WIND_CHARGE && windChargeUnderSelf.isValue()) {
            return getUnderfootWindChargeAngle();
        }
        return AngleUtil.cameraAngle();
    }

    private void useWindCharge(Slot targetSlot) {
        if (targetSlot == null) return;
        if (!windChargeUnderSelf.isValue()) {
            if (windCameraAwaitingUse) return;
            if (windCameraThrowDeadline == 0L) windCameraRetries = 0;
            windCameraThrowDeadline = System.currentTimeMillis() + 1500L;
            return;
        }

        if (windAwaitingUse || windJumpDelayTicks >= 0 || windTurnReturnAt >= 0) return;
        windThrowDeadline = System.currentTimeMillis() + 1500L;
        if (windThrowRequested) return;
        windThrowRequested = true;
        spookyStoppedInputs = 0;
        windRetries = 0;
        windCooling = PlayerInventoryUtil.isCoolingDown(targetSlot.getStack());
        warnWindSurface();
    }

    private void useSlot(Slot slot, Angle angle) {
        if (slot.getStack() != null && PlayerInventoryUtil.notifyCooldown(slot.getStack(), slot.getStack().getItem().getName().getString())) return;
        ScreenWalkInventorySync.swapUseRestore(slot, () -> interactItem(angle));
    }

    private void usePearlSlot(Slot slot, Angle angle) {
        if (PlayerInventoryUtil.notifyCooldown(slot != null ? slot.getStack() : Items.ENDER_PEARL.getDefaultStack(), "Ender Pearl")) return;
        if (!needsAuraUseRotation()) {
            ScreenWalkInventorySync.swapUseRestore(slot, () -> interactItem(angle));
            return;
        }
        if (pendingUseSlot != null) {
            PlayerInventoryUtil.notifyUseFail(slot.getStack(), "Ender Pearl", "ещё выполняется предыдущий бросок");
            return;
        }
        pendingUseSlot = slot;
        pendingUseAngle = angle;
        pendingUseScheduled = false;
        pendingUseMoveCorrection = false;
        pendingUseWaitTicks = 0;
        RotationController.INSTANCE.rotateTo(
                pendingUseAngle,
                1,
                new RotationConfig(false, true),
                TaskPriority.CRITICAL_FOR_USER_PROTECTION,
                this
        );
    }

    private void interactWindCharge(Angle angle) {
        windUseInProgress = true;
        try {
            interactItemRaw(angle);
        } finally {
            windUseInProgress = false;
        }
    }

    private void interactItem(Angle requested) {
        interactItemRaw(sentAngle());
    }

    private Angle sentAngle() {
        return RotationController.INSTANCE.getRotation();
    }

    private void interactItemRaw(Angle angle) {
        RotationController.setForcedInteractAngle(angle);
        try {
            PlayerIntersectionUtil.interactItem(Hand.MAIN_HAND, angle);
        } finally {
            RotationController.setForcedInteractAngle(null);
        }
    }

    private void clearPendingUse() {
        clearPendingUse(true);
    }

    private void clearPendingUse(boolean releaseRotation) {
        pendingUseSlot = null;
        pendingUseAngle = null;
        pendingUseScheduled = false;
        pendingUseClearAfterMotion = false;
        pendingUseMoveCorrection = false;
        pendingUseWaitTicks = 0;
        if (releaseRotation) {
            RotationController.INSTANCE.release(this);
        }
    }

    @Override
    public void deactivate() {
        ScreenWalkInventorySync.whenIdle(script::update);
        clearPendingUse();
        clearWindTurn(true);
        windThrowRequested = false;
        windAwaitingUse = false;
        windCameraThrowDeadline = 0L;
        windCameraAwaitingUse = false;
        windJumpDelayTicks = -1;
        windUseTick = -1;
        windCooling = false;
        windLogActive = false;
        windChargeJumpInput = false;
        PlayerInventoryComponent.setAutomatedJump(false);
    }

    private boolean needsAuraUseRotation() {
        Aura aura = Aura.getInstance();
        return aura != null && aura.isState() && aura.getTarget() != null;
    }

    public boolean isExperienceSwapActive() {
        return !script.isFinished();
    }
    public boolean isThrowBusy() {
        return isState() && (pendingUseSlot != null || !script.isFinished()
                || windThrowRequested || windAwaitingUse);
    }

    public boolean isSilentWindChargeActive() {
        return isState() && (windThrowRequested || windAwaitingUse);
    }
    public boolean isSpookyWindChargeActive() {
        return ServerUtil.isSpookyTime() && isSilentWindChargeActive();
    }

    public boolean isSpookyWindChargeMovementSuppressed() {
        return isState() && ServerUtil.isSpookyTime()
                && (windAwaitingUse || windThrowRequested && !windCooling || windJumpDelayTicks > 0);
    }

    public void scheduleSpookyWindChargeJump() {
        if (windChargeJump.isValue()) windJumpDelayTicks = 1;
    }

    public record KeyBind(Item item, BindSetting setting, BooleanSettable draw) {}
}
