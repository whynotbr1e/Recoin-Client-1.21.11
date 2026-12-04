package ru.recoin.implement.screens.autobuy;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import ru.recoin.implement.features.modules.player.AutoBuy;

import java.util.List;


public final class AuctionControlOverlay {
    private static final Identifier CONTAINER = Identifier.ofVanilla("textures/gui/container/generic_54.png");
    private static final int COLUMNS = 9;
    private static final int ROWS = 9;

    private AuctionControlOverlay() {
    }

    public static void renderHistory(DrawContext context, AutoBuy autoBuy, int containerX, int containerY) {
        MinecraftClient client = MinecraftClient.getInstance();
        int panelWidth = 16 + COLUMNS * 18;
        int panelHeight = 26 + ROWS * 18;
        int x = Math.max(4, containerX - panelWidth - 4);
        int y = containerY;
        context.fill(x, y, x + panelWidth, y + panelHeight, 0xFF373737);
        context.fill(x + 2, y + 2, x + panelWidth - 2, y + panelHeight - 2, 0xFFFFFFFF);
        context.fill(x + 4, y + 4, x + panelWidth - 4, y + panelHeight - 4, 0xFFC6C6C6);
        context.drawText(client.textRenderer, Text.literal("История покупок"), x + 8, y + 7, 0xFF404040, false);

        for (int slot = 0; slot < COLUMNS * ROWS; slot++) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, CONTAINER,
                    x + 8 + slot % COLUMNS * 18, y + 20 + slot / COLUMNS * 18,
                    7.0F, 17.0F, 18, 18, 256, 256);
        }

        List<AutoBuy.Purchase> history = autoBuy.purchaseHistory();
        for (int i = 0; i < Math.min(COLUMNS * ROWS, history.size()); i++) {
            AutoBuy.Purchase purchase = history.get(i);
            int itemX = x + 9 + i % COLUMNS * 18;
            int itemY = y + 21 + i / COLUMNS * 18;
            context.drawItem(purchase.stack(), itemX, itemY);
            int mouseX = (int) client.mouse.getScaledX(client.getWindow());
            int mouseY = (int) client.mouse.getScaledY(client.getWindow());
            if (mouseX >= itemX && mouseX < itemX + 16 && mouseY >= itemY && mouseY < itemY + 16) {
                context.drawTooltip(client.textRenderer,
                        purchase.stack().getTooltip(Item.TooltipContext.DEFAULT, client.player, TooltipType.BASIC),
                        mouseX, mouseY);
            }
        }
    }
}
