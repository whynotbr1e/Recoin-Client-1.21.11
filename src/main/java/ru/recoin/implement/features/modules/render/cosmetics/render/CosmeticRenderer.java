package ru.recoin.implement.features.modules.render.cosmetics.render;

import net.minecraft.entity.player.PlayerSkinType;
import ru.recoin.implement.features.modules.render.cosmetics.model.ModelPosition;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.implement.features.modules.render.cosmetics.model.CosmeticModel;
import ru.recoin.implement.features.modules.render.cosmetics.model.ModelPosition;

public class CosmeticRenderer {
   private static CosmeticRenderer instance;
   private final GeckolibCosmeticRenderer geckolibRenderer = GeckolibCosmeticRenderer.getInstance();
   private final RenderStack stack = new RenderStack();

   public static CosmeticRenderer getInstance() {
      if (instance == null) {
         instance = new CosmeticRenderer();
      }
      return instance;
   }

   public void renderCosmetic(CosmeticModel cosmetic, AbstractClientPlayerEntity player, MatrixStack matrices, VertexConsumerProvider provider, int light, PlayerEntityModel playerModel, float tickDelta) {
      if (cosmetic != null && cosmetic.getTextureId() != null) {
         this.stack.update(matrices);
         this.stack.push();
         float yOffset = this.transformToPosition(cosmetic, playerModel);
         this.stack.rotateZDegrees(180.0F);
         this.stack.translate(cosmetic.getX(), cosmetic.getY() + yOffset, cosmetic.getZ());
         this.stack.rotateYDegrees(cosmetic.getYaw());
         this.stack.rotateXDegrees(cosmetic.getPitch());
         this.stack.rotateZDegrees(cosmetic.getRoll());
         this.stack.scale(cosmetic.getScale(), cosmetic.getScale(), cosmetic.getScale());
         fitSlimArm(cosmetic, player);
         this.geckolibRenderer.renderCosmetic(cosmetic, matrices, provider, light);
         this.stack.pop();
      }
   }

   public void renderCosmetic(CosmeticModel cosmetic, AbstractClientPlayerEntity player, MatrixStack matrices, VertexConsumer vertexConsumer, int light, PlayerEntityModel playerModel, float tickDelta) {
      renderCosmetic(cosmetic, player, matrices, vertexConsumer, light, playerModel, tickDelta, 0.0F);
   }

   public void renderCosmetic(CosmeticModel cosmetic, AbstractClientPlayerEntity player, MatrixStack matrices, VertexConsumer vertexConsumer, int light, PlayerEntityModel playerModel, float tickDelta, float extraY) {
      if (cosmetic != null && cosmetic.getTextureId() != null && vertexConsumer != null) {
         this.stack.update(matrices);
         this.stack.push();
         float yOffset = this.transformToPosition(cosmetic, playerModel) + extraY;
         this.stack.rotateZDegrees(180.0F);
         this.stack.translate(cosmetic.getX(), cosmetic.getY() + yOffset, cosmetic.getZ());
         this.stack.rotateYDegrees(cosmetic.getYaw());
         this.stack.rotateXDegrees(cosmetic.getPitch());
         this.stack.rotateZDegrees(cosmetic.getRoll());
         this.stack.scale(cosmetic.getScale(), cosmetic.getScale(), cosmetic.getScale());
         fitSlimArm(cosmetic, player);
         this.geckolibRenderer.renderCosmetic(cosmetic, matrices, vertexConsumer, light);
         this.stack.pop();
      }
   }

   private void fitSlimArm(CosmeticModel cosmetic, AbstractClientPlayerEntity player) {
      if (player == null || player.getSkin().model() != PlayerSkinType.SLIM) return;
      if (cosmetic.getPosition() != ModelPosition.RIGHT_ARM && cosmetic.getPosition() != ModelPosition.LEFT_ARM) return;
      this.stack.translate(-0.03125F, 0.0F, 0.0F);
      this.stack.scale(0.75F, 1.0F, 1.0F);
   }

   private float transformToPosition(CosmeticModel cosmetic, PlayerEntityModel model) {
      float yOffset = 0.0F;
      ModelPosition pos = cosmetic.getPosition();
      if (model == null) {
         return yOffset;
      }

      switch (pos) {
         case HEAD:
            this.transformToModelPart(model.head);
            yOffset = 0.5F;
            break;
         case ABOVE_HEAD:
            yOffset = 0.75F;
            break;
         case BODY:
            this.transformToModelPart(model.body);
            yOffset = -0.3F;
            break;
         case RIGHT_ARM:
            this.transformToModelPart(model.rightArm);
            yOffset = -0.25F;
            break;
         case LEFT_ARM:
            this.transformToModelPart(model.leftArm);
            yOffset = -0.25F;
            break;
         case RIGHT_LEG:
            this.transformToModelPart(model.rightLeg);
            yOffset = -0.35F;
            break;
         case LEFT_LEG:
            this.transformToModelPart(model.leftLeg);
            yOffset = -0.35F;
            break;
         case FREE:
         default:
            break;
      }

      return yOffset;
   }

   private void transformToModelPart(ModelPart part) {
      part.applyTransform(this.stack.get());
   }
}
