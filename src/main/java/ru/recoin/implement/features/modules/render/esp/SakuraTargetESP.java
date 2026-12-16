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
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Matrix4f;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;


public final class SakuraTargetESP implements QuickImports {
    private static final Identifier SAKURA_PETAL = Identifier.of("recoin", "textures/targetesp/sakura_petal.png");
    private static final Identifier SAKURA_FLOWER = Identifier.of("recoin", "textures/targetesp/sakura_flower.png");
    private static final Identifier ROSE_PETAL = Identifier.of("recoin", "textures/fx/fx_rose_petal.png");
    private static final Identifier ROSE_FLOWER = Identifier.of("recoin", "textures/fx/fx_rose.png");
    private static final Identifier BLOOM = Identifier.of("recoin", "textures/bloom.png");
    private static final int ORBIT_PETALS = 42;
    private static final int ORBIT_FLOWERS = 5;
    private static final float GRAVITY = 2.6F;
    private static final float DRAG = 1.4F;
    private static final float TERMINAL_FALL = 1.15F;
    private static final float GROUND_LIFE = 2.6F;
    private static final float FREE_LIFE = 7.0F;

    private final Identifier petalTexture;
    private final Identifier flowerTexture;
    private final int glowColor;
    private final int petalTint;
    private final List<Particle> particles = new ArrayList<>();
    private final Random random = new Random();
    private final Matrix4f transform = new Matrix4f();
    private LivingEntity attached;
    private double groundY;
    private long lastFrame;
    private float time;


    public static SakuraTargetESP sakura() {
        return new SakuraTargetESP(SAKURA_PETAL, SAKURA_FLOWER, 0xFFFF9EC4, 0xFFFFD2E1);
    }


    public static SakuraTargetESP roses() {
        return new SakuraTargetESP(ROSE_PETAL, ROSE_FLOWER, 0xFFFF2A4A, 0xFFE8C2CA);
    }

    private SakuraTargetESP(Identifier petalTexture, Identifier flowerTexture, int glowColor, int petalTint) {
        this.petalTexture = petalTexture;
        this.flowerTexture = flowerTexture;
        this.glowColor = glowColor;
        this.petalTint = petalTint;
    }

    public void reset() {
        particles.clear();
        attached = null;
    }

    public boolean isIdle() {
        return attached == null && particles.isEmpty();
    }

    public void update(MatrixStack matrices, float tickDelta, LivingEntity target) {
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 0.016F : MathHelper.clamp((now - lastFrame) / 1.0E9F, 0.001F, 0.05F);
        lastFrame = now;
        time += dt;

        if (target != attached) {
            if (attached != null) release();
            attached = target;
                if (target != null) spawnOrbit(target);
        }

        Vec3d center = null;
        float height = 1.8F;
        float width = 0.6F;
        if (attached != null) {
            center = new Vec3d(
                    MathHelper.lerp(tickDelta, attached.lastRenderX, attached.getX()),
                    MathHelper.lerp(tickDelta, attached.lastRenderY, attached.getY()),
                    MathHelper.lerp(tickDelta, attached.lastRenderZ, attached.getZ()));
            height = attached.getHeight();
            width = attached.getWidth();
        }

        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            if (p.orbiting && center != null) {
                orbit(p, center, height, width, dt);
            } else {
                p.orbiting = false;
                fall(p, dt);
            }
            if (p.dead) particles.remove(i);
        }
        if (!particles.isEmpty()) draw(matrices);
    }

    private void spawnOrbit(LivingEntity target) {
        particles.removeIf(p -> p.orbiting);
        for (int i = 0; i < ORBIT_PETALS + ORBIT_FLOWERS; i++) {
            Particle p = new Particle();
            p.flower = i >= ORBIT_PETALS;
            p.orbiting = true;
            p.angle = random.nextFloat() * MathHelper.TAU;
            p.level = i / (float) (ORBIT_PETALS + ORBIT_FLOWERS) + random.nextFloat() * 0.05F;
            p.angularSpeed = (1.0F + random.nextFloat() * 0.9F) * (p.flower ? 0.6F : 1.0F);
            p.sink = 0.07F + random.nextFloat() * 0.06F;
            p.radiusScale = p.flower ? 1.25F + random.nextFloat() * 0.15F : 0.95F + random.nextFloat() * 0.3F;
            p.phase = random.nextFloat() * MathHelper.TAU;
            p.size = p.flower ? 0.24F + random.nextFloat() * 0.06F : 0.11F + random.nextFloat() * 0.06F;
            p.spinA = random.nextFloat() * 360.0F;
            p.spinB = random.nextFloat() * 360.0F;
            p.spinSpeedA = (random.nextFloat() - 0.5F) * (p.flower ? 90.0F : 420.0F);
            p.spinSpeedB = (random.nextFloat() - 0.5F) * (p.flower ? 60.0F : 360.0F);
            p.tint = random.nextFloat();
            p.alpha = 0.0F;
            particles.add(p);
        }
    }


    private void orbit(Particle p, Vec3d center, float height, float width, float dt) {
        p.angle += p.angularSpeed * dt;
        p.level -= p.sink * dt;
        p.fade = 1.0F;
        if (p.level < 0.0F) {
            p.level += 1.0F;
            p.alpha = 0.0F;
        }
        p.alpha = Math.min(1.0F, p.alpha + dt * 1.8F);
        float edge = Math.min(1.0F, Math.min(p.level / 0.08F, (1.0F - p.level) / 0.08F));
        p.fade = MathHelper.clamp(edge, 0.0F, 1.0F);
        double radius = width * 0.62F * p.radiusScale * (1.0F + 0.1F * MathHelper.sin(time * 1.7F + p.phase));
        double prevX = p.x;
        double prevY = p.y;
        double prevZ = p.z;
        p.x = center.x + Math.cos(p.angle) * radius;
        p.z = center.z + Math.sin(p.angle) * radius;
        p.y = center.y + 0.1 + p.level * height * 1.05 + MathHelper.sin(time * 2.3F + p.phase) * 0.05;
        if (p.placed) {
            p.vx = (p.x - prevX) / dt;
            p.vy = (p.y - prevY) / dt;
            p.vz = (p.z - prevZ) / dt;
        }
        p.placed = true;
        p.spinA += p.spinSpeedA * dt;
        p.spinB += p.spinSpeedB * dt;
    }


    private void fall(Particle p, float dt) {
        p.age += dt;
        if (p.grounded) {
            p.groundTime += dt;
            p.fade = 1.0F - MathHelper.clamp((p.groundTime - GROUND_LIFE) / 0.8F, 0.0F, 1.0F);
            if (p.fade <= 0.0F) p.dead = true;
            return;
        }
        float drag = (float) Math.exp(-DRAG * dt);
        p.vx *= drag;
        p.vz *= drag;
        p.vy = Math.max(-TERMINAL_FALL, p.vy * drag - GRAVITY * dt);
        double sway = MathHelper.sin(time * 3.1F + p.phase) * 0.55;
        p.x += (p.vx + Math.cos(p.phase) * sway) * dt;
        p.y += p.vy * dt;
        p.z += (p.vz + Math.sin(p.phase) * sway) * dt;
        p.spinA += p.spinSpeedA * dt;
        p.spinB += p.spinSpeedB * dt;
        p.alpha = Math.min(1.0F, p.alpha + dt * 3.0F);
        if (p.y <= p.groundY) {
            p.y = p.groundY;
            p.grounded = true;
            p.spinB = 0.0F;
        }
        p.fade = 1.0F - MathHelper.clamp((p.age - FREE_LIFE) / 1.0F, 0.0F, 1.0F);
        if (p.fade <= 0.0F) p.dead = true;
    }


    private void release() {
        double sumX = 0.0;
        double sumZ = 0.0;
        double minY = Double.MAX_VALUE;
        int count = 0;
        for (Particle p : particles) {
            if (!p.orbiting) continue;
            sumX += p.x;
            sumZ += p.z;
            minY = Math.min(minY, p.y);
            count++;
        }
        if (count == 0) return;
        double ground = findGround(sumX / count, minY + 0.5, sumZ / count);
        for (Particle p : particles) {
            if (!p.orbiting) continue;
            p.orbiting = false;
            p.vx = p.vx * 0.55 + (random.nextDouble() - 0.5) * 0.6;
            p.vz = p.vz * 0.55 + (random.nextDouble() - 0.5) * 0.6;
            p.vy = 0.3 + random.nextDouble() * 0.6;
            p.groundY = ground;
            p.age = 0.0F;
            p.alpha = Math.max(p.alpha * p.fade, 0.4F);
            p.fade = 1.0F;
        }
    }

    private double findGround(double gx, double fromY, double gz) {
        if (mc.world == null) return fromY - 1.0;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int startY = MathHelper.floor(fromY);
        for (int by = startY; by > startY - 10; by--) {
            pos.set(MathHelper.floor(gx), by, MathHelper.floor(gz));
            BlockState state = mc.world.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(mc.world, pos);
            if (!shape.isEmpty()) {
                double top = by + shape.getMax(Direction.Axis.Y);
                if (top <= fromY + 0.05) return top + 0.015;
            }
        }
        return fromY - 1.0;
    }

    private void draw(MatrixStack matrices) {
        Camera camera = mc.gameRenderer == null ? null : mc.gameRenderer.getCamera();
        if (camera == null) return;
        Vec3d cam = camera.getCameraPos();
        Matrix4f base = matrices.peek().getPositionMatrix();

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthMask(false);
        try {
            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            LegacyRenderSystem.setShaderTexture(0, BLOOM);
            BufferBuilder glow = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            float yaw = camera.getYaw();
            float pitch = camera.getPitch();
            for (Particle p : particles) {
                float alpha = p.alpha * p.fade * (p.flower ? 0.22F : 0.08F);
                if (alpha <= 0.01F || p.grounded) continue;
                transform.set(base).translate((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z))
                        .rotateY((float) Math.toRadians(-yaw)).rotateX((float) Math.toRadians(pitch));
                quad(glow, transform, p.size * 2.6F, p.size * 2.6F, glowColor, alpha);
            }
            finish(glow);

            LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
            drawLayer(base, cam, false, petalTexture);
            drawLayer(base, cam, true, flowerTexture);
        } finally {
            LegacyRenderSystem.depthMask(true);
            LegacyRenderSystem.enableCull();
            LegacyRenderSystem.defaultBlendFunc();
            LegacyRenderSystem.disableBlend();
        }
    }

    private void drawLayer(Matrix4f base, Vec3d cam, boolean flowers, Identifier texture) {
        LegacyRenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (Particle p : particles) {
            if (p.flower != flowers) continue;
            float alpha = p.alpha * p.fade;
            if (alpha <= 0.01F) continue;
            transform.set(base).translate((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
            if (p.grounded) {
                transform.rotateX(MathHelper.HALF_PI).rotateZ((float) Math.toRadians(p.spinA));
            } else {
                transform.rotateY((float) Math.toRadians(p.spinA))
                        .rotateX((float) Math.toRadians(p.spinB))
                        .rotateZ(MathHelper.sin(time * 2.0F + p.phase) * 0.6F);
            }
            int color = flowers ? 0xFFFFFFFF : mix(0xFFFFFFFF, petalTint, p.tint);
            float height = flowers ? p.size : p.size * 1.1F;
            quad(buffer, transform, p.size, height, color, alpha);
        }
        finish(buffer);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private static void quad(BufferBuilder buffer, Matrix4f matrix, float width, float height, int color, float alpha) {
        int r = color >> 16 & 255;
        int g = color >> 8 & 255;
        int b = color & 255;
        int a = Math.round(255 * MathHelper.clamp(alpha, 0.0F, 1.0F));
        float hw = width * 0.5F;
        float hh = height * 0.5F;
        buffer.vertex(matrix, -hw, -hh, 0.0F).texture(0.0F, 1.0F).color(r, g, b, a);
        buffer.vertex(matrix, hw, -hh, 0.0F).texture(1.0F, 1.0F).color(r, g, b, a);
        buffer.vertex(matrix, hw, hh, 0.0F).texture(1.0F, 0.0F).color(r, g, b, a);
        buffer.vertex(matrix, -hw, hh, 0.0F).texture(0.0F, 0.0F).color(r, g, b, a);
    }

    private static void finish(BufferBuilder buffer) {
        BuiltBuffer built = buffer.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
    }

    private static final class Particle {
        double x, y, z;
        double vx, vy, vz;
        double groundY;
        float angle, level, angularSpeed, sink, radiusScale, phase;
        float size, spinA, spinB, spinSpeedA, spinSpeedB, tint;
        float alpha, fade = 1.0F, age, groundTime;
        boolean flower, orbiting, grounded, dead, placed;
    }
}
