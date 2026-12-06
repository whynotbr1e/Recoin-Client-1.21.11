package celestial.mixin;

import celestial.CelestialClient;
import celestial.modules.render.RenderModules;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.collection.DefaultedList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
    @Shadow
    protected Slot focusedSlot;

    @Inject(method = "drawMouseoverTooltip", at = @At("TAIL"))
    private void celestial$shulkerPreview(MatrixStack matrices, int x, int y, CallbackInfo ci) {
        if (CelestialClient.INSTANCE == null || focusedSlot == null || !focusedSlot.hasStack()) return;
        RenderModules.ShulkerPreview sp = CelestialClient.INSTANCE.moduleManager.get(RenderModules.ShulkerPreview.class);
        if (sp == null || !sp.isEnabled()) return;

        ItemStack stack = focusedSlot.getStack();
        if (!(stack.getItem() instanceof BlockItem) || !(((BlockItem) stack.getItem()).getBlock() instanceof ShulkerBoxBlock)) {
            return;
        }
        NbtCompound blockTag = stack.getSubTag("BlockEntityTag");
        if (blockTag == null || !blockTag.contains("Items", 9)) return;

        DefaultedList<ItemStack> items = DefaultedList.ofSize(27, ItemStack.EMPTY);
        Inventories.readNbt(blockTag, items);

        MinecraftClient mc = MinecraftClient.getInstance();
        int px = x + 12;
        int py = y - 64;
        if (py < 4) py = y + 18;
        int w = 9 * 18 + 8;
        int h = 3 * 18 + 20;

        celestial.render.Render2D.glowRect(matrices, px, py, w, h, 5f, 4f,
                CelestialClient.INSTANCE.themeManager.primary(),
                CelestialClient.INSTANCE.themeManager.secondary());
        celestial.render.Render2D.roundedRect(matrices, px, py, w, h, 5f, 0xEE14121C);
        celestial.render.FontManager.bold8().drawShadow(matrices, stack.getName().getString(), px + 5, py + 4, 0xFFFFFFFF);

        for (int i = 0; i < 27; i++) {
            ItemStack st = items.get(i);
            if (st.isEmpty()) continue;
            int sx = px + 4 + (i % 9) * 18;
            int sy = py + 16 + (i / 9) * 18;
            mc.getItemRenderer().renderInGuiWithOverrides(st, sx, sy);
            mc.getItemRenderer().renderGuiItemOverlay(mc.textRenderer, st, sx, sy);
        }
    }
}
