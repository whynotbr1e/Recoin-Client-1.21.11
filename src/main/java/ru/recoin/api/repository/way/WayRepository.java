package ru.recoin.api.repository.way;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.QuickImports;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.features.draggables.HudKit;
import ru.recoin.implement.features.draggables.HudStyle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.misc.ServerHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

public class WayRepository implements QuickImports, QuickLogger {
    private static final float FAR = 1000.0F;
    private static final float NEAR = 100.0F;
    private static final float HEIGHT = 15.0F;
    private static final float PADDING = 6.0F;
    private static final float GLYPH = 6.0F;
    private static final float GAP = 3.0F;
    private static final float SPACE = 4.0F;
    private static final float COMPACT = 13.0F;
    private static final float ROW_STEP = 11.0F;
    private static final float NEAR_WIDTH = 78.0F;
    private static final float LIFT = 4.0F;
    private static final float EDGE_MARGIN = 6.0F;
    private static final float PLAYERS_RADIUS = 64.0F;
    private static final int ANCHOR = 0xCCFFFFFF;
    private static final int ROW_ICON = 0xD9FFFFFF;
    private static final String GLYPH_WAY = "";
    private static final String GLYPH_ARROW = "";
    private static final String GLYPH_PLAYERS = "";
    private static final String GLYPH_LOOT = "";
    private static final String GLYPH_OWNER = "";
    private static final String GLYPH_TIME = "";

    public WayRepository(EventManager eventManager) {
        eventManager.register(this);
    }

    public List<Way> wayList = new CopyOnWriteArrayList<>();

    public boolean isEmpty() {
        return wayList.isEmpty();
    }

    public void addWay(String name, BlockPos pos, String server) {
        wayList.add(new Way(name, pos, server));
    }

    public void addTemporaryWay(String name, BlockPos pos, String server) {
        wayList.removeIf(way -> way.temporary() && way.name().equalsIgnoreCase(name));
        wayList.add(new Way(name, pos, server, true));
    }

    public void deleteTemporaryWay(String name) {
        wayList.removeIf(way -> way.temporary() && way.name().equalsIgnoreCase(name));
    }

    public void clearTemporaryWays() {
        wayList.removeIf(Way::temporary);
    }

    public boolean hasWay(String text) {
        return wayList.stream().anyMatch(s -> s.name().equalsIgnoreCase(text));
    }

    public void deleteWay(String name) {
        wayList.removeIf(macro -> macro.name().equalsIgnoreCase(name));
    }

    public void clearList() {
        if (!isEmpty()) wayList.clear();
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        if (isEmpty() || mc.world == null || mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null) return;

        DrawContext context = e.getDrawContext();
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        String address = mc.getNetworkHandler().getServerInfo().address;
        Camera camera = mc.getEntityRenderDispatcher().camera;
        Vec3d cameraPos = camera.getCameraPos();
        Vec3d forward = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
        float screenWidth = mc.getWindow().getScaledWidth();
        float screenHeight = mc.getWindow().getScaledHeight();
        float previousAlpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(1.0F);
        try {
            drawWays(context, matrix, address, camera, cameraPos, forward, screenWidth, screenHeight);
        } finally {
            Render2DUtil.setRenderAlpha(previousAlpha);
        }
    }

    private void drawWays(DrawContext context, MatrixStack matrix, String address, Camera camera, Vec3d cameraPos,
                          Vec3d forward, float screenWidth, float screenHeight) {
        int leftCount = 0;
        int rightCount = 0;

        for (Way way : wayList) {
            if (!way.server().equalsIgnoreCase(address)) continue;

            Vec3d wayVec = way.pos().toCenterPos();
            Vec3d direction = wayVec.subtract(cameraPos);
            double distance = direction.length();
            ServerHelper.ServerEvent event = way.temporary() ? ServerHelper.getInstance().getAutoPoint(way.name()) : null;
            String glyph = event != null ? glyph(event.name()) : GLYPH_WAY;
            String distanceText = distance(distance);
            Vec3d screen = ProjectionUtil.worldSpaceToScreenSpace(wayVec);
            boolean behind = direction.dotProduct(forward) <= 0.0D;

            if (behind || screen.x < 0 || screen.x > screenWidth || screen.y < 0 || screen.y > screenHeight) {
                float yawDelta = MathHelper.wrapDegrees(AngleUtil.fromVec3d(direction).getYaw() - camera.getYaw());
                boolean right = yawDelta > 0.0F;
                float baseY = behind ? screenHeight * 0.5F
                        : MathHelper.clamp((float) screen.y, COMPACT * 2.0F, screenHeight - COMPACT * 2.0F);
                float edgeY = baseY + (right ? rightCount++ : leftCount++) * (COMPACT + 4.0F);
                drawEdge(context, matrix, glyph, distanceText, right, edgeY, screenWidth);
                continue;
            }

            float x = (float) screen.x;
            float y = (float) screen.y;
            String time = way.temporary() ? ServerHelper.getInstance().getAutoPointTime(way.name()) : null;

            if (distance > FAR) {
                drawFar(context, matrix, glyph, distanceText, x, y);
            } else if (distance < NEAR && event != null) {
                drawNear(context, matrix, event, glyph, time, wayVec, x, y);
            } else {
                drawDefault(context, matrix, way.name(), glyph, distanceText, time, x, y);
            }
        }
    }

    private void drawDefault(DrawContext context, MatrixStack matrix, String name, String glyph, String distance, String time, float x, float y) {
        FontRenderer font = HudKit.font(12);
        boolean hasTime = time != null && !time.isBlank();
        float nameWidth = HudKit.width(font, name);
        float distanceWidth = HudKit.width(font, distance);
        float width = PADDING + GLYPH + GAP + nameWidth + SPACE + distanceWidth
                + (hasTime ? SPACE + HudKit.width(font, time) : 0.0F) + PADDING;
        float left = x - width * 0.5F;
        float top = y - LIFT - HEIGHT;

        drawPanel(matrix, left, top, width, HEIGHT, HudKit.RADIUS);
        HudKit.icon(context, glyph, left + PADDING, top + (HEIGHT - GLYPH) * 0.5F, GLYPH, HudKit.accent());
        float cursor = left + PADDING + GLYPH + GAP;
        cursor += HudStyle.text(matrix, font, name, cursor, top, HEIGHT, HudKit.TEXT) + SPACE;
        cursor += HudStyle.text(matrix, font, distance, cursor, top, HEIGHT, HudKit.MUTED_SOFT) + SPACE;
        if (hasTime) HudStyle.text(matrix, font, time, cursor, top, HEIGHT, HudKit.accent());
        anchor(matrix, x, y);
    }

    private void drawFar(DrawContext context, MatrixStack matrix, String glyph, String distance, float x, float y) {
        FontRenderer font = HudKit.font(10);
        float left = x - COMPACT * 0.5F;
        float top = y - COMPACT * 0.5F;
        drawPanel(matrix, left, top, COMPACT, COMPACT, 4.0F);
        HudKit.icon(context, glyph, left + (COMPACT - GLYPH) * 0.5F, top + (COMPACT - GLYPH) * 0.5F, GLYPH, HudKit.accent());
        HudStyle.text(matrix, font, distance, x - HudKit.width(font, distance) * 0.5F, top + COMPACT + 1.5F, 7.0F, HudKit.TEXT);
    }

    private void drawNear(DrawContext context, MatrixStack matrix, ServerHelper.ServerEvent event, String glyph, String time, Vec3d pos, float x, float y) {
        FontRenderer titleFont = HudKit.font(12);
        FontRenderer font = HudKit.font(11);
        FontRenderer valueFont = HudKit.font(10);
        List<String[]> rows = new ArrayList<>(4);
        rows.add(new String[]{GLYPH_PLAYERS, "Игроки", String.valueOf(players(pos))});
        if (event.lvl() != null && !event.lvl().isBlank()) rows.add(new String[]{GLYPH_LOOT, "Лут", event.lvl()});
        if (event.owner() != null && !event.owner().isBlank()) rows.add(new String[]{GLYPH_OWNER, "Призван", event.owner()});
        if (time != null && !time.isBlank()) {
            rows.add(new String[]{GLYPH_TIME, System.currentTimeMillis() < event.timeOpen() ? "Открытие" : "Конец", time});
        }

        float width = Math.max(NEAR_WIDTH, PADDING + HudKit.width(titleFont, event.name()) + SPACE + HudKit.HEADER_ICON + PADDING);
        for (String[] row : rows) {
            width = Math.max(width, 14.5F + HudKit.width(font, row[1]) + SPACE + HudKit.width(valueFont, row[2]) + PADDING);
        }
        float height = 16.0F + rows.size() * ROW_STEP;
        float left = x - width * 0.5F;
        float top = y - LIFT - height;
        float right = left + width - PADDING;

        drawPanel(matrix, left, top, width, height, HudKit.RADIUS);
        HudStyle.text(matrix, titleFont, event.name(), left + PADDING, top + 4.0F, 8.0F, HudKit.TEXT);
        HudKit.iconRight(context, glyph, right, top + 4.0F + 4.0F, HudKit.HEADER_ICON, HudKit.accent());

        float rowTop = top + 14.0F;
        for (String[] row : rows) {
            HudKit.icon(context, row[0], left + PADDING, rowTop + 1.5F, GLYPH, ROW_ICON);
            HudStyle.text(matrix, font, row[1], left + 14.5F, rowTop, 9.0F, HudKit.TEXT);
            HudStyle.text(matrix, valueFont, row[2], right - HudKit.width(valueFont, row[2]), rowTop, 9.0F, HudKit.accent());
            rowTop += ROW_STEP;
        }
        anchor(matrix, x, y);
    }

    private void drawEdge(DrawContext context, MatrixStack matrix, String glyph, String distance, boolean right, float y, float screenWidth) {
        FontRenderer font = HudKit.font(10);
        float arrow = 5.0F;
        float width = 4.0F + GLYPH + 2.0F + HudKit.width(font, distance) + 4.0F;
        float left = right ? screenWidth - EDGE_MARGIN - arrow - 2.0F - width : EDGE_MARGIN + arrow + 2.0F;
        float top = y - COMPACT * 0.5F;

        drawPanel(matrix, left, top, width, COMPACT, 4.0F);
        HudKit.icon(context, glyph, left + 4.0F, top + (COMPACT - GLYPH) * 0.5F, GLYPH, HudKit.accent());
        HudStyle.text(matrix, font, distance, left + 4.0F + GLYPH + 2.0F, top, COMPACT, HudKit.TEXT);

        float arrowX = right ? left + width + 2.0F : left - 2.0F - arrow;
        float arrowY = y - arrow * 0.5F;
        if (right) {
            HudKit.icon(context, GLYPH_ARROW, arrowX, arrowY, arrow, HudKit.TEXT);
            return;
        }
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(arrowX + arrow * 0.5F, y);
            matrices.rotate((float) Math.PI);
            matrices.translate(-(arrowX + arrow * 0.5F), -y);
            HudKit.icon(context, GLYPH_ARROW, arrowX, arrowY, arrow, HudKit.TEXT);
        } finally {
            matrices.popMatrix();
        }
    }

    private void drawPanel(MatrixStack matrix, float x, float y, float width, float height, float radius) {
        float alpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(1.0F);
        try {
            HudKit.panel(matrix, x, y, width, height, radius, 0, 0.5F);
        } finally {
            Render2DUtil.setRenderAlpha(alpha);
        }
    }

    private void anchor(MatrixStack matrix, float x, float y) {
        HudKit.rect(matrix, x - 1.0F, y - 1.0F, 2.0F, 2.0F, 1.0F, ANCHOR);
    }

    private int players(Vec3d pos) {
        int count = 0;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player && player.squaredDistanceTo(pos) < PLAYERS_RADIUS * PLAYERS_RADIUS) count++;
        }
        return count;
    }

    private static String distance(double distance) {
        if (distance >= 1000.0D) return String.format(Locale.ROOT, "%.1fk", distance / 1000.0D);
        return Math.round(distance) + "m";
    }

    private static String glyph(String name) {
        return switch (name) {
            case "Вулкан" -> "";
            case "Мистический сундук" -> "";
            case "Метеоритный дождь" -> "";
            case "Маяк убийца" -> "";
            case "Мистический Алтарь" -> "";
            case "Загадочный маяк" -> "";
            case "Гейзер" -> "";
            default -> GLYPH_WAY;
        };
    }
}
