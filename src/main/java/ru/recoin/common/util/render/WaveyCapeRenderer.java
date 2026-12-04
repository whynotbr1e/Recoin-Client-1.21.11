package ru.recoin.common.util.render;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.recoin.api.accessor.IWaveyCapeState;

public final class WaveyCapeRenderer {
    private static final int SEGMENTS = 16;
    public static final boolean EXTERNAL_RENDERER = FabricLoader.getInstance().isModLoaded("waveycapes");
    private static final Quaternionf CAPE_TILT = RotationAxis.POSITIVE_X.rotationDegrees(6.0F);
    private static final Quaternionf CAPE_FLIP = RotationAxis.POSITIVE_Y.rotationDegrees(180.0F);
    private static final float CAPE_WIDTH = 10.0F / 16.0F;
    private static final float CAPE_HEIGHT = 1.0F;
    private static final float CAPE_DEPTH = 1.0F / 16.0F;

    private WaveyCapeRenderer() {
    }

    public static Simulation update(AbstractClientPlayerEntity player, float tickDelta) {
        if (EXTERNAL_RENDERER) return null;
        IWaveyCapeState owner = (IWaveyCapeState) player;
        Simulation simulation = owner.recoin$getCapeSimulation();
        if (simulation == null) {
            simulation = new Simulation();
            owner.recoin$setCapeSimulation(simulation);
        }
        simulation.tickDelta = tickDelta;
        simulation.update(player);
        return simulation;
    }

    public static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                              PlayerEntityRenderState state, Identifier texture) {
        Simulation simulation = ((IWaveyCapeState) state).recoin$getCapeSimulation();
        if (simulation == null) {
            return;
        }

        float tickDelta = simulation.tickDelta;
        RenderLayer layer = RenderLayers.entitySolid(texture);
        queue.submitCustom(matrices, layer,
                (stack, consumer) -> renderSmoothCape(stack, consumer, light, simulation, tickDelta));
    }

    private static void renderSmoothCape(MatrixStack.Entry base, VertexConsumer consumer, int light,
                                         Simulation simulation, float tickDelta) {
        Point root = simulation.points[0];
        double rootX = root.lerpX(tickDelta);
        double rootY = root.lerpY(tickDelta);
        double rootZ = root.lerpZ(tickDelta);
        MatrixStack partStack = new MatrixStack();
        MatrixStack.Entry bottom = partStack.peek();
        MatrixStack.Entry previous = bottom.copy();
        Quaternionf bend = new Quaternionf();
        CapeVertices vertices = new CapeVertices(consumer, light);
        for (int part = 0; part < SEGMENTS; part++) {
            Point point = simulation.points[part];
            Point next = part + 1 < SEGMENTS ? simulation.points[part + 1] : point;
            double x = Math.min(0.0D, point.lerpX(tickDelta) - rootX);
            double y = rootY - part - point.lerpY(tickDelta);
            double z = rootZ - point.lerpZ(tickDelta);
            double dx = next.lerpX(tickDelta) - point.lerpX(tickDelta);
            double dy = next.lerpY(tickDelta) - point.lerpY(tickDelta);
            if (part == SEGMENTS - 1) {
                Point previousPoint = simulation.points[part - 1];
                dx = point.lerpX(tickDelta) - previousPoint.lerpX(tickDelta);
                dy = point.lerpY(tickDelta) - previousPoint.lerpY(tickDelta);
            }
            float rotation = (float) Math.toDegrees(Math.atan2(dx, dy)) + 180.0F;

            bottom.copy(base);
            partStack.translate(0.0F, 0.0F, 0.125F);
            partStack.multiply(CAPE_TILT);
            partStack.multiply(CAPE_FLIP);
            partStack.translate(-z / SEGMENTS, y / SEGMENTS, x / SEGMENTS);
            partStack.translate(0.0D, 0.48D / 16.0D, -0.48D / 16.0D);
            partStack.translate(0.0D, part / (double) SEGMENTS, 0.0D);
            partStack.multiply(bend.rotationX(-rotation * 0.017453292F));
            partStack.translate(0.0D, -part / (double) SEGMENTS, 0.0D);
            partStack.translate(0.0D, -0.48D / 16.0D, 0.48D / 16.0D);
            MatrixStack.Entry top = part == 0 ? bottom : previous;
            float y0 = part * (CAPE_HEIGHT / SEGMENTS);
            float y1 = (part + 1) * (CAPE_HEIGHT / SEGMENTS);
            float v0 = (1.0F / 32.0F) * (part + 1);
            float v1 = v0 + 1.0F / 32.0F;

            if (part == 0) {
                vertices.add(bottom, CAPE_WIDTH / 2, 0, 0, 11 / 64F, 1 / 32F, 0, -1, 0);
                vertices.add(bottom, -CAPE_WIDTH / 2, 0, 0, 1 / 64F, 1 / 32F, 0, -1, 0);
                vertices.add(bottom, -CAPE_WIDTH / 2, 0, -CAPE_DEPTH, 1 / 64F, 0, 0, -1, 0);
                vertices.add(bottom, CAPE_WIDTH / 2, 0, -CAPE_DEPTH, 11 / 64F, 0, 0, -1, 0);
            }
            if (part == SEGMENTS - 1) {
                vertices.add(bottom, CAPE_WIDTH / 2, CAPE_HEIGHT, -CAPE_DEPTH, 21 / 64F, 0, 0, 1, 0);
                vertices.add(bottom, -CAPE_WIDTH / 2, CAPE_HEIGHT, -CAPE_DEPTH, 11 / 64F, 0, 0, 1, 0);
                vertices.add(bottom, -CAPE_WIDTH / 2, CAPE_HEIGHT, 0, 11 / 64F, 1 / 32F, 0, 1, 0);
                vertices.add(bottom, CAPE_WIDTH / 2, CAPE_HEIGHT, 0, 21 / 64F, 1 / 32F, 0, 1, 0);
            }

            vertices.add(bottom, -CAPE_WIDTH / 2, y1, 0, 0, v1, -1, 0, 0);
            vertices.add(bottom, -CAPE_WIDTH / 2, y1, -CAPE_DEPTH, 1 / 64F, v1, -1, 0, 0);
            vertices.add(top, -CAPE_WIDTH / 2, y0, -CAPE_DEPTH, 1 / 64F, v0, -1, 0, 0);
            vertices.add(top, -CAPE_WIDTH / 2, y0, 0, 0, v0, -1, 0, 0);

            vertices.add(bottom, CAPE_WIDTH / 2, y1, -CAPE_DEPTH, 11 / 64F, v1, 1, 0, 0);
            vertices.add(bottom, CAPE_WIDTH / 2, y1, 0, 12 / 64F, v1, 1, 0, 0);
            vertices.add(top, CAPE_WIDTH / 2, y0, 0, 12 / 64F, v0, 1, 0, 0);
            vertices.add(top, CAPE_WIDTH / 2, y0, -CAPE_DEPTH, 11 / 64F, v0, 1, 0, 0);

            vertices.add(top, CAPE_WIDTH / 2, y0, -CAPE_DEPTH, 11 / 64F, v0, 0, 0, -1);
            vertices.add(top, -CAPE_WIDTH / 2, y0, -CAPE_DEPTH, 1 / 64F, v0, 0, 0, -1);
            vertices.add(bottom, -CAPE_WIDTH / 2, y1, -CAPE_DEPTH, 1 / 64F, v1, 0, 0, -1);
            vertices.add(bottom, CAPE_WIDTH / 2, y1, -CAPE_DEPTH, 11 / 64F, v1, 0, 0, -1);

            vertices.add(top, CAPE_WIDTH / 2, y0, 0, 12 / 64F, v0, 0, 0, 1);
            vertices.add(top, -CAPE_WIDTH / 2, y0, 0, 22 / 64F, v0, 0, 0, 1);
            vertices.add(bottom, -CAPE_WIDTH / 2, y1, 0, 22 / 64F, v1, 0, 0, 1);
            vertices.add(bottom, CAPE_WIDTH / 2, y1, 0, 12 / 64F, v1, 0, 0, 1);
            previous.copy(bottom);
        }
    }

    private static final class CapeVertices {
        private final VertexConsumer consumer;
        private final int light;
        private final Vector3f scratch = new Vector3f();

        private CapeVertices(VertexConsumer consumer, int light) {
            this.consumer = consumer;
            this.light = light;
        }

        private void add(MatrixStack.Entry entry, float x, float y, float z, float u, float v,
                         float nx, float ny, float nz) {
            entry.getPositionMatrix().transformPosition(x, y, z, scratch);
            VertexConsumer vertex = consumer.vertex(scratch.x(), scratch.y(), scratch.z())
                    .color(0xFFFFFFFF).texture(u, v).overlay(OverlayTexture.DEFAULT_UV).light(light);
            entry.transformNormal(nx, ny, nz, scratch);
            vertex.normal(scratch.x(), scratch.y(), scratch.z());
        }
    }

    public static final class Simulation {
        private final Point[] points = new Point[SEGMENTS];
        private int lastAge = Integer.MIN_VALUE;
        private boolean sneaking;
        private float tickDelta;
        private boolean stabilized;

        private Simulation() {
            for (int i = 0; i < points.length; i++) {
                points[i] = new Point(-i, -i, 0.0D);
            }
        }

        private void update(AbstractClientPlayerEntity player) {
            if (lastAge == player.age) return;
            lastAge = player.age;
            if (!stabilized) {
                points[0].x += 1.0D;
                points[0].y += 1.0D;
                for (int i = 0; i < 5; i++) simulate(player);
                stabilized = true;
            }
            simulate(player);
        }

        private void simulate(AbstractClientPlayerEntity player) {
            for (Point point : points) point.snapshot();

            double yaw = Math.toRadians(player.bodyYaw);
            double dx = player.getX() - player.lastX;
            double dz = player.getZ() - player.lastZ;
            double fall = MathHelper.clamp((player.lastY - player.getY()) * 10.0D, 0.0D, 1.0D);
            double changeX = (player.getState().lerpX(tickDelta) - player.getX()) * Math.sin(yaw)
                    + (player.getState().lerpZ(tickDelta) - player.getZ()) * -Math.cos(yaw) + fall;
            double changeY = (player.getY() - player.lastY) * 6.0D;
            double changeZ = -(dx * Math.cos(yaw) + dz * Math.sin(yaw)) * 2.0D;
            if (player.isSneaking() && !sneaking) {
                changeX += 3.0D;
                changeY += 1.0D;
            }
            sneaking = player.isSneaking();
            points[0].x += changeX;
            points[0].y += changeY;
            points[0].z += changeZ;

            double gravity = (player.isSubmergedInWater() ? 2.5D : 25.0D) * 0.05D;
            for (int i = 1; i < points.length; i++) points[i].y -= gravity;
            preventClipping();
            preventSelfClipping();
            solveSticks();
            preventSelfClipping();
            preventHardBends();
            limitLength();
        }

        private void solveSticks() {
            for (int pass = 0; pass < 3; pass++) {
                for (int i = points.length - 2; i >= 0; i--) {
                    Point a = points[i];
                    Point b = points[i + 1];
                    double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
                    double length = Math.max(1.0E-6D, Math.sqrt(dx * dx + dy * dy + dz * dz));
                    double difference = (length - 1.0D) / length * 0.5D;
                    if (i != 0) {
                        a.x += dx * difference;
                        a.y += dy * difference;
                        a.z += dz * difference;
                    }
                    b.x -= dx * difference;
                    b.y -= dy * difference;
                    b.z -= dz * difference;
                }
            }
        }

        private void preventClipping() {
            Point base = points[0];
            for (int i = 1; i < points.length; i++) {
                Point point = points[i];
                if (point.x > base.x) point.x = base.x;
                double maxZ = Math.pow(i / (double) points.length, 2.0D) * 5.0D;
                point.z = MathHelper.clamp(point.z, base.z - maxZ, base.z + maxZ);
            }
        }

        private void preventSelfClipping() {
            int runs = 0;
            boolean changed;
            do {
                changed = false;
                for (int i = 0; i < points.length; i++) {
                    for (int j = i + 1; j < points.length; j++) {
                        Point a = points[i], b = points[j];
                        double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
                        double squared = dx * dx + dy * dy + dz * dz;
                        if (squared >= 0.99D || squared < 1.0E-8D) continue;
                        double length = Math.sqrt(squared);
                        double nx = dx / length, ny = dy / length, nz = dz / length;
                        double cx = (a.x + b.x) * 0.5D, cy = (a.y + b.y) * 0.5D, cz = (a.z + b.z) * 0.5D;
                        if (i != 0) { a.x = cx - nx * 0.5D; a.y = cy - ny * 0.5D; a.z = cz - nz * 0.5D; }
                        b.x = cx + nx * 0.5D; b.y = cy + ny * 0.5D; b.z = cz + nz * 0.5D;
                        runs++;
                        changed = true;
                    }
                }
            } while (changed && runs < 32);
        }

        private void preventHardBends() {
            for (int i = 1; i < points.length - 2; i++) {
                Point a = points[i - 1], b = points[i], c = points[i + 1];
                double abx = a.x - b.x, aby = a.y - b.y;
                double cbx = a.x - c.x, cby = a.y - c.y;
                double angle = Math.toDegrees(Math.atan2(abx * cby - aby * cbx, abx * cbx + aby * cby));
                if (angle < -20.0D) replaceBentPoint(a, b, c, -40.0D);
                if (angle > 20.0D) replaceBentPoint(a, b, c, 40.0D);
            }
        }

        private void replaceBentPoint(Point previous, Point middle, Point next, double degrees) {
            double x = middle.x - previous.x;
            double y = middle.y - previous.y;
            double radians = Math.toRadians(degrees);
            next.x = middle.x + Math.cos(radians) * x - Math.sin(radians) * y;
            next.y = middle.y + Math.sin(radians) * x + Math.cos(radians) * y;
            next.z = middle.z + (middle.z - previous.z);
        }

        private void limitLength() {
            for (int i = 0; i < points.length - 1; i++) {
                Point a = points[i], b = points[i + 1];
                double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
                double length = Math.max(1.0E-6D, Math.sqrt(dx * dx + dy * dy + dz * dz));
                b.x = a.x + dx / length;
                b.y = a.y + dy / length;
                b.z = a.z + dz / length;
            }
        }
    }

    private static final class Point {
        private double x, y, z, previousX, previousY, previousZ;
        private Point(double x, double y, double z) {
            this.x = previousX = x;
            this.y = previousY = y;
            this.z = previousZ = z;
        }
        private void snapshot() { previousX = x; previousY = y; previousZ = z; }
        private double lerpX(float delta) { return MathHelper.lerp(delta, previousX, x); }
        private double lerpY(float delta) { return MathHelper.lerp(delta, previousY, y); }
        private double lerpZ(float delta) { return MathHelper.lerp(delta, previousZ, z); }
    }
}
