package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.stats.ClientStats;

import java.util.List;

public final class RecoinMainMenuScreen extends Screen implements QuickImports, RecoinPostGuiScreen {
    static final float FOOTER_Y = 1035.0F;
    private static final int SINGLEPLAYER = 0;
    private static final int MULTIPLAYER = 1;
    private static final int ACCOUNTS = 2;
    private static final int SETTINGS = 3;
    private static final int EXIT = 4;
    private static final int STATISTICS = 5;
    private final MenuMotion[] hover = motions(6);
    private final MenuMotion[] buttonAppear = motions(6);
    private final ParallaxMenuBackground background = new ParallaxMenuBackground();
    private final MenuFooter footer = new MenuFooter();
    private final LogoToy logo = new LogoToy();
    private long openedAt;
    private long lastFrameNanos;
    private long closingAt;
    private boolean animationStarted;
    private boolean introLogo;
    private Runnable pendingAction;

    public RecoinMainMenuScreen() {
        super(Text.literal("RecoinDLC"));
    }

    public static boolean isRecoinMenu(Screen screen) {
        return screen instanceof RecoinMainMenuScreen || screen instanceof AltManagerScreen || screen instanceof StatsScreen;
    }

    public void acceptIntroLogo() {
        introLogo = true;
    }

    @Override
    protected void init() {
        AltAccountStore.restoreLastAccount();
        openedAt = 0L;
        lastFrameNanos = System.nanoTime();
        closingAt = 0L;
        animationStarted = false;
        introLogo = false;
        pendingAction = null;
        for (MenuMotion motion : hover) motion.reset(0.0F);
        for (MenuMotion motion : buttonAppear) motion.reset(0.0F);
        footer.reset();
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
        renderMenuContent(context, mouseX, mouseY);
    }

    @Override
    public void tick() {
        ClientStats.touch();
        if (pendingAction != null && System.nanoTime() - closingAt >= 130_000_000L) {
            Runnable action = pendingAction;
            pendingAction = null;
            action.run();
        }
    }

    private void renderMenuContent(DrawContext context, int mouseX, int mouseY) {
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            blur.beginFrame();
            beginAnimationFrame();
            float frameSeconds = frameSeconds();
            MenuKit kit = new MenuKit(width, height);
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            float previousAlpha = Render2DUtil.getRenderAlpha();
            float menuAlpha = previousAlpha * introAnimation();
            Render2DUtil.setRenderAlpha(introLogo && pendingAction == null ? previousAlpha : menuAlpha);
            context.getMatrices().pushMatrix();
            try {
                logo.draw(context, kit.x(922.0F), kit.y(178.0F), kit.s(75.0F), kit.s(38.0F),
                        Render2DUtil.applyRenderAlpha(MenuKit.ACCENT), mouseX, mouseY);
                Render2DUtil.setRenderAlpha(menuAlpha);
                kit.heading(context, "Welcome to ", MenuKit.RECOIN_SCRIPT, kit.y(351.0F));
                kit.textCenter(matrix, kit.medium(18.0F), "Your comfort and advantage in every game",
                        kit.x(960.0F), kit.y(391.0F), kit.line(18.0F), MenuKit.MUTED);

                List<ButtonLayout> buttons = layouts(kit);
                float elapsedMs = (System.nanoTime() - openedAt) / 1_000_000.0F;
                for (int index = 0; index < buttons.size(); index++) {
                    ButtonLayout button = buttons.get(index);
                    boolean hovered = MenuKit.inside(mouseX, mouseY, button.x(), button.y(), button.width(), button.height());
                    float hoverValue = hover[index].update(hovered ? 1.0F : 0.0F, 1.15F, frameSeconds);
                    float delay = introLogo ? 60F + index * 52F : index * 20F;
                    float buttonIntro = buttonAppear[index].update(elapsedMs >= delay ? 1F : 0F, 0.75F, frameSeconds);
                    float buttonAlpha = Render2DUtil.getRenderAlpha();
                    Render2DUtil.setRenderAlpha(buttonAlpha * buttonIntro);
                    drawButton(context, matrix, kit, button, index, hoverValue);
                    Render2DUtil.setRenderAlpha(buttonAlpha);
                }

                footer.render(context, matrix, kit, FOOTER_Y, mouseX, mouseY, frameSeconds);
                drawAccount(context, matrix, kit);
                kit.disclaimer(matrix, 39.0F, 1020.0F);
                FontRenderer.flushQueuedText(context);
            } finally {
                context.getMatrices().popMatrix();
                Render2DUtil.setRenderAlpha(previousAlpha);
            }
        } finally {
            blur.setLiveMode(false);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setQueuedShapeActive(false);
        }
    }

    private void drawAccount(DrawContext context, MatrixStack matrix, MenuKit kit) {
        String name = mc.getSession().getUsername();
        kit.face(context, name, kit.left(25.0F), kit.top(26.0F), kit.s(27.0F), kit.s(7.0F));
        kit.text(matrix, kit.medium(12.0F), "Logged in as:", kit.left(63.0F), kit.top(27.0F), kit.line(12.0F), MenuKit.MUTED);
        kit.text(matrix, kit.medium(13.0F), name, kit.left(63.0F), kit.top(39.0F), kit.line(13.0F), MenuKit.WHITE);
    }

    private void drawButton(DrawContext context, MatrixStack matrix, MenuKit kit, ButtonLayout button, int index, float hover) {
        float x = button.x();
        float y = button.y();
        float w = button.width();
        float h = button.height();
        int content = MenuKit.mix(MenuKit.SOFT, MenuKit.WHITE, hover);
        if (index <= SETTINGS) {
            kit.glass(matrix, x, y, w, h, kit.s(15.0F),
                    MenuKit.mix(MenuKit.GLASS, MenuKit.ACCENT, hover), MenuKit.GLASS_OUTLINE);
            kit.text(matrix, kit.medium(16.0F), button.action().label(), x + kit.s(22.0F), y, h, content);
            float iconRight = index == SETTINGS ? 34.0F : 36.0F;
            kit.icon(matrix, button.action().icon(), x + w - kit.s(iconRight), y, kit.s(15.0F), h, 15.0F, content);
        } else if (index == EXIT) {
            kit.glass(matrix, x, y, w, h, kit.s(15.0F),
                    MenuKit.mix(0x40FF5F5F, 0x66FF5F5F, hover), MenuKit.GLASS_OUTLINE);
            kit.icon(matrix, button.action().icon(), x, y, w, h, 15.0F, MenuKit.DANGER);
        } else if (index == STATISTICS) {
            kit.glass(matrix, x, y, w, h, kit.s(15.0F),
                    MenuKit.mix(MenuKit.GLASS, MenuKit.ACCENT, hover), MenuKit.GLASS_OUTLINE);
            float barWidth = kit.s(4.0F);
            float gap = kit.s(3.0F);
            float floor = y + h / 2.0F + kit.s(8.0F);
            float startX = x + (w - barWidth * 3.0F - gap * 2.0F) / 2.0F;
            float[] heights = {7.0F, 16.0F, 11.0F};
            for (int bar = 0; bar < heights.length; bar++) {
                float barHeight = kit.s(heights[bar]);
                kit.rect(matrix, startX + bar * (barWidth + gap), floor - barHeight, barWidth, barHeight, kit.s(1.5F), content, 0);
            }
        }
    }

    private List<ButtonLayout> layouts(MenuKit kit) {
        return List.of(
                new ButtonLayout(new MenuAction("Singleplayer", "\uE0BE", () -> mc.setScreen(new SelectWorldScreen(this))),
                        kit.x(781.0F), kit.y(460.0F), kit.s(358.0F), kit.s(50.0F)),
                new ButtonLayout(new MenuAction("Multiplayer", "\uE022", () -> mc.setScreen(new MultiplayerScreen(this))),
                        kit.x(781.0F), kit.y(516.0F), kit.s(358.0F), kit.s(50.0F)),
                new ButtonLayout(new MenuAction("Accounts", "\uE023", () -> mc.setScreen(new AltManagerScreen(this))),
                        kit.x(781.0F), kit.y(572.0F), kit.s(358.0F), kit.s(50.0F)),
                new ButtonLayout(new MenuAction("Settings", "\uE00B", () -> mc.setScreen(new OptionsScreen(this, mc.options))),
                        kit.x(781.0F), kit.y(628.0F), kit.s(238.0F), kit.s(50.0F)),
                new ButtonLayout(new MenuAction("Exit", "\uE06B", mc::scheduleStop),
                        kit.x(1089.0F), kit.y(628.0F), kit.s(50.0F), kit.s(50.0F)),
                new ButtonLayout(new MenuAction("Statistics", "", () -> mc.setScreen(new StatsScreen(this))),
                        kit.x(1029.0F), kit.y(628.0F), kit.s(50.0F), kit.s(50.0F))
        );
    }

    private float introAnimation() {
        float t = Math.max(0.0F, Math.min(1.0F, (System.nanoTime() - openedAt) / 160_000_000.0F));
        float appear = t * t * (3.0F - 2.0F * t);
        if (pendingAction == null) return appear;
        float closing = Math.max(0.0F, Math.min(1.0F, (System.nanoTime() - closingAt) / 130_000_000.0F));
        return appear * (1.0F - closing * closing * (3.0F - 2.0F * closing));
    }

    private void beginAnimationFrame() {
        if (animationStarted) return;
        openedAt = System.nanoTime();
        lastFrameNanos = openedAt;
        animationStarted = true;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (pendingAction != null) return true;
        if (click.buttonInfo().button() == 0) {
            MenuKit kit = new MenuKit(width, height);
            if (logo.press(click.x(), click.y(), kit.x(922.0F), kit.y(178.0F), kit.s(75.0F), kit.s(38.0F))) return true;
            if (footer.click(new MenuKit(width, height), FOOTER_Y, click.x(), click.y())) return true;
            for (ButtonLayout button : layouts(new MenuKit(width, height))) {
                if (MenuKit.inside(click.x(), click.y(), button.x(), button.y(), button.width(), button.height())) {
                    startClosing(button.action().action());
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (logo.release()) return true;
        return super.mouseReleased(click);
    }

    private void startClosing(Runnable action) {
        pendingAction = action;
        closingAt = System.nanoTime();
    }

    private float frameSeconds() {
        long now = System.nanoTime();
        float seconds = Math.min(0.05F, Math.max(0.0F, (now - lastFrameNanos) / 1_000_000_000.0F));
        lastFrameNanos = now;
        return seconds;
    }

    private static MenuMotion[] motions(int count) {
        MenuMotion[] motions = new MenuMotion[count];
        for (int index = 0; index < count; index++) motions[index] = new MenuMotion();
        return motions;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private record MenuAction(String label, String icon, Runnable action) { }
    private record ButtonLayout(MenuAction action, float x, float y, float width, float height) { }
}
