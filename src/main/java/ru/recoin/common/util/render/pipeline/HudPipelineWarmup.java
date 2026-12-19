package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;

/** Prime one frequently used HUD program per menu frame, after resource loading. */
public final class HudPipelineWarmup {
    private static int next;

    private HudPipelineWarmup() {}

    public static void step() {
        RenderPipeline pipeline = switch (next) {
            case 0 -> DirectRectPipeline.BATCH_PIPELINE;
            case 1 -> DirectRectPipeline.PIPELINE;
            case 2 -> DropShadowPipeline.PIPELINE;
            case 3 -> StyledBlurPipeline.GAUSSIAN_PIPELINE;
            case 4 -> StyledBlurPipeline.HUD_PIPELINE;
            case 5 -> StyledBlurPipeline.PIPELINE;
            case 6 -> DirectRectPipeline.SMALL_PIPELINE;
            default -> null;
        };
        if (pipeline == null) return;
        next++;
        RenderSystem.getDevice().precompilePipeline(pipeline);
    }
}
