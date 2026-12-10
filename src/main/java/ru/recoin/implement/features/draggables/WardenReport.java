package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.modules.misc.WardenFly;
import ru.recoin.implement.features.modules.render.Hud;

public final class WardenReport extends AbstractDraggable {
    private static final int ROW = 11;
    private static final int HEADER = 15;
    private static final int PAD = 5;
    private static final ItemStack CHEST = new ItemStack(Items.CHEST);
    private static final WardenFly.Report PREVIEW = new WardenFly.Report("Обход сундуков", 8, 12, 5, 9, 29, "0:28");

    public WardenReport() {
        super("Warden Report", 10, 54, 126, HEADER + 5 * ROW + PAD, true, 0.9F);
    }

    @Override
    public boolean canDraw(Hud hud, AbstractDraggable draggable) {
        WardenFly warden = WardenFly.getInstance();
        return hud.isState() && warden != null && warden.showsReport()
                && (warden.hasActiveReport() || PlayerIntersectionUtil.isChat(mc.currentScreen));
    }

    @Override
    public void drawDraggable(DrawContext context) {
        WardenFly warden = WardenFly.getInstance();
        if (warden == null) return;
        boolean russian = Hud.getInstance().isRussianLanguage();
        boolean active = warden.hasActiveReport();
        WardenFly.Report data = active ? warden.report() : PREVIEW;
        String title = russian ? "Ведомости" : "Warden Report";
        String status = !active && !russian ? "Checking chests" : data.status();
        String[] labels = russian
                ? new String[] {"Залутано сундуков", "Точки / Таймеры", "Проверено", "Ближайший сундук"}
                : new String[] {"Chests looted", "Points / Timers", "Checked", "Next chest"};
        String[] values = {Integer.toString(data.looted()), data.found() + " / " + data.timers(),
                data.visited() + " / " + data.total(), data.nextChest()};
        var font = HudKit.font(9);
        var titleFont = HudKit.font(10);
        float width = Math.max(108, HudStyle.textWidth(font, status) + PAD * 2);
        width = Math.max(width, HudStyle.textWidth(titleFont, title) + PAD * 2 + HudStyle.DIVIDER_GAP + HudStyle.ICON);
        for (int index = 0; index < labels.length; index++) {
            width = Math.max(width, PAD * 2 + 13 + HudStyle.textWidth(font, labels[index])
                    + HudStyle.textWidth(font, values[index]));
        }
        setWidth((int) Math.ceil(width));
        var matrix = MatrixStackCompat.from(context.getMatrices());
        HudKit.panel(matrix, getX(), getY(), getWidth(), getHeight());
        float left = getX() + PAD;
        float top = getY();
        HudKit.item(context, CHEST, left, top + (HEADER - HudStyle.ICON) * 0.5F, HudStyle.ICON);
        HudStyle.text(matrix, titleFont, title, left + HudStyle.ICON + HudStyle.DIVIDER_GAP, top, HEADER, HudKit.TEXT);
        HudStyle.rect(matrix, left, top + HEADER, getWidth() - PAD * 2, 0.5F, 0, HudStyle.BORDER);
        float row = top + HEADER + 1;
        HudStyle.text(matrix, font, status, left, row, ROW, HudKit.TEXT_SOFT);
        for (int index = 0; index < labels.length; index++) {
            row += ROW;
            HudStyle.text(matrix, font, labels[index], left, row, ROW, HudKit.TEXT_SOFT);
            float valueX = getX() + getWidth() - PAD - HudStyle.textWidth(font, values[index]);
            HudStyle.text(matrix, font, values[index], valueX, row, ROW, index == 0 ? HudStyle.accent() : HudKit.TEXT);
        }
    }
}
