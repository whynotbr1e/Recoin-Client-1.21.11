package ru.recoin.common.util.combat;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@UtilityClass
public class AimPoints {
    private final double[][] FACE_OFFSETS = {
            {0.0D, 0.0D}, {-0.25D, 0.0D}, {0.25D, 0.0D}, {0.0D, -0.25D}, {0.0D, 0.25D},
            {-0.4D, -0.4D}, {-0.4D, 0.4D}, {0.4D, -0.4D}, {0.4D, 0.4D}
    };

    private Entity cachedEntity;
    private Box cachedBox;
    private double cachedX, cachedY, cachedZ;
    private List<Vec3d> cachedPoints;

    private MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    public BlockHitResult getBlockHit(BlockPos pos, float range, boolean throughWalls) {
        BlockHitResult hit = getBlockHit(pos, range, (Box) null);
        return hit == null && throughWalls ? getShapeHit(pos, range) : hit;
    }

    public BlockHitResult getBlockHit(BlockPos pos, Direction side, float range, boolean throughWalls) {
        BlockHitResult hit = getBlockHit(pos, side, range, null);
        return hit == null && throughWalls ? getShapeHit(pos, side, range) : hit;
    }

    public BlockHitResult getBlockHit(BlockPos pos, float range, Box blocker) {
        MinecraftClient mc = mc();
        if (mc.player == null || mc.world == null || pos == null) return null;
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction side : Direction.values()) {
            BlockHitResult hit = getBlockHit(pos, side, range, blocker);
            if (hit == null) continue;
            double distance = mc.player.getEyePos().squaredDistanceTo(hit.getPos());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = hit;
            }
        }
        return best;
    }

    public BlockHitResult getBlockHit(BlockPos pos, Direction side, float range, Box blocker) {
        MinecraftClient mc = mc();
        if (mc.player == null || mc.world == null || pos == null || side == null) return null;
        VoxelShape shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
        if (shape.isEmpty()) return null;
        Box box = shape.getBoundingBox().offset(pos);
        Vec3d eye = mc.player.getEyePos();
        BlockHitResult closest = checkFaceHit(pos, side, range, blocker, closestFacePoint(box, side, eye));
        if (closest != null) return closest;
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        for (double[] offset : FACE_OFFSETS) {
            Vec3d point = facePoint(box, side, offset[0], offset[1]);
            double distance = eye.squaredDistanceTo(point);
            if (distance >= bestDistance) continue;
            BlockHitResult hit = checkFaceHit(pos, side, range, blocker, point);
            if (hit != null) {
                bestDistance = distance;
                best = hit;
            }
        }
        return best;
    }

    private BlockHitResult checkFaceHit(BlockPos pos, Direction side, float range, Box blocker, Vec3d point) {
        Vec3d eye = mc().player.getEyePos();
        if (!isFaceReachable(eye, point, side, range)) return null;
        if (blocker != null && blocker.raycast(eye, point).isPresent()) return null;
        float[] rotation = RotationMath.rotations(eye, point);
        return CombatRaycast.raycastBlocks(rotation[0], rotation[1], range, false) instanceof BlockHitResult hit
                && hit.getBlockPos().equals(pos) && hit.getSide() == side ? hit : null;
    }

    private BlockHitResult getShapeHit(BlockPos pos, float range) {
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction side : Direction.values()) {
            BlockHitResult hit = getShapeHit(pos, side, range);
            if (hit == null) continue;
            double distance = mc().player.getEyePos().squaredDistanceTo(hit.getPos());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = hit;
            }
        }
        return best;
    }

    private BlockHitResult getShapeHit(BlockPos pos, Direction side, float range) {
        MinecraftClient mc = mc();
        if (mc.player == null || mc.world == null || pos == null || side == null) return null;
        VoxelShape shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
        if (shape.isEmpty()) return null;
        Box box = shape.getBoundingBox().offset(pos);
        Vec3d eye = mc.player.getEyePos();
        BlockHitResult closest = raycastShape(shape, pos, side, range, closestFacePoint(box, side, eye));
        if (closest != null) return closest;
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        for (double[] offset : FACE_OFFSETS) {
            Vec3d point = facePoint(box, side, offset[0], offset[1]);
            double distance = eye.squaredDistanceTo(point);
            if (distance >= bestDistance) continue;
            BlockHitResult hit = raycastShape(shape, pos, side, range, point);
            if (hit != null) {
                bestDistance = distance;
                best = hit;
            }
        }
        return best;
    }

    private BlockHitResult raycastShape(VoxelShape shape, BlockPos pos, Direction side, float range, Vec3d point) {
        Vec3d eye = mc().player.getEyePos();
        if (!isFaceReachable(eye, point, side, range)) return null;
        Vec3d inside = point.subtract(Vec3d.of(side.getVector()).multiply(0.01D));
        BlockHitResult hit = shape.raycast(eye, inside, pos);
        return hit != null && hit.getBlockPos().equals(pos) && hit.getSide() == side ? hit : null;
    }

    private boolean isFaceReachable(Vec3d eye, Vec3d point, Direction side, float range) {
        return eye.squaredDistanceTo(point) <= range * range && eye.subtract(point).dotProduct(Vec3d.of(side.getVector())) > 0.0D;
    }

    private Vec3d closestFacePoint(Box box, Direction side, Vec3d eye) {
        double x = MathHelper.clamp(eye.x, box.minX + 0.05D, box.maxX - 0.05D);
        double y = MathHelper.clamp(eye.y, box.minY + 0.05D, box.maxY - 0.05D);
        double z = MathHelper.clamp(eye.z, box.minZ + 0.05D, box.maxZ - 0.05D);
        return switch (side) {
            case DOWN -> new Vec3d(x, box.minY, z);
            case UP -> new Vec3d(x, box.maxY, z);
            case NORTH -> new Vec3d(x, y, box.minZ);
            case SOUTH -> new Vec3d(x, y, box.maxZ);
            case WEST -> new Vec3d(box.minX, y, z);
            case EAST -> new Vec3d(box.maxX, y, z);
        };
    }

    private Vec3d facePoint(Box box, Direction side, double u, double v) {
        double x = lerpInside(box.minX, box.maxX, u);
        double yU = lerpInside(box.minY, box.maxY, u);
        double yV = lerpInside(box.minY, box.maxY, v);
        double z = lerpInside(box.minZ, box.maxZ, v);
        return switch (side) {
            case DOWN -> new Vec3d(x, box.minY, z);
            case UP -> new Vec3d(x, box.maxY, z);
            case NORTH -> new Vec3d(x, yV, box.minZ);
            case SOUTH -> new Vec3d(x, yV, box.maxZ);
            case WEST -> new Vec3d(box.minX, yU, z);
            case EAST -> new Vec3d(box.maxX, yU, z);
        };
    }

    private double lerpInside(double min, double max, double offset) {
        return MathHelper.lerp(0.5D + offset, min + 0.001D, max - 0.001D);
    }

    public List<Vec3d> getVisiblePoints(Entity entity, Box box) {
        MinecraftClient mc = mc();
        if (entity == null || mc.player == null) return null;
        ClientPlayerEntity player = mc.player;
        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();
        if (entity == cachedEntity && boxesEqual(box, cachedBox) && px == cachedX && py == cachedY && pz == cachedZ) return cachedPoints;

        double[] size = {entity.getWidth() - 0.04D, entity.getHeight() - 0.04D};
        double[] base = {entity.getX(), entity.getY(), entity.getZ()};
        double[] min;
        double[] max;
        if (box != null) {
            Box shrunk = box.expand(-0.02F);
            size = new double[]{shrunk.maxX - shrunk.minX, shrunk.maxY - shrunk.minY};
            base = new double[]{shrunk.minX + size[0] / 2.0D, shrunk.minY, shrunk.minZ + size[0] / 2.0D};
            min = new double[]{shrunk.minX, shrunk.minY, shrunk.minZ};
            max = new double[]{shrunk.maxX, shrunk.maxY, shrunk.maxZ};
        } else {
            max = new double[]{base[0] + size[0] / 2.0D, base[1] + size[1], base[2] + size[0] / 2.0D};
            min = new double[]{base[0] - size[0] / 2.0D, base[1], base[2] - size[0] / 2.0D};
        }

        float innerRadius = (float) Math.sqrt(size[0] * size[0] * 3.0D) / 2.0F;
        float closeness = (1.0F - Math.min((float) distanceTo(player, base[0], base[1], base[2]) / 5.0F, 1.0F))
                * Math.min((float) distanceTo(player, base[0], player.getY(), base[2]) / 0.6F, 1.0F);
        int horizontalSteps = lerp(5, 14, closeness);
        int verticalSteps = lerp(9, 27, closeness);
        double eyeHeight = player.getEyeHeight(player.getPose());
        float innerSq = innerRadius * innerRadius;
        float horizontalStep = horizontalSteps > 1 ? 1.0F / (horizontalSteps - 1) : 1.0F;
        float verticalStep = verticalSteps > 1 ? 1.0F / (verticalSteps - 1) : 1.0F;
        List<Vec3d> points = new ArrayList<>();
        for (int i = 0; i < horizontalSteps; i++) {
            boolean edgeX = i == 0 || i == horizontalSteps - 1;
            double x = lerp(min[0], max[0], i * horizontalStep);
            for (int k = 0; k < horizontalSteps; k++) {
                boolean edgeZ = k == 0 || k == horizontalSteps - 1;
                double z = lerp(min[2], max[2], k * horizontalStep);
                for (int j = 0; j < verticalSteps; j++) {
                    if (j != 0 && j != verticalSteps - 1 && !edgeX && !edgeZ) continue;
                    double y = lerp(min[1], max[1], j * verticalStep);
                    double dx = x - px;
                    double dy = y - eyeHeight - py;
                    double dz = z - pz;
                    if (dx * dx + dy * dy + dz * dz < innerSq) continue;
                    Vec3d point = new Vec3d(x, y, z);
                    if (canSee(player, point)) points.add(point);
                }
            }
        }

        cachedEntity = entity;
        cachedBox = box;
        cachedX = px;
        cachedY = py;
        cachedZ = pz;
        cachedPoints = points;
        return points;
    }

    public Vec3d getAimPoint(Entity entity, float range, boolean ignoreVisibility) {
        MinecraftClient mc = mc();
        if (entity == null || mc.player == null) return mc.player != null ? mc.player.getEyePos() : Vec3d.ZERO;
        Box box = entity.getBoundingBox();
        double[] size = {box.maxX - box.minX, box.maxY - box.minY, (box.maxY - box.minY) / 1.1F};
        double[] base = {box.minX + size[0] / 2.0D, box.minY, box.minZ + size[0] / 2.0D};
        double heightDiff = mc.player.getY() - base[1];
        double horizontal = horizontalDistance(mc.player, base[0], base[2]);
        double eased = MathHelper.clamp(CombatEasing.QUART_OUT.ease((horizontal - size[0] / 2.0D) / (5.0D + size[0] / 2.0D)), 0.1D, 0.95D);
        double easedSq = MathHelper.clamp(eased * eased, 0.0D, 1.0D);
        double offset = MathHelper.clamp(size[2] / 2.0D * easedSq + size[2] / 2.0D * MathHelper.clamp(heightDiff + easedSq, 0.0D, 1.0D), 0.0D, size[2]);
        Vec3d point = new Vec3d(base[0], base[1] + offset, base[2]);
        if (!ignoreVisibility && !canSee(mc.player, point)) point = point.add(0.0D, -offset, 0.0D);

        float[] rotation = RotationMath.rotationArrayTo(point);
        if (size[1] > 1.0D && (ignoreVisibility || !canSee(mc.player, point)
                || !CombatRaycast.isLookingAtEntity(entity, rotation[0], rotation[1], range, true))) {
            List<Vec3d> points = getVisiblePoints(entity, box);
            float near = 1.0F - (float) Math.max(Math.min((horizontal - 2.0D) / 3.0D, 1.0D), 0.0D);
            Vec3d anchor = new Vec3d(mc.player.getX(), mc.player.getY() + 0.6F + lerp((float) offset, (float) (offset / 2.5D), near), mc.player.getZ());
            if (points != null && points.size() > 1) {
                points = new ArrayList<>(points);
                points.sort(Comparator.comparingDouble(candidate -> candidate.distanceTo(anchor)));
            }
            return points != null && !points.isEmpty() ? points.get(0) : point;
        }
        return point;
    }

    public boolean canSee(ClientPlayerEntity player, Vec3d point) {
        return mc().world != null && player != null && point != null && CombatRaycast.canSee(player.getEyePos(), point);
    }

    private boolean boxesEqual(Box a, Box b) {
        if (a == b) return true;
        if (a == null || b == null) return false;
        return a.minX == b.minX && a.minY == b.minY && a.minZ == b.minZ && a.maxX == b.maxX && a.maxY == b.maxY && a.maxZ == b.maxZ;
    }

    private double horizontalDistance(ClientPlayerEntity player, double x, double z) {
        double dx = player.getX() - x;
        double dz = player.getZ() - z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private double distanceTo(Entity entity, double x, double y, double z) {
        return Math.sqrt(entity.squaredDistanceTo(x, y, z));
    }

    private int lerp(int a, int b, float t) {
        return a + (int) (t * (b - a));
    }

    private float lerp(float a, float b, float t) {
        return a + t * (b - a);
    }

    private double lerp(double a, double b, double t) {
        return a + t * (b - a);
    }
}
