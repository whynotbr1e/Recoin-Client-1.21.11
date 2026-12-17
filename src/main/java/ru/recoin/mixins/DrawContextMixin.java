package ru.recoin.mixins;

import net.minecraft.client.gui.DrawContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.item.KeyedItemRenderState;
import ru.recoin.common.util.render.GuiItemState;
import ru.recoin.common.util.render.Render2DUtil;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.ItemGuiAlpha;

@Mixin(DrawContext.class)
public class DrawContextMixin {
    @WrapOperation(method = "drawItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;III)V",
            at = @At(value = "NEW", target = "()Lnet/minecraft/client/render/item/KeyedItemRenderState;"), require = 0)
    private KeyedItemRenderState recoin$borrowHudItem(Operation<KeyedItemRenderState> original) {
        if (Render2DUtil.getActiveContext() == (Object) this
                && (Object) ((DrawContextAccessor) (Object) this).recoin$getState() instanceof GuiItemState.Owner owner) {
            return owner.recoin$borrowItemState();
        }
        return original.call();
    }

    @ModifyArg(
            method = {"drawItemBar", "drawCooldownProgress"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/DrawContext;fill(Lcom/mojang/blaze3d/pipeline/RenderPipeline;IIIII)V"
            ),
            index = 5,
            require = 0
    )
    private int recoin$fadeItemBars(int color) {
        return ColorUtil.multAlpha(color, ItemGuiAlpha.current());
    }

    @Inject(method = "drawStackCount", at = @At("HEAD"), cancellable = true, require = 0)
    private void recoin$fadeItemCount(TextRenderer renderer, ItemStack stack, int x, int y,
                                      String countOverride, CallbackInfo ci) {
        float alpha = ItemGuiAlpha.current();
        if (alpha >= 0.999F) return;

        if (stack.getCount() != 1 || countOverride != null) {
            String count = countOverride == null ? String.valueOf(stack.getCount()) : countOverride;
            DrawContext context = (DrawContext) (Object) this;
            context.drawText(renderer, count, x + 19 - 2 - renderer.getWidth(count), y + 9,
                    ColorUtil.multAlpha(0xFFFFFFFF, alpha), true);
        }
        ci.cancel();
    }
}
