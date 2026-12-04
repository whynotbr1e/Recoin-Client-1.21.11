package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;

public final class ShaderEspOutlinePipeline {
    public static final int TEXTURE_MARKER = 0xFFFC02FD;
    public static final int FRIEND_MARKER = 0xFF02FD04;
    private static final RenderPipeline CULL = create(true);
    private static final RenderPipeline NO_CULL = create(false);

    private ShaderEspOutlinePipeline() {
    }

    private static RenderPipeline create(boolean cull) {
        return RenderPipelines.register(RenderPipeline.builder(RenderPipelines.RENDERTYPE_OUTLINE_SNIPPET)
                .withLocation(Identifier.of("recoin", "pipeline/shader_esp_outline_" + (cull ? "cull" : "no_cull")))
                .withFragmentShader(Identifier.of("minecraft", "core/recoin_shader_esp_outline"))
                .withCull(cull).build());
    }

    public static RenderPipeline replace(RenderPipeline pipeline) {
        if (pipeline == RenderPipelines.OUTLINE_CULL) return CULL;
        if (pipeline == RenderPipelines.OUTLINE_NO_CULL) return NO_CULL;
        return pipeline;
    }
}
