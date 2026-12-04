package ru.recoin.common.util.render.effects;

import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.render.pipeline.BloodRenderPipeline;
import ru.recoin.implement.events.render.WorldRenderEvent;

public final class BloodKillEffect implements QuickImports, AutoCloseable {
    private final java.util.List<Pulse> pulses = new java.util.ArrayList<>();
    private final BloodSimulation simulation = new BloodSimulation();
    private BloodMesh mesh;
    private BloodRenderPipeline pipeline;
    private long dayTime = Long.MIN_VALUE;
    private float dayLight;
    private final BloodSimulation.Environment environment = new BloodSimulation.Environment() {
        @Override
        public BloodSimulation.Surface trace(Vec3d from, Vec3d to) {
            if (mc.world == null || mc.player == null) return null;
            if (onlyAir(from, to)) return null;
            var hit = mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.ANY, mc.player));
            if (hit.getType() != HitResult.Type.BLOCK) return null;
            BlockPos block = hit.getBlockPos();
            Vec3d normal = hit.getSide().getDoubleVector();
            if (!mc.world.getFluidState(block).isEmpty()) {
                return new BloodSimulation.Surface(hit.getPos(), normal, new Box(block), block.asLong(), true);
            }
            Box surfaceBounds = null;
            double nearest = Double.POSITIVE_INFINITY;
            for (Box local : mc.world.getBlockState(block).getCollisionShape(mc.world, block).getBoundingBoxes()) {
                Box box = local.offset(block);
                double distance = faceDistance(box, hit.getPos(), hit.getSide());
                if (distance < nearest) {
                    nearest = distance;
                    surfaceBounds = box;
                }
            }
            if (surfaceBounds == null) return null;
            long key = (block.asLong() * 31L + hit.getSide().ordinal()) * 31L + surfaceBounds.hashCode();
            return new BloodSimulation.Surface(hit.getPos(), normal, surfaceBounds, key, false);
        }

        @Override
        public float light(Vec3d position) {
            if (mc.world == null) return 1.0F;
            BlockPos block = BlockPos.ofFloored(position);
            long time = mc.world.getTimeOfDay();
            if (time != dayTime) {
                dayTime = time;
                dayLight = (0.10F + 0.90F * Math.max(0.0F, (float) Math.sin(Math.floorMod(time, 24000L) / 24000.0 * Math.PI * 2.0)))
                        * (1.0F - mc.world.getRainGradient(1.0F) * 0.35F);
            }
            float sky = mc.world.getLightLevel(LightType.SKY, block) * dayLight;
            float artificial = mc.world.getLightLevel(LightType.BLOCK, block);
            return 0.10F + 0.90F * Math.max(sky, artificial) / 15.0F;
        }

        @Override
        public boolean contains(Vec3d position) {
            return mc.world != null && position.y >= mc.world.getBottomY() - 1.0
                    && mc.world.isChunkLoaded(MathHelper.floor(position.x) >> 4, MathHelper.floor(position.z) >> 4);
        }

        @Override
        public boolean supports(BloodSimulation.Surface surface) {
            Vec3d offset = surface.normal().multiply(0.03);
            BloodSimulation.Surface current = trace(surface.position().add(offset), surface.position().subtract(offset));
            return current != null && !current.liquid()
                    && current.position().squaredDistanceTo(surface.position()) < 0.0001
                    && current.normal().dotProduct(surface.normal()) > 0.99
                    && current.bounds().equals(surface.bounds());
        }
    };

    public void burst(Vec3d center, float width, float height, int count, float power, float size,
                      int color, float seconds, Vec3d impulse) {
        int lifetime = Math.round(seconds * 20.0F);
        simulation.burst(center, width, height, Math.round(count * 0.5F), power, size, color, lifetime, impulse, environment);
        simulation.burst(center, width * 0.6F, height * 0.5F, Math.round(count * 0.6F), power * 1.3F, size * 0.45F,
                color, lifetime, impulse, environment);
        Vec3d neck = center.add(0.0D, height * 0.3D, 0.0D);
        pulses.add(new Pulse(3, neck, width * 0.4F, height * 0.2F, Math.round(count * 0.3F), power * 0.85F, size,
                color, lifetime, impulse.multiply(0.5D)));
        pulses.add(new Pulse(7, neck, width * 0.4F, height * 0.2F, Math.round(count * 0.2F), power * 0.6F, size,
                color, lifetime, impulse.multiply(0.3D)));
    }

    public void tick(boolean wallDrips) {
        for (java.util.Iterator<Pulse> iterator = pulses.iterator(); iterator.hasNext(); ) {
            Pulse pulse = iterator.next();
            if (--pulse.delay > 0) continue;
            simulation.burst(pulse.center, pulse.width, pulse.height, Math.max(1, pulse.count), pulse.power, pulse.size,
                    pulse.color, pulse.lifetime, pulse.impulse, environment);
            iterator.remove();
        }
        if (!simulation.isEmpty()) simulation.tick(environment, wallDrips);
    }

    private static final class Pulse {
        int delay;
        final Vec3d center, impulse;
        final float width, height, power, size;
        final int count, color, lifetime;

        Pulse(int delay, Vec3d center, float width, float height, int count, float power, float size, int color,
              int lifetime, Vec3d impulse) {
            this.delay = delay;
            this.center = center;
            this.width = width;
            this.height = height;
            this.count = count;
            this.power = power;
            this.size = size;
            this.color = color;
            this.lifetime = lifetime;
            this.impulse = impulse;
        }
    }

    public void render(WorldRenderEvent event, boolean wallDrips) {
        if (simulation.isEmpty() || mc.world == null || mc.gameRenderer == null) return;
        if (mesh == null) mesh = new BloodMesh();
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        Quaternionf view = new Quaternionf(mc.gameRenderer.getCamera().getRotation()).conjugate();
        Matrix4f matrix = new Matrix4f(Render3DUtil.lastProjMat).rotate(view)
                .mul(event.getStack().peek().getPositionMatrix());
        int indexCount = mesh.build(simulation, camera, event.getPartialTicks(), wallDrips, matrix);
        if (indexCount == 0) return;
        if (pipeline == null) pipeline = new BloodRenderPipeline();
        pipeline.draw(mesh.geometry(), mesh.indexData(), indexCount, matrix, camera, mc.world.getTimeOfDay(), mc.world.getRainGradient(event.getPartialTicks()));
    }

    public void clear() {
        simulation.clear();
        pulses.clear();
    }

    public boolean isEmpty() {
        return simulation.isEmpty() && pulses.isEmpty();
    }

    @Override
    public void close() {
        clear();
        if (mesh != null) mesh.close();
        if (pipeline != null) pipeline.close();
        mesh = null;
        pipeline = null;
    }

    private final BlockPos.Mutable airCheck = new BlockPos.Mutable();

    private boolean onlyAir(Vec3d from, Vec3d to) {
        int minX = MathHelper.floor(Math.min(from.x, to.x) - 1.0E-4), maxX = MathHelper.floor(Math.max(from.x, to.x) + 1.0E-4);
        int minY = MathHelper.floor(Math.min(from.y, to.y) - 1.0E-4), maxY = MathHelper.floor(Math.max(from.y, to.y) + 1.0E-4);
        int minZ = MathHelper.floor(Math.min(from.z, to.z) - 1.0E-4), maxZ = MathHelper.floor(Math.max(from.z, to.z) + 1.0E-4);
        if ((long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1) > 27L) return false;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (!mc.world.getBlockState(airCheck.set(x, y, z)).isAir()) return false;
                }
            }
        }
        return true;
    }

    private static double faceDistance(Box box, Vec3d point, Direction direction) {
        double plane = switch (direction) {
            case UP -> Math.abs(point.y - box.maxY);
            case DOWN -> Math.abs(point.y - box.minY);
            case EAST -> Math.abs(point.x - box.maxX);
            case WEST -> Math.abs(point.x - box.minX);
            case SOUTH -> Math.abs(point.z - box.maxZ);
            case NORTH -> Math.abs(point.z - box.minZ);
        };
        Vec3d clamped = new Vec3d(MathHelper.clamp(point.x, box.minX, box.maxX),
                MathHelper.clamp(point.y, box.minY, box.maxY), MathHelper.clamp(point.z, box.minZ, box.maxZ));
        return plane + clamped.distanceTo(point);
    }
}
