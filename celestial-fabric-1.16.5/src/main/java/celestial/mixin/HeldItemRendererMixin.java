package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.render.RenderModules;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3f;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformation$Mode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V"))
    private void celestial$swingAnim(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                     float swingProgress, ItemStack item, float equipProgress,
                                     MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null) return;
        RenderModules.SwingAnimations sa = CelestialClient.INSTANCE.moduleManager.get(RenderModules.SwingAnimations.class);
        if (sa == null || !sa.isEnabled() || hand != Hand.MAIN_HAND) return;

        float sc = sa.scale.getFloat();
        matrices.scale(sc, sc, sc);

        float swing = (float) Math.sin(Math.sqrt(swingProgress) * Math.PI);
        String mode = sa.mode.get();
        if ("Type 1".equals(mode)) {
            matrices.translate(0.0, -0.05, -0.08);
            matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-swing * 45f));
            matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(swing * 18f));
        } else if ("Type 2".equals(mode)) {
            matrices.translate(0.05, -0.08, -0.1);
            matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-swing * 60f));
            matrices.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(-swing * 25f));
        } else if ("Smooth".equals(mode)) {
            matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-swing * 35f));
        } else if ("Block".equals(mode)) {
            matrices.translate(-0.08, 0.04, -0.1);
            matrices.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(32f));
            matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-55f - swing * 25f));
        }
    }
}
