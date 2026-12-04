package ru.recoin.mixins;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.render.HitColor;

@Mixin(OverlayTexture.class)
public abstract class OverlayTextureMixin {
    @Shadow @Final
    private NativeImageBackedTexture texture;

    @Unique
    private int recoin$overlayColor = 0xB2FF0000;

    @Inject(method = "getTextureView", at = @At("HEAD"))
    private void recoin$updateHitColor(CallbackInfoReturnable<GpuTextureView> cir) {
        HitColor module = HitColor.getInstance();
        int overlayColor = 0xB2FF0000;
        if (module != null && module.isState()) {
            int color = module.getColorValue();
            overlayColor = ((255 - (color >>> 24)) << 24) | (color & 0x00FFFFFF);
        }
        if (overlayColor == recoin$overlayColor) return;
        NativeImage image = texture.getImage();
        if (image == null) return;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) {
                image.setColorArgb(x, y, overlayColor);
            }
        }
        texture.upload();
        recoin$overlayColor = overlayColor;
    }
}
