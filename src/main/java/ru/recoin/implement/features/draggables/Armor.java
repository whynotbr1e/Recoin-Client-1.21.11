package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.features.modules.render.Hud;

public class Armor extends AbstractDraggable {
    static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    static final float BLOCK = 21.0F;
    static final float CELL_HEIGHT = 18.0F;
    private static final float ITEM = 8.0F;
    private static final float GAP = 4.0F;
    private static final float PADDING = 6.0F;
    private static final int EMPTY_SLOT_COLOR = 0x967A8190;
    private static final Identifier EMPTY_HELMET = Identifier.ofVanilla("container/slot/helmet");
    private static final Identifier EMPTY_CHESTPLATE = Identifier.ofVanilla("container/slot/chestplate");
    private static final Identifier EMPTY_LEGGINGS = Identifier.ofVanilla("container/slot/leggings");
    private static final Identifier EMPTY_BOOTS = Identifier.ofVanilla("container/slot/boots");
    private static final int EMPTY_SPRITE_COLOR = 0x80FFFFFF;
    private static final Identifier EMPTY_SLOT = Identifier.of("recoin", "textures/gui/empty_slot.png");

    public Armor() {
        super("Armor", 12, 400, 108, 18, true, 0.78F);
    }

    @Override
    public boolean visible() {
        if (mc.player == null || Hud.getInstance().armorHudSeparateSlots.isValue()) return false;
        if (PlayerIntersectionUtil.isChat(mc.currentScreen)) return true;
        for (EquipmentSlot slot : SLOTS) {
            if (!mc.player.getEquippedStack(slot).isEmpty()) return true;
        }
        return false;
    }

    @Override
    public void drawDraggable(DrawContext context) {
        if (mc.player == null) return;
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        Hud hud = Hud.getInstance();
        boolean vertical = hud.armorHudOrientation.isSelected("Vertical");
        float x = getX();
        float y = getY();

        if (!hud.armorHudStyle.isSelected("Вид 1")) {
            float length = HudKit.hotbarLength(SLOTS.length);
            setWidth((int) (vertical ? 22.0F : length));
            setHeight((int) (vertical ? length : 22.0F));
            HudKit.hotbar(context, x, y, SLOTS.length, vertical);
            for (int i = 0; i < SLOTS.length; i++) {
                float offset = i * HudKit.HOTBAR_STEP;
                drawHotbarItem(context, SLOTS[i], x + 3.0F + (vertical ? 0.0F : offset), y + 3.0F + (vertical ? offset : 0.0F));
            }
            return;
        }

        float contentWidth = vertical ? BLOCK : SLOTS.length * BLOCK + (SLOTS.length - 1) * GAP;
        float contentHeight = vertical ? SLOTS.length * CELL_HEIGHT + (SLOTS.length - 1) * GAP : CELL_HEIGHT;
        float paddingY = vertical ? PADDING : 0.0F;
        setWidth((int) Math.ceil(contentWidth + PADDING * 2.0F));
        setHeight((int) Math.ceil(contentHeight + paddingY * 2.0F));
        HudKit.panel(matrix, x, y, getWidth(), getHeight(), 0);
        for (int i = 0; i < SLOTS.length; i++) {
            float cellX = x + PADDING + (vertical ? 0.0F : i * (BLOCK + GAP));
            float cellY = y + paddingY + (vertical ? i * (CELL_HEIGHT + GAP) : 0.0F);
            drawClientCell(context, matrix, SLOTS[i], cellX, cellY);
        }
    }

    static void drawHotbarItem(DrawContext context, EquipmentSlot slot, float x, float y) {
        ItemStack stack = mc.player.getEquippedStack(slot);
        if (stack.isEmpty()) {
            HudKit.sprite(context, emptySprite(slot), x, y, 16.0F, EMPTY_SPRITE_COLOR);
            return;
        }
        boolean showText = !Hud.getInstance().armorDurabilityMode.isSelected("None");
        Render2DUtil.defaultDrawStack(context, stack, x - 1.0F, y - 1.0F, false, showText, 1.0F);
    }

    static void drawClientCell(DrawContext context, MatrixStack matrix, EquipmentSlot slot, float x, float y) {
        ItemStack stack = mc.player.getEquippedStack(slot);
        if (stack.isEmpty()) {
            HudKit.icon(context, EMPTY_SLOT, x + (BLOCK - ITEM) * 0.5F, y + (CELL_HEIGHT - ITEM) * 0.5F, ITEM, EMPTY_SLOT_COLOR);
            return;
        }
        boolean showText = !Hud.getInstance().armorDurabilityMode.isSelected("None");
        FontRenderer font = HudKit.font(9);
        float percent = percent(stack);
        int color = percent < 0.25F ? HudKit.DANGER : HudKit.accent();
        String value = showText ? durability(stack, percent) : "";
        float content = ITEM + (showText ? 1.5F + HudKit.width(font, value) : 0.0F);
        float contentX = x + (BLOCK - content) * 0.5F;
        HudKit.item(context, stack, contentX, y + 3.5F, ITEM);
        if (showText) {
            HudStyle.text(matrix, font, value, contentX + ITEM + 1.5F, y + 3.0F, 9.0F, color);
        }
        HudKit.bar(matrix, x + (BLOCK - 15.0F) * 0.5F, y + 13.5F, 15.0F, 1.0F, percent, HudKit.TRACK, color);
    }

    private static Identifier emptySprite(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> EMPTY_HELMET;
            case CHEST -> EMPTY_CHESTPLATE;
            case LEGS -> EMPTY_LEGGINGS;
            default -> EMPTY_BOOTS;
        };
    }

    private static float percent(ItemStack stack) {
        if (!stack.isDamageable() || stack.getMaxDamage() <= 0) return 1.0F;
        return (stack.getMaxDamage() - stack.getDamage()) / (float) stack.getMaxDamage();
    }

    private static String durability(ItemStack stack, float percent) {
        if (Hud.getInstance().armorDurabilityMode.isSelected("Units")) {
            return stack.isDamageable() ? String.valueOf(stack.getMaxDamage() - stack.getDamage()) : "-";
        }
        return String.valueOf(Math.round(percent * 100.0F));
    }
}
