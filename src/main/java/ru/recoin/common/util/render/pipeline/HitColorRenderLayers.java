package ru.recoin.common.util.render.pipeline;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.LayeringTransform;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.function.BiFunction;

public final class HitColorRenderLayers {
    private static final RenderPipeline ARMOR = createPipeline(false);
    private static final RenderPipeline DECAL = createPipeline(true);
    private static final BiFunction<Identifier, Boolean, RenderLayer> LAYERS = Util.memoize((texture, decal) ->
            RenderLayer.of("recoin_hit_color_armor", RenderSetup.builder(decal ? DECAL : ARMOR)
                    .texture("Sampler0", texture).useLightmap().useOverlay()
                    .layeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).crumbling()
                    .outlineMode(RenderSetup.OutlineMode.AFFECTS_OUTLINE).build()));

    private HitColorRenderLayers() {
    }

    private static RenderPipeline createPipeline(boolean decal) {
        return RenderPipelines.register(RenderPipeline.builder(RenderPipelines.TRANSFORMS_PROJECTION_FOG_LIGHTING_SNIPPET)
                .withLocation(Identifier.of("recoin", "pipeline/hit_color_armor" + (decal ? "_decal" : "")))
                .withVertexShader("core/entity").withFragmentShader("core/entity")
                .withSampler("Sampler0").withSampler("Sampler1").withSampler("Sampler2")
                .withShaderDefine("ALPHA_CUTOUT", 0.1F).withShaderDefine("PER_FACE_LIGHTING")
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .withDepthTestFunction(decal ? DepthTestFunction.EQUAL_DEPTH_TEST : DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withCull(false).build());
    }

    public static RenderLayer armor(Identifier texture, boolean decal) {
        return LAYERS.apply(texture, decal);
    }
}
