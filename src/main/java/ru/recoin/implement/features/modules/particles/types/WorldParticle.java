package ru.recoin.implement.features.modules.particles.types;

import lombok.Getter;
import ru.recoin.api.feature.module.IParticleModule;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.Render3DUtil;
import net.minecraft.util.math.Box;
import ru.recoin.common.util.particle.AbstractParticle;
import ru.recoin.implement.features.modules.particles.render.ParticleRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.awt.*;

public class WorldParticle extends AbstractParticle {
    private static final org.joml.Quaternionf ROTATION = new org.joml.Quaternionf();
    private static final MatrixStack PARTICLE_STACK = new MatrixStack();
    @Getter
    private final String particleMode;
    private final String glyphTexture;
    @Getter
    private final float health;
    private final IParticleModule module;

    public WorldParticle(double x, double y, double z, Color color, float rotationAngle, float rotationSpeed,
                        float health, String mode, String physics, String glyphTexture,
                        float lifeTime, float scale, float speed, IParticleModule module) {
        super(x, y, z, color, rotationAngle, rotationSpeed, lifeTime, scale, physics, !mode.equals("Network"));
        this.health = health;
        this.particleMode = mode;
        this.glyphTexture = glyphTexture;
        this.module = module;

        initMotion(speed);
    }

    @Override
    public void render(MatrixStack matrixStack, long currentTime) {
        float size = scale;
        float renderScale = particleMode.equals("Text") ? 0.025f * size : 0.07f;

        float alpha = cachedAlpha;

        final double posX = MathUtil.interpolate(px, x);
        final double posY = MathUtil.interpolate(py, y);
        final double posZ = MathUtil.interpolate(pz, z);
        var frustum = Render3DUtil.getWorldFrustum();
        if (frustum != null && !particleMode.equals("Text")) {
            // Largest bloom is 4.2 * size wide. Include rotation and the offset pivot of sprites.
            double extent = 4.0 * size * renderScale + 0.05;
            if (!frustum.isVisible(new Box(posX - extent, posY - extent, posZ - extent,
                    posX + extent, posY + extent, posZ + extent))) return;
        }
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();

        final float interpolatedAngle = MathUtil.interpolate(prevRotationAngle, rotationAngle);

        MatrixStack stack = PARTICLE_STACK;
        org.joml.Matrix4f matrix = stack.peek().getPositionMatrix();
        matrix.set(matrixStack.peek().getPositionMatrix())
                .translate((float) (posX - cameraPos.x), (float) (posY - cameraPos.y), (float) (posZ - cameraPos.z))
                .scale(renderScale, renderScale, renderScale);

        boolean is3DGeometric = particleMode.equals("Cube") || particleMode.equals("Pyramid") || particleMode.equals("3D Lines");

        if (is3DGeometric) {
            stack.push();
            stack.peek().getPositionMatrix().rotate(mc.gameRenderer.getCamera().getRotation());
            float bloomScale = particleMode.equals("3D Lines") ? size * 3.5f : size * 4.2f;
            ParticleRenderer.drawCenteredBloom(stack, bloomScale, alpha, module, color, colorOffset);
            stack.pop();

            if (particleMode.equals("Cube")) {
                matrix.rotate(ROTATION.rotationY(interpolatedAngle * 0.017453292F));
                matrix.rotate(ROTATION.rotationX(interpolatedAngle * 0.7f * 0.017453292F));
                matrix.rotate(ROTATION.rotationZ(interpolatedAngle * 0.35f * 0.017453292F));
            } else if (particleMode.equals("Pyramid")) {
                matrix.rotate(ROTATION.rotationY(interpolatedAngle * 0.017453292F));
                matrix.rotate(ROTATION.rotationX(interpolatedAngle * 0.6f * 0.017453292F));
            } else {
                matrix.rotate(ROTATION.rotationY(interpolatedAngle * 0.017453292F));
                matrix.rotate(ROTATION.rotationX(interpolatedAngle * 0.8f * 0.017453292F));
                matrix.rotate(ROTATION.rotationZ(interpolatedAngle * 0.5f * 0.017453292F));
            }

            ParticleRenderer.render(stack, particleMode, size, alpha, color, glyphTexture, health, module, colorOffset);
        } else {
            matrix.rotate(mc.gameRenderer.getCamera().getRotation());
            matrix.translate(size / 2, size / 2, size / 2);

            boolean isZAxisLocked = particleMode.equals("Text") || particleMode.equals("Flame");
            if (isZAxisLocked) {
                matrix.rotate(ROTATION.rotationZ(180.0F * 0.017453292F));
            } else {
                matrix.rotate(ROTATION.rotationZ(interpolatedAngle * 0.017453292F));
            }

            matrix.translate(-size / 2, -size / 2, -size / 2);
            ParticleRenderer.render(stack, particleMode, size, alpha, color, glyphTexture, health, module, colorOffset);
        }
    }
}