package ru.recoin.implement.features.modules.combat;

import net.minecraft.entity.attribute.EntityAttributes;
import ru.recoin.api.event.types.Priority;
import net.minecraft.util.math.Vec3d;
import com.mojang.blaze3d.vertex.VertexFormat;

import ru.recoin.common.util.render.LegacyRenderSystem;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import ru.recoin.compat.render.ShaderProgramKeys;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import ru.recoin.api.system.shape.ShapeProperties;
import net.minecraft.client.render.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.MaceItem;
import net.minecraft.item.TridentItem;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Pair;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import org.joml.Matrix4f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.common.util.entity.EntityCompat;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.item.VortexTalismanMatcher;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.core.Main;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.combat.TargetPositionFreeze.Mode;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackHandler;
import ru.recoin.implement.features.modules.combat.killaura.attack.AttackPerpetrator;
import ru.recoin.implement.features.modules.combat.killaura.attack.ShardWallBypass;
import ru.recoin.implement.features.modules.combat.killaura.rotation.*;
import ru.recoin.implement.features.modules.combat.killaura.rotation.ai.NeuroRotation;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.*;
import ru.recoin.implement.features.modules.combat.killaura.rotation.frame.*;
import ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeCombat;
import ru.recoin.implement.features.modules.movement.AirStuck;
import ru.recoin.implement.features.modules.movement.ElytraTarget;
import ru.recoin.implement.features.modules.combat.killaura.target.TargetSelector;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.Comparator;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.*;
import ru.recoin.implement.features.modules.movement.ElytraTarget;
import ru.recoin.implement.features.modules.combat.killaura.target.TargetSelector;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.StreamSupport;

@Setter
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Aura extends Module {
    FunTimeCombat funTimeCombat = new FunTimeCombat();
    public static Aura getInstance() {
        return Instance.get(Aura.class);
    }

    TargetSelector targetSelector = new TargetSelector();
    PointFinder pointFinder = new PointFinder();
    @NonFinal
    LivingEntity target, lastTarget;
    @NonFinal
    String cachedSmoothModeName;
    @NonFinal
    AngleSmoothMode cachedSmoothMode;
    ShardWallBypass wallBypass = new ShardWallBypass();

    ValueSetting attackDistance = new ValueSetting("Attack Distance", "Maximum attack distance")
            .setValue(3.0F).range(0.1F, 6.0F).step(0.1F);

    ValueSetting extraAimDistance = new ValueSetting("Extra Aim Distance", "Additional distance for target aiming")
            .setValue(0.5F).range(0.0F, 3.0F).step(0.1F);

    MultiSelectSetting targetType = new MultiSelectSetting("Target Type", "Entity types; Naked Player includes players without armor")
            .value("Players", "Mobs", "Animals", "Friends", "Naked Player").selected("Players");

    SelectSetting priority = new SelectSetting("Priority", "Target selection priority")
            .value("Distance", "FOV", "Health", "Armor").selected("FOV");

    MultiSelectSetting attackSetting = new MultiSelectSetting("Attack Setting", "Allows you to customize the attack")
            .value("Only Critical", "Crits Only Space", "Break Shield", "UnPress Shield", "No Attack When Eat",
                    "No Attack In Containers", "Only Weapon", "Ignore The Walls", "Wall Bypass")
            .selected("Only Critical", "Break Shield", "No Attack When Eat", "No Attack In Containers");
    BooleanSetting fullMaceCooldown = new BooleanSetting("Full Mace Cooldown",
            "Wait for full mace attack cooldown outside AirStuck").setValue(false);
    BooleanSetting onlyThroughPartialBlocks = new BooleanSetting("Only Through Partial Blocks",
            "Allows attacks only through non-full blocks while Ignore The Walls is enabled")
            .setValue(false).visible(() -> attackSetting.isSelected("Ignore The Walls"));
    BooleanSetting wallBypassFullBlocksOnly = new BooleanSetting("Wall Bypass Full Blocks Only",
            "Limits Wall Bypass to blocks with full outline and collision shapes")
            .setValue(true).visible(() -> attackSetting.isSelected("Wall Bypass"));

    BooleanSetting randomizeHits = new BooleanSetting("Рандомизировать удары", "Рандомизация высоты падения для критов")
            .setValue(false);

    SelectSetting correctionType = new SelectSetting("Correction Type", "Selects the type of correction")
            .value("Free", "Focused", "Target").selected("Focused");

    GroupSetting correctionGroup = new GroupSetting("Move correction", "Prevents detection by movement sensitive anti-cheats")
            .settings(correctionType).setValue(true);

    SelectSetting pvpMode = new SelectSetting("PvP Mode", "Combat attack style")
            .value("1.9", "1.8").selected("1.9");

    ValueSetting minCps = new ValueSetting("Min CPS", "Minimum CPS in 1.8 mode")
            .setValue(10.0F).range(1.0F, 20.0F).step(1.0F).visible(() -> pvpMode.isSelected("1.8"));

    ValueSetting maxCps = new ValueSetting("Max CPS", "Maximum CPS in 1.8 mode")
            .setValue(14.0F).range(1.0F, 20.0F).step(1.0F).visible(() -> pvpMode.isSelected("1.8"));

    SelectSetting aimMode = new SelectSetting("Rotation Type", "Allows you to select the rotation type")
            .value("FunTime", "ReallyWorld", "Polar", "Snap", "eblan", "Smooth", SpookyTestSmoothMode.NAME,
                    "HVH", "Custom", "AI", "Shard", "Legit / Funtime")
            .selected("FunTime");

    ValueSetting legitSpeed = new ValueSetting("Legit Speed", "Скорость наводки, градусов в секунду")
            .setValue(110.0F).range(35.0F, 240.0F).step(1.0F).visible(() -> aimMode.isSelected("Legit / Funtime"));

    LegitFuntimeRotation legitRotation = new LegitFuntimeRotation();


    @lombok.experimental.NonFinal int customPointIndex;
    @lombok.experimental.NonFinal long customPointNextSwitch;
    @lombok.experimental.NonFinal long customPointLastTime;
    @lombok.experimental.NonFinal Vec3d customPointCurrent;
    SelectSetting customPointMode = customSelect("Point Mode", "Multipoint", "Multipoint", "Center", "Eyes", "Closest");
    ValueSetting customYawSpeedMin = customValue("Yaw Speed Min", 35.0F, 0.0F, 200.0F, 1.0F);
    ValueSetting customYawSpeedMax = customValue("Yaw Speed Max", 55.0F, 0.0F, 200.0F, 1.0F);
    ValueSetting customPitchSpeedMin = customValue("Pitch Speed Min", 6.0F, 0.0F, 200.0F, 1.0F);
    ValueSetting customPitchSpeedMax = customValue("Pitch Speed Max", 12.0F, 0.0F, 200.0F, 1.0F);
    ValueSetting customAttackYawSpeed = customValue("Attack Yaw Speed", 65.0F, 0.0F, 240.0F, 1.0F);
    ValueSetting customAttackPitchSpeed = customValue("Attack Pitch Speed", 22.0F, 0.0F, 240.0F, 1.0F);
    ValueSetting customYawRandom = customValue("Yaw Random", 4.0F, 0.0F, 20.0F, 0.1F);
    ValueSetting customPitchRandom = customValue("Pitch Random", 3.0F, 0.0F, 20.0F, 0.1F);
    ValueSetting customOscillateX = customValue("Oscillate X", 0.2F, 0.0F, 1.0F, 0.01F);
    ValueSetting customOscillateY = customValue("Oscillate Y", 0.12F, 0.0F, 1.0F, 0.01F);
    ValueSetting customOscillateSpeed = customValue("Oscillate Speed", 1.0F, 0.2F, 3.0F, 0.1F);
    ValueSetting customSidePointOffset = customValue("Side Point Offset", 0.0F, 0.0F, 0.6F, 0.01F);
    ValueSetting customReturnSpeed = customValue("Return Speed", 30.0F, 5.0F, 120.0F, 1.0F);
    BooleanSetting customMoveHead = customBoolean("Move Head", false);
    SelectSetting customPointCycle = customSelect("Multipoint Mode", "Cycle", "Cycle", "Closest", "Random");
    ValueSetting customPointDwell = customValue("Point Dwell", 0.9F, 0.1F, 3.0F, 0.1F);
    SelectSetting customPitchFollow = customSelect("Pitch Follow", "Smooth", "Smooth", "Static", "Locked");
    ValueSetting customYawOffset = customValue("Yaw Offset", 0.0F, -30.0F, 30.0F, 0.1F);
    ValueSetting customPitchOffset = customValue("Pitch Offset", 0.0F, -30.0F, 30.0F, 0.1F);
    ValueSetting customPitchMin = customValue("Pitch Min", -90.0F, -90.0F, 0.0F, 1.0F);

    ValueSetting customPitchMax = customValue("Pitch Max", 90.0F, 0.0F, 90.0F, 1.0F);
    ValueSetting customHeadLead = customValue("Head Lead", 0.0F, 0.0F, 0.6F, 0.01F);
    ValueSetting customOverlayLerp = customValue("Overlay Lerp", 0.35F, 0.05F, 1.0F, 0.01F);
    ValueSetting customOverlayAimSpeed = customValue("Overlay Aim Speed", 1.0F, 0.2F, 3.0F, 0.1F);
    ValueSetting customPointSwitchSpeed = customValue("Point Switch Speed", 1.0F, 0.1F, 3.0F, 0.1F);
    BooleanSetting customLookAway = customBoolean("Look Away", false);
    ValueSetting customLookAwayAngle = customValue("Look Away Angle", 80.0F, 0.0F, 90.0F, 1.0F);
    ValueSetting customLookAwayInterval = customValue("Look Away Interval", 5.0F, 1.5F, 15.0F, 0.1F);

    BooleanSetting cameraRotation = new BooleanSetting("Camera Rotation", "Applies aura rotations to your camera")
            .setValue(false);

    public final BooleanSetting maxDamage = new BooleanSetting("Max Damage",
            "Берёт сферу или талисман с наибольшим уроном во вторую руку перед ударом и сразу возвращает прежний предмет")
            .setValue(false);

    BindSetting vortexBind = new BindSetting("Вихрь", "Берет талисман Вихря во вторую руку");

    BooleanSetting freezePosition = new BooleanSetting("Замораживать позицию",
            "Замораживает цель в пределах 3 блоков и отпускает при смещении на 5 блоков от замороженной позиции");
    @Getter(AccessLevel.NONE)
    TargetPositionFreeze targetPositionFreeze = new TargetPositionFreeze();

    SelectSetting sprintResetMode = new SelectSetting("Sprint Reset", "Selects sprint reset behavior before attack")
            .value("Off", "Legit", "Packet", "Fast")
            .selected("Legit").visible(() -> !aimMode.isSelected("FunTime"));

    SelectSetting swingMode = new SelectSetting("Swing", "Sword swing animation on attack")
            .value("Default", "Smooth")
            .selected("Smooth");

    public final BooleanSetting otvodka = new BooleanSetting("Aim Reset",
            "Плавный отвод прицела после окончания атаки")
            .setValue(true).visible(() -> !aimMode.isSelected("FunTime"));

    ru.recoin.api.feature.module.setting.implement.ButtonSetting rotationBuilder = new ru.recoin.api.feature.module.setting.implement.ButtonSetting("Настроить ротацию", "Открывает конструктор ротаций")
            .setButtonName("Открыть")
            .setRunnable(() -> mc.setScreen(new ru.recoin.implement.screens.rotation.RotationBuilderScreen()))
            .visible(() -> aimMode.isSelected("Custom"));

    public Aura() {
        super("Attack Aura", ModuleCategory.COMBAT);

        setup(targetType, priority, aimMode, rotationBuilder, legitSpeed, attackDistance, extraAimDistance,
                pvpMode, minCps, maxCps,
                attackSetting, fullMaceCooldown, onlyThroughPartialBlocks, wallBypassFullBlocksOnly, randomizeHits, correctionGroup,
                customPointMode,
                customYawSpeedMin, customYawSpeedMax, customPitchSpeedMin, customPitchSpeedMax,
                customAttackYawSpeed, customAttackPitchSpeed, customYawRandom, customPitchRandom,
                customOscillateX, customOscillateY, customOscillateSpeed, customSidePointOffset,
                customReturnSpeed, customMoveHead, customPointCycle, customPointDwell, customPitchFollow,
                customYawOffset, customPitchOffset, customPitchMin, customPitchMax, customHeadLead,
                customOverlayLerp, customOverlayAimSpeed, customPointSwitchSpeed,
                customLookAway, customLookAwayAngle, customLookAwayInterval,
                cameraRotation, maxDamage, vortexBind, freezePosition, sprintResetMode, swingMode, otvodka);
    }

    private ValueSetting customValue(String name, float value, float min, float max, float step) {
        return new ValueSetting(name, "Custom rotation setting").setValue(value).range(min, max).step(step)
                .visible(() -> false);
    }

    private SelectSetting customSelect(String name, String selected, String... values) {
        return new SelectSetting(name, "Custom rotation setting").value(values).selected(selected)
                .visible(() -> false);
    }

    private BooleanSetting customBoolean(String name, boolean value) {
        return new BooleanSetting(name, "Custom rotation setting").setValue(value)
                .visible(() -> false);
    }

    @Override
    public void activate() {
        super.activate();
        funTimeCombat.reset();
        if (cachedSmoothMode instanceof FunTimeSmoothMode funTime) funTime.reset();
        if (cachedSmoothMode instanceof ShardSecretRotation) cachedSmoothMode = null;
        wallBypass.reset();
        rotationHoldTarget = null;
        rotationHoldStartedAt = 0L;
        target = null;
        lastTarget = null;
        targetSelector.resetFovLock();
    }

    @Override
    public void deactivate() {
        funTimeCombat.reset();
        Main.getInstance().getAttackPerpetrator().getAttackHandler().restoreDamageAccessory();
        wallBypass.reset();
        if (cachedSmoothMode instanceof FrameStepSmoothMode frameMode) frameMode.resetState();
        rotationHoldTarget = null;
        rotationHoldStartedAt = 0L;
        if (!aimMode.isSelected("FunTime") && !otvodka.isValue()) {
            if (target != null || (RotationController.INSTANCE.getRotation() != null && RotationController.INSTANCE.getCurrentAngle() != null)) {
                teleportCameraToLastHit();
            }
            RotationController.INSTANCE.clear();
            RotationController.INSTANCE.setRotation(null);
        }
        targetSelector.releaseTarget();
        target = null;
        lastTarget = null;
        Main.getInstance().getAttackPerpetrator().getAttackHandler().clearPacketSprintReset();
        Main.getInstance().getAttackPerpetrator().getAttackHandler().clearFastSprintReset();
        super.deactivate();
    }

    @Override
    public void setState(boolean enabled) {
        if (!enabled) targetPositionFreeze.release(true);
        super.setState(enabled);
    }

    private Mode getTargetPositionFreezeMode() {
        if (!isState()) return Mode.OFF;
        if (freezePosition.isValue()) return Mode.AURA;
        AirStuck airStuck = AirStuck.getInstance();
        return airStuck != null && airStuck.isOldPositionActive() ? Mode.AIR_STUCK : Mode.OFF;
    }

    boolean isHoldingTargetPosition(Entity entity) {
        return getTargetPositionFreezeMode() != Mode.OFF && targetPositionFreeze.isHolding(entity);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        targetPositionFreeze.release(false);
    }

    public void onVortexKey(KeyEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null
                || !event.isKeyDown(vortexBind.getKey(), event.screen() == null || event.screen() instanceof InventoryScreen)) {
            return;
        }
        ScreenWalkInventorySync.whenIdle(this::equipVortexTalisman);
    }

    private void equipVortexTalisman() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null
                || (mc.currentScreen != null && !(mc.currentScreen instanceof InventoryScreen))
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()
                || VortexTalismanMatcher.matches(mc.player.getOffHandStack())) return;

        var slot = PlayerInventoryUtil.getSlot(candidate -> candidate.inventory == mc.player.getInventory()
                && candidate.getIndex() >= 0 && candidate.getIndex() < 36
                && VortexTalismanMatcher.matches(candidate.getStack()));
        if (slot != null) {
            ScreenWalkInventorySync.swapHand(slot, Hand.OFF_HAND, true);
        }
    }

    private boolean ignoreWalls() {
        return attackSetting.isSelected("Ignore The Walls") || attackSetting.isSelected("Wall Bypass");
    }

    private boolean partialOnly() {
        return !isWallBypassEnabled() && onlyThroughPartialBlocks.isValue()
                && attackSetting.isSelected("Ignore The Walls");
    }

    private boolean isWallBypassEnabled() {
        return attackSetting.isSelected("Wall Bypass");
    }

    @EventHandler(Priority.LOWEST)
    public void onLatePacket(PacketEvent e) {
        wallBypass.onPacket(e, isWallBypassEnabled());
        if (e.isReceive()) targetPositionFreeze.onPacket(e, getTargetPositionFreezeMode());
    }

    @EventHandler(Priority.LOWEST)
    public void onWallBypassSync(ru.recoin.implement.events.player.MotionEvent e) {
        wallBypass.sync(isWallBypassEnabled() && target != null && canAttackWithHeldItem()
                ? getConfig() : null, wallBypassFullBlocksOnly.isValue());
    }

    @EventHandler
    public void onTick(ru.recoin.implement.events.player.TickEvent e) {
        wallBypass.tick(isWallBypassEnabled() && target != null);
        targetPositionFreeze.update(target, getTargetPositionFreezeMode());
    }

    public boolean prepareWallBypass(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        return !isWallBypassEnabled() || wallBypass.prepareAttack(config, wallBypassFullBlocksOnly.isValue());
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (e.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 30) {
            mc.execute(() -> {
                if (mc.world == null) return;
                Entity entity = status.getEntity(mc.world);
                if (entity != null && entity.equals(target) && Hud.getInstance().notificationSettings.isSelected("Break Shield")) {
                    Notifications.getInstance().addList(Text.literal("Сломали щит игроку - ").append(entity.getDisplayName()), 3000);
                }
            });
        }
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent e) {
        if (mc.player == null || mc.world == null) {
            targetSelector.releaseTarget();
            target = null;
            lastTarget = null;
            return;
        }
        ru.recoin.implement.features.modules.misc.ClickAction clickAction = ru.recoin.implement.features.modules.misc.ClickAction.getInstance();
        if (clickAction != null && clickAction.isSpookyWindChargeActive()) return;
        switch (e.getType()) {
            case EventType.PRE -> {
                if (!canAttackWithHeldItem()) {
                    boolean lostTarget = target != null;
                    targetSelector.releaseTarget();
                    target = null;
                    targetPositionFreeze.release(true);
                    Main.getInstance().getAttackPerpetrator().getAttackHandler().clearPacketSprintReset();
                    if (lostTarget) {
                        if (!otvodka.isValue()) teleportCameraToLastHit();
                    }
                    return;
                }
                LivingEntity previousTarget = target;
                target = updateTarget();
                targetPositionFreeze.update(target, getTargetPositionFreezeMode());
                if (target != previousTarget) {
                    rotationHoldTarget = null;
                    rotationHoldStartedAt = 0L;
                }
                if (target != null) {
                    AttackPerpetrator.AttackPerpetratorConfigurable config = getConfig();
                    rotateToTarget(config);
                    lastTarget = target;
                } else {
                    Main.getInstance().getAttackPerpetrator().getAttackHandler().clearPacketSprintReset();
                    if (previousTarget != null) {
                        if (!otvodka.isValue()) teleportCameraToLastHit();
                    }
                }
            }
            case EventType.POST -> {
                Main.getInstance().getAttackPerpetrator().getAttackHandler().updateFastSprintReset(
                        target != null && canAttackWithHeldItem() ? getConfig() : null);
                Render3DUtil.updateTargetEsp();
                if (aimMode.isSelected("FunTime") || !PacketCriticals.isPostMode()) tryPerformAttack();
            }
        }
    }

    @EventHandler
    public void onPostCriticalAttack(ru.recoin.implement.events.player.PostMotionEvent e) {
        if (aimMode.isSelected("FunTime")) return;
        if (mc.player == null || mc.world == null || !PacketCriticals.isPostMode()) return;
        ru.recoin.implement.features.modules.misc.ClickAction clickAction = ru.recoin.implement.features.modules.misc.ClickAction.getInstance();
        if (clickAction != null && clickAction.isSpookyWindChargeActive()) return;
        tryPerformAttack();
    }

    private void tryPerformAttack() {
        if (aimMode.isSelected("FunTime")) {
            if (target != null && canAttackWithHeldItem()) funTimeCombat.attack(this, getConfig());
            return;
        }
        if (aimMode.isSelected("Shard") && getSmoothMode() instanceof ShardSecretRotation shard
                && !shard.isReadyToAttack(target) && !isAirStuckTargetRotationActive()) return;
        if (target != null && canAttackWithHeldItem()
                && (!aimMode.isSelected("AI") || NeuroRotation.isRunning())) {
            Main.getInstance().getAttackPerpetrator().performAttack(getConfig());
        }
    }

    private boolean canAttackWithHeldItem() {
        if (!attackSetting.isSelected("Only Weapon")) {
            return true;
        }
        if (mc.player == null) {
            return false;
        }
        return mc.player.getMainHandStack().isIn(ItemTags.SWORDS)
                || mc.player.getMainHandStack().getItem() instanceof AxeItem
                || mc.player.getMainHandStack().getItem() instanceof MaceItem;
    }

    private LivingEntity updateTarget() {
        TargetSelector.EntityFilter filter = new TargetSelector.EntityFilter(targetType.getSelected());
        if (aimMode.isSelected("FunTime")) {
            return funTimeCombat.selectTarget(this, target, getRotationAimDistance(), filter);
        }
        float currentFov = getCurrentFov();
        targetSelector.searchTargets(mc.world.getEntities(), getAimDistance(), currentFov,
                ignoreWalls(), partialOnly(), priority.getSelected(),
                filter::isValid);
        targetSelector.validateTarget(filter::isValid);
        return targetSelector.getCurrentTarget();
    }

    @NonFinal
    private transient LivingEntity rotationHoldTarget;
    @NonFinal
    private transient long rotationHoldStartedAt;

    public void onRotationAttack(LivingEntity attackedTarget) {
        AuraAttackClock.onAttack();
        if (!isState() || attackedTarget != target) return;
        if (aimMode.isSelected("FunTime")) {
            funTimeCombat.onAttack();
            if (cachedSmoothMode instanceof FunTimeSmoothMode funTime) funTime.onAttack(attackedTarget);
            return;
        }
        if (aimMode.isSelected("eblan") && getSmoothMode() instanceof EblanSmoothMode mode) {
            mode.onAttack(RotationController.INSTANCE.getRotation());
            return;
        }
        if (!aimMode.isSelected("Polar") && !aimMode.isSelected("Snap")) return;
        rotationHoldTarget = attackedTarget;
        rotationHoldStartedAt = System.nanoTime();
    }

    private boolean isRotationHoldActive(long durationMs) {
        return target != null && target == rotationHoldTarget && rotationHoldStartedAt != 0L
                && System.nanoTime() - rotationHoldStartedAt < durationMs * 1_000_000L;
    }

    private void rotateToTarget(AttackPerpetrator.AttackPerpetratorConfigurable config) {
        AttackHandler attackHandler = Main.getInstance().getAttackPerpetrator().getAttackHandler();
        RotationController controller = RotationController.INSTANCE;
        if (cachedSmoothMode instanceof ShardSecretRotation shard) {
            shard.updateAttackWindow(attackHandler, config);
        }
        if (MaceHelper.getInstance().getTargetDistanceBonus() > 0.0F
                && !pointFinder.hasValidPoint(target, getRotationAimDistance(),
                ignoreWalls(), partialOnly())) {
            if (!otvodka.isValue()) teleportCameraToLastHit();
            controller.release(this);
            return;
        }
        Vec3d rotationPoint = config.getAngle().toVector();
        Angle.VecRotation rotation = new Angle.VecRotation(config.getAngle(), rotationPoint);
        RotationConfig rotationConfig = getRotationConfig();
        if (isAirStuckTargetRotationActive()) {
            controller.rotateTo(rotation, target, 1, rotationConfig, TaskPriority.HIGH_IMPORTANCE_1, this);
            return;
        }
        switch (aimMode.getSelected()) {
            case "Snap", "eblan" -> {
                boolean snapHold = aimMode.isSelected("Snap") && isRotationHoldActive(100L);
                if ((attackHandler.isWithinAttackRange(config) && attackHandler.canAttack(config, 1)) || snapHold) {
                    controller.rotateTo(rotation, target, 1, rotationConfig, TaskPriority.HIGH_IMPORTANCE_1, this);
                }
            }
            case "HVH" ->
                    controller.rotateTo(rotation, target, 1, rotationConfig, TaskPriority.HIGH_IMPORTANCE_1, this);
            case "Polar" -> {
                if (attackHandler.isWithinAttackRange(config) && attackHandler.canAttack(config, 5)) {
                    controller.rotateTo(rotation, target, 20, rotationConfig,
                            TaskPriority.HIGH_IMPORTANCE_1, this);
                }
            }
            case "Legit / Funtime" -> controller.release(this);
            case "Custom", "FunTime", "ReallyWorld", "Smooth", "AI" ->
                    controller.rotateTo(rotation, target, 1, rotationConfig, TaskPriority.HIGH_IMPORTANCE_1, this);
            default ->
                    controller.rotateTo(rotation, target, 1, rotationConfig, TaskPriority.HIGH_IMPORTANCE_1, this);
        }
    }

    public boolean isAirStuckTargetRotationActive() {
        if (!isAirStuckFrozen() || target == null || mc.player == null || mc.world == null) return false;
        Vec3d screen = ProjectionUtil.worldSpaceToScreenSpace(target.getBoundingBox().getCenter());
        if (screen.z <= 0.0D || screen.z >= 1.0D) return true;
        double width = mc.getWindow().getScaledWidth();
        double height = mc.getWindow().getScaledHeight();
        double marginX = width * 0.02D;
        double marginY = height * 0.02D;
        return screen.x < -marginX || screen.x > width + marginX
                || screen.y < -marginY || screen.y > height + marginY;
    }

    private boolean isAirStuckFrozen() {
        AirStuck airStuck = AirStuck.getInstance();
        return airStuck != null && airStuck.isFrozen();
    }

    public AttackPerpetrator.AttackPerpetratorConfigurable getConfig() {
        Box targetBox = BackTrack.boundingBox(target);
        AngleSmoothMode smoothMode = getSmoothMode();
        Vec3d pointOffset = smoothMode.randomValue();
        float aimDistance = getRotationAimDistance();
        Pair<Vec3d, Box> computedPoint;
        if (smoothMode instanceof FunTimeSmoothMode funTime) {
            computedPoint = new Pair<>(funTime.aimPoint(target, targetBox, ignoreWalls()), targetBox);
        } else if (aimMode.isSelected("Snap") || aimMode.isSelected("eblan")) {
            computedPoint = pointFinder.computeSnapHitVector(target, aimDistance, AngleUtil.cameraAngle(),
                    ignoreWalls(), partialOnly());
        } else if (aimMode.isSelected("HVH")) {
            computedPoint = new Pair<>(targetBox.getCenter(), targetBox);
        } else if (aimMode.isSelected("Custom")) {
            computedPoint = switch (customPointMode.getSelected()) {
                case "Closest" -> pointFinder.computeSnapHitVector(target, aimDistance, AngleUtil.cameraAngle(),
                        ignoreWalls(), partialOnly());
                case "Center" -> new Pair<>(targetBox.getCenter().add(pointOffset), targetBox);
                case "Eyes" -> new Pair<>(BackTrack.position(target)
                        .add(0.0, MathHelper.clamp(target.getEyeY() - target.getY(), 0.0, target.getHeight()), 0.0).add(pointOffset), targetBox);
                default -> customMultipoint(target, aimDistance, pointOffset);
            };
        } else if (aimMode.isSelected("AI") && NeuroRotation.isRunning()) {
            computedPoint = new Pair<>(targetBox.getCenter(), targetBox);
        } else {
            computedPoint = pointFinder.computeVector(target, aimDistance, RotationController.INSTANCE.getRotation(), pointOffset,
                    ignoreWalls(), partialOnly());
        }
        Vec3d point = computedPoint.getLeft();
        if (target != null) {
            ElytraTarget elytraTarget = ElytraTarget.getInstance();
            if (mc.player != null && mc.player.isGliding() && elytraTarget != null && elytraTarget.isState()) {
                point = point.add(target.getVelocity().multiply(elytraTarget.getPredictionTicks()));
            }
            if (aimMode.isSelected("Custom") && customHeadLead.getValue() > 0.001F) {
                point = point.add(target.getVelocity().multiply(customHeadLead.getValue() * 3.0F));
            }
        }
        Box box = computedPoint.getRight();
        Angle angle = AngleUtil.fromVec3d(point.subtract(Objects.requireNonNull(mc.player).getEyePos()));
        return createAttackConfig(angle, box);
    }

    private AttackPerpetrator.AttackPerpetratorConfigurable createAttackConfig(Angle angle, Box box) {
        List<String> options = new ArrayList<>(attackSetting.getSelected());
        if (aimMode.isSelected("FunTime")) {
            options.remove("Break Shield");
            options.remove("UnPress Shield");
        }
        if (partialOnly()) {
            options.add("Only Through Partial Blocks");
        }
        float attackRange = getAttackDistance();
        return new AttackPerpetrator.AttackPerpetratorConfigurable(target, angle, attackRange, options,
                aimMode, box, sprintResetMode, randomizeHits.isValue(), false, this);
    }

    private float getAimDistance() {
        return getRotationAimDistance() + getMaceAimDistanceBonus();
    }

    private float getRotationAimDistance() {
        ElytraTarget elytraTarget = ElytraTarget.getInstance();
        if (mc.player != null && mc.player.isGliding() && elytraTarget != null && elytraTarget.isState()) {
            return elytraTarget.findRange.getValue();
        }
        return getAttackDistance() + extraAimDistance.getValue();
    }

    private float getMaceAimDistanceBonus() {
        if (mc.player != null && mc.player.isGliding()) {
            return 0.0F;
        }
        return MaceHelper.getInstance().getTargetDistanceBonus();
    }

    private double getFunTimeAimDistance() {
        double velocityExtension = mc.player == null ? 0.0D : mc.player.getVelocity().length() * 3.0D;
        return getAttackDistance() + extraAimDistance.getValue() + velocityExtension;
    }

    public float getAttackDistance() {
        BackTrack backTrack = BackTrack.getInstance();
        return backTrack != null && backTrack.isSync() ? backTrack.getRange() : attackDistance.getValue();
    }

    @EventHandler
    public void onWorldRender(ru.recoin.implement.events.render.WorldRenderEvent event) {
        if (getTargetPositionFreezeMode() != Mode.OFF) targetPositionFreeze.render();
        if (aimMode.isSelected("Legit / Funtime")) {
            if (mc.player != null && target != null && !isAirStuckFrozen()) legitRotation.update(target, legitSpeed.getValue());
            else legitRotation.reset();
        }
    }

    public RotationConfig getRotationConfig() {
        return new RotationConfig(getSmoothMode(), correctionGroup.isValue(), correctionType.isSelected("Free"), correctionType.isSelected("Target"));
    }

    public boolean isTargetCorrectionEnabled() {
        return correctionGroup.isValue() && correctionType.isSelected("Target");
    }
    public AngleSmoothMode getSmoothMode() {
        String selected = aimMode.getSelected();
        String cacheKey = selected;
        if (cachedSmoothMode != null && Objects.equals(cachedSmoothModeName, cacheKey)) {
            return cachedSmoothMode;
        }

        if (cachedSmoothMode instanceof FunTimeSmoothMode funTime) funTime.reset();
        if ("FunTime".equals(selected) || "FunTime".equals(cachedSmoothModeName)) {
            funTimeCombat.reset();
            var handler = Main.getInstance().getAttackPerpetrator().getAttackHandler();
            handler.clearPacketSprintReset();
            handler.clearFastSprintReset(this);
        }

        cachedSmoothModeName = cacheKey;
        cachedSmoothMode = switch (selected) {
            case "FunTime" -> new FunTimeSmoothMode();
            case "ReallyWorld" -> new ReallyWorldSmoothMode();
            case "Polar" -> new PolarSmoothMode();
            case "Snap" -> new SnapSmoothMode();
            case "eblan" -> new EblanSmoothMode();
            case "Smooth" -> new SmoothMode();
            case SpookyTestSmoothMode.NAME -> new SpookyTestSmoothMode();
            case "HVH" -> new HvhSmoothMode();
            case "AI" -> new AiRotationSmoothMode();
            case "Shard" -> new ShardSecretRotation();
            case "Custom" -> new CustomSmoothMode();
            default -> new SnapSmoothMode();
        };
        return cachedSmoothMode;
    }

    public boolean isCameraRotationEnabled() {
        return !isAirStuckFrozen() && (cameraRotation.isValue()
                || (aimMode.isSelected("Custom") && customMoveHead.isValue()));
    }

    public void selectAiRotation() {
        aimMode.setSelected("AI");
        cachedSmoothMode = null;
        cachedSmoothModeName = null;
    }

    public boolean isRenderCameraRotationActive() {
        boolean eblanReset = aimMode.isSelected("eblan")
                && getSmoothMode() instanceof EblanSmoothMode mode
                && mode.hasPendingReset();
        return isState() && cameraRotation.isValue() && !isAirStuckFrozen()
                && (target != null || eblanReset) && mc.player != null && mc.world != null;
    }

    public Angle getRenderCameraRotation(float tickProgress) {
        if (aimMode.isSelected("FunTime") && mc.getNetworkHandler() != null) {
            var look = ((ru.recoin.api.accessor.FunTimeLookAccess) mc.getNetworkHandler().getConnection()).recoin$funTimeLook(System.nanoTime());
            if (look != null) return new Angle(look.yaw(), look.pitch());
        }
        RotationController controller = RotationController.INSTANCE;
        Angle current = controller.getAuraCameraAngle();
        Angle previous = controller.getPreviousAuraCameraAngle();
        if (current == null) return AngleUtil.cameraAngle();
        if (previous == null) return current;

        float progress = MathHelper.clamp(tickProgress, 0.0F, 1.0F);
        return new Angle(
                previous.getYaw() + MathHelper.wrapDegrees(current.getYaw() - previous.getYaw()) * progress,
                MathHelper.lerp(progress, previous.getPitch(), current.getPitch())
        );
    }

    public void notifyRotationAttack() {
        if (aimMode.isSelected("AI")) NeuroRotation.attacked();
    }

    private void teleportCameraToLastHit() {
        if (mc.player == null) return;
        var clickAction = ru.recoin.implement.features.modules.misc.ClickAction.getInstance();
        if (clickAction != null && clickAction.isSpookyWindChargeActive()) return;
        if (RotationController.INSTANCE.getLastRotationProvider() instanceof ru.recoin.implement.features.modules.misc.ClickAction) return;
        if (otvodka.isValue()) return;
        if (aimMode.isSelected("eblan") || aimMode.isSelected("FunTime")) return;

        Angle angle = null;
        if (RotationController.INSTANCE.getRotation() != null) {
            angle = RotationController.INSTANCE.getCurrentAngle();
        }
        if (angle == null) return;

        float yaw = angle.getYaw();
        float pitch = MathHelper.clamp(angle.getPitch(), -90.0F, 90.0F);
        mc.player.setYaw(yaw);
        mc.player.setPitch(pitch);
        mc.player.lastYaw = yaw;
        mc.player.lastPitch = pitch;
        mc.player.headYaw = yaw;
        mc.player.lastHeadYaw = yaw;
        RotationController.INSTANCE.clear();
        RotationController.INSTANCE.setRotation(null);
    }

    public boolean isLegitSprintReset() {
        return !aimMode.isSelected("FunTime") && sprintResetMode.isSelected("Legit");
    }

    public boolean isPacketSprintReset() {
        return !aimMode.isSelected("FunTime") && sprintResetMode.isSelected("Packet");
    }

    public boolean isPolarCritReady() {
        return target != null && Main.getInstance().getAttackPerpetrator().getAttackHandler().canCrit(getConfig(), 0);
    }
    private Pair<Vec3d, Box> customMultipoint(LivingEntity target, float distance, Vec3d offset) {
        if (customPointCycle.isSelected("Closest")) {
            return pointFinder.computeMultiPointVector(target, distance, RotationController.INSTANCE.getRotation(), offset,
                    ignoreWalls(), partialOnly());
        }
        Pair<List<Vec3d>, Box> candidates = pointFinder.generateMultiPointCandidatePoints(target, distance, ignoreWalls(), partialOnly());
        List<Vec3d> points = candidates.getLeft();
        Box box = candidates.getRight();
        if (points.isEmpty()) {
            return pointFinder.computeVector(target, distance, RotationController.INSTANCE.getRotation(), offset,
                    ignoreWalls(), partialOnly());
        }
        long now = System.currentTimeMillis();
        if (now >= customPointNextSwitch) {
            customPointNextSwitch = now + (long) (customPointDwell.getValue() * 1000.0F);
            customPointIndex = customPointCycle.isSelected("Random")
                    ? java.util.concurrent.ThreadLocalRandom.current().nextInt(points.size())
                    : customPointIndex + 1;
        }
        Vec3d center = box.getCenter();
        Vec3d wanted = points.get(Math.floorMod(customPointIndex, points.size())).subtract(center);
        float seconds = customPointLastTime == 0L ? 0.05F : Math.min(0.2F, (now - customPointLastTime) / 1000.0F);
        customPointLastTime = now;
        float blend = MathHelper.clamp(seconds * customPointSwitchSpeed.getValue() * 8.0F, 0.0F, 1.0F);
        customPointCurrent = customPointCurrent == null ? wanted : customPointCurrent.lerp(wanted, blend);
        return new Pair<>(center.add(customPointCurrent).add(offset), box);
    }

    public float getCustomYawSpeedMin() { return customYawSpeedMin.getValue(); }
    public float getCustomYawSpeedMax() { return Math.max(customYawSpeedMin.getValue(), customYawSpeedMax.getValue()); }
    public float getCustomPitchSpeedMin() { return customPitchSpeedMin.getValue(); }
    public float getCustomPitchSpeedMax() { return Math.max(customPitchSpeedMin.getValue(), customPitchSpeedMax.getValue()); }
    public float getCustomAttackYawSpeed() { return customAttackYawSpeed.getValue(); }
    public float getCustomAttackPitchSpeed() { return customAttackPitchSpeed.getValue(); }
    public float getCustomYawRandom() { return customYawRandom.getValue(); }
    public float getCustomPitchRandom() { return customPitchRandom.getValue(); }
    public float getCustomOscillateX() { return customOscillateX.getValue(); }
    public float getCustomOscillateY() { return customOscillateY.getValue(); }
    public float getCustomOscillateSpeed() { return customOscillateSpeed.getValue(); }
    public float getCustomSidePointOffset() { return customSidePointOffset.getValue(); }
    public String getCustomPitchFollow() { return customPitchFollow.getSelected(); }
    public float getCustomYawOffset() { return customYawOffset.getValue(); }
    public float getCustomPitchOffset() { return customPitchOffset.getValue(); }
    public float getCustomPitchMin() { return customPitchMin.getValue(); }
    public float getCustomPitchMax() { return customPitchMax.getValue(); }
    public boolean isCustomLookAway() { return customLookAway.isValue(); }
    public float getCustomLookAwayAngle() { return customLookAwayAngle.getValue(); }
    public float getCustomLookAwayInterval() { return customLookAwayInterval.getValue(); }
    private float getCurrentFov() {
        return 360.0F;
    }
}
