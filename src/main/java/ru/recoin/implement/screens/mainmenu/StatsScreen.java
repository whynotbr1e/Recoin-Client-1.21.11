package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.stats.ClientStats;
import ru.recoin.implement.features.draggables.HudKit;
import ru.recoin.implement.features.draggables.HudStyle;

import static ru.recoin.implement.screens.menu.MenuKit.tr;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

final class StatsScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen, QuickImports, RecoinPostGuiScreen {
    private static final float PANEL_X = 480.0F;
    private static final float PANEL_WIDTH = 960.0F;
    private static final float TILE_Y = 205.0F;
    private static final float TILE_WIDTH = 306.0F;
    private static final float TILE_HEIGHT = 104.0F;
    private static final float TILE_GAP = 21.0F;
    private static final float TILE_BADGE = 48.0F;
    private static final int BADGE_FILL = 0x2487BDFF;
    private static final int BADGE_FILL_DONE = 0x24FFED87;
    private static final float LOWER_Y = 450.0F;
    private static final float LOWER_HEIGHT = 450.0F;
    private static final float COLUMN_WIDTH = 470.0F;
    private static final float BACK_Y = 925.0F;
    private static final float BACK_WIDTH = 220.0F;
    private static final float BACK_HEIGHT = 50.0F;
    private static final int SERVER_ROWS = 7;
    private static final long HOUR_MS = 3_600_000L;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final Screen parent;
    private final ParallaxMenuBackground background = new ParallaxMenuBackground();
    private final MenuMotion backHover = new MenuMotion();
    private long openedAt;
    private long lastFrameNanos;

    StatsScreen(Screen parent) {
        super(Text.literal(tr("Статистика", "Statistics")));
        this.parent = parent;
    }

    @Override
    protected void init() {
        openedAt = System.nanoTime();
        lastFrameNanos = openedAt;
        backHover.reset(0.0F);
    }

    @Override
    public void tick() {
        ClientStats.touch();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        background.render(context, width, height, mouseX, mouseY);
    }

    @Override
    public void renderRecoinOverlay(DrawContext context, int mouseX, int mouseY, float delta) {
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            blur.beginFrame();
            MenuKit kit = new MenuKit(width, height);
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            float previousAlpha = Render2DUtil.getRenderAlpha();
            float t = Math.min(1.0F, (System.nanoTime() - openedAt) / 160_000_000.0F);
            Render2DUtil.setRenderAlpha(previousAlpha * t * t * (3.0F - 2.0F * t));
            try {
                ClientStats.Data stats = ClientStats.data();
                drawHeader(matrix, kit, stats);
                drawTiles(matrix, kit, stats);
                drawServers(matrix, kit, stats);
                drawAchievements(matrix, kit, stats);
                drawBack(matrix, kit, mouseX, mouseY);
            } finally {
                Render2DUtil.setRenderAlpha(previousAlpha);
            }
        } finally {
            blur.setLiveMode(false);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setQueuedShapeActive(false);
        }
    }

    private void drawHeader(MatrixStack matrix, MenuKit kit, ClientStats.Data stats) {
        kit.textCenter(matrix, kit.bold(30.0F), tr("Статистика", "Statistics"), kit.x(960.0F), kit.y(110.0F), kit.line(30.0F), MenuKit.WHITE);
        String since = tr("С нами с ", "With us since ") + DATE_FORMAT.format(Instant.ofEpochMilli(stats.firstLaunch).atZone(ZoneId.systemDefault()));
        kit.textCenter(matrix, kit.medium(15.0F), since, kit.x(960.0F), kit.y(156.0F), kit.line(15.0F), MenuKit.SOFT);
    }

    private void drawTiles(MatrixStack matrix, MenuKit kit, ClientStats.Data stats) {
        drawTile(matrix, kit, 0, 0, HudKit.LOGO, tr("В клиенте", "In client"), duration(stats.clientMs));
        drawTile(matrix, kit, 1, 0, HudKit.CLOCK, tr("В игре", "In game"), duration(stats.playMs));
        drawTile(matrix, kit, 2, 0, HudKit.PLAY, tr("Запусков", "Launches"), Long.toString(stats.launches));
        drawTile(matrix, kit, 0, 1, HudKit.SWORD, tr("Ударов", "Hits"), Long.toString(stats.hits));
        drawTile(matrix, kit, 1, 1, HudKit.SHIELD, tr("Смертей / тотемов", "Deaths / totems"), stats.deaths + " / " + stats.totems);
        drawTile(matrix, kit, 2, 1, HudKit.RUNNING, tr("Пройдено", "Traveled"), distance(stats.distance));
    }

    private void drawTile(MatrixStack matrix, MenuKit kit, int column, int row, String icon, String label, String value) {
        float x = kit.x(PANEL_X + column * (TILE_WIDTH + TILE_GAP));
        float y = kit.y(TILE_Y + row * (TILE_HEIGHT + TILE_GAP - 6.0F));
        kit.glass(matrix, x, y, kit.s(TILE_WIDTH), kit.s(TILE_HEIGHT), kit.s(15.0F), MenuKit.GLASS, MenuKit.GLASS_OUTLINE);
        float badge = kit.s(TILE_BADGE);
        float badgeX = x + kit.s(TILE_WIDTH - TILE_BADGE - 18.0F);
        float badgeY = y + kit.s((TILE_HEIGHT - TILE_BADGE) / 2.0F);
        kit.rect(matrix, badgeX, badgeY, badge, badge, kit.s(13.0F), BADGE_FILL, 0);
        kit.icon(matrix, icon, badgeX, badgeY, badge, badge, 22.0F, MenuKit.ACCENT);
        kit.text(matrix, kit.medium(14.0F), label, x + kit.s(22.0F), y + kit.s(18.0F), kit.line(14.0F), MenuKit.SOFT);
        kit.text(matrix, kit.bold(27.0F), value, x + kit.s(22.0F), y + kit.s(46.0F), kit.line(27.0F), MenuKit.WHITE);
    }

    private void drawPanelTitle(MatrixStack matrix, MenuKit kit, String icon, String title, float x, float y) {
        kit.icon(matrix, icon, x + kit.s(20.0F), y + kit.s(17.0F), kit.s(24.0F), kit.s(24.0F), 18.0F, MenuKit.ACCENT);
        kit.text(matrix, kit.bold(18.0F), title, x + kit.s(52.0F), y + kit.s(18.0F), kit.line(18.0F), MenuKit.WHITE);
    }

    private void drawServers(MatrixStack matrix, MenuKit kit, ClientStats.Data stats) {
        float x = kit.x(PANEL_X);
        float y = kit.y(LOWER_Y);
        float w = kit.s(COLUMN_WIDTH);
        kit.glass(matrix, x, y, w, kit.s(LOWER_HEIGHT), kit.s(15.0F), MenuKit.GLASS, MenuKit.GLASS_OUTLINE);
        drawPanelTitle(matrix, kit, HudKit.WIFI, tr("Серверы", "Servers"), x, y);

        List<Map.Entry<String, Long>> servers = ClientStats.topServers(SERVER_ROWS);
        if (servers.isEmpty()) {
            kit.text(matrix, kit.medium(14.0F), tr("Пока нигде не играли", "No servers played yet"), x + kit.s(22.0F), y + kit.s(66.0F), kit.line(14.0F), MenuKit.SOFT);
            return;
        }
        long longest = Math.max(1L, servers.getFirst().getValue());
        FontRenderer nameFont = kit.medium(14.0F);
        FontRenderer timeFont = kit.medium(13.0F);
        float inner = w - kit.s(44.0F);
        for (int index = 0; index < servers.size(); index++) {
            Map.Entry<String, Long> server = servers.get(index);
            float rowY = y + kit.s(62.0F + index * 54.0F);
            String time = duration(server.getValue());
            float timeWidth = kit.width(timeFont, time);
            kit.text(matrix, nameFont, kit.fitText(nameFont, server.getKey(), inner - timeWidth - kit.s(12.0F)),
                    x + kit.s(22.0F), rowY, kit.line(14.0F), MenuKit.WHITE);
            kit.text(matrix, timeFont, time, x + kit.s(22.0F) + inner - timeWidth, rowY, kit.line(13.0F), MenuKit.SOFT);
            bar(matrix, kit, x + kit.s(22.0F), rowY + kit.s(25.0F), inner, server.getValue() / (float) longest, MenuKit.ACCENT);
        }
    }

    private void drawAchievements(MatrixStack matrix, MenuKit kit, ClientStats.Data stats) {
        float x = kit.x(PANEL_X + PANEL_WIDTH - COLUMN_WIDTH);
        float y = kit.y(LOWER_Y);
        float w = kit.s(COLUMN_WIDTH);
        kit.glass(matrix, x, y, w, kit.s(LOWER_HEIGHT), kit.s(15.0F), MenuKit.GLASS, MenuKit.GLASS_OUTLINE);
        drawPanelTitle(matrix, kit, HudKit.GEM, tr("Достижения", "Achievements"), x, y);

        Achievement[] achievements = {
                new Achievement(HudKit.CLOCK, tr("Новичок", "Newcomer"), tr("10 часов в игре", "10 hours in game"), stats.playMs / HOUR_MS, 10L),
                new Achievement(HudKit.USER, tr("Живёт тут", "Lives here"), tr("100 часов в игре", "100 hours in game"), stats.playMs / HOUR_MS, 100L),
                new Achievement(HudKit.SWORD, tr("Боец", "Fighter"), tr("1000 ударов", "1,000 hits"), stats.hits, 1000L),
                new Achievement(HudKit.AXE, tr("Машина", "Machine"), tr("50 000 ударов", "50,000 hits"), stats.hits, 50_000L),
                new Achievement(HudKit.SHIELD, tr("Везунчик", "Lucky"), tr("100 тотемов", "100 totems"), stats.totems, 100L),
                new Achievement(HudKit.RUNNING, tr("Марафонец", "Marathoner"), tr("100 км пешком", "100 km on foot"), (long) (stats.distance / 1000.0D), 100L),
                new Achievement(HudStyle.GLYPH_MUSIC, tr("Артист", "Performer"), tr("1000 эмоций", "1,000 emotes"), stats.emotes, 1000L)
        };
        FontRenderer titleFont = kit.medium(14.0F);
        FontRenderer detailFont = kit.medium(12.0F);
        float textX = x + kit.s(60.0F);
        float inner = w - kit.s(82.0F);
        for (int index = 0; index < achievements.length; index++) {
            Achievement achievement = achievements[index];
            boolean done = achievement.current >= achievement.goal;
            int accent = done ? MenuKit.GOLD : MenuKit.ACCENT;
            float rowY = y + kit.s(58.0F + index * 54.0F);
            float badge = kit.s(30.0F);
            kit.rect(matrix, x + kit.s(20.0F), rowY, badge, badge, kit.s(9.0F), done ? BADGE_FILL_DONE : BADGE_FILL, 0);
            kit.icon(matrix, achievement.icon, x + kit.s(20.0F), rowY, badge, badge, 15.0F, accent);
            kit.text(matrix, titleFont, achievement.title, textX, rowY, kit.line(14.0F), done ? MenuKit.GOLD : MenuKit.WHITE);
            float titleWidth = kit.width(titleFont, achievement.title);
            kit.text(matrix, detailFont, achievement.detail, textX + titleWidth + kit.s(10.0F), rowY + kit.s(1.0F), kit.line(12.0F), MenuKit.SOFT);
            String progress = done ? tr("Готово", "Done") : achievement.current + " / " + achievement.goal;
            float progressWidth = kit.width(detailFont, progress);
            kit.text(matrix, detailFont, progress, textX + inner - progressWidth, rowY + kit.s(1.0F), kit.line(12.0F), done ? MenuKit.GOLD : MenuKit.SOFT);
            bar(matrix, kit, textX, rowY + kit.s(25.0F), inner, achievement.current / (float) achievement.goal, accent);
        }
    }

    private void bar(MatrixStack matrix, MenuKit kit, float x, float y, float w, float value, int color) {
        float h = kit.s(6.0F);
        kit.rect(matrix, x, y, w, h, h * 0.5F, 0x14FFFFFF, 0);
        float fill = Math.max(0.0F, Math.min(1.0F, value));
        if (fill > 0.005F) kit.rect(matrix, x, y, Math.max(h, w * fill), h, h * 0.5F, color, 0);
    }

    private void drawBack(MatrixStack matrix, MenuKit kit, int mouseX, int mouseY) {
        float x = kit.x(960.0F - BACK_WIDTH / 2.0F);
        float y = kit.y(BACK_Y);
        float w = kit.s(BACK_WIDTH);
        float h = kit.s(BACK_HEIGHT);
        long now = System.nanoTime();
        float seconds = Math.min(0.05F, (now - lastFrameNanos) / 1.0E9F);
        lastFrameNanos = now;
        float hover = backHover.update(MenuKit.inside(mouseX, mouseY, x, y, w, h) ? 1.0F : 0.0F, 1.15F, seconds);
        kit.glass(matrix, x, y, w, h, kit.s(15.0F), MenuKit.mix(MenuKit.GLASS, MenuKit.ACCENT, hover), MenuKit.GLASS_OUTLINE);
        kit.textCenter(matrix, kit.medium(16.0F), tr("Назад", "Back"), x + w / 2.0F, y, h, MenuKit.mix(MenuKit.SOFT, MenuKit.WHITE, hover));
    }

    private static String duration(long millis) {
        long minutes = millis / 60_000L;
        if (minutes < 60L) return minutes + tr(" мин", " min");
        return minutes / 60L + tr(" ч ", " h ") + minutes % 60L + tr(" мин", " min");
    }

    private static String distance(double blocks) {
        if (blocks < 1000.0D) return Math.round(blocks) + tr(" бл", " bl");
        return String.format(java.util.Locale.ROOT, tr("%.1f км", "%.1f km"), blocks / 1000.0D);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        MenuKit kit = new MenuKit(width, height);
        if (click.buttonInfo().button() == 0 && MenuKit.inside(click.x(), click.y(), kit.x(960.0F - BACK_WIDTH / 2.0F),
                kit.y(BACK_Y), kit.s(BACK_WIDTH), kit.s(BACK_HEIGHT))) {
            close();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        ClientStats.save();
        mc.setScreen(parent);
    }

    private record Achievement(String icon, String title, String detail, long current, long goal) {
    }
}
