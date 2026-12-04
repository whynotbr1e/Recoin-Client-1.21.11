package ru.recoin.implement.features.modules.combat.crystalaura;

import lombok.experimental.UtilityClass;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.Optional;
import java.util.function.Predicate;

@UtilityClass
public class PearlSolver {
    public Solution solveWithVelocity(Vec3d goal, Vec3d playerVelocity, Predicate<Flight> accept) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return null;
        double inheritX = playerVelocity.x;
        double inheritY = mc.player.isOnGround() ? 0.0D : playerVelocity.y;
        double inheritZ = playerVelocity.z;
        double dx = goal.x - mc.player.getX();
        double dz = goal.z - mc.player.getZ();
        double horizontal = Math.hypot(dx, dz);
        double drop = mc.player.getEyeY() - 0.1D - goal.y;

        for (double shift : new double[]{0.0D, -0.4D, 0.4D, -0.8D, 0.8D, -1.2D, 1.2D}) {
            if (horizontal + shift <= 0.0D) continue;
            double scale = horizontal < 1.0E-4D ? 1.0D : (horizontal + shift) / horizontal;
            double travel = 0.0D;
            double fallSpeed = 0.0D;
            double fallen = 0.0D;
            for (int tick = 1; tick <= 20; tick++) {
                travel += Math.pow(0.99D, tick);
                fallSpeed = (fallSpeed + 0.03D) * 0.99D;
                fallen += fallSpeed;
                double vx = dx * scale / travel - inheritX;
                double vz = dz * scale / travel - inheritZ;
                double horizontalSpeed = Math.hypot(vx, vz);
                if (horizontalSpeed > 1.5D) continue;
                double verticalSpeed = Math.sqrt(2.25D - horizontalSpeed * horizontalSpeed);
                float yaw = (float) Math.toDegrees(Math.atan2(vz, vx)) - 90.0F;
                float pitch = (float) Math.toDegrees(Math.atan2(verticalSpeed, horizontalSpeed));
                for (float candidate : new float[]{pitch, -pitch}) {
                    double launch = (candidate > 0.0F ? -verticalSpeed : verticalSpeed) + inheritY;
                    double height = drop + launch * travel - fallen;
                    if (height < 0.0D || height > 4.0D) continue;
                    Flight flight = simulateThrow(yaw, candidate, null, playerVelocity);
                    if (flight != null && accept.test(flight)) return new Solution(yaw, candidate, flight);
                }
            }
        }
        return null;
    }

    public Flight simulateThrow(float yaw, float pitch, Entity ignored, Vec3d playerVelocity) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return null;
        float yawRad = yaw * MathHelper.RADIANS_PER_DEGREE;
        float pitchRad = pitch * MathHelper.RADIANS_PER_DEGREE;
        Vec3d start = new Vec3d(mc.player.getX(), mc.player.getEyeY() - 0.1D, mc.player.getZ());
        Vec3d direction = new Vec3d(-MathHelper.sin(yawRad) * MathHelper.cos(pitchRad), -MathHelper.sin(pitchRad),
                MathHelper.cos(yawRad) * MathHelper.cos(pitchRad)).normalize().multiply(1.5D);
        Vec3d velocity = direction.add(playerVelocity.x, mc.player.isOnGround() ? 0.0D : playerVelocity.y, playerVelocity.z);
        return simulateFlight(start, velocity, 0, mc.player, ignored);
    }

    private Flight simulateFlight(Vec3d start, Vec3d initialVelocity, int age, Entity owner, Entity ignored) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return null;
        Vec3d position = start;
        Vec3d velocity = initialVelocity;
        boolean leftOwner = owner == null || !intersectsOwner(start, initialVelocity, owner);
        for (int tick = 1; tick <= 300; tick++) {
            boolean inWater = mc.world.getFluidState(BlockPos.ofFloored(position)).isIn(FluidTags.WATER);
            velocity = velocity.subtract(0.0D, 0.03D, 0.0D).multiply(inWater ? 0.8D : 0.99D);
            Vec3d next = position.add(velocity);
            BlockHitResult blockHit = mc.world.getCollisionsIncludingWorldBorder(new RaycastContext(position, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
            boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
            EntityHitResult entityHit = findEntityHit(position, hitBlock ? blockHit.getPos() : next, velocity, age + tick,
                    leftOwner ? null : owner, ignored);
            if (entityHit != null) return new Flight(entityHit.getPos(), position, tick, entityHit.getEntity());
            if (hitBlock) return new Flight(blockHit.getPos(), position, tick, null);
            position = next;
            boolean loaded = mc.world.getChunkManager().isChunkLoaded(ChunkSectionPos.getSectionCoordFloored(next.x),
                    ChunkSectionPos.getSectionCoordFloored(next.z));
            if (!loaded || next.y < mc.world.getBottomY() - 64) break;
            if (!leftOwner) leftOwner = !intersectsOwner(next, velocity, owner);
        }
        return null;
    }

    private EntityHitResult findEntityHit(Vec3d from, Vec3d to, Vec3d velocity, int age, Entity owner, Entity ignored) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float margin = MathHelper.clamp((age - 2) / 20.0F, 0.0F, 0.3F);
        Box area = pearlBox(from).stretch(velocity).expand(1.0D);
        EntityHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : mc.world.getOtherEntities(null, area, candidate -> candidate.canBeHitByProjectile()
                && candidate != ignored && (owner == null || !owner.isConnectedThroughVehicle(candidate)))) {
            Optional<Vec3d> hit = entity.getBoundingBox().expand(margin).raycast(from, to);
            if (hit.isEmpty()) continue;
            double distance = from.squaredDistanceTo(hit.get());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = new EntityHitResult(entity, hit.get());
            }
        }
        return best;
    }

    private boolean intersectsOwner(Vec3d position, Vec3d velocity, Entity owner) {
        return pearlBox(position).stretch(velocity).expand(1.0D).intersects(owner.getBoundingBox());
    }

    private Box pearlBox(Vec3d position) {
        return new Box(position.x - 0.125D, position.y, position.z - 0.125D, position.x + 0.125D, position.y + 0.25D, position.z + 0.125D);
    }

    public record Flight(Vec3d impact, Vec3d destination, int ticks, Entity hitEntity) {
    }

    public record Solution(float yaw, float pitch, Flight flight) {
    }
}
