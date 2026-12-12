package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.accessor.ICustomPlayerModelState;
import ru.recoin.api.accessor.IPitBikeRiderState;
import ru.recoin.implement.features.modules.movement.pitbike.PitBikeEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.render.ChinaHatFeatureRenderer;
import ru.recoin.common.util.render.WaveyCapeRenderer;
import ru.recoin.api.accessor.IWaveyCapeState;
import ru.recoin.implement.features.modules.movement.Speed;
import ru.recoin.implement.features.modules.render.EntityESP;
import ru.recoin.implement.features.modules.render.cosmetics.Cosmetics;

@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererMixin {
    @Inject(
            method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void recoin$hideVanillaNametag(PlayerLikeEntity entity, PlayerEntityRenderState state,
                                           float tickDelta, CallbackInfo ci) {
        EntityESP esp = EntityESP.getInstance();
        if (esp != null && esp.rendersNametag(entity)) {
            state.displayName = null;
            state.playerName = null;
        }
    }

    @Inject(method = "renderArm(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;Lnet/minecraft/client/model/ModelPart;Z)V", at = @At("TAIL"))
    private void recoin$captureArmGeometry(MatrixStack matrices, net.minecraft.client.render.command.OrderedRenderCommandQueue queue,
            int light, Identifier texture, net.minecraft.client.model.ModelPart arm, boolean sleeve, CallbackInfo ci) {
        ru.recoin.implement.features.modules.render.ViewModel viewModel = ru.recoin.implement.features.modules.render.ViewModel.getInstance();
        MinecraftClient client = MinecraftClient.getInstance();
        if (viewModel == null || !viewModel.isState() || client.player == null
                || !(client.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen)) return;
        net.minecraft.client.render.entity.model.PlayerEntityModel model = (net.minecraft.client.render.entity.model.PlayerEntityModel)
                ((PlayerEntityRenderer) (Object) this).getModel();
        boolean right = arm == model.rightArm;
        net.minecraft.util.Hand hand = right == (client.player.getMainArm() == net.minecraft.util.Arm.RIGHT)
                ? net.minecraft.util.Hand.MAIN_HAND : net.minecraft.util.Hand.OFF_HAND;
        arm.forEachCuboid(matrices, (entry, path, index, cuboid) -> viewModel.getHandGeometry().capture(hand,
                entry.getPositionMatrix(), new net.minecraft.util.math.Box(cuboid.minX / 16D, cuboid.minY / 16D, cuboid.minZ / 16D,
                        cuboid.maxX / 16D, cuboid.maxY / 16D, cuboid.maxZ / 16D)));
    }

    @Inject(method = "renderArm(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/util/Identifier;Lnet/minecraft/client/model/ModelPart;Z)V", at = @At("TAIL"))
    private void recoin$renderFirstPersonWatch(MatrixStack matrices, net.minecraft.client.render.command.OrderedRenderCommandQueue queue,
            int light, Identifier texture, net.minecraft.client.model.ModelPart arm, boolean sleeve, CallbackInfo ci) {
        Cosmetics cosmetics = Cosmetics.getInstance();
        AbstractClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null || cosmetics == null || !cosmetics.isState() || !cosmetics.getWatchesGroup().isValue()) return;
        ru.recoin.implement.features.modules.render.cosmetics.model.CosmeticModel watch = cosmetics.getActiveWatchModel();
        if (watch == null || watch.getTextureId() == null) return;
        net.minecraft.client.render.entity.model.PlayerEntityModel model = (net.minecraft.client.render.entity.model.PlayerEntityModel)
                ((PlayerEntityRenderer) (Object) this).getModel();
        ru.recoin.implement.features.modules.render.cosmetics.model.ModelPosition position = watch.getPosition();
        boolean onThisArm = position == ru.recoin.implement.features.modules.render.cosmetics.model.ModelPosition.RIGHT_ARM
                ? arm == model.rightArm
                : position == ru.recoin.implement.features.modules.render.cosmetics.model.ModelPosition.LEFT_ARM && arm == model.leftArm;
        if (!onThisArm) return;
        net.minecraft.client.model.ModelTransform armPose = arm.getTransform();
        queue.submitCustom(matrices, net.minecraft.client.render.RenderLayers.entityCutoutNoCull(watch.getTextureId()),
                (entry, vertexConsumer) -> {
                    MatrixStack local = new MatrixStack();
                    local.peek().getPositionMatrix().set(entry.getPositionMatrix());
                    local.peek().getNormalMatrix().set(entry.getNormalMatrix());
                    net.minecraft.client.model.ModelTransform current = arm.getTransform();
                    arm.setTransform(armPose);
                    try {
                        ru.recoin.implement.features.modules.render.cosmetics.render.CosmeticRenderer.getInstance()
                                .renderCosmetic(watch, player, local, vertexConsumer, light, model, 1.0F, 0.2F);
                    } finally {
                        arm.setTransform(current);
                    }
                });
    }

    @Unique
    private static final AssetInfo.TextureAssetInfo RECOIN_CAPE =
            new AssetInfo.TextureAssetInfo(Identifier.of("recoin", "capes/recoin"));

    @Inject(method = "<init>", at = @At("TAIL"))
    private void recoin$addChinaHatFeature(EntityRendererFactory.Context ctx, boolean slim, CallbackInfo ci) {
        PlayerEntityRenderer renderer = (PlayerEntityRenderer) (Object) this;
        ((LivingEntityRendererAccessor) renderer).recoin$addFeature(new ChinaHatFeatureRenderer(renderer));
        ((LivingEntityRendererAccessor) renderer).recoin$addFeature(new ru.recoin.common.util.render.PenisESPFeatureRenderer(renderer));
        ((LivingEntityRendererAccessor) renderer).recoin$addFeature(new ru.recoin.implement.features.modules.render.cosmetics.render.CosmeticFeatureRenderer(renderer));
    }

    @Inject(
            method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL")
    )
    private void recoin$applyCapeTextures(PlayerLikeEntity entity, PlayerEntityRenderState state,
                                          float tickDelta, CallbackInfo ci) {
        IPitBikeRiderState bikeState = (IPitBikeRiderState) state;
        if (entity.getVehicle() instanceof PitBikeEntity bike && !bike.model().car()) {
            bikeState.recoin$setBikePose(true, bike.getWheelieAngle(tickDelta) + bike.getTerrainPitch(tickDelta),
                    bike.getLeanAngle(tickDelta), bike.getSteeringAngle(tickDelta), bike.getSuspension(tickDelta));
            state.bodyYaw = bike.getLerpedYaw(tickDelta);
            state.relativeHeadYaw = MathHelper.clamp(MathHelper.wrapDegrees(entity.getLerpedYaw(tickDelta) - state.bodyYaw), -55.0F, 55.0F);
            state.isInSneakingPose = false;
            state.isSwimming = false;
            state.isGliding = false;
            state.limbSwingAmplitude = 0.0F;
        } else {
            bikeState.recoin$setBikePose(false, 0.0F, 0.0F, 0.0F, 0.0F);
        }
        Cosmetics cosmetics = Cosmetics.getInstance();
        boolean customModelEnabled = cosmetics != null && cosmetics.shouldApplyCustomModel(entity);
        ((ICustomPlayerModelState) state).recoin$setCustomModel(
                customModelEnabled,
                customModelEnabled ? cosmetics.getActiveCustomModel() : ""
        );
        if (entity == MinecraftClient.getInstance().player
                && Speed.getInstance() != null
                && Speed.getInstance().isFunTimeElytraMode()) {
            state.isGliding = false;
            state.glidingTicks = 0.0F;
            state.leaningPitch = 0.0F;
            state.isSwimming = false;
            state.isInSneakingPose = false;
            state.applyFlyingRotation = false;
            state.flyingRotation = 0.0F;
            if (state.equippedChestStack.isOf(Items.ELYTRA)) {
                state.equippedChestStack = ItemStack.EMPTY;
            }
        }

        IWaveyCapeState capeState = (IWaveyCapeState) state;
        if (!(entity instanceof AbstractClientPlayerEntity player) || !recoin$hasCustomCape(player)) {
            capeState.recoin$setCapeSimulation(null);
            return;
        }

        SkinTextures original = state.skinTextures;
        if (original != null) {
            state.skinTextures = new SkinTextures(
                    original.body(), RECOIN_CAPE, RECOIN_CAPE, original.model(), original.secure());
        }
        state.capeVisible = true;
        capeState.recoin$setCapeSimulation(WaveyCapeRenderer.update(player, tickDelta));
    }

    @Unique
    private static boolean recoin$hasCustomCape(AbstractClientPlayerEntity player) {
        MinecraftClient client = MinecraftClient.getInstance();
        return (client.player != null && player.getUuid().equals(client.player.getUuid()))
                || FriendUtils.isFriend(player);
    }

    @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V", at = @At("TAIL"))
    private void recoin$bikeRiderTransforms(PlayerEntityRenderState state, MatrixStack matrices, float bodyYaw, float scale, CallbackInfo ci) {
        IPitBikeRiderState bike = (IPitBikeRiderState) state;
        if (!bike.recoin$isBikeRider()) return;
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(bike.recoin$getBikePitch() * 0.65F));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-bike.recoin$getBikeLean() * 0.85F));
    }

}
