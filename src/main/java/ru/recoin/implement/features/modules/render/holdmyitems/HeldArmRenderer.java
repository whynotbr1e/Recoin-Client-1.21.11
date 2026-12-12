package ru.recoin.implement.features.modules.render.holdmyitems;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.RotationAxis;

/** First-person grip in the animated item's local space, before its model transform. */
public final class HeldArmRenderer {
    private HeldArmRenderer() {}

    public static void render(AbstractClientPlayerEntity player, Hand hand, ItemStack stack,
                              MatrixStack matrices, OrderedRenderCommandQueue queue, int light) {
        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == Arm.RIGHT;
        int side = right ? 1 : -1;
        var renderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        var model = renderer.getModel();
        var origin = (right ? model.rightArm : model.leftArm).getDefaultTransform();
        var skin = player.getSkin();
        boolean slim = skin.model() == PlayerSkinType.SLIM;
        boolean sleeve = player.isModelPartVisible(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE);

        // Leave room for the wrist below the item. Keep the same offset on both draw calls.
        matrices.translate(-side * .115F, .125F, -.16F);
        matrices.push();
        try {
            moveToGrip(matrices, stack, side);
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 + side * 23));
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(65));
            // Align the centre of the fist, compensating for vanilla renderArm's roll and shoulder pivot.
            matrices.translate(side * (slim ? .5F : 1F) / 16F, -8F / 16F, 0);
            matrices.multiply(RotationAxis.POSITIVE_Z.rotation(-side * .1F));
            matrices.translate(-origin.x() / 16F, -origin.y() / 16F, -origin.z() / 16F);
            if (right) renderer.renderRightArm(matrices, queue, light, skin.body().texturePath(), sleeve);
            else renderer.renderLeftArm(matrices, queue, light, skin.body().texturePath(), sleeve);
        } finally {
            matrices.pop();
        }
    }

    private static void moveToGrip(MatrixStack matrices, ItemStack stack, int side) {
        UseAction action = stack.getUseAction();
        if (stack.isIn(ItemTags.SWORDS) || stack.isIn(ItemTags.AXES) || stack.isIn(ItemTags.PICKAXES)
                || stack.isIn(ItemTags.SHOVELS) || stack.isIn(ItemTags.HOES) || stack.isOf(Items.MACE)
                || stack.isOf(Items.FISHING_ROD)) {
            matrices.translate(.07F * side, -.065F, -.025F);
        } else if (action == UseAction.BOW) {
            matrices.translate(.07F * side, .18F, .07F);
        } else if (action == UseAction.CROSSBOW) {
            matrices.translate(.05F * side, .085F, .14F);
        } else if (action == UseAction.BLOCK) {
            matrices.translate(-.055F * side, .015F, .08F);
        } else if (action == UseAction.TRIDENT || action == UseAction.SPEAR) {
            matrices.translate(.04F * side, .025F, .015F);
        } else if (stack.getItem() instanceof BlockItem) {
            matrices.translate(.025F * side, -.115F, .075F);
        } else {
            matrices.translate(.07F * side, .035F, .13F);
        }
    }
}
