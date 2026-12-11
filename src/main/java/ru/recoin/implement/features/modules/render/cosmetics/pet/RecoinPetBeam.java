package ru.recoin.implement.features.modules.render.cosmetics.pet;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.gl.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import ru.recoin.common.QuickImports;

/** The two tapered ribbons and endpoint glows used by the original Claude pet. */
final class RecoinPetBeam implements QuickImports {
    private static final RenderLayer SOFT = layer(0);
    private static final RenderLayer CORE = layer(1);
    private static final RenderLayer DOT = layer(2);
    private static final int COLOR = 0xFF8F4F;
    private static final int HIGHLIGHT = 0xFFCDB0;

    private static RenderLayer layer(int mode) {
        Identifier shader = Identifier.of("recoin", "core/recoin_pet_beam");
        RenderPipeline pipeline = RenderPipeline.builder()
                .withLocation(Identifier.of("recoin", "pipeline/recoin_pet_beam_" + mode))
                .withVertexShader(shader).withFragmentShader(shader).withShaderDefine("BEAM_MODE", mode)
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(false).withCull(false).build();
        return RenderLayer.of("recoin_pet_beam_" + mode,
                RenderSetup.builder(pipeline).translucent().expectedBufferSize(8192).build());
    }

    void render(MatrixStack matrices, VertexConsumerProvider buffers, Vec3d from, Vec3d to,
                float time, float strength, float scale) {
        ribbon(matrices.peek(), buffers.getBuffer(SOFT), from, to, time, strength, false);
        ribbon(matrices.peek(), buffers.getBuffer(CORE), from, to, time, strength, true);
        var camera = mc.gameRenderer.getCamera().getRotation();
        Vec3d right = new Vec3d(new Vector3f(1, 0, 0).rotate(camera));
        Vec3d up = new Vec3d(new Vector3f(0, 1, 0).rotate(camera));
        var consumer = buffers.getBuffer(DOT);
        dot(matrices.peek(), consumer, from, right, up, 0.2F * scale, color(COLOR, strength * 0.7F));
        dot(matrices.peek(), consumer, to, right, up, 0.14F, color(HIGHLIGHT, strength * 0.9F));
    }

    private static void ribbon(MatrixStack.Entry matrix, VertexConsumer consumer, Vec3d from, Vec3d to,
                               float time, float strength, boolean core) {
        Vec3d tangent = to.subtract(from);
        for (int segment = 0; segment < 11; segment++) {
            float start = segment / 11.0F;
            float end = (segment + 1) / 11.0F;
            Vec3d a = from.lerp(to, start);
            Vec3d b = from.lerp(to, end);
            Vec3d sideA = tangent.crossProduct(a);
            Vec3d sideB = tangent.crossProduct(b);
            sideA = sideA.multiply(width(start, core) / Math.max(sideA.length(), 1.0E-7));
            sideB = sideB.multiply(width(end, core) / Math.max(sideB.length(), 1.0E-7));
            int colorA = ribbonColor(start, time, strength, core);
            int colorB = ribbonColor(end, time, strength, core);
            vertex(matrix, consumer, a.subtract(sideA), 0, 0, colorA);
            vertex(matrix, consumer, a.add(sideA), 0, 1, colorA);
            vertex(matrix, consumer, b.add(sideB), 0, 1, colorB);
            vertex(matrix, consumer, b.subtract(sideB), 0, 0, colorB);
        }
    }

    private static float width(float progress, boolean core) {
        return core ? 0.012F * (1.0F - 0.3F * progress) : 0.05F * (1.0F - 0.4F * progress);
    }

    private static int ribbonColor(float progress, float time, float strength, boolean core) {
        float pulse = 0.5F + 0.5F * (float) Math.sin(Math.PI * 2 * (progress * 2.5F - time * 2.5F));
        pulse *= pulse * pulse;
        return color(core ? HIGHLIGHT : COLOR,
                strength * (core ? 0.55F + 0.45F * pulse : 0.25F + 0.35F * pulse));
    }

    private static int color(int rgb, float alpha) {
        return Math.clamp(Math.round(alpha * 255.0F), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    private static void dot(MatrixStack.Entry matrix, VertexConsumer consumer, Vec3d center,
                            Vec3d right, Vec3d up, float size, int color) {
        vertex(matrix, consumer, center.subtract(right.add(up).multiply(size)), 0, 0, color);
        vertex(matrix, consumer, center.add(right.subtract(up).multiply(size)), 1, 0, color);
        vertex(matrix, consumer, center.add(right.add(up).multiply(size)), 1, 1, color);
        vertex(matrix, consumer, center.add(up.subtract(right).multiply(size)), 0, 1, color);
    }

    private static void vertex(MatrixStack.Entry matrix, VertexConsumer consumer, Vec3d position,
                               float u, float v, int color) {
        consumer.vertex(matrix, (float) position.x, (float) position.y, (float) position.z).texture(u, v).color(color);
    }
}
