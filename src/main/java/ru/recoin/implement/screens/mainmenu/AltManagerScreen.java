package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.session.Session;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.ItemGuiAlpha;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.core.Main;
import ru.recoin.mixins.MinecraftClientSessionAccessor;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class AltManagerScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen, QuickImports, RecoinPostGuiScreen {
    private static final float FIELD_X = 711.0F;
    private static final float FIELD_WIDTH = 494.0F;
    private static final float FIELD_HEIGHT = 50.0F;
    private static final float SEARCH_Y = 418.0F;
    private static final float LIST_Y = 483.0F;
    private static final float ROW_HEIGHT = 55.0F;
    private static final float ROW_STEP = 59.0F;
    private static final float MICROSOFT_Y = 789.0F;
    private static final float CREATE_Y = 849.0F;
    private static final float CREATE_WIDTH = 433.0F;
    private static final float SHUFFLE_X = 1155.0F;
    private static final float RADIUS = 15.0F;
    private static final int VISIBLE_ACCOUNTS = 5;
    private static final float ALT_FOOTER_Y = 1032.0F;
    private static final long OPEN_ANIMATION_MS = 160L;
    private static final long CLOSE_ANIMATION_MS = 130L;
    private static final String SEARCH_ICON = "\uE045";
    private static final String FAVORITE_ICON = "\uE01F";
    private static final String DELETE_ICON = "\uE025";
    private static final String ARROW_ICON = "\uE06C";
    private static final String SHUFFLE_ICON = "\uE0B4";
    private static final String USER_ICON = "\uE079";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final Screen parent;
    private final List<String> accounts = new ArrayList<>();
    private final Set<String> favorites = new LinkedHashSet<>();
    private final Set<String> generatedNicknames = new LinkedHashSet<>();
    private final Map<String, String> dates = new LinkedHashMap<>();
    private final Map<String, MenuMotion> rowHover = new LinkedHashMap<>();
    private final Map<String, MenuMotion> rowAppear = new LinkedHashMap<>();
    private final Map<String, Float> animatedRowPositions = new LinkedHashMap<>();
    private final MenuMotion microsoftHover = new MenuMotion();
    private final MenuMotion shuffleHover = new MenuMotion();
    private final MenuMotion searchHover = new MenuMotion();
    private final MenuMotion createHover = new MenuMotion();
    private final ParallaxMenuBackground background = new ParallaxMenuBackground();
    private final MenuFooter footer = new MenuFooter();

    private String input = "";
    private String search = "";
    private Field focus = Field.CREATE;
    private String selected;
    private String lastAccount;
    private float scroll;
    private float animatedScroll;
    private String pressedAccount;
    private double pressedAccountY;
    private double dragPointerY;
    private boolean draggingAccount;
    private long openedAt;
    private long closingAt;
    private long lastFrameNanos;
    private long invalidUntil;
    private final MicrosoftLogin microsoft = MicrosoftLogin.shared();
    private final Map<String, String> microsoftTokens = new LinkedHashMap<>();
    private long syncedMicrosoftAt;
    private boolean initialized;
    private boolean closing;
    private boolean animationStarted;

    AltManagerScreen(Screen parent) {
        super(Text.literal(ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian()
                ? "Менеджер аккаунтов" : "Account Manager"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (!initialized) {
            AltAccountStore.Snapshot snapshot = AltAccountStore.load();
            accounts.addAll(snapshot.accounts());
            favorites.addAll(snapshot.favorites());
            generatedNicknames.addAll(snapshot.generated());
            lastAccount = snapshot.lastAccount();
            dates.putAll(snapshot.dates());
            microsoftTokens.putAll(snapshot.microsoft());
            syncedMicrosoftAt = microsoft.finishedAt();
            selected = stored(mc.getSession().getUsername());
            ensureDates();
            for (int index = 0; index < accounts.size(); index++) {
                animatedRowPositions.put(accounts.get(index), (float) index);
            }
            initialized = true;
        }
        clampScroll();
        animatedScroll = scroll;
        openedAt = 0L;
        lastFrameNanos = System.nanoTime();
        animationStarted = false;
        microsoftHover.reset(0.0F);
        shuffleHover.reset(0.0F);
        searchHover.reset(0.0F);
        createHover.reset(0.0F);
        footer.reset();
        rowHover.values().forEach(motion -> motion.reset(0.0F));
        rowAppear.clear();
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

    private void renderMenuContent(DrawContext context, int mouseX, int mouseY) {
        Render2DUtil.setActiveContext(context);
        Render2DUtil.setQueuedShapeActive(true);
        try {
            blur.beginFrame();
            beginAnimationFrame();
            MenuKit kit = kit();
            float frameSeconds = frameSeconds();
            updateAnimations(kit, mouseX, mouseY, frameSeconds);
            float oldAlpha = Render2DUtil.getRenderAlpha();
            Render2DUtil.setRenderAlpha(oldAlpha * transitionAnimation());
            context.getMatrices().pushMatrix();
            MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
            try {
                kit.logo(context, 923.0F, 166.0F);
                kit.heading(context, "Manage Without ", MenuKit.LIMITS_SCRIPT, kit.y(343.0F));
                kit.textCenter(matrix, kit.medium(18.0F), "Switch between accounts effortlessly and stay in control",
                        kit.x(960.0F), kit.y(377.0F), kit.line(18.0F), MenuKit.MUTED);
                drawSearch(matrix, kit);
                FontRenderer.flushQueuedText(context);
                drawAccounts(context, matrix, kit, mouseX, mouseY);
                drawBottom(matrix, kit);
                footer.render(context, matrix, kit, ALT_FOOTER_Y, mouseX, mouseY, frameSeconds);
                kit.disclaimer(matrix, 28.0F, 1017.0F);
                FontRenderer.flushQueuedText(context);
            } finally {
                context.getMatrices().popMatrix();
                Render2DUtil.setRenderAlpha(oldAlpha);
            }
        } finally {
            blur.setLiveMode(false);
            Render2DUtil.setActiveContext(null);
            Render2DUtil.setQueuedShapeActive(false);
        }
    }

    private void drawSearch(MatrixStack matrix, MenuKit kit) {
        float x = kit.x(FIELD_X);
        float y = kit.y(SEARCH_Y);
        kit.glass(matrix, x, y, kit.s(FIELD_WIDTH), kit.s(FIELD_HEIGHT), kit.s(RADIUS),
                MenuKit.mix(MenuKit.GLASS, MenuKit.GLASS_HOVER, searchHover.value()),
                focus == Field.SEARCH ? 0x5287BDFF : MenuKit.GLASS_OUTLINE);
        drawField(matrix, kit, search, "Search...", focus == Field.SEARCH, x, y);
        kit.icon(matrix, SEARCH_ICON, kit.x(1167.0F), y, kit.s(14.0F), kit.s(FIELD_HEIGHT), 14.0F,
                focus == Field.SEARCH ? MenuKit.WHITE : MenuKit.SOFT);
    }

    private void drawField(MatrixStack matrix, MenuKit kit, String value, String placeholder, boolean focused, float x, float y) {
        FontRenderer font = kit.medium(16.0F);
        float textX = x + kit.s(23.0F);
        float boxHeight = kit.s(FIELD_HEIGHT);
        kit.text(matrix, font, value.isEmpty() ? placeholder : value, textX, y, boxHeight,
                value.isEmpty() ? MenuKit.MUTED : MenuKit.WHITE);
        if (focused && (System.currentTimeMillis() / 500L) % 2L == 0L) {
            float caret = textX + (value.isEmpty() ? 0.0F : kit.width(font, value) + kit.s(2.0F));
            kit.rect(matrix, caret, y + kit.s(16.0F), Math.max(0.5F, kit.s(1.5F)), kit.s(18.0F),
                    0.0F, MenuKit.ACCENT, 0);
        }
    }

    private void drawAccounts(DrawContext context, MatrixStack matrix, MenuKit kit, int mouseX, int mouseY) {
        List<String> visible = visible();
        float listX = kit.x(FIELD_X);
        float listY = kit.y(LIST_Y);
        float listWidth = kit.s(FIELD_WIDTH);
        float viewportHeight = viewportHeight(kit);
        int start = Math.max(0, (int) Math.floor(animatedScroll) - 2);
        int end = Math.min(visible.size(), (int) Math.ceil(animatedScroll + VISIBLE_ACCOUNTS) + 2);
        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), listX, listY, listWidth, viewportHeight);
        String current = mc.getSession().getUsername();
        FontRenderer labelFont = kit.medium(12.0F);
        FontRenderer nameFont = kit.medium(13.0F);
        for (int index = start; index < end; index++) {
            String account = visible.get(index);
            float rowY = rowY(kit, account, index);
            float rowHeight = kit.s(ROW_HEIGHT);
            if (draggingAccount && account.equalsIgnoreCase(pressedAccount)) {
                rowY = (float) Math.max(listY - rowHeight * 0.35F,
                        Math.min(dragPointerY - rowHeight / 2.0F, listY + viewportHeight - rowHeight * 0.65F));
            }
            float rowAlpha = rowAppear.computeIfAbsent(account, ignored -> new MenuMotion()).value();
            float oldAlpha = Render2DUtil.getRenderAlpha();
            Render2DUtil.setRenderAlpha(oldAlpha * rowAlpha);
            try {
                float hover = rowHover.computeIfAbsent(account, ignored -> new MenuMotion()).value();
                boolean active = account.equalsIgnoreCase(current);
                float visibleTop = Math.max(rowY, listY);
                float visibleBottom = Math.min(rowY + rowHeight, listY + viewportHeight);
                if (visibleBottom > visibleTop) {
                    kit.backdrop(matrix, listX, visibleTop, listWidth, visibleBottom - visibleTop, kit.s(RADIUS));
                }
                kit.rect(matrix, listX, rowY, listWidth, rowHeight, kit.s(RADIUS),
                        MenuKit.mix(MenuKit.GLASS, MenuKit.GLASS_HOVER, hover),
                        MenuKit.GLASS_OUTLINE);
                if (active) kit.outline(matrix, listX, rowY, listWidth, rowHeight, kit.s(RADIUS), MenuKit.ACCENT, 2.0F);
                float faceX = kit.x(733.0F);
                float faceY = rowY + kit.s(13.0F);
                ItemGuiAlpha.render(rowAlpha, () -> kit.face(context, account, faceX, faceY, kit.s(30.0F), kit.s(8.0F)));
                String label = active ? "Logged in as:" : "Created: " + dateFor(account);
                kit.text(matrix, labelFont, label, kit.x(773.0F), rowY + kit.s(13.0F), kit.line(12.0F), MenuKit.MUTED);
                kit.text(matrix, nameFont, account, kit.x(773.0F), rowY + kit.s(27.0F), kit.line(13.0F), MenuKit.WHITE);
                kit.icon(matrix, FAVORITE_ICON, kit.x(1141.0F), rowY + kit.s(21.0F), 13.0F,
                        isFavorite(account) ? MenuKit.GOLD : MenuKit.SOFT);
                boolean deleteHovered = MenuKit.inside(mouseX, mouseY, kit.x(1162.0F), rowY, kit.s(23.0F), rowHeight);
                kit.icon(matrix, DELETE_ICON, kit.x(1167.0F), rowY + kit.s(21.0F), 13.0F,
                        deleteHovered ? MenuKit.DANGER : MenuKit.mix(MenuKit.SOFT, 0x99FF5F5F, hover));
            } finally {
                Render2DUtil.setRenderAlpha(oldAlpha);
            }
        }
        if (visible.isEmpty()) {
            kit.textCenter(matrix, kit.medium(14.0F), search.isEmpty() ? "No accounts yet" : "Nothing found",
                    kit.x(960.0F), listY + kit.s(18.0F), kit.line(14.0F), MenuKit.MUTED);
        }
        FontRenderer.flushQueuedText(context);
        scissor.pop();
    }

    private String microsoftLabel() {
        long sinceFinish = System.currentTimeMillis() - microsoft.finishedAt();
        return switch (microsoft.stage()) {
            case CODE -> "Code " + microsoft.userCode() + " copied, paste it in the browser";
            case SIGNING_IN -> "Signing in...";
            case DONE -> sinceFinish < 4_000L ? "Logged in as " + microsoft.message() : "Continue with Microsoft";
            case FAILED -> sinceFinish < 5_000L ? microsoft.message() : "Continue with Microsoft";
            default -> "Continue with Microsoft";
        };
    }

    private void drawBottom(MatrixStack matrix, MenuKit kit) {
        float x = kit.x(FIELD_X);
        float microsoftY = kit.y(MICROSOFT_Y);
        float fieldHeight = kit.s(FIELD_HEIGHT);
        kit.rect(matrix, x, microsoftY, kit.s(FIELD_WIDTH), fieldHeight, kit.s(RADIUS),
                MenuKit.mix(MenuKit.ACCENT, 0xFFA3CCFF, microsoftHover.value()), 0);
        kit.text(matrix, kit.medium(16.0F), kit.fitText(kit.medium(16.0F), microsoftLabel(), kit.s(420.0F)),
                kit.x(737.0F), microsoftY, fieldHeight, MenuKit.WHITE);
        kit.icon(matrix, ARROW_ICON, kit.x(1170.0F), microsoftY, kit.s(14.0F), fieldHeight, 14.0F, MenuKit.WHITE);

        float createY = kit.y(CREATE_Y);
        boolean invalid = System.currentTimeMillis() < invalidUntil;
        kit.glass(matrix, x, createY, kit.s(CREATE_WIDTH), fieldHeight, kit.s(RADIUS),
                MenuKit.mix(MenuKit.GLASS, MenuKit.GLASS_HOVER, createHover.value()),
                invalid ? 0xA6FF5F5F : focus == Field.CREATE ? 0x5287BDFF : MenuKit.GLASS_OUTLINE);
        drawField(matrix, kit, input, "Create once...", focus == Field.CREATE, x, createY);
        kit.icon(matrix, USER_ICON, kit.x(1107.0F), createY, kit.s(16.0F), fieldHeight, 16.0F,
                input.isEmpty() ? MenuKit.SOFT : MenuKit.WHITE);

        float shuffleX = kit.x(SHUFFLE_X);
        kit.glass(matrix, shuffleX, createY, fieldHeight, fieldHeight, kit.s(RADIUS),
                MenuKit.mix(MenuKit.GLASS, MenuKit.GLASS_HOVER, shuffleHover.value()), MenuKit.GLASS_OUTLINE);
        kit.icon(matrix, SHUFFLE_ICON, shuffleX, createY, fieldHeight, fieldHeight, 14.0F,
                MenuKit.mix(MenuKit.SOFT, MenuKit.WHITE, shuffleHover.value()));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing || click.buttonInfo().button() != 0 || transitionAnimation() < 0.8F) return true;
        pressedAccount = null;
        draggingAccount = false;
        MenuKit kit = kit();
        double mx = click.x();
        double my = click.y();
        float x = kit.x(FIELD_X);
        float fieldHeight = kit.s(FIELD_HEIGHT);

        if (footer.click(kit, ALT_FOOTER_Y, mx, my)) return true;
        if (MenuKit.inside(mx, my, x, kit.y(SEARCH_Y), kit.s(FIELD_WIDTH), fieldHeight)) {
            focus = Field.SEARCH;
            return true;
        }
        if (MenuKit.inside(mx, my, x, kit.y(MICROSOFT_Y), kit.s(FIELD_WIDTH), fieldHeight)) {
            if (microsoft.busy()) microsoft.cancel();
            else microsoft.start();
            return true;
        }
        if (MenuKit.inside(mx, my, kit.x(1097.0F), kit.y(CREATE_Y), kit.s(36.0F), fieldHeight)) {
            focus = Field.CREATE;
            saveInput();
            return true;
        }
        if (MenuKit.inside(mx, my, x, kit.y(CREATE_Y), kit.s(CREATE_WIDTH), fieldHeight)) {
            focus = Field.CREATE;
            return true;
        }
        if (MenuKit.inside(mx, my, kit.x(SHUFFLE_X), kit.y(CREATE_Y), fieldHeight, fieldHeight)) {
            addRandomAccount();
            return true;
        }

        float listY = kit.y(LIST_Y);
        float listWidth = kit.s(FIELD_WIDTH);
        if (!MenuKit.inside(mx, my, x, listY, listWidth, viewportHeight(kit))) {
            focus = Field.NONE;
            return true;
        }
        List<String> visible = visible();
        int start = Math.max(0, (int) Math.floor(animatedScroll) - 2);
        int end = Math.min(visible.size(), (int) Math.ceil(animatedScroll + VISIBLE_ACCOUNTS) + 2);
        for (int index = start; index < end; index++) {
            String account = visible.get(index);
            float rowY = rowY(kit, account, index);
            float rowHeight = kit.s(ROW_HEIGHT);
            if (!MenuKit.inside(mx, my, x, rowY, listWidth, rowHeight)) continue;
            if (MenuKit.inside(mx, my, kit.x(1136.0F), rowY, kit.s(23.0F), rowHeight)) {
                toggleFavorite(account);
            } else if (MenuKit.inside(mx, my, kit.x(1162.0F), rowY, kit.s(23.0F), rowHeight)) {
                delete(account);
            } else {
                selected = account;
                pressedAccount = account;
                pressedAccountY = my;
                dragPointerY = my;
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (closing || click.buttonInfo().button() != 0 || pressedAccount == null) return false;
        double mouseY = click.y();
        dragPointerY = mouseY;
        if (!search.isEmpty()) return true;
        if (!draggingAccount && Math.abs(mouseY - pressedAccountY) >= 3.0D) draggingAccount = true;
        if (!draggingAccount) return true;

        MenuKit kit = kit();
        float listY = kit.y(LIST_Y);
        float edge = kit.s(28.0F);
        float max = Math.max(0.0F, accounts.size() - VISIBLE_ACCOUNTS);
        if (mouseY < listY + edge) scroll = Math.max(0.0F, scroll - 0.18F);
        if (mouseY > listY + viewportHeight(kit) - edge) scroll = Math.min(max, scroll + 0.18F);

        int current = indexOfAccount(pressedAccount);
        int target = Math.max(0, Math.min(accounts.size() - 1,
                (int) Math.floor((mouseY - listY) / kit.s(ROW_STEP) + animatedScroll)));
        if (current >= 0 && target != current) {
            String account = accounts.remove(current);
            accounts.add(target, account);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (pressedAccount != null) {
            String account = pressedAccount;
            boolean wasDragging = draggingAccount;
            if (wasDragging) {
                MenuKit kit = kit();
                float position = (float) ((dragPointerY - kit.s(ROW_HEIGHT) / 2.0F - kit.y(LIST_Y))
                        / kit.s(ROW_STEP) + animatedScroll);
                animatedRowPositions.put(account, position);
            }
            pressedAccount = null;
            draggingAccount = false;
            if (wasDragging) saveAccounts();
            else switchAccount(account);
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (closing) return true;
        MenuKit kit = kit();
        if (!MenuKit.inside(mouseX, mouseY, kit.x(FIELD_X), kit.y(LIST_Y), kit.s(FIELD_WIDTH), viewportHeight(kit))) return false;
        float max = Math.max(0.0F, visible().size() - VISIBLE_ACCOUNTS);
        scroll = Math.max(0.0F, Math.min(max, Math.round(scroll) - Math.signum((float) verticalAmount)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput key) {
        if (closing) return true;
        if (key.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        if (key.key() == GLFW.GLFW_KEY_TAB) {
            focus = focus == Field.SEARCH ? Field.CREATE : Field.SEARCH;
            return true;
        }
        if (focus == Field.NONE) return true;
        if (key.key() == GLFW.GLFW_KEY_BACKSPACE) {
            if (focus == Field.SEARCH && !search.isEmpty()) {
                search = search.substring(0, search.length() - 1);
                clampScroll();
            } else if (focus == Field.CREATE && !input.isEmpty()) {
                input = input.substring(0, input.length() - 1);
            }
            return true;
        }
        if (key.key() == GLFW.GLFW_KEY_V && (key.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            appendInput(mc.keyboard.getClipboard());
            return true;
        }
        if ((key.key() == GLFW.GLFW_KEY_ENTER || key.key() == GLFW.GLFW_KEY_KP_ENTER) && focus == Field.CREATE) {
            saveInput();
            return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput chars) {
        if (closing || focus == Field.NONE) return true;
        appendInput(chars.asString());
        return true;
    }

    private void addRandomAccount() {
        String generated = RandomNicknamePool.next(generatedNicknames, accounts);
        if (generated == null) {
            invalidUntil = System.currentTimeMillis() + 1200L;
            return;
        }
        generatedNicknames.add(generated);
        input = generated;
        focus = Field.CREATE;
        saveInput();
    }

    private void appendInput(String text) {
        if (text == null || text.isEmpty()) return;
        for (char raw : text.toCharArray()) {
            char character = keyboardLayoutCharacter(raw);
            if (!validCharacter(character)) continue;
            if (focus == Field.SEARCH && search.length() < 16) search += character;
            else if (focus == Field.CREATE && input.length() < 16) input += character;
        }
        if (focus == Field.SEARCH) {
            scroll = 0.0F;
            clampScroll();
        }
    }

    private static char keyboardLayoutCharacter(char character) {
        String russian = "йцукенгшщзфывапролдячсмить";
        String english = "qwertyuiopasdfghjklzxcvbnm";
        boolean upper = Character.isUpperCase(character);
        int index = russian.indexOf(Character.toLowerCase(character));
        if (index < 0) return character;
        char mapped = english.charAt(index);
        return upper ? Character.toUpperCase(mapped) : mapped;
    }

    private void saveInput() {
        String name = input.trim();
        if (!valid(name)) {
            invalidUntil = System.currentTimeMillis() + 1_200L;
            return;
        }
        String existing = stored(name);
        if (existing == null) {
            accounts.add(name);
            selected = name;
            dates.put(name, LocalDate.now().format(DATE_FORMAT));
            animatedRowPositions.put(name, (float) (accounts.size() - 1));
            search = "";
            scroll = Math.max(0, accounts.size() - VISIBLE_ACCOUNTS);
            saveAccounts();
        } else {
            selected = existing;
        }
        input = "";
    }

    private void delete(String name) {
        accounts.removeIf(account -> account.equalsIgnoreCase(name));
        favorites.removeIf(account -> account.equalsIgnoreCase(name));
        dates.keySet().removeIf(account -> account.equalsIgnoreCase(name));
        microsoftTokens.keySet().removeIf(account -> account.equalsIgnoreCase(name));
        rowHover.keySet().removeIf(account -> account.equalsIgnoreCase(name));
        animatedRowPositions.keySet().removeIf(account -> account.equalsIgnoreCase(name));
        if (name.equalsIgnoreCase(selected == null ? "" : selected)) selected = stored(mc.getSession().getUsername());
        clampScroll();
        saveAccounts();
    }

    private void toggleFavorite(String name) {
        if (isFavorite(name)) {
            favorites.removeIf(account -> account.equalsIgnoreCase(name));
        } else {
            favorites.add(name);
            int index = indexOfAccount(name);
            if (index > 0) {
                String account = accounts.remove(index);
                accounts.add(0, account);
            }
            scroll = 0.0F;
            selected = name;
        }
        saveAccounts();
    }

    private boolean isFavorite(String name) {
        return favorites.stream().anyMatch(account -> account.equalsIgnoreCase(name));
    }

    private void switchAccount(String name) {
        String refreshToken = microsoftToken(name);
        if (refreshToken != null) {
            microsoft.refresh(refreshToken);
        } else {
            if (microsoft.busy()) microsoft.cancel();
            ((MinecraftClientSessionAccessor) mc).recoin$setSession(
                    new Session(name, MenuKit.offlineUuid(name), "", Optional.empty(), Optional.empty()));
        }
        selected = name;
        lastAccount = name;
        saveAccounts();
    }

    private void saveAccounts() {
        AltAccountStore.save(new AltAccountStore.Snapshot(accounts, favorites, dates, generatedNicknames, lastAccount,
                microsoftTokens));
    }

    private void ensureDates() {
        String today = LocalDate.now().format(DATE_FORMAT);
        for (String account : accounts) {
            if (dateForExisting(account) == null) dates.put(account, today);
        }
        saveAccounts();
    }

    private String dateFor(String account) {
        String date = dateForExisting(account);
        return date == null ? LocalDate.now().format(DATE_FORMAT) : date;
    }

    private String dateForExisting(String account) {
        return dates.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(account))
                .map(Map.Entry::getValue).findFirst().orElse(null);
    }

    private String stored(String name) {
        if (name == null) return null;
        return accounts.stream().filter(account -> account.equalsIgnoreCase(name)).findFirst().orElse(null);
    }

    private int indexOfAccount(String name) {
        if (name == null) return -1;
        for (int index = 0; index < accounts.size(); index++) {
            if (accounts.get(index).equalsIgnoreCase(name)) return index;
        }
        return -1;
    }

    private List<String> visible() {
        if (search.isEmpty()) return accounts;
        String query = search.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String account : accounts) {
            if (account.toLowerCase(Locale.ROOT).contains(query)) result.add(account);
        }
        return result;
    }

    private float rowY(MenuKit kit, String account, int index) {
        float position = animatedRowPositions.getOrDefault(account, (float) index);
        return kit.y(LIST_Y) + (position - animatedScroll) * kit.s(ROW_STEP);
    }

    private String microsoftToken(String name) {
        for (Map.Entry<String, String> entry : microsoftTokens.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) return entry.getValue();
        }
        return null;
    }

    private void syncMicrosoftAccounts() {
        if (microsoft.stage() != MicrosoftLogin.Stage.DONE || microsoft.finishedAt() == syncedMicrosoftAt) return;
        syncedMicrosoftAt = microsoft.finishedAt();
        AltAccountStore.Snapshot snapshot = AltAccountStore.load();
        microsoftTokens.clear();
        microsoftTokens.putAll(snapshot.microsoft());
        for (String account : snapshot.accounts()) {
            if (indexOfAccount(account) < 0) {
                accounts.add(account);
                animatedRowPositions.put(account, (float) (accounts.size() - 1));
            }
        }
        for (Map.Entry<String, String> entry : snapshot.dates().entrySet()) dates.putIfAbsent(entry.getKey(), entry.getValue());
        selected = stored(mc.getSession().getUsername());
        lastAccount = selected;
    }

    private void updateAnimations(MenuKit kit, int mouseX, int mouseY, float seconds) {
        syncMicrosoftAccounts();
        animatedScroll = MenuMotion.interpolate(animatedScroll, scroll, 2.0F, seconds);
        if (Math.abs(animatedScroll - scroll) < 0.001F) animatedScroll = scroll;

        float x = kit.x(FIELD_X);
        float fieldHeight = kit.s(FIELD_HEIGHT);
        searchHover.update(MenuKit.inside(mouseX, mouseY, x, kit.y(SEARCH_Y), kit.s(FIELD_WIDTH), fieldHeight) ? 1.0F : 0.0F, 4.0F, seconds);
        microsoftHover.update(MenuKit.inside(mouseX, mouseY, x, kit.y(MICROSOFT_Y), kit.s(FIELD_WIDTH), fieldHeight) ? 1.0F : 0.0F, 4.0F, seconds);
        createHover.update(MenuKit.inside(mouseX, mouseY, x, kit.y(CREATE_Y), kit.s(CREATE_WIDTH), fieldHeight) ? 1.0F : 0.0F, 4.0F, seconds);
        shuffleHover.update(MenuKit.inside(mouseX, mouseY, kit.x(SHUFFLE_X), kit.y(CREATE_Y), fieldHeight, fieldHeight) ? 1.0F : 0.0F, 4.0F, seconds);

        float listY = kit.y(LIST_Y);
        float listWidth = kit.s(FIELD_WIDTH);
        boolean inList = MenuKit.inside(mouseX, mouseY, x, listY, listWidth, viewportHeight(kit));
        List<String> visible = visible();
        for (int index = 0; index < visible.size(); index++) {
            String account = visible.get(index);
            float position = animatedRowPositions.getOrDefault(account, (float) index);
            if (!(draggingAccount && account.equalsIgnoreCase(pressedAccount))) {
                position = MenuMotion.interpolate(position, index, 1.5F, seconds);
                if (Math.abs(position - index) < 0.001F) position = index;
                animatedRowPositions.put(account, position);
            }
            float rowY = listY + (position - animatedScroll) * kit.s(ROW_STEP);
            boolean hovered = inList && MenuKit.inside(mouseX, mouseY, x, rowY, listWidth, kit.s(ROW_HEIGHT));
            rowHover.computeIfAbsent(account, ignored -> new MenuMotion()).update(hovered ? 1.0F : 0.0F, 4.0F, seconds);
            rowAppear.computeIfAbsent(account, ignored -> new MenuMotion()).update(1.0F, 0.75F, seconds);
        }
    }

    private float frameSeconds() {
        long now = System.nanoTime();
        float seconds = Math.min(0.05F, Math.max(0.0F, (now - lastFrameNanos) / 1_000_000_000.0F));
        lastFrameNanos = now;
        return seconds;
    }

    private void beginAnimationFrame() {
        if (animationStarted) return;
        openedAt = System.nanoTime();
        lastFrameNanos = openedAt;
        animationStarted = true;
    }

    private float transitionAnimation() {
        if (!animationStarted) return 0.0F;
        long elapsed = System.nanoTime() - (closing ? closingAt : openedAt);
        float duration = (closing ? CLOSE_ANIMATION_MS : OPEN_ANIMATION_MS) * 1_000_000.0F;
        float t = Math.max(0.0F, Math.min(1.0F, elapsed / duration));
        float fade = t * t * (3.0F - 2.0F * t);
        return closing ? 1.0F - fade : fade;
    }

    private void clampScroll() {
        float max = Math.max(0.0F, visible().size() - VISIBLE_ACCOUNTS);
        scroll = Math.max(0.0F, Math.min(scroll, max));
        animatedScroll = Math.max(0.0F, Math.min(animatedScroll, max));
    }

    private MenuKit kit() {
        return new MenuKit(width, height);
    }

    private static float viewportHeight(MenuKit kit) {
        return kit.s((VISIBLE_ACCOUNTS - 1) * ROW_STEP + ROW_HEIGHT);
    }

    private static boolean valid(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{3,16}");
    }

    private static boolean validCharacter(char character) {
        return character >= 'a' && character <= 'z' || character >= 'A' && character <= 'Z'
                || character >= '0' && character <= '9' || character == '_';
    }

    @Override
    public void close() {
        if (closing) return;
        closing = true;
        closingAt = System.nanoTime();
    }

    @Override
    public void tick() {
        if (closing && System.nanoTime() - closingAt >= CLOSE_ANIMATION_MS * 1_000_000L) {
            mc.setScreen(parent);
            return;
        }
        super.tick();
    }

    private enum Field {
        NONE,
        SEARCH,
        CREATE
    }
}
