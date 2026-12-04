package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.modules.misc.ServerHelper;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.List;

public class ServerHelperBinds extends AbstractDraggable {
    private static final int MIN_WIDTH = 171;
    private static final float HEIGHT = 14.0F;
    private static final float ITEM = 8.0F;
    private static final float KEY_GAP = 1.5F;
    private static final float PAD = 3.5F;
    private static final float ICON = 7.0F;
    private static final float DIVIDER = 0.5F;
    private static final float DIVIDER_LENGTH = 6.0F;
    private static final float GAP = 2.5F;
    private static final float EDGE = 4.0F;
    private static final float COMPACT_ITEM = 5.0F;
    private static final float COMPACT_PAD = 2.0F;
    private static final float COMPACT_KEY_INSET = COMPACT_PAD + COMPACT_ITEM + 1.25F;

    private static final List<DisplayBind> COMPACT_PREVIEW = List.of(
            new DisplayBind(Items.ENDER_EYE.getDefaultStack(), "G", false),
            new DisplayBind(Items.FIRE_CHARGE.getDefaultStack(), "M5", false),
            new DisplayBind(Items.SNOWBALL.getDefaultStack(), "U", false),
            new DisplayBind(Items.SUGAR.getDefaultStack(), "H", false),
            new DisplayBind(Items.PHANTOM_MEMBRANE.getDefaultStack(), "V", false));

    private final List<ServerHelper.KeyBind> binds = new ArrayList<>();
    private final List<ItemStack> stacks = new ArrayList<>();

    public ServerHelperBinds() {
        super("ServerHelper Binds", 210, 10, MIN_WIDTH, (int) HEIGHT, true, 0.82F);
    }

    @Override
    public boolean visible() {
        return !binds.isEmpty() || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        binds.clear();
        stacks.clear();
        ServerHelper serverHelper = Instance.get(ServerHelper.class);
        if (serverHelper == null || !serverHelper.isState() || mc.player == null) {
            return;
        }

        for (ServerHelper.KeyBind bind : serverHelper.getKeyBindings()) {
            if (!bind.setting().isVisible() || bind.setting().getKey() <= 0) {
                continue;
            }

            net.minecraft.screen.slot.Slot slot = serverHelper.findSlot(bind);
            if (slot == null) {
                continue;
            }
            binds.add(bind);
            stacks.add(slot.getStack().copyWithCount(1));
        }
    }

    @Override
    public void drawDraggable(DrawContext context) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());

        List<DisplayBind> displayBinds = getDisplayBinds();
        if (NursultanHud.active()) {
            if (displayBinds.isEmpty()) {
                if (!PlayerIntersectionUtil.isChat(mc.currentScreen)) return;
                displayBinds = COMPACT_PREVIEW;
            }
            boolean separate = Hud.getInstance().nursultanBindsStyle.isSelected("Separate");
            drawCompactBinds(context, matrix, displayBinds, separate);
            return;
        }
        FontRenderer font = HudKit.font(11);
        if (displayBinds.isEmpty()) {
            displayBinds = preview();
        }

        boolean separate = Hud.getInstance().serverHelperBindsStyle.isSelected("Separate");
        float horizontal = separate ? separateRowWidth(font, displayBinds) : combinedRowWidth(font, displayBinds);
        int screen = window.getScaledWidth();
        boolean left = getX() <= EDGE;
        boolean right = !left && getX() + horizontal >= screen - EDGE;

        if (!left && !right) {
            setWidth((int) Math.ceil(horizontal));
            setHeight((int) HEIGHT);
            if (separate) drawSeparateRow(context, matrix, font, displayBinds);
            else drawCombinedRow(context, matrix, font, displayBinds);
            return;
        }

        float column = separate ? separateColumnWidth(font, displayBinds) : combinedColumnWidth(font, displayBinds);
        setWidth((int) Math.ceil(column));
        setHeight((int) Math.ceil(separate
                ? displayBinds.size() * (HEIGHT + GAP) - GAP
                : PAD + ICON + PAD + displayBinds.size() * (DIVIDER + HEIGHT)));
        if (right && !isDragging()) setX(screen - getWidth());
        if (separate) drawSeparateColumn(context, matrix, font, displayBinds, right);
        else drawCombinedColumn(context, matrix, font, displayBinds);
    }

    private void drawCompactBinds(DrawContext context, MatrixStack matrix, List<DisplayBind> displayBinds, boolean separate) {
        FontRenderer font = HudKit.font(8);
        float height = NursultanHud.CHIP_HEIGHT;
        float gap = separate ? 0.75F : 0.0F;
        float width = gap * (displayBinds.size() - 1);
        for (DisplayBind bind : displayBinds) width += compactBindWidth(font, bind);
        setWidth((int) Math.ceil(width));
        setHeight((int) Math.ceil(height));

        float left = getX();
        float top = getY();
        if (!separate) NursultanHud.panel(matrix, left, top, width, height, 1.65F);
        for (int i = 0; i < displayBinds.size(); i++) {
            DisplayBind bind = displayBinds.get(i);
            float bindWidth = compactBindWidth(font, bind);
            if (separate) NursultanHud.panel(matrix, left, top, bindWidth, height, 1.65F);
            else if (i > 0) NursultanHud.divider(matrix, left, top, height, 0x20FFFFFF);
            left += bindWidth + gap;
        }

        HudKit.flush(context);
        left = getX();
        for (DisplayBind bind : displayBinds) {
            HudKit.item(context, bind.stack(), left + COMPACT_PAD, top + (height - COMPACT_ITEM) * 0.5F, COMPACT_ITEM);
            HudStyle.text(matrix, font, bind.key(), left + COMPACT_KEY_INSET, top, height,
                    bind.cooldown() ? HudKit.MUTED_SOFT : NursultanHud.TEXT);
            left += compactBindWidth(font, bind) + gap;
        }
    }

    private static float compactBindWidth(FontRenderer font, DisplayBind bind) {
        return COMPACT_KEY_INSET + HudKit.width(font, bind.key()) + COMPACT_PAD;
    }

    private void drawCombinedRow(DrawContext context, MatrixStack matrix, FontRenderer font, List<DisplayBind> displayBinds) {
        float x = getX();
        float y = getY();
        panel(matrix, x, y, getWidth(), HEIGHT);
        HudKit.iconCenter(context, HudKit.BINDS, x + PAD + ICON * 0.5F, y + HEIGHT * 0.5F, ICON, HudKit.accent());
        float cx = x + PAD + ICON + PAD;
        boolean first = true;
        for (DisplayBind bind : displayBinds) {
            divider(matrix, cx, y + (HEIGHT - DIVIDER_LENGTH) * 0.5F, DIVIDER, DIVIDER_LENGTH, first);
            first = false;
            cx += DIVIDER + PAD;
            drawContent(context, matrix, font, bind, cx, y, HEIGHT);
            cx += contentWidth(font, bind) + PAD;
        }
    }

    private void drawCombinedColumn(DrawContext context, MatrixStack matrix, FontRenderer font, List<DisplayBind> displayBinds) {
        float x = getX();
        float y = getY();
        float width = getWidth();
        panel(matrix, x, y, width, getHeight());
        HudKit.iconCenter(context, HudKit.BINDS, x + PAD + ICON * 0.5F, y + PAD + ICON * 0.5F, ICON, HudKit.accent());
        float top = y + PAD + ICON + PAD;
        boolean first = true;
        for (DisplayBind bind : displayBinds) {
            divider(matrix, x + PAD, top, width - PAD * 2.0F, DIVIDER, first);
            first = false;
            top += DIVIDER;
            drawContent(context, matrix, font, bind, x + PAD, top, HEIGHT);
            top += HEIGHT;
        }
    }

    private void drawSeparateRow(DrawContext context, MatrixStack matrix, FontRenderer font, List<DisplayBind> displayBinds) {
        float cx = getX();
        float y = getY();
        for (DisplayBind bind : displayBinds) {
            float pill = separateWidth(font, bind);
            panel(matrix, cx, y, pill, HEIGHT);
            drawContent(context, matrix, font, bind, cx + PAD, y, HEIGHT);
            cx += pill + GAP;
        }
    }

    private void drawSeparateColumn(DrawContext context, MatrixStack matrix, FontRenderer font, List<DisplayBind> displayBinds,
                                    boolean right) {
        float y = getY();
        float edge = right ? getX() + getWidth() : getX();
        for (DisplayBind bind : displayBinds) {
            float pill = separateWidth(font, bind);
            float px = right ? edge - pill : edge;
            panel(matrix, px, y, pill, HEIGHT);
            drawContent(context, matrix, font, bind, px + PAD, y, HEIGHT);
            y += HEIGHT + GAP;
        }
    }

    private static void panel(MatrixStack matrix, float x, float y, float width, float height) {
        HudKit.panel(matrix, x, y, width, height, 4.0F, 0, 0.0F);
    }

    private static void divider(MatrixStack matrix, float x, float y, float width, float height, boolean first) {
        float scale = (float) mc.getWindow().getScaleFactor();
        float pixel = 1.0F / scale;
        float snappedX = Math.round(x * scale) / scale;
        float snappedY = Math.round(y * scale) / scale;
        float snappedWidth = Math.max(pixel, Math.round(width * scale) / scale);
        float snappedHeight = Math.max(pixel, Math.round(height * scale) / scale);
        HudKit.rect(matrix, snappedX, snappedY, snappedWidth, snappedHeight, 0.0F, first ? 0x21FFFFFF : 0x12FFFFFF);
    }

    private static void drawContent(DrawContext context, MatrixStack matrix, FontRenderer font, DisplayBind bind,
                                    float x, float top, float height) {
        HudKit.flush(context);
        float scale = (float) mc.getWindow().getScaleFactor();
        float itemX = Math.round(x * scale) / scale;
        float itemY = Math.round((top + (height - ITEM) * 0.5F) * scale) / scale;
        HudKit.item(context, bind.stack(), itemX, itemY, ITEM);
        HudKit.flush(context);
        HudStyle.text(matrix, font, bind.key(), x + ITEM + KEY_GAP, top, height,
                bind.cooldown() ? HudKit.MUTED_SOFT : HudKit.TEXT_SOFT);
    }

    private static float contentWidth(FontRenderer font, DisplayBind bind) {
        return ITEM + KEY_GAP + HudKit.width(font, bind.key());
    }

    private static float separateWidth(FontRenderer font, DisplayBind bind) {
        return PAD + contentWidth(font, bind) + PAD;
    }

    private static float combinedRowWidth(FontRenderer font, List<DisplayBind> displayBinds) {
        float width = PAD + ICON + PAD;
        for (DisplayBind bind : displayBinds) width += DIVIDER + PAD + contentWidth(font, bind) + PAD;
        return width;
    }

    private static float combinedColumnWidth(FontRenderer font, List<DisplayBind> displayBinds) {
        float content = ICON;
        for (DisplayBind bind : displayBinds) content = Math.max(content, contentWidth(font, bind));
        return PAD + content + PAD;
    }

    private static float separateRowWidth(FontRenderer font, List<DisplayBind> displayBinds) {
        float width = -GAP;
        for (DisplayBind bind : displayBinds) width += separateWidth(font, bind) + GAP;
        return Math.max(1.0F, width);
    }

    private static float separateColumnWidth(FontRenderer font, List<DisplayBind> displayBinds) {
        float width = 1.0F;
        for (DisplayBind bind : displayBinds) width = Math.max(width, separateWidth(font, bind));
        return width;
    }

    protected List<DisplayBind> getDisplayBinds() {
        if (!binds.isEmpty()) {
            List<DisplayBind> result = new ArrayList<>(binds.size());
            for (int i = 0; i < binds.size(); i++) {
                ServerHelper.KeyBind bind = binds.get(i);
                result.add(new DisplayBind(stacks.get(i), getBindOrCooldown(i, bind), isCooldown(i)));
            }
            return result;
        }
        return List.of();
    }

    private String getBindOrCooldown(int index, ServerHelper.KeyBind bind) {
        if (mc.player == null) return StringUtil.getBindName(bind.setting().getKey());
        ItemStack stack = stacks.get(index);
        ItemCooldownManager manager = mc.player.getItemCooldownManager();
        if (manager.isCoolingDown(stack)) {
            ItemCooldownManager.Entry entry = manager.entries.get(manager.getGroup(stack));
            if (entry != null) {
                int ticks = Math.max(1, entry.endTick() - manager.tick);
                return Math.max(1, (int) Math.ceil(ticks / 20.0D)) + "с";
            }
            return "1с";
        }
        return StringUtil.getBindName(bind.setting().getKey());
    }

    private boolean isCooldown(int index) {
        if (mc.player == null) return false;
        return mc.player.getItemCooldownManager().isCoolingDown(stacks.get(index));
    }

    private List<DisplayBind> previewBinds;

    protected List<DisplayBind> preview() {
        if (previewBinds == null) {
            previewBinds = List.of(
                    new DisplayBind(net.minecraft.item.Items.SNOWBALL.getDefaultStack(), "Y", false),
                    new DisplayBind(net.minecraft.item.Items.COOKED_BEEF.getDefaultStack(), "X", false),
                    new DisplayBind(net.minecraft.item.Items.ROTTEN_FLESH.getDefaultStack(), "J", false),
                    new DisplayBind(net.minecraft.item.Items.SUGAR.getDefaultStack(), "Z", false),
                    new DisplayBind(net.minecraft.item.Items.ENDER_PEARL.getDefaultStack(), "H", false),
                    new DisplayBind(net.minecraft.item.Items.GOLDEN_APPLE.getDefaultStack(), "G", false));
        }
        return previewBinds;
    }

    protected record DisplayBind(ItemStack stack, String key, boolean cooldown) {}
}
