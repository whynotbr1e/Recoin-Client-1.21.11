package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.glfw.GLFW;

import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.combat.Aura;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HotKeys extends AbstractDraggable {
    private static final float MIN_WIDTH = 83.5F;
    private static final float ROW_STEP = 9.25F;
    private static final float MIN_CHIP = 7.5F;
    private static final float COMPACT_PADDING = 2.0F;
    private static final float COMPACT_COLUMN_GAP = 2.0F;
    protected final List<Module> keysList = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private final Map<String, String> compactNames = new HashMap<>();
    private final Map<Module, BoundRow> compactActive = new LinkedHashMap<>();
    private final NursultanHud.Rows compactLayout = new NursultanHud.Rows();
    private final BoundRow freezePositionRow = new BoundRow();

    private static final class BoundRow {
        private String key;
        private final Animation animation = NursultanHud.rowAnimation();
    }

    private static String compactName(String name) {
        return name.replaceAll("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])", " ");
    }

    public HotKeys() {
        super("Hot Keys", 300, 10, 84, 54, true);
        freezePositionRow.animation.setDirection(Direction.BACKWARDS);
        freezePositionRow.animation.complete();
    }

    @Override
    public boolean visible() {
        return (NursultanHud.active() ? !compactActive.isEmpty() : !keysList.isEmpty())
                || isFreezePositionRowVisible() || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void tick() {
        keysList.clear();
        boolean classic = NursultanHud.active();
        if (!classic) compactActive.clear();
        for (Module module : Main.getInstance().getModuleProvider().getModules()) {
            if (classic) {
                boolean enabled = module.isState() && module.getKey() > 0;
                BoundRow row = enabled ? compactActive.computeIfAbsent(module, ignored -> new BoundRow())
                        : compactActive.get(module);
                if (row != null) {
                    if (enabled) row.key = StringUtil.getBindName(module.getKey());
                    row.animation.setDirection(enabled ? Direction.FORWARDS : Direction.BACKWARDS);
                }
                continue;
            }
            if (module.getKey() != -1 && module.getAnimation().getOutput().floatValue() != 0) {
                keysList.add(module);
            }
        }
        compactActive.values().removeIf(row -> row.animation.isFinished(Direction.BACKWARDS));
        updateFreezePositionRow();
    }

    private void updateFreezePositionRow() {
        Aura aura = Aura.getInstance();
        int key = aura == null ? GLFW.GLFW_KEY_UNKNOWN : aura.getFreezePositionBind().getKey();
        boolean enabled = key >= 0 && aura.isState() && aura.getFreezePosition().isValue();
        if (enabled) freezePositionRow.key = StringUtil.getBindName(key);
        freezePositionRow.animation.setDirection(enabled ? Direction.FORWARDS : Direction.BACKWARDS);
    }

    private boolean isFreezePositionRowVisible() {
        return !freezePositionRow.animation.isFinished(Direction.BACKWARDS);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        boolean classic = NursultanHud.active();
        rows.clear();
        if (classic) {
            compactActive.forEach((module, row) -> rows.add(new Row(
                    compactNames.computeIfAbsent(module.getName(), HotKeys::compactName), row.key, module.getCategory(),
                    row.animation.getOutput().floatValue())));
        } else {
            for (Module module : keysList) {
                rows.add(new Row(module.getName(), StringUtil.getBindName(module.getKey()), module.getCategory(),
                        HudStyle.clamp01(module.getAnimation().getOutput().floatValue())));
            }
        }
        if (isFreezePositionRowVisible()) {
            rows.add(new Row("Заморозка позиции", freezePositionRow.key, ModuleCategory.COMBAT,
                    freezePositionRow.animation.getOutput().floatValue()));
        }
        if (classic) {
            drawCompactRows(context, matrix);
            return;
        }
        if (rows.isEmpty()) {
            if (!PlayerIntersectionUtil.isChat(mc.currentScreen)) return;
            rows.addAll(PREVIEW);
        }
        drawList(context, matrix);
    }

    private void drawCompactRows(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(6);
        float nameWidth = 0.0F;
        float keyWidth = 4.5F;
        for (Row row : rows) {
            nameWidth = Math.max(nameWidth, HudKit.width(font, row.name));
            keyWidth = Math.max(keyWidth, HudKit.width(font, row.bind));
        }
        float keyColumn = keyWidth + 2.0F * COMPACT_PADDING;
        float width = nameWidth + COMPACT_PADDING + COMPACT_COLUMN_GAP + keyColumn;
        setWidth((int) Math.ceil(Math.max(32.0F, width)));
        compactLayout.update(rows.size(), index -> rows.get(index).alpha);
        setHeight((int) Math.ceil(compactLayout.height()));
        float x = getX();
        float y = getY();
        NursultanHud.rowsHeader(context, matrix, x, y, getWidth(), HudKit.KEYBOARD, "Hotkeys",
                rows.size(), compactLayout::alpha);
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            float alpha = compactLayout.alpha(i);
            if (alpha <= 0.0F) continue;
            float rowTop = y + compactLayout.top(i);
            float top = rowTop - (1.0F - alpha) * NursultanHud.ROW_HEIGHT * 0.5F;
            HudStyle.withAlpha(alpha, () -> {
                float divider = x + getWidth() - keyColumn;
                HudStyle.text(matrix, font, row.name, x + COMPACT_PADDING, top,
                        NursultanHud.ROW_HEIGHT, NursultanHud.TEXT);
                NursultanHud.divider(matrix, divider, rowTop,
                        NursultanHud.ROW_HEIGHT * alpha, 0x32FFFFFF);
                float keyX = divider + (keyColumn - HudKit.width(font, row.bind)) * 0.5F;
                HudStyle.text(matrix, font, row.bind, keyX, top, NursultanHud.ROW_HEIGHT, NursultanHud.TEXT);
            });
        }
    }

    private void drawList(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(11);
        float width = MIN_WIDTH;
        float count = 0.0F;
        for (Row row : rows) {
            width = Math.max(width, 14.0F + HudKit.width(font, row.name) + 4.0F + chipWidth(font, row.bind) + 6.0F);
            count += row.alpha;
        }
        float height = 26.25F + Math.max(0.0F, Math.max(1.0F, count) - 1.0F) * ROW_STEP;
        setWidth((int) Math.ceil(width));
        setHeight((int) Math.ceil(height));

        float x = getX();
        float y = getY();
        HudKit.panel(matrix, x, y, getWidth(), getHeight());
        HudKit.text(matrix, HudKit.font(12), 12, "Hotkeys", x + 6.0F, y + 3.5F, HudKit.TEXT);
        HudKit.iconCenter(context, HudKit.KEYBOARD, x + getWidth() - 6.0F - MIN_CHIP * 0.5F, HudKit.headerCenter(y), HudKit.HEADER_ICON, HudKit.accent());

        float top = y + 15.5F;
        float right = x + getWidth() - 6.0F;
        for (Row row : rows) {
            float rowTop = top;
            HudStyle.withAlpha(row.alpha, () -> {
                HudKit.iconCenter(context, HudKit.AXE, x + 8.25F, rowTop + HudKit.lineHeight(11) * 0.5F, 4.5F, HudKit.accent());
                HudKit.text(matrix, font, 11, row.name, x + 14.0F, rowTop, HudKit.TEXT);
                float chip = chipWidth(font, row.bind);
                HudKit.chip(matrix, right - chip, rowTop - 0.5F, chip, 7.5F, 2.5F, HudKit.CHIP, HudKit.CHIP, 0.25F);
                HudKit.textCenter(matrix, font, 11, row.bind, right - chip * 0.5F, rowTop, HudKit.accent());
            });
            top += row.alpha * ROW_STEP;
        }
    }

    private static float chipWidth(FontRenderer font, String bind) {
        return Math.max(MIN_CHIP, HudKit.width(font, bind) + 4.0F);
    }

    private static String categoryIcon(ModuleCategory category) {
        return switch (category) {
            case COMBAT -> HudKit.SWORD;
            case PLAYER -> HudKit.SHIELD;
            case MOVEMENT -> HudKit.FEATHER;
            default -> HudKit.GEM;
        };
    }

    private record Row(String name, String bind, ModuleCategory category, float alpha) {
    }

    private static final List<Row> PREVIEW = List.of(
            new Row("AttackAura", "R", ModuleCategory.COMBAT, 1.0F),
            new Row("AutoTotem", "R", ModuleCategory.PLAYER, 1.0F),
            new Row("ElytraHelper", "G", ModuleCategory.MOVEMENT, 1.0F),
            new Row("QuickPearl", "M4", ModuleCategory.MISC, 1.0F));
}
