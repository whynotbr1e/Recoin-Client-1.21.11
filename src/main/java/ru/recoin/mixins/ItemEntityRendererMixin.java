package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.entity.state.ItemStackEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.render.Items2D;
import ru.recoin.implement.features.modules.render.ItemShader;
import ru.recoin.implement.features.modules.render.ShaderESP;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"), require = 0)
    private void recoin$keepShaderEspOutline(ItemEntity entity, ItemEntityRenderState state, float tickDelta, CallbackInfo ci) {
        ItemShader items = ItemShader.getInstance();
        if (items != null && items.highlights(entity)) {
            state.outlineColor = items.marker(entity);
            return;
        }
        ShaderESP shader = ShaderESP.getInstance();
        if (shader != null && shader.shouldHighlight(entity)) state.outlineColor = shader.getOutlineColor(entity);
    }

    @Redirect(
            method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/entity/ItemEntityRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;Lnet/minecraft/util/math/random/Random;Lnet/minecraft/util/math/Box;)V"
            ),
            require = 0
    )
    private void recoin$render2dItems(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                       ItemStackEntityRenderState state, Random random, Box modelBounds) {
        Items2D module = Items2D.getInstance();
        if (module == null || !module.isState() || !(state instanceof ItemEntityRenderState itemState)) {
            ItemEntityRenderer.render(matrices, queue, light, state, random, modelBounds);
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (itemState.itemRenderState.isEmpty() || client.gameRenderer == null || client.gameRenderer.getCamera() == null) {
            ItemEntityRenderer.render(matrices, queue, light, state, random, modelBounds);
            return;
        }

        float vanillaRotation = ItemEntity.getRotation(itemState.age, itemState.uniqueOffset);
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotation(-vanillaRotation));
        matrices.multiply(client.gameRenderer.getCamera().getRotation());

        random.setSeed(itemState.seed);
        int amount = Math.max(1, itemState.renderedAmount);
        for (int i = 0; i < amount; i++) {
            matrices.push();
            if (i > 0) {
                matrices.translate((random.nextFloat() * 2.0F - 1.0F) * 0.12F,
                        (random.nextFloat() * 2.0F - 1.0F) * 0.08F,
                        i * 0.015F);
            }
            matrices.scale(0.75F, 0.75F, 0.06F);
            itemState.itemRenderState.render(matrices, queue, light, OverlayTexture.DEFAULT_UV, itemState.outlineColor);
            matrices.pop();
        }
        matrices.pop();
    }

}
