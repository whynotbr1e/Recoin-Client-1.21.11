package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public final class MainMenuBackgroundPipeline {
    private static final Identifier SHADER = Identifier.of("minecraft", "core/recoin_menu_background");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/menu_background"))
                    .withVertexShader(SHADER)
                    .withFragmentShader(SHADER)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    public void draw(DrawContext context, int width, int height, float mouseX, float mouseY, float energy) {
        if (context == null || width <= 0 || height <= 0) return;

        long cycleNanos = 60_000_000_000L;
        int time = Math.round((System.nanoTime() % cycleNanos) / (float) cycleNanos * 65535.0F);
        int pointerX = Math.clamp(Math.round(mouseX / width * 255.0F), 0, 255);
        int pointerY = Math.clamp(Math.round(mouseY / height * 254.0F), 0, 254) + 1;
        int packed = (pointerY << 24) | (((time >>> 8) & 0xFF) << 16)
                | ((time & 0xFF) << 8) | pointerX;
        context.createNewRootLayer();
        context.fill(PIPELINE, 0, 0, width, height, packed);
        context.createNewRootLayer();
    }

    public void draw(DrawContext context, int x1, int y1, int x2, int y2, float mouseX, float mouseY) {
        if (context == null || x2 <= x1 || y2 <= y1) return;

        long cycleNanos = 60_000_000_000L;
        int time = Math.round((System.nanoTime() % cycleNanos) / (float) cycleNanos * 65535.0F);
        float w = x2 - x1;
        float h = y2 - y1;
        int pointerX = Math.clamp(Math.round((mouseX - x1) / w * 255.0F), 0, 255);
        int pointerY = Math.clamp(Math.round((mouseY - y1) / h * 254.0F), 0, 254) + 1;
        int packed = (pointerY << 24) | (((time >>> 8) & 0xFF) << 16)
                | ((time & 0xFF) << 8) | pointerX;
        context.createNewRootLayer();
        context.fill(PIPELINE, x1, y1, x2, y2, packed);
        context.createNewRootLayer();
    }
}
