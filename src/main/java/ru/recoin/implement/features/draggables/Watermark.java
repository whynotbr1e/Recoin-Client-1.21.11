package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.MenuDraw;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.features.modules.render.Hud;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Watermark extends AbstractDraggable {
    private static final Identifier SANTA_HAT = Identifier.of("recoin", "textures/menu/santa_hat.png");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter CLASSIC_TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final float HEIGHT = 13.0F;
    private static final float BACKGROUND_INSET_Y = 0.5F;
    private static final float PAD = 3.5F;
    private static final float GAP = 3.5F;
    private static final float ICON = 4.5F;
    private static final float CLASSIC_HEIGHT = 9.0F;
    private static final float CLASSIC_GAP = 1.25F;
    private static final float CLASSIC_MARK_WIDTH = 12.0F;
    private static final Identifier CLASSIC_PROFILE = classicIcon("profile");
    private static final Identifier CLASSIC_FPS = classicIcon("fps");
    private static final Identifier CLASSIC_CLOCK = classicIcon("clock");
    private static final Identifier CLASSIC_PING = classicIcon("ping");
    private static final Identifier CLASSIC_SPARKLES = classicIcon("sparkles");
    private static final Identifier CLASSIC_TPS = classicIcon("tps");
    private static final Identifier CLASSIC_SPEED = classicIcon("speed");
    private static final Identifier CLASSIC_COORDINATES = classicIcon("coordinates");
    private static final float LOGO_W = 8.0F;
    private static final float LOGO_H = 4.1F;
    private static final float LOGO_GLOW_SIGMA = 2.2F;
    private static final float LOGO_GLOW_ALPHA = 0.6F;
    private static final int LOGO_GLOW_STEPS = 12;
    private static final float[] LOGO_GLOW_RINGS = {0.5F, 1.1F, 1.9F};
    private static final float[] LOGO_GLOW_RING_ALPHA = {0.1F, 0.05F, 0.02F};
    private final List<Metric> metrics = new ArrayList<>();
    protected int fpsCount = 0;
    private long lastTimeUpdate;
    private String cachedTime = "00:00";
    private String cachedClassicTime = "00:00:00";
    private float cachedSpeed = Float.NaN;
    private String cachedSpeedText = "";

    public Watermark() {
        super("Watermark", 10, 10, 137, 15, true);
    }

    @Override
    public void tick() {
        fpsCount = (int) MathUtil.interpolate(fpsCount, mc.getCurrentFps());
    }

    @Override
    public void drawDraggable(DrawContext context) {
        Hud hud = Hud.getInstance();
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());

        long now = System.currentTimeMillis();
        if (now - lastTimeUpdate >= 1000L) {
            LocalTime time = LocalTime.now();
            cachedTime = time.format(TIME_FORMAT);
            cachedClassicTime = time.format(CLASSIC_TIME_FORMAT);
            lastTimeUpdate = now;
        }

        if (NursultanHud.active()) {
            drawNursultan(context, matrix, hud);
        } else {
            drawCompact(context, matrix, hud);
        }
        if (hud.watermarkSantaHat.isValue() && getWidth() > 0 && getHeight() > 0) {
            drawSantaHat(context, NursultanHud.active() ? CLASSIC_HEIGHT : HEIGHT);
        }
    }

    private void drawSantaHat(DrawContext context, float rowHeight) {
        float hatWidth = rowHeight * 1.25F;
        float hatHeight = hatWidth * (2.0F / 3.0F);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate(getX() + rowHeight * 0.42F, getY() + rowHeight * 0.05F);
            matrices.rotate(0.10F);
            // Mirror the existing hat so its soft tip hangs off the left corner.
            MenuDraw.texture(context, SANTA_HAT, -hatWidth * 0.5F, -hatHeight * 0.62F,
                    hatWidth, hatHeight, 1.0F, 0.0F, 0.0F, 1.0F,
                    Render2DUtil.applyRenderAlpha(0xFFFFFFFF));
        } finally {
            matrices.popMatrix();
        }
    }

    private void drawNursultan(DrawContext context, MatrixStack matrix, Hud hud) {
        FontRenderer font = HudKit.font(9);
        int iconColor = ColorUtil.overCol(NursultanHud.themeAccent(), 0xFFFFFFFF, 0.30F);
        var parts = hud.nursultanWatermarkParts;
        boolean showLogo = parts.isSelected("Logo");
        boolean showBrandText = hud.watermarkRecoinText.isValue();
        boolean showRelease = parts.isSelected("Release");
        String brandText = "Recoin";
        String edition = "Release";
        String identity = parts.isSelected("Name") ? userName() : "";
        var server = mc.getCurrentServerEntry();
        if (parts.isSelected("Server") && server != null && !server.name.isBlank() && !server.name.equalsIgnoreCase("Minecraft Server")
                && !server.name.equalsIgnoreCase("Сервер Minecraft")
                && !server.name.equalsIgnoreCase(net.minecraft.text.Text.translatable("selectServer.defaultName").getString())) {
            identity = identity.isEmpty() ? server.name : identity + " | " + server.name;
        }
        refreshMetrics(hud);
        float metricsTopWidth = 0.0F;
        float metricsBottomWidth = 0.0F;
        for (Metric metric : metrics) {
            if (isClassicTopMetric(metric)) metricsTopWidth += classicMetricWidth(font, metric);
            else metricsBottomWidth += classicMetricWidth(font, metric) + CLASSIC_GAP;
        }
        boolean showBottom = metricsBottomWidth > 0.0F;
        if (showBottom) metricsBottomWidth += CLASSIC_MARK_WIDTH;
        float editionWidth = (showLogo ? CLASSIC_MARK_WIDTH : 0.0F)
                + (showBrandText ? HudKit.width(font, brandText) + (showLogo ? 4.5F : 7.0F) : 0.0F)
                + (showRelease ? HudKit.width(font, edition) + 7.0F : 0.0F);
        float identityWidth = identity.isEmpty() ? 0.0F : 12.5F + HudKit.width(font, identity);
        float infoWidth = identityWidth + metricsTopWidth;
        float topWidth = editionWidth + infoWidth + (editionWidth > 0.0F && infoWidth > 0.0F ? CLASSIC_GAP : 0.0F);
        boolean empty = topWidth == 0.0F && !showBottom;
        boolean preview = empty && mc.currentScreen instanceof ChatScreen;
        float width = preview ? 12.5F + HudKit.width(font, "Watermark") : Math.max(topWidth, metricsBottomWidth);
        float bottomOffset = topWidth > 0.0F && showBottom ? CLASSIC_HEIGHT + CLASSIC_GAP : 0.0F;
        setWidth((int) Math.ceil(width));
        setHeight(empty && !preview ? 0 : (int) Math.ceil(CLASSIC_HEIGHT + bottomOffset));
        setCanDrag(!hud.watermarkCentered.isValue());
        if (hud.watermarkCentered.isValue()) {
            setX((window.getScaledWidth() - getWidth()) / 2);
            setY(centeredYBelowBossBar());
        }
        float x = getX();
        float y = getY();
        if (empty) {
            if (preview) {
                drawClassicChip(context, matrix, font, x, y, width, CLASSIC_PROFILE, "Watermark", iconColor);
            }
            return;
        }
        if (editionWidth > 0.0F) drawClassicBackground(matrix, x, y, editionWidth);
        float editionCursor = x;
        if (showLogo) {
            HudKit.iconCenter(context, HudKit.LOGO, editionCursor + CLASSIC_MARK_WIDTH * 0.5F, y + CLASSIC_HEIGHT * 0.5F,
                    5.5F, iconColor);
            editionCursor += CLASSIC_MARK_WIDTH;
        }
        if (showBrandText) {
            float brandX = editionCursor + (showLogo ? 1.0F : 3.5F);
            drawBrandGradientText(matrix, font, brandText, brandX, y, CLASSIC_HEIGHT, NursultanHud.TEXT, NursultanHud.themeAccent());
            editionCursor = brandX + HudKit.width(font, brandText) + 3.5F;
        }
        if (showRelease) {
            if (editionCursor > x) NursultanHud.divider(matrix, editionCursor, y, CLASSIC_HEIGHT, 0x35FFFFFF);
            drawReleaseShimmer(matrix, font, edition, editionCursor + 3.5F, y);
        }

        float identityX = x + topWidth - infoWidth;
        if (!identity.isEmpty()) {
            drawClassicChip(context, matrix, font, identityX, y, infoWidth, CLASSIC_PROFILE, identity, iconColor);
        } else if (metricsTopWidth > 0.0F) {
            drawClassicBackground(matrix, identityX, y, metricsTopWidth);
        }

        float topX = identityX + identityWidth;
        float bottomX = x + CLASSIC_MARK_WIDTH + CLASSIC_GAP;
        if (showBottom) {
            float chipY = y + bottomOffset;
            drawClassicBackground(matrix, x, chipY, CLASSIC_MARK_WIDTH);
            HudKit.icon(context, CLASSIC_SPARKLES, x + (CLASSIC_MARK_WIDTH - 5.0F) * 0.5F, chipY + 2.0F, 5.0F, iconColor);
        }
        for (Metric metric : metrics) {
            String label = classicMetricLabel(metric);
            Identifier icon = classicMetricIcon(metric);
            float metricWidth = classicMetricWidth(font, metric);
            if (isClassicTopMetric(metric)) {
                if (topX > identityX) {
                    NursultanHud.divider(matrix, topX, y, CLASSIC_HEIGHT, 0x35FFFFFF);
                }
                HudKit.icon(context, icon, topX + 2.0F, y + 2.0F, 5.0F, iconColor);
                HudStyle.text(matrix, font, label, topX + 8.0F, y, CLASSIC_HEIGHT, NursultanHud.TEXT);
                topX += metricWidth;
            } else {
                drawClassicChip(context, matrix, font, bottomX, y + bottomOffset, metricWidth, icon, label, iconColor);
                bottomX += metricWidth + CLASSIC_GAP;
            }
        }
    }

    private static void drawClassicChip(DrawContext context, MatrixStack matrix, FontRenderer font,
                                        float x, float y, float width, Identifier icon, String label, int iconColor) {
        drawClassicBackground(matrix, x, y, width);
        HudKit.icon(context, icon, x + 2.25F, y + 2.0F, 5.0F, iconColor);
        HudStyle.text(matrix, font, label, x + 9.5F, y, CLASSIC_HEIGHT, NursultanHud.TEXT);
    }

    private static void drawClassicBackground(MatrixStack matrix, float x, float y, float width) {
        NursultanHud.panel(matrix, x, y + BACKGROUND_INSET_Y, width, CLASSIC_HEIGHT - 2.0F * BACKGROUND_INSET_Y, 2.1F);
    }

    private static Identifier classicIcon(String name) {
        return Identifier.of("recoin", "textures/gui/watermark/" + name + ".png");
    }

    private static Identifier classicMetricIcon(Metric metric) {
        return switch (metric.label) {
            case "fps" -> CLASSIC_FPS;
            case "ms" -> CLASSIC_PING;
            case "time" -> CLASSIC_CLOCK;
            case "tps" -> CLASSIC_TPS;
            case "xyz" -> CLASSIC_COORDINATES;
            default -> CLASSIC_SPEED;
        };
    }

    private static boolean isClassicTopMetric(Metric metric) {
        return metric.label.equals("fps") || metric.label.equals("time");
    }

    private float classicMetricWidth(FontRenderer font, Metric metric) {
        return (isClassicTopMetric(metric) ? 11.0F : 12.5F) + HudKit.width(font, classicMetricLabel(metric));
    }

    private String classicMetricLabel(Metric metric) {
        return switch (metric.label) {
            case "fps" -> metric.value + " Fps";
            case "ms" -> metric.value + " Ping";
            case "time" -> cachedClassicTime;
            case "tps" -> Math.round(ServerUtil.TPS * 10.0F) / 10.0F + " Ticks";
            case "b/s" -> metric.value + " Bps";
            default -> metric.value;
        };
    }

    private static void drawReleaseShimmer(MatrixStack matrix, FontRenderer font, String text, float x, float top) {
        float labelWidth = HudKit.width(font, text);
        float phase = (System.nanoTime() % 2_100_000_000L) / 2_100_000_000.0F;
        float highlight = phase * (labelWidth + 12.0F) - 6.0F;
        float baseline = HudStyle.textY(font, text, top, CLASSIC_HEIGHT);
        float start = x - font.getStringBounds(text).x();
        float advance = 0.0F;
        for (int i = 0; i < text.length(); i++) {
            String glyph = text.substring(i, i + 1);
            float glyphWidth = font.getStringWidth(glyph);
            float intensity = Math.max(0.0F, 1.0F - Math.abs(advance + glyphWidth * 0.5F - highlight) / 7.0F);
            int color = ColorUtil.overCol(0xFF8E74AE, 0xFFF0C9FD, intensity * intensity);
            font.drawString(matrix, glyph, start + advance, baseline, color);
            advance += glyphWidth;
        }
    }

    private static void drawBrandGradientText(MatrixStack matrix, FontRenderer font, String text,
                                              float x, float top, float boxHeight, int baseColor, int accentColor) {
        float baseline = HudStyle.textY(font, text, top, boxHeight);
        float start = x - font.getStringBounds(text).x();
        float totalWidth = Math.max(1.0F, font.getStringWidth(text));
        double time = System.nanoTime() / 1_000_000_000.0D;
        float advance = 0.0F;
        for (int i = 0; i < text.length(); i++) {
            String glyph = text.substring(i, i + 1);
            float glyphWidth = font.getStringWidth(glyph);
            float pos = (advance + glyphWidth * 0.5F) / totalWidth;
            float wave = 0.5F + 0.5F * (float) Math.sin(time * 5.4D - pos * Math.PI * 1.7D);
            wave = wave * wave * (3.0F - 2.0F * wave);
            int color = ColorUtil.overCol(baseColor, accentColor, wave);
            font.drawString(matrix, glyph, start + advance, baseline, color);
            advance += glyphWidth;
        }
    }

    private void drawCompact(DrawContext context, MatrixStack matrix, Hud hud) {
        FontRenderer brandFont = HudKit.font(11);
        FontRenderer valueFont = HudKit.font(10);
        FontRenderer unitFont = HudKit.font(7);
        refreshMetrics(hud);

        boolean showBrandText = hud.watermarkRecoinText.isValue();
        String brandText = "Recoin";
        float brandTextWidth = HudKit.width(brandFont, brandText);
        String user = userName();
        float brandLeadWidth = showBrandText
                ? LOGO_W + 2.5F + brandTextWidth + GAP + 0.5F + GAP
                : LOGO_W + 2.5F;
        float brandWidth = brandLeadWidth + ICON + 1.5F + HudKit.width(brandFont, user);
        float width = PAD + brandWidth;
        if (!metrics.isEmpty()) width += GAP + 0.5F;
        for (Metric metric : metrics) width += GAP + compactWidth(metric, valueFont, unitFont);
        width += PAD;
        setWidth((int) Math.ceil(width));
        setHeight((int) HEIGHT);

        setCanDrag(!hud.watermarkCentered.isValue());
        if (hud.watermarkCentered.isValue()) {
            setX((int) ((window.getScaledWidth() - getWidth()) / 2.0F));
            setY(centeredYBelowBossBar());
        }

        float x = getX();
        float y = getY();
        float centerY = y + HEIGHT * 0.5F;
        HudKit.panel(matrix, x, y + BACKGROUND_INSET_Y, width, HEIGHT - 2.0F * BACKGROUND_INSET_Y, 3.5F, 0, 0.0F);
        float cx = x + PAD;
        HudStyle.roundGlow(matrix, cx + 0.5F, centerY - LOGO_H * 0.5F, LOGO_W - 1.0F, LOGO_H, LOGO_H * 0.5F,
                LOGO_GLOW_SIGMA, ColorUtil.multAlpha(HudKit.accent(), LOGO_GLOW_ALPHA));
        drawLogoGlow(context, cx, centerY - LOGO_H * 0.5F);
        HudKit.icon(context, HudKit.LOGO, cx, centerY - LOGO_H * 0.5F, LOGO_W, LOGO_H, HudKit.accent());
        cx += LOGO_W + 2.5F;
        if (showBrandText) {
            drawBrandGradientText(matrix, brandFont, brandText, cx, y, HEIGHT, HudKit.TEXT_BRAND, HudKit.accent());
            cx += brandTextWidth + GAP;
            HudKit.rect(matrix, cx, centerY - 3.0F, 0.5F, 6.0F, 0.0F, 0x17EDF2FC);
            cx += 0.5F + GAP;
        }
        HudKit.iconCenter(context, HudKit.USER, cx + ICON * 0.5F, centerY, ICON, HudKit.accent());
        HudStyle.text(matrix, brandFont, user, cx + ICON + 1.5F, y, HEIGHT, HudKit.TEXT_BRAND);
        cx = x + PAD + brandWidth;
        if (metrics.isEmpty()) return;
        cx += GAP;
        HudKit.rect(matrix, cx, centerY - 3.0F, 0.5F, 6.0F, 0.0F, 0x17EDF2FC);
        cx += 0.5F;
        for (Metric metric : metrics) {
            cx += GAP;
            HudKit.iconCenter(context, metric.icon, cx + ICON * 0.5F, centerY, ICON, HudKit.accent());
            float textX = cx + ICON + 1.5F;
            textX += HudStyle.text(matrix, valueFont, metric.value, textX, y, HEIGHT, HudKit.TEXT_BRAND) + 1.5F;
            HudStyle.text(matrix, unitFont, metric.label, textX, y + 0.5F, HEIGHT, HudKit.MUTED_SOFT);
            cx += compactWidth(metric, valueFont, unitFont);
        }
    }

    private void refreshMetrics(Hud hud) {
        metrics.clear();
        if (hud.watermarkMetrics.isSelected("FPS")) metrics.add(new Metric(HudKit.MICROCHIP, String.valueOf(fpsCount), "fps"));
        if (hud.watermarkMetrics.isSelected("PING")) metrics.add(new Metric(HudKit.WIFI, String.valueOf(ping()), "ms"));
        if (hud.watermarkMetrics.isSelected("TPS")) {
            metrics.add(new Metric(HudKit.DATABASE, String.valueOf(Math.round(ServerUtil.TPS)), "tps"));
        }
        if (hud.watermarkMetrics.isSelected("TIME")) metrics.add(new Metric(HudKit.CLOCK_COMPACT, cachedTime, "time"));
        if (mc.player != null && hud.watermarkMetrics.isSelected("COORDS")) {
            BlockPos pos = mc.player.getBlockPos();
            metrics.add(new Metric(HudKit.USER, pos.getX() + " " + pos.getY() + " " + pos.getZ(), "xyz"));
        }
        if (mc.player != null && hud.watermarkMetrics.isSelected("BPS")) {
            float speed = (float) (MovingUtil.getSpeedSqrt(mc.player) * 20.0F);
            if (speed != cachedSpeed) {
                cachedSpeed = speed;
                cachedSpeedText = String.format(Locale.ROOT, "%.1f", speed);
            }
            metrics.add(new Metric(HudKit.RUNNING, cachedSpeedText, "b/s"));
        }
    }

    private static void drawLogoGlow(DrawContext context, float x, float y) {
        for (int ring = 0; ring < LOGO_GLOW_RINGS.length; ring++) {
            float distance = LOGO_GLOW_RINGS[ring];
            int color = ColorUtil.multAlpha(HudKit.accent(), LOGO_GLOW_RING_ALPHA[ring]);
            for (int i = 0; i < LOGO_GLOW_STEPS; i++) {
                double angle = Math.PI * 2.0D * (i + ring * 0.5D) / LOGO_GLOW_STEPS;
                HudKit.icon(context, HudKit.LOGO, x + (float) Math.cos(angle) * distance,
                        y + (float) Math.sin(angle) * distance, LOGO_W, LOGO_H, color);
            }
        }
    }

    private static float compactWidth(Metric metric, FontRenderer valueFont, FontRenderer unitFont) {
        return ICON + 1.5F + HudKit.width(valueFont, metric.value) + 1.5F + HudKit.width(unitFont, metric.label);
    }

    private String userName() {
        String profileName = com.adl.nativeprotect.User.getInstance().profile("username");
        if (profileName != null && !profileName.isBlank()) return profileName;
        return mc.player != null ? mc.player.getName().getString() : mc.getSession().getUsername();
    }

    private int ping() {
        if (mc.player == null || mc.getNetworkHandler() == null) return 0;
        var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry != null ? entry.getLatency() : 0;
    }

    protected int centeredYBelowBossBar() {
        if (mc.inGameHud.getBossBarHud().bossBars.isEmpty()) return 4;
        int bossCount = mc.inGameHud.getBossBarHud().bossBars.size();
        return (bossCount - 1) * 22 + 19;
    }

    private record Metric(String icon, String value, String label) {
    }
}
