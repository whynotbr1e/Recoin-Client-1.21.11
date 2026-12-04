package ru.recoin.implement.features.draggables;

import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.bot.BotViewRenderer;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.List;

public final class BotViews extends AbstractDraggable {
    private static final int PAD = 6;
    private static final int GAP = 6;
    private static final int CELL_W = 132;
    private static final int IMAGE_H = 74;
    private static final int CELL_H = IMAGE_H + 21;
    private static final int HEADER = 21;

    public BotViews() {
        super("Bot Views", 12, 90, 282, 223, true);
    }

    @Override
    public boolean visible() {
        return !BotViewRenderer.sessions().isEmpty() || PlayerIntersectionUtil.isChat(mc.currentScreen);
    }

    @Override
    public void drawDraggable(DrawContext context) {
        List<BotSession> all = BotViewRenderer.sessions();
        List<BotSession> bots = all.stream().limit((int) Hud.getInstance().botViewCount.getValue()).toList();
        boolean empty = bots.isEmpty();
        int count = empty ? 4 : bots.size();
        int columns = count == 1 ? 1 : 2;
        int rows = (count + columns - 1) / columns;
        int extra = all.size() - bots.size();
        setWidth(PAD * 2 + columns * CELL_W + (columns - 1) * GAP);
        setHeight(HEADER + rows * CELL_H + (rows - 1) * GAP + PAD + (extra > 0 ? 11 : 0));
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        float x = getX();
        float y = getY();
        HudKit.panel(matrix, x, y, getWidth(), getHeight(), 0);
        text(matrix, "Экраны ботов · " + all.size(), x + PAD, y + 5, 9, HudKit.TEXT);
        HudKit.rect(matrix, x + getWidth() - 12, y + 7, 4, 4, 2,
                empty ? HudKit.MUTED : HudKit.accent());
        for (int i = 0; i < count; i++) {
            float left = x + PAD + (i % columns) * (CELL_W + GAP);
            float top = y + HEADER + (i / columns) * (CELL_H + GAP);
            BotSession bot = empty ? null : bots.get(i);
            Framebuffer frame = bot == null ? null : BotViewRenderer.frame(bot);
            HudKit.rect(matrix, left, top, CELL_W, IMAGE_H, 4, 0xC010151D);
            if (frame != null) {
                ShapeShaderRenderer.renderRoundTexture(ShapeProperties.create(matrix, left, top, CELL_W, IMAGE_H)
                        .round(4).build(), frame.getColorAttachmentView(), Render2DUtil.applyRenderAlpha(0xFFFFFFFF));
            } else {
                String label = bot == null ? "Нет подключённых ботов" : previewLabel(bot);
                text(matrix, label, left + 7, top + IMAGE_H / 2F - 4, 7, HudKit.MUTED_SOFT);
            }
            text(matrix, bot == null ? "Бот " + (i + 1) : bot.getName(), left + 1, top + IMAGE_H + 3, 8, HudKit.TEXT);
            String status = bot == null ? "Ожидание подключения" : status(bot);
            text(matrix, status, left + 1, top + IMAGE_H + 12, 7, HudKit.MUTED_SOFT);
        }
        if (extra > 0) text(matrix, "Ещё ботов: " + extra, x + PAD, y + getHeight() - 11, 7, HudKit.MUTED_SOFT);
    }

    private static String previewLabel(BotSession bot) {
        if (BotViewRenderer.failed(bot)) return "Ошибка рендера";
        return switch (bot.getState()) {
            case CONNECTING, LOGIN -> "Подключение…";
            case DISCONNECTED -> "Бот отключён";
            case PLAYING -> "Загрузка мира…";
        };
    }

    private static String status(BotSession bot) {
        if (bot.getState() != BotSession.State.PLAYING) return bot.getStatus();
        if (BotSessions.isModuleEnabled(bot, "AutoWarden")) return "Автоварден";
        if (BotSessions.isModuleEnabled(bot, "AutoLooter")) return "Ищет лут";
        if (BotSessions.isModuleEnabled(bot, "AutoMine")) return "Добывает ресурсы";
        return bot.getStatus().isBlank() ? "В игре" : bot.getStatus();
    }

    private static void text(MatrixStack matrix, String value, float x, float y, int size, int color) {
        String fitted = HudKit.fit(HudKit.font(size), value, CELL_W - 8);
        HudStyle.text(matrix, HudKit.font(size), fitted, x, y, size, color);
    }
}
