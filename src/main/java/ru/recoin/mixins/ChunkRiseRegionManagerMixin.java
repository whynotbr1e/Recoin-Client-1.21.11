package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.implement.features.modules.render.Animations;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.chunk.region.RenderRegionManager", remap = false)
public class ChunkRiseRegionManagerMixin {
    @WrapOperation(method = "uploadResults(Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion;Ljava/util/Collection;)V", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/region/RenderRegion$DeviceResources;writeMeshTimes(II)V"))
    private void recoin$recordRiseStart(RenderRegion.DeviceResources resources, int section, int fadeStart,
                                        Operation<Void> original, @Local(argsOnly = true) RenderRegion region) {
        Animations animations = Animations.getInstance();
        if (fadeStart == -1 && animations != null && animations.chunksEnabled()) {
            long elapsed = System.currentTimeMillis() - region.getCreationTime();
            if (elapsed >= 0 && elapsed <= Integer.MAX_VALUE - 2) fadeStart = -(int) elapsed - 2;
        }
        original.call(resources, section, fadeStart);
    }
}
