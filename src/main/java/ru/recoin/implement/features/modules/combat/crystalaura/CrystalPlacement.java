package ru.recoin.implement.features.modules.combat.crystalaura;

import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import lombok.experimental.UtilityClass;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.attribute.EnvironmentAttributes;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.combat.AimPoints;
import ru.recoin.common.util.combat.CombatRaycast;
import ru.recoin.common.util.combat.RotationMath;
import ru.recoin.implement.features.modules.combat.Aura;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import java.util.Collection;
import java.util.List;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

@UtilityClass
public class CrystalPlacement {
    private MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public LivingEntity findTarget() {
        MinecraftClient mc = mc();
        Aura aura = Aura.getInstance();
        if (aura != null && aura.isState() && isValidTarget(aura.getTarget())) return aura.getTarget();
        LivingEntity remembered = aura == null ? null : aura.getLastTarget();
        if (isValidTarget(remembered)) return remembered;

        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1.0F);
        PlayerEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!isEnemyPlayer(player)) continue;
            double distance = mc.player.distanceTo(player);
            if (distance > 10.0D) continue;
            double facing = look.dotProduct(player.getEntityPos().subtract(eye).normalize());
            if (facing < 0.0D && distance > 3.5D) continue;
            double score = distance + (1.0D - facing) * 4.0D;
            if (score < bestScore) {
                bestScore = score;
                best = player;
            }
        }
        return best;
    }

    public boolean isValidTarget(LivingEntity entity) {
        return entity != null && entity.isAlive() && mc().player.distanceTo(entity) <= 10.0F;
    }

    private boolean isEnemyPlayer(PlayerEntity player) {
        return player != mc().player && player.isAlive() && !player.isSpectator() && !player.isCreative()
                && !FriendUtils.isFriend(player.getGameProfile().name());
    }

    public boolean isInteractable(BlockPos pos, LivingEntity target) {
        MinecraftClient mc = mc();
        BlockState state = mc.world.getBlockState(pos);
        double range = mc.player.getBlockInteractionRange();
        Vec3d eye = mc.player.getEyePos();
        boolean reachable = eye.squaredDistanceTo(CombatRaycast.clampToBox(eye, new Box(pos))) <= range * range;
        if (state.isOf(Blocks.RESPAWN_ANCHOR)) return reachable;
        Vec3d center = Vec3d.ofCenter(pos);
        boolean nearTarget = center.squaredDistanceTo(CombatRaycast.clampToBox(center, target.getBoundingBox())) <= 25.0D;
        return nearTarget && reachable && state.isReplaceable();
    }

    public CrystalAttack findCrystalToAttack(LivingEntity target, DamageLimits limits, BlockPos placedCrystal, IntSet attacked) {
        MinecraftClient mc = mc();
        double range = mc.player.getEntityInteractionRange();
        float health = effectiveHealth();
        CrystalAttack best = null;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity crystal) || !crystal.isAlive() || attacked.contains(crystal.getId())) continue;
            BlockHitResult topHit = findTopFaceHit(crystal.getBlockPos().down(), crystal.getBoundingBox());
            Vec3d aim = topHit != null ? topHit.getPos() : findVisibleBoxPoint(crystal.getBoundingBox(), range);
            if (aim == null) continue;
            boolean ours = crystal.getBlockPos().equals(placedCrystal);
            Damage damage = explosionDamage(crystal.getEntityPos(), target);
            boolean selfOk = damage.self() <= limits.maxSelfDamage() && damage.self() < health - 0.5F;
            if (ours && selfOk) return new CrystalAttack(crystal, aim, damage);
            if (isSafeForSelf(damage, target, limits) && (best == null || damage.isBetterThan(best.damage()))) {
                best = new CrystalAttack(crystal, aim, damage);
            }
        }
        return best;
    }

    private Vec3d findVisibleBoxPoint(Box box, double range) {
        Vec3d eye = mc().player.getEyePos();
        if (eye.squaredDistanceTo(CombatRaycast.clampToBox(eye, box)) > range * range) return null;
        Box inner = box.contract(0.05D);
        Vec3d point = CombatRaycast.clampToBox(eye, inner);
        if (!CombatRaycast.canSee(eye, point)) {
            point = null;
            double bestDistance = Double.MAX_VALUE;
            for (int x = 0; x <= 4; x++) {
                for (int y = 0; y <= 4; y++) {
                    for (int z = 0; z <= 4; z++) {
                        if (x != 0 && x != 4 && y != 0 && y != 4 && z != 0 && z != 4) continue;
                        Vec3d candidate = new Vec3d(inner.minX + (inner.maxX - inner.minX) * x / 4.0D,
                                inner.minY + (inner.maxY - inner.minY) * y / 4.0D,
                                inner.minZ + (inner.maxZ - inner.minZ) * z / 4.0D);
                        double distance = eye.squaredDistanceTo(candidate);
                        if (distance < bestDistance && CombatRaycast.canSee(eye, candidate)) {
                            bestDistance = distance;
                            point = candidate;
                        }
                    }
                }
            }
            if (point == null) return null;
        }
        double reach = box.raycast(eye, point).map(eye::distanceTo).orElse(0.0D);
        return reach <= range ? point : null;
    }

    public Placement findBestCrystalPlacement(LivingEntity target, boolean throughWalls, DamageLimits limits, IntSet attacked,
                                               int airborneTicks, boolean mineBase) {
        if (countItem(Items.END_CRYSTAL) == 0) return null;
        boolean hasObsidian = countItem(Items.OBSIDIAN) > 0;
        boolean airborne = airborneTicks > 0;
        Vec3d offset = predictedOffset(target, airborneTicks);
        BlockPos center = BlockPos.ofFloored(target.getEntityPos().add(offset));
        int depth = airborne ? 2 + airDepthBelow(center) : 2;
        Placement bestDirect = null;
        Placement bestSupported = null;
        for (BlockPos pos : BlockPos.iterate(center.add(-3, -depth, -3), center.add(3, 1, 3))) {
            Placement candidate = evaluateCrystalPosition(pos.toImmutable(), target, offset, hasObsidian, throughWalls, limits, attacked);
            if (candidate == null) continue;
            boolean supported = candidate.supportHit() != null;
            Placement current = supported ? bestSupported : bestDirect;
            if (current == null || candidate.damage().isBetterThan(current.damage())) {
                if (supported) bestSupported = candidate;
                else bestDirect = candidate;
            }
        }

        Placement chosen = airborne && bestDirect != null && bestSupported != null
                && bestSupported.damage().target() > 1.1F * bestDirect.damage().target()
                ? bestSupported
                : bestDirect != null ? bestDirect : bestSupported;
        if (mineBase && !airborne && hasObsidian) {
            float wanted = chosen == null ? 0.0F : 1.5F * chosen.damage().target();
            if (wanted > ExplosionCalc.maxExplosionDamage(target)) return chosen;
            Placement mine = findMinePlacement(target, throughWalls, limits, attacked, wanted);
            return mine != null ? mine : chosen;
        }
        return chosen;
    }

    public Placement evaluateCrystalPlacement(BlockPos pos, LivingEntity target, boolean throughWalls, DamageLimits limits,
                                              IntSet attacked, int airborneTicks) {
        boolean hasObsidian = countItem(Items.OBSIDIAN) > 0;
        return evaluateCrystalPosition(pos, target, predictedOffset(target, airborneTicks), hasObsidian, throughWalls, limits, attacked);
    }

    private Placement evaluateCrystalPosition(BlockPos pos, LivingEntity target, Vec3d offset, boolean hasObsidian,
                                              boolean throughWalls, DamageLimits limits, IntSet attacked) {
        MinecraftClient mc = mc();
        BlockState state = mc.world.getBlockState(pos);
        boolean base = state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
        if (!base && (!hasObsidian || !canPlaceObsidian(pos))) return null;
        if (!isCrystalSpaceFree(pos, attacked)) return null;
        Box crystalBox = crystalBox(pos);
        if (findVisibleBoxPoint(crystalBox, mc.player.getEntityInteractionRange()) == null) return null;
        Box targetBox = target.getBoundingBox().offset(offset);
        Vec3d targetCenter = targetBox.getCenter();
        Vec3d targetTop = new Vec3d(targetCenter.x, targetBox.maxY, targetCenter.z);
        if (!canExplosionReach(pos, base ? targetTop : targetCenter)) return null;
        BlockHitResult hit = findTopFaceHit(pos, crystalBox);
        if (hit == null) hit = base ? interactHit(pos, throughWalls) : placeHit(pos, throughWalls);
        if (hit == null) return null;
        Damage damage = new Damage(ExplosionCalc.crystalOnBase(pos, target, offset), ExplosionCalc.crystalOnBase(pos, mc.player));
        if (!isSafeForSelf(damage, target, limits)) return null;
        return base ? new Placement(pos, hit, null, null, damage) : new Placement(pos, null, hit, null, damage);
    }

    private boolean isCrystalSpaceFree(BlockPos pos, IntSet attacked) {
        MinecraftClient mc = mc();
        if (!mc.world.isAir(pos.up())) return false;
        Box space = new Box(pos.getX(), pos.getY() + 1, pos.getZ(), pos.getX() + 1, pos.getY() + 3, pos.getZ() + 1);
        return mc.world.getOtherEntities(null, space, entity -> !attacked.contains(entity.getId())).isEmpty();
    }

    private boolean canExplosionReach(BlockPos pos, Vec3d point) {
        Vec3d explosion = Vec3d.ofCenter(pos).add(0.0D, 0.5D, 0.0D);
        boolean throughBase = new Box(pos).raycast(explosion.add(0.0D, 0.01D, 0.0D), point).isPresent();
        return !throughBase && hasClearLine(explosion, point);
    }

    private Placement findMinePlacement(LivingEntity target, boolean throughWalls, DamageLimits limits, IntSet attacked, float wanted) {
        MinecraftClient mc = mc();
        int pickaxe = findBestPickaxeSlot();
        if (pickaxe == -1 || !mc.player.isOnGround()) return null;
        ItemStack tool = mc.player.getInventory().getStack(pickaxe);
        Vec3d targetPos = target.getEntityPos();
        Vec3d targetCenter = target.getBoundingBox().getCenter();
        BlockPos feet = target.getBlockPos();
        Placement best = null;
        double bestScore = 0.0D;
        for (BlockPos mutablePos : BlockPos.iterate(feet.add(-2, -2, -2), feet.add(2, -1, 2))) {
            BlockPos pos = mutablePos.toImmutable();
            if (breakTicks(tool, pos) > 4 || !isCrystalSpaceFree(pos, attacked)) continue;
            if (findVisibleBoxPoint(crystalBox(pos), mc.player.getEntityInteractionRange()) == null) continue;
            if (!canExplosionReach(pos, targetCenter)) continue;
            Damage damage = new Damage(ExplosionCalc.crystalOnBase(pos, target, Vec3d.ZERO), ExplosionCalc.crystalOnBase(pos, mc.player));
            double score = damage.target() * (1.0D + 0.2D * Math.max(0.0D, facingFactor(target, targetPos, pos)));
            if (damage.target() >= wanted && score > bestScore && isSafeForSelf(damage, target, limits)) {
                BlockHitResult hit = interactHit(pos, throughWalls);
                if (hit != null && canMineBlock(pos)) {
                    best = new Placement(pos, null, null, hit, damage);
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private boolean canMineBlock(BlockPos pos) {
        MinecraftClient mc = mc();
        ExplosionCalc.SimulatedBlockView view = new ExplosionCalc.SimulatedBlockView(mc.world, pos, Blocks.AIR.getDefaultState());
        Vec3d eye = mc.player.getEyePos();
        double range = mc.player.getBlockInteractionRange();
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.offset(direction);
            Direction face = direction.getOpposite();
            if (direction == Direction.UP || !isSolidSupportFace(neighbour, face)) continue;
            Vec3d faceCenter = Vec3d.ofCenter(neighbour).add(Vec3d.of(face.getVector()).multiply(0.5D));
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    Vec3d point = switch (face.getAxis()) {
                        case X -> faceCenter.add(0.0D, 0.35D * a, 0.35D * b);
                        case Y -> faceCenter.add(0.35D * a, 0.0D, 0.35D * b);
                        case Z -> faceCenter.add(0.35D * a, 0.35D * b, 0.0D);
                    };
                    Vec3d end = point.add(point.subtract(eye).normalize().multiply(0.05D));
                    BlockHitResult hit = view.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE,
                            RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
                    if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(neighbour) && hit.getSide() == face
                            && eye.squaredDistanceTo(hit.getPos()) <= range * range) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public int findBestPickaxeSlot() {
        MinecraftClient mc = mc();
        BlockState stone = Blocks.STONE.getDefaultState();
        int best = -1;
        float bestSpeed = 0.0F;
        int size = Math.min(36, mc.player.getInventory().size());
        for (int i = 0; i < size; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isIn(ItemTags.PICKAXES)) continue;
            float speed = miningSpeed(stack, stone);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                best = i;
            }
        }
        return best;
    }

    public int breakTicks(ItemStack tool, BlockPos pos) {
        MinecraftClient mc = mc();
        BlockState state = mc.world.getBlockState(pos);
        float hardness = state.getHardness(mc.world, pos);
        boolean breakable = hardness > 0.0F && !state.isReplaceable() && !state.hasBlockEntity()
                && state.getFluidState().isEmpty() && !state.isOf(Blocks.OBSIDIAN);
        if (!breakable || mc.player.hasStatusEffect(StatusEffects.MINING_FATIGUE) || !tool.isSuitableFor(state)) return Integer.MAX_VALUE;
        float progress = miningSpeed(tool, state) / hardness / 30.0F;
        return progress >= 1.0F ? 0 : MathHelper.ceil(1.0F / progress);
    }

    private float miningSpeed(ItemStack tool, BlockState state) {
        MinecraftClient mc = mc();
        float speed = tool.getMiningSpeedMultiplier(state);
        int efficiency = EnchantmentHelper.getLevel(mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT)
                .getOrThrow(Enchantments.EFFICIENCY), tool);
        if (speed > 1.0F && efficiency > 0) speed += efficiency * efficiency + 1;
        if (StatusEffectUtil.hasHaste(mc.player)) speed *= 1.0F + (StatusEffectUtil.getHasteAmplifier(mc.player) + 1) * 0.2F;
        float total = speed * (float) mc.player.getAttributeValue(EntityAttributes.BLOCK_BREAK_SPEED);
        if (mc.player.isSubmergedIn(FluidTags.WATER)) total *= (float) mc.player.getAttributeValue(EntityAttributes.SUBMERGED_MINING_SPEED);
        return mc.player.isOnGround() ? total : total / 5.0F;
    }

    private Vec3d predictedOffset(LivingEntity target, int ticks) {
        return ticks > 0 ? predictMotion(target, ticks) : Vec3d.ZERO;
    }

    private Vec3d predictMotion(LivingEntity target, int ticks) {
        MinecraftClient mc = mc();
        Vec3d motion = new Vec3d(target.getX() - target.lastX, target.getY() - target.lastY, target.getZ() - target.lastZ);
        if (target.isGliding() || target.isClimbing() || target.isTouchingWater() || target.hasVehicle() || motion.lengthSquared() > 9.0D) {
            return Vec3d.ZERO;
        }
        Box box = target.getBoundingBox();
        Vec3d offset = Vec3d.ZERO;
        for (int i = 0; i < ticks; i++) {
            Vec3d wanted = new Vec3d(motion.x, (motion.y - 0.08D) * 0.98D, motion.z);
            Vec3d moved = Entity.adjustMovementForCollisions(target, wanted, box.offset(offset), mc.world, List.of());
            offset = offset.add(moved);
            boolean landed = wanted.y < 0.0D && moved.y != wanted.y;
            double friction = landed ? 1.0D : 0.91D;
            motion = new Vec3d(moved.x == wanted.x ? wanted.x * friction : 0.0D, landed ? 0.0D : wanted.y,
                    moved.z == wanted.z ? wanted.z * friction : 0.0D);
        }
        return offset;
    }

    private double facingFactor(LivingEntity target, Vec3d targetPos, BlockPos pos) {
        Vec3d toBlock = new Vec3d(pos.getX() + 0.5D - targetPos.x, 0.0D, pos.getZ() + 0.5D - targetPos.z);
        return toBlock.lengthSquared() < 0.09D ? 0.0D : -Vec3d.fromPolar(0.0F, target.getYaw()).dotProduct(toBlock.normalize());
    }

    private int airDepthBelow(BlockPos pos) {
        int depth = 0;
        while (depth < 5 && mc().world.getBlockState(pos.down(depth + 1)).isReplaceable()) depth++;
        return depth;
    }

    public Placement findBestAnchorPlacement(LivingEntity target, BlockPos pending, Collection<BlockPos> known, boolean canDetonate,
                                             boolean hasTotem, boolean throughWalls, DamageLimits limits, int ticks) {
        Vec3d offset = predictMotion(target, ticks);
        Vec3d predicted = target.getEntityPos().add(offset);
        Box box = target.getBoundingBox().offset(offset);
        BlockPos center = BlockPos.ofFloored(predicted);
        int depth = 1 + airDepthBelow(center);
        double facingWeight = target.isOnGround() ? 0.3D : 0.0D;
        float targetHealth = target.getHealth() + target.getAbsorptionAmount();
        Placement best = null;
        int bestDistance = Integer.MAX_VALUE;
        boolean bestLethal = false;
        double bestScore = 0.0D;
        for (BlockPos mutablePos : BlockPos.iterate(center.add(-5, -depth, -5), center.add(5, 1, 5))) {
            BlockPos pos = mutablePos.toImmutable();
            if (pos.equals(pending) || known.contains(pos)) continue;
            boolean existing = mc().world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR);
            boolean far = Math.abs(pos.getX() - center.getX()) > 3 || Math.abs(pos.getZ() - center.getZ()) > 3;
            if (!existing && far) continue;
            Placement candidate = evaluateAnchorPosition(pos, target, offset, null, canDetonate, hasTotem, throughWalls, limits);
            if (candidate == null) continue;
            Vec3d anchorCenter = Vec3d.ofCenter(pos);
            int distance = (int) anchorCenter.distanceTo(CombatRaycast.clampToBox(anchorCenter, box));
            float damage = candidate.damage().target();
            boolean lethal = damage >= targetHealth;
            double facing = Math.max(0.0D, facingFactor(target, predicted, pos));
            double score = damage * (1.0D + facingWeight * facing) - candidate.damage().self();
            boolean better;
            if (best == null) better = true;
            else if (lethal != bestLethal) better = lethal;
            else if (distance != bestDistance) better = distance < bestDistance;
            else better = score > bestScore || score == bestScore && candidate.supportHit() == null && best.supportHit() != null;
            if (better) {
                best = candidate;
                bestDistance = distance;
                bestLethal = lethal;
                bestScore = score;
            }
        }
        return best;
    }

    public Placement evaluateAnchorPosition(BlockPos pos, LivingEntity target, Vec3d offset, BlockPos current, boolean canDetonate,
                                            boolean hasTotem, boolean throughWalls, DamageLimits limits) {
        MinecraftClient mc = mc();
        boolean safeDimension = mc.world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS_GAMEPLAY, pos);
        Vec3d eye = mc.player.getEyePos();
        if (eye.distanceTo(CombatRaycast.clampToBox(eye, new Box(pos))) > mc.player.getBlockInteractionRange()) return null;
        if (safeDimension) return null;

        BlockState state = mc.world.getBlockState(pos);
        boolean existing = state.isOf(Blocks.RESPAWN_ANCHOR);
        if (!existing && (countItem(Items.RESPAWN_ANCHOR) == 0 || !canPlaceAnchor(pos))) return null;
        boolean needsCharge = !existing || state.get(RespawnAnchorBlock.CHARGES) == 0;
        if (needsCharge && countItem(Items.GLOWSTONE) == 0) return null;
        if (!canDetonate) return null;

        BlockHitResult hit = null;
        BlockHitResult supportHit = null;
        if (existing) {
            hit = interactHit(pos, throughWalls);
            if (hit == null) return null;
        } else if (isReplaceablePlant(state)) {
            supportHit = interactHit(pos, throughWalls);
            if (supportHit == null) return null;
        } else {
            supportHit = placeHit(pos, throughWalls);
            if (supportHit == null) return null;
        }

        Damage damage = new Damage(ExplosionCalc.anchorDamage(pos, target, offset), ExplosionCalc.anchorDamage(pos, mc.player));
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        boolean safe = pos.equals(current)
                ? hasTotem || damage.self() < health - 0.5F && damage.self() <= limits.maxSelfDamage()
                : damage.isSafe(health, target.getHealth() + target.getAbsorptionAmount(), limits, hasTotem);
        return safe ? new Placement(pos, hit, supportHit, null, damage) : null;
    }

    public ShieldPlacement findAnchorShieldPlacement(BlockPos anchor, LivingEntity target, boolean hasTotem, boolean throughWalls, DamageLimits limits) {
        MinecraftClient mc = mc();
        if (countItem(Items.OBSIDIAN) == 0) return null;
        Vec3d center = Vec3d.ofCenter(anchor);
        Vec3d toPlayer = mc.player.getEyePos().subtract(center).normalize();
        float unshielded = ExplosionCalc.anchorDamage(anchor, mc.player);
        float targetHealth = target.getHealth() + target.getAbsorptionAmount();
        ShieldPlacement best = null;
        for (Direction direction : Direction.values()) {
            BlockPos shield = anchor.offset(direction);
            Vec3d side = Vec3d.ofCenter(shield).subtract(center).normalize();
            if (side.dotProduct(toPlayer) < 0.0D || !canPlaceObsidian(shield) || !canReachAnchorFace(anchor, shield, throughWalls)) continue;
            BlockHitResult hit = placeHit(shield, throughWalls);
            if (hit == null) continue;
            Damage damage = new Damage(ExplosionCalc.anchorWithShield(anchor, shield, target), ExplosionCalc.anchorWithShield(anchor, shield, mc.player));
            if (damage.self() < unshielded && isSafeDamage(damage, target, limits, hasTotem)
                    && (best == null || damage.isBetterForAnchor(best.damage(), targetHealth))) {
                best = new ShieldPlacement(shield, hit, damage);
            }
        }
        return best;
    }

    public int countShieldableSides(BlockPos pos, int limit) {
        if (limit <= 0 || countItem(Items.OBSIDIAN) == 0) return 0;
        Vec3d toPlayer = mc().player.getEyePos().subtract(Vec3d.ofCenter(pos)).normalize();
        int count = 0;
        for (Direction direction : Direction.values()) {
            if (direction.getDoubleVector().dotProduct(toPlayer) >= 0.0D && canPlaceObsidian(pos.offset(direction))) {
                if (++count == limit) return count;
            }
        }
        return count;
    }

    public BlockingPlacement findSelfProtectPlacement(LivingEntity target, Iterable<BlockPos> knownAnchors, Collection<BlockPos> ownAnchors,
                                                      BlockPos placedCrystal, IntSet attacked, Object2IntMap<BlockPos> threats, boolean throughWalls) {
        MinecraftClient mc = mc();
        if (countItem(Items.OBSIDIAN) == 0) return null;
        Vec3d threat = null;
        BlockPos threatAnchor = null;
        float worst = 0.0F;
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity crystal) || !crystal.isAlive() || crystal.getBlockPos().equals(placedCrystal)
                    || attacked.contains(crystal.getId())) continue;
            Vec3d position = crystal.getEntityPos();
            float selfDamage = ExplosionCalc.crystalDamage(position, mc.player);
            if (selfDamage > worst && selfDamage > ExplosionCalc.crystalDamage(position, target)
                    && threats.getInt(crystal.getBlockPos()) < 2 && isEnemyNear(position, 6.0D)) {
                threat = position;
                threatAnchor = null;
                worst = selfDamage;
            }
        }
        for (BlockPos anchor : knownAnchors) {
            boolean safeDimension = mc.world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS_GAMEPLAY, anchor);
            if (safeDimension || ownAnchors.contains(anchor)) continue;
            float selfDamage = ExplosionCalc.anchorDamage(anchor, mc.player);
            if (selfDamage > worst && selfDamage > ExplosionCalc.anchorDamage(anchor, target)
                    && threats.getInt(anchor) < 2 && isEnemyNear(Vec3d.ofCenter(anchor), 7.0D)) {
                threat = Vec3d.ofCenter(anchor);
                threatAnchor = anchor;
                worst = selfDamage;
            }
        }
        if (threat == null) return null;
        Vec3d explosion = threat;
        BlockPos anchor = threatAnchor;
        ToDoubleFunction<BlockPos> damageWithBlock = anchor == null
                ? block -> ExplosionCalc.crystalWithBlock(explosion, block, mc.player)
                : block -> ExplosionCalc.anchorWithShield(anchor, block, mc.player);
        BlockPos threatPos = anchor == null ? BlockPos.ofFloored(threat) : anchor;
        return findBlockingPlacement(threat, threatPos, worst, damageWithBlock, throughWalls);
    }

    private boolean isEnemyNear(Vec3d point, double radius) {
        for (PlayerEntity player : mc().world.getPlayers()) {
            if (isEnemyPlayer(player) && player.getEyePos().squaredDistanceTo(point) <= radius * radius) return true;
        }
        return false;
    }

    private BlockingPlacement findBlockingPlacement(Vec3d explosion, BlockPos threat, float damage, ToDoubleFunction<BlockPos> damageWithBlock,
                                                    boolean throughWalls) {
        MinecraftClient mc = mc();
        Box playerBox = mc.player.getBoundingBox();
        Vec3d eye = mc.player.getEyePos();
        Vec3d center = playerBox.getCenter();
        Vec3d feet = new Vec3d(center.x, playerBox.minY + 0.1D, center.z);
        double range = mc.player.getBlockInteractionRange();
        Box area = new Box(explosion, eye).union(playerBox).expand(1.0D);
        float bestDamage = damage - 1.0F;
        BlockingPlacement best = null;
        for (BlockPos mutablePos : BlockPos.iterate(BlockPos.ofFloored(area.minX, area.minY, area.minZ), BlockPos.ofFloored(area.maxX, area.maxY, area.maxZ))) {
            Box block = new Box(mutablePos);
            if (eye.squaredDistanceTo(CombatRaycast.clampToBox(eye, block)) > range * range) continue;
            boolean blocks = block.raycast(explosion, eye).isPresent() || block.raycast(explosion, center).isPresent()
                    || block.raycast(explosion, feet).isPresent();
            BlockPos pos = mutablePos.toImmutable();
            if (!blocks || !canPlaceObsidian(pos)) continue;
            float reduced = (float) damageWithBlock.applyAsDouble(pos);
            if (reduced > bestDamage) continue;
            BlockHitResult hit = placeHit(pos, throughWalls);
            if (hit != null) {
                bestDamage = reduced;
                best = new BlockingPlacement(threat, pos, hit);
            }
        }
        return best;
    }

    public BlockHitResult findTopFaceHit(BlockPos pos, Box box) {
        MinecraftClient mc = mc();
        Vec3d eye = mc.player.getEyePos();
        double top = pos.getY() + 1.0D;
        if (eye.y <= top) return null;
        Angle rotation = RotationController.INSTANCE.getRotation();
        Vec3d look = RotationMath.direction(rotation.getYaw(), rotation.getPitch());
        BlockHitResult hit = null;
        if (look.y < 0.0D) {
            Vec3d onTop = eye.add(look.multiply((top - eye.y) / look.y));
            boolean inside = onTop.x > pos.getX() && onTop.x < pos.getX() + 1.0D && onTop.z > pos.getZ() && onTop.z < pos.getZ() + 1.0D;
            if (inside) hit = raycastToPoint(pos, box, onTop);
            if (hit != null) return hit;
        }
        double bestFacing = -2.0D;
        for (int a = 0; a <= 2; a++) {
            for (int b = 0; b <= 2; b++) {
                Vec3d point = new Vec3d(pos.getX() + 0.1D + 0.4D * a, pos.getY() + 1.0D, pos.getZ() + 0.1D + 0.4D * b);
                double facing = look.dotProduct(point.subtract(eye).normalize());
                if (facing <= bestFacing) continue;
                BlockHitResult candidate = raycastToPoint(pos, box, point);
                if (candidate != null) {
                    hit = candidate;
                    bestFacing = facing;
                }
            }
        }
        return hit;
    }

    private BlockHitResult raycastToPoint(BlockPos pos, Box box, Vec3d point) {
        MinecraftClient mc = mc();
        Vec3d eye = mc.player.getEyePos();
        if (reachDistance(box, point) > mc.player.getEntityInteractionRange()) return null;
        float[] rotation = RotationMath.rotations(eye, point);
        HitResult result = CombatRaycast.raycastBlocks(rotation[0], rotation[1], mc.player.getBlockInteractionRange(), false);
        if (!(result instanceof BlockHitResult hit) || result.getType() != HitResult.Type.BLOCK) return null;
        boolean solid = !mc.world.getBlockState(pos).isReplaceable();
        boolean valid = solid ? hit.getBlockPos().equals(pos) && hit.getSide() == Direction.UP : isPlacementHit(hit, pos);
        return valid ? hit : null;
    }

    private double reachDistance(Box box, Vec3d point) {
        Vec3d eye = mc().player.getEyePos();
        return box.contains(eye) ? 0.0D : box.raycast(eye, point).map(eye::distanceTo).orElse(Double.MAX_VALUE);
    }

    private Box crystalBox(BlockPos pos) {
        return EntityType.END_CRYSTAL.getDimensions().getBoxAt(Vec3d.ofBottomCenter(pos.up()));
    }

    public Vec3d attackPoint(BlockPos pos, Vec3d hit) {
        Box box = crystalBox(pos);
        double range = mc().player.getEntityInteractionRange();
        if (reachDistance(box, hit) <= range) return hit;
        Vec3d visible = findVisibleBoxPoint(box, range);
        return visible != null ? visible : hit;
    }

    public BlockHitResult interactHit(BlockPos pos, boolean throughWalls) {
        BlockHitResult current = raycastCurrentRotation(pos);
        return current != null && current.getBlockPos().equals(pos)
                ? current
                : AimPoints.getBlockHit(pos, (float) mc().player.getBlockInteractionRange(), throughWalls);
    }

    private BlockHitResult raycastCurrentRotation(BlockPos pos) {
        MinecraftClient mc = mc();
        Angle rotation = RotationController.INSTANCE.getRotation();
        double range = mc.player.getBlockInteractionRange();
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(RotationMath.direction(rotation.getYaw(), rotation.getPitch()).multiply(range));
        if (new Box(pos).raycast(eye, end).isEmpty()) return null;
        HitResult result = CombatRaycast.raycastBlocks(rotation.getYaw(), rotation.getPitch(), range, false);
        return result instanceof BlockHitResult hit && result.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private boolean isPlacementHit(BlockHitResult hit, BlockPos pos) {
        BlockPos hitPos = hit.getBlockPos();
        if (hitPos.equals(pos)) return mc().world.getBlockState(pos).isReplaceable();
        return hitPos.offset(hit.getSide()).equals(pos) && isSolidSupportFace(hitPos, hit.getSide());
    }

    private boolean isSolidSupportFace(BlockPos pos, Direction face) {
        MinecraftClient mc = mc();
        BlockState state = mc.world.getBlockState(pos);
        return !state.isReplaceable() && !state.hasBlockEntity() && !state.isOf(Blocks.CRAFTING_TABLE)
                && !state.isOf(Blocks.RESPAWN_ANCHOR) && Block.isFaceFullSquare(state.getOutlineShape(mc.world, pos), face);
    }

    public boolean isReplaceablePlant(BlockState state) {
        return state.isOf(Blocks.KELP) || state.isOf(Blocks.KELP_PLANT);
    }

    private BlockHitResult placeHit(BlockPos pos, boolean throughWalls) {
        MinecraftClient mc = mc();
        BlockHitResult current = raycastCurrentRotation(pos);
        if (current != null && isPlacementHit(current, pos)) return current;
        float range = (float) mc.player.getBlockInteractionRange();
        boolean hasShape = !mc.world.getBlockState(pos).getOutlineShape(mc.world, pos).isEmpty();
        BlockHitResult direct = hasShape ? AimPoints.getBlockHit(pos, range, throughWalls) : null;
        if (direct != null) return direct;
        Vec3d eye = mc.player.getEyePos();
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = pos.offset(direction);
            Direction face = direction.getOpposite();
            if (!isSolidSupportFace(neighbour, face)) continue;
            BlockHitResult hit = AimPoints.getBlockHit(neighbour, face, range, throughWalls);
            if (hit == null) continue;
            double distance = eye.squaredDistanceTo(hit.getPos());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = hit;
            }
        }
        return best;
    }

    private boolean canReachAnchorFace(BlockPos anchor, BlockPos shield, boolean throughWalls) {
        float range = (float) mc().player.getBlockInteractionRange();
        return throughWalls ? AimPoints.getBlockHit(anchor, range, true) != null : AimPoints.getBlockHit(anchor, range, new Box(shield)) != null;
    }

    private boolean canPlaceObsidian(BlockPos pos) {
        return canPlaceItem(pos, Items.OBSIDIAN) && mc().world.getFluidState(pos).isEmpty();
    }

    private boolean canPlaceAnchor(BlockPos pos) {
        MinecraftClient mc = mc();
        boolean placeable = isReplaceablePlant(mc.world.getBlockState(pos))
                ? isPlacementUnobstructed(pos, Items.RESPAWN_ANCHOR)
                : canPlaceItem(pos, Items.RESPAWN_ANCHOR);
        if (!placeable) return false;
        FluidState fluid = mc.world.getFluidState(pos);
        return fluid.isEmpty() || fluid.isIn(FluidTags.WATER);
    }

    private boolean canPlaceItem(BlockPos pos, Item item) {
        MinecraftClient mc = mc();
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isAir()) {
            if (!state.isReplaceable()) return false;
            boolean replaceable = new ItemPlacementContext(mc.world, mc.player, Hand.MAIN_HAND, new ItemStack(item),
                    new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false)).canReplaceExisting();
            return replaceable && isPlacementUnobstructed(pos, item);
        }
        return isPlacementUnobstructed(pos, item);
    }

    private boolean isPlacementUnobstructed(BlockPos pos, Item item) {
        MinecraftClient mc = mc();
        return mc.world.getWorldBorder().contains(pos) && !mc.world.isOutOfHeightLimit(pos)
                && mc.world.canPlace(Block.getBlockFromItem(item).getDefaultState(), pos, ShapeContext.absent());
    }

    private boolean isSafeDamage(Damage damage, LivingEntity target, DamageLimits limits, boolean hasTotem) {
        MinecraftClient mc = mc();
        return damage.isSafe(mc.player.getHealth() + mc.player.getAbsorptionAmount(), target.getHealth() + target.getAbsorptionAmount(), limits, hasTotem);
    }

    private boolean isSafeForSelf(Damage damage, LivingEntity target, DamageLimits limits) {
        return damage.isSafe(effectiveHealth(), target.getHealth() + target.getAbsorptionAmount(), limits, false);
    }

    private float effectiveHealth() {
        MinecraftClient mc = mc();
        for (Hand hand : Hand.values()) {
            ItemStack stack = mc.player.getStackInHand(hand);
            if (stack.isOf(Items.TOTEM_OF_UNDYING) && !mc.player.getItemCooldownManager().isCoolingDown(stack)) return Float.MAX_VALUE;
        }
        return mc.player.getHealth() + mc.player.getAbsorptionAmount();
    }

    private Damage explosionDamage(Vec3d explosion, LivingEntity target) {
        return new Damage(explosionDamageTo(explosion, target), explosionDamageTo(explosion, mc().player));
    }

    public float explosionDamageTo(Vec3d explosion, LivingEntity entity) {
        return entity != null && mc().world != null ? ExplosionCalc.crystalDamage(explosion, entity) : 0.0F;
    }

    private boolean hasClearLine(Vec3d from, Vec3d to) {
        return CombatRaycast.raycast(from.add(0.0D, 0.01D, 0.0D), to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE).getType() != HitResult.Type.BLOCK;
    }

    public boolean hasTotemAvailable() {
        MinecraftClient mc = mc();
        ItemStack offHand = mc.player.getOffHandStack();
        if (offHand.isOf(Items.TOTEM_OF_UNDYING) && !mc.player.getItemCooldownManager().isCoolingDown(offHand)) return true;
        int slot = findHotbarIndex(Items.TOTEM_OF_UNDYING);
        return slot != -1 && !mc.player.getItemCooldownManager().isCoolingDown(mc.player.getInventory().getStack(slot));
    }

    public int countItem(Item item) {
        MinecraftClient mc = mc();
        if (mc.player == null || item == null) return 0;
        return IntStream.range(0, mc.player.getInventory().size())
                .filter(i -> mc.player.getInventory().getStack(i).isOf(item))
                .map(i -> mc.player.getInventory().getStack(i).getCount())
                .sum();
    }

    public int findHotbarIndex(Item item) {
        MinecraftClient mc = mc();
        if (mc.player == null || item == null) return -1;
        for (int i = 0; i < 9; i++) if (mc.player.getInventory().getStack(i).isOf(item)) return i;
        return -1;
    }

    public int findLastInventoryIndex(Item item) {
        MinecraftClient mc = mc();
        if (mc.player == null || item == null) return -1;
        int found = -1;
        for (int i = 9; i < 36 && i < mc.player.getInventory().size(); i++) {
            if (mc.player.getInventory().getStack(i).isOf(item)) found = i;
        }
        return found;
    }

    public record ShieldPlacement(BlockPos pos, BlockHitResult hit, Damage damage) {
    }

    public record BlockingPlacement(BlockPos threat, BlockPos pos, BlockHitResult hit) {
    }

    public record CrystalAttack(EndCrystalEntity crystal, Vec3d aimPoint, Damage damage) {
    }

    public record DamageLimits(float minTargetDamage, float maxSelfDamage) {
    }

    public record Damage(float target, float self) {
        public boolean isSafe(float selfHealth, float targetHealth, DamageLimits limits, boolean hasTotem) {
            boolean lethal = target >= targetHealth;
            boolean survives = hasTotem || self < selfHealth - 0.5F;
            boolean worthIt = hasTotem || self < target || lethal;
            boolean withinLimit = hasTotem || self <= limits.maxSelfDamage();
            return survives && withinLimit && (target >= limits.minTargetDamage() || lethal) && worthIt;
        }

        public boolean isBetterThan(Damage other) {
            if (other == null) return true;
            int compare = Float.compare(target, other.target);
            return compare > 0 || compare == 0 && self < other.self;
        }

        public boolean isBetterForAnchor(Damage other, float targetHealth) {
            if (other == null) return true;
            boolean lethal = target >= targetHealth;
            boolean otherLethal = other.target >= targetHealth;
            if (lethal != otherLethal) return lethal;
            int compare = Float.compare(target - self, other.target - other.self);
            return compare != 0 ? compare > 0 : isBetterThan(other);
        }
    }

    public record Placement(BlockPos pos, BlockHitResult hit, BlockHitResult supportHit, BlockHitResult mineHit, Damage damage) {
    }
}
