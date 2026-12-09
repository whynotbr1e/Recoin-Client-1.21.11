package ru.recoin.implement.screens.menu.casino;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.core.Main;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.mixins.DrawContextAccessor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public final class CasinoPanel {
    private static final String[] GAMES_RU = {"Апгрейд", "Кейсы", "Склад", "Ракетка", "Скачки", "Новый год", "Затмение"};
    private static final String[] GAMES_EN = {"Upgrade", "Cases", "Inventory", "Crash", "Racing", "New Year", "Eclipse"};
    private static final int UPGRADE = 0, CASES = 1, STORE = 2, ROCKET = 3, RACE = 4, NEW_YEAR_TAB = 5, ECLIPSE_TAB = 6;
    private static final int YELLOW = 0xFFFFD21F;
    private static final int YELLOW_DIM = 0xFF8C7414;
    private static final int FLAME = 0xFFE5452B;
    private static final int INK = 0xFF19150A;
    private static final int CARD = 0xC8121317;
    private static final int WELL = 0xFF0E0F12;
    private static final int CELL_BG = 0xFF16171C;
    private static final int LINE = 0x16FFFFFF;
    private static final int GOLD = 0xFFFFC94D;
    private static final int GOLD_LIGHT = 0xFFFFE08A;
    private static final int GREEN = 0xFF4CD964;
    private static final int RED = 0xFFFF5A5F;
    private static final float GAP = 6.0F;
    private static final float CONTROL_H = 24.0F;
    private static final float RADIUS = 7.0F;

    private static final ItemStack[] HORSE_ICONS = {
            new ItemStack(Items.SADDLE), new ItemStack(Items.LEATHER_HORSE_ARMOR), new ItemStack(Items.IRON_HORSE_ARMOR),
            new ItemStack(Items.GOLDEN_HORSE_ARMOR), new ItemStack(Items.DIAMOND_HORSE_ARMOR)};
    private static final String[] HORSE_NAMES = {"Гнедой", "Буран", "Стальной", "Золотце", "Алмазный"};
    private static final String[] HORSE_NAMES_EN = {"Bay", "Blizzard", "Steel", "Goldie", "Diamond"};
    private static final float[] HORSE_ODDS = {2.0F, 3.0F, 4.0F, 6.0F, 10.0F};
    private static final int[] HORSE_COLORS = {0xFFC08A5A, 0xFFE0A06A, 0xFFC8D0DA, 0xFFFFC94D, 0xFF5CE6E0};
    private static final float RACE_SECONDS = 6.0F;

    private static final float UPGRADE_SECONDS = 4.0F;
    private static final float UPGRADE_EDGE = 1.5F;
    private static final float UPGRADE_MIN_CHANCE = 0.15F;
    private static final float UPGRADE_MAX_CHANCE = 0.97F;
    private static final float[] MULTIPLIERS = {1.5F, 2.0F, 3.0F, 5.0F, 10.0F};

    private static final float COSMETIC_CHANCE = 0.06F;
    private static final float ECLIPSE_CHANCE = 0.04F;
    private static final int ECLIPSE_COLOR = 0xFFE11CFF;
    private static final Prize[] NEW_YEAR = buildPrizes(NewYearCollection.ITEMS, new ItemStack(Items.SNOWBALL), 0xFF5CE6E0);
    private static final Prize[] ECLIPSE = buildPrizes(EclipseCollection.ITEMS, new ItemStack(Items.ENDER_PEARL), ECLIPSE_COLOR);

    private static final int STRIP = 60;
    private static final int STRIP_RESULT = 52;
    private static final float CELL = 48.0F;
    private static final float SPIN_SECONDS = 5.2F;
    private static final int CASES_PER_PAGE = 4;

    private static final String[] TAB_KEYS = buildKeys("tab:", GAMES_RU.length);
    private static final String[] HORSE_KEYS = buildKeys("horse:", HORSE_NAMES.length);
    private static final String[] MULT_KEYS = buildKeys("mult:", MULTIPLIERS.length);
    private static final String[] CASE_KEYS = buildKeys("case:", CasinoItems.CASES.size());
    private static final String[] MULT_LABELS = buildMultLabels();
    private static final List<String> INV_KEYS = new ArrayList<>();
    private static final List<String> TGT_KEYS = new ArrayList<>();

    private final Random random = new Random();
    private final Map<String, Rect> buttons = new LinkedHashMap<>();
    private final Map<String, Float> hover = new LinkedHashMap<>();
    private long cachedAboveFrom = -1L;
    private List<CasinoItems.CasinoItem> cachedAbove = List.of();
    private Rect panel;
    private final MenuStyle.PageFade pageFade = new MenuStyle.PageFade();
    private int game;
    private long bet = 100;
    private String status;
    private int statusColor = MenuStyle.MUTED;
    private long lastFrame;
    private float blend;

    private int horse = -1;
    private boolean racing;
    private long raceStart;
    private final float[] finish = new float[5];
    private final float[] wobble = new float[5];
    private int raceWinner = -1;
    private long raceBet;

    private final Spinner[] cases = buildCaseSpinners();
    private final Spinner newYear = new Spinner(NEW_YEAR);
    private final Spinner eclipse = new Spinner(ECLIPSE);
    private int selectedCase = 1;
    private int casePage;

    private int selectedInv = -1;
    private String targetId;
    private int invPage;
    private int targetPage;
    private int targetPerPage = 1;
    private int storePage;
    private List<CasinoItems.CasinoItem> targets = List.of();
    private CasinoItems.CasinoItem hovered;
    private boolean balanceMode;
    private boolean upgrading;
    private boolean upgradeBalance;
    private long upgradeStart;
    private float upgradeAngle;
    private boolean upgradeWin;
    private int upgradeIndex;
    private long upgradeFromValue;
    private CasinoItems.CasinoItem upgradeFrom;
    private CasinoItems.CasinoItem upgradeTarget;
    private float upgradeChanceValue;

    private boolean rocketRunning;
    private boolean rocketCrashed;
    private long rocketStart;
    private float rocketPoint;
    private float rocketCashed;
    private float rocketShown = 1.0F;
    private long rocketBet;

    public void open() {
        hover.clear();
        lastFrame = 0L;
    }

    private boolean busy() {
        for (Spinner spinner : cases) if (spinner.spinning) return true;
        return racing || newYear.spinning || eclipse.spinning || rocketRunning || upgrading;
    }


    public void render(DrawContext context, MatrixStack matrix, float x, float y, float width, float height, int mouseX, int mouseY) {
        panel = new Rect(x, y, width, height);
        long now = System.nanoTime();
        float elapsed = lastFrame == 0L ? 1.0F / 60.0F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
        lastFrame = now;
        blend = 1.0F - (float) Math.exp(-elapsed / 0.05F);
        buttons.clear();

        float left = x + 6;
        float right = x + width - 6;
        float cursor = y + 2;

        boolean russian = MenuDescriptionLocalizer.isRussian();
        String[] games = russian ? GAMES_RU : GAMES_EN;
        float headCy = cursor + 12;
        chevron(matrix, left + 9, headCy - 3, 12, 6, 2.2F, true, YELLOW);
        chevron(matrix, left + 9, headCy + 3.5F, 12, 6, 2.2F, true, YELLOW_DIM);
        FontRenderer titleFont = medium(13.0F);
        String headerTitle = russian ? "КАЗИНО" : "CASINO";
        centeredY(matrix, titleFont, headerTitle, left + 21, headCy, MenuStyle.TEXT);
        float statsX = left + 27 + titleFont.getStringWidth(headerTitle);
        centeredY(matrix, font(9.0F),
                (russian ? "игр " : "games ") + CasinoWallet.rounds() + (russian ? "  ·  рекорд " : "  ·  best ") + format(CasinoWallet.biggestWin()),
                statsX, headCy + 0.5F, MenuStyle.MUTED);
        String balance = format(CasinoWallet.balance());
        FontRenderer balanceFont = medium(10.5F);
        float pillW = balanceFont.getStringWidth(balance) + 30;
        float pillX = right - pillW;
        MenuStyle.fill(matrix, pillX, headCy - 11, pillW, 22, 11, WELL);
        MenuStyle.outline(matrix, pillX, headCy - 11, pillW, 22, 11, 0.6F, ColorUtil.multAlpha(GOLD, 0.35F));
        coin(matrix, pillX + 12, headCy, 5.0F);
        centeredY(matrix, balanceFont, balance, pillX + 22, headCy, GOLD_LIGHT);
        cursor += 28;

        Rect tabs = new Rect(left, cursor, right - left, 26);
        MenuStyle.fill(matrix, tabs.x, tabs.y, tabs.width, tabs.height, 13, WELL);
        float tabW = (tabs.width - 4) / games.length;
        for (int i = 0; i < games.length; i++) {
            Rect tab = new Rect(tabs.x + 2 + i * tabW, tabs.y + 2, tabW, tabs.height - 4);
            String tabKey = TAB_KEYS[i];
            buttons.put(tabKey, tab);
            boolean selected = game == i;
            if (selected) MenuStyle.fill(matrix, tab.x, tab.y, tab.width, tab.height, 11, YELLOW);
            else drawHover(matrix, tabKey, tab, mouseX, mouseY, 11);
            String label = games[i] + (i == NEW_YEAR_TAB || i == ECLIPSE_TAB ? " " + CasinoWallet.spinsLeft() + "/" + CasinoWallet.DAILY_SPINS
                    : i == STORE && !CasinoWallet.inventory().isEmpty() ? " " + CasinoWallet.inventory().size() : "");
            centered(matrix, medium(9.0F), fit(label, tab.width - 6, 9.0F), tab.x + tab.width / 2, tab.y + tab.height / 2,
                    selected ? INK : MenuStyle.MUTED);
        }
        cursor += 26 + GAP;

        if (game == RACE || game == ROCKET) {
            Rect bar = new Rect(left, cursor, right - left, CONTROL_H + 10);
            card(matrix, bar);
            drawBetControls(matrix, bar, mouseX, mouseY);
            cursor += bar.height + GAP;
        }

        Rect area = new Rect(left, cursor, right - left, y + height - 20 - cursor);
        if (game != UPGRADE) card(matrix, area);
        hovered = null;
        for (int i = 0; i < cases.length; i++) if (cases[i].update()) finishCase(i);
        if (upgrading && (System.nanoTime() - upgradeStart) / 1.0E9F >= UPGRADE_SECONDS) finishUpgrade();
        pageFade.render(game, () -> {
            switch (game) {
                case RACE -> renderRace(context, matrix, area, mouseX, mouseY);
                case CASES -> renderCases(context, matrix, area, mouseX, mouseY);
                case UPGRADE -> renderUpgrade(context, matrix, area, mouseX, mouseY);
                case STORE -> renderStore(context, matrix, area, mouseX, mouseY);
                case ROCKET -> renderRocket(context, matrix, area, mouseX, mouseY);
                case ECLIPSE_TAB -> renderEclipse(context, matrix, area, mouseX, mouseY);
                default -> renderNewYear(context, matrix, area, mouseX, mouseY);
            }
        });

        boolean peek = game == UPGRADE && hovered != null;
        String line = peek ? hoverText(hovered) : status != null ? status : MenuKit.tr("Все коины ненастоящие и никуда не уходят.", "All coins are virtual and have no real value.");
        int lineColor = peek ? hovered.color() : statusColor;
        float statusY = y + height - 13;
        MenuStyle.fill(matrix, left + 2, statusY + 2, 4, 4, 2, lineColor);
        font(7.5F).drawString(matrix, fit(line, right - left - 14, 7.5F), left + 11, statusY, lineColor);
    }

    private void drawBetControls(MatrixStack matrix, Rect card, int mouseX, int mouseY) {
        boolean russian = MenuDescriptionLocalizer.isRussian();
        long balance = CasinoWallet.balance();
        bet = Math.max(1, Math.min(bet, Math.max(1, balance)));
        float cy = card.y + card.height / 2;
        medium(10.5F).drawString(matrix, russian ? "Ставка" : "Bet", card.x + 10, cy - 5.0F, MenuStyle.TEXT);

        String[][] after = {{"bet:+100", "+100"}, {"bet:+1000", russian ? "+1К" : "+1K"}, {"bet:half", "½"}, {"bet:double", "×2"}, {"bet:all", russian ? "Всё" : "Max"}};
        String[][] before = {{"bet:-1000", russian ? "-1К" : "-1K"}, {"bet:-100", "-100"}};
        float chip = 38;
        float valueW = 94;
        float total = (before.length + after.length) * (chip + 4) + valueW + 4;
        float bx = card.x + card.width - 6 - total;
        for (String[] b : before) bx += chip(matrix, b[0], b[1], bx, cy - CONTROL_H / 2, chip, mouseX, mouseY) + 4;
        MenuStyle.fill(matrix, bx, cy - CONTROL_H / 2, valueW, CONTROL_H, 6, WELL);
        MenuStyle.outline(matrix, bx, cy - CONTROL_H / 2, valueW, CONTROL_H, 6, 0.6F, ColorUtil.multAlpha(GOLD, 0.4F));
        coin(matrix, bx + 11, cy, 4.5F);
        centered(matrix, medium(10), format(bet), bx + valueW / 2 + 5, cy, GOLD_LIGHT);
        bx += valueW + 4;
        for (String[] b : after) bx += chip(matrix, b[0], b[1], bx, cy - CONTROL_H / 2, chip, mouseX, mouseY) + 4;
    }


    private void renderRace(DrawContext context, MatrixStack matrix, Rect area, int mouseX, int mouseY) {
        float t = racing ? (System.nanoTime() - raceStart) / 1.0E9F : 0.0F;
        if (racing && t > maxFinish() + 0.5F) finishRace();
        float top = area.y + 10;
        float bottom = area.y + area.height - 44;
        float laneGap = 4;
        float laneH = (bottom - top - laneGap * 4) / 5.0F;
        float nameW = 96;
        float trackLeft = area.x + 10 + nameW + 8;
        float trackRight = area.x + area.width - 20;

        for (int i = 0; i < 5; i++) {
            float ly = top + i * (laneH + laneGap);
            Rect lane = new Rect(area.x + 10, ly, area.width - 20, laneH);
            String horseKey = HORSE_KEYS[i];
            buttons.put(horseKey, lane);
            boolean picked = horse == i;
            MenuStyle.fill(matrix, lane.x, lane.y, lane.width, lane.height, 6, picked ? ColorUtil.multAlpha(HORSE_COLORS[i], 0.14F) : CELL_BG);
            if (picked) MenuStyle.outline(matrix, lane.x, lane.y, lane.width, lane.height, 6, 0.9F, YELLOW);
            else if (!busy()) drawHover(matrix, horseKey, lane, mouseX, mouseY, 6);
            float cy = ly + laneH / 2;
            MenuStyle.fill(matrix, lane.x + 6, cy - 7, 14, 14, 4, ColorUtil.multAlpha(HORSE_COLORS[i], 0.22F));
            centered(matrix, medium(8), String.valueOf(i + 1), lane.x + 13, cy, HORSE_COLORS[i]);
            medium(9).drawString(matrix, horseName(i), lane.x + 26, cy - 8, MenuStyle.TEXT);
            font(7.5F).drawString(matrix, "×" + trim(HORSE_ODDS[i]), lane.x + 26, cy + 2, HORSE_COLORS[i]);
            for (float dx = trackLeft; dx < trackRight - 4; dx += 9) {
                MenuStyle.fill(matrix, dx, cy - 0.4F, 4, 0.8F, 0.4F, 0x1EFFFFFF);
            }
        }
        int cells = Math.max(4, Math.round((bottom - top) / 4));
        float cellH = (bottom - top) / cells;
        for (int i = 0; i < cells; i++) {
            MenuStyle.fill(matrix, trackRight + (i % 2) * 3, top + i * cellH, 3, cellH, 0, 0xD0FFFFFF);
            MenuStyle.fill(matrix, trackRight + ((i + 1) % 2) * 3, top + i * cellH, 3, cellH, 0, 0xD0202228);
        }
        for (int i = 0; i < 5; i++) {
            float ly = top + i * (laneH + laneGap);
            float progress = racing || raceWinner >= 0 ? horseProgress(i, racing ? t : 99.0F) : 0.0F;
            float hx = trackLeft + (trackRight - trackLeft - 18) * progress;
            float bounce = racing ? Math.abs(MathHelper.sin(t * 14.0F + wobble[i] * 5.0F)) * 2.0F : 0.0F;
            if (racing && progress > 0.02F && progress < 1.0F) {
                for (int d = 1; d <= 3; d++) {
                    MenuStyle.fill(matrix, hx - d * 6, ly + laneH / 2 + 4 - d, 3, 3, 1.5F, ColorUtil.multAlpha(0xFFC8B08A, 0.4F / d));
                }
            }
            Render2DUtil.onRender(context);
            context.drawItem(HORSE_ICONS[i], Math.round(hx), Math.round(ly + laneH / 2 - 8 - bounce));
            if (raceWinner == i && !racing) {
                String win = MenuKit.tr("ПОБЕДА", "WIN");
                FontRenderer f = medium(8);
                MenuStyle.fill(matrix, hx - f.getStringWidth(win) - 12, ly + laneH / 2 - 6, f.getStringWidth(win) + 8, 12, 4, YELLOW);
                centered(matrix, f, win, hx - f.getStringWidth(win) / 2 - 8, ly + laneH / 2, INK);
            }
        }
        String label = racing ? MenuKit.tr("Забег идёт...", "Race in progress...") : horse < 0 ? MenuKit.tr("Выбери лошадь", "Pick a horse") : MenuKit.tr("Старт · ", "Start · ") + horseName(horse);
        actionButton(matrix, "race:start", label, area, !racing && horse >= 0, mouseX, mouseY);
    }

    private static String horseName(int index) {
        return MenuKit.tr(HORSE_NAMES[index], HORSE_NAMES_EN[index]);
    }

    private float maxFinish() {
        float max = 0.0F;
        for (float f : finish) max = Math.max(max, f);
        return max;
    }

    private float horseProgress(int i, float t) {
        float raw = MathHelper.clamp(t / finish[i], 0.0F, 1.0F);
        float surge = MathHelper.sin(t * 1.7F + wobble[i] * 6.0F) * 0.035F * raw * (1.0F - raw) * 4.0F;
        return MathHelper.clamp(raw + surge, 0.0F, 1.0F);
    }

    private void startRace() {
        if (horse < 0 || busy()) return;
        if (!CasinoWallet.bet(bet)) {
            say(MenuKit.tr("Недостаточно коинов", "Not enough coins"), RED);
            return;
        }
        raceBet = bet;
        float total = 0.0F;
        float[] weights = new float[5];
        for (int i = 0; i < 5; i++) {
            weights[i] = (i == horse ? 2.2F : 1.0F) / HORSE_ODDS[i];
            total += weights[i];
        }
        float roll = random.nextFloat() * total;
        raceWinner = 4;
        for (int i = 0; i < 5; i++) {
            roll -= weights[i];
            if (roll <= 0) {
                raceWinner = i;
                break;
            }
        }
        for (int i = 0; i < 5; i++) {
            finish[i] = i == raceWinner ? RACE_SECONDS - 0.6F + random.nextFloat() * 0.3F : RACE_SECONDS + random.nextFloat() * 1.1F;
            wobble[i] = random.nextFloat();
        }
        raceStart = System.nanoTime();
        racing = true;
        say(MenuKit.tr("Забег начался! Ставка " + format(bet) + " на " + horseName(horse),
                "Race started! Bet " + format(bet) + " on " + horseName(horse)), MenuStyle.MUTED);
    }

    private void finishRace() {
        racing = false;
        if (raceWinner == horse) {
            long win = Math.round(raceBet * HORSE_ODDS[horse]);
            CasinoWallet.pay(win);
            say(MenuKit.tr("Победил " + horseName(raceWinner) + "! Выигрыш " + format(win),
                    horseName(raceWinner) + " won! Payout " + format(win)), GREEN);
        } else {
            say(MenuKit.tr("Победил " + horseName(raceWinner) + ". Ставка сгорела",
                    horseName(raceWinner) + " won. Bet lost"), RED);
        }
    }



    private Spinner[] buildCaseSpinners() {
        Spinner[] spinners = new Spinner[CasinoItems.CASES.size()];
        for (int c = 0; c < spinners.length; c++) {
            CasinoItems.Case box = CasinoItems.CASES.get(c);
            Prize[] table = new Prize[box.items().size()];
            for (int i = 0; i < table.length; i++) {
                CasinoItems.CasinoItem item = box.items().get(i);
                table[i] = new Prize(item.icon(), item.name(), item.color(), 0, null, item, box.weights()[i]);
            }
            spinners[c] = new Spinner(table);
        }
        return spinners;
    }

    private void renderCases(DrawContext context, MatrixStack matrix, Rect area, int mouseX, int mouseY) {
        float tileY = area.y + 8;
        float tileH = 70;
        int total = CasinoItems.CASES.size();
        int pages = (total + CASES_PER_PAGE - 1) / CASES_PER_PAGE;
        casePage = MathHelper.clamp(casePage, 0, pages - 1);
        float arrow = pages > 1 ? 16 : 0;
        float rowX = area.x + 8 + arrow;
        float tileW = (area.width - 16 - arrow * 2 - (CASES_PER_PAGE - 1) * 6) / CASES_PER_PAGE;
        if (pages > 1) {
            caseArrow(matrix, "cpage:-1", new Rect(area.x + 8, tileY, 12, tileH), false, casePage > 0, mouseX, mouseY);
            caseArrow(matrix, "cpage:1", new Rect(area.x + area.width - 20, tileY, 12, tileH), true, casePage < pages - 1, mouseX, mouseY);
        }
        for (int slot = 0; slot < CASES_PER_PAGE; slot++) {
            int i = casePage * CASES_PER_PAGE + slot;
            if (i >= total) break;
            CasinoItems.Case box = CasinoItems.CASES.get(i);
            int tone = box.items().get(box.items().size() - 1).color();
            Rect r = new Rect(rowX + slot * (tileW + 6), tileY, tileW, tileH);
            String caseKey = CASE_KEYS[i];
            buttons.put(caseKey, r);
            boolean picked = selectedCase == i;
            MenuStyle.fill(matrix, r.x, r.y, r.width, r.height, 6, CELL_BG);
            MenuStyle.gradient(matrix, r.x, r.y, r.width, r.height, 6, ColorUtil.multAlpha(tone, 0.0F), ColorUtil.multAlpha(tone, picked ? 0.2F : 0.09F));
            MenuStyle.outline(matrix, r.x, r.y, r.width, r.height, 6, picked ? 1.0F : 0.6F, picked ? YELLOW : LINE);
            if (!picked && !busy()) drawHover(matrix, caseKey, r, mouseX, mouseY, 6);
            float iconCy = r.y + 24;
            glow(matrix, r.x + r.width / 2, iconCy, 20, tone);
            bigItem(context, box.icon(), r.x + r.width / 2, iconCy, 2.0F);
            centered(matrix, medium(9), fit(box.name(), r.width - 8, 9), r.x + r.width / 2, r.y + 47,
                    picked ? MenuStyle.TEXT : MenuStyle.MUTED);
            String price = format(box.price());
            FontRenderer pf = medium(7.5F);
            float pw = pf.getStringWidth(price) + 18;
            float px = r.x + (r.width - pw) / 2;
            MenuStyle.fill(matrix, px, r.y + 54, pw, 12, 6, WELL);
            coin(matrix, px + 7, r.y + 60, 3.0F);
            centeredY(matrix, pf, price, px + 12, r.y + 60, GOLD_LIGHT);
        }

        Spinner spinner = cases[selectedCase];
        CasinoItems.Case box = CasinoItems.CASES.get(selectedCase);
        float stripY = tileY + tileH + 8;
        drawStrip(context, matrix, spinner, area, stripY);

        float rowY = stripY + 68;
        font(7.5F).drawString(matrix, hovered != null ? hoverText(hovered) : MenuKit.tr("Содержимое кейса", "Case contents"), area.x + 10, rowY,
                hovered != null ? hovered.color() : MenuStyle.MUTED);
        int items = box.items().size();
        float cellW = (area.width - 16 - (items - 1) * 4) / items;
        for (int i = 0; i < items; i++) {
            CasinoItems.CasinoItem item = box.items().get(i);
            Rect r = new Rect(area.x + 8 + i * (cellW + 4), rowY + 11, cellW, 36);
            itemCell(context, matrix, null, item, r, false, mouseX, mouseY, shortFormat(item.value()));
            centered(matrix, font(6.5F), percent(box.chance(i)), r.x + r.width / 2, r.y + r.height + 6, MenuStyle.MUTED);
        }

        boolean affordable = CasinoWallet.balance() >= box.price();
        String label = spinner.spinning ? MenuKit.tr("Открывается...", "Opening...") : affordable ? MenuKit.tr("Открыть за ", "Open for ") + format(box.price()) : MenuKit.tr("Не хватает коинов", "Not enough coins");
        actionButton(matrix, "case:open", label, area, !busy() && affordable, mouseX, mouseY);
    }

    private void caseArrow(MatrixStack matrix, String key, Rect r, boolean next, boolean enabled, int mx, int my) {
        if (enabled) buttons.put(key, r);
        MenuStyle.fill(matrix, r.x, r.y, r.width, r.height, 4, WELL);
        if (enabled) drawHover(matrix, key, r, mx, my, 4);
        centered(matrix, medium(9), next ? ">" : "<", r.x + r.width / 2, r.y + r.height / 2, enabled ? YELLOW : MenuStyle.MUTED);
    }

    private void openCase() {
        if (busy()) return;
        CasinoItems.Case box = CasinoItems.CASES.get(selectedCase);
        if (!CasinoWallet.bet(box.price())) {
            say(MenuKit.tr("Недостаточно коинов", "Not enough coins"), RED);
            return;
        }
        cases[selectedCase].spin(random, rollWeighted(cases[selectedCase].table), 0.0F);
        say(MenuKit.tr("Открываем «" + box.name() + "»...", "Opening \"" + box.name() + "\"..."), MenuStyle.MUTED);
    }

    private void finishCase(int index) {
        CasinoItems.CasinoItem item = cases[index].table[cases[index].result].item;
        CasinoWallet.addItem(item.id());
        say(MenuKit.tr("Выпало: " + item.name() + " · " + format(item.value()) + " — лежит на Складе",
                "Won: " + item.name() + " · " + format(item.value()) + " — added to Inventory"), item.color());
    }


    private void renderStore(DrawContext context, MatrixStack matrix, Rect area, int mouseX, int mouseY) {
        List<String> inv = CasinoWallet.inventory();
        if (selectedInv >= inv.size()) selectedInv = -1;
        long total = 0;
        for (String id : inv) total += CasinoItems.byId(id).value();

        Rect grid = new Rect(area.x + 8, area.y + 26, area.width - 16, area.height - 26 - 42);
        float cellW = 42, cellH = 40, gap = 4;
        int cols = Math.max(1, (int) ((grid.width + gap) / (cellW + gap)));
        int rows = Math.max(1, (int) ((grid.height + gap) / (cellH + gap)));
        cellW = (grid.width - (cols - 1) * gap) / cols;
        int perPage = cols * rows;
        int pages = Math.max(1, (inv.size() + perPage - 1) / perPage);
        storePage = MathHelper.clamp(storePage, 0, pages - 1);
        pager(matrix, "store", storePage, pages, area.x + area.width - 8, area.y + 13, mouseX, mouseY);

        if (inv.isEmpty()) {
            chevron(matrix, grid.x + grid.width / 2, grid.y + grid.height / 2 - 22, 18, 9, 3.0F, false, YELLOW_DIM);
            centered(matrix, medium(10), MenuKit.tr("Склад пуст", "Inventory is empty"), grid.x + grid.width / 2, grid.y + grid.height / 2 - 4, MenuStyle.TEXT);
            centered(matrix, font(7.5F), MenuKit.tr("Всё, что выпадет из кейсов, попадает сюда", "Everything you unbox from cases appears here"),
                    grid.x + grid.width / 2, grid.y + grid.height / 2 + 10, MenuStyle.MUTED);
        }
        for (int slot = 0; slot < perPage; slot++) {
            int index = storePage * perPage + slot;
            if (index >= inv.size()) break;
            Rect r = new Rect(grid.x + (slot % cols) * (cellW + gap), grid.y + (slot / cols) * (cellH + gap), cellW, cellH);
            CasinoItems.CasinoItem item = CasinoItems.byId(inv.get(index));
            itemCell(context, matrix, indexedKey(INV_KEYS, "inv:", index), item, r, index == selectedInv, mouseX, mouseY, shortFormat(item.value()));
        }

        sectionTitle(matrix, area.x + 10, area.y + 13, hovered != null ? hoverText(hovered)
                        : MenuKit.tr("Склад · " + inv.size() + " шт. · " + format(total), "Inventory · " + inv.size() + " items · " + format(total)),
                hovered != null ? hovered.color() : MenuStyle.TEXT, area.width - 90);

        CasinoItems.CasinoItem selected = selectedInv >= 0 ? CasinoItems.byId(inv.get(selectedInv)) : null;
        boolean free = !busy();
        buttonRow(matrix, area, new String[]{"store:sell", "store:upgrade", "store:all"},
                new String[]{selected != null ? MenuKit.tr("Продать · ", "Sell · ") + format(selected.value()) : MenuKit.tr("Выбери предмет", "Select an item"),
                        MenuKit.tr("В апгрейд", "To upgrade"), MenuKit.tr("Продать всё · ", "Sell all · ") + format(total)},
                new boolean[]{free && selected != null, free && selected != null, free && !inv.isEmpty()}, mouseX, mouseY);
    }

    private void sellSelected() {
        if (busy() || selectedInv < 0) return;
        String id = CasinoWallet.inventory().get(selectedInv);
        long coins = CasinoWallet.sell(selectedInv);
        selectedInv = -1;
        if (coins > 0) say(MenuKit.tr("Продано: ", "Sold: ") + CasinoItems.byId(id).name() + " · +" + format(coins), GREEN);
    }


    private static float upgradeChance(long from, long to) {
        return MathHelper.clamp(UPGRADE_EDGE * from / (float) to, UPGRADE_MIN_CHANCE, UPGRADE_MAX_CHANCE);
    }

    private long upgradeSourceValue(CasinoItems.CasinoItem from) {
        if (upgrading) return upgradeFromValue;
        if (balanceMode) return bet;
        return from != null ? from.value() : 0L;
    }

    private void renderUpgrade(DrawContext context, MatrixStack matrix, Rect area, int mouseX, int mouseY) {
        List<String> inv = CasinoWallet.inventory();
        if (selectedInv >= inv.size()) selectedInv = -1;
        if (balanceMode && !upgrading) bet = Math.max(1, Math.min(bet, Math.max(1, CasinoWallet.balance())));
        CasinoItems.CasinoItem from = upgrading ? upgradeFrom
                : !balanceMode && selectedInv >= 0 ? CasinoItems.byId(inv.get(selectedInv)) : null;
        long fromValue = upgradeSourceValue(from);
        targets = fromValue > 0 ? aboveCached(fromValue) : List.of();
        CasinoItems.CasinoItem to = upgradeTarget;
        if (to == null) for (CasinoItems.CasinoItem t : targets) if (t.id().equals(targetId)) to = t;
        if (to == null) targetId = null;
        boolean done = !upgrading && upgradeTarget != null;

        float topH = MathHelper.clamp(area.height * 0.44F, 92, 118);
        float gauge = topH;
        float cardW = (area.width - gauge - 16) / 2;
        Rect leftCard = new Rect(area.x, area.y, cardW, topH);
        Rect rightCard = new Rect(area.x + area.width - cardW, area.y, cardW, topH);
        float chance = upgrading || done ? upgradeChanceValue : fromValue > 0 && to != null ? upgradeChance(fromValue, to.value()) : 0.0F;

        card(matrix, leftCard);
        cardTitle(matrix, leftCard, balanceMode ? MenuKit.tr("Баланс для апгрейда", "Balance for upgrade") : MenuKit.tr("Ваш предмет", "Your item"));
        float iconCy = leftCard.y + topH * 0.4F;
        float lcx = leftCard.x + leftCard.width / 2;
        if (balanceMode) {
            long shown = upgrading ? upgradeFromValue : bet;
            glow(matrix, lcx, iconCy - 6, 22, GOLD);
            coin(matrix, lcx, iconCy - 9, 9.0F);
            centered(matrix, medium(12), format(shown), lcx, iconCy + 9, GOLD_LIGHT);
            float chipsW = Math.min(leftCard.width - 16, 140);
            segment(matrix, new String[]{"bet:-100", "bet:+100", "bet:half", "bet:double", "bet:all"},
                    new String[]{"-100", "+100", "½", "×2", MenuKit.tr("Всё", "Max")}, -1,
                    new Rect(lcx - chipsW / 2, iconCy + 19, chipsW, 13), !busy(), mouseX, mouseY);
        } else if (from != null) {
            showcase(context, matrix, from, lcx, iconCy);
        } else {
            placeholder(matrix, lcx, iconCy, false, inv.isEmpty() ? MenuKit.tr("Склад пуст — открой кейс", "Inventory empty — open a case") : MenuKit.tr("Выбери предмет снизу", "Pick an item below"));
        }
        segment(matrix, new String[]{"mode:item", "mode:balance"}, new String[]{MenuKit.tr("Предмет", "Item"), MenuKit.tr("Баланс", "Balance")}, balanceMode ? 1 : 0,
                new Rect(leftCard.x + 10, leftCard.y + topH - 21, leftCard.width - 20, 14), !busy(), mouseX, mouseY);

        card(matrix, rightCard);
        cardTitle(matrix, rightCard, MenuKit.tr("Прокачать до", "Upgrade to"));
        float rcx = rightCard.x + rightCard.width / 2;
        if (to != null) {
            showcase(context, matrix, to, rcx, iconCy);
            if (fromValue > 0) {
                String mult = "×" + String.format(Locale.ROOT, "%.1f", to.value() / (float) fromValue);
                FontRenderer mf = medium(7);
                float mw = mf.getStringWidth(mult) + 8;
                MenuStyle.fill(matrix, rightCard.x + rightCard.width - mw - 8, rightCard.y + 6, mw, 11, 3, ColorUtil.multAlpha(YELLOW, 0.16F));
                centered(matrix, mf, mult, rightCard.x + rightCard.width - mw / 2 - 8, rightCard.y + 11.5F, YELLOW);
            }
        } else {
            placeholder(matrix, rcx, iconCy, true, fromValue > 0 ? MenuKit.tr("Выбери цель или множитель", "Pick a target or multiplier") : MenuKit.tr("Сначала выбери, что ставить", "Choose what to bet first"));
        }
        int activeMult = -1;
        for (int i = 0; i < MULTIPLIERS.length; i++) {
            if (to != null && fromValue > 0 && to == pickByMultiplier(fromValue, MULTIPLIERS[i])) activeMult = i;
        }
        segment(matrix, MULT_KEYS, MULT_LABELS, activeMult,
                new Rect(rightCard.x + 10, rightCard.y + topH - 21, rightCard.width - 20, 14), !busy() && fromValue > 0, mouseX, mouseY);

        drawGauge(matrix, area.x + area.width / 2, area.y + topH / 2, topH / 2 - 1, chance, done);

        float buttonY = area.y + topH + 6;
        boolean ready = fromValue > 0 && to != null && (!balanceMode || CasinoWallet.balance() >= bet);
        boolean pickNew = done && upgradeWin && !upgradeBalance;
        String label = upgrading ? MenuKit.tr("Крутим...", "Spinning...") : pickNew ? MenuKit.tr("Выбери новую цель", "Pick a new target") : fromValue <= 0 ? (balanceMode ? MenuKit.tr("Пополни баланс", "Add balance") : MenuKit.tr("Выбери предмет", "Select an item"))
                : to == null ? MenuKit.tr("Выбери цель", "Select a target") : done ? MenuKit.tr("Ещё раз · ", "Again · ") + percent(upgradeChance(fromValue, to.value())) : MenuKit.tr("Улучшить", "Upgrade");
        float bw = gauge + 70;
        button(matrix, "up:go", label, area.x + (area.width - bw) / 2, buttonY, bw, !busy() && ready && !pickNew, mouseX, mouseY);

        float listY = buttonY + 24 + 6;
        float listH = area.y + area.height - listY;
        float listW = (area.width - 6) / 2;
        Rect invBox = new Rect(area.x, listY, listW, listH);
        Rect tgtBox = new Rect(area.x + listW + 6, listY, listW, listH);
        card(matrix, invBox);
        card(matrix, tgtBox);
        listHeader(matrix, invBox, MenuKit.tr("Мой склад", "My inventory"), inv.size());
        listHeader(matrix, tgtBox, MenuKit.tr("Прокачать до", "Upgrade to"), targets.size());

        List<CasinoItems.CasinoItem> own = new ArrayList<>();
        for (String id : inv) own.add(CasinoItems.byId(id));
        invPage = itemGrid(context, matrix, "inv:", own, invPage, invBox, balanceMode ? -1 : selectedInv, mouseX, mouseY);
        int targetIndex = to == null ? -1 : targets.indexOf(to);
        targetPage = itemGrid(context, matrix, "tgt:", targets, targetPage, tgtBox, targetIndex, mouseX, mouseY);
        if (own.isEmpty()) {
            centered(matrix, font(7.5F), MenuKit.tr("Пусто — открой кейс", "Empty — open a case"), invBox.x + invBox.width / 2, invBox.y + 18 + (invBox.height - 18) / 2, MenuStyle.MUTED);
        }
        if (fromValue <= 0) {
            centered(matrix, font(7.5F), MenuKit.tr("Тут появятся цели", "Targets will appear here"), tgtBox.x + tgtBox.width / 2, tgtBox.y + 18 + (tgtBox.height - 18) / 2, MenuStyle.MUTED);
        }
    }

    private void drawGauge(MatrixStack matrix, float cx, float cy, float r, float chance, boolean done) {
        MenuStyle.fill(matrix, cx - r, cy - r, r * 2, r * 2, r, CARD);
        MenuStyle.outline(matrix, cx - r, cy - r, r * 2, r * 2, r, 0.6F, LINE);
        float ring = r - 5;
        arc(matrix, cx, cy, ring, 0.0F, 360.0F, 7.0F, 0x1CFFFFFF, 0x1CFFFFFF);
        if (chance > 0.0F) {
            float half = chance * 180.0F;
            arc(matrix, cx, cy, ring, 180.0F - half, 180.0F, 7.0F, YELLOW, FLAME);
            arc(matrix, cx, cy, ring, 180.0F, 180.0F + half, 7.0F, FLAME, YELLOW);
        }
        int ticks = 60;
        DrawContext context = Render2DUtil.getActiveContext();
        Matrix4f m = matrix.peek().getPositionMatrix();
        QuadMesh ticksMesh = new QuadMesh(ticks);
        for (int k = 0; k < ticks; k++) {
            float a = k / (float) ticks * MathHelper.TAU;
            float d = ring - 11;
            float s = k % 5 == 0 ? 1.6F : 1.0F;
            ticksMesh.rect(m, cx + MathHelper.cos(a) * d - s / 2, cy + MathHelper.sin(a) * d - s / 2, s, s, 0x2AFFFFFF);
        }
        ticksMesh.submit(context);
        float inner = ring - 16;
        MenuStyle.fill(matrix, cx - inner, cy - inner, inner * 2, inner * 2, inner, WELL);

        int arrowColor = done ? (upgradeWin ? GREEN : RED) : YELLOW;
        float rad = (90.0F + upgradeAngle()) * MathHelper.RADIANS_PER_DEGREE;
        float cos = MathHelper.cos(rad), sin = MathHelper.sin(rad);
        float d0 = ring - 15.0F;
        float d1 = ring + 2.0F;
        QuadMesh arrowMesh = new QuadMesh(3);
        arrowMesh.segmentAA(m, cx + cos * d0, cy + sin * d0, cx + cos * d1, cy + sin * d1,
                (1.4F + 17.0F * 0.1F) * 0.5F, 0.7F, arrowColor, 0.75F);
        arrowMesh.submit(context);

        if (done) {
            centered(matrix, medium(11), upgradeWin ? MenuKit.tr("УСПЕХ", "WIN") : MenuKit.tr("МИМО", "MISS"), cx, cy - 4, upgradeWin ? GREEN : RED);
            centered(matrix, font(7), percent(chance), cx, cy + 9, MenuStyle.MUTED);
            return;
        }
        chevron(matrix, cx, cy - 15, 12, 6, 2.2F, true, chance > 0 ? YELLOW : YELLOW_DIM);
        centered(matrix, medium(14), percent(chance), cx, cy + 1, chance > 0 ? MenuStyle.TEXT : MenuStyle.MUTED);
        centered(matrix, font(6.5F), MenuKit.tr("шанс", "chance"), cx, cy + 13, MenuStyle.MUTED);
    }

    private List<CasinoItems.CasinoItem> aboveCached(long fromValue) {
        if (fromValue != cachedAboveFrom) {
            cachedAboveFrom = fromValue;
            cachedAbove = CasinoItems.above(fromValue);
        }
        return cachedAbove;
    }

    private CasinoItems.CasinoItem pickByMultiplier(long fromValue, float multiplier) {
        List<CasinoItems.CasinoItem> list = aboveCached(fromValue);
        if (list.isEmpty()) return null;
        double want = fromValue * (double) multiplier;
        for (CasinoItems.CasinoItem item : list) if (item.value() >= want) return item;
        return list.get(list.size() - 1);
    }

    private float upgradeAngle() {
        if (!upgrading) return upgradeAngle;
        float t = MathHelper.clamp((System.nanoTime() - upgradeStart) / 1.0E9F / UPGRADE_SECONDS, 0.0F, 1.0F);
        float total = 360.0F * 5 + upgradeAngle;
        return total * (1.0F - (float) Math.pow(1.0F - t, 4.0));
    }

    private void startUpgrade() {
        if (busy() || targetId == null) return;
        CasinoItems.CasinoItem to = CasinoItems.byId(targetId);
        if (to == null) return;
        long fromValue;
        if (balanceMode) {
            fromValue = bet;
            if (to.value() <= fromValue) return;
            if (!CasinoWallet.bet(bet)) {
                say(MenuKit.tr("Недостаточно коинов", "Not enough coins"), RED);
                return;
            }
            upgradeFrom = null;
        } else {
            if (selectedInv < 0) return;
            upgradeFrom = CasinoItems.byId(CasinoWallet.inventory().get(selectedInv));
            fromValue = upgradeFrom.value();
            if (to.value() <= fromValue) return;
        }
        float chance = upgradeChance(fromValue, to.value());
        float half = chance * 180.0F;
        upgradeBalance = balanceMode;
        upgradeFromValue = fromValue;
        upgradeChanceValue = chance;
        upgradeWin = random.nextFloat() < chance;
        upgradeAngle = upgradeWin ? (random.nextFloat() * 2.0F - 1.0F) * half * 0.9F
                : half + (360.0F - half * 2.0F) * (0.04F + random.nextFloat() * 0.92F);
        upgradeIndex = selectedInv;
        upgradeTarget = to;
        upgradeStart = System.nanoTime();
        upgrading = true;
        say(MenuKit.tr("Апгрейд: ", "Upgrade: ") + (balanceMode ? format(fromValue) + MenuKit.tr(" коинов", " coins") : upgradeFrom.name()) + " → " + to.name() + "...", MenuStyle.MUTED);
    }

    private void finishUpgrade() {
        upgrading = false;
        if (upgradeBalance) {
            if (upgradeWin) {
                CasinoWallet.addItem(upgradeTarget.id());
                say(MenuKit.tr("АПГРЕЙД! " + format(upgradeFromValue) + " → " + upgradeTarget.name() + " · лежит на Складе",
                        "UPGRADE! " + format(upgradeFromValue) + " → " + upgradeTarget.name() + " · added to Inventory"), GREEN);
            } else {
                say(MenuKit.tr("Мимо — " + format(upgradeFromValue) + " коинов сгорело",
                        "Missed — " + format(upgradeFromValue) + " coins lost"), RED);
            }
            return;
        }
        CasinoItems.CasinoItem from = CasinoItems.byId(CasinoWallet.inventory().get(upgradeIndex));
        if (upgradeWin) {
            CasinoWallet.replaceItem(upgradeIndex, upgradeTarget.id());
            selectedInv = upgradeIndex;
            say(MenuKit.tr("АПГРЕЙД! ", "UPGRADE! ") + from.name() + " → " + upgradeTarget.name() + " · " + format(upgradeTarget.value()), GREEN);
        } else {
            CasinoWallet.takeItem(upgradeIndex);
            selectedInv = -1;
            say(MenuKit.tr("Не повезло — " + from.name() + " сгорел", "Unlucky — " + from.name() + " was lost"), RED);
        }
    }

    private void resetUpgradeResult() {
        if (upgradeTarget != null && !upgrading) {
            targetId = upgradeWin && !upgradeBalance ? null : upgradeTarget.id();
            upgradeTarget = null;
        }
    }

    private void showcase(DrawContext context, MatrixStack matrix, CasinoItems.CasinoItem item, float cx, float cy) {
        glow(matrix, cx, cy - 4, 24, item.color());
        bigItem(context, item.icon(), cx, cy - 6, 2.2F);
        centered(matrix, medium(8.5F), fit(item.name(), 140, 8.5F), cx, cy + 18, MenuStyle.TEXT);
        String value = format(item.value());
        FontRenderer vf = medium(8);
        float vw = vf.getStringWidth(value) + 9;
        coin(matrix, cx - vw / 2 + 3, cy + 29, 3.0F);
        centeredY(matrix, vf, value, cx - vw / 2 + 9, cy + 29, GOLD_LIGHT);
    }

    private void placeholder(MatrixStack matrix, float cx, float cy, boolean up, String hint) {
        glow(matrix, cx, cy - 4, 22, YELLOW);
        float base = cy - 10;
        for (int i = 0; i < 3; i++) {
            int color = i == 1 ? YELLOW : ColorUtil.multAlpha(YELLOW, 0.4F);
            chevron(matrix, cx, base + (up ? (2 - i) : i) * 7 - 7, 18, 8, 3.2F, up, color);
        }
        centered(matrix, font(7), hint, cx, cy + 22, MenuStyle.MUTED);
    }

    private void cardTitle(MatrixStack matrix, Rect card, String title) {
        centered(matrix, medium(8.5F), title, card.x + card.width / 2, card.y + 12, MenuStyle.TEXT);
    }

    private void listHeader(MatrixStack matrix, Rect box, String title, int count) {
        MenuStyle.fill(matrix, box.x + 7, box.y + 5, 12, 12, 3, YELLOW);
        chevron(matrix, box.x + 13, box.y + 10, 6, 3, 1.4F, true, INK);
        chevron(matrix, box.x + 13, box.y + 13, 6, 3, 1.4F, true, INK);
        FontRenderer f = medium(8.5F);
        centeredY(matrix, f, title, box.x + 24, box.y + 11, MenuStyle.TEXT);
        centeredY(matrix, font(7), String.valueOf(count), box.x + 28 + f.getStringWidth(title), box.y + 11.5F, MenuStyle.MUTED);
    }

    private int itemGrid(DrawContext context, MatrixStack matrix, String prefix, List<CasinoItems.CasinoItem> items, int page,
                         Rect box, int selected, int mouseX, int mouseY) {
        Rect grid = new Rect(box.x + 6, box.y + 21, box.width - 12, box.height - 27);
        float gap = 4, cellH = 36;
        int cols = Math.max(1, (int) ((grid.width + gap) / (38 + gap)));
        float cellW = (grid.width - (cols - 1) * gap) / cols;
        int rows = Math.max(1, (int) ((grid.height + gap) / (cellH + gap)));
        int perPage = cols * rows;
        if (prefix.equals("tgt:")) targetPerPage = perPage;
        int pages = Math.max(1, (items.size() + perPage - 1) / perPage);
        page = MathHelper.clamp(page, 0, pages - 1);
        pager(matrix, prefix, page, pages, box.x + box.width - 6, box.y + 11, mouseX, mouseY);
        List<String> keyPool = prefix.equals("inv:") ? INV_KEYS : prefix.equals("tgt:") ? TGT_KEYS : null;
        for (int slot = 0; slot < perPage; slot++) {
            int index = page * perPage + slot;
            if (index >= items.size()) break;
            Rect r = new Rect(grid.x + (slot % cols) * (cellW + gap), grid.y + (slot / cols) * (cellH + gap), cellW, cellH);
            CasinoItems.CasinoItem item = items.get(index);
            String key = keyPool != null ? indexedKey(keyPool, prefix, index) : prefix + index;
            itemCell(context, matrix, key, item, r, index == selected, mouseX, mouseY, shortFormat(item.value()));
        }
        return page;
    }

    private void renderNewYear(DrawContext context, MatrixStack matrix, Rect area, int mouseX, int mouseY) {
        float stripY = area.y + 12;
        if (newYear.update()) finishSpin(newYear);
        drawStrip(context, matrix, newYear, area, stripY);

        float rowY = stripY + 76;
        sectionTitle(matrix, area.x + 10, rowY + 4, MenuKit.tr("Новогодняя коллекция  ", "New Year Collection  ") + NewYearCollection.unlockedCount() + "/" + NewYearCollection.ITEMS.size(),
                MenuStyle.TEXT, area.width - 20);
        font(7.5F).drawString(matrix, MenuKit.tr("Шанс на предмет " + Math.round(COSMETIC_CHANCE * 100) + "% за прокрут · "
                + CasinoWallet.DAILY_SPINS + " бесплатных прокрутов в день",
                Math.round(COSMETIC_CHANCE * 100) + "% item chance per spin · "
                + CasinoWallet.DAILY_SPINS + " free spins per day"), area.x + 10, rowY + 13, MenuStyle.MUTED);
        float cellW = (area.width - 16 - 3 * 6) / 4.0F;
        float cellY = rowY + 27;
        for (int i = 0; i < NewYearCollection.ITEMS.size(); i++) {
            String item = NewYearCollection.ITEMS.get(i);
            boolean owned = CasinoWallet.isUnlocked(item);
            float cx = area.x + 8 + i * (cellW + 6);
            MenuStyle.fill(matrix, cx, cellY, cellW, 30, 6, CELL_BG);
            MenuStyle.outline(matrix, cx, cellY, cellW, 30, 6, owned ? 0.9F : 0.6F, owned ? GREEN : LINE);
            Render2DUtil.onRender(context);
            context.drawItem(NewYearCollection.icon(item), Math.round(cx + 7), Math.round(cellY + 7));
            font(8).drawString(matrix, fit(CosmeticCollections.displayName(item), cellW - 34, 8), cx + 28, cellY + 7, owned ? MenuStyle.TEXT : MenuStyle.MUTED);
            font(7).drawString(matrix, owned ? MenuKit.tr("получено", "unlocked") : MenuKit.tr("закрыто", "locked"), cx + 28, cellY + 17, owned ? GREEN : MenuStyle.MUTED);
        }

        int left = CasinoWallet.spinsLeft();
        String label = newYear.spinning ? MenuKit.tr("Крутится...", "Spinning...") : left > 0 ? MenuKit.tr("Крутить бесплатно · осталось ", "Spin free · left: ") + left : MenuKit.tr("Прокруты кончились — приходи завтра", "No spins left — come back tomorrow");
        actionButton(matrix, "newyear:spin", label, area, !busy() && left > 0, mouseX, mouseY);
    }

    private void startNewYear() {
        if (busy()) return;
        if (!CasinoWallet.useSpin()) {
            say(MenuKit.tr("На сегодня прокруты закончились, приходи завтра", "Out of spins for today, come back tomorrow"), GOLD);
            return;
        }
        int result;
        List<String> locked = new ArrayList<>();
        for (String item : NewYearCollection.ITEMS) if (!CasinoWallet.isUnlocked(item)) locked.add(item);
        if (random.nextFloat() < COSMETIC_CHANCE && !locked.isEmpty()) {
            String drop = locked.get(random.nextInt(locked.size()));
            result = indexOfCosmetic(NEW_YEAR, drop);
        } else {
            result = rollWeighted(NEW_YEAR);
        }
        newYear.spin(random, result, 0.08F);
        say(MenuKit.tr("Новогодняя рулетка крутится...", "New Year roulette is spinning..."), MenuStyle.MUTED);
    }

    private void renderEclipse(DrawContext context, MatrixStack matrix, Rect area, int mouseX, int mouseY) {
        float stripY = area.y + 12;
        if (eclipse.update()) finishSpin(eclipse);
        drawStrip(context, matrix, eclipse, area, stripY);

        float rowY = stripY + 76;
        sectionTitle(matrix, area.x + 10, rowY + 4, MenuKit.tr("Лимитированная коллекция «Затмение»  ", "Limited \"Eclipse\" Collection  ") + EclipseCollection.unlockedCount() + "/" + EclipseCollection.ITEMS.size(),
                MenuStyle.TEXT, area.width - 20);
        LocalDate last = EclipseCollection.LAST_DAY;
        font(7.5F).drawString(matrix, EclipseCollection.isAvailable()
                ? MenuKit.tr("Выпадает до " + String.format("%02d.%02d.%d", last.getDayOfMonth(), last.getMonthValue(), last.getYear()) + " · шанс " + Math.round(ECLIPSE_CHANCE * 100) + "% за прокрут · прокруты общие",
                        "Available until " + String.format("%02d.%02d.%d", last.getDayOfMonth(), last.getMonthValue(), last.getYear()) + " · " + Math.round(ECLIPSE_CHANCE * 100) + "% chance · shared spins")
                : MenuKit.tr("Коллекция больше не выпадает", "Collection is no longer available"), area.x + 10, rowY + 13, MenuStyle.MUTED);
        int count = EclipseCollection.ITEMS.size();
        float cellW = (area.width - 16 - (count - 1) * 4) / count;
        float cellY = rowY + 27;
        for (int i = 0; i < count; i++) {
            String item = EclipseCollection.ITEMS.get(i);
            boolean owned = CasinoWallet.isUnlocked(item);
            float cx = area.x + 8 + i * (cellW + 4);
            MenuStyle.fill(matrix, cx, cellY, cellW, 30, 6, CELL_BG);
            MenuStyle.outline(matrix, cx, cellY, cellW, 30, 6, owned ? 0.9F : 0.6F, owned ? ECLIPSE_COLOR : LINE);
            Render2DUtil.onRender(context);
            context.drawItem(EclipseCollection.icon(item), Math.round(cx + cellW / 2 - 8), Math.round(cellY + 2));
            centered(matrix, font(6.5F), fit(CosmeticCollections.displayName(item), cellW - 4, 6.5F), cx + cellW / 2, cellY + 24, owned ? MenuStyle.TEXT : MenuStyle.MUTED);
        }

        int left = CasinoWallet.spinsLeft();
        boolean available = EclipseCollection.isAvailable();
        String label = !available ? MenuKit.tr("Лимитка закончилась", "Limited event ended") : eclipse.spinning ? MenuKit.tr("Крутится...", "Spinning...") : left > 0 ? MenuKit.tr("Крутить бесплатно · осталось ", "Spin free · left: ") + left : MenuKit.tr("Прокруты кончились — приходи завтра", "No spins left — come back tomorrow");
        actionButton(matrix, "eclipse:spin", label, area, available && !busy() && left > 0, mouseX, mouseY);
    }

    private void startEclipse() {
        if (busy() || !EclipseCollection.isAvailable()) return;
        if (!CasinoWallet.useSpin()) {
            say(MenuKit.tr("На сегодня прокруты закончились, приходи завтра", "Out of spins for today, come back tomorrow"), GOLD);
            return;
        }
        int result;
        List<String> locked = new ArrayList<>();
        for (String item : EclipseCollection.ITEMS) if (!CasinoWallet.isUnlocked(item)) locked.add(item);
        if (random.nextFloat() < ECLIPSE_CHANCE && !locked.isEmpty()) {
            result = indexOfCosmetic(ECLIPSE, locked.get(random.nextInt(locked.size())));
        } else {
            result = rollWeighted(ECLIPSE);
        }
        eclipse.spin(random, result, 0.08F);
        say(MenuKit.tr("Затмение начинается...", "Eclipse is starting..."), MenuStyle.MUTED);
    }

    private void finishSpin(Spinner spinner) {
        Prize prize = spinner.table[spinner.result];
        if (prize.cosmetic != null) {
            CasinoWallet.unlock(prize.cosmetic);
            String shownName = CosmeticCollections.displayName(prize.cosmetic);
            say(MenuKit.tr("НЕВЕРОЯТНО! Выпал «" + shownName + "» — он уже в Косметике",
                    "INCREDIBLE! Unboxed \"" + shownName + "\" — now in Cosmetics"), 0xFF5CE6E0);
        } else if (prize.coins > 0) {
            CasinoWallet.pay(prize.coins);
            say("+" + prize.coins + MenuKit.tr(" коинов", " coins"), GREEN);
        } else {
            say(MenuKit.tr("Пусто. Повезёт в следующий раз", "Nothing. Better luck next time"), MenuStyle.MUTED);
        }
    }

    private static Prize[] buildPrizes(List<String> items, ItemStack emptyIcon, int color) {
        List<Prize> list = new ArrayList<>();
        list.add(new Prize(emptyIcon, "Empty", 0xFF8A8F99, 0, null, null, 0.12F));
        list.add(new Prize(new ItemStack(Items.GOLD_NUGGET), "5", GOLD, 5, null, null, 0.27F));
        list.add(new Prize(new ItemStack(Items.RAW_GOLD), "10", GOLD, 10, null, null, 0.22F));
        list.add(new Prize(new ItemStack(Items.GOLD_INGOT), "20", GOLD, 20, null, null, 0.2F));
        list.add(new Prize(new ItemStack(Items.GOLD_BLOCK), "25", GOLD, 25, null, null, 0.16F));
        for (String item : items) {
            list.add(new Prize(null, item, color, 0, item, null, 0.0F));
        }
        return list.toArray(new Prize[0]);
    }

    private static int indexOfCosmetic(Prize[] table, String item) {
        for (int i = 0; i < table.length; i++) if (item.equals(table[i].cosmetic)) return i;
        return 0;
    }

    private int rollWeighted(Prize[] table) {
        float total = 0.0F;
        for (Prize prize : table) total += prize.weight;
        float roll = random.nextFloat() * total;
        for (int i = 0; i < table.length; i++) {
            roll -= table[i].weight;
            if (roll <= 0 && table[i].weight > 0) return i;
        }
        return 0;
    }

    private void drawStrip(DrawContext context, MatrixStack matrix, Spinner spinner, Rect area, float stripY) {
        float centerX = area.x + area.width / 2;
        float stripH = 60;
        float offset = spinner.offset();
        Rect window = new Rect(area.x + 8, stripY, area.width - 16, stripH);
        MenuStyle.fill(matrix, window.x, window.y, window.width, window.height, 6, WELL);
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), window.x, window.y, window.width, window.height);
        context.enableScissor((int) window.x, (int) window.y, (int) (window.x + window.width), (int) (window.y + window.height));
        try {
            for (int i = 0; i < STRIP; i++) {
                float cx = centerX - CELL / 2 + i * CELL - offset;
                if (cx + CELL < window.x || cx > window.x + window.width) continue;
                Prize prize = spinner.table[spinner.strip[i]];
                boolean won = !spinner.spinning && spinner.result >= 0 && i == STRIP_RESULT;
                Rect cell = new Rect(cx + 2, stripY + 4, CELL - 4, stripH - 8);
                MenuStyle.fill(matrix, cell.x, cell.y, cell.width, cell.height, 5, CELL_BG);
                MenuStyle.gradient(matrix, cell.x, cell.y, cell.width, cell.height, 5,
                        ColorUtil.multAlpha(prize.color, 0.0F), ColorUtil.multAlpha(prize.color, won ? 0.4F : 0.18F));
                MenuStyle.outline(matrix, cell.x, cell.y, cell.width, cell.height, 5, won ? 1.0F : 0.6F,
                        won ? YELLOW : ColorUtil.multAlpha(prize.color, 0.5F));
                ItemStack icon = prize.icon != null ? prize.icon : CosmeticCollections.icon(prize.cosmetic);
                Render2DUtil.onRender(context);
                context.drawItem(icon, Math.round(cx + CELL / 2 - 8), Math.round(stripY + 13));
                String caption = prize.cosmetic != null ? MenuKit.tr("ПРИЗ", "PRIZE") : prize.item != null ? shortFormat(prize.item.value())
                        : prize.coins > 0 ? "+" + prize.coins : "—";
                centered(matrix, medium(7.5F), caption, cx + CELL / 2, stripY + 42, prize.item != null ? GOLD_LIGHT : prize.color);
            }
        } finally {
            context.disableScissor();
            scissor.pop();
        }
        int edgeFade = ColorUtil.multAlpha(WELL, 0.6F);
        int clearFade = WELL & 0x00FFFFFF;
        ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, window.x, window.y, 20.0F, window.height)
                .color(edgeFade, edgeFade, clearFade, clearFade).build());
        ShapeShaderRenderer.renderRound(ShapeProperties.create(matrix, window.x + window.width - 20.0F, window.y, 20.0F, window.height)
                .color(clearFade, clearFade, edgeFade, edgeFade).build());
        MenuStyle.fill(matrix, centerX - 0.75F, stripY + 2, 1.5F, stripH - 4, 0.75F, YELLOW);
        chevron(matrix, centerX, stripY + 3, 8, 4, 2.0F, false, YELLOW);
        chevron(matrix, centerX, stripY + stripH - 3, 8, 4, 2.0F, true, YELLOW);
    }


    private float rocketMultiplier() {
        float t = (System.nanoTime() - rocketStart) / 1.0E9F;
        return (float) Math.exp(t * 0.18F);
    }

    private void renderRocket(DrawContext context, MatrixStack matrix, Rect area, int mouseX, int mouseY) {
        if (rocketRunning) {
            rocketShown = rocketMultiplier();
            if (rocketShown >= rocketPoint) {
                rocketShown = rocketPoint;
                rocketRunning = false;
                rocketCrashed = true;
                if (rocketCashed <= 0.0F) say(MenuKit.tr("Ракетка взорвалась на ×" + two(rocketPoint) + " — ставка сгорела",
                        "Rocket crashed at ×" + two(rocketPoint) + " — bet lost"), RED);
            }
        }
        Rect graph = new Rect(area.x + 10, area.y + 10, area.width - 20, area.height - 56);
        MenuStyle.fill(matrix, graph.x, graph.y, graph.width, graph.height, 6, WELL);
        float shown = rocketRunning || rocketCrashed ? rocketShown : 1.0F;
        float duration = (float) (Math.log(shown) / 0.18F);
        float scroll = rocketRunning ? (System.nanoTime() - rocketStart) / 1.0E9F * 26.0F : duration * 26.0F;
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), graph.x, graph.y, graph.width, graph.height);
        Matrix4f m = matrix.peek().getPositionMatrix();
        QuadMesh bgMesh = new QuadMesh(29);
        float spacing = graph.height / 4.0F;
        for (int i = 0; i < 5; i++) {
            float gy = graph.y + (i * spacing + scroll) % (spacing * 5) - spacing * 0.5F;
            if (gy > graph.y + 2 && gy < graph.y + graph.height - 2) {
                bgMesh.rect(m, graph.x + 6, gy, graph.width - 12, 0.6F, 0x10FFFFFF);
            }
        }
        for (int k = 0; k < 24; k++) {
            float sx = graph.x + 6 + (k * 0.618034F) % 1.0F * (graph.width - 12);
            float speed = 0.6F + (k * 0.37F) % 1.0F;
            float sy = graph.y + (k * 53.7F + scroll * speed * 1.6F) % graph.height;
            float size = speed > 1.2F ? 1.4F : 0.9F;
            bgMesh.rect(m, sx, sy, size, size, ColorUtil.multAlpha(0xFFFFFFFF, 0.08F + speed * 0.08F));
        }
        bgMesh.submit(context);
        scissor.pop();
        float top = Math.max(2.0F, shown * 1.15F);
        boolean lost = rocketCrashed && rocketCashed <= 0.0F;
        int lineColor = lost ? RED : rocketCashed > 0.0F ? GREEN : YELLOW;
        float span = Math.max(8.0F, duration * 1.08F);
        float headX = graph.x + 8, headY = graph.y + graph.height - 8;
        float innerW = graph.width - 30, innerH = graph.height - 26;
        float lastX = headX, lastY = headY;
        int steps = 90;
        if (duration > 0.01F) {
            QuadMesh curveMesh = new QuadMesh(steps * 4);
            int fillTop = ColorUtil.multAlpha(lineColor, 0.07F);
            int fillBottom = ColorUtil.multAlpha(lineColor, 0.01F);
            for (int s = 1; s <= steps; s++) {
                float tt = duration * s / steps;
                float mVal = (float) Math.exp(tt * 0.18F);
                float px = graph.x + 8 + innerW * tt / span;
                float py = graph.y + graph.height - 8 - (mVal - 1.0F) / (top - 1.0F) * innerH;
                curveMesh.quad(m, lastX, lastY, lastX, headY, px, headY, px, py, fillTop, fillBottom, fillBottom, fillTop);
                curveMesh.segmentAA(m, lastX, lastY, px, py, 1.1F, 1.1F, lineColor, 0.7F);
                lastX = px;
                lastY = py;
            }
            curveMesh.submit(context);
        }
        if (!lost) {
            if (rocketRunning) {
                float flicker = 2.0F + MathHelper.sin(scroll * 0.9F) * 0.8F;
                MenuStyle.fill(matrix, lastX - 5 - flicker, lastY - 1, flicker * 2, flicker * 2, flicker, ColorUtil.multAlpha(FLAME, 0.7F));
                MenuStyle.fill(matrix, lastX - 4 - flicker * 0.5F, lastY, flicker, flicker, flicker * 0.5F, YELLOW);
            }
            Render2DUtil.onRender(context);
            context.drawItem(new ItemStack(Items.FIREWORK_ROCKET), Math.round(lastX - 4), Math.round(lastY - 14));
        } else {
            QuadMesh burstMesh = new QuadMesh(8);
            for (int k = 0; k < 8; k++) {
                float a = k * MathHelper.TAU / 8;
                burstMesh.rect(m, lastX + MathHelper.cos(a) * 7 - 1.5F, lastY + MathHelper.sin(a) * 7 - 1.5F, 3, 3, RED);
            }
            burstMesh.submit(context);
        }

        centered(matrix, medium(24), "×" + two(shown), graph.x + graph.width / 2, graph.y + graph.height / 2 - 6, lineColor);
        String sub = lost ? MenuKit.tr("ВЗОРВАЛАСЬ", "CRASHED") : rocketCashed > 0.0F ? MenuKit.tr("Забрал на ×", "Cashed out at ×") + two(rocketCashed)
                : rocketRunning ? MenuKit.tr("Забери, пока не взорвалась!", "Cash out before it crashes!") : MenuKit.tr("Чем дольше ждёшь — тем больше выигрыш", "The longer you wait, the higher the payout");
        centered(matrix, font(8.5F), sub, graph.x + graph.width / 2, graph.y + graph.height / 2 + 16,
                lost ? RED : rocketCashed > 0.0F ? GREEN : MenuStyle.MUTED);

        if (rocketRunning && rocketCashed <= 0.0F) {
            actionButton(matrix, "rocket:cash", MenuKit.tr("Забрать ", "Cash out ") + format(Math.round(rocketBet * rocketShown)), area, true, mouseX, mouseY);
        } else if (rocketRunning) {
            actionButton(matrix, "rocket:wait", MenuKit.tr("Ждём...", "Waiting..."), area, false, mouseX, mouseY);
        } else {
            actionButton(matrix, "rocket:start", MenuKit.tr("Запустить ракетку", "Launch rocket"), area, !busy(), mouseX, mouseY);
        }
    }

    private void startRocket() {
        if (busy()) return;
        if (!CasinoWallet.bet(bet)) {
            say(MenuKit.tr("Недостаточно коинов", "Not enough coins"), RED);
            return;
        }
        rocketBet = bet;
        float u = random.nextFloat();
        rocketPoint = Math.max(1.0F, Math.min(100.0F, 1.15F / Math.max(0.0001F, 1.0F - u)));
        rocketStart = System.nanoTime();
        rocketRunning = true;
        rocketCrashed = false;
        rocketCashed = 0.0F;
        rocketShown = 1.0F;
        say(MenuKit.tr("Ракетка летит! Забери до взрыва", "Rocket is flying! Cash out before crash"), MenuStyle.MUTED);
    }

    private void cashOut() {
        if (!rocketRunning || rocketCashed > 0.0F) return;
        float now = rocketMultiplier();
        if (now >= rocketPoint) return;
        rocketCashed = now;
        long win = Math.round(rocketBet * rocketCashed);
        CasinoWallet.pay(win);
        say(MenuKit.tr("Забрал на ×" + two(rocketCashed) + " — выигрыш " + format(win),
                "Cashed out at ×" + two(rocketCashed) + " — won " + format(win)), GREEN);
    }


    public boolean mouseClicked(double mx, double my, int button) {
        if (panel == null || !panel.hover(mx, my) || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        for (Map.Entry<String, Rect> entry : buttons.entrySet()) {
            if (!entry.getValue().hover(mx, my)) continue;
            String key = entry.getKey();
            if (key.startsWith("tab:")) {
                if (busy()) say(MenuKit.tr("Дождись конца игры", "Wait for the round to finish"), GOLD);
                else game = Integer.parseInt(key.substring(4));
            } else if (key.startsWith("bet:")) {
                if (busy()) return true;
                long balance = CasinoWallet.balance();
                switch (key) {
                    case "bet:-1000" -> bet -= 1000;
                    case "bet:-100" -> bet -= 100;
                    case "bet:+100" -> bet += 100;
                    case "bet:+1000" -> bet += 1000;
                    case "bet:half" -> bet /= 2;
                    case "bet:double" -> bet *= 2;
                    case "bet:all" -> bet = balance;
                    default -> { }
                }
                bet = Math.max(1, Math.min(bet, Math.max(1, balance)));
                if (game == UPGRADE) resetUpgradeResult();
            } else if (key.startsWith("page:")) {
                int step = Integer.parseInt(key.substring(key.lastIndexOf(':') + 1));
                String grid = key.substring(5, key.lastIndexOf(':'));
                switch (grid) {
                    case "store" -> storePage += step;
                    case "inv" -> invPage += step;
                    default -> targetPage += step;
                }
            } else if (key.startsWith("inv:")) {
                if (!busy()) {
                    int index = Integer.parseInt(key.substring(4));
                    selectedInv = selectedInv == index && game == STORE ? -1 : index;
                    balanceMode = false;
                    targetPage = 0;
                    resetUpgradeResult();
                }
            } else if (key.startsWith("tgt:")) {
                int index = Integer.parseInt(key.substring(4));
                if (!busy() && index < targets.size()) {
                    upgradeTarget = null;
                    targetId = targets.get(index).id();
                }
            } else if (key.startsWith("mult:")) {
                if (!busy()) {
                    resetUpgradeResult();
                    long fromValue = balanceMode ? bet : selectedInv >= 0 ? CasinoItems.byId(CasinoWallet.inventory().get(selectedInv)).value() : 0L;
                    CasinoItems.CasinoItem pick = fromValue > 0 ? pickByMultiplier(fromValue, MULTIPLIERS[Integer.parseInt(key.substring(5))]) : null;
                    if (pick != null) {
                        targetId = pick.id();
                        int index = aboveCached(fromValue).indexOf(pick);
                        targetPage = Math.max(0, index) / Math.max(1, targetPerPage);
                    }
                }
            } else if (key.startsWith("mode:")) {
                if (!busy()) {
                    balanceMode = key.equals("mode:balance");
                    upgradeTarget = null;
                    targetId = null;
                    targetPage = 0;
                }
            } else if (key.startsWith("cpage:")) {
                casePage += Integer.parseInt(key.substring(6));
            } else if (key.startsWith("case:") && !key.equals("case:open")) {
                if (!busy()) selectedCase = Integer.parseInt(key.substring(5));
            } else if (key.startsWith("horse:")) {
                if (!busy()) {
                    horse = Integer.parseInt(key.substring(6));
                    raceWinner = -1;
                }
            } else {
                switch (key) {
                    case "race:start" -> startRace();
                    case "case:open" -> openCase();
                    case "store:sell" -> sellSelected();
                    case "store:upgrade" -> {
                        game = UPGRADE;
                        balanceMode = false;
                        targetPage = 0;
                        upgradeTarget = null;
                    }
                    case "store:all" -> {
                        if (!busy()) {
                            int count = CasinoWallet.inventory().size();
                            long coins = CasinoWallet.sellAll();
                            selectedInv = -1;
                            say(MenuKit.tr("Продано " + count + " шт. · +", "Sold " + count + " items · +") + format(coins), GREEN);
                        }
                    }
                    case "up:go" -> {
                        resetUpgradeResult();
                        startUpgrade();
                    }
                    case "newyear:spin" -> startNewYear();
                    case "eclipse:spin" -> startEclipse();
                    case "rocket:start" -> startRocket();
                    case "rocket:cash" -> cashOut();
                    default -> { }
                }
            }
            return true;
        }
        return true;
    }


    private void say(String text, int color) {
        status = text;
        statusColor = color;
    }

    private void card(MatrixStack matrix, Rect r) {
        MenuStyle.fill(matrix, r.x, r.y, r.width, r.height, RADIUS, CARD);
        MenuStyle.outline(matrix, r.x, r.y, r.width, r.height, RADIUS, 0.6F, LINE);
    }

    private void sectionTitle(MatrixStack matrix, float x, float cy, String text, int color, float maxWidth) {
        MenuStyle.fill(matrix, x, cy - 4, 2, 8, 1, YELLOW);
        centeredY(matrix, medium(9), fit(text, maxWidth, 9), x + 6, cy, color);
    }

    private void coin(MatrixStack matrix, float cx, float cy, float r) {
        MenuStyle.fill(matrix, cx - r, cy - r, r * 2, r * 2, r, GOLD);
        MenuStyle.fill(matrix, cx - r * 0.62F, cy - r * 0.62F, r * 1.24F, r * 1.24F, r * 0.62F, GOLD_LIGHT);
    }

    private void glow(MatrixStack matrix, float cx, float cy, float r, int color) {
        for (int i = 0; i < 6; i++) {
            float rr = r * (1.0F - i / 6.0F);
            MenuStyle.fill(matrix, cx - rr, cy - rr, rr * 2, rr * 2, rr, ColorUtil.multAlpha(color, 0.055F));
        }
    }

    private void chevron(MatrixStack matrix, float cx, float cy, float w, float h, float t, boolean up, int color) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null) return;
        float tipY = up ? cy - h / 2 : cy + h / 2;
        float baseY = up ? cy + h / 2 : cy - h / 2;
        float dx = w * 0.5F;
        float dy = baseY - tipY;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.001F || dx < 0.001F) return;
        float ht = t * 0.5F;
        float sign = dy >= 0.0F ? 1.0F : -1.0F;
        float tipOffset = ht * (len / dx);
        float apexOutY = tipY - sign * tipOffset;
        float apexInY = tipY + sign * tipOffset;
        float nx = -sign * (dy / len);
        float ny = sign * (-dx / len);
        float leftOutX = cx - dx + nx * ht, leftOutY = baseY + ny * ht;
        float leftInX = cx - dx - nx * ht, leftInY = baseY - ny * ht;
        float rightOutX = cx + dx - nx * ht, rightOutY = baseY + ny * ht;
        float rightInX = cx + dx + nx * ht, rightInY = baseY - ny * ht;
        int solid = Render2DUtil.applyRenderAlpha(color);
        if ((solid >>> 24) == 0) return;
        int clear = solid & 0x00FFFFFF;
        float aa = 0.75F;
        Matrix4f m = matrix.peek().getPositionMatrix();
        QuadMesh mesh = new QuadMesh(6);
        mesh.quad(m, cx, apexOutY, leftOutX, leftOutY, leftInX, leftInY, cx, apexInY, solid, solid, solid, solid);
        mesh.quad(m, cx, apexOutY, cx, apexInY, rightInX, rightInY, rightOutX, rightOutY, solid, solid, solid, solid);
        float aaTipOffset = (ht + aa) * (len / dx);
        float apexOutAaY = tipY - sign * aaTipOffset;
        float apexInAaY = tipY + sign * aaTipOffset;
        mesh.quad(m, cx, apexOutAaY, leftOutX + nx * aa, leftOutY + ny * aa, leftOutX, leftOutY, cx, apexOutY,
                clear, clear, solid, solid);
        mesh.quad(m, cx, apexInY, leftInX, leftInY, leftInX - nx * aa, leftInY - ny * aa, cx, apexInAaY,
                solid, solid, clear, clear);
        mesh.quad(m, cx, apexOutY, rightOutX, rightOutY, rightOutX - nx * aa, rightOutY + ny * aa, cx, apexOutAaY,
                solid, solid, clear, clear);
        mesh.quad(m, cx, apexInAaY, rightInX + nx * aa, rightInY - ny * aa, rightInX, rightInY, cx, apexInY,
                clear, clear, solid, solid);
        mesh.submit(context);
    }

    private void arc(MatrixStack matrix, float cx, float cy, float r, float start, float end, float thickness, int from, int to) {
        ShapeShaderRenderer.renderArc(ShapeProperties.create(matrix, cx - r, cy - r, r * 2, r * 2)
                .start(start).end(end).thickness(thickness).color(from, to, from, to).build());
    }

    private void bigItem(DrawContext context, ItemStack stack, float cx, float cy, float scale) {
        Render2DUtil.onRender(context);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(cx, cy);
        matrices.scale(scale, scale);
        context.drawItem(stack, -8, -8);
        matrices.popMatrix();
    }

    private void segment(MatrixStack matrix, String[] keys, String[] labels, int active, Rect r, boolean enabled, int mx, int my) {
        MenuStyle.fill(matrix, r.x, r.y, r.width, r.height, 4, WELL);
        float w = r.width / keys.length;
        FontRenderer font = medium(7);
        for (int i = 0; i < keys.length; i++) {
            Rect s = new Rect(r.x + i * w, r.y, w, r.height);
            if (enabled) buttons.put(keys[i], s);
            if (i == active) MenuStyle.fill(matrix, s.x + 1.5F, s.y + 1.5F, s.width - 3, s.height - 3, 3, YELLOW);
            else if (enabled) drawHover(matrix, keys[i], s, mx, my, 3);
            centered(matrix, font, labels[i], s.x + s.width / 2, s.y + s.height / 2,
                    i == active ? INK : enabled ? MenuStyle.TEXT : MenuStyle.MUTED);
        }
    }

    private float chip(MatrixStack matrix, String key, String label, float x, float y, float w, int mx, int my) {
        Rect rect = new Rect(x, y, w, CONTROL_H);
        buttons.put(key, rect);
        MenuStyle.fill(matrix, x, y, w, CONTROL_H, 6, WELL);
        if (!busy()) drawHover(matrix, key, rect, mx, my, 6);
        centered(matrix, medium(8.5F), label, x + w / 2, y + CONTROL_H / 2, busy() ? MenuStyle.MUTED : MenuStyle.TEXT);
        return w;
    }

    private void actionButton(MatrixStack matrix, String key, String label, Rect area, boolean enabled, int mx, int my) {
        float w = Math.min(area.width - 40, Math.max(170, medium(10).getStringWidth(label) + 40));
        button(matrix, key, label, area.x + (area.width - w) / 2, area.y + area.height - 8 - 24, w, enabled, mx, my);
    }

    private void buttonRow(MatrixStack matrix, Rect area, String[] keys, String[] labels, boolean[] enabled, int mx, int my) {
        float gap = 6;
        float w = (area.width - 16 - gap * (keys.length - 1)) / keys.length;
        for (int i = 0; i < keys.length; i++) {
            button(matrix, keys[i], fit(labels[i], w - 12, 10), area.x + 8 + i * (w + gap),
                    area.y + area.height - 8 - 24, w, enabled[i], mx, my);
        }
    }

    private void pager(MatrixStack matrix, String grid, int page, int pages, float right, float cy, int mx, int my) {
        if (pages <= 1) return;
        String name = grid.endsWith(":") ? grid.substring(0, grid.length() - 1) : grid;
        String text = (page + 1) + "/" + pages;
        FontRenderer font = font(7);
        float textW = font.getStringWidth(text);
        float size = 13;
        Rect next = new Rect(right - size, cy - size / 2, size, size);
        Rect prev = new Rect(next.x - textW - 8 - size, next.y, size, size);
        for (Rect r : new Rect[]{prev, next}) {
            boolean isNext = r == next;
            boolean enabled = isNext ? page < pages - 1 : page > 0;
            String key = "page:" + name + ":" + (isNext ? 1 : -1);
            if (enabled) buttons.put(key, r);
            MenuStyle.fill(matrix, r.x, r.y, r.width, r.height, 4, WELL);
            if (enabled) drawHover(matrix, key, r, mx, my, 4);
            centered(matrix, medium(8.5F), isNext ? ">" : "<", r.x + r.width / 2, r.y + r.height / 2,
                    enabled ? YELLOW : MenuStyle.MUTED);
        }
        centered(matrix, font, text, prev.x + size + 4 + textW / 2, cy, MenuStyle.MUTED);
    }

    private void itemCell(DrawContext context, MatrixStack matrix, String key, CasinoItems.CasinoItem item, Rect r,
                          boolean selected, int mx, int my, String caption) {
        int color = item.color();
        if (key != null) buttons.put(key, r);
        if (r.hover(mx, my)) hovered = item;
        MenuStyle.fill(matrix, r.x, r.y, r.width, r.height, 5, CELL_BG);
        MenuStyle.gradient(matrix, r.x, r.y, r.width, r.height, 5, ColorUtil.multAlpha(color, 0.0F),
                ColorUtil.multAlpha(color, selected ? 0.4F : 0.2F));
        MenuStyle.outline(matrix, r.x, r.y, r.width, r.height, 5, selected ? 1.1F : 0.6F,
                selected ? YELLOW : ColorUtil.multAlpha(color, 0.55F));
        if (!selected && key != null) drawHover(matrix, key, r, mx, my, 5);
        float iconY = r.y + r.height / 2 - 8;
        if (caption != null) {
            FontRenderer f = medium(6.5F);
            float w = f.getStringWidth(caption) + 6;
            float vx = r.x + (r.width - w) / 2;
            coin(matrix, vx + 1.8F, r.y + 6.5F, 1.8F);
            centeredY(matrix, f, caption, vx + 5, r.y + 6.5F, GOLD_LIGHT);
            iconY += 4;
        }
        Render2DUtil.onRender(context);
        context.drawItem(item.icon(), Math.round(r.x + r.width / 2 - 8), Math.round(iconY));
    }

    private static String hoverText(CasinoItems.CasinoItem item) {
        return item.name() + " · " + item.rarity() + " · " + format(item.value());
    }

    private void button(MatrixStack matrix, String key, String label, float x, float y, float w, boolean enabled, int mx, int my) {
        Rect rect = new Rect(x, y, w, 24);
        if (enabled) buttons.put(key, rect);
        if (enabled) {
            MenuStyle.fill(matrix, x, y, w, 24, 6, YELLOW);
            MenuStyle.fill(matrix, x, y + 21, w, 3, 6, ColorUtil.multAlpha(0xFF000000, 0.12F));
            drawHover(matrix, key, rect, mx, my, 6);
        } else {
            MenuStyle.fill(matrix, x, y, w, 24, 6, WELL);
            MenuStyle.outline(matrix, x, y, w, 24, 6, 0.6F, LINE);
        }
        FontRenderer font = medium(10);
        boolean icon = key.equals("up:go");
        float textW = font.getStringWidth(label) + (icon ? 12 : 0);
        float tx = x + (w - textW) / 2;
        int color = enabled ? INK : MenuStyle.MUTED;
        if (icon) {
            chevron(matrix, tx + 4, y + 9.5F, 7, 3.5F, 1.8F, true, color);
            chevron(matrix, tx + 4, y + 14, 7, 3.5F, 1.8F, true, color);
            tx += 12;
        }
        centeredY(matrix, font, label, tx, y + 12, color);
    }

    private void drawHover(MatrixStack matrix, String key, Rect rect, int mx, int my, float radius) {
        float value = hover.getOrDefault(key, 0.0F);
        value += ((rect.hover(mx, my) ? 1.0F : 0.0F) - value) * blend;
        hover.put(key, value);
        if (value > 0.01F) MenuStyle.fill(matrix, rect.x, rect.y, rect.width, rect.height, radius, ColorUtil.multAlpha(0xFFFFFFFF, value * 0.07F));
    }

    private static float scaledFontSize(float size) {
        return size <= 14.0F ? size + 2.0F : size;
    }

    private static FontRenderer font(float size) {
        return MenuStyle.font(scaledFontSize(size));
    }

    private static FontRenderer medium(float size) {
        return MenuStyle.medium(scaledFontSize(size));
    }

    private static String fit(String text, float width, float size) {
        return MenuStyle.fit(text, width, scaledFontSize(size));
    }

    private void centered(MatrixStack matrix, FontRenderer font, String text, float cx, float cy, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        font.drawString(matrix, text, cx - bounds.x() - bounds.width() / 2,
                cy - bounds.y() - bounds.height() / 2 - Render2DUtil.getTextYOffset(), color);
    }

    private void centeredY(MatrixStack matrix, FontRenderer font, String text, float x, float cy, int color) {
        FontRenderer.TextBounds bounds = font.getStringBounds(text);
        font.drawString(matrix, text, x - bounds.x(), cy - bounds.y() - bounds.height() / 2 - Render2DUtil.getTextYOffset(), color);
    }

    private static String trim(float value) {
        return value == Math.floor(value) ? String.valueOf((int) value) : String.valueOf(value);
    }

    private static String shortFormat(long value) {
        if (value < 1_000) return Long.toString(value);
        if (value < 1_000_000) return compact(value / 1_000.0) + MenuKit.tr("К", "K");
        return compact(value / 1_000_000.0) + MenuKit.tr("М", "M");
    }

    private static String compact(double value) {
        return value >= 10 || value == Math.floor(value) ? Long.toString(Math.round(value)) : String.format(Locale.ROOT, "%.1f", value);
    }

    private static String percent(float chance) {
        float p = chance * 100;
        return p >= 10 || p == 0 ? Math.round(p) + "%" : String.format(Locale.ROOT, "%.1f%%", p);
    }

    private static String two(float value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String format(long value) {
        String digits = Long.toString(Math.abs(value));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) out.append(' ');
            out.append(digits.charAt(i));
        }
        return (value < 0 ? "-" : "") + out;
    }

    private final class Spinner {
        final Prize[] table;
        final int[] strip = new int[STRIP];
        boolean spinning;
        long start;
        float target;
        int result = -1;

        Spinner(Prize[] table) {
            this.table = table;
            for (int i = 0; i < STRIP; i++) strip[i] = rollWeighted(table);
        }

        void spin(Random random, int chosen, float teaseChance) {
            int carried = result >= 0 ? strip[STRIP_RESULT] : strip[0];
            for (int i = 0; i < STRIP; i++) {
                strip[i] = teaseChance > 0 && random.nextFloat() < teaseChance
                        ? randomCosmetic(random)
                        : rollWeighted(table);
            }
            strip[0] = carried;
            strip[STRIP_RESULT] = chosen;
            result = chosen;
            target = STRIP_RESULT * CELL + (random.nextFloat() - 0.5F) * (CELL - 14);
            start = System.nanoTime();
            spinning = true;
        }

        private int randomCosmetic(Random random) {
            List<Integer> cosmetics = new ArrayList<>();
            for (int i = 0; i < table.length; i++) if (table[i].cosmetic != null) cosmetics.add(i);
            return cosmetics.get(random.nextInt(cosmetics.size()));
        }

        float offset() {
            if (!spinning) return result >= 0 ? target : 0.0F;
            float t = MathHelper.clamp((System.nanoTime() - start) / 1.0E9F / SPIN_SECONDS, 0.0F, 1.0F);
            return target * (1.0F - (float) Math.pow(1.0F - t, 4.0));
        }

        boolean update() {
            if (spinning && (System.nanoTime() - start) / 1.0E9F >= SPIN_SECONDS) {
                spinning = false;
                return true;
            }
            return false;
        }
    }

    private static String[] buildKeys(String prefix, int count) {
        String[] keys = new String[count];
        for (int i = 0; i < count; i++) keys[i] = prefix + i;
        return keys;
    }

    private static String[] buildMultLabels() {
        String[] labels = new String[MULTIPLIERS.length];
        for (int i = 0; i < MULTIPLIERS.length; i++) labels[i] = "×" + trim(MULTIPLIERS[i]);
        return labels;
    }

    private static String indexedKey(List<String> cache, String prefix, int index) {
        while (cache.size() <= index) cache.add(prefix + cache.size());
        return cache.get(index);
    }

    private static final class QuadMesh implements SimpleGuiElementRenderState {
        private float[] coords;
        private int[] colors;
        private int count;
        private float minX = Float.MAX_VALUE;
        private float minY = Float.MAX_VALUE;
        private float maxX = -Float.MAX_VALUE;
        private float maxY = -Float.MAX_VALUE;
        private ScreenRect scissor;

        QuadMesh(int initialCapacity) {
            int cap = Math.max(4, initialCapacity);
            this.coords = new float[cap * 8];
            this.colors = new int[cap * 4];
        }

        void rect(Matrix4f m, float x, float y, float w, float h, int color) {
            int alphaColor = Render2DUtil.applyRenderAlpha(color);
            if ((alphaColor >>> 24) == 0) return;
            quad(m, x, y, x, y + h, x + w, y + h, x + w, y, alphaColor, alphaColor, alphaColor, alphaColor);
        }

        void quad(Matrix4f m, float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3,
                  int c0, int c1, int c2, int c3) {
            ensure(1);
            float sx0 = m.m00() * x0 + m.m10() * y0 + m.m30();
            float sy0 = m.m01() * x0 + m.m11() * y0 + m.m31();
            float sx1 = m.m00() * x1 + m.m10() * y1 + m.m30();
            float sy1 = m.m01() * x1 + m.m11() * y1 + m.m31();
            float sx2 = m.m00() * x2 + m.m10() * y2 + m.m30();
            float sy2 = m.m01() * x2 + m.m11() * y2 + m.m31();
            float sx3 = m.m00() * x3 + m.m10() * y3 + m.m30();
            float sy3 = m.m01() * x3 + m.m11() * y3 + m.m31();
            int base = count * 8;
            coords[base] = sx0; coords[base + 1] = sy0;
            coords[base + 2] = sx1; coords[base + 3] = sy1;
            coords[base + 4] = sx2; coords[base + 5] = sy2;
            coords[base + 6] = sx3; coords[base + 7] = sy3;
            int cb = count * 4;
            colors[cb] = c0; colors[cb + 1] = c1; colors[cb + 2] = c2; colors[cb + 3] = c3;
            count++;
            minX = Math.min(minX, Math.min(Math.min(sx0, sx1), Math.min(sx2, sx3)));
            minY = Math.min(minY, Math.min(Math.min(sy0, sy1), Math.min(sy2, sy3)));
            maxX = Math.max(maxX, Math.max(Math.max(sx0, sx1), Math.max(sx2, sx3)));
            maxY = Math.max(maxY, Math.max(Math.max(sy0, sy1), Math.max(sy2, sy3)));
        }

        void segmentAA(Matrix4f m, float x0, float y0, float x1, float y1, float hw0, float hw1, int color, float aa) {
            int solid = Render2DUtil.applyRenderAlpha(color);
            if ((solid >>> 24) == 0) return;
            float dx = x1 - x0;
            float dy = y1 - y0;
            float len = (float) Math.hypot(dx, dy);
            if (len < 1.0E-4F) return;
            float nx = -dy / len;
            float ny = dx / len;
            int clear = solid & 0x00FFFFFF;
            float ax0 = x0 + nx * hw0, ay0 = y0 + ny * hw0;
            float bx0 = x0 - nx * hw0, by0 = y0 - ny * hw0;
            float ax1 = x1 + nx * hw1, ay1 = y1 + ny * hw1;
            float bx1 = x1 - nx * hw1, by1 = y1 - ny * hw1;
            quad(m, ax0, ay0, bx0, by0, bx1, by1, ax1, ay1, solid, solid, solid, solid);
            quad(m, ax0 + nx * aa, ay0 + ny * aa, ax0, ay0, ax1, ay1, ax1 + nx * aa, ay1 + ny * aa, clear, solid, solid, clear);
            quad(m, bx0, by0, bx0 - nx * aa, by0 - ny * aa, bx1 - nx * aa, by1 - ny * aa, bx1, by1, solid, clear, clear, solid);
        }

        void submit(DrawContext context) {
            if (count == 0 || context == null) return;
            Main main = Main.getInstance();
            this.scissor = main == null ? null : main.getScissorManager().currentScreenRect();
            ((DrawContextAccessor) context).recoin$getState().addSimpleElement(this);
        }

        private void ensure(int extra) {
            int need = count + extra;
            int cap = colors.length / 4;
            if (need <= cap) return;
            int next = Math.max(need, cap * 2);
            coords = Arrays.copyOf(coords, next * 8);
            colors = Arrays.copyOf(colors, next * 4);
        }

        @Override
        public void setupVertices(VertexConsumer vc) {
            for (int i = 0; i < count; i++) {
                int b = i * 8;
                int c = i * 4;
                vc.vertex(coords[b], coords[b + 1], 0.0F).color(colors[c]);
                vc.vertex(coords[b + 2], coords[b + 3], 0.0F).color(colors[c + 1]);
                vc.vertex(coords[b + 4], coords[b + 5], 0.0F).color(colors[c + 2]);
                vc.vertex(coords[b + 6], coords[b + 7], 0.0F).color(colors[c + 3]);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public ScreenRect scissorArea() {
            return scissor;
        }

        @Override
        public ScreenRect bounds() {
            int left = (int) Math.floor(minX - 0.75F);
            int top = (int) Math.floor(minY - 0.75F);
            return new ScreenRect(left, top,
                    Math.max(1, (int) Math.ceil(maxX + 0.75F) - left),
                    Math.max(1, (int) Math.ceil(maxY + 0.75F) - top));
        }
    }

    private record Prize(ItemStack icon, String label, int color, int coins, String cosmetic, CasinoItems.CasinoItem item, float weight) {
    }

    private record Rect(float x, float y, float width, float height) {
        boolean hover(double mx, double my) {
            return mx >= x && my >= y && mx < x + width && my < y + height;
        }
    }
}
