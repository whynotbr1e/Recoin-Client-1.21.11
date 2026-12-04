package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogData;
import net.minecraft.client.render.fog.FogModifier;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.render.fog.StatusEffectFogModifier;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.implement.events.render.FogEvent;
import ru.recoin.implement.features.modules.render.NoRender;

@Mixin(FogRenderer.class)
public class BackGroundRendererMixin {

    @ModifyExpressionValue(
            method = {"getFogColor", "applyFog"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogModifier;shouldApply(Lnet/minecraft/block/enums/CameraSubmersionType;Lnet/minecraft/entity/Entity;)Z")
    )
    private boolean recoin$skipBadEffectFog(boolean original, @Local FogModifier modifier) {
        NoRender noRender = NoRender.getInstance();
        if (noRender.isState() && noRender.modeSetting.isSelected("Bad Effects") && modifier instanceof StatusEffectFogModifier) {
            return false;
        }
        return original;
    }

    @Inject(method = "getFogColor", at = @At(value = "HEAD"), cancellable = true)
    private void getFogColorHook(Camera camera, float tickDelta, ClientWorld world, int clampedViewDistance, float skyDarkness, CallbackInfoReturnable<Vector4f> cir) {
        if (!EventManager.hasSubscribers(FogEvent.class)) return;
        FogEvent event = new FogEvent();
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            int color = event.getColor();
            cir.setReturnValue(new Vector4f(ColorUtil.redf(color), ColorUtil.greenf(color), ColorUtil.bluef(color), ColorUtil.alphaf(color)));
        }
    }

    @ModifyArgs(
            method = "applyFog",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogRenderer;applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V")
    )
    private void modifyFog(Args args, Camera camera, int viewDistance, RenderTickCounter tickCounter,
                           float skyDarkness, ClientWorld world) {
        if (!EventManager.hasSubscribers(FogEvent.class)) return;
        FogEvent event = new FogEvent();
        EventManager.callEvent(event);
        if (event.isCancelled()) {
            int color = event.getColor();
            args.set(2, new Vector4f(ColorUtil.redf(color), ColorUtil.greenf(color),
                    ColorUtil.bluef(color), ColorUtil.alphaf(color)));
            args.set(3, 2.0F);
            args.set(4, event.getDistance());
            args.set(5, 2.0F);
            args.set(6, event.getDistance());
            args.set(7, event.getDistance());
            args.set(8, event.getDistance());
        }
    }

    @Inject(
            method = "applyFog",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/systems/RenderSystem;getDevice()Lcom/mojang/blaze3d/systems/GpuDevice;"
            ),
            require = 0
    )
    private void recoin$modifyFogSources(Camera camera, int viewDistance, RenderTickCounter tickCounter,
                                         float skyDarkness, ClientWorld world,
                                         CallbackInfoReturnable<Vector4f> cir,
                                         @Local Vector4f fogColor, @Local FogData fogData) {
        if (!EventManager.hasSubscribers(FogEvent.class)) return;
        FogEvent event = new FogEvent();
        EventManager.callEvent(event);
        if (!event.isCancelled()) {
            return;
        }

        int color = event.getColor();
        fogColor.set(ColorUtil.redf(color), ColorUtil.greenf(color),
                ColorUtil.bluef(color), ColorUtil.alphaf(color));

        float distance = event.getDistance();
        fogData.environmentalStart = 2.0F;
        fogData.environmentalEnd = distance;
        fogData.renderDistanceStart = 2.0F;
        fogData.renderDistanceEnd = distance;
        fogData.skyEnd = distance;
        fogData.cloudEnd = distance;
    }
}
