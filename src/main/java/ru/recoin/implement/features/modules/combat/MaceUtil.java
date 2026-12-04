package ru.recoin.implement.features.modules.combat;

import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.Optional;

public final class MaceUtil {
    private static final double DRAG = 0.9799995613681012D;

    private MaceUtil() {
    }

    public static final float SMASH_FALL = 1.5F;

    public static boolean isSmashReady(ClientPlayerEntity player) {
        return !player.isOnGround() && player.fallDistance >= SMASH_FALL && !isFallDamageExempt(player);
    }

    public static boolean isSmashMoment(ClientPlayerEntity player, net.minecraft.entity.LivingEntity target, int ticks) {
        Box box = target.getBoundingBox();
        double eyeY = player.getEyeY();
        double aboveTarget = eyeY - Math.clamp(eyeY, box.minY, box.maxY);
        if (aboveTarget >= 0.0D && aboveTarget < 1.0D) return true;
        return ticksToGround(player) - ticks <= 2;
    }

    public static int ticksToGround(ClientPlayerEntity player) {
        Vec3d down = Entity.adjustMovementForCollisions(player, new Vec3d(0.0D, -64.0D, 0.0D),
                player.getBoundingBox(), player.getEntityWorld(), java.util.List.of());
        double ground = -down.y;
        if (ground >= 64.0D) return Integer.MAX_VALUE;
        double velocity = player.getVelocity().y;
        double fallen = 0.0D;
        for (int tick = 1; tick <= 100; tick++) {
            velocity = (velocity - 0.08D) * 0.98D;
            fallen -= velocity;
            if (fallen >= ground) return tick;
        }
        return Integer.MAX_VALUE;
    }

    public static boolean isFallDamageExempt(ClientPlayerEntity player) {
        return player.isTouchingWater() || player.isInLava() || player.isClimbing()
                || player.isGliding() || player.hasVehicle() || player.getAbilities().flying
                || player.inPowderSnow
                || player.hasStatusEffect(StatusEffects.SLOW_FALLING)
                || player.hasStatusEffect(StatusEffects.LEVITATION);
    }

    public static boolean isHoldingMace() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.player != null && client.player.getMainHandStack().isOf(Items.MACE);
    }

    public static Optional<Vec3d> predictLanding(ClientPlayerEntity player, World world) {
        if (world == null || player.isOnGround() || player.getAbilities().flying || player.isGliding()
                || player.isClimbing() || player.isSwimming() || player.hasStatusEffect(StatusEffects.SLOW_FALLING)
                || player.isTouchingWater() || player.isInLava()) {
            return Optional.empty();
        }

        Vec3d position = new Vec3d(player.getX(), player.getY(), player.getZ());
        Vec3d velocity = player.getVelocity();
        Box box = player.getBoundingBox();

        for (int tick = 0; tick < 400; tick++) {
            velocity = new Vec3d(velocity.x * DRAG, (velocity.y - 0.08D) * DRAG, velocity.z * DRAG);
            Vec3d movement = Entity.adjustMovementForCollisions(player, velocity, box, world,
                    world.getEntityCollisions(player, box.stretch(velocity)));

            if (velocity.y < 0.0D && movement.y > velocity.y) {
                return Optional.of(position.add(movement));
            }

            position = position.add(movement);
            box = box.offset(movement);
            if (intersectsFluid(world, box)) return Optional.of(position);

            velocity = new Vec3d(
                    movement.x == velocity.x ? velocity.x : 0.0D,
                    movement.y == velocity.y ? velocity.y : 0.0D,
                    movement.z == velocity.z ? velocity.z : 0.0D);
            if (velocity.lengthSquared() < 1.0E-7D) break;
        }
        return Optional.empty();
    }

    public static boolean landsInHazardSoon(ClientPlayerEntity player, World world) {
        Vec3d velocity = player.getVelocity();
        Box box = player.getBoundingBox();
        for (int tick = 0; tick < 2; tick++) {
            velocity = new Vec3d(velocity.x * DRAG, (velocity.y - 0.08D) * DRAG, velocity.z * DRAG);
            Vec3d movement = Entity.adjustMovementForCollisions(player, velocity, box, world,
                    world.getEntityCollisions(player, box.stretch(velocity)));
            Box moved = box.offset(movement);
            if (movement.y > velocity.y || intersectsHazard(world, moved)) return true;
            box = moved;
        }
        return false;
    }

    private static boolean intersectsFluid(World world, Box box) {
        return BlockPos.stream(box.contract(1.0E-7D))
                .map(world::getFluidState)
                .anyMatch(state -> state.isIn(FluidTags.WATER) || state.isIn(FluidTags.LAVA));
    }

    private static boolean intersectsHazard(World world, Box box) {
        return BlockPos.stream(box.contract(1.0E-7D)).anyMatch(pos -> {
            var state = world.getBlockState(pos);
            return state.isOf(Blocks.COBWEB) || state.isOf(Blocks.POWDER_SNOW)
                    || state.getFluidState().isIn(FluidTags.WATER)
                    || state.getFluidState().isIn(FluidTags.LAVA);
        });
    }
}
