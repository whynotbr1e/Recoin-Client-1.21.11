package ru.recoin.implement.features.modules.render.esp;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;

import java.util.Random;

public final class GarlandTargetESP implements QuickImports {
    private static final Identifier BLOOM_TEXTURE = Identifier.of("recoin", "textures/bloom.png");
    private static final int POINTS = 156;
    private static final int BULB_STEP = 4;
    private static final float TURNS = 3.4F;
    private static final float WIRE_WIDTH = 0.022F;
    private static final float SAG = 0.035F;
    private static final int WIRE_COLOR = 0xFF1C4A27;
    private static final int WIRE_LIGHT = 0xFF2E7A3E;
    private static final int CAP_COLOR = 0xFF3A3F47;
    private static final int[] BULB_COLORS = {0xFFFF3344, 0xFFFFC23D, 0xFF39F06A, 0xFF4DA3FF, 0xFFFF6BD6};
    private static final float GRAVITY = 16.0F;
    private static final long REST_MS = 3200L;
    private static final long FADE_MS = 1200L;

    private final double[] x = new double[POINTS];
    private final double[] y = new double[POINTS];
    private final double[] z = new double[POINTS];
    private final double[] px = new double[POINTS];
    private final double[] py = new double[POINTS];
    private final double[] pz = new double[POINTS];
    private final double[] outX = new double[POINTS];
    private final double[] outZ = new double[POINTS];
    private final float[] restLength = new float[POINTS];
    private final Random random = new Random();
    private final Matrix4f billboard = new Matrix4f();

    private LivingEntity attached;
    private float appear;
    private boolean hasShape;
    private boolean falling;
    private double groundY;
    private long fallStart;
    private long lastFrame;

    public void reset() {
        attached = null;
        appear = 0.0F;
        hasShape = false;
        falling = false;
    }

    public boolean isIdle() {
        return attached == null && !falling;
    }

    public void update(MatrixStack matrices, float tickDelta, LivingEntity target, float hurt) {
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0L ? 0.016F : MathHelper.clamp((now - lastFrame) / 1000.0F, 0.001F, 0.05F);
        lastFrame = now;

        if (target != attached) {
            if (attached != null && hasShape) drop();
            attached = target;
            appear = 0.0F;
            if (target != null && falling) falling = false;
        }
        if (attached != null) {
            appear = Math.min(1.0F, appear + dt * 1.4F);
            wind(tickDelta, now);
            draw(matrices, now, appear, hurt, 1.0F);
        } else if (falling) {
            simulate(dt);
            long age = now - fallStart;
            float fade = age < REST_MS ? 1.0F : 1.0F - (age - REST_MS) / (float) FADE_MS;
            if (fade <= 0.0F) {
                falling = false;
                hasShape = false;
                return;
            }
            draw(matrices, now, 1.0F, 0.0F, fade);
        }
    }

    private void wind(float tickDelta, long now) {
        LivingEntity target = attached;
        Vec3d center = new Vec3d(
                    MathHelper.lerp(tickDelta, target.lastRenderX, target.getX()),
                    MathHelper.lerp(tickDelta, target.lastRenderY, target.getY()),
                    MathHelper.lerp(tickDelta, target.lastRenderZ, target.getZ()));
        double cx = center.x;
        double cy = center.y;
        double cz = center.z;
        float height = target.getHeight();
        float baseRadius = target.getWidth() * 0.78F;
        double spin = now / 1000.0D * 0.55D;
        for (int i = 0; i < POINTS; i++) {
            float t = i / (float) (POINTS - 1);
            double angle = t * TURNS * Math.PI * 2.0D + spin;
            double radius = baseRadius * (1.0F - 0.16F * t) + Math.sin(t * 23.0D + spin * 3.0D) * 0.015D;
            double sag = SAG * Math.sin(Math.PI * (i % BULB_STEP) / BULB_STEP);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            x[i] = cx + cos * radius;
            y[i] = cy + 0.08D + t * height * 0.95D - sag;
            z[i] = cz + sin * radius;
            outX[i] = cos;
            outZ[i] = sin;
        }
        hasShape = true;
    }

    private void drop() {
        double sumX = 0.0D;
        double sumZ = 0.0D;
        double minY = Double.MAX_VALUE;
        for (int i = 0; i < POINTS; i++) {
            sumX += x[i];
            sumZ += z[i];
            minY = Math.min(minY, y[i]);
        }
        groundY = findGround(sumX / POINTS, minY, sumZ / POINTS);
        for (int i = 0; i < POINTS; i++) {
            if (i > 0) {
                double dx = x[i] - x[i - 1];
                double dy = y[i] - y[i - 1];
                double dz = z[i] - z[i - 1];
                restLength[i] = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            }
            double push = 0.6D + random.nextDouble() * 0.9D;
            double vx = outX[i] * push + (random.nextDouble() - 0.5D) * 0.4D;
            double vz = outZ[i] * push + (random.nextDouble() - 0.5D) * 0.4D;
            double vy = 0.6D + random.nextDouble() * 1.2D;
            double step = 0.016D;
            px[i] = x[i] - vx * step;
            py[i] = y[i] - vy * step;
            pz[i] = z[i] - vz * step;
        }
        falling = true;
        fallStart = System.currentTimeMillis();
    }

    private double findGround(double gx, double fromY, double gz) {
        if (mc.world == null) return fromY - 0.1D;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int startY = MathHelper.floor(fromY);
        for (int by = startY; by > startY - 8; by--) {
            pos.set(MathHelper.floor(gx), by, MathHelper.floor(gz));
            BlockState state = mc.world.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(mc.world, pos);
            if (!shape.isEmpty()) {
                double top = by + shape.getMax(net.minecraft.util.math.Direction.Axis.Y);
                if (top <= fromY + 0.05D) return top + 0.03D;
            }
        }
        return fromY - 0.1D;
    }

    private void simulate(float dt) {
        double gravity = GRAVITY * dt * dt;
        for (int i = 0; i < POINTS; i++) {
            double vx = (x[i] - px[i]) * 0.985D;
            double vy = (y[i] - py[i]) * 0.985D;
            double vz = (z[i] - pz[i]) * 0.985D;
            px[i] = x[i];
            py[i] = y[i];
            pz[i] = z[i];
            x[i] += vx;
            y[i] += vy - gravity;
            z[i] += vz;
        }
        for (int iteration = 0; iteration < 4; iteration++) {
            for (int i = 1; i < POINTS; i++) {
                double dx = x[i] - x[i - 1];
                double dy = y[i] - y[i - 1];
                double dz = z[i] - z[i - 1];
                double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (length < 1.0E-6D) continue;
                double diff = (length - restLength[i]) / length * 0.5D;
                x[i - 1] += dx * diff;
                y[i - 1] += dy * diff;
                z[i - 1] += dz * diff;
                x[i] -= dx * diff;
                y[i] -= dy * diff;
                z[i] -= dz * diff;
            }
            for (int i = 0; i < POINTS; i++) {
                if (y[i] < groundY) {
                    double bounce = (y[i] - py[i]) * 0.35D;
                    y[i] = groundY;
                    py[i] = groundY + bounce;
                    px[i] = MathHelper.lerp(0.35D, px[i], x[i]);
                    pz[i] = MathHelper.lerp(0.35D, pz[i], z[i]);
                }
            }
        }
    }

    private void draw(MatrixStack matrices, long now, float reveal, float hurt, float fade) {
        Camera camera = mc.gameRenderer == null ? null : mc.gameRenderer.getCamera();
        if (camera == null) return;
        Vec3d cam = camera.getCameraPos();
        Matrix4f base = matrices.peek().getPositionMatrix();
        int visible = Math.max(2, Math.round(POINTS * MathHelper.clamp(reveal, 0.0F, 1.0F)));
        double time = now / 1000.0D;

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        try {
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            BufferBuilder wire = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            for (int i = 1; i < visible; i++) {
                ribbon(wire, base, cam, i - 1, i, WIRE_WIDTH, i % 2 == 0 ? WIRE_COLOR : WIRE_LIGHT, fade);
            }
            Quaternionf yaw = RotationAxis.POSITIVE_Y.rotationDegrees(-camera.getYaw());
            Quaternionf pitch = RotationAxis.POSITIVE_X.rotationDegrees(camera.getPitch());
            for (int i = BULB_STEP / 2; i < visible; i += BULB_STEP) {
                billboard.set(base)
                        .translate((float) (x[i] - cam.x), (float) (y[i] - cam.y - 0.012D), (float) (z[i] - cam.z))
                        .rotate(yaw).rotate(pitch);
                rect(wire, billboard, 0.042F, 0.03F, 0.0F, 0.0F, CAP_COLOR, fade);
            }
            draw(wire);

            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            LegacyRenderSystem.setShaderTexture(0, BLOOM_TEXTURE);
            BufferBuilder bulbs = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            int bulbIndex = 0;
            for (int i = BULB_STEP / 2; i < visible; i += BULB_STEP, bulbIndex++) {
                float popIn = MathHelper.clamp((visible - i) / (float) BULB_STEP, 0.0F, 1.0F);
                double chase = 0.5D + 0.5D * Math.sin(time * 3.2D - bulbIndex * 0.85D);
                float bright = (float) (0.4D + 0.6D * chase * chase) + hurt * 0.6F;
                bright *= fade * popIn;
                if (bright <= 0.01F) continue;
                int color = BULB_COLORS[bulbIndex % BULB_COLORS.length];
                double hang = falling ? 0.0D : 0.03D;
                billboard.set(base)
                        .translate((float) (x[i] + outX[i] * hang - cam.x), (float) (y[i] - 0.05D - cam.y),
                                (float) (z[i] + outZ[i] * hang - cam.z))
                        .rotate(yaw).rotate(pitch);
                glow(bulbs, billboard, 0.34F, 0.34F, color, 0.22F * bright);
                glow(bulbs, billboard, 0.11F, 0.15F, color, 0.95F * Math.min(1.0F, bright));
                glow(bulbs, billboard, 0.05F, 0.07F, 0xFFFFFFFF, 0.75F * Math.min(1.0F, bright));
            }
            draw(bulbs);
        } finally {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.enableDepthTest();
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private void ribbon(BufferBuilder buffer, Matrix4f matrix, Vec3d cam, int a, int b, float width, int color, float alpha) {
        double sx = x[b] - x[a];
        double sy = y[b] - y[a];
        double sz = z[b] - z[a];
        double vx = (x[a] + x[b]) * 0.5D - cam.x;
        double vy = (y[a] + y[b]) * 0.5D - cam.y;
        double vz = (z[a] + z[b]) * 0.5D - cam.z;
        double nx = sy * vz - sz * vy;
        double ny = sz * vx - sx * vz;
        double nz = sx * vy - sy * vx;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-7D) return;
        double scale = width * 0.5D / length;
        nx *= scale;
        ny *= scale;
        nz *= scale;
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int bl = color & 255;
        int al = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        vertex(buffer, matrix, x[a] - nx - cam.x, y[a] - ny - cam.y, z[a] - nz - cam.z, r, g, bl, al);
        vertex(buffer, matrix, x[a] + nx - cam.x, y[a] + ny - cam.y, z[a] + nz - cam.z, r, g, bl, al);
        vertex(buffer, matrix, x[b] + nx - cam.x, y[b] + ny - cam.y, z[b] + nz - cam.z, r, g, bl, al);
        vertex(buffer, matrix, x[b] - nx - cam.x, y[b] - ny - cam.y, z[b] - nz - cam.z, r, g, bl, al);
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, double vx, double vy, double vz,
                               int r, int g, int b, int a) {
        buffer.vertex(matrix, (float) vx, (float) vy, (float) vz).color(r, g, b, a);
    }

    private static void rect(BufferBuilder buffer, Matrix4f matrix, float width, float height,
                             float offsetX, float offsetY, int color, float alpha) {
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        int a = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        float hw = width * 0.5F;
        float hh = height * 0.5F;
        buffer.vertex(matrix, offsetX - hw, offsetY - hh, 0.0F).color(r, g, b, a);
        buffer.vertex(matrix, offsetX + hw, offsetY - hh, 0.0F).color(r, g, b, a);
        buffer.vertex(matrix, offsetX + hw, offsetY + hh, 0.0F).color(r, g, b, a);
        buffer.vertex(matrix, offsetX - hw, offsetY + hh, 0.0F).color(r, g, b, a);
    }

    private static void glow(BufferBuilder buffer, Matrix4f matrix, float width, float height, int color, float alpha) {
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        int a = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        if (a <= 0) return;
        float hw = width * 0.5F;
        float hh = height * 0.5F;
        buffer.vertex(matrix, -hw, -hh, 0.0F).texture(0.0F, 1.0F).color(r, g, b, a);
        buffer.vertex(matrix, hw, -hh, 0.0F).texture(1.0F, 1.0F).color(r, g, b, a);
        buffer.vertex(matrix, hw, hh, 0.0F).texture(1.0F, 0.0F).color(r, g, b, a);
        buffer.vertex(matrix, -hw, hh, 0.0F).texture(0.0F, 0.0F).color(r, g, b, a);
    }

    private static void draw(BufferBuilder buffer) {
        BuiltBuffer built = buffer.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
    }
}
