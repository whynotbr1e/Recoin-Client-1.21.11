package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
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
    private static final Identifier AVATAR = Identifier.of("recoin", "textures/gui/watermark_avatar.png");
    private static final Identifier SANTA_HAT = Identifier.of("recoin", "textures/menu/santa_hat.png");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final float HEIGHT = 17.0F;
    private static final float V1_HEIGHT = 13.0F;
    private static final float V1_BACKGROUND_INSET_Y = 0.5F;
    private static final float V1_PAD = 3.5F;
    private static final float V1_GAP = 3.5F;
    private static final float V1_ICON = 4.5F;
    private static final float V1_LOGO_W = 8.0F;
    private static final float V1_LOGO_H = 4.1F;
    private static final String[] BRAND_LETTERS = {"R", "e", "c", "o", "i", "n"};
    private final List<Metric> metrics = new ArrayList<>(9);
    private static final String BRAND = "Recoin";
    private final ClassicMetric[] classicSlots = new ClassicMetric[6];
    private final float[] classicWidths = new float[6];
    private final int[] lastNumbers = new int[3];
    private String lastPosition;
    private int lastX, lastY, lastZ;
    private final List<ClassicMetric> classicMetrics = new ArrayList<>(6);
    private boolean dirty = true;
    private boolean lastHud2;
    private boolean hasBrand;
    protected int fpsCount = 0;
    private long lastTimeUpdate;
    private String cachedTime = "00:00";
    private float cachedSpeed = Float.NaN;
    private String cachedSpeedText = "";

    public Watermark() {
        super("Watermark", 10, 10, 137, 15, true);
    }

    @Override
    public void tick() {
        dirty = true;
        fpsCount = (int) MathUtil.interpolate(fpsCount, mc.getCurrentFps());
    }

    @Override
    public void drawDraggable(DrawContext context) {
        Hud hud = Hud.getInstance();
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());

        boolean hud2 = HudKit.isHud2();
        if (hud2 != lastHud2) {
            lastHud2 = hud2;
            dirty = true;
        }
        if (!hud2) {
            long now = System.currentTimeMillis();
            if (now - lastTimeUpdate >= 1000L) {
                LocalTime time = LocalTime.now();
                cachedTime = time.format(TIME_FORMAT);
                lastTimeUpdate = now;
            }
            drawCompact(context, matrix, hud);
            if (hud.watermarkSantaHat.isValue() && getWidth() > 0 && getHeight() > 0) {
                drawSantaHat(context, V1_HEIGHT);
            }
            return;
        }
        if (dirty) {
            refreshBar(hud);
            dirty = false;
        }
        drawBar(context, matrix, hud);
        if (hud.watermarkSantaHat.isValue() && hud.compactWatermarkParts.isSelected("Logo")) {
            drawSantaHat(context, HEIGHT);
        }
    }

    private void refreshBar(Hud hud) {
        long now = System.currentTimeMillis();
        if (hud.watermarkMetrics.isSelected("TIME") && now - lastTimeUpdate >= 1000L) {
            LocalTime time = LocalTime.now();
            cachedTime = time.format(TIME_FORMAT);
            lastTimeUpdate = now;
        }

        var parts = hud.compactWatermarkParts;
        refreshMetrics(hud);
        var server = mc.getCurrentServerEntry();
        if (parts.isSelected("Server") && server != null) metrics.add(0, new Metric("", server.name, ""));
        if (parts.isSelected("Name")) metrics.add(0, new Metric("head", userName(), ""));
        String brand = hud.watermarkRecoinText.isValue() ? "Recoin" : "";
        hasBrand = !brand.isEmpty();
        if (parts.isSelected("Logo") || hasBrand) {
            metrics.add(0, new Metric(parts.isSelected("Logo") ? HudKit.LOGO : "", brand, ""));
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

    private void drawBar(DrawContext context, MatrixStack matrix, Hud hud) {
        FontRenderer font = HudKit.font(13);
        if (metrics.isEmpty()) {
            setWidth(0);
            setHeight(0);
            return;
        }
        boolean split = hud.watermarkSeparateElements.isValue();
        float gap = split ? 2 : 1;
        float width = (metrics.size() - 1) * gap;
        for (int i = 0; i < metrics.size(); i++) width += metrics.get(i).width;
        setWidth((int) Math.ceil(width));
        setHeight((int) HEIGHT);
        setCanDrag(!hud.watermarkCentered.isValue());
        if (hud.watermarkCentered.isValue()) {
            setX((window.getScaledWidth() - getWidth()) / 2);
            setY(centeredYBelowBossBar());
        }
        float x = getX(), y = getY();
        if (!split) HudKit.panel(matrix, x, y, width, HEIGHT);
        for (int i = 0; i < metrics.size(); i++) {
            Metric part = metrics.get(i);
            float w = part.width;
            if (split) HudKit.panel(matrix, x, y, w, HEIGHT);
            else if (i != 0) HudKit.rect(matrix, x - 2, y + 7, 3, 3, 1.25F, 0xFF6C6C6C);
            float left = x + 5;
            if (part.icon.equals(HudKit.LOGO)) {
                int accent = HudKit.accent();
                HudStyle.shadow(matrix, left + 1, y + 6, 11, 5, 2.5F, 2.8F, ColorUtil.multAlpha(accent, 0.52F));
                HudKit.icon(context, HudKit.LOGO, left, y + 5, 13, 7, accent);
            } else if (part.icon.equals("head")) {
                Render2DUtil.drawRoundedTexture(context, AVATAR, left, y + 3.5F, 10, 5,
                        216, 24, 428, 428, 736, 722, 0xFFFFFFFF);
            } else if (part.icon.length() == 1 && part.icon.charAt(0) < 128) {
                HudStyle.text(matrix, DimasikHud.icons(13), part.icon, left, y, HEIGHT, HudKit.accent());
            } else if (!part.icon.isEmpty()) {
                HudKit.iconCenter(context, part.icon, left + 3.25F, y + 8.5F, 6.5F, HudKit.accent());
            }
            left += Metric.offset(part.icon, part.value);
            if (i == 0 && hasBrand) {
                drawBrand(matrix, font, part.value, left, y);
                x += w + gap;
                continue;
            }
            left += HudStyle.text(matrix, font, part.value, left, y, HEIGHT, HudKit.TEXT);
            if (!part.label.isEmpty()) HudStyle.text(matrix, font, part.label, left, y, HEIGHT, HudKit.MUTED_SOFT);
            x += w + gap;
        }
    }

    private static void drawBrand(MatrixStack matrix, FontRenderer font, String brand, float x, float y) {
        double phase = (System.nanoTime() % 2_400_000_000L) / 2_400_000_000.0 * Math.TAU;
        int base = ColorUtil.overCol(HudKit.accent(), 0xFF646880, 0.18F);
        float cursor = x - font.getStringBounds(brand).x();
        float baseline = HudStyle.textY(font, brand, y, HEIGHT);
        for (int i = 0; i < brand.length(); i++) {
            float light = (float) (0.5 + 0.5 * Math.cos(phase - i * 0.85));
            String letter = BRAND_LETTERS[i];
            font.drawString(matrix, letter, cursor, baseline, ColorUtil.overCol(base, HudKit.TEXT, light));
            cursor += font.getStringWidth(letter);
        }
    }

    private void refreshMetrics(Hud hud) {
        metrics.clear();
        if (hud.watermarkMetrics.isSelected("FPS")) metrics.add(new Metric("U", String.valueOf(fpsCount), "fps"));
        if (hud.watermarkMetrics.isSelected("PING")) metrics.add(new Metric("|", String.valueOf(ping()), "ms"));
        if (hud.watermarkMetrics.isSelected("TPS")) {
            metrics.add(new Metric(HudKit.DATABASE, String.valueOf(Math.round(ServerUtil.TPS)), "tps"));
        }
        if (hud.watermarkMetrics.isSelected("TIME")) metrics.add(new Metric(HudKit.CLOCK_COMPACT, cachedTime, ""));
        if (mc.player != null && hud.watermarkMetrics.isSelected("COORDS")) {
            BlockPos pos = mc.player.getBlockPos();
            metrics.add(new Metric("$", coordinates(pos), "xyz"));
        }
        if (mc.player != null && hud.watermarkMetrics.isSelected("BPS")) {
            float speed = (float) (MovingUtil.getSpeedSqrt(mc.player) * 20.0F);
            if (speed != cachedSpeed) {
                cachedSpeed = speed;
                cachedSpeedText = String.format(Locale.ROOT, "%.1f", speed);
            }
            metrics.add(new Metric("c", cachedSpeedText, "b/s"));
        }
    }

    private String userName() {
        String profileName = ru.recoin.core.client.UserProfile.getProfileUsername();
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

    private void drawCompact(DrawContext context, MatrixStack matrix, Hud hud) {
        FontRenderer brandFont = HudKit.font(11);
        FontRenderer valueFont = HudKit.font(10);
        FontRenderer unitFont = HudKit.font(7);
        refreshClassicMetrics(hud);

        boolean showBrandText = hud.watermarkRecoinText.isValue();
        String brandText = BRAND;
        float brandTextWidth = HudKit.width(brandFont, brandText);
        String user = userName();
        float brandLeadWidth = showBrandText
                ? V1_LOGO_W + 2.5F + brandTextWidth + V1_GAP + 0.5F + V1_GAP
                : V1_LOGO_W + 2.5F;
        float brandWidth = brandLeadWidth + V1_ICON + 1.5F + HudKit.width(brandFont, user);
        float width = V1_PAD + brandWidth;
        if (!classicMetrics.isEmpty()) width += V1_GAP + 0.5F;
        for (int i = 0; i < classicMetrics.size(); i++) {
            classicWidths[i] = compactWidth(classicMetrics.get(i), valueFont, unitFont);
            width += V1_GAP + classicWidths[i];
        }
        width += V1_PAD;
        setWidth((int) Math.ceil(width));
        setHeight((int) V1_HEIGHT);

        setCanDrag(!hud.watermarkCentered.isValue());
        if (hud.watermarkCentered.isValue()) {
            setX((int) ((window.getScaledWidth() - getWidth()) / 2.0F));
            setY(centeredYBelowBossBar());
        }

        float x = getX();
        float y = getY();
        float centerY = y + V1_HEIGHT * 0.5F;
        HudKit.panel(matrix, x, y + V1_BACKGROUND_INSET_Y, width, V1_HEIGHT - 2.0F * V1_BACKGROUND_INSET_Y, 3.5F, 0, 0.0F);
        float cx = x + V1_PAD;
        HudKit.icon(context, HudKit.LOGO, cx, centerY - V1_LOGO_H * 0.5F, V1_LOGO_W, V1_LOGO_H, HudKit.accent());
        cx += V1_LOGO_W + 2.5F;
        if (showBrandText) {
            drawBrandGradientText(matrix, brandFont, cx, y, V1_HEIGHT, HudKit.TEXT_BRAND, HudKit.accent());
            cx += brandTextWidth + V1_GAP;
            HudKit.rect(matrix, cx, centerY - 3.0F, 0.5F, 6.0F, 0.0F, 0x17EDF2FC);
            cx += 0.5F + V1_GAP;
        }
        HudKit.iconCenter(context, HudKit.USER, cx + V1_ICON * 0.5F, centerY, V1_ICON, HudKit.accent());
        HudStyle.text(matrix, brandFont, user, cx + V1_ICON + 1.5F, y, V1_HEIGHT, HudKit.TEXT_BRAND);
        cx = x + V1_PAD + brandWidth;
        if (classicMetrics.isEmpty()) return;
        cx += V1_GAP;
        HudKit.rect(matrix, cx, centerY - 3.0F, 0.5F, 6.0F, 0.0F, 0x17EDF2FC);
        cx += 0.5F;
        for (int i = 0; i < classicMetrics.size(); i++) {
            ClassicMetric metric = classicMetrics.get(i);
            cx += V1_GAP;
            HudKit.iconCenter(context, metric.icon, cx + V1_ICON * 0.5F, centerY, V1_ICON, HudKit.accent());
            float textX = cx + V1_ICON + 1.5F;
            textX += HudStyle.text(matrix, valueFont, metric.value, textX, y, V1_HEIGHT, HudKit.TEXT_BRAND) + 1.5F;
            HudStyle.text(matrix, unitFont, metric.label, textX, y + 0.5F, V1_HEIGHT, HudKit.MUTED_SOFT);
            cx += classicWidths[i];
        }
    }

    private void number(int slot, String icon, int value, String label) {
        if (classicSlots[slot] == null || lastNumbers[slot] != value) {
            classicSlots[slot] = new ClassicMetric(icon, Integer.toString(value), label);
            lastNumbers[slot] = value;
        }
        classicMetrics.add(classicSlots[slot]);
    }

    private void metric(int slot, String icon, String value, String label) {
        if (classicSlots[slot] == null || !classicSlots[slot].value.equals(value)) {
            classicSlots[slot] = new ClassicMetric(icon, value, label);
        }
        classicMetrics.add(classicSlots[slot]);
    }

    private String coordinates(BlockPos pos) {
        if (lastPosition == null || lastX != pos.getX() || lastY != pos.getY() || lastZ != pos.getZ()) {
            lastX = pos.getX();
            lastY = pos.getY();
            lastZ = pos.getZ();
            lastPosition = lastX + " " + lastY + " " + lastZ;
        }
        return lastPosition;
    }

    private void refreshClassicMetrics(Hud hud) {
        classicMetrics.clear();
        if (hud.watermarkMetrics.isSelected("FPS")) number(0, HudKit.MICROCHIP, fpsCount, "fps");
        if (hud.watermarkMetrics.isSelected("PING")) number(1, HudKit.WIFI, ping(), "ms");
        if (hud.watermarkMetrics.isSelected("TPS")) {
            number(2, HudKit.DATABASE, Math.round(ServerUtil.TPS), "tps");
        }
        if (hud.watermarkMetrics.isSelected("TIME")) metric(3, HudKit.CLOCK_COMPACT, cachedTime, "time");
        if (mc.player != null && hud.watermarkMetrics.isSelected("COORDS")) {
            BlockPos pos = mc.player.getBlockPos();
            metric(4, HudKit.USER, coordinates(pos), "xyz");
        }
        if (mc.player != null && hud.watermarkMetrics.isSelected("BPS")) {
            float speed = (float) (MovingUtil.getSpeedSqrt(mc.player) * 20.0F);
            if (speed != cachedSpeed) {
                cachedSpeed = speed;
                cachedSpeedText = String.format(Locale.ROOT, "%.1f", speed);
            }
            metric(5, HudKit.RUNNING, cachedSpeedText, "b/s");
        }
    }

    private static float compactWidth(ClassicMetric metric, FontRenderer valueFont, FontRenderer unitFont) {
        return V1_ICON + 1.5F + HudKit.width(valueFont, metric.value) + 1.5F + HudKit.width(unitFont, metric.label);
    }

    private static void drawBrandGradientText(MatrixStack matrix, FontRenderer font,
                                              float x, float top, float boxHeight, int baseColor, int accentColor) {
        String text = BRAND;
        float baseline = HudStyle.textY(font, text, top, boxHeight);
        float start = x - font.getStringBounds(text).x();
        float totalWidth = Math.max(1.0F, font.getStringWidth(text));
        double time = System.nanoTime() / 1_000_000_000.0D;
        float advance = 0.0F;
        for (int i = 0; i < text.length(); i++) {
            String glyph = BRAND_LETTERS[i];
            float glyphWidth = font.getStringWidth(glyph);
            float pos = (advance + glyphWidth * 0.5F) / totalWidth;
            float wave = 0.5F + 0.5F * (float) Math.sin(time * 5.4D - pos * Math.PI * 1.7D);
            wave = wave * wave * (3.0F - 2.0F * wave);
            int color = ColorUtil.overCol(baseColor, accentColor, wave);
            font.drawString(matrix, glyph, start + advance, baseline, color);
            advance += glyphWidth;
        }
    }

    private record ClassicMetric(String icon, String value, String label) {
    }

    private record Metric(String icon, String value, String label, float width) {
        Metric(String icon, String value, String label) {
            this(icon, value, label.isEmpty() ? "" : " " + label,
                    10 + offset(icon, value) + HudKit.width(HudKit.font(13), value)
                            + (label.isEmpty() ? 0 : HudKit.width(HudKit.font(13), " " + label)));
        }

        static float offset(String icon, String value) {
            if (icon.isEmpty()) return 0;
            float size = icon.equals("head") ? 10 : icon.equals(HudKit.LOGO) ? 13 : 6.5F;
            return size + (value.isEmpty() ? 0 : 4);
        }

    }
}
