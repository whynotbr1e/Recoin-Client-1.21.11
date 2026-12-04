package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gl.DynamicUniforms;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.implement.features.modules.render.Animations;

@Mixin(WorldRenderer.class)
public class ChunkRiseWorldRendererMixin {
    @WrapOperation(method = "renderBlockLayers", at = @At(value = "NEW",
            target = "(Lorg/joml/Matrix4fc;IIIFII)Lnet/minecraft/client/gl/DynamicUniforms$ChunkSectionsValue;"))
    private DynamicUniforms.ChunkSectionsValue recoin$animateChunkRise(
            Matrix4fc modelView, int x, int y, int z, float visibility, int atlasWidth, int atlasHeight,
            Operation<DynamicUniforms.ChunkSectionsValue> original, @Local ChunkBuilder.BuiltChunk chunk) {
        Animations animations = Animations.getInstance();
        float offset = animations == null ? 0.0F : animations.chunkYOffset(chunk);
        if (offset != 0.0F) modelView = new Matrix4f(modelView).translate(0.0F, offset, 0.0F);
        return original.call(modelView, x, y, z, visibility, atlasWidth, atlasHeight);
    }
}
