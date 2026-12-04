package ru.recoin.mixins;

import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.shader.ShaderLoader", remap = false)
public class ChunkRiseShaderLoaderMixin {
    @Inject(method = "getShaderSource", at = @At("RETURN"), cancellable = true)
    private static void recoin$animateTerrain(Identifier id, CallbackInfoReturnable<String> cir) {
        if (!id.getNamespace().equals("sodium") || !id.getPath().equals("blocks/block_layer_opaque.vsh")) return;
        String source = cir.getReturnValue();
        String position = "vec3 position = _vert_position + translation;";
        if (!source.contains(position) || !source.contains("ivec4 u_chunkFades[64]")) return;
        cir.setReturnValue(source.replace("uniform int u_CurrentTime;",
                "uniform int u_CurrentTime;\nuniform float u_RecoinRiseDuration;")
                .replace(position, position + """

                        if (u_RecoinRiseDuration > 0.0) {
                            int index = int(_draw_id);
                            int stamp = u_chunkFades[index >> 2][index & 3];
                            if (stamp != -1) {
                                int started = stamp < -1 ? -(stamp + 2) : stamp;
                                float remaining = 1.0 - clamp(float(u_CurrentTime - started) / u_RecoinRiseDuration, 0.0, 1.0);
                                position.y -= 16.0 * remaining * remaining * remaining;
                            }
                        }
                        """));
    }
}
