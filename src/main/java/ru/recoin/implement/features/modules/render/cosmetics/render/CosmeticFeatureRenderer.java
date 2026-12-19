package ru.recoin.implement.features.modules.render.cosmetics.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.implement.features.modules.render.cosmetics.Cosmetics;
import ru.recoin.implement.features.modules.render.cosmetics.model.CosmeticModel;

public class CosmeticFeatureRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   public CosmeticFeatureRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   private final MatrixStack localMatrices = new MatrixStack();

   @Override
   public void render(MatrixStack matrices, OrderedRenderCommandQueue commandQueue, int light, PlayerEntityRenderState state, float limbAngle, float tickDelta) {
      MinecraftClient client = MinecraftClient.getInstance();
      AbstractClientPlayerEntity player = client.player;
      if (player == null || commandQueue == null || state == null || state.spectator) {
         return;
      }

      Cosmetics cosmetics = Cosmetics.getInstance();
      if (cosmetics == null || !cosmetics.isState()) {
         return;
      }

      if (state.id != player.getId() || client.options.getPerspective().isFirstPerson()) {
         return;
      }

      if (cosmetics.getWingsGroup().isValue()) {
         CosmeticModel wingModel = cosmetics.getActiveWingModel();
         if (wingModel != null && wingModel.getTextureId() != null) {
            RenderLayer layer = RenderLayers.entityCutoutNoCull(wingModel.getTextureId());
            commandQueue.submitCustom(matrices, layer, (entry, vertexConsumer) -> {
               localMatrices.loadIdentity();
               localMatrices.peek().getPositionMatrix().set(entry.getPositionMatrix());
               localMatrices.peek().getNormalMatrix().set(entry.getNormalMatrix());
               CosmeticRenderer.getInstance().renderCosmetic(wingModel, player, localMatrices, vertexConsumer, light, this.getContextModel(), tickDelta);
            });
         }
      }

      if (cosmetics.getBackpacksGroup().isValue()) {
         CosmeticModel backpackModel = cosmetics.getActiveBackpackModel();
         if (backpackModel != null && backpackModel.getTextureId() != null) {
            RenderLayer layer = RenderLayers.entityCutoutNoCull(backpackModel.getTextureId());
            commandQueue.submitCustom(matrices, layer, (entry, vertexConsumer) -> {
               localMatrices.loadIdentity();
               localMatrices.peek().getPositionMatrix().set(entry.getPositionMatrix());
               localMatrices.peek().getNormalMatrix().set(entry.getNormalMatrix());
               CosmeticRenderer.getInstance().renderCosmetic(backpackModel, player, localMatrices, vertexConsumer, light, this.getContextModel(), tickDelta);
            });
         }
      }

      if (cosmetics.getWatchesGroup().isValue()) {
         CosmeticModel watchModel = cosmetics.getActiveWatchModel();
         if (watchModel != null && watchModel.getTextureId() != null) {
            RenderLayer layer = RenderLayers.entityCutoutNoCull(watchModel.getTextureId());
            commandQueue.submitCustom(matrices, layer, (entry, vertexConsumer) -> {
               localMatrices.loadIdentity();
               localMatrices.peek().getPositionMatrix().set(entry.getPositionMatrix());
               localMatrices.peek().getNormalMatrix().set(entry.getNormalMatrix());
               CosmeticRenderer.getInstance().renderCosmetic(watchModel, player, localMatrices, vertexConsumer, light, this.getContextModel(), tickDelta);
            });
         }
      }
   }
}
