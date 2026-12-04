package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.HeldItemContext;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.accessor.IUserCosmeticItemState;
import ru.recoin.implement.features.modules.render.CustomMace;
import ru.recoin.implement.features.modules.render.CustomSwords;
import ru.recoin.implement.features.modules.render.cosmetics.Cosmetics;
import ru.recoin.implement.features.modules.render.cosmetics.CosmeticWeaponModels;
import ru.recoin.implement.features.modules.render.cosmetics.custom.UserCosmetic;

@Mixin(ItemModelManager.class)
public abstract class ItemModelResolverMixin {
    @ModifyVariable(
        method = "update(Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/world/World;Lnet/minecraft/util/HeldItemContext;I)V",
        at = @At("HEAD"),
        argsOnly = true,
        ordinal = 0,
        require = 1
    )
    private ItemStack recoin_replaceWeaponModel(
        ItemStack stack,
        ItemRenderState renderState,
        ItemStack originalStack,
        ItemDisplayContext displayContext,
        World world,
        HeldItemContext itemOwner,
        int seed
    ) {
        if (stack == null || stack.isEmpty()) {
            return stack;
        }
        boolean isMace = stack.isOf(Items.MACE);
        boolean isCrossbow = !isMace && stack.isOf(Items.CROSSBOW);
        boolean isTotem = !isMace && !isCrossbow && stack.isOf(Items.TOTEM_OF_UNDYING);
        boolean isSword = !isMace && !isCrossbow && !isTotem && isSword(stack);
        if (!isMace && !isSword && !isCrossbow && !isTotem) {
            return stack;
        }
        if (CosmeticWeaponModels.isCosmeticModel(stack)) {
            return stack;
        }

        boolean isSelf = itemOwner == null || itemOwner.getEntity() == null || itemOwner.getEntity() == MinecraftClient.getInstance().player;

        Cosmetics cosmetics = Cosmetics.getInstance();
        if (isTotem) {
            if (cosmetics != null && cosmetics.isState() && cosmetics.getTotemsEnabled().isValue()
                    && (!cosmetics.getTotemsSelfOnly().isValue() || isSelf)) {
                return CosmeticWeaponModels.applyTotem(stack, cosmetics.getTotemModel().getSelected());
            }
            return stack;
        }
        if (cosmetics != null && cosmetics.isState()) {
            if (isCrossbow && cosmetics.getCrossbowsEnabled().isValue()) {
                if (!cosmetics.getCrossbowsSelfOnly().isValue() || isSelf) {
                    return CosmeticWeaponModels.applyCrossbow(stack, cosmetics.getCrossbowModel().getSelected());
                }
            }
            if (isSword && cosmetics.getSwordsEnabled().isValue()) {
                if (!cosmetics.getSwordsSelfOnly().isValue() || isSelf) {
                    return CosmeticWeaponModels.apply(stack, cosmetics.getActualSword(), false);
                }
            }
            if (isMace && cosmetics.getMacesEnabled().isValue()) {
                if (!cosmetics.getMacesSelfOnly().isValue() || isSelf) {
                    return CosmeticWeaponModels.apply(stack, cosmetics.getActualMace(), true);
                }
            }
        }

        if (isCrossbow) return stack;

        CustomSwords swords = CustomSwords.getInstance();
        if (isSword && swords != null && swords.isState()) {
            if (!swords.isSelfOnly() || isSelf) {
                return CosmeticWeaponModels.apply(stack, swords.getSelectedWeapon(), false);
            }
        }
        CustomMace mace = CustomMace.getInstance();
        if (isMace && mace != null && mace.isState()) {
            if (!mace.isSelfOnly() || isSelf) {
                return CosmeticWeaponModels.apply(stack, mace.getSelectedWeapon(), true);
            }
        }
        return stack;
    }

    @Inject(
        method = "update(Lnet/minecraft/client/render/item/ItemRenderState;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/world/World;Lnet/minecraft/util/HeldItemContext;I)V",
        at = @At("TAIL"),
        require = 0
    )
    private void recoin_attachUserCosmetic(
        ItemRenderState renderState,
        ItemStack stack,
        ItemDisplayContext displayContext,
        World world,
        HeldItemContext itemOwner,
        int seed,
        CallbackInfo ci
    ) {
        UserCosmetic cosmetic = Cosmetics.resolveUserItem(stack, itemOwner == null ? null : itemOwner.getEntity());
        ((IUserCosmeticItemState) renderState).recoin$setUserCosmetic(cosmetic);
        if (cosmetic != null) renderState.addModelKey(cosmetic);
        else if (displayContext == ItemDisplayContext.GUI && CosmeticWeaponModels.isCosmeticModel(stack)) {
            ((IUserCosmeticItemState) renderState).recoin$fitToSlot();
        }
    }

    private static boolean isSword(ItemStack stack) {
        return stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS);
    }
}
