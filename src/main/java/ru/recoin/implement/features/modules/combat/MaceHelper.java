package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.event.types.EventType;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RaytracingUtil;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.StepAngleSmoothMode;
import net.minecraft.util.math.MathHelper;
import java.util.concurrent.ThreadLocalRandom;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.Optional;

public final class MaceHelper extends Module {
    private static final int WIND_CHARGE_LIFT_TIMEOUT_TICKS = 20;
    private static final double MIN_FALL = 4.5D;

    private ClientPlayerEntity activePlayer;
    private boolean windChargePending;
    private boolean awaitingWindChargeLift;
    private boolean windSmashActive;
    private boolean attackedDuringFall;
    private boolean swapped;
    private boolean keepMaceAfterWindCharge;
    private int groundGraceTicks;
    private int windChargeLiftWaitTicks;
    private int swordDelayTicks;
    private int previousSlot = -1;
    private int inventorySwapButton = -1;
    private Slot inventoryMaceSlot;

    private final BooleanSetting maximumSmashDamage = new BooleanSetting("Максимальный урон",
            "В SpookyTime ждёт последнего тика перед приземлением при длинном падении").setValue(true);
    private final BooleanSetting fastTurn = new BooleanSetting("Быстрый доворот",
            "Snap the rotation onto the target right before the mace smash").setValue(false);

    public MaceHelper() {
        super("MaceHelper", "Mace Helper", ModuleCategory.COMBAT);
        setup(maximumSmashDamage, fastTurn);
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (event.getType() != EventType.PRE || !fastTurn.isValue() || mc.player == null || mc.world == null
                || !MaceUtil.isHoldingMace() || !MaceUtil.isSmashReady(mc.player) || mc.player.getVelocity().y >= 0.0D) {
            return;
        }
        Aura aura = Aura.getInstance();
        LivingEntity target = aura == null || !aura.isState() ? null : aura.getTarget();
        if (target == null || !target.isAlive() || !MaceUtil.isSmashMoment(mc.player, target, -1)) return;
        if (RaytracingUtil.rayTrace(RotationController.INSTANCE.getRotation().toVector(), 1000.0D,
                target.getBoundingBox())) return;
        Angle aim = aura.getConfig().getAngle();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Angle angle = new Angle(aim.getYaw() + random.nextFloat(-2.0F, 2.0F),
                MathHelper.clamp(aim.getPitch() + random.nextFloat(-2.0F, 2.0F), -90.0F, 90.0F));
        float yawSpeed = random.nextFloat(170.0F, 180.0F);
        float pitchSpeed = random.nextFloat(170.0F, 180.0F);
        RotationConfig config = new RotationConfig(
                new StepAngleSmoothMode("MaceHelper", yawSpeed, pitchSpeed, yawSpeed, pitchSpeed), true, true);
        RotationController.INSTANCE.rotateTo(angle, 1, config, TaskPriority.HIGH_IMPORTANCE_3, this);
    }

    public static MaceHelper getInstance() {
        return Instance.get(MaceHelper.class);
    }

    public boolean isMaximumSmashDamage() {
        return maximumSmashDamage.isValue();
    }

    public boolean isWindSmashActive() {
        return isState() && mc.player != null && activePlayer == mc.player && windSmashActive;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.isPre() || !(event.getEntity() instanceof LivingEntity) || mc.player == null
                || !MaceUtil.isHoldingMace() || !hasCombatModule()) return;
        syncPlayer();
        attackedDuringFall = !mc.player.isOnGround();
        if (!keepMaceAfterWindCharge) swordDelayTicks = 3;
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() || event.isCancelled() || !(event.getPacket() instanceof PlayerInteractItemC2SPacket packet)
                || mc.player == null || !mc.player.getStackInHand(packet.getHand()).isOf(Items.WIND_CHARGE)) {
            return;
        }
        syncPlayer();
        if (findMace(true) == null && findMace(false) == null) {
            windChargePending = false;
            awaitingWindChargeLift = false;
            windSmashActive = false;
            return;
        }
        windChargePending = findMace(true) != null || hasCombatModule();
        keepMaceAfterWindCharge = true;
        swordDelayTicks = 0;
        windSmashActive = true;
        attackedDuringFall = false;
        awaitingWindChargeLift = true;
        windChargeLiftWaitTicks = 0;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        syncPlayer();
        if (mc.player == null || mc.world == null) return;
        if (keepMaceAfterWindCharge && !windChargePending && !PlayerInventoryComponent.isInventoryActionBusy()
                && !MaceUtil.isHoldingMace()) {
            keepMaceAfterWindCharge = false;
            swapped = false;
            previousSlot = -1;
            inventorySwapButton = -1;
            inventoryMaceSlot = null;
            groundGraceTicks = 0;
        }
        if (mc.player.isOnGround()) attackedDuringFall = false;
        if (swordDelayTicks > 0 && (swordDelayTicks > 1 || !PlayerInventoryComponent.isInventoryActionBusy())
                && --swordDelayTicks == 0 && MaceUtil.isHoldingMace()) {
            switchToSword();
        }

        if (findMace(true) == null && findMace(false) == null) {
            windChargePending = false;
            awaitingWindChargeLift = false;
            windSmashActive = false;
        }

        if (awaitingWindChargeLift) {
            if (!mc.player.isOnGround() || mc.player.isTouchingWater()) {
                awaitingWindChargeLift = false;
            } else if (++windChargeLiftWaitTicks >= WIND_CHARGE_LIFT_TIMEOUT_TICKS) {
                awaitingWindChargeLift = false;
            }
        }
        if (windSmashActive && !awaitingWindChargeLift && (mc.player.isOnGround() || mc.player.isTouchingWater())) {
            windSmashActive = false;
        }
        if (groundGraceTicks > 0) {
            groundGraceTicks--;
        }

        if (shouldRestore()) {
            restoreSlot();
            if (!swapped) windChargePending = false;
            if (swapped) return;
        }

        if (windChargePending) {
            if (!hasCombatModule() && findMace(true) == null) {
                windChargePending = false;
                return;
            }
            if (PlayerInventoryComponent.isInventoryActionBusy()) return;
            if (equipMace()) windChargePending = false;
            return;
        }

        LivingEntity target = getCombatTarget();
        if (shouldArmForFall(target) && !PlayerInventoryComponent.isInventoryActionBusy()) {
            equipMace();
        }
    }

    private void switchToSword() {
        restoreSlot();
        ClientPlayerEntity player = mc.player;
        ScreenWalkInventorySync.whenIdle(() -> {
            if (!isState() || mc.player != player) return;
            Slot sword = PlayerInventoryUtil.slots()
                    .filter(slot -> slot.inventory == player.getInventory() && slot.getStack().isIn(ItemTags.SWORDS))
                    .min(java.util.Comparator.comparingInt(Slot::getIndex))
                    .orElse(null);
            if (sword == null) return;
            if (sword.getIndex() < 9) selectSlot(sword.getIndex());
            else ScreenWalkInventorySync.swapHand(sword, Hand.MAIN_HAND, true);
        });
    }

    private boolean shouldRestore() {
        if (keepMaceAfterWindCharge) return false;
        if (windChargePending || awaitingWindChargeLift) return false;
        if (swordDelayTicks > 0) return false;
        return swapped && (mc.player.isTouchingWater() || mc.player.age < 5
                || (mc.player.isOnGround() && groundGraceTicks <= 0));
    }

    private boolean shouldArmForFall(LivingEntity target) {
        if (swapped || attackedDuringFall || MaceUtil.isHoldingMace() || target == null || !target.isAlive()
                || target.isSpectator() || mc.player.isOnGround() || mc.player.fallDistance <= 0.0F
                || mc.player.getVelocity().y >= 0.0D || horizontalDistanceSquared(target) > 36.0D
                || maceCooldownTicks() > 10) {
            return false;
        }

        return totalFall() >= MIN_FALL;
    }

    private double totalFall() {
        Optional<Vec3d> landing = MaceUtil.predictLanding(mc.player, mc.world);
        if (landing.isEmpty()) return 0.0D;
        return mc.player.fallDistance + Math.max(0.0D, mc.player.getY() - landing.get().y);
    }

    private int capturePreviousSlot() {
        int current = mc.player.getInventory().getSelectedSlot();
        if (mc.player.getInventory().getStack(current).isOf(Items.WIND_CHARGE)) {
            int weapon = findWeaponSlot();
            return weapon >= 0 ? weapon : 0;
        }
        return current;
    }

    private int findWeaponSlot() {
        for (int i = 0; i < 9; i++) {
            var stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && (stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS)
                    || stack.getItem() instanceof net.minecraft.item.AxeItem)) {
                return i;
            }
        }
        return -1;
    }

    private int resolveRestoreSlot() {
        if (previousSlot >= 0 && previousSlot < 9) {
            var stack = mc.player.getInventory().getStack(previousSlot);
            if (!stack.isEmpty() && !stack.isOf(Items.WIND_CHARGE) && !stack.isOf(Items.MACE)) {
                return previousSlot;
            }
        }
        int weapon = findWeaponSlot();
        if (weapon >= 0) return weapon;
        for (int i = 0; i < 9; i++) {
            var stack = mc.player.getInventory().getStack(i);
            if (!stack.isOf(Items.WIND_CHARGE) && !stack.isOf(Items.MACE)) {
                return i;
            }
        }
        return previousSlot >= 0 ? previousSlot : 0;
    }

    private boolean equipMace() {
        if (swapped || MaceUtil.isHoldingMace()) return true;

        Slot hotbarMace = findMace(true);
        if (hotbarMace != null) {
            previousSlot = capturePreviousSlot();
            inventoryMaceSlot = null;
            inventorySwapButton = -1;
            swapped = true;
            groundGraceTicks = 2;
            selectSlot(hotbarMace.getIndex());
            return true;
        }

        Slot inventoryMace = findMace(false);
        if (inventoryMace == null) return false;

        previousSlot = capturePreviousSlot();
        inventoryMaceSlot = inventoryMace;
        inventorySwapButton = mc.player.getInventory().getSelectedSlot();
        swapped = true;
        groundGraceTicks = 2;
        ScreenWalkInventorySync.swapSlot(inventoryMaceSlot, inventorySwapButton, true, null);
        return true;
    }

    private void restoreSlot() {
        if (!swapped) return;
        if (inventoryMaceSlot != null) {
            ClientPlayerEntity player = mc.player;
            Slot maceSlot = inventoryMaceSlot;
            int button = inventorySwapButton;
            ScreenWalkInventorySync.whenIdle(() -> {
                if (mc.player == player && player.getInventory().getStack(button).isOf(Items.MACE)) {
                    ScreenWalkInventorySync.swapSlot(maceSlot, button, true, null);
                }
            });
        } else {
            int target = resolveRestoreSlot();
            if (target >= 0 && target < 9) {
                selectSlot(target);
            }
        }
        swapped = false;
        groundGraceTicks = 0;
        windChargeLiftWaitTicks = 0;
        awaitingWindChargeLift = false;
        previousSlot = -1;
        inventoryMaceSlot = null;
        inventorySwapButton = -1;
    }

    private Slot findMace(boolean hotbar) {
        return PlayerInventoryUtil.slots()
                .filter(slot -> slot.inventory instanceof PlayerInventory)
                .filter(slot -> slot.getStack().isOf(Items.MACE))
                .filter(slot -> hotbar == (slot.getIndex() >= 0 && slot.getIndex() < 9))
                .findFirst()
                .orElse(null);
    }

    private LivingEntity getCombatTarget() {
        LivingEntity auraTarget = Aura.getInstance().getTarget();
        return auraTarget != null ? auraTarget : TriggerBot.getInstance().getTarget();
    }

    private boolean hasCombatModule() {
        Aura aura = Aura.getInstance();
        TriggerBot triggerBot = TriggerBot.getInstance();
        return aura != null && aura.isState() || triggerBot != null && triggerBot.isState();
    }

    private double horizontalDistanceSquared(LivingEntity target) {
        double dx = mc.player.getX() - target.getX();
        double dz = mc.player.getZ() - target.getZ();
        return dx * dx + dz * dz;
    }

    private int maceCooldownTicks() {
        var manager = mc.player.getItemCooldownManager();
        Slot mace = findMace(true);
        if (mace == null) mace = findMace(false);
        if (mace == null) return Integer.MAX_VALUE;
        var entry = manager.entries.get(manager.getGroup(mace.getStack()));
        return entry == null ? 0 : entry.endTick() - manager.tick;
    }

    public float getTargetDistanceBonus() {
        if (!isState() || mc.player == null || mc.world == null
                || findMace(true) == null && findMace(false) == null) {
            return 0.0F;
        }
        return !mc.player.isOnGround() && totalFall() >= MIN_FALL ? 10.0F : 0.0F;
    }

    private void selectSlot(int slot) {
        mc.player.getInventory().setSelectedSlot(slot);
    }

    private void syncPlayer() {
        if (activePlayer == mc.player) return;
        resetState();
        activePlayer = mc.player;
    }

    private void resetState() {
        keepMaceAfterWindCharge = false;
        swordDelayTicks = 0;
        swapped = false;
        groundGraceTicks = 0;
        previousSlot = -1;
        inventorySwapButton = -1;
        inventoryMaceSlot = null;
        windChargePending = false;
        awaitingWindChargeLift = false;
        windChargeLiftWaitTicks = 0;
        windSmashActive = false;
        attackedDuringFall = false;
    }

    @Override
    public void deactivate() {
        if (mc.player != null && activePlayer == mc.player && !keepMaceAfterWindCharge) restoreSlot();
        activePlayer = null;
        resetState();
        super.deactivate();
    }
}
