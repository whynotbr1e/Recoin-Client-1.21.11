package ru.recoin.mixins;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.math.Box;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.accessor.IUserCosmeticItemState;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmetic;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmeticRenderer;

@Mixin(ItemRenderState.class)
public abstract class ItemRenderStateMixin implements IUserCosmeticItemState {
    @Shadow
    ItemDisplayContext displayContext;
    @Shadow
    public int layerCount;
    @Shadow
    public ItemRenderState.LayerRenderState[] layers;
    @Shadow
    private Box cachedModelBoundingBox;

    @Unique
    private UserCosmetic recoin$userCosmetic;

    @Override
    public UserCosmetic recoin$getUserCosmetic() {
        return recoin$userCosmetic;
    }

    @Override
    public void recoin$setUserCosmetic(UserCosmetic cosmetic) {
        recoin$userCosmetic = cosmetic;
    }

    @Override
    public void recoin$fitToSlot() {
        if (layerCount <= 0) return;
        Box box = ((ItemRenderState) (Object) this).getModelBoundingBox();
        float factor = UserCosmeticRenderer.slotFactor((float) box.getLengthX(), (float) box.getLengthY(), (float) box.getLengthZ());
        if (factor <= 0.0F) return;
        float centerX = (float) (box.minX + box.maxX) * 0.5F;
        float centerY = (float) (box.minY + box.maxY) * 0.5F;
        float centerZ = (float) (box.minZ + box.maxZ) * 0.5F;
        for (int index = 0; index < layerCount; index++) {
            ItemRenderState.LayerRenderState layer = layers[index];
            if (layer == null) continue;
            Transformation transform = layer.transform;
            layer.transform = new Transformation(new Vector3f(transform.rotation()),
                    new Vector3f(transform.translation()).sub(centerX, centerY, centerZ).mul(factor),
                    new Vector3f(transform.scale()).mul(factor));
        }
        cachedModelBoundingBox = null;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void recoin$clearUserCosmetic(CallbackInfo ci) {
        recoin$userCosmetic = null;
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recoin$renderUserCosmetic(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay,
                                           int outlineColor, CallbackInfo ci) {
        UserCosmetic cosmetic = recoin$userCosmetic;
        if (cosmetic == null || layerCount <= 0 || layers[0] == null) return;
        UserCosmeticRenderer.renderItem(cosmetic, layers[0].transform, displayContext, matrices, queue, light, overlay);
        ci.cancel();
    }
}
