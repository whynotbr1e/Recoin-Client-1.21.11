package ru.recoin.implement.features.modules.combat;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PickItemFromBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PickItemFromEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.attribute.EnvironmentAttributes;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.combat.AimPoints;
import ru.recoin.common.util.combat.CombatRandom;
import ru.recoin.common.util.combat.CombatRaycast;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.GlobalTickEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.crystalaura.CrystalAuraRenderer;
import ru.recoin.implement.features.modules.combat.crystalaura.CrystalPlacement;
import ru.recoin.implement.features.modules.combat.crystalaura.ExplosionCalc;
import ru.recoin.implement.features.modules.combat.crystalaura.HoleScanner;
import ru.recoin.implement.features.modules.combat.crystalaura.PearlSolver;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.StepAngleSmoothMode;
import ru.recoin.implement.features.modules.combat.killaura.rotation.frame.AuraAttackClock;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class CrystalAura extends Module {
    public static CrystalAura getInstance() {
        return Instance.get(CrystalAura.class);
    }

    private final MultiSelectSetting options = new MultiSelectSetting("Options", "Опции")
            .value("Explosion Cover", "Through Walls", "Silent Slots", "Render Damage", "Mine Base", "Shield Break")
            .selected("Explosion Cover", "Silent Slots", "Render Damage");
    private final MultiSelectSetting pause = new MultiSelectSetting("Pause", "Когда не работать")
            .value("Eating", "Aura Target", "Auto Totem", "No Totems", "No Armor")
            .selected("Eating", "Auto Totem");
    private final BooleanSetting aim = new BooleanSetting("Aim", "Поворачиваться к точкам взаимодействия").setValue(true);
    private final ValueSetting aimSmoothness = new ValueSetting("Aim Smoothness", "Плавность наводки, %").setValue(35.0F).range(0.0F, 100.0F).step(5.0F)
            .visible(aim::isValue);
    private final ValueSetting aimRandomization = new ValueSetting("Aim Randomization", "Разброс наводки").setValue(0.5F).range(0.0F, 2.0F).step(0.1F)
            .visible(aim::isValue);
    private final BooleanSetting anchors = new BooleanSetting("Anchors", "Использовать якоря возрождения").setValue(true);
    private final ValueSetting anchorCount = new ValueSetting("Anchor Count", "Сколько якорей держать").setValue(2.0F).range(1.0F, 3.0F).step(1.0F)
            .visible(anchors::isValue);
    private final ValueSetting anchorProtection = new ValueSetting("Anchor Protection", "Сколько сторон якоря закрывать обсидианом").setValue(2.0F).range(0.0F, 2.0F).step(1.0F)
            .visible(anchors::isValue);
    private final BooleanSetting hole = new BooleanSetting("Hole", "Заходить в дыру рядом с целью").setValue(false);
    private final ValueSetting holeRange = new ValueSetting("Hole Range", "Радиус поиска дыры").setValue(8.0F).range(2.0F, 16.0F).step(1.0F)
            .visible(hole::isValue);
    private final ValueSetting holeWalkDistance = new ValueSetting("Hole Walk Distance", "До какой дистанции идти к дыре пешком").setValue(6.0F).range(2.0F, 16.0F).step(0.5F)
            .visible(hole::isValue);
    private final BooleanSetting holePearl = new BooleanSetting("Hole Pearl", "Кидать перл в дальнюю дыру").setValue(true)
            .visible(hole::isValue);
    private final ValueSetting minTargetDamage = new ValueSetting("Min Target Damage", "Минимальный урон по цели").setValue(2.0F).range(0.5F, 20.0F).step(0.5F);
    private final ValueSetting maxSelfDamage = new ValueSetting("Max Self Damage", "Максимальный урон по себе").setValue(8.0F).range(0.0F, 20.0F).step(1.0F);
    private final ValueSetting delay = new ValueSetting("Delay", "Задержка между действиями в тиках").setValue(0.0F).range(0.0F, 5.0F).step(1.0F);
    private final BooleanSetting visuals = new BooleanSetting("Visuals", "Подсветка места установки").setValue(true);
    private final BooleanSetting placeAnimation = new BooleanSetting("Place Animation", "Анимация подсветки").setValue(true)
            .visible(visuals::isValue);

    private final CrystalAuraRenderer renderer = new CrystalAuraRenderer();
    private final RotationConfig rotationConfig = new RotationConfig(new StepAngleSmoothMode("CrystalAura", 0.0F, 0.0F, 20.0F, 20.0F), true, true);
    private final Object2IntOpenHashMap<BlockPos> coverThreats = new Object2IntOpenHashMap<>();
    private final Timer coverResetTimer = new Timer();
    private final Timer pendingAnchorTimer = new Timer();
    private final Timer pearlTimer = new Timer();
    private final Timer placedCrystalTimer = new Timer();
    private final Timer breakTimer = new Timer();
    private final Set<BlockPos> knownAnchors = new HashSet<>();
    private final Int2ObjectOpenHashMap<Timer> attackedCrystals = new Int2ObjectOpenHashMap<>();
    private final Timer shieldBreakTimer = new Timer();
    private final Timer axeAttackTimer = new Timer();
    private final Timer weaponAttackTimer = new Timer();
    private final Timer mineTimer = new Timer();
    private final Timer minedTimer = new Timer();
    private final List<BlockPos> anchorPositions = new ArrayList<>();
    private final Set<BlockPos> pendingAnchorPlacements = new HashSet<>();
    private final Set<BlockPos> trackedAnchors = new HashSet<>();
    private final Set<BlockPos> savedAnchors = new HashSet<>();

    private int ticksSincePlace;
    private int ticksSinceKillBlast = 10;
    private int ticksSinceAnchorBlast = 10;
    private int ticksSinceTargetChange = 10;
    private Vec3d lastAnchorBlastPos;
    private boolean lastBlastLethal;
    private boolean hurtTimeExpiring;
    private boolean breakPending;
    private BlockPos miningPos;
    private Direction miningSide;
    private Vec3d miningHitVec;
    private int miningFinishTick;
    private boolean silentSlotSwapped;
    private BlockPos lastMinedPos;
    private boolean pendingCrystalPlace;
    private boolean placedThisTick;
    private BlockPos holeWalkTarget;
    private Vec3d lastPlayerPos;
    private Vec3d playerVelocity = Vec3d.ZERO;
    private double lastGroundY;
    private BlockPos pearlTargetPos;
    private float[] pearlRotation;
    private boolean pearlThrowQueued;
    private long pearlQueuedAt;
    private BlockPos supportPos;
    private BlockPos placedCrystalPos;
    private Vec3d placedCrystalVec;
    private BlockPos pendingAnchorPos;
    private CrystalPlacement.Placement cachedAnchorPlacement;
    private boolean anchorPlacementCached;
    private BlockPos renderPos;
    private Vec3d renderHitVec;
    private LivingEntity target;
    private LivingEntity previousTarget;
    private LivingEntity lastTarget;
    private BlockPos primedAnchor;
    private int lastAttackedEntityId = -1;
    private Vec3d aimPoint;
    private long nextJitterTime;
    private float yawJitter;
    private float pitchJitter;
    private volatile boolean movementSent;
    private volatile boolean teleportConfirmed;
    private volatile boolean actionSent;

    public CrystalAura() {
        super("CrystalAura", "Crystal Aura", ModuleCategory.COMBAT);
        setup(options, pause, aim, aimSmoothness, aimRandomization, anchors, anchorCount, anchorProtection,
                hole, holeRange, holeWalkDistance, holePearl, minTargetDamage, maxSelfDamage, delay, visuals, placeAnimation);
    }

    public LivingEntity getActiveTarget() {
        return isState() && CrystalPlacement.isValidTarget(target) ? target : null;
    }

    @Override
    public void activate() {
        abortMining();
        lastMinedPos = null;
        pendingCrystalPlace = false;
        placedThisTick = false;
        target = null;
        previousTarget = null;
        lastTarget = null;
        savedAnchors.clear();
        primedAnchor = null;
        supportPos = null;
        placedCrystalPos = null;
        pendingAnchorPos = null;
        renderPos = null;
        renderHitVec = null;
        renderer.reset();
        lastAttackedEntityId = -1;
        holeWalkTarget = null;
        lastPlayerPos = null;
        playerVelocity = Vec3d.ZERO;
        pearlTargetPos = null;
        pearlRotation = null;
        pearlThrowQueued = false;
        anchorPositions.clear();
        trackedAnchors.clear();
        pendingAnchorPlacements.clear();
        knownAnchors.clear();
        attackedCrystals.clear();
        coverThreats.clear();
        resetAim();
    }

    @Override
    public void deactivate() {
        abortMining();
        RotationController.INSTANCE.release(this);
        renderer.reset();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        updatePlayerMotion();
        ticksSincePlace++;
        ticksSinceKillBlast++;
        ticksSinceAnchorBlast++;
        ticksSinceTargetChange++;
        boolean placedLastFrame = placedThisTick;
        placedThisTick = false;
        pendingCrystalPlace = false;

        if (mc.player == null || mc.world == null || mc.interactionManager == null || !mc.player.isAlive() || mc.player.isSpectator()) {
            miningPos = null;
            silentSlotSwapped = false;
            target = null;
            previousTarget = null;
            lastTarget = null;
            savedAnchors.clear();
            primedAnchor = null;
            supportPos = null;
            placedCrystalPos = null;
            pendingAnchorPos = null;
            renderPos = null;
            renderHitVec = null;
            renderer.reset();
            lastAttackedEntityId = -1;
            holeWalkTarget = null;
            anchorPositions.clear();
            trackedAnchors.clear();
            pendingAnchorPlacements.clear();
            resetAim();
            return;
        }

        if (shouldPause()) {
            abortMining();
            renderPos = null;
            renderHitVec = null;
            holeWalkTarget = null;
            aimPoint = null;
            shieldBreakTimer.reset();
            return;
        }

        LivingEntity found = CrystalPlacement.findTarget();
        if (found == null) {
            target = null;
            abortMining();
            supportPos = null;
            placedCrystalPos = null;
            anchorPositions.clear();
            if (previousTarget != null && !previousTarget.isAlive()) {
                trackedAnchors.clear();
                previousTarget = null;
                lastTarget = null;
                savedAnchors.clear();
                primedAnchor = null;
            }
            renderPos = null;
            renderHitVec = null;
            lastAttackedEntityId = -1;
            holeWalkTarget = null;
            resetAim();
            if (previousTarget != null && !mc.player.isOnGround() && mc.player.distanceTo(previousTarget) <= 24.0F) {
                updateHoleWalk(previousTarget);
            }
            return;
        }

        if (found != previousTarget) {
            List<BlockPos> restored;
            int killBlastTicks;
            if (found == lastTarget) {
                restored = new ArrayList<>(savedAnchors);
                killBlastTicks = ticksSinceTargetChange;
            } else {
                restored = List.of();
                killBlastTicks = 10;
            }
            target = found;
            ticksSinceTargetChange = ticksSinceKillBlast;
            lastTarget = previousTarget;
            savedAnchors.clear();
            savedAnchors.addAll(trackedAnchors);
            anchorPositions.clear();
            trackedAnchors.clear();
            trackedAnchors.addAll(restored);
            shieldBreakTimer.reset();
            primedAnchor = null;
            previousTarget = found;
            ticksSinceKillBlast = killBlastTicks;
        }
        target = found;

        updateHoleWalk(found);
        boolean throwBusy = !isThrowerIdle();
        if (!pearlTimer.hasPassed(1000L) && throwBusy) {
            abortMining();
            return;
        }
        if (miningPos != null) {
            continueMining();
            return;
        }
        restoreSilentSlot();
        if (placedLastFrame) {
            isAwaitingPlacedCrystal();
        } else if (!(delay.getValue() > ticksSincePlace)) {
            aimPoint = null;
            if (runCombat(target)) ticksSincePlace = 0;
        }
    }

    @EventHandler
    public void onGlobalTick(GlobalTickEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (pendingCrystalPlace && isTickClean()) placePendingCrystal();
        if (aim.isValue() && aimPoint != null) {
            for (int frame = 0; frame < 3; frame++) applyRotation(aimPoint, true);
        }
    }

    private void placePendingCrystal() {
        pendingCrystalPlace = false;
        boolean hasCrystals = mc.player.getOffHandStack().isOf(Items.END_CRYSTAL) || CrystalPlacement.findHotbarIndex(Items.END_CRYSTAL) != -1;
        boolean targetGone = target == null || !target.isAlive();
        if (placedCrystalPos != null || delay.getValue() > 0.0F || mc.interactionManager == null) return;
        if (shouldPause() || targetGone || !hasCrystals) return;
        CrystalPlacement.Placement placement = supportPos != null
                ? CrystalPlacement.evaluateCrystalPlacement(supportPos, target, throughWalls(), damageLimits(), attackedCrystals.keySet(), airborneExtraTicks(target))
                : CrystalPlacement.findBestCrystalPlacement(target, throughWalls(), damageLimits(), attackedCrystals.keySet(), airborneExtraTicks(target), canMineBase());
        if (placement == null || placement.hit() == null) return;
        Angle server = RotationController.INSTANCE.getServerAngle();
        HitResult result = CombatRaycast.raycastBlocks(server.getYaw(), server.getPitch(), mc.player.getBlockInteractionRange(), false);
        if (!(result instanceof BlockHitResult hit) || result.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(placement.pos())) return;
        if (!placeItemWithSwap(Items.END_CRYSTAL, hit)) return;
        renderPos = placement.pos();
        markCrystalPlaced(placement.pos(), hit.getPos());
        placedThisTick = true;
        ticksSincePlace = 0;
    }

    private boolean placeItemWithSwap(Item item, BlockHitResult hit) {
        if (mc.player.getOffHandStack().isOf(item)) return sendInteract(Hand.OFF_HAND, hit, item);
        int slot = CrystalPlacement.findHotbarIndex(item);
        if (silentSlots()) return withHotbarSlot(slot, () -> sendInteract(Hand.MAIN_HAND, hit, item));
        if (mc.player.getInventory().getSelectedSlot() != slot) setSelectedSlot(slot);
        return sendInteract(Hand.MAIN_HAND, hit, item);
    }

    private int pingTicks() {
        return Math.min((ping() + 49) / 50, 3);
    }

    private boolean canMineBase() {
        return options.isSelected("Mine Base") && mineTimer.hasPassed(400L);
    }

    private int airborneExtraTicks(LivingEntity entity) {
        if (entity.isOnGround()) return 0;
        if (ticksSinceAnchorBlast > 30) return !axeAttackTimer.hasPassed(1500L) ? 2 + pingTicks() : 0;
        return 2 + pingTicks();
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (holeWalkTarget != null && mc.player != null && mc.world != null && mc.player.isOnGround() && !e.getInput().jump()) {
            steerToBlock(e, holeWalkTarget);
        }
    }

    private void updatePlayerMotion() {
        if (mc.player == null || mc.world == null) return;
        Vec3d position = mc.player.getEntityPos();
        boolean first = lastPlayerPos == null;
        playerVelocity = first ? Vec3d.ZERO : position.subtract(lastPlayerPos);
        if (first || mc.player.isOnGround()) lastGroundY = position.y;
        lastPlayerPos = position;
        if (pearlRotation != null) {
            if (isThrowerIdle()) {
                pearlRotation = null;
            } else {
                PearlSolver.Solution solution = pearlIntoHole(pearlTargetPos);
                if (solution == null) solution = pearlNearHole(pearlTargetPos);
                if (solution != null) {
                    pearlRotation[0] = solution.yaw();
                    pearlRotation[1] = solution.pitch();
                }
            }
        }
    }

    private void updateHoleWalk(LivingEntity entity) {
        holeWalkTarget = null;
        if (!hole.isValue()) return;
        boolean onGround = mc.player.isOnGround();
        if (!onGround) {
            boolean ordinaryJump = !(playerVelocity.y > 0.65D) && !(mc.player.getY() - lastGroundY > 1.5D);
            if (mc.player.isGliding() || ordinaryJump) return;
        }
        double y = onGround ? mc.player.getY() : lastGroundY;
        BlockPos feet = BlockPos.ofFloored(mc.player.getX(), y, mc.player.getZ());
        if (onGround && HoleScanner.isHole(feet)) return;
        BlockPos holePos = findNearestHole(feet, holeRange.getValue(), MathHelper.floor(entity.getY()) - 1, entity.getEntityPos());
        if (holePos == null) return;
        double distance = Math.sqrt(mc.player.squaredDistanceTo(holePos.getX() + 0.5D, mc.player.getY(), holePos.getZ() + 0.5D));
        if (onGround && holeWalkDistance.getValue() >= distance && canWalkTo(holePos)) {
            holeWalkTarget = holePos;
        } else if (holePearl.isValue()) {
            throwPearlToHole(holePos);
        }
    }

    private void throwPearlToHole(BlockPos holePos) {
        if (!pearlTimer.hasPassed(1000L) || !isThrowerIdle()) return;
        Slot slot = findSlotReverse(Items.ENDER_PEARL);
        if (slot == null || mc.player.getItemCooldownManager().isCoolingDown(slot.getStack())) return;
        PearlSolver.Solution solution = pearlIntoHole(holePos);
        if (solution == null) solution = pearlNearHole(holePos);
        if (solution == null) return;
        Hand hand = mc.player.getActiveHand() == Hand.MAIN_HAND && mc.player.getItemUseTime() != 0 ? Hand.OFF_HAND : Hand.MAIN_HAND;
        pearlTargetPos = holePos;
        pearlRotation = new float[]{solution.yaw(), solution.pitch()};
        throwPearl(slot, hand);
        pearlTimer.reset();
    }

    private Vec3d holeCenter(BlockPos holePos) {
        return Vec3d.ofBottomCenter(HoleScanner.bestPosition(HoleScanner.regionHoles(holePos), holePos));
    }

    private PearlSolver.Solution pearlIntoHole(BlockPos holePos) {
        List<BlockPos> holes = HoleScanner.findHoles(holePos.add(-4, -3, -4), holePos.add(4, 0, 4));
        return PearlSolver.solveWithVelocity(holeCenter(holePos), playerVelocity,
                flight -> flight.ticks() <= 20 && isInsideHole(flight.destination(), holes));
    }

    private PearlSolver.Solution pearlNearHole(BlockPos holePos) {
        Vec3d center = holeCenter(holePos);
        return PearlSolver.solveWithVelocity(center, playerVelocity, flight -> {
            Vec3d destination = flight.destination();
            return flight.ticks() <= 20 && destination.squaredDistanceTo(center.x, destination.y, center.z) <= 2.25D;
        });
    }

    private boolean isInsideHole(Vec3d position, List<BlockPos> holes) {
        for (BlockPos holePos : holes) {
            if (holePos.getX() != MathHelper.floor(position.x) || holePos.getZ() != MathHelper.floor(position.z) || holePos.getY() > position.y) continue;
            Box body = new Box(position.x - 0.3D, holePos.getY(), position.z - 0.3D, position.x + 0.3D, position.y + 1.8D, position.z + 0.3D);
            if (mc.world.isSpaceEmpty(mc.player, body)) return true;
        }
        return false;
    }

    private boolean runCombat(LivingEntity entity) {
        renderPos = null;
        renderHitVec = null;
        anchorPlacementCached = false;
        hurtTimeExpiring = false;
        long expiry = ping() + 150L;
        attackedCrystals.values().removeIf(timer -> timer.hasPassed(expiry));
        trackedAnchors.removeIf(pos -> !pos.isWithinDistance(mc.player.getEntityPos(), 16.0D)
                || pendingAnchorPlacements.contains(pos) && !anchorPositions.contains(pos) && !mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR));
        pendingAnchorPlacements.removeIf(pos -> !trackedAnchors.contains(pos) && !mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR));
        for (BlockPos pos : trackedAnchors) {
            if (!anchorPositions.contains(pos) && isUsableAnchor(pos)) anchorPositions.add(pos);
        }

        if (tryExplosionCover(entity)) return true;
        if (tryWeaponAttack(entity)) return true;

        boolean anchorFlag = anchorsInactive(entity);
        if (!anchorFlag) shieldBreakTimer.reset();
        if (!anchorFlag && tryAxeAttack(entity)) return true;
        if (anchorFlag && handleTrackedAnchors(entity)) return true;

        boolean anchorAgainst = !anchorFlag && hasAnchorAgainst(entity);
        if (anchorAgainst && handleAnchorsDirect(entity)) return true;

        CrystalPlacement.CrystalAttack attack = CrystalPlacement.findCrystalToAttack(entity, damageLimits(), placedCrystalPos, attackedCrystals.keySet());
        CrystalPlacement.Placement placement = CrystalPlacement.findBestCrystalPlacement(entity, throughWalls(), damageLimits(),
                attackedCrystals.keySet(), airborneExtraTicks(entity), canMineBase());
        if (anchorFlag && tryShieldBreak(entity, attack, placement)) return true;

        boolean ownCrystal = attack != null && attack.crystal().getBlockPos().equals(placedCrystalPos);
        boolean hasSupport = supportPos != null;
        boolean anchorReady = anchorAgainst && !mc.player.shouldCancelInteraction();
        if (anchorFlag || ownCrystal || hasSupport) return handleCrystals(entity, attack, placement);
        if (!anchorReady && shouldUseCrystals(entity, attack, placement)) return handleCrystals(entity, attack, placement);
        return !anchorReady && handleAnchorsDirect(entity) || ticksSinceKillBlast >= 10 && handleCrystals(entity, attack, placement);
    }

    private boolean shouldUseCrystals(LivingEntity entity, CrystalPlacement.CrystalAttack attack, CrystalPlacement.Placement placement) {
        if (attack == null && placement == null) return false;
        double step = Math.max(delay.getValue(), 1.0D) * (isDonut() ? CombatRandom.randomInt(50, 150) : 50.0D);
        double crystalRate = attack == null ? 0.0D : damageRate(attack.damage(), step);
        if (placement != null) {
            int actions = placement.mineHit() != null ? 7 : placement.supportHit() != null ? 3 : 2;
            crystalRate = Math.max(crystalRate, damageRate(placement.damage(), actions * step + ping()));
        }
        if (mc.player.shouldCancelInteraction()) return true;

        double anchorRate = 0.0D;
        int unusable = 0;
        int index = 0;
        while (index < anchorPositions.size()) {
            CrystalPlacement.Placement anchor = evaluateAnchor(anchorPositions.get(index), entity);
            if (anchor == null && !isUsableAnchor(anchorPositions.get(index))) {
                setPendingAnchor(anchorPositions.remove(index));
                continue;
            }
            if (anchor == null) unusable++;
            else anchorRate = Math.max(anchorRate, damageRate(anchor.damage(), anchorActionCount(anchor) * step));
            index++;
        }
        CrystalPlacement.Placement newAnchor = anchorPositions.size() - unusable < anchorCount.getValue() ? findAnchorPlacement(entity) : null;
        if (newAnchor != null) anchorRate = Math.max(anchorRate, damageRate(newAnchor.damage(), anchorActionCount(newAnchor) * step));
        return crystalRate >= anchorRate;
    }

    private double damageRate(CrystalPlacement.Damage damage, double time) {
        return damage.target() / Math.max(time, 500.0D);
    }

    private boolean handleCrystals(LivingEntity entity, CrystalPlacement.CrystalAttack attack, CrystalPlacement.Placement placement) {
        BlockPos support = supportPos;
        BlockPos mined = lastMinedPos;
        if (attack != null) {
            if (support != null) {
                CrystalPlacement.Placement onSupport = CrystalPlacement.evaluateCrystalPlacement(support, entity, throughWalls(), damageLimits(),
                        attackedCrystals.keySet(), airborneExtraTicks(entity));
                if (executeCrystalPlacement(onSupport)) return true;
                if (supportPos.equals(lastMinedPos)) {
                    if (!minedTimer.hasPassed(500L)) return false;
                    mineTimer.delay(2500L);
                }
                if (hurtTimeExpiring) {
                    supportPos = null;
                    lastMinedPos = null;
                    return false;
                }
                support = null;
                mined = null;
            } else if (hurtTimeExpiring) {
                return false;
            }
            supportPos = support;
            lastMinedPos = mined;
            if (breakCrystal(attack)) return true;
            if (!breakTimer.hasPassed(150L)) return false;
        } else {
            if (support != null) {
                CrystalPlacement.Placement onSupport = CrystalPlacement.evaluateCrystalPlacement(support, entity, throughWalls(), damageLimits(),
                        attackedCrystals.keySet(), airborneExtraTicks(entity));
                if (executeCrystalPlacement(onSupport)) return true;
                if (supportPos.equals(lastMinedPos)) {
                    if (!minedTimer.hasPassed(500L)) return false;
                    mineTimer.delay(2500L);
                }
                support = null;
                mined = null;
            }
            supportPos = support;
            lastMinedPos = mined;
            breakTimer.reset();
        }
        return !isAwaitingPlacedCrystal() && executeCrystalPlacement(placement);
    }

    private int anchorActionCount(CrystalPlacement.Placement placement) {
        int shields = CrystalPlacement.countShieldableSides(placement.pos(), anchorProtection.getInt());
        if (placement.supportHit() != null) {
            return CrystalPlacement.isReplaceablePlant(mc.world.getBlockState(placement.pos())) ? 4 + shields : 3 + shields;
        }
        return anchorCharges(placement.pos()) > 0 ? 1 + shields : 2 + shields;
    }

    private int ping() {
        if (mc.getNetworkHandler() == null || mc.player == null) return 0;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : Math.max(entry.getLatency(), 0);
    }

    private boolean isAwaitingPlacedCrystal() {
        if (placedCrystalPos == null) return false;
        if (placedCrystalTimer.hasPassed(ping() + 150L)) {
            placedCrystalPos = null;
            return false;
        }
        aimAt(placedCrystalVec);
        return true;
    }

    private boolean tryExplosionCover(LivingEntity entity) {
        if (!options.isSelected("Explosion Cover")) return false;
        if (coverResetTimer.hasPassed(5000L)) coverThreats.clear();
        Vec3d position = mc.player.getEntityPos();
        knownAnchors.removeIf(pos -> !pos.isWithinDistance(position, 16.0D) || !mc.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR));
        List<BlockPos> ownAnchors = new ArrayList<>(anchorPositions);
        ownAnchors.removeIf(pos -> evaluateAnchor(pos, entity) == null);
        CrystalPlacement.BlockingPlacement cover = CrystalPlacement.findSelfProtectPlacement(entity, knownAnchors, ownAnchors,
                placedCrystalPos, attackedCrystals.keySet(), coverThreats, throughWalls());
        if (cover == null) return false;
        renderPos = cover.pos();
        if (!placeItem(Items.OBSIDIAN, cover.hit())) return false;
        coverThreats.addTo(cover.threat(), 1);
        coverResetTimer.reset();
        return true;
    }

    private boolean anchorsInactive(LivingEntity entity) {
        if (!anchors.isValue()) return true;
        if (!mc.world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS_GAMEPLAY, mc.player.getBlockPos())) {
            return !hasAnchorSupplies() && !hasAnchorAgainst(entity);
        }
        return true;
    }

    private boolean tryShieldBreak(LivingEntity entity, CrystalPlacement.CrystalAttack attack, CrystalPlacement.Placement placement) {
        if (!axeAttackTimer.hasPassed(ping() + 150L) || !entity.isOnGround()) return false;
        if (attack == null && CrystalPlacement.countItem(Items.END_CRYSTAL) == 0) return false;
        float damage = Math.max(attack == null ? 0.0F : attack.damage().target(), placement == null ? 0.0F : placement.damage().target());
        boolean strong = damage >= entity.getHealth() + entity.getAbsorptionAmount() || damage >= 0.8F * ExplosionCalc.maxExplosionDamage(entity);
        boolean shieldTimeout = shieldBreakTimer.hasPassed(1500L);
        Vec3d point = !shieldTimeout && strong ? null : axeAttackPoint(entity);
        if (point == null) return false;
        long window = Math.max(ping() + 50L, 150L);
        boolean recentBlast = ticksSinceAnchorBlast * 50L <= window;
        boolean ready;
        if (entity.hurtTime == 0 && !recentBlast) {
            ready = true;
        } else {
            ready = false;
            hurtTimeExpiring = entity.hurtTime * 50L <= window;
        }
        return ready && attackWithAxe(entity, point);
    }

    private void resetKillBlastTicks() {
        if (ticksSinceKillBlast >= 10) ticksSinceKillBlast = 0;
    }

    private boolean tryAxeAttack(LivingEntity entity) {
        if (lastAttackedEntityId == entity.getId() || ticksSinceKillBlast < 10 || entity.hurtTime > 0 || mc.player.getBlockY() != entity.getBlockY()) {
            return false;
        }
        for (BlockPos pos : anchorPositions) {
            if (anchorCharges(pos) > 0 && evaluateAnchor(pos, entity) != null) return false;
        }
        return attackWithAxe(entity, axeAttackPoint(entity));
    }

    private boolean hasAnchorAgainst(LivingEntity entity) {
        for (BlockPos pos : anchorPositions) {
            if (evaluateAnchor(pos, entity) != null) return true;
        }
        return false;
    }

    private Vec3d axeAttackPoint(LivingEntity entity) {
        return findKnockbackSwordSlot() == -1 ? null : attackPoint(entity);
    }

    private Vec3d attackPoint(LivingEntity entity) {
        Vec3d eye = mc.player.getEyePos();
        double range = mc.player.getEntityInteractionRange();
        Vec3d point = AimPoints.getAimPoint(entity, (float) range, true);
        if (eye.squaredDistanceTo(point) > range * range) return null;
        float[] rotation = RotationMath.rotations(eye, point);
        return CombatRaycast.isLookingAtEntity(entity, rotation[0], rotation[1], (float) range, false) ? point : null;
    }

    private boolean attackWithAxe(LivingEntity entity, Vec3d point) {
        if (point == null) return false;
        int slot = moveToHotbar(findKnockbackSwordSlot());
        if (slot == -1) return false;
        if (!aimAtAttackPoint(entity, point)) return true;
        axeAttackTimer.reset();
        lastAttackedEntityId = entity.getId();
        return attackWithSlot(slot, entity);
    }

    private boolean tryWeaponAttack(LivingEntity entity) {
        if (!weaponAttackTimer.hasPassed(ping() + 150L)) return false;
        int axeSlot = shieldBreakAxeSlot(entity);
        Vec3d point = axeSlot == -1 ? null : attackPoint(entity);
        if (point == null) return false;
        int slot = moveToHotbar(axeSlot);
        if (slot == -1) return false;
        if (!aimAtAttackPoint(entity, point)) return true;
        weaponAttackTimer.reset();
        return attackWithSlot(slot, entity);
    }

    private int shieldBreakAxeSlot(LivingEntity entity) {
        if (!options.isSelected("Shield Break") || !entity.isBlocking()) return -1;
        Vec3d toPlayer = mc.player.getEntityPos().subtract(entity.getEntityPos());
        if (toPlayer.dotProduct(Vec3d.fromPolar(0.0F, entity.getHeadYaw())) < 0.0D) return -1;
        for (int i = 0; i < 36; i++) {
            if (mc.player.getInventory().getStack(i).isIn(ItemTags.AXES)) return i;
        }
        return -1;
    }

    private boolean aimAtAttackPoint(LivingEntity entity, Vec3d point) {
        Angle before = RotationController.INSTANCE.getRotation();
        aimAt(point);
        Angle after = RotationController.INSTANCE.getRotation();
        boolean moved = after.getYaw() != before.getYaw() || after.getPitch() != before.getPitch();
        boolean looking = CombatRaycast.isLookingAtEntity(entity, after.getYaw(), after.getPitch(), (float) mc.player.getEntityInteractionRange(), false);
        return !moved || looking;
    }

    private int findKnockbackSwordSlot() {
        RegistryEntry<net.minecraft.enchantment.Enchantment> knockback = mc.world.getRegistryManager()
                .getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.KNOCKBACK);
        int size = Math.min(36, mc.player.getInventory().size());
        for (int i = 0; i < size; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isIn(ItemTags.SWORDS) && EnchantmentHelper.getLevel(knockback, stack) > 0) return i;
        }
        return -1;
    }

    private boolean attackWithSlot(int slot, LivingEntity entity) {
        if (silentSlots()) return withHotbarSlot(slot, () -> attackEntity(entity));
        if (mc.player.getInventory().getSelectedSlot() != slot) setSelectedSlot(slot);
        return attackEntity(entity);
    }

    private boolean attackEntity(LivingEntity entity) {
        mc.getNetworkHandler().getConnection().send(PlayerInteractEntityC2SPacket.attack(entity, mc.player.isSneaking()), null);
        mc.player.swingHand(Hand.MAIN_HAND);
        AuraAttackClock.onAttack();
        return true;
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (e.isSend()) {
            trackPacketOrder(e.getPacket());
            return;
        }
        if (e.getPacket() instanceof BlockUpdateS2CPacket update) {
            onBlockStateUpdate(update.getPos(), update.getState());
        } else if (e.getPacket() instanceof ChunkDeltaUpdateS2CPacket delta) {
            delta.visitUpdates(this::onBlockStateUpdate);
        }
    }

    private void onBlockStateUpdate(BlockPos pos, BlockState state) {
        BlockPos immutable = pos.toImmutable();
        mc.execute(() -> {
            boolean anchor = state.isOf(Blocks.RESPAWN_ANCHOR);
            if (!anchor && pendingAnchorPlacements.contains(immutable)) return;
            pendingAnchorPlacements.remove(immutable);
            if (anchor) {
                knownAnchors.add(immutable);
                return;
            }
            knownAnchors.remove(immutable);
            anchorPositions.remove(immutable);
            trackedAnchors.remove(immutable);
            if (immutable.equals(pendingAnchorPos)) pendingAnchorPos = null;
        });
    }

    private void trackPacketOrder(Packet<?> packet) {
        if (packet instanceof TeleportConfirmC2SPacket) {
            teleportConfirmed = true;
        } else if (packet instanceof PlayerMoveC2SPacket) {
            if (!teleportConfirmed) {
                actionSent = false;
                movementSent = true;
            }
            teleportConfirmed = false;
        } else if (packet instanceof ClientTickEndC2SPacket) {
            if (!movementSent) actionSent = false;
            movementSent = false;
        } else if (isActionPacket(packet)) {
            actionSent = true;
        }
    }

    private boolean isActionPacket(Packet<?> packet) {
        if (packet instanceof PlayerActionC2SPacket action) return action.getAction() != PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND;
        return packet instanceof PlayerInteractEntityC2SPacket || packet instanceof PlayerInteractBlockC2SPacket
                || packet instanceof PlayerInteractItemC2SPacket || packet instanceof PickItemFromBlockC2SPacket
                || packet instanceof PickItemFromEntityC2SPacket || packet instanceof ClientCommandC2SPacket;
    }

    private boolean isTickClean() {
        return !actionSent && !movementSent;
    }

    private boolean isDonut() {
        return mc.getCurrentServerEntry() != null && mc.getCurrentServerEntry().address != null
                && mc.getCurrentServerEntry().address.toLowerCase().contains("donut");
    }

    private boolean isDonutSwapBusy() {
        if (!isDonut()) return false;
        AutoTotem autoTotem = AutoTotem.getInstance();
        if (autoTotem != null && autoTotem.isSwapActivity()) return true;
        ru.recoin.implement.features.modules.misc.ClickAction clickAction = ru.recoin.implement.features.modules.misc.ClickAction.getInstance();
        return clickAction != null && clickAction.isThrowBusy();
    }

    private boolean shouldPause() {
        if (isDonutSwapBusy()) return true;
        if (mc.currentScreen != null) return true;
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) return true;
        if (pause.isSelected("Eating") && mc.player.isUsingItem()) return true;
        if (pause.isSelected("Aura Target")) {
            Aura aura = Aura.getInstance();
            if (aura != null && aura.isState() && aura.getTarget() != null && aura.getTarget().isAlive()) return true;
        }
        if (pause.isSelected("Auto Totem")) {
            AutoTotem autoTotem = AutoTotem.getInstance();
            if (autoTotem != null && autoTotem.isState() && autoTotem.trigger()
                    && !mc.player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING) && !mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
                return true;
            }
        }
        if (pause.isSelected("No Totems") && CrystalPlacement.countItem(Items.TOTEM_OF_UNDYING) == 0) return true;
        if (pause.isSelected("No Armor")) {
            return mc.player.getEquippedStack(EquipmentSlot.HEAD).isEmpty() || mc.player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                    || mc.player.getEquippedStack(EquipmentSlot.LEGS).isEmpty() || mc.player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
        }
        return false;
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        if (mc.player == null || mc.world == null) {
            renderer.reset();
            return;
        }
        boolean show = visuals.isValue() && mc.player.isAlive() && !mc.player.isSpectator();
        BlockPos place = show ? renderPos : null;
        renderer.render(place, show && renderPos != null ? renderHitVec : null, placeAnimation.isValue());
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        if (!options.isSelected("Render Damage") || mc.player == null || mc.world == null) return;
        DrawContext context = e.getDrawContext();
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = Fonts.getSize(12, Fonts.Type.INTER_SEMI);
        float partial = e.getPartialTicks();
        LivingEntity living = target != null && target.isAlive() ? target : null;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity crystal) || !crystal.isAlive()) continue;
            Vec3d interpolated = crystal.getLerpedPos(partial);
            Vec3d screen = ProjectionUtil.worldSpaceToScreenSpace(interpolated.add(0.0D, crystal.getHeight() + 0.3D, 0.0D));
            if (screen.z < 0.0D || screen.z > 1.0D) continue;
            float selfDamage = CrystalPlacement.explosionDamageTo(crystal.getEntityPos(), mc.player);
            String selfText = String.format(Locale.US, "Себе: %.1f", selfDamage);
            int selfColor = selfDamage >= 10.0F ? 0xFFEB4034 : selfDamage >= 5.0F ? 0xFFFFB432 : 0xFF50DC64;
            float x = (float) screen.x;
            float y = (float) screen.y;
            if (living != null) {
                float targetDamage = CrystalPlacement.explosionDamageTo(crystal.getEntityPos(), living);
                String targetText = String.format(Locale.US, "Цели: %.1f", targetDamage);
                int targetColor = targetDamage >= 10.0F ? 0xFF50DC64 : targetDamage >= 5.0F ? 0xFFFFB432 : 0xFFEB4034;
                float width = Math.max(font.getStringWidth(targetText), font.getStringWidth(selfText)) + 8.0F;
                context.fill(Math.round(x - width / 2.0F), Math.round(y - 11.0F), Math.round(x + width / 2.0F), Math.round(y + 11.0F), 0xB8000000);
                font.drawCenteredString(matrix, targetText, x, y - 9.0F, targetColor);
                font.drawCenteredString(matrix, selfText, x, y + 1.0F, selfColor);
            } else {
                float width = font.getStringWidth(selfText) + 8.0F;
                context.fill(Math.round(x - width / 2.0F), Math.round(y - 6.0F), Math.round(x + width / 2.0F), Math.round(y + 6.0F), 0xB8000000);
                font.drawCenteredString(matrix, selfText, x, y - 4.0F, selfColor);
            }
        }
    }

    private CrystalPlacement.DamageLimits damageLimits() {
        return new CrystalPlacement.DamageLimits(minTargetDamage.getValue(), maxSelfDamage.getValue());
    }

    private boolean breakCrystal(CrystalPlacement.CrystalAttack attack) {
        if (breakPending && ticksSinceAnchorBlast * 50L <= ping() + 150L) return false;
        Vec3d eye = mc.player.getEyePos();
        float[] rotation = RotationMath.rotations(eye, attack.aimPoint());
        if (!CombatRaycast.isLookingAtEntity(attack.crystal(), rotation[0], rotation[1], (float) mc.player.getEntityInteractionRange(), false)) {
            return false;
        }
        aimAt(attack.aimPoint());
        mc.interactionManager.attackEntity(mc.player, attack.crystal());
        mc.player.swingHand(Hand.MAIN_HAND);
        breakPending = attack.damage().self() >= mc.player.getHealth() + mc.player.getAbsorptionAmount() - 0.5F;
        onAnchorExploded(attack.crystal().getEntityPos(), attack.damage().target(), target);
        shieldBreakTimer.reset();
        attackedCrystals.put(attack.crystal().getId(), new Timer());
        breakTimer.reset();
        if (attack.crystal().getBlockPos().equals(placedCrystalPos)) placedCrystalPos = null;
        pendingCrystalPlace = true;
        return true;
    }

    private boolean executeCrystalPlacement(CrystalPlacement.Placement placement) {
        if (placement == null) return false;
        renderPos = placement.pos();
        if (placement.mineHit() != null) return startMiningBase(placement);
        if (placement.supportHit() != null) {
            if (!placeItem(Items.OBSIDIAN, placement.supportHit())) return false;
            supportPos = placement.pos();
            lastMinedPos = null;
            pendingCrystalPlace = true;
            return true;
        }
        if (!placeItem(Items.END_CRYSTAL, placement.hit())) return false;
        markCrystalPlaced(placement.pos(), placement.hit().getPos());
        return true;
    }

    private void markCrystalPlaced(BlockPos base, Vec3d hit) {
        supportPos = null;
        placedCrystalPos = base.up();
        placedCrystalVec = CrystalPlacement.attackPoint(base, hit);
        placedCrystalTimer.reset();
    }

    private boolean startMiningBase(CrystalPlacement.Placement placement) {
        BlockPos pos = placement.pos();
        int pickaxe = CrystalPlacement.findBestPickaxeSlot();
        if (pickaxe == -1) return false;
        int breakTicks = CrystalPlacement.breakTicks(mc.player.getInventory().getStack(pickaxe), pos);
        BlockHitResult hit = breakTicks > 4 ? null : aimAtBlockHit(placement.mineHit());
        int slot = hit == null ? -1 : moveToHotbar(pickaxe);
        if (slot == -1) return false;
        switchToSlot(slot);
        boolean instant = breakTicks == 0;
        PlayerIntersectionUtil.sendSequencedPacket(sequence -> {
            if (instant) mc.interactionManager.breakBlock(pos);
            return new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, pos, hit.getSide(), sequence);
        });
        mc.player.swingHand(Hand.MAIN_HAND);
        mineTimer.reset();
        if (instant) {
            onBaseMined(pos);
            return true;
        }
        miningPos = pos;
        miningSide = hit.getSide();
        miningHitVec = hit.getPos();
        miningFinishTick = mc.player.age + breakTicks;
        return true;
    }

    private void continueMining() {
        renderPos = miningPos;
        Vec3d eye = mc.player.getEyePos();
        double range = mc.player.getBlockInteractionRange();
        boolean broken = mc.world.getBlockState(miningPos).isReplaceable();
        boolean outOfRange = eye.squaredDistanceTo(CombatRaycast.clampToBox(eye, new Box(miningPos))) > range * range;
        int overtime = mc.player.age - miningFinishTick;
        if (!broken && !outOfRange && overtime <= 10) {
            renderHitVec = miningHitVec;
            aimAt(miningHitVec);
            mc.player.swingHand(Hand.MAIN_HAND);
            mc.world.setBlockBreakingInfo(mc.player.getId(), miningPos, MathHelper.clamp(9 + overtime * 3, 0, 9));
            if (overtime >= 0 && mc.player.isOnGround()) {
                BlockPos pos = miningPos;
                Direction side = miningSide;
                PlayerIntersectionUtil.sendSequencedPacket(sequence -> {
                    mc.interactionManager.breakBlock(pos);
                    return new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.STOP_DESTROY_BLOCK, pos, side, sequence);
                });
                mc.world.setBlockBreakingInfo(mc.player.getId(), pos, -1);
                miningPos = null;
                onBaseMined(pos);
            }
            return;
        }
        BlockPos pos = miningPos;
        abortMining();
        if (broken) onBaseMined(pos);
    }

    private void onBaseMined(BlockPos pos) {
        supportPos = pos;
        lastMinedPos = pos;
        minedTimer.reset();
        mineTimer.reset();
    }

    private void abortMining() {
        if (mc.player == null || mc.world == null) {
            miningPos = null;
            silentSlotSwapped = false;
            return;
        }
        restoreSilentSlot();
        if (miningPos != null) {
            mc.world.setBlockBreakingInfo(mc.player.getId(), miningPos, -1);
            mc.player.networkHandler.sendPacket(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.ABORT_DESTROY_BLOCK, miningPos, Direction.DOWN));
            miningPos = null;
        }
    }

    private void switchToSlot(int slot) {
        if (mc.player.getInventory().getSelectedSlot() == slot) return;
        if (!silentSlots()) {
            setSelectedSlot(slot);
            return;
        }
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        silentSlotSwapped = true;
    }

    private void restoreSilentSlot() {
        if (!silentSlotSwapped) return;
        silentSlotSwapped = false;
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(mc.player.getInventory().getSelectedSlot()));
    }

    private boolean handleAnchorsDirect(LivingEntity entity) {
        if (mc.player.shouldCancelInteraction()) return false;
        CrystalPlacement.Placement uncharged = null;
        CrystalPlacement.Placement weakest = null;
        CrystalPlacement.Placement strongest = null;
        int unusable = 0;
        int index = 0;
        while (index < anchorPositions.size()) {
            BlockPos pos = anchorPositions.get(index);
            CrystalPlacement.Placement anchor = evaluateAnchor(pos, entity);
            if (anchor == null) {
                if (!isUsableAnchor(pos)) {
                    setPendingAnchor(pos);
                    anchorPositions.remove(index);
                    continue;
                }
                unusable++;
            } else if (anchorCharges(pos) > 0 && anchor.supportHit() == null) {
                float damage = anchor.damage().target();
                if (strongest == null || damage > strongest.damage().target()) strongest = anchor;
                if (weakest == null || weakest.damage().target() >= damage) weakest = anchor;
            } else if (uncharged == null) {
                uncharged = anchor;
            }
            index++;
        }

        boolean killWindow = ticksSinceKillBlast < 10;
        if (!killWindow && strongest != null) {
            if (executeAnchorPlacement(strongest, entity)) {
                primedAnchor = strongest != weakest && weakest != null ? weakest.pos() : null;
                return true;
            }
        }
        if (uncharged != null && executeAnchorPlacement(uncharged, entity)) return true;

        boolean blocked;
        int remainingTicks = 0;
        boolean timed = false;
        if (anchorCount.getValue() > anchorPositions.size() - unusable) {
            CrystalPlacement.Placement fresh = findAnchorPlacement(entity);
            if (fresh != null) {
                if (killWindow && fresh.supportHit() == null && anchorCharges(fresh.pos()) > 0) {
                    trackAnchor(fresh.pos());
                    if (weakest == null) return false;
                } else if (executeAnchorPlacement(fresh, entity)) {
                    return true;
                }
            }
        }
        if (weakest == null) return false;

        boolean atPrimed = weakest.pos().equals(primedAnchor);
        if (atPrimed && killWindow) {
            blocked = weakest == strongest;
        } else if (!atPrimed && killWindow) {
            remainingTicks = 10 - ticksSinceKillBlast;
            timed = true;
            blocked = false;
        } else {
            blocked = weakest == strongest;
        }
        if (timed) blocked = 50L * remainingTicks < ping() + 50L || weakest == strongest;
        if (blocked) return false;
        return executeAnchorPlacement(weakest, entity);
    }

    private boolean isUsableAnchor(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isOf(Blocks.RESPAWN_ANCHOR)) return false;
        double range = mc.player.getBlockInteractionRange() + 2.0D;
        Vec3d eye = mc.player.getEyePos();
        boolean reachable = eye.squaredDistanceTo(CombatRaycast.clampToBox(eye, new Box(pos))) <= range * range;
        if (state.get(RespawnAnchorBlock.CHARGES) <= 0 && CrystalPlacement.countItem(Items.GLOWSTONE) <= 0) return false;
        return reachable;
    }

    private boolean handleTrackedAnchors(LivingEntity entity) {
        CrystalPlacement.Placement charged = null;
        CrystalPlacement.Placement empty = null;
        int index = 0;
        while (index < anchorPositions.size()) {
            BlockPos pos = anchorPositions.get(index);
            CrystalPlacement.Placement anchor = evaluateAnchor(pos, entity);
            boolean keep = (anchor == null || anchor.supportHit() == null) && (anchor != null || isUsableAnchor(pos));
            if (!keep) {
                anchorPositions.remove(index);
                continue;
            }
            if (anchor != null && anchorCharges(pos) > 0) {
                if (charged == null) charged = anchor;
            } else if (anchor != null && empty == null) {
                empty = anchor;
            }
            index++;
        }
        boolean canDetonate = charged != null && ticksSinceKillBlast >= 10;
        if (canDetonate && executeAnchorPlacement(charged, entity)) return true;
        if (empty != null && executeAnchorPlacement(empty, entity)) return true;
        return canDetonate && isRecentAnchorBlast();
    }

    private CrystalPlacement.Placement evaluateAnchor(BlockPos pos, LivingEntity entity) {
        if (!CrystalPlacement.isInteractable(pos, entity)) return null;
        return CrystalPlacement.evaluateAnchorPosition(pos, entity, Vec3d.ZERO, pos, canDetonateAnchor(),
                CrystalPlacement.hasTotemAvailable(), throughWalls(), damageLimits());
    }

    private CrystalPlacement.Placement findAnchorPlacement(LivingEntity entity) {
        if (anchorPlacementCached) return cachedAnchorPlacement;
        anchorPlacementCached = true;
        cachedAnchorPlacement = null;
        if (!hasAnchorSupplies()) return null;
        if (pendingAnchorPos != null && pendingAnchorTimer.hasPassed(1000L)) pendingAnchorPos = null;
        cachedAnchorPlacement = CrystalPlacement.findBestAnchorPlacement(entity, pendingAnchorPos, anchorPositions, canDetonateAnchor(),
                CrystalPlacement.hasTotemAvailable(), throughWalls(), damageLimits(), 3 + pingTicks());
        return cachedAnchorPlacement;
    }

    private boolean hasAnchorSupplies() {
        return CrystalPlacement.countItem(Items.RESPAWN_ANCHOR) > 0 && CrystalPlacement.countItem(Items.GLOWSTONE) > 0;
    }

    private boolean executeAnchorPlacement(CrystalPlacement.Placement placement, LivingEntity entity) {
        if (placement == null) return false;
        boolean recentBlast = isRecentAnchorBlast();
        renderPos = placement.pos();
        if (placement.supportHit() != null) {
            if (CrystalPlacement.isReplaceablePlant(mc.world.getBlockState(placement.pos()))) {
                if (!breakBlockInstantly(placement.supportHit())) return false;
                setPendingAnchor(placement.pos());
                return true;
            }
            if (isBlastAffected(placement.supportHit().getBlockPos())) return false;
            if (!placeItem(Items.RESPAWN_ANCHOR, placement.supportHit())) return false;
            trackAnchor(placement.pos());
            pendingAnchorPlacements.add(placement.pos().toImmutable());
            return true;
        }

        trackAnchor(placement.pos());
        if (recentBlast && lastBlastLethal) return false;
        if (countFacingObsidian(placement.pos()) < anchorProtection.getValue()) {
            CrystalPlacement.ShieldPlacement shield = CrystalPlacement.findAnchorShieldPlacement(placement.pos(), entity,
                    CrystalPlacement.hasTotemAvailable(), throughWalls(), damageLimits());
            if (shield != null && !isBlastAffected(shield.hit().getBlockPos())) {
                renderPos = shield.pos();
                return placeItem(Items.OBSIDIAN, shield.hit());
            }
        }
        if (mc.player.shouldCancelInteraction()) return false;
        if (anchorCharges(placement.pos()) == 0) {
            if (pendingAnchorPlacements.contains(placement.pos())) return false;
            if (!placeItem(Items.GLOWSTONE, placement.hit())) return false;
            trackAnchor(placement.pos());
            return true;
        }
        if (recentBlast) return false;
        if (!detonateAnchor(placement.hit())) return false;
        anchorPositions.remove(placement.pos());
        onAnchorExploded(Vec3d.ofCenter(placement.pos()), placement.damage().target(), entity);
        return true;
    }

    private void onAnchorExploded(Vec3d position, float damage, LivingEntity entity) {
        ticksSinceAnchorBlast = 0;
        lastAnchorBlastPos = position;
        lastBlastLethal = entity != null && damage >= entity.getHealth() + entity.getAbsorptionAmount();
        if (lastBlastLethal || damage >= minTargetDamage.getValue()) resetKillBlastTicks();
    }

    private boolean isRecentAnchorBlast() {
        return ticksSinceAnchorBlast < 10 && ticksSinceAnchorBlast * 50L < ping() + 50L;
    }

    private boolean isBlastAffected(BlockPos pos) {
        if (!isRecentAnchorBlast() || lastAnchorBlastPos == null) return false;
        if (lastBlastLethal) return true;
        return pos.isWithinDistance(lastAnchorBlastPos, 10.0D) && mc.world.getBlockState(pos).getBlock().getBlastResistance() < 600.0F;
    }

    private int anchorCharges(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        return state.isOf(Blocks.RESPAWN_ANCHOR) ? state.get(RespawnAnchorBlock.CHARGES) : 0;
    }

    private void trackAnchor(BlockPos pos) {
        BlockPos immutable = pos.toImmutable();
        trackedAnchors.add(immutable);
        if (!anchorPositions.contains(immutable)) anchorPositions.add(immutable);
    }

    private void setPendingAnchor(BlockPos pos) {
        pendingAnchorPos = pos.toImmutable();
        pendingAnchorTimer.reset();
    }

    private int countFacingObsidian(BlockPos pos) {
        Vec3d toPlayer = mc.player.getEyePos().subtract(Vec3d.ofCenter(pos)).normalize();
        int count = 0;
        for (Direction direction : Direction.values()) {
            if (direction.getDoubleVector().dotProduct(toPlayer) >= 0.0D && mc.world.getBlockState(pos.offset(direction)).isOf(Blocks.OBSIDIAN)) count++;
        }
        return count;
    }

    private boolean placeItem(Item item, BlockHitResult hit) {
        if (mc.player.getOffHandStack().isOf(item)) return interactBlock(Hand.OFF_HAND, hit, item);
        int slot = findItemSlot(item);
        return slot != -1 && interactWithSlot(slot, hit, item);
    }

    private boolean interactWithSlot(int slot, BlockHitResult hit, Item item) {
        if (silentSlots()) return withHotbarSlot(slot, () -> interactBlock(Hand.MAIN_HAND, hit, item));
        if (mc.player.getInventory().getSelectedSlot() != slot) setSelectedSlot(slot);
        return interactBlock(Hand.MAIN_HAND, hit, item);
    }

    private boolean interactBlock(Hand hand, BlockHitResult hit, Item item) {
        boolean anchor = mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR);
        BlockHitResult aimed = aimAtBlockHit(hit);
        if (aimed == null || !anchor && aimed.getSide() != hit.getSide()) return false;
        return sendInteract(hand, aimed, item);
    }

    private BlockHitResult aimAtBlockHit(BlockHitResult hit) {
        float range = (float) mc.player.getBlockInteractionRange();
        renderHitVec = hit.getPos();
        aimAt(hit.getPos());
        Angle rotation = RotationController.INSTANCE.getRotation();
        BlockHitResult result;
        if (throughWalls()) {
            result = CombatRaycast.raycastBlock(hit.getBlockPos(), rotation.getYaw(), rotation.getPitch(), range);
        } else {
            HitResult raycast = CombatRaycast.raycastBlocks(rotation.getYaw(), rotation.getPitch(), range, false);
            result = raycast instanceof BlockHitResult blockHit ? blockHit : null;
        }
        return result != null && result.getBlockPos().equals(hit.getBlockPos()) ? result : null;
    }

    private boolean breakBlockInstantly(BlockHitResult hit) {
        BlockHitResult aimed = aimAtBlockHit(hit);
        if (aimed == null) return false;
        BlockPos pos = aimed.getBlockPos();
        PlayerIntersectionUtil.sendSequencedPacket(sequence -> {
            mc.world.setBlockState(pos, mc.world.getFluidState(pos).getBlockState(), 3);
            return new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.START_DESTROY_BLOCK, pos, aimed.getSide(), sequence);
        });
        mc.player.swingHand(Hand.MAIN_HAND);
        return true;
    }

    private boolean sendInteract(Hand hand, BlockHitResult hit, Item item) {
        renderHitVec = hit.getPos();
        boolean anchor = mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR);
        PlayerIntersectionUtil.sendSequencedPacket(sequence -> {
            predictInteraction(item, hit);
            return new PlayerInteractBlockC2SPacket(hand, hit, sequence);
        });
        if (anchor && visuals.isValue() && placeAnimation.isValue()) renderer.onAnchorHit(hit);
        mc.player.swingHand(hand);
        return true;
    }

    private void predictInteraction(Item item, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.world.getBlockState(pos);
        if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
            int charges = state.get(RespawnAnchorBlock.CHARGES);
            if (item == Items.GLOWSTONE) {
                if (charges < 4) mc.world.setBlockState(pos, state.with(RespawnAnchorBlock.CHARGES, charges + 1), 3);
            } else if (charges > 0) {
                mc.world.setBlockState(pos, Blocks.AIR.getDefaultState(), 3);
            }
        } else if (item instanceof BlockItem blockItem) {
            BlockPos placePos = state.isReplaceable() ? pos : pos.offset(hit.getSide());
            if (mc.world.getBlockState(placePos).isReplaceable()) mc.world.setBlockState(placePos, blockItem.getBlock().getDefaultState(), 3);
        }
    }

    private int findDetonatorSlot() {
        int totem = CrystalPlacement.findHotbarIndex(Items.TOTEM_OF_UNDYING);
        if (totem != -1) {
            ItemStack stack = mc.player.getInventory().getStack(totem);
            if (isDetonatorItem(stack) && !mc.player.getItemCooldownManager().isCoolingDown(stack)) return totem;
        }
        int selected = mc.player.getInventory().getSelectedSlot();
        if (isDetonatorItem(mc.player.getInventory().getStack(selected))) return selected;
        int size = Math.min(36, mc.player.getInventory().size());
        for (int i = 0; i < size; i++) {
            if (isDetonatorItem(mc.player.getInventory().getStack(i))) return i;
        }
        return -1;
    }

    private boolean canDetonateAnchor() {
        int slot = findDetonatorSlot();
        if (slot == -1) return false;
        int hotbar = slot < 9 ? slot : findFreeHotbarSlot();
        if (hotbar == -1) return false;
        return !mc.player.getOffHandStack().isOf(Items.GLOWSTONE) || findNonGlowstoneSlot(hotbar) != -1;
    }

    private boolean isDetonatorItem(ItemStack stack) {
        return !stack.isEmpty() && !(stack.getItem() instanceof BlockItem);
    }

    private boolean detonateAnchor(BlockHitResult hit) {
        int slot = moveToHotbar(findDetonatorSlot());
        if (slot == -1) return false;
        boolean glowstoneOffhand = mc.player.getOffHandStack().isOf(Items.GLOWSTONE);
        int swapSlot = glowstoneOffhand ? findNonGlowstoneSlot(slot) : -1;
        if (glowstoneOffhand && swapSlot == -1) return false;
        if (glowstoneOffhand) clickSlot(swapSlot, 40, SlotActionType.SWAP);
        try {
            return interactWithSlot(slot, hit, mc.player.getInventory().getStack(slot).getItem());
        } finally {
            if (glowstoneOffhand) clickSlot(swapSlot, 40, SlotActionType.SWAP);
        }
    }

    private int findNonGlowstoneSlot(int exclude) {
        for (int i = 35; i >= 0; i--) {
            if (i != exclude && !mc.player.getInventory().getStack(i).isOf(Items.GLOWSTONE)) return i < 9 ? i + 36 : i;
        }
        return -1;
    }

    private int findItemSlot(Item item) {
        if (mc.player == null) return -1;
        int hotbar = CrystalPlacement.findHotbarIndex(item);
        return hotbar != -1 ? hotbar : moveToHotbar(CrystalPlacement.findLastInventoryIndex(item));
    }

    private int moveToHotbar(int slot) {
        if (slot < 0 || slot >= 36) return -1;
        if (slot < 9) return slot;
        int free = findFreeHotbarSlot();
        if (free == -1) return -1;
        clickSlot(slot, free, SlotActionType.SWAP);
        return free;
    }

    private int findFreeHotbarSlot() {
        int selected = mc.player.getInventory().getSelectedSlot();
        AutoTotem autoTotem = AutoTotem.getInstance();
        int limit = isDonut() && autoTotem != null && autoTotem.isState() ? 8 : 9;
        for (int i = 0; i < limit; i++) {
            if (i != selected && mc.player.getInventory().getStack(i).isEmpty()) return i;
        }
        for (int i = limit - 1; i >= 0; i--) {
            if (i != selected) return i;
        }
        return -1;
    }

    private void clickSlot(int slot, int button, SlotActionType action) {
        if (mc.player == null || mc.interactionManager == null) return;
        mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, slot, button, action, mc.player);
    }

    private boolean withHotbarSlot(int slot, java.util.function.BooleanSupplier action) {
        if (slot < 0 || slot > 8 || action == null || mc.player == null) return false;
        int selected = mc.player.getInventory().getSelectedSlot();
        if (selected == slot) return action.getAsBoolean();
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        try {
            return action.getAsBoolean();
        } finally {
            mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(selected));
        }
    }

    private void setSelectedSlot(int slot) {
        if (slot < 0 || slot > 8 || mc.interactionManager == null) return;
        mc.player.getInventory().setSelectedSlot(slot);
        mc.interactionManager.syncSelectedSlot();
    }

    private Slot findSlotReverse(Item item) {
        List<Slot> slots = mc.player.currentScreenHandler.slots;
        for (int i = slots.size() - 1; i >= 0; i--) {
            ItemStack stack = slots.get(i).getStack();
            if (!stack.isEmpty() && stack.isOf(item)) return slots.get(i);
        }
        return null;
    }

    private boolean isThrowerIdle() {
        if (pearlThrowQueued && System.currentTimeMillis() - pearlQueuedAt > 1500L) pearlThrowQueued = false;
        return !pearlThrowQueued;
    }

    private void throwPearl(Slot slot, Hand hand) {
        pearlThrowQueued = true;
        pearlQueuedAt = System.currentTimeMillis();
        if (hand == Hand.OFF_HAND) {
            clickSlot(slot.id, 40, SlotActionType.SWAP);
            sendPearl(Hand.OFF_HAND);
            clickSlot(slot.id, 40, SlotActionType.SWAP);
            return;
        }
        ScreenWalkInventorySync.swapUseRestore(slot, () -> sendPearl(Hand.MAIN_HAND));
    }

    private void sendPearl(Hand hand) {
        try {
            if (mc.player == null || pearlRotation == null) return;
            float yaw = RotationController.INSTANCE.getRotation().getYaw();
            float aimYaw = yaw + MathHelper.wrapDegrees(pearlRotation[0] - yaw);
            float aimPitch = pearlRotation[1];
            RotationController.setForcedInteractAngle(new Angle(aimYaw, aimPitch));
            try {
                PlayerIntersectionUtil.sendSequencedPacket(sequence -> new PlayerInteractItemC2SPacket(hand, sequence, aimYaw, aimPitch));
            } finally {
                RotationController.setForcedInteractAngle(null);
            }
            mc.player.swingHand(hand);
        } finally {
            pearlThrowQueued = false;
        }
    }

    private void resetAim() {
        aimPoint = null;
        nextJitterTime = 0L;
        yawJitter = 0.0F;
        pitchJitter = 0.0F;
    }

    private void aimAt(Vec3d point) {
        aimPoint = point;
        if (aim.isValue()) applyRotation(point, false);
    }

    private void applyRotation(Vec3d point, boolean jitter) {
        long now = System.currentTimeMillis();
        if (jitter && now >= nextJitterTime) {
            float spread = aimRandomization.getValue();
            yawJitter = spread > 0.0F ? CombatRandom.randomFloat(-spread, spread) : 0.0F;
            pitchJitter = spread > 0.0F ? CombatRandom.randomFloat(-spread, spread) : 0.0F;
            nextJitterTime = now + 300L;
        }
        float[] rotation = RotationMath.rotations(mc.player.getEyePos(), point);
        float scale = CombatRandom.randomBoolean() ? CombatRandom.randomLerp(0.3F, 0.4F) : CombatRandom.randomLerp(0.6F, 0.8F);
        float speed = MathHelper.lerp(CombatRandom.randomFloat(0.0F, 1.0F), CombatRandom.randomLerp(60.0F, 75.0F), 0.1F)
                * scale * (100.0F / aimSmoothness.getValue());
        float yaw = jitter ? rotation[0] + yawJitter : rotation[0];
        float pitch = MathHelper.clamp(jitter ? rotation[1] + pitchJitter : rotation[1], -90.0F, 90.0F);
        rotateNow(yaw, pitch, speed, speed / 2.0F);
    }

    private void rotateNow(float yaw, float pitch, float yawSpeed, float pitchSpeed) {
        Angle next = StepAngleSmoothMode.step(RotationController.INSTANCE.getRotation(), new Angle(yaw, pitch), yawSpeed, pitchSpeed);
        RotationController.INSTANCE.setRotation(next);
        RotationController.INSTANCE.rotateTo(rotationConfig.createRotationPlan(next, next.toVector(), null, 1), 3, TaskPriority.HIGH_IMPORTANCE_3, this);
    }

    private boolean throughWalls() {
        return options.isSelected("Through Walls");
    }

    private boolean silentSlots() {
        return options.isSelected("Silent Slots");
    }

    private BlockPos findNearestHole(BlockPos feet, double range, int maxY, Vec3d targetPos) {
        if (mc.world == null) return null;
        int radius = MathHelper.ceil(range);
        int top = Math.min(feet.getY(), maxY);
        int bottom = Math.max(top - 2, feet.getY() - 3);
        if (bottom > top) return null;
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos candidate : HoleScanner.findHoles(new BlockPos(feet.getX() - radius, bottom, feet.getZ() - radius),
                new BlockPos(feet.getX() + radius, top, feet.getZ() + radius))) {
            boolean tooFar = feet.getSquaredDistance(candidate.getX(), feet.getY(), candidate.getZ()) > range * range;
            double distance = targetPos.squaredDistanceTo(candidate.getX() + 0.5D, targetPos.y, candidate.getZ() + 0.5D);
            if (!tooFar && distance <= bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private boolean canWalkTo(BlockPos destination) {
        if (mc.player == null || mc.world == null || destination == null) return false;
        Box box = mc.player.getBoundingBox();
        double dx = destination.getX() + 0.5D - mc.player.getX();
        double dz = destination.getZ() + 0.5D - mc.player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 0.5D) return true;
        double dirX = dx / distance;
        double dirZ = dz / distance;
        double floor = box.minY;
        for (double step = 0.5D; step < distance; step += 0.5D) {
            Box moved = box.offset(dirX * step, floor - box.minY, dirZ * step);
            if (mc.world.getBlockCollisions(mc.player, moved).iterator().hasNext()) {
                if (++floor - box.minY > 1.0D) return false;
                moved = box.offset(dirX * step, floor - box.minY, dirZ * step);
                if (mc.world.getBlockCollisions(mc.player, moved).iterator().hasNext()) return false;
            }
            for (Box below = new Box(moved.minX, floor - 1.0D, moved.minZ, moved.maxX, floor, moved.maxZ);
                 !mc.world.getBlockCollisions(mc.player, below).iterator().hasNext();
                 below = below.offset(0.0D, -1.0D, 0.0D)) {
                if (floor <= destination.getY()) return false;
                floor--;
            }
        }
        return true;
    }

    private void steerToBlock(InputEvent e, BlockPos pos) {
        Box below = mc.player.getBoundingBox().offset(0.0D, -0.1D, 0.0D);
        if (!mc.world.getBlockCollisions(mc.player, below).iterator().hasNext()) {
            setMovement(e, 0, 0);
            return;
        }
        double dx = pos.getX() + 0.5D - mc.player.getX();
        double dz = pos.getZ() + 0.5D - mc.player.getZ();
        double distance = Math.max(Math.sqrt(dx * dx + dz * dz), 1.0E-4D);
        BlockPos ground = BlockPos.ofFloored(mc.player.getX(), mc.player.getBoundingBox().minY - 0.500001D, mc.player.getZ());
        double reach = distance * (1.0D - mc.world.getBlockState(ground).getBlock().getSlipperiness() * 0.91D);
        Vec3d velocity = mc.player.getVelocity();
        double wantX = dx / distance * reach - velocity.x;
        double wantZ = dz / distance * reach - velocity.z;
        if (Math.sqrt(wantX * wantX + wantZ * wantZ) < 0.04D) {
            setMovement(e, 0, 0);
            return;
        }
        float yaw = mc.player.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        double sin = MathHelper.sin(yaw);
        double cos = MathHelper.cos(yaw);
        double forward = wantZ * cos - wantX * sin;
        double strafe = wantX * cos + wantZ * sin;
        if (mc.player.horizontalCollision) {
            setMovement(e, (int) Math.signum(forward), (int) Math.signum(strafe));
            return;
        }
        int bestForward = 0;
        int bestStrafe = 0;
        double bestScore = -Double.MAX_VALUE;
        for (int f = -1; f <= 1; f++) {
            for (int s = -1; s <= 1; s++) {
                if (f == 0 && s == 0) continue;
                double score = (f * forward + s * strafe) / Math.sqrt(f * f + s * s);
                if (score > bestScore) {
                    bestScore = score;
                    bestForward = f;
                    bestStrafe = s;
                }
            }
        }
        setMovement(e, bestForward, bestStrafe);
    }

    private void setMovement(InputEvent e, int forward, int strafe) {
        PlayerInput input = e.getInput();
        e.setInput(new PlayerInput(forward > 0, forward < 0, strafe > 0, strafe < 0, input.jump(), input.sneak(), input.sprint()));
    }

    private static final class Timer {
        private long time = System.currentTimeMillis();

        boolean hasPassed(long ms) {
            return System.currentTimeMillis() - ms >= time;
        }

        void reset() {
            time = System.currentTimeMillis();
        }

        void delay(long ms) {
            time = System.currentTimeMillis() + ms;
        }
    }
}
