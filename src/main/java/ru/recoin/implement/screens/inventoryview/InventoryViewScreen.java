package ru.recoin.implement.screens.inventoryview;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.implement.screens.menu.MenuKit;

import java.util.ArrayList;
import java.util.List;

public final class InventoryViewScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };
    private static final String[] SLOT_NAMES_RU = {"Шлем", "Нагрудник", "Поножи", "Ботинки", "Правая рука", "Левая рука"};
    private static final String[] SLOT_NAMES_EN = {"Helmet", "Chestplate", "Leggings", "Boots", "Main hand", "Offhand"};
    private static final int WIDTH = 320;
    private static final int ROW = 26;
    private static final int HEADER = 30;
    private static final int MODEL_W = 84;
    private static final int PAD = 10;
    private static final int BACKGROUND = 0xE60E1114;
    private static final int BORDER = 0x30FFFFFF;
    private static final int MUTED = 0xFF9096A2;
    private static final int ENCHANT = 0xFFB59CFF;

    private final String targetName;
    private final ItemStack[] snapshot = new ItemStack[SLOTS.length];
    private PlayerEntity target;

    public InventoryViewScreen(PlayerEntity target) {
        super(Text.literal(MenuKit.tr("Инвентарь ", "Inventory ") + target.getName().getString()));
        this.target = target;
        this.targetName = target.getName().getString();
        for (int i = 0; i < snapshot.length; i++) snapshot[i] = ItemStack.EMPTY;
        refresh();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void refresh() {
        if (client != null && client.world != null && target != null
                && (target.isRemoved() || client.world.getEntityById(target.getId()) != target)) {
            target = client.world.getPlayers().stream()
                    .filter(player -> player.getName().getString().equalsIgnoreCase(targetName))
                    .findFirst().orElse(null);
        }
        if (target == null) return;
        for (int i = 0; i < SLOTS.length; i++) snapshot[i] = target.getEquippedStack(SLOTS[i]).copy();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        refresh();
        TextRenderer font = textRenderer;
        int height = HEADER + SLOTS.length * ROW + PAD;
        int left = (width - WIDTH) / 2;
        int top = (this.height - height) / 2;

        context.fill(left, top, left + WIDTH, top + height, BACKGROUND);
        context.drawStrokedRectangle(left, top, WIDTH, height, BORDER);

        Text title = Text.literal(targetName).formatted(Formatting.WHITE);
        context.drawTextWithShadow(font, title, left + PAD, top + 10, 0xFFFFFFFF);
        String status = target == null ? MenuKit.tr("вне зоны видимости", "out of range") : healthText(target);
        context.drawTextWithShadow(font, status, left + WIDTH - PAD - font.getWidth(status), top + 10,
                target == null ? 0xFFFF6B80 : MUTED);
        context.fill(left + PAD, top + HEADER - 6, left + WIDTH - PAD, top + HEADER - 5, BORDER);

        int modelLeft = left + PAD;
        int modelTop = top + HEADER;
        int modelBottom = top + height - PAD;
        context.fill(modelLeft, modelTop, modelLeft + MODEL_W, modelBottom, 0x14FFFFFF);
        if (target != null) {
            InventoryScreen.drawEntity(context, modelLeft, modelTop, modelLeft + MODEL_W, modelBottom,
                    (int) ((modelBottom - modelTop) * 0.36F), 0.0625F, mouseX, mouseY, target);
        }

        int rowsLeft = modelLeft + MODEL_W + 8;
        int rowsRight = left + WIDTH - PAD;
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < SLOTS.length; i++) {
            int rowTop = top + HEADER + i * ROW;
            ItemStack stack = snapshot[i];
            int slotX = rowsLeft;
            int slotY = rowTop + (ROW - 2 - 18) / 2;
            context.fill(slotX, slotY, slotX + 18, slotY + 18, 0x1AFFFFFF);
            context.drawStrokedRectangle(slotX, slotY, 18, 18, BORDER);
            int textX = slotX + 24;
            int maxText = rowsRight - textX;
            if (stack.isEmpty()) {
                context.drawTextWithShadow(font, MenuKit.tr(SLOT_NAMES_RU[i], SLOT_NAMES_EN[i]) + MenuKit.tr(": пусто", ": empty"), textX, rowTop + 8, MUTED);
                continue;
            }
            context.drawItem(stack, slotX + 1, slotY + 1);
            context.drawStackOverlay(font, stack, slotX + 1, slotY + 1);
            if (mouseX >= slotX && mouseX < slotX + 18 && mouseY >= slotY && mouseY < slotY + 18) hovered = stack;

            String durability = durabilityText(stack);
            int nameWidth = maxText - (durability.isEmpty() ? 0 : font.getWidth(durability) + 6);
            Text name = stack.getName().copy().formatted(stack.getRarity().getFormatting());
            context.drawTextWithShadow(font, font.wrapLines(name, Math.max(10, nameWidth)).get(0), textX, rowTop + 2, 0xFFFFFFFF);
            if (!durability.isEmpty()) {
                context.drawTextWithShadow(font, durability, rowsRight - font.getWidth(durability), rowTop + 2,
                        durabilityColor(stack));
            }

            String enchants = enchantText(stack);
            var matrices = context.getMatrices();
            matrices.pushMatrix();
            matrices.translate(textX, rowTop + 13);
            matrices.scale(0.8F, 0.8F);
            String shown = enchants.isEmpty() ? MenuKit.tr("без чар", "no enchants") : font.trimToWidth(enchants, (int) (maxText / 0.8F));
            if (!enchants.isEmpty() && shown.length() < enchants.length()) {
                shown = font.trimToWidth(enchants, (int) (maxText / 0.8F) - font.getWidth("...")) + "...";
            }
            context.drawTextWithShadow(font, shown, 0, 0, enchants.isEmpty() ? MUTED : ENCHANT);
            matrices.popMatrix();
        }
        if (!hovered.isEmpty()) context.drawItemTooltip(font, hovered, mouseX, mouseY);
    }

    private static String healthText(PlayerEntity player) {
        float hp = player.getHealth() + player.getAbsorptionAmount();
        return String.format(java.util.Locale.ROOT, "%.1f HP", hp);
    }

    private static String durabilityText(ItemStack stack) {
        if (!stack.isDamageable() || stack.getMaxDamage() <= 0) return "";
        return (stack.getMaxDamage() - stack.getDamage()) + "/" + stack.getMaxDamage();
    }

    private static int durabilityColor(ItemStack stack) {
        float percent = (stack.getMaxDamage() - stack.getDamage()) / (float) stack.getMaxDamage();
        if (percent < 0.25F) return 0xFFFF6B80;
        if (percent < 0.5F) return 0xFFFFC23D;
        return 0xFF6BE38A;
    }

    private static String enchantText(ItemStack stack) {
        List<String> parts = new ArrayList<>();
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> entry : EnchantmentHelper.getEnchantments(stack).getEnchantmentEntries()) {
            parts.add(Enchantment.getName(entry.getKey(), entry.getIntValue()).getString());
        }
        return String.join(", ", parts);
    }
}
