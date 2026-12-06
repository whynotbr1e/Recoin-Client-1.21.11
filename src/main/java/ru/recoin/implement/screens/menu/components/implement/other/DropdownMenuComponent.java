package ru.recoin.implement.screens.menu.components.implement.other;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.ItemGuiAlpha;
import ru.recoin.common.util.render.Render2DUtil;
import net.minecraft.client.gl.RenderPipelines;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.common.util.render.pipeline.ThemeWavePipeline;
import ru.recoin.core.Main;
import ru.recoin.core.client.UserProfile;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.features.modules.render.cosmetics.CosmeticWeaponModels;
import ru.recoin.implement.screens.menu.casino.CosmeticCollections;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.screens.menu.MenuScreen;
import ru.recoin.implement.screens.menu.MenuKit;
import ru.recoin.implement.screens.menu.MenuIcon;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.implement.screens.menu.MenuControls;
import ru.recoin.implement.screens.menu.MenuSearch;
import ru.recoin.implement.screens.menu.ConfigPanel;
import ru.recoin.implement.screens.menu.RecordingPanel;
import ru.recoin.implement.screens.menu.BotsPanel;
import ru.recoin.implement.screens.menu.ScriptsPanel;
import ru.recoin.implement.screens.autobuy.AutoBuyScreen;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.implement.screens.menu.ModuleSettingLocalizer;
import ru.recoin.implement.screens.menu.CrystalSettingsLocalizer;
import ru.recoin.implement.screens.menu.components.AbstractComponent;
import ru.recoin.implement.screens.menu.components.implement.window.AbstractWindow;
import ru.recoin.implement.screens.menu.components.implement.window.implement.settings.color.ColorWindow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Pattern;

public class DropdownMenuComponent extends AbstractComponent {
    private static final ThemeWavePipeline THEME_WAVE = new ThemeWavePipeline();
    private static final int TEXT = MenuStyle.TEXT;
    private static final int MUTED = MenuStyle.MUTED;
    private static final int NAV_MUTED = 0xFF6B6B6B;
    private static final int NAV_HEADING = 0xFF535453;
    private static final int FIELD = 0x08FFFFFF;
    private static final float SIDEBAR_WIDTH = MenuStyle.SIDEBAR_WIDTH;
    private static final float NAV_INSET = 12.0F;
    private static final float NAV_ROW_HEIGHT = 30.0F;
    private static final List<ModuleCategory> MAIN_CATEGORIES = List.of(ModuleCategory.COMBAT, ModuleCategory.MOVEMENT,
            ModuleCategory.RENDER, ModuleCategory.PLAYER, ModuleCategory.MISC);
    private static final int PAGE_INSET = 16;
    private static final List<String> SECTIONS = List.of("Cosmetics", "Configs", "AutoBuy", "Scripts", "Friends",
            "Favorites", "Bots", "Casino", "Themes", "Recording");
    private static final float GAP = 8.0F;
    private static final float HEADER_CARD_H = 27.0F;
    private static final float HEADER_H = HEADER_CARD_H;
    private static final float ROW_H = 40.0F;
    private static final float ROW_GAP = 8.0F;
    private static final float FIELD_ROW_H = 56.0F;
    private static final float FIELD_TOP = 25.0F;
    private static final float FIELD_HEIGHT = 27.0F;
    private static final float SETTINGS_BOTTOM_PAD = 7.0F;
    private static final float CHOICE_ROW_H = 24.0F;
    private static final float COSMETIC_ROW_H = 55.0F;
    private static final float COSMETIC_ROW_GAP = 6.0F;
    private static final List<String> FEATURED_COSMETICS = List.of("Brimstone Claymore", "Awakened Lichblade",
            "Aquatic Sacred Blade", "Amethyst Shuriken", "Ancient Royal Great Sword", "Клинок Затмения");
    private static final float PAD = 17.0F;
    private static final long THEME_EDITOR_ANIMATION_NANOS = 360_000_000L;
    private static final Set<String> HIDDEN_MODULES = Set.of(
            "AutoBuy",
            "AutoFarm",
            "AncientFarmer",
            "AutoEnd",
            "AutoInventory",
            "AutoTrade",
            "CreeperFarm"
    );
    private static final Map<String, String> TRANSLATION_CACHE = new HashMap<>();
    private static final Map<String, String> MIXED_TRANSLATION_CACHE = new HashMap<>();
    private static final Map<String, Identifier> COSMETIC_TEXTURES = new HashMap<>();

    private final SearchComponent search;
    private final Map<ModuleCategory, List<Module>> modules = new EnumMap<>(ModuleCategory.class);
    private final Map<String, Float> scroll = new HashMap<>();
    private final Map<String, Float> smoothScroll = new HashMap<>();
    private final ConfigPanel configs = new ConfigPanel();
    private final RecordingPanel recording = new RecordingPanel();
    private final ru.recoin.implement.screens.menu.SitePanel siteFriends = new ru.recoin.implement.screens.menu.SitePanel(ru.recoin.implement.screens.menu.SitePanel.Page.FRIENDS);
    private final BotsPanel bots = new BotsPanel();
    private final ScriptsPanel scriptsPanel = new ScriptsPanel();
    private int scriptGeneration = -1;
    private final ru.recoin.implement.screens.menu.casino.CasinoPanel casino = new ru.recoin.implement.screens.menu.casino.CasinoPanel();
    private final Map<ModuleCategory, Bounds> panels = new EnumMap<>(ModuleCategory.class);
    private final Map<Module, Bounds> moduleBounds = new HashMap<>();
    private final Map<Module, Bounds> visibleModuleBounds = new HashMap<>();
    private final Map<Module, Bounds> moduleTitleBounds = new HashMap<>();
    private final Map<Module, Bounds> moduleBindBounds = new HashMap<>();
    private final Map<ValueSetting, Bounds> sliderBounds = new HashMap<>();
    private Setting inlineChoices;
    private final Map<Setting, Animation> fieldAnimations = new HashMap<>();
    private final Map<Setting, Animation> choiceAnimations = new HashMap<>();
    private final Map<Object, Animation> highlightAnimations = new HashMap<>();
    private CosmeticEntry displayedPreview;
    private long previewChangedAt;
    private long filterChangedAt;
    private boolean moduleToggledOnClick;

    public boolean moduleToggledOnClick() {
        return moduleToggledOnClick;
    }

    private int highlight(Object key, boolean active, int idle, int lit) {
        return ColorUtil.overCol(idle, lit, MenuStyle.toggleProgress(highlightAnimations, key, active));
    }

    private final Map<Module, Float> expandAnimation = new HashMap<>();
    private final Map<String, Float> navigationHover = new HashMap<>();
    private final Map<String, Float> navigationSelection = new HashMap<>();
    private long navigationFrameNanos;
    private float navigationHoverBlend;
    private final Map<Module, Float> bindChipAnimation = new HashMap<>();
    private final Map<Module, Float> moduleBindWidthAnimation = new HashMap<>();
    private final Map<Module, ModuleMotion> moduleMotions = new HashMap<>();
    private List<Module> moduleLayoutOrder = List.of();
    private String moduleLayoutView = "";
    private Module raisedFavoriteModule;
    private final Map<Setting, Animation> profileToggleAnimation = new HashMap<>();
    private final Map<ValueSetting, Float> sliderAnimation = new HashMap<>();
    private final Map<String, Float> themeCardHover = new HashMap<>();
    private final Map<Setting, Bounds> settingBounds = new HashMap<>();
    private final Map<Setting, Bounds> visibleSettingBounds = new HashMap<>();
    private final Map<Setting, List<ChipBounds>> chipBounds = new HashMap<>();
    private final List<ThemeBounds> themeBounds = new ArrayList<>();
    private final List<CosmeticItemBounds> cosmeticItemBounds = new ArrayList<>();
    private final List<CosmeticTabBounds> cosmeticTabs = new ArrayList<>();
    private final List<CosmeticToggleBounds> cosmeticToggles = new ArrayList<>();
    private String cosmeticTab = "";
    private String cosmeticSearch = "";
    private CosmeticEntry cosmeticPreview;
    private boolean cosmeticFilterOpen;
    private Bounds cosmeticFilterBounds;
    private Bounds cosmeticMasterBounds;
    private Bounds cosmeticEditorBounds;
    private Bounds cosmeticPaneBounds;
    private final Set<Module> expanded = new HashSet<>();
    private Module playerPreviewModule;
    private final Set<ModuleCategory> visitedCategories = EnumSet.noneOf(ModuleCategory.class);
    private ValueSetting draggingValue;
    private final Map<Setting, Float> actionHover = new IdentityHashMap<>();
    private TextSetting editingText;
    private BindSetting bindingSetting;
    private Module bindingModule;
    private String clickedTheme = "";
    private String pendingTheme = "";
    private long themeClickTime;
    private long themeWaveStart = -1L;
    private int themeWaveColor = 0xFFFFFFFF;
    private boolean themeEditorOpen;
    private float themeEditorAnimation;
    private float themeEditorAnimationStart;
    private float themeEditorAnimationTarget;
    private long themeEditorAnimationStartNanos;
    private float themeEditorScroll;
    private float cosmeticsScroll;
    private float cosmeticsScrollTarget;
    private float cosmeticsMaxScroll;
    private Bounds themeEditorPanel;
    private Bounds themeEditorList;
    private Bounds cosmeticsPageBounds;
    private Bounds themePlusBounds;
    private final Map<Integer, Bounds> themeColorCountBounds = new HashMap<>();
    private Bounds themeCloseBounds;
    private Module hoveredModule;
    private AutoBuyScreen autoBuyPage;
    private Bounds embeddedAutoBuyBounds;
    private Bounds autoBuyModuleBounds;
    private Bounds themePageBounds;
    private float themePageScroll;
    private float themePageScrollTarget;
    private String transitionPage = "";
    private long transitionStartNanos;

    public DropdownMenuComponent(SearchComponent search) {
        this.search = search;
    }

    public void rebuildIfNeeded() {
        playerPreviewModule = null;
        profileOpen = false;
        profileOpenAnimation = 0.0F;
        profileOpenAnimationStart = 0.0F;
        profileOpenAnimationTarget = 0.0F;
        profileOpenAnimationStartNanos = 0L;
        draggingProfilePanel = false;
        moduleMotions.clear();
        moduleLayoutOrder = List.of();
        moduleLayoutView = "";
        raisedFavoriteModule = null;
        profileColorClicks.clear();
        modules.clear();
        for (ModuleCategory category : ModuleCategory.values()) {
            modules.put(category, new ArrayList<>());
            scroll.putIfAbsent("category:" + category.name(), 0.0F);
            smoothScroll.putIfAbsent("category:" + category.name(), 0.0F);
        }
        if (Main.getInstance() == null || Main.getInstance().getModuleProvider() == null) {
            return;
        }
        for (Module module : Main.getInstance().getModuleProvider().getModules()) {
            if (HIDDEN_MODULES.contains(module.getName())) {
                continue;
            }
            modules.computeIfAbsent(module.getCategory(), ignored -> new ArrayList<>()).add(module);
        }
        Set<Module> availableModules = new HashSet<>();
        modules.values().forEach(availableModules::addAll);
        expanded.retainAll(availableModules);
        expandAnimation.keySet().retainAll(availableModules);
        Comparator<Module> alphabetic = Comparator.comparing(
                module -> module.getVisibleName().toLowerCase(Locale.ROOT));
        modules.values().forEach(list -> list.sort(alphabetic));
    }

    private final Map<ModuleCategory, Bounds> navigation = new EnumMap<>(ModuleCategory.class);
    private final Map<Module, Bounds> favoriteBounds = new HashMap<>();
    private final Set<Module> favorites = new HashSet<>();
    private final Map<Object, Float> starColors = new HashMap<>();
    private final Map<Object, Long> starClicks = new HashMap<>();
    private final Map<Object, Float> starColorStarts = new HashMap<>();
    private final Map<Module, Long> moduleHoverStart = new HashMap<>();
    private String section = "";
    private Bounds logoButton;
    private long logoClickNanos;
    private Bounds profileButton;
    private Bounds profileSettingsButton;
    private Bounds profileSettingsPanel;
    private Bounds profileSettingsContent;
    private final Map<Setting, Bounds> profileControlBounds = new LinkedHashMap<>();
    private final Map<ColorSetting, Long> profileColorClicks = new HashMap<>();
    private boolean renderingProfile;
    private float profileScroll;
    private float profileScrollTarget;
    private long profileScrollTime;
    private float profileOffsetX;
    private float profileOffsetY;
    private float profileDragX;
    private float profileDragY;
    private boolean draggingProfilePanel;
    private float profileContentHeight;
    private boolean profileOpen;
    private float profileOpenAnimation;
    private float profileOpenAnimationStart;
    private float profileOpenAnimationTarget;
    private long profileOpenAnimationStartNanos;
    private float scaleBeforeDrag = 0.85F;

    public float getAppliedGuiScale() {
        Hud hud = Hud.getInstance();
        return draggingValue == hud.guiScaleSetting
                ? scaleBeforeDrag : hud.getClickGuiScale();
    }

    public Module getPlayerPreviewModule() {
        if (playerPreviewModule != null && (!expanded.contains(playerPreviewModule)
                || !filtered(MenuScreen.INSTANCE.category).contains(playerPreviewModule))) {
            playerPreviewModule = null;
        }
        return playerPreviewModule;
    }
    private final Map<String, Bounds> extraNavigation = new LinkedHashMap<>();
    private Bounds navigationViewport;
    private float navigationScroll;
    private float navigationScrollTarget;
    private float navigationMaxScroll;

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (modules.isEmpty()) {
            rebuildIfNeeded();
        }
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        panels.clear();
        moduleBounds.clear();
        visibleModuleBounds.clear();
        moduleTitleBounds.clear();
        moduleBindBounds.clear();
        sliderBounds.clear();
        settingBounds.clear();
        visibleSettingBounds.clear();
        chipBounds.clear();
        themeBounds.clear();
        cosmeticItemBounds.clear();
        cosmeticTabs.clear();
        cosmeticToggles.clear();
        cosmeticFilterBounds = null;
        cosmeticMasterBounds = null;
        cosmeticEditorBounds = null;
        cosmeticPaneBounds = null;
        themeColorCountBounds.clear();
        embeddedAutoBuyBounds = null;
        autoBuyModuleBounds = null;
        themePageBounds = null;
        cosmeticsPageBounds = null;
        hoveredModule = null;

        navigation.clear();
        favoriteBounds.clear();
        extraNavigation.clear();
        blur.setShadowEnabled(false);
        float radius = MenuStyle.FRAME_RADIUS;
        blur.renderBackdrop(ShapeProperties.create(matrix, x, y, width, height)
                .round(radius).color(MenuStyle.frameTint()).build(), MenuStyle.FRAME_BLUR_SIGMA);
        MenuStyle.fill(matrix, x + MenuStyle.SIDEBAR_INSET, y + 88, SIDEBAR_WIDTH - MenuStyle.SIDEBAR_INSET * 2,
                1, 0, MenuStyle.SUBTLE_STROKE);
        logoButton = new Bounds(x + 65, y + 7, 61, 34);
        drawAnimatedLogo(matrix, x + 95.5F, y + 22.5F);
        boolean russian = MenuDescriptionLocalizer.isRussian();
        List<ModuleCategory> categories = MAIN_CATEGORIES;
        long now = System.nanoTime();
        float frameSeconds = navigationFrameNanos == 0L ? 1.0F / 60.0F
                : Math.min(0.05F, (now - navigationFrameNanos) / 1_000_000_000.0F);
        navigationFrameNanos = now;
        navigationHoverBlend = 1.0F - (float) Math.exp(-frameSeconds / 0.04F);
        navigationViewport = new Bounds(x + 6, y + 90, SIDEBAR_WIDTH - 12, height - 152);
        float otherHeading = y + 141 + categories.size() * NAV_ROW_HEIGHT;
        float otherTop = otherHeading + 19;
        navigationMaxScroll = Math.max(0, otherTop + SECTIONS.size() * NAV_ROW_HEIGHT - navigationViewport.y - navigationViewport.height);
        navigationScrollTarget = MathHelper.clamp(navigationScrollTarget, 0, navigationMaxScroll);
        navigationScroll = MathHelper.lerp(1 - (float) Math.exp(-16 * frameSeconds), navigationScroll, navigationScrollTarget);
        if (Math.abs(navigationScroll - navigationScrollTarget) < 0.05F) navigationScroll = navigationScrollTarget;
        ScissorManager navClip = Main.getInstance().getScissorManager();
        navClip.push(matrix.peek().getPositionMatrix(), navigationViewport.x, navigationViewport.y,
                navigationViewport.width, navigationViewport.height);
        context.enableScissor((int) navigationViewport.x, (int) navigationViewport.y,
                (int) (navigationViewport.x + navigationViewport.width), (int) (navigationViewport.y + navigationViewport.height));
        try {
            int navMouseY = navigationViewport.hover(mouseX, mouseY) ? mouseY : Integer.MIN_VALUE;
            drawNavigationHeading(matrix, russian ? "Главное" : "Main", y + 107 - navigationScroll);
            float mainTop = y + 122 - navigationScroll;
            drawNavigationGroup(matrix, mainTop, categories.size());
            for (int index = 0; index < categories.size(); index++) {
                ModuleCategory category = categories.get(index);
                Bounds row = navigationBounds(x + NAV_INSET, mainTop + index * NAV_ROW_HEIGHT);
                navigation.put(category, row);
                float selection = drawNavigationHover(matrix, category.name(), row, mouseX, navMouseY);
                String label = switch (category) {
                    case RENDER -> "Visuals";
                    case MISC -> "Miscellaneous";
                    default -> category.getReadableName();
                };
                drawNavigationLabel(matrix, row, categoryIcon(category), label, selection);
            }
            drawNavigationHeading(matrix, russian ? "Прочее" : "Other", otherHeading - navigationScroll);
            otherTop -= navigationScroll;
            drawNavigationGroup(matrix, otherTop, SECTIONS.size());
            for (int index = 0; index < SECTIONS.size(); index++) {
                String name = SECTIONS.get(index);
                Bounds row = navigationBounds(x + NAV_INSET, otherTop + index * NAV_ROW_HEIGHT);
                extraNavigation.put(name, row);
                float selection = drawNavigationHover(matrix, name, row, mouseX, navMouseY);
                drawNavigationLabel(matrix, row, sectionIcon(name), sectionName(name), selection);
            }
        } finally {
            context.disableScissor();
            navClip.pop();
        }
        if (navigationMaxScroll > 0) {
            float thumb = navigationViewport.height * navigationViewport.height / (navigationViewport.height + navigationMaxScroll);
            float travel = (navigationViewport.height - thumb) * navigationScroll / navigationMaxScroll;
            MenuStyle.fill(matrix, x + SIDEBAR_WIDTH - 6, navigationViewport.y + travel, 1, thumb, 0.5F,
                    highlight("navScroll", navigationViewport.hover(mouseX, mouseY), 0x0CFFFFFF, 0x30FFFFFF));
        }
        renderProfile(context, matrix, mouseX, mouseY);
        int pageX = (int) (x + SIDEBAR_WIDTH) + 6;
        int pageY = (int) y + PAGE_INSET;
        int pageWidth = (int) (x + width) - pageX - PAGE_INSET;
        int pageHeight = (int) height - PAGE_INSET * 2;
        String page = section.isEmpty() ? MenuScreen.INSTANCE.category.name() : section;
        float pageAlpha = pageTransitionAlpha(page);
        float previousAlpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(previousAlpha * pageAlpha);
        try {
            if ("Configs".equals(section)) {
                configs.render(context, matrix, pageX, pageY, pageWidth, pageHeight, mouseX, mouseY, search.getText());
            } else if ("Friends".equals(section)) {
                siteFriends.render(context, matrix, pageX, pageY, pageWidth, pageHeight, mouseX, mouseY, search.getText());
            } else if ("Casino".equals(section)) {
                casino.render(context, matrix, pageX, pageY, pageWidth, pageHeight, mouseX, mouseY);
            } else if ("Bots".equals(section)) {
                bots.render(context, matrix, pageX, pageY, pageWidth, pageHeight, mouseX, mouseY);
            } else if ("Recording".equals(section)) {
                recording.render(matrix, pageX, pageY, pageWidth, mouseX, mouseY);
            } else if ("Scripts".equals(section)) {
                themeEditorPanel = null;
                refreshScriptModules();
                ScriptsPanel.headerAlpha = 1.0F;
                float top = scriptsPanel.render(context, matrix, pageX, pageY, pageWidth, pageHeight, mouseX, mouseY, search.getText());
                if (scriptsPanel.showsModules()) {
                    renderPanel(context, matrix, ModuleCategory.SCRIPTS, pageX, top, pageWidth, pageY + pageHeight - top,
                            mouseX, mouseY, delta, 0);
                }
            } else if ("Themes".equals(section)) {
                themeEditorPanel = null;
                renderThemeGallery(matrix, pageX, pageY, pageWidth, pageHeight, mouseX, mouseY);
            } else if ("AutoBuy".equals(section) && search.getText().isBlank()) {
                themeEditorPanel = null;
                renderAutoBuyPage(context, mouseX, mouseY, delta,
                        pageX, pageY, pageWidth, pageHeight);
            } else if ("Cosmetics".equals(section)) {
                themeEditorPanel = null;
                renderCosmeticsPage(context, matrix, mouseX, mouseY,
                        pageX, pageY, pageWidth, pageHeight);
            } else {
                themeEditorPanel = null;
                renderPanel(context, matrix, MenuScreen.INSTANCE.category,
                        pageX, pageY - 1, pageWidth, pageHeight + PAGE_INSET + 1, mouseX, mouseY, delta,
                        18.0F * (1.0F - pageAlpha));
            }
        } finally {
            Render2DUtil.setRenderAlpha(previousAlpha);
        }
    }

    private void drawAnimatedLogo(MatrixStack matrix, float cx, float cy) {
        float t = MathHelper.clamp((System.nanoTime() - logoClickNanos) / 280_000_000.0F, 0, 1);
        float scale = 1.0F - 0.4F * (float) Math.sin(t * Math.PI * 2) * (float) Math.exp(-t * 2);
        matrix.push();
        try {
            matrix.translate(cx, cy, 0);
            matrix.scale(scale, scale, 1);
            MenuIcon.LOGO.draw(matrix, 0, 0, accent());
        } finally {
            matrix.pop();
        }
    }

    private static float boundScale(float progress, float minimum) {
        float t = MathHelper.clamp(progress, 0, 1) - 1;
        float eased = 1 + 2.70158F * t * t * t + 1.70158F * t * t;
        return minimum + (1 - minimum) * eased;
    }

    private static float clickBounce(long started, long now) {
        if (started == 0L) return 1.0F;
        float t = MathHelper.clamp((now - started) / 280_000_000.0F, 0, 1);
        return 1.0F - 0.4F * (float) Math.sin(t * Math.PI * 2.0) * (float) Math.exp(-t * 2.0F);
    }

    private void drawAnimatedStar(MatrixStack matrix, Object key, float sx, float sy, boolean selected) {
        float color = starColors.getOrDefault(key, selected ? 1.0F : 0.0F);
        float t = MathHelper.clamp((System.nanoTime() - starClicks.getOrDefault(key, 0L)) / 280_000_000.0F, 0.0F, 1.0F);
        float colorT = MathHelper.clamp(t * 280.0F / 160.0F, 0, 1);
        colorT = colorT * colorT * (3.0F - 2.0F * colorT);
        color = MathHelper.lerp(colorT, starColorStarts.getOrDefault(key, color), selected ? 1.0F : 0.0F);
        starColors.put(key, color);
        float scale = clickBounce(starClicks.getOrDefault(key, 0L), System.nanoTime());
        matrix.push();
        try {
            matrix.translate(sx + 5.5F, sy + 5.5F, 0);
            matrix.scale(scale, scale, 1);
            MenuIcon.STAR.draw(matrix, 0, 0, ColorUtil.overCol(0xFF696969, 0xFFFFD000, color));
        } finally {
            matrix.pop();
        }
    }

    private void drawNavigationHeading(MatrixStack matrix, String label, float cy) {
        MenuKit.leftCentered(matrix, MenuStyle.font(9), label, x + MenuStyle.SIDEBAR_INSET, cy, NAV_HEADING);
    }

    private void drawNavigationGroup(MatrixStack matrix, float top, int rows) {
        float gx = x + NAV_INSET;
        float gw = SIDEBAR_WIDTH - NAV_INSET * 2;
        float gh = rows * NAV_ROW_HEIGHT;
        MenuStyle.fill(matrix, gx, top, gw, gh, 9, 0x03FFFFFF);
        MenuStyle.outline(matrix, gx, top, gw, gh, 9, 1, 0x04FFFFFF);
    }

    private void drawNavigationLabel(MatrixStack matrix, Bounds row, MenuIcon icon, String label, float selection) {
        float centerY = navigationPixel(row.y + row.height / 2, false);
        float textOffset = Render2DUtil.getTextYOffset();
        int color = ColorUtil.overCol(NAV_MUTED, accent(), selection);
        icon.draw(matrix, navigationPixel(row.x + 15, true), centerY, color);
        FontRenderer labelFont = MenuStyle.medium(9);
        FontRenderer.TextBounds labelBounds = labelFont.getStringBounds(label);
        FontRenderer.TextBounds capBounds = labelFont.getStringBounds("H");
        labelFont.drawString(matrix, label, navigationPixel(row.x + 27, true) - labelBounds.x(),
                navigationPixel(centerY - capBounds.height() / 2, false) - capBounds.y() - textOffset,
                ColorUtil.overCol(NAV_MUTED, MenuStyle.TEXT, selection));
    }

    private Bounds navigationBounds(float rowX, float rowY) {
        float left = navigationPixel(rowX, true);
        float top = navigationPixel(rowY, false);
        return new Bounds(left, top, navigationPixel(rowX + SIDEBAR_WIDTH - NAV_INSET * 2, true) - left,
                navigationPixel(rowY + NAV_ROW_HEIGHT, false) - top);
    }

    private float navigationPixel(float coordinate, boolean horizontal) {
        DrawContext context = Render2DUtil.getActiveContext();
        if (context == null) return coordinate;
        var transform = context.getMatrices();
        if (Math.abs(transform.m01()) > 0.0001F || Math.abs(transform.m10()) > 0.0001F) return coordinate;
        float scale = horizontal ? transform.m00() : transform.m11();
        float translation = horizontal ? transform.m20() : transform.m21();
        if (Math.abs(scale) < 0.0001F) return coordinate;
        double pixels = MinecraftClient.getInstance().getWindow().getScaleFactor();
        return (float) ((Math.round((coordinate * scale + translation) * pixels) / pixels - translation) / scale);
    }

    private float drawNavigationHover(MatrixStack matrix, String key, Bounds bounds, int mouseX, int mouseY) {
        float target = bounds.hover(mouseX, mouseY) ? 1.0F : 0.0F;
        float previous = navigationHover.getOrDefault(key, 0.0F);
        float alpha = previous + (target - previous) * navigationHoverBlend;
        navigationHover.put(key, alpha);
        boolean selected = section.isEmpty() ? MenuScreen.INSTANCE.category.name().equals(key) : section.equals(key);
        float selection = navigationSelection.getOrDefault(key, 0.0F);
        selection += ((selected ? 1.0F : 0.0F) - selection) * navigationHoverBlend;
        navigationSelection.put(key, selection);
        float strength = Math.max(alpha * 0.03F, selection * 0.022F);
        if (strength > 0.001F) {
            MenuStyle.fill(matrix, bounds.x, bounds.y, bounds.width, bounds.height, 9,
                    ColorUtil.multAlpha(0xFFFFFFFF, strength));
            if (selection > 0.001F) MenuStyle.outline(matrix, bounds.x, bounds.y, bounds.width, bounds.height, 9, 1,
                    ColorUtil.multAlpha(MenuStyle.SUBTLE_STROKE, selection));
        }
        return selection;
    }

    private void renderProfile(DrawContext context, MatrixStack matrix, int mouseX, int mouseY) {
        profileButton = new Bounds(x + NAV_INSET, y + height - 54, SIDEBAR_WIDTH - NAV_INSET * 2, 40);
        profileSettingsButton = profileButton;
        MenuStyle.fill(matrix, profileButton.x, profileButton.y, profileButton.width, profileButton.height, 9,
                highlight("profile", profileOpen || profileButton.hover(mouseX, mouseY), 0x04FFFFFF, 0x12FFFFFF));
        MenuStyle.outline(matrix, profileButton.x, profileButton.y, profileButton.width, profileButton.height, 9, 1,
                MenuStyle.SUBTLE_STROKE);
        drawProfileAvatar(context, x + 22, y + height - 45, 22, 11);
        MenuKit.leftCentered(matrix, MenuStyle.medium(9), MenuStyle.fitMedium(UserProfile.getUsername(), 110, 9),
                x + 51, y + height - 40, TEXT);
        String expiry = UserProfile.getSubscriptionDateLabel(MenuDescriptionLocalizer.isRussian());
        MenuKit.leftCentered(matrix, MenuStyle.font(8), MenuStyle.fit(expiry, 110, 8),
                x + 51, y + height - 29, NAV_MUTED);
        float anim = updateProfileOpenAnimation();
        int arrowColor = ColorUtil.overCol(MenuStyle.MUTED, accent(), anim);
        if (anim <= 0.001F && !profileButton.hover(mouseX, mouseY)) return;
        float cx = profileSettingsButton.x + profileSettingsButton.width - 12.0F;
        float cy = profileSettingsButton.y + profileSettingsButton.height / 2.0F;
        FontRenderer arrowFont = MenuStyle.font(14);
        FontRenderer.TextBounds arrowBounds = arrowFont.getStringBounds("›");
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().rotateAbout(anim * (float) Math.PI / 2.0F, cx, cy);
            arrowFont.drawString(matrix, "›", cx - arrowBounds.x() - arrowBounds.width() / 2.0F,
                    cy - arrowBounds.y() - arrowBounds.height() / 2.0F - Render2DUtil.getTextYOffset(), arrowColor);
        } finally {
            context.getMatrices().popMatrix();
        }
    }

    public float updateProfileOpenAnimation() {
        long now = System.nanoTime();
        if (profileOpenAnimationStartNanos == 0L) {
            profileOpenAnimationTarget = profileOpen ? 1.0F : 0.0F;
            profileOpenAnimation = profileOpenAnimationTarget;
            profileOpenAnimationStart = profileOpenAnimation;
            profileOpenAnimationStartNanos = now;
            return profileOpenAnimation;
        }

        float distance = Math.abs(profileOpenAnimationTarget - profileOpenAnimationStart);
        long duration = Math.max(60_000_000L, (long) ((profileOpen ? 340_000_000L : 200_000_000L) * distance));
        float progress = MathHelper.clamp((now - profileOpenAnimationStartNanos) / (float) duration, 0.0F, 1.0F);
        profileOpenAnimation = MathHelper.lerp(progress, profileOpenAnimationStart, profileOpenAnimationTarget);
        if (progress >= 1.0F) {
            profileOpenAnimation = profileOpenAnimationTarget;
        }
        return profileOpenAnimation;
    }

    private void drawProfileAvatar(DrawContext context, float px, float py, float size, float round) {
        Identifier texture = ru.recoin.core.client.ProfileAvatar.getTexture();
        if (UserProfile.isDefaultAvatar()) {
            Render2DUtil.drawRoundedTexture(context, texture, px, py, size, round,
                    0, 0, 736, 736, 736, 1226, 0xFFFFFFFF);
        } else {
            Render2DUtil.drawRoundedTexture(context, texture, px, py, size, round, 0xFFFFFFFF);
        }
    }

    public boolean renderProfileSettingsOverlay(DrawContext context, int mouseX, int mouseY) {
        float anim = updateProfileOpenAnimation();
        if (!profileOpen && anim <= 0.001F) return false;
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        float panelX = x + SIDEBAR_WIDTH + 6.0F + profileOffsetX;
        float panelHeight = Math.min(382.0F, height - 32.0F);
        float panelY = y + height - panelHeight - 8.0F + profileOffsetY;

        float pivotX = panelX;
        float pivotY = panelY + panelHeight;
        float spring = anim >= 1.0F ? 1.0F : 1.0F - (float) (Math.exp(-8.0F * anim) * Math.cos(8.0F * anim));
        float scale = 0.35F + 0.65F * (profileOpen ? spring : smoothStep(0, 1, anim));

        float prevAlpha = Render2DUtil.getRenderAlpha();
        Render2DUtil.setRenderAlpha(prevAlpha * smoothStep(0, 1, profileOpen ? anim * 2.2F : anim));

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(pivotX, pivotY);
        context.getMatrices().scale(scale, scale);
        context.getMatrices().translate(-pivotX, -pivotY);
        matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        try {
            renderProfileSettingsPanel(context, matrix, mouseX, mouseY);
        } finally {
            context.getMatrices().popMatrix();
            Render2DUtil.setRenderAlpha(prevAlpha);
        }
        return true;
    }

    private void renderProfileSettingsPanel(DrawContext context, MatrixStack matrix, int mouseX, int mouseY) {
        float panelX = x + SIDEBAR_WIDTH + 6.0F + profileOffsetX;
        float panelWidth = 276.0F;
        float panelHeight = Math.min(382.0F, height - 32.0F);
        float panelY = y + height - panelHeight - 8.0F + profileOffsetY;
        float contentX = panelX + PAD;
        float contentWidth = panelWidth - PAD * 2;
        profileSettingsPanel = new Bounds(panelX, panelY, panelWidth, panelHeight);
        profileSettingsContent = new Bounds(contentX, panelY + 118,
                contentWidth, panelHeight - 130);
        profileControlBounds.clear();

        blur.renderBackdrop(ShapeProperties.create(matrix, panelX, panelY, panelWidth, panelHeight)
                .round(14).color(MenuStyle.frameTint()).build(), MenuStyle.FRAME_BLUR_SIGMA);
        MenuStyle.outline(matrix, panelX, panelY, panelWidth, panelHeight, 14, 1, MenuStyle.SUBTLE_STROKE);
        boolean russian = MenuDescriptionLocalizer.isRussian();
        MenuKit.leftCentered(matrix, MenuStyle.medium(15), russian ? "Личный кабинет" : "Account",
                contentX, panelY + 20, TEXT);
        MenuStyle.fill(matrix, contentX, panelY + 38, contentWidth, 48, 9, MenuStyle.moduleBackground());
        MenuStyle.outline(matrix, contentX, panelY + 38, contentWidth, 48, 9, 1, MenuStyle.SUBTLE_STROKE);
        drawProfileAvatar(context, contentX + 9, panelY + 47, 30, 15);
        MenuKit.leftCentered(matrix, MenuStyle.medium(12), MenuStyle.fitMedium(UserProfile.getUsername(), contentWidth - 58, 12),
                contentX + 48, panelY + 54, TEXT);
        MenuKit.leftCentered(matrix, MenuStyle.font(9), MenuStyle.fit(UserProfile.getSubscriptionDateLabel(russian), contentWidth - 58, 9),
                contentX + 48, panelY + 70, MUTED);
        MenuKit.leftCentered(matrix, MenuStyle.medium(11), russian ? "Интерфейс" : "Interface",
                contentX, panelY + 103, TEXT);

        Hud hud = Hud.getInstance();
        List<Setting> settings = hud.getGuiSettings();
        profileContentHeight = 0.0F;
        for (Setting setting : settings) profileContentHeight += profileSettingHeight(setting, contentWidth);
        float maxScroll = Math.max(0.0F, profileContentHeight - profileSettingsContent.height);
        profileScrollTarget = MathHelper.clamp(profileScrollTarget, -maxScroll, 0.0F);
        long now = System.nanoTime();
        float elapsed = profileScrollTime == 0L ? 0.0F
                : Math.min(0.05F, (now - profileScrollTime) / 1_000_000_000.0F);
        profileScrollTime = now;
        profileScroll = MathHelper.lerp(1.0F - (float) Math.exp(-14.0F * elapsed), profileScroll, profileScrollTarget);
        if (Math.abs(profileScrollTarget - profileScroll) < 0.05F) profileScroll = profileScrollTarget;
        profileScroll = MathHelper.clamp(profileScroll, -maxScroll, 0.0F);
        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), profileSettingsContent.x, profileSettingsContent.y,
                profileSettingsContent.width, profileSettingsContent.height);
        float visibleTop = profileSettingsContent.y;
        float visibleBottom = profileSettingsContent.y + profileSettingsContent.height;
        renderingProfile = true;
        try {
            float rowY = profileSettingsContent.y + profileScroll;
            for (Setting setting : settings) {
                float rowHeight = profileSettingHeight(setting, contentWidth);
                float settingHeight = rowHeight - 3.0F;
                if (rowY + rowHeight > visibleTop && rowY < visibleBottom) {
                    Bounds bounds = new Bounds(contentX, rowY, contentWidth, settingHeight);
                    settingBounds.put(setting, bounds);
                    profileControlBounds.put(setting, bounds);
                    drawSetting(context, matrix, setting, contentX, rowY, contentWidth, settingHeight,
                            mouseX, mouseY, visibleTop, visibleBottom);
                }
                rowY += rowHeight;
            }
        } finally {
            renderingProfile = false;
            scissor.pop();
        }
        if (maxScroll > 0.0F) {
            float thumbHeight = Math.max(14.0F,
                    profileSettingsContent.height * profileSettingsContent.height / profileContentHeight);
            float thumbY = profileSettingsContent.y
                    - profileScroll / maxScroll * (profileSettingsContent.height - thumbHeight);
            drawImmediateRect(matrix, panelX + panelWidth - 5.0F, profileSettingsContent.y, 1, profileSettingsContent.height,
                    0.5F, 0, 0x48292C35);
            drawImmediateRect(matrix, panelX + panelWidth - 5.0F, thumbY, 1, thumbHeight, 0.5F, 0, 0xFF444957);
        }
    }

    private float profileSettingHeight(Setting setting, float width) {
        return settingHeight(setting, width) + 3.0F;
    }

    private String profileSettingName(Setting setting) {
        if (!MenuDescriptionLocalizer.isRussian()) return setting.getName();
        return switch (setting.getName()) {
            case "GUI Scale" -> "Масштаб GUI";
            case "GUI Accent Color" -> "Акцент";
            case "GUI Background Color" -> "Фон";
            case "HUD Blur Color" -> "Цвет блюра HUD";
            case "3D Interface" -> "3D-анимация";
            case "Language" -> "Язык";
            default -> settingName(setting.getName());
        };
    }

    private String displayName(Setting setting) {
        return renderingProfile ? profileSettingName(setting) : settingName(setting.getName());
    }

    private void clickProfileSetting(double mouseX, double mouseY, int button) {
        if (profileSettingsContent == null || !profileSettingsContent.hover(mouseX, mouseY)) return;
        profileControlBounds.entrySet().stream()
                .filter(entry -> entry.getValue().hover(mouseX, mouseY))
                .sorted(Comparator.comparingDouble(entry -> entry.getValue().width * entry.getValue().height))
                .anyMatch(entry -> clickSetting(entry.getKey(), mouseX, mouseY, button));
    }

    private void refreshScriptModules() {
        int generation = ru.recoin.common.script.ScriptRuntime.INSTANCE.generation();
        if (generation == scriptGeneration || Main.getInstance() == null) return;
        scriptGeneration = generation;
        List<Module> list = new ArrayList<>();
        for (Module module : Main.getInstance().getModuleProvider().getModules()) {
            if (module.getCategory() == ModuleCategory.SCRIPTS) list.add(module);
        }
        list.sort(Comparator.comparing(module -> module.getVisibleName().toLowerCase(Locale.ROOT)));
        modules.put(ModuleCategory.SCRIPTS, list);
        expanded.removeIf(module -> module.getCategory() == ModuleCategory.SCRIPTS && !list.contains(module));
        expandAnimation.keySet().removeIf(module -> module.getCategory() == ModuleCategory.SCRIPTS && !list.contains(module));
    }

    public void openSection(String name) {
        playerPreviewModule = null;
        section = name;
        inlineChoices = null;
        if (section.equals("Configs")) configs.open();
        if (section.equals("Friends")) siteFriends.open(ru.recoin.implement.screens.menu.SitePanel.Page.FRIENDS);
        if (section.equals("Bots")) bots.open();
        if (section.equals("Scripts")) scriptsPanel.open();
        if (section.equals("Casino")) casino.open();
        search.reset();
        themeEditorOpen = false;
    }

    private MenuIcon sectionIcon(String name) {
        return switch (name) {
            case "AutoBuy" -> MenuIcon.AUTO_BUY;
            case "Cosmetics" -> MenuIcon.COSMETICS;
            case "Themes" -> MenuIcon.VISUALS;
            case "Scripts" -> MenuIcon.SCRIPTS;
            case "Favorites" -> MenuIcon.STAR;
            case "Configs" -> MenuIcon.CONFIGS;
            case "Friends" -> MenuIcon.FRIENDS;
            case "Bots" -> MenuIcon.BOTS;
            case "Casino" -> MenuIcon.CASINO;
            case "Recording" -> MenuIcon.VISUALS;
            default -> MenuIcon.MISC;
        };
    }

    private String sectionName(String name) {
        if (name.equals("Recording")) return "Запись";
        if (name.equals("Configs") && MenuDescriptionLocalizer.isRussian()) return "Конфиги";
        if (name.equals("Friends") && MenuDescriptionLocalizer.isRussian()) return "Друзья";
        if (name.equals("Bots") && MenuDescriptionLocalizer.isRussian()) return "Боты";
        if (name.equals("Scripts") && MenuDescriptionLocalizer.isRussian()) return "Скрипты";
        if (name.equals("Themes") && MenuDescriptionLocalizer.isRussian()) return "Темы";
        if (name.equals("Favorites") && MenuDescriptionLocalizer.isRussian()) return "Избранное";
        if (name.equals("Casino") && MenuDescriptionLocalizer.isRussian()) return "Казино";
        if (name.equals("Cosmetics") && MenuDescriptionLocalizer.isRussian()) return "Косметика";
        if (name.equals("AutoBuy")) return MenuDescriptionLocalizer.isRussian() ? "Автобай" : "Auto Buy";
        return name;
    }

    private float pageTransitionAlpha(String page) {
        long now = System.nanoTime();
        if (!page.equals(transitionPage)) {
            transitionPage = page;
            transitionStartNanos = now;
        }
        float progress = MathHelper.clamp((now - transitionStartNanos) / 260_000_000.0F, 0.0F, 1.0F);
        return smoothStep(0.0F, 1.0F, progress);
    }

    private void renderAutoBuyPage(DrawContext context, int mouseX, int mouseY, float delta,
                                   int px, int py, int pw, int ph) {
        AutoBuy autoBuy = AutoBuy.getInstance();
        if (autoBuy == null) return;
        if (autoBuyPage == null) autoBuyPage = new AutoBuyScreen(autoBuy);
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        float expand = updateExpand(autoBuy, expanded.contains(autoBuy) && hasSettings(autoBuy));
        float cardHeight = moduleHeight(autoBuy, pw, expand);
        autoBuyModuleBounds = new Bounds(px, py, pw, cardHeight);
        drawModule(context, matrix, autoBuy, px, py, pw, mouseX, mouseY, delta, py, py + cardHeight, false, List.of());
        FontRenderer.flushQueuedText(context);
        int pageTop = py + (int) Math.ceil(cardHeight + ROW_GAP);
        int pageHeight = Math.max(0, ph - (pageTop - py));
        embeddedAutoBuyBounds = new Bounds(px, pageTop, pw, pageHeight);
        autoBuyPage.renderEmbedded(context, mouseX, mouseY, delta, px, pageTop, pw, pageHeight);
    }

    private void renderCosmeticsPage(DrawContext context, MatrixStack matrix, int mouseX, int mouseY,
                                     int px, int py, int pw, int ph) {
        Module module = cosmeticsModule();
        if (module == null) return;
        cosmeticsPageBounds = new Bounds(px, py, pw, ph);
        List<GroupSetting> groups = module.settings().stream()
                .filter(setting -> setting instanceof GroupSetting && setting.isVisible())
                .map(GroupSetting.class::cast).toList();
        List<CosmeticEntry> entries = new ArrayList<>();
        List<CosmeticEntry> featured = new ArrayList<>();
        String query = search.getText().trim();
        if (!query.equals(cosmeticSearch)) {
            cosmeticSearch = query;
            resetCosmeticScroll();
        }
        for (GroupSetting group : groups) {
            if (!cosmeticTab.isEmpty() && !cosmeticTab.equals(group.getName())) continue;
            for (Setting child : group.getSubSettings()) {
                if (!(child instanceof SelectSetting select) || !select.isVisible()) continue;
                List<String> values = select.getList();
                for (int index = 0; index < values.size(); index++) {
                    CosmeticEntry entry = new CosmeticEntry(group, select, values.get(index), index);
                    if (!query.isEmpty() && !MenuSearch.matches(entry.value + " " + cosmeticName(entry)
                            + " " + cosmeticType(entry), query)) continue;
                    if (FEATURED_COSMETICS.contains(entry.value)) featured.add(entry);
                    else entries.add(entry);
                }
            }
        }
        featured.sort(Comparator.comparingInt(entry -> FEATURED_COSMETICS.indexOf(entry.value)));
        entries.addAll(0, featured);
        if (!entries.contains(cosmeticPreview)) cosmeticPreview = entries.isEmpty() ? null : entries.getFirst();

        float cardW = (pw - GAP) / 2.0F;
        MenuStyle.fill(matrix, px, py, cardW, ph, 10, FIELD);
        MenuStyle.outline(matrix, px, py, cardW, ph, 10, 0.65F, MenuStyle.border());
        float innerX = px + PAD;
        float innerW = cardW - PAD * 2;
        MenuKit.leftCentered(matrix, MenuStyle.medium(13), cosmeticLabel("Collection", "Коллекция"), innerX, py + 20, TEXT);
        MenuKit.rightCentered(matrix, MenuStyle.font(8), entries.size() + cosmeticLabel(" items", " шт."),
                innerX + innerW, py + 20, NAV_MUTED);
        cosmeticFilterBounds = new Bounds(innerX, py + 42, innerW, 27);
        MenuStyle.fill(matrix, innerX, py + 42, innerW, 27, 7,
                highlight("cosmeticFilter", cosmeticFilterBounds.hover(mouseX, mouseY) || cosmeticFilterOpen, FIELD, 0x13FFFFFF));
        MenuKit.leftCentered(matrix, MenuStyle.font(10), MenuStyle.fit(cosmeticTab.isEmpty()
                        ? cosmeticLabel("All items", "Все предметы") : cosmeticGroupName(cosmeticTab), innerW - 33, 10),
                innerX + 9, py + 55.5F, TEXT);
        MenuKit.icon(matrix, cosmeticFilterOpen ? "\uE080" : "\uE07F", innerX + innerW - 13, py + 55.5F, 7, MUTED);

        cosmeticEditorBounds = new Bounds(innerX, py + ph - 47, innerW, 32);
        MenuStyle.fill(matrix, cosmeticEditorBounds.x, cosmeticEditorBounds.y, innerW, 32, 7,
                highlight("cosmeticEditor", cosmeticEditorBounds.hover(mouseX, mouseY), FIELD, 0x13FFFFFF));
        MenuKit.icon(matrix, "\uE06A", innerX + 13, cosmeticEditorBounds.y + 16, 8, accent());
        MenuKit.leftCentered(matrix, MenuStyle.font(11), cosmeticLabel("Create custom model", "Создать свою модель"),
                innerX + 25, cosmeticEditorBounds.y + 16, TEXT);

        float listY = py + 79;
        float listH = py + ph - 58 - listY;
        cosmeticPaneBounds = new Bounds(innerX, listY, innerW, listH);
        float previousAlpha = Render2DUtil.getRenderAlpha();
        float reveal = MathHelper.clamp((System.nanoTime() - filterChangedAt) / 170_000_000F, 0, 1);
        Render2DUtil.setRenderAlpha(previousAlpha * smoothStep(0, 1, reveal));
        try {
            if (cosmeticFilterOpen) {
                renderCosmeticFilter(matrix, module, groups, mouseX, mouseY);
            } else {
                renderCosmeticCollection(context, matrix, entries, mouseX, mouseY);
            }
        } finally {
            Render2DUtil.setRenderAlpha(previousAlpha);
        }
        renderCosmeticPreview(context, matrix, module, px + cardW + GAP, py, cardW, ph, mouseX, mouseY);
    }

    private void renderCosmeticFilter(MatrixStack matrix, Module module, List<GroupSetting> groups, int mouseX, int mouseY) {
        Bounds pane = cosmeticPaneBounds;
        float rowY = pane.y;
        for (int index = -1; index < groups.size(); index++) {
            GroupSetting group = index < 0 ? null : groups.get(index);
            String name = group == null ? "" : group.getName();
            String label = group == null ? cosmeticLabel("All items", "Все предметы") : cosmeticGroupName(name);
            Bounds row = new Bounds(pane.x, rowY, pane.width, 25);
            cosmeticTabs.add(new CosmeticTabBounds(name, row));
            MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 6,
                    highlight("cosmeticTab:" + name, row.hover(mouseX, mouseY) || cosmeticTab.equals(name), FIELD, 0x16FFFFFF));
            MenuKit.leftCentered(matrix, MenuStyle.font(10), MenuStyle.fit(label, row.width - 30, 10),
                    row.x + 9, rowY + 12.5F, TEXT);
            if (cosmeticTab.equals(name)) {
                MenuKit.icon(matrix, "\uE05A", row.x + row.width - 12, rowY + 12.5F, 8, accent());
            }
            rowY += 28;
        }

        cosmeticMasterBounds = new Bounds(pane.x, pane.y + pane.height - 28, pane.width, 28);
        MenuStyle.fill(matrix, pane.x, cosmeticMasterBounds.y, pane.width, 28, 6,
                highlight("cosmeticMaster", cosmeticMasterBounds.hover(mouseX, mouseY), FIELD, 0x16FFFFFF));
        MenuKit.leftCentered(matrix, MenuStyle.font(10), cosmeticLabel("Enable cosmetics", "Включить косметику"),
                pane.x + 9, cosmeticMasterBounds.y + 14, TEXT);
        MenuControls.toggle(matrix, pane.x + pane.width - 30, cosmeticMasterBounds.y + 7,
                module.getAnimation().getOutput().floatValue());
    }

    private void renderCosmeticCollection(DrawContext context, MatrixStack matrix, List<CosmeticEntry> entries,
                                          int mouseX, int mouseY) {
        Bounds pane = cosmeticPaneBounds;
        float contentH = Math.max(0, entries.size() * (COSMETIC_ROW_H + COSMETIC_ROW_GAP) - COSMETIC_ROW_GAP);
        cosmeticsMaxScroll = Math.max(0, contentH - pane.height);
        cosmeticsScrollTarget = MathHelper.clamp(cosmeticsScrollTarget, -cosmeticsMaxScroll, 0);
        cosmeticsScroll = MathHelper.clamp((float) MathUtil.interpolateSmooth(
                1.7D, cosmeticsScroll, cosmeticsScrollTarget), -cosmeticsMaxScroll, 0);
        if (entries.isEmpty()) {
            MenuKit.centered(matrix, MenuStyle.font(11), cosmeticLabel("No items found", "Предметы не найдены"),
                    pane.x + pane.width / 2, pane.y + pane.height / 2, MUTED);
            return;
        }

        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), pane.x, pane.y, pane.width, pane.height);
        context.enableScissor((int) pane.x, (int) pane.y, (int) (pane.x + pane.width), (int) (pane.y + pane.height));
        try {
            for (int index = 0; index < entries.size(); index++) {
                float rowY = pane.y + cosmeticsScroll + index * (COSMETIC_ROW_H + COSMETIC_ROW_GAP);
                if (rowY + COSMETIC_ROW_H <= pane.y) continue;
                if (rowY >= pane.y + pane.height) break;
                CosmeticEntry item = entries.get(index);
                Bounds row = new Bounds(pane.x, rowY, pane.width, COSMETIC_ROW_H);
                cosmeticItemBounds.add(new CosmeticItemBounds(item, row));
                boolean locked = CosmeticCollections.isLocked(item.value);
                boolean selected = item.equals(cosmeticPreview);
                boolean hovered = pane.hover(mouseX, mouseY) && row.hover(mouseX, mouseY);
                MenuStyle.fill(matrix, row.x, row.y, row.width, row.height, 8,
                        highlight(item, selected || hovered, FIELD, 0x14FFFFFF));
                MenuStyle.fill(matrix, row.x + 7, row.y + 7, 40, 40, 6, FIELD);
                drawCosmeticArt(context, matrix, item, row.x + 27, row.y + 27.5F, 33, locked ? 0.45F : 1.0F);
                MenuKit.leftCentered(matrix, MenuStyle.medium(12), MenuStyle.fit(cosmeticName(item), row.width - 80, 12),
                        row.x + 56, row.y + 20, TEXT);
                String type = cosmeticType(item) + (locked ? cosmeticLabel(" · Locked", " · Закрыто") : "");
                MenuKit.leftCentered(matrix, MenuStyle.font(10), type, row.x + 56, row.y + 37, MUTED);
                if (locked) drawCosmeticLock(matrix, row.x + row.width - 13, row.y + 27);
            }
        } finally {
            context.disableScissor();
            scissor.pop();
        }
        MenuKit.scrollbar(matrix, pane.x + pane.width + 7, pane.y, pane.height, contentH, cosmeticsScroll);
    }

    private void renderCosmeticPreview(DrawContext context, MatrixStack matrix, Module module,
                                       float px, float py, float pw, float ph, int mouseX, int mouseY) {
        float settingsY = py + ph - 111;
        float previewH = settingsY - py - GAP;
        float innerX = px + PAD;
        float innerW = pw - PAD * 2;
        MenuStyle.fill(matrix, px, py, pw, previewH, 10, FIELD);
        MenuStyle.outline(matrix, px, py, pw, previewH, 10, 0.65F, MenuStyle.border());
        MenuKit.leftCentered(matrix, MenuStyle.medium(13), cosmeticLabel("Preview", "Предпросмотр"), innerX, py + 21, TEXT);
        float artY = py + 45;
        float artH = previewH - 111;
        MenuStyle.fill(matrix, innerX, artY, innerW, artH, 8, FIELD);
        MenuStyle.outline(matrix, innerX, artY, innerW, artH, 8, 0.65F, MenuStyle.border());
        CosmeticEntry entry = cosmeticPreview;
        if (entry != null) {
            boolean locked = CosmeticCollections.isLocked(entry.value);
            if (!entry.equals(displayedPreview)) {
                displayedPreview = entry;
                previewChangedAt = System.nanoTime();
            }
            float reveal = smoothStep(0, 1, MathHelper.clamp((System.nanoTime() - previewChangedAt) / 190_000_000F, 0, 1));
            drawCosmeticArt(context, matrix, entry, innerX + innerW / 2, artY + artH / 2,
                    MathHelper.lerp(reveal, 142, 155), reveal);
            MenuKit.leftCentered(matrix, MenuStyle.medium(13), MenuStyle.fit(cosmeticName(entry), innerW, 13),
                    innerX, py + previewH - 43, TEXT);
            MenuKit.leftCentered(matrix, MenuStyle.font(10), cosmeticType(entry) + (locked ? cosmeticLabel(" · Locked", " · Закрыто") : ""),
                    innerX, py + previewH - 24, MUTED);
        }

        MenuStyle.fill(matrix, px, settingsY, pw, 111, 10, FIELD);
        MenuStyle.outline(matrix, px, settingsY, pw, 111, 10, 0.65F, MenuStyle.border());
        MenuKit.leftCentered(matrix, MenuStyle.medium(13), cosmeticLabel("Settings", "Настройки"), innerX, settingsY + 21, TEXT);
        if (entry == null) return;
        boolean locked = CosmeticCollections.isLocked(entry.value);
        List<Setting> switches = new ArrayList<>();
        if (entry.group.isCheckbox()) switches.add(entry.group);
        for (Setting child : entry.group.getSubSettings()) {
            if (child instanceof BooleanSetting && child.isVisible()) switches.add(child);
        }
        if (switches.isEmpty()) return;
        float rowH = Math.min(32, 64.0F / switches.size());
        float rowY = settingsY + 38;
        for (Setting setting : switches) {
            boolean primary = setting instanceof GroupSetting || setting.getName().startsWith("Включить");
            boolean enabled = setting instanceof GroupSetting group ? group.isValue() : ((BooleanSetting) setting).isValue();
            if (primary) enabled &= module.isState();
            Bounds row = new Bounds(innerX, rowY, innerW, rowH);
            MenuStyle.separator(matrix, innerX, rowY, innerW, false);
            if (!locked) {
                cosmeticToggles.add(new CosmeticToggleBounds(setting, row, primary));
                if (row.hover(mouseX, mouseY)) MenuStyle.fill(matrix, innerX, rowY + 1, innerW, rowH - 2, 5, FIELD);
            }
            String label = primary ? cosmeticLabel("Enabled", "Включено")
                    : setting.getName().startsWith("Только") ? cosmeticLabel("Only for me", "Только у себя")
                    : setting.getName().equals("Друзья") ? cosmeticLabel("Friends", "На друзьях") : settingName(setting.getName());
            MenuKit.leftCentered(matrix, MenuStyle.font(12), MenuStyle.fit(label, innerW - 28, 12),
                    innerX, rowY + rowH / 2, locked ? MUTED : TEXT);
            drawSettingToggle(matrix, setting, enabled && !locked, innerX + innerW - 25, rowY + (rowH - 14) / 2);
            rowY += rowH;
        }
    }

    private void drawCosmeticArt(DrawContext context, MatrixStack matrix, CosmeticEntry item,
                                 float cx, float cy, float size, float alpha) {
        Identifier custom = getCosmeticCustomIcon(item.setting, item.value, item.index);
        if (custom != null) {
            context.getMatrices().pushMatrix();
            try {
                context.getMatrices().translate(cx - size / 2, cy - size / 2);
                context.getMatrices().scale(size / 16, size / 16);
                context.drawTexture(RenderPipelines.GUI_TEXTURED, custom, 0, 0, 0F, 0F, 16, 16, 16, 16,
                        Render2DUtil.applyRenderAlpha(ColorUtil.multAlpha(0xFFFFFFFF, alpha)));
            } finally {
                context.getMatrices().popMatrix();
            }
            return;
        }
        ItemStack stack = cosmeticPreviewStack(item.setting, item.value, item.index);
        if (stack.isEmpty()) return;
        context.getMatrices().pushMatrix();
        try {
            context.getMatrices().translate(cx, cy);
            context.getMatrices().scale(size / 16.0F, size / 16.0F);
            ItemGuiAlpha.render(alpha, () -> context.drawItem(stack, -8, -8));
        } finally {
            context.getMatrices().popMatrix();
        }
    }

    private void drawCosmeticLock(MatrixStack matrix, float cx, float cy) {
        MenuStyle.outline(matrix, cx - 2.5F, cy - 4, 5, 5, 2, 0.8F, MUTED);
        MenuStyle.outline(matrix, cx - 4, cy - 1, 8, 5.5F, 1.5F, 0.8F, MUTED);
        MenuStyle.fill(matrix, cx - 0.5F, cy + 1, 1, 1.5F, 0.5F, MUTED);
    }

    private void resetCosmeticScroll() {
        cosmeticsScrollTarget = 0;
        cosmeticsScroll = 0;
    }

    private static String cosmeticLabel(String english, String russian) {
        return MenuDescriptionLocalizer.isRussian() ? russian : english;
    }

    private static String cosmeticGroupName(String name) {
        return switch (name) {
            case "Мечи" -> cosmeticLabel("Swords", "Мечи");
            case "Ножи" -> cosmeticLabel("Knives", "Ножи");
            case "Булавы" -> cosmeticLabel("Maces", "Булавы");
            case "Арбалет" -> cosmeticLabel("Crossbows", "Арбалеты");
            case "Тотемы" -> cosmeticLabel("Totems", "Тотемы");
            case "Питомцы" -> cosmeticLabel("Pets", "Питомцы");
            case "Крылья" -> cosmeticLabel("Wings", "Крылья");
            case "Рюкзаки" -> cosmeticLabel("Backpacks", "Рюкзаки");
            case "Часы" -> cosmeticLabel("Watches", "Часы");
            case "Кастомные модели" -> cosmeticLabel("Custom models", "Модели");
            default -> settingName(name);
        };
    }

    private static String cosmeticName(CosmeticEntry item) {
        return switch (item.value) {
            case "Ancient Royal Great Sword" -> "Ancient Royal Guard";
            case "Клинок Затмения" -> cosmeticLabel("Eclipse Blade", "Клинок Затмения");
            default -> item.value;
        };
    }

    private static String cosmeticType(CosmeticEntry item) {
        if (item.value.equals("Amethyst Shuriken")) return cosmeticLabel("Throwable", "Метательное");
        if (item.group.getName().equals("Мечи")) return cosmeticLabel("Sword", "Меч");
        return cosmeticGroupName(item.group.getName());
    }

    private Module cosmeticsModule() {
        return modules.values().stream().flatMap(List::stream)
                .filter(candidate -> candidate.getName().equalsIgnoreCase("Cosmetics"))
                .findFirst().orElse(null);
    }

    private static Identifier cosmeticTexture(String path) {
        return COSMETIC_TEXTURES.computeIfAbsent(path, value -> Identifier.of("minecraft", value));
    }

    private Identifier getCosmeticCustomIcon(SelectSetting select, String value, int index) {
        String name = select.getName();
        if (name.equals("Питомец")) {
            String petId = ru.recoin.implement.features.modules.render.cosmetics.Cosmetics.wardrobePetId(value);
            return petId == null ? null : cosmeticTexture("textures/cosmetics/pet_" + petId + ".png");
        }
        if (name.equals("Модель ножа")) {
            String icon = ru.recoin.implement.features.modules.render.cosmetics.render.KnifeViewRenderer.iconPath(value);
            return icon == null ? null : cosmeticTexture(icon);
        }
        if (name.equals("Модель крыльев")) {
            return switch (value) {
                case "Крылья ангела" -> cosmeticTexture("textures/cosmetics/wing_angel.png");
                case "Крылья вулкана" -> cosmeticTexture("textures/cosmetics/wing_vulcano.png");
                case "Крылья дракончика" -> cosmeticTexture("textures/cosmetics/wing_dragon.png");
                case "Снежные крылья" -> cosmeticTexture("textures/cosmetics/wing_snow.png");
                case "Крылья Затмения" -> cosmeticTexture("textures/cosmetics/wing_eclipse.png");
                default -> cosmeticTexture("textures/cosmetics/wing_angel.png");
            };
        }
        if (name.equals("Модель рюкзака")) {
            return switch (value) {
                case "Frog Backpack" -> cosmeticTexture("textures/cosmetics/backpack_frog.png");
                case "Backpack 1" -> cosmeticTexture("textures/cosmetics/backpack_1.png");
                case "Backpack 2" -> cosmeticTexture("textures/cosmetics/backpack_2.png");
                case "Backpack 3" -> cosmeticTexture("textures/cosmetics/backpack_3.png");
                case "Backpack 4" -> cosmeticTexture("textures/cosmetics/backpack_4.png");
                case "Backpack 5" -> cosmeticTexture("textures/cosmetics/backpack_5.png");
                case "Backpack 6" -> cosmeticTexture("textures/cosmetics/backpack_6.png");
                case "Backpack 7" -> cosmeticTexture("textures/cosmetics/backpack_7.png");
                case "Backpack 8" -> cosmeticTexture("textures/cosmetics/backpack_8.png");
                case "Backpack 9" -> cosmeticTexture("textures/cosmetics/backpack_9.png");
                default -> cosmeticTexture("textures/cosmetics/backpack_1.png");
            };
        }
        if (name.equals("Модель часов")) {
            return switch (value) {
                case "Rolex Daytona Gold" -> cosmeticTexture("textures/cosmetics/watch_daytona.png");
                case "Rolex Datejust Blue" -> cosmeticTexture("textures/cosmetics/watch_datejust.png");
                case "Casio G-Shock" -> cosmeticTexture("textures/cosmetics/watch_gshock.png");
                case "Apple Watch" -> cosmeticTexture("textures/cosmetics/watch_apple.png");
                case "Часы Затмения" -> cosmeticTexture("textures/cosmetics/watch_eclipse.png");
                default -> cosmeticTexture("textures/cosmetics/watch_submariner.png");
            };
        }
        if (name.equals("Модель игрока")) {
            return switch (value) {
                case "Sahur" -> cosmeticTexture("textures/cosmetics/model_sahur.png");
                case "Beer" -> cosmeticTexture("textures/cosmetics/model_beer.png");
                case "CrazyRabbit" -> cosmeticTexture("textures/cosmetics/model_crazyrabbit.png");
                case "Дед Мороз" -> cosmeticTexture("textures/cosmetics/model_santa.png");
                case "Страж Затмения" -> cosmeticTexture("textures/cosmetics/model_eclipse.png");
                default -> null;
            };
        }
        return null;
    }

    private ItemStack cosmeticPreviewStack(SelectSetting select, String value, int index) {
        String name = select.getName();
        if (name.equals("Модель меча")) {
            return CosmeticWeaponModels.preview(new ItemStack(Items.NETHERITE_SWORD), value, false);
        }
        if (name.equals("Модель булавы")) {
            return CosmeticWeaponModels.preview(new ItemStack(Items.MACE), value, true);
        }
        if (name.equals("Модель арбалета")) {
            return CosmeticWeaponModels.applyCrossbow(new ItemStack(Items.CROSSBOW), value);
        }
        if (name.equals("Модель тотема")) {
            return CosmeticWeaponModels.previewTotem(new ItemStack(Items.TOTEM_OF_UNDYING), value);
        }
        if (name.equals("Питомец")) {
            return switch (value) {
                case "Жаба" -> new ItemStack(Items.FROG_SPAWN_EGG);
                case "Робот" -> new ItemStack(Items.IRON_GOLEM_SPAWN_EGG);
                case "Сова" -> new ItemStack(Items.PARROT_SPAWN_EGG);
                default -> ItemStack.EMPTY;
            };
        }
        if (name.equals("Вид жабы")) return new ItemStack(Items.FROG_SPAWN_EGG);
        if (name.equals("Тип робота")) {
            return switch (index % 4) {
                case 1 -> new ItemStack(Items.COPPER_BLOCK);
                case 2 -> new ItemStack(Items.GOLD_BLOCK);
                case 3 -> new ItemStack(Items.REDSTONE_BLOCK);
                default -> new ItemStack(Items.IRON_BLOCK);
            };
        }
        if (name.equals("Модель крыльев")) return new ItemStack(Items.ELYTRA);
        if (name.equals("Модель рюкзака")) {
            return switch (index % 5) {
                case 1 -> new ItemStack(Items.ENDER_CHEST);
                case 2 -> new ItemStack(Items.BARREL);
                case 3 -> new ItemStack(Items.SHULKER_BOX);
                case 4 -> new ItemStack(Items.BUNDLE);
                default -> new ItemStack(Items.CHEST);
            };
        }
        if (name.equals("Модель часов")) {
            return switch (index % 3) {
                case 1 -> new ItemStack(Items.RECOVERY_COMPASS);
                case 2 -> new ItemStack(Items.COMPASS);
                default -> new ItemStack(Items.CLOCK);
            };
        }
        if (name.equals("Модель игрока")) {
            return switch (value) {
                case "Инопланетянин" -> new ItemStack(Items.SLIME_BLOCK);
                case "Beer" -> new ItemStack(Items.HONEY_BOTTLE);
                case "CrazyRabbit" -> new ItemStack(Items.RABBIT_FOOT);
                default -> new ItemStack(Items.PLAYER_HEAD);
            };
        }
        return ItemStack.EMPTY;
    }

    private void renderThemeGallery(MatrixStack matrix, float px, float py, float pw, float ph,
                                   int mouseX, int mouseY) {
        Hud hud = Hud.getInstance();
        List<String> themes = hud.themeSetting.getList();
        themePageBounds = new Bounds(px, py, pw, ph);
        int columns = 3;
        float gap = 8.0F;
        float cardWidth = (pw - gap * (columns - 1) - 8.0F) / columns;
        float cardHeight = 79.0F;
        float rowGap = 8.0F;
        int rows = (themes.size() + columns - 1) / columns;
        float maxScroll = Math.max(0.0F, rows * (cardHeight + rowGap) - ph + rowGap);
        themePageScrollTarget = MathHelper.clamp(themePageScrollTarget, -maxScroll, 0);
        themePageScroll = MathHelper.clamp(MathHelper.lerp(navigationHoverBlend, themePageScroll, themePageScrollTarget), -maxScroll, 0);
        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), px, py, pw, ph);
        for (int i = 0; i < themes.size(); i++) {
            String theme = themes.get(i);
            int column = i % columns;
            int row = i / columns;
            float cardX = px + column * (cardWidth + gap);
            float cardY = py + 4.0F + row * (cardHeight + rowGap) + themePageScroll;
            if (cardY + cardHeight < py || cardY > py + ph) continue;
            boolean selected = hud.themeSetting.isSelected(theme);
            boolean hovered = new Bounds(cardX, cardY, cardWidth, cardHeight).hover(mouseX, mouseY);
            float hover = (float) MathUtil.interpolateSmooth(1.6D,
                    themeCardHover.getOrDefault(theme, 0.0F), hovered ? 1.0F : 0.0F);
            themeCardHover.put(theme, hover);
            int accent = hud.themeColorFor(theme);
            drawImmediateRect(matrix, cardX, cardY, cardWidth, cardHeight, 7.0F, 0,
                    ColorUtil.overCol(0xD5121A28, ColorUtil.multAlpha(accent, 0.18F), hover));
            int startCol = hud.themeGradientStartFor(theme, System.currentTimeMillis());
            int endCol = hud.themeGradientEndFor(theme, System.currentTimeMillis());
            MenuStyle.gradient(matrix, cardX + 4.0F, cardY + 4.0F, cardWidth - 8.0F, 48.0F, 5.0F,
                    startCol, endCol);
            int outline = selected ? ColorUtil.multAlpha(accent, 0.95F) : 0xA52B3A52;
            drawImmediateOutline(matrix, cardX, cardY, cardWidth, cardHeight, 7.0F, outline);
            MenuStyle.font(9).drawString(matrix, MenuStyle.fit(theme, cardWidth - 36.0F, 9.0F),
                    cardX + 7.0F, cardY + 61.0F, selected ? TEXT : 0xFFC3C7D1);
            String number = Integer.toString(i + 1);
            MenuStyle.font(8).drawString(matrix, number,
                    cardX + cardWidth - MenuStyle.font(8).getStringWidth(number) - 7.0F,
                    cardY + 62.0F, selected ? accent : MUTED);
            themeBounds.add(new ThemeBounds(theme, new Bounds(cardX, cardY, cardWidth, cardHeight)));
        }
        scissor.pop();
        if (maxScroll > 0.0F) {
            float trackX = px + pw + 6.0F;
            float thumbH = Math.max(22.0F, ph * ph / (ph + maxScroll));
            float thumbY = py + (-themePageScroll / maxScroll) * (ph - thumbH);
            drawImmediateRect(matrix, trackX, py, 2.5F, ph, 1.25F, 0, 0xFF202633);
            drawImmediateRect(matrix, trackX, thumbY, 2.5F, thumbH, 1.25F, 0, 0xFF647EA6);
        }
    }
    public void renderThemeWave(DrawContext context) {
        if (true) return;
        float progress = MathHelper.clamp((System.currentTimeMillis() - themeWaveStart) / 760.0F, 0.0F, 1.0F);

        Render2DUtil.onRender(context);
        context.drawDeferredElements();
        FontRenderer.flushQueuedText(context);
        THEME_WAVE.draw(0.0F, 0.0F, window.getScaledWidth(), window.getScaledHeight(), progress,
                ColorUtil.multAlpha(themeWaveColor, 0.92F));
        if (!pendingTheme.isEmpty() && progress >= 0.50F) {
            Hud.getInstance().themeSetting.setSelected(pendingTheme);
            pendingTheme = "";
        }
        if (progress >= 1.0F) themeWaveStart = -1L;
    }

    private void renderThemeEditor(MatrixStack matrix, float px, float py, float pw, float ph, int mouseX, int mouseY) {
        Hud hud = Hud.getInstance();
        themeEditorPanel = new Bounds(px, py, pw, ph);
        drawThemeEditorSurface(matrix, px, py, pw, ph);
        drawThemeEditorHeader(matrix, px, py, pw);

        float innerX = px + 10.0F;
        float innerW = pw - 20.0F;
        float rowY = py + HEADER_H + 5.0F;
        rowY = drawEditorColor(matrix, hud.customThemeColor1, "Основной", innerX, rowY, innerW);
        rowY = drawEditorColor(matrix, hud.customOutlineColor, "Активная обводка", innerX, rowY, innerW);
        rowY = drawEditorColor(matrix, hud.customInactiveOutlineColor, "Неактивная обводка", innerX, rowY, innerW);
        rowY = drawEditorColor(matrix, hud.customActiveModuleColor, "Активные модули", innerX, rowY, innerW);
        rowY = drawEditorColor(matrix, hud.customInactiveModuleColor, "Неактивные модули", innerX, rowY, innerW);
        rowY = drawEditorColor(matrix, hud.customTextColor, "Текст", innerX, rowY, innerW);
        rowY = drawEditorColor(matrix, hud.customInactiveTextColor, "Неактивный текст", innerX, rowY, innerW);
        rowY = drawEditorColor(matrix, hud.customSliderColor, "Слайдер", innerX, rowY, innerW);
        rowY = drawEditorColor(matrix, hud.customInactiveSliderColor, "Неактивный слайдер", innerX, rowY, innerW);

        rowY += 9.0F;
        MenuStyle.font(7).drawString(matrix, "Темы · famelov", innerX, rowY, MUTED);
        rowY += 9.0F;
        float dot = 10.0F;
        float dotGap = 5.0F;
        float dotX = innerX;
        String hoveredTheme = null;
        for (String theme : hud.themeSetting.getList()) {
            boolean selected = hud.themeSetting.isSelected(theme);
            rectangle.render(ShapeProperties.create(matrix, dotX, rowY, dot, dot)
                    .round(dot / 2.0F).thickness(selected ? 1.0F : 0.0F)
                    .outlineColor(selected ? TEXT : 0x00000000)
                    .color(hud.themeColorFor(theme)).build());
            Bounds dotBounds = new Bounds(dotX, rowY, dot, dot);
            if (dotBounds.hover(mouseX, mouseY)) hoveredTheme = theme;
            themeBounds.add(new ThemeBounds(theme, dotBounds));
            dotX += dot + dotGap;
        }
        rowY += 18.0F;
        if (hoveredTheme != null) {
            String displayName = "Custom".equals(hoveredTheme)
                    ? Objects.requireNonNullElse(hud.customThemeName.getText(), "Custom") : hoveredTheme;
            MenuStyle.font(7).drawString(matrix, displayName + " · famelov", innerX, rowY - 6.0F, MUTED);
        }
        String name = Objects.requireNonNullElse(hud.customThemeName.getText(), "");
        if (editingText == hud.customThemeName) name += "_";
        drawImmediateRect(matrix, innerX, rowY, innerW, 13.0F, 3.0F, 0.3F, 0x331C2230);
        MenuStyle.font(8).drawString(matrix, name.isBlank() ? "Название темы" : name,
                innerX + 5.0F, rowY + 3.7F, name.isBlank() ? MUTED : TEXT);
        settingBounds.put(hud.customThemeName, new Bounds(innerX, rowY, innerW, 13.0F));
        rowY += 17.0F;
        themePlusBounds = new Bounds(innerX, rowY, innerW, 14.0F);
        drawImmediateRect(matrix, innerX, rowY, innerW, 14.0F, 3.0F, 0.3F, ColorUtil.multAlpha(accent(), 0.28F));
        MenuStyle.medium(8).drawCenteredString(matrix, "Создать", innerX + innerW / 2.0F, rowY + 4.0F, TEXT);
        themeEditorList = null;
    }

    private Bounds drawThemeModeButton(MatrixStack matrix, String label, float bx, float by, float bw, boolean selected) {
        rectangle.render(ShapeProperties.create(matrix, bx, by, bw, 13.0F).round(4.0F)
                .color(selected ? ColorUtil.multAlpha(accent(), 0.35F) : 0x48131735).build());
        MenuStyle.font(8).drawCenteredString(matrix, label, bx + bw / 2.0F, by + 4.1F,
                selected ? 0xFFFFFFFF : 0xFF8B93A8);
        return new Bounds(bx, by, bw, 13.0F);
    }

    private float drawEditorColor(MatrixStack matrix, ColorSetting setting, String label,
                                  float bx, float by, float bw) {
        MenuStyle.font(8).drawString(matrix, label, bx, by + 3.6F, 0xFF8F97AB);
        float swatchX = bx + bw - 25.0F;
        rectangle.render(ShapeProperties.create(matrix, swatchX, by + 1.0F, 25.0F, 10.0F)
                .round(4.0F).thickness(1.0F).outlineColor(Hud.getInstance().themeOutlineColor())
                .color(setting.getColor()).build());
        settingBounds.put(setting, new Bounds(swatchX, by, 25.0F, 12.0F));
        return by + 13.0F;
    }

    private void drawThemeEditorHeader(MatrixStack matrix, float px, float py, float pw) {
        rectangle.render(ShapeProperties.create(matrix, px + 1.0F, py + 1.0F,
                        pw - 2.0F, HEADER_CARD_H - 1.0F)
                .round(7.0F)
                .color(0xFF111217).build());
        MenuStyle.separator(matrix, px + 9.0F, py + HEADER_CARD_H - 1.0F, pw - 18.0F, false);
        MenuStyle.medium(11).drawCenteredString(
                matrix, "Theme Editor", px + pw / 2.0F, py + 10.3F, TEXT);
        themeCloseBounds = new Bounds(px + pw - 19.0F, py + 6.0F, 13.0F, 13.0F);
        Fonts.getMenuSize(13, Fonts.Type.INTER_SEMI).drawCenteredString(
                matrix, "x", px + pw - 12.5F, py + 10.2F, 0xFF8E96AA);
    }

    private void drawThemeEditorSurface(MatrixStack matrix, float x, float y, float w, float h) {
        boolean wasHud = Render2DUtil.isHudDecorationActive();
        boolean wasGui = Render2DUtil.isGuiDecorationActive();
        Render2DUtil.setHudDecorationActive(true);
        Render2DUtil.setGuiDecorationActive(true);
        try {
            blur.setLiveMode(true);
            blur.render(ShapeProperties.create(matrix, x, y, w, h)
                    .round(8.0F).softness(5.0F).color(0xF508090D).build());
        } finally {
            blur.setLiveMode(false);
            Render2DUtil.setHudDecorationActive(wasHud);
            Render2DUtil.setGuiDecorationActive(wasGui);
        }
        rectangle.render(ShapeProperties.create(matrix, x, y, w, h)
                .round(8.0F).thickness(1.0F)
                .outlineColor(0xA52B3A52)
                .color(0xE908090D).build());
    }

    public void toggleThemeEditor() {
        updateThemeEditorAnimation();
        themeEditorOpen = !themeEditorOpen;
        section = themeEditorOpen ? "Themes" : "";
        themeEditorAnimationStart = themeEditorAnimation;
        themeEditorAnimationTarget = themeEditorOpen ? 1.0F : 0.0F;
        themeEditorAnimationStartNanos = System.nanoTime();
        themeEditorScroll = 0.0F;
    }

    public boolean isThemeEditorOpen() {
        return themeEditorOpen;
    }

    public float updateThemeEditorAnimation() {
        long now = System.nanoTime();
        if (themeEditorAnimationStartNanos == 0L) {
            themeEditorAnimationTarget = themeEditorOpen ? 1.0F : 0.0F;
            themeEditorAnimation = themeEditorAnimationTarget;
            themeEditorAnimationStart = themeEditorAnimation;
            themeEditorAnimationStartNanos = now;
            return themeEditorAnimation;
        }

        float distance = Math.abs(themeEditorAnimationTarget - themeEditorAnimationStart);
        long duration = Math.max(120_000_000L, (long) (THEME_EDITOR_ANIMATION_NANOS * distance));
        float progress = MathHelper.clamp(
                (now - themeEditorAnimationStartNanos) / (float) duration, 0.0F, 1.0F);
        float eased = progress * progress * (3.0F - 2.0F * progress);
        themeEditorAnimation = MathHelper.lerp(eased, themeEditorAnimationStart, themeEditorAnimationTarget);
        if (progress >= 1.0F) themeEditorAnimation = themeEditorAnimationTarget;
        return themeEditorAnimation;
    }

    private void renderPanel(DrawContext context, MatrixStack matrix, ModuleCategory category, float px, float py,
                             float pw, float ph, int mouseX, int mouseY, float delta, float entranceOffset) {
        panels.put(category, new Bounds(px, py, pw, ph));
        float viewY = py;
        float viewH = ph;
        float cardWidth = (pw - GAP) / 2;
        List<Module> list = filtered(category);
        if (section.isEmpty() && search.getText().isBlank() && !list.isEmpty() && visitedCategories.add(category)) {
            // First visit mirrors the expanded left card and the second right card in the design.
            for (int start : new int[]{0, 3}) {
                for (int i = start; i < list.size(); i += 2) {
                    Module module = list.get(i);
                    if (hasSettings(module)) {
                        expanded.add(module);
                        expandAnimation.put(module, 1.0F);
                        break;
                    }
                }
            }
        }
        String view = category.name() + ":" + section + ":" + search.getText().trim().toLowerCase(Locale.ROOT);
        if (!moduleLayoutView.equals(view)) {
            moduleMotions.clear();
            moduleLayoutOrder = List.of();
            moduleLayoutView = view;
            raisedFavoriteModule = null;
        }
        boolean reorder = !moduleLayoutOrder.isEmpty() && !moduleLayoutOrder.equals(list);
        long now = System.nanoTime();
        float[] columns = {0, 0};
        for (int i = 0; i < list.size(); i++) {
            Module module = list.get(i);
            int column = i % 2;
            float expand = updateExpand(module, expanded.contains(module));
            float targetX = column * (cardWidth + GAP);
            float targetY = columns[column];
            ModuleMotion motion = moduleMotions.get(module);
            if (motion == null) {
                motion = new ModuleMotion(targetX, targetY);
                moduleMotions.put(module, motion);
            }
            motion.moveTo(targetX, targetY, now, reorder);
            columns[column] += moduleHeight(module, cardWidth, expand) + ROW_GAP;
        }
        moduleLayoutOrder = list;
        moduleMotions.keySet().retainAll(list);
        float max = Math.max(0, Math.max(columns[0], columns[1]) - ROW_GAP - viewH);
        String scrollKey = scrollKey(category);
        float current = MathHelper.clamp(scroll.getOrDefault(scrollKey, 0.0F), -max, 0);
        scroll.put(scrollKey, current);
        float smooth = (float) MathUtil.interpolateSmooth(2.0D, smoothScroll.getOrDefault(scrollKey, current), current);
        smoothScroll.put(scrollKey, smooth);
        ScissorManager scissor = Main.getInstance().getScissorManager();
        float bottom = Math.min(py + ph, y + height - 1);
        float scaleY = context.getMatrices().m11();
        float offsetY = context.getMatrices().m21();
        float clipBottom = (float) ((Math.floor(bottom * scaleY + offsetY) - offsetY - 0.001F) / scaleY);
        scissor.push(matrix.peek().getPositionMatrix(), px, py, pw, Math.max(0, clipBottom - py));
        ModuleMotion raised = moduleMotions.get(raisedFavoriteModule);
        if (raised == null || !raised.isMoving()) raisedFavoriteModule = null;
        boolean layered = moduleMotions.values().stream().anyMatch(ModuleMotion::isMoving);
        List<Module> paintOrder = list;
        if (raisedFavoriteModule != null) {
            paintOrder = new ArrayList<>(list);
            paintOrder.remove(raisedFavoriteModule);
            paintOrder.add(raisedFavoriteModule);
        }
        List<FontRenderer.TextOcclusion> occlusions = new ArrayList<>();
        if (layered) {
            for (Module module : paintOrder) {
                ModuleMotion motion = moduleMotions.get(module);
                float expand = expandAnimation.getOrDefault(module, 0.0F);
                float moduleHeight = moduleHeight(module, cardWidth, expand);
                occlusions.add(moduleTextOcclusion(context, px + motion.x,
                        viewY + smooth + entranceOffset + motion.y, cardWidth, moduleHeight));
            }
        }
        for (int i = 0; i < paintOrder.size(); i++) {
            Module module = paintOrder.get(i);
            ModuleMotion motion = moduleMotions.get(module);
            drawModule(context, matrix, module, px + motion.x, viewY + smooth + entranceOffset + motion.y, cardWidth,
                    mouseX, mouseY, delta, viewY, clipBottom, layered,
                    layered ? occlusions.subList(i + 1, occlusions.size()) : List.of());
        }
        if (list.isEmpty()) {
            MenuStyle.medium(10).drawCenteredString(matrix,
                    MenuDescriptionLocalizer.isRussian() ? "Модули не найдены" : "No modules found",
                    px + pw / 2, py + ph / 2 - 5.0F, MUTED);
        }
        scissor.pop();
        if (max > 0) {
            float thumb = Math.max(24, viewH * viewH / (viewH + max));
            drawImmediateRect(matrix, px + pw + 5, py + (-smooth / max) * (viewH - thumb),
                    1, thumb, 0.5F, 0, 0x286E6E6E);
        }
    }
    private float drawModule(DrawContext context, MatrixStack matrix, Module module, float mx, float my, float mw,
                             int mouseX, int mouseY, float delta, float visibleTop, float visibleBottom, boolean layered,
                             List<FontRenderer.TextOcclusion> occlusions) {
        boolean configurable = hasSettings(module);
        float expand = expandAnimation.getOrDefault(module, 0.0F);
        boolean windowHovered = windowManager.isHover(mouseX, mouseY);
        boolean hovered = !windowHovered && MathUtil.isHovered(mouseX, mouseY, mx, my, mw, ROW_H);
        if (hovered && my + ROW_H > visibleTop && my < visibleBottom) {
            hoveredModule = module;
            moduleHoverStart.putIfAbsent(module, System.currentTimeMillis());
        } else {
            moduleHoverStart.remove(module);
        }
        float active = module.getAnimation().getOutput().floatValue();
        float settingsVisibleH = expand > 0.002F ? settingsHeight(module, mw) * expand : 0.0F;
        float moduleH = moduleHeight(module, mw, expand);

        if (my + moduleH <= visibleTop || my >= visibleBottom) {
            updateBindChip(module, bindingModule == module);
            return my + moduleH + ROW_GAP;
        }

        if (layered) {
            FontRenderer.flushQueuedText(context);
            context.createNewRootLayer();
        }
        MenuStyle.fill(matrix, mx, my, mw, moduleH, 10, highlight(module, hovered, MenuStyle.moduleBackground(), 0x0EFFFFFF));
        MenuStyle.outline(matrix, mx, my, mw, moduleH, 10, 1, MenuStyle.SUBTLE_STROKE);
        boolean binding = bindingModule == module;
        float bindAnimation = updateBindChip(module, binding);
        String bind = binding ? "..." : module.getKey() == GLFW.GLFW_KEY_UNKNOWN
                ? "NONE" : StringUtil.getBindName(module.getKey());
        bind = MenuStyle.fit(bind, 48.0F, 9);
        float targetWidth = MenuStyle.font(9).getStringWidth(bind) + 12.0F;
        float chipWidth = (float) MathUtil.interpolateSmooth(1.0D,
                moduleBindWidthAnimation.getOrDefault(module, targetWidth), targetWidth);
        moduleBindWidthAnimation.put(module, chipWidth);
        float bindRight = mx + mw - 69.0F;
        float chipX = bindRight - chipWidth;
        float centerY = my + ROW_H / 2;
        FontRenderer nameFont = MenuStyle.medium(13);
        String name = MenuStyle.fitMedium(module.getVisibleName(),
                Math.max(0, bindRight - Math.max(chipWidth, targetWidth) - mx - 24.0F), 13);
        FontRenderer.TextBounds nameBounds = nameFont.getStringBounds(name);
        FontRenderer.TextBounds capBounds = nameFont.getStringBounds("H");
        MenuSearch.draw(matrix, nameFont, name, mx + PAD - nameBounds.x(),
                centerY - capBounds.y() - capBounds.height() / 2 - Render2DUtil.getTextYOffset(), MenuStyle.TEXT, search.getText());
        MenuStyle.fill(matrix, chipX, centerY - 7.5F, chipWidth, 15, 4,
                ColorUtil.overCol(FIELD, ColorUtil.multAlpha(accent(), 0.25F), bindAnimation));
        MenuKit.centered(matrix, MenuStyle.font(9), bind, chipX + chipWidth / 2, centerY,
                ColorUtil.overCol(NAV_MUTED, TEXT, bindAnimation));
        drawAnimatedStar(matrix, module, mx + mw - 59.5F, centerY - 5.5F, favorites.contains(module));
        MenuControls.toggle(matrix, mx + mw - 40, centerY - 7.5F, 22, 15, active);
        float hitTop = Math.max(my + 9, visibleTop);
        float hitBottom = Math.min(my + 31, visibleBottom);
        if (hitBottom > hitTop) {
            favoriteBounds.put(module, new Bounds(mx + mw - 63, hitTop, 18, hitBottom - hitTop));
            moduleBindBounds.put(module, new Bounds(chipX, hitTop, chipWidth, hitBottom - hitTop));
        }
        if (configurable) {
            float top = Math.max(my, visibleTop);
            float bottom = Math.min(my + ROW_H, visibleBottom);
            if (bottom > top) moduleTitleBounds.put(module,
                    new Bounds(mx, top, Math.max(0.0F, chipX - mx - 3), bottom - top));
        }
        Bounds bounds = new Bounds(mx, my, mw, ROW_H);
        moduleBounds.put(module, bounds);
        float clippedTop = Math.max(bounds.y, visibleTop);
        float clippedBottom = Math.min(bounds.y + bounds.height, visibleBottom);
        if (clippedBottom > clippedTop) {
            visibleModuleBounds.put(module,
                    new Bounds(bounds.x, clippedTop, bounds.width, clippedBottom - clippedTop));
        }

        if (settingsVisibleH > 0.0F) {
            drawSettings(context, matrix, module, mx, my + ROW_H - 2.0F, mw, mouseX, mouseY, delta, expand,
                    visibleTop, visibleBottom);
        }
        if (layered) {
            FontRenderer.flushQueuedText(context, occlusions);
            context.createNewRootLayer();
        }
        return my + moduleH + ROW_GAP;
    }

    private FontRenderer.TextOcclusion moduleTextOcclusion(DrawContext context, float x, float y, float width, float height) {
        var transform = context.getMatrices();
        float left = x * transform.m00() + y * transform.m10() + transform.m20();
        float top = x * transform.m01() + y * transform.m11() + transform.m21();
        float dx = width * transform.m00();
        float dy = width * transform.m01();
        float ex = height * transform.m10();
        float ey = height * transform.m11();
        float minX = Math.min(Math.min(left, left + dx), Math.min(left + ex, left + dx + ex));
        float minY = Math.min(Math.min(top, top + dy), Math.min(top + ey, top + dy + ey));
        float maxX = Math.max(Math.max(left, left + dx), Math.max(left + ex, left + dx + ex));
        float maxY = Math.max(Math.max(top, top + dy), Math.max(top + ey, top + dy + ey));
        return new FontRenderer.TextOcclusion(minX, minY, maxX - minX, maxY - minY);
    }

    private float drawSettings(DrawContext context, MatrixStack matrix, Module module, float sx, float sy, float sw,
                               int mouseX, int mouseY, float delta, float expand,
                               float visibleTop, float visibleBottom) {
        float h = settingsHeight(module, sw);
        sx += PAD;
        sw -= PAD * 2;
        float visibleH = h * expand;
        float settingsTop = Math.max(sy - 1.0F, visibleTop);
        float settingsBottom = Math.min(sy + visibleH + 1.0F, visibleBottom);
        if (settingsBottom <= settingsTop) {
            return sy + visibleH + 6.0F * expand;
        }
        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), sx - 4.0F, settingsTop, sw + 8.0F,
                settingsBottom - settingsTop);
        try {
            drawSettingList(context, matrix, module.settings(), sx, sy, sw, mouseX, mouseY,
                    settingsTop, settingsBottom);
        } finally {
            scissor.pop();
        }
        return sy + visibleH + 6.0F * expand;
    }

    private float drawSettingList(DrawContext context, MatrixStack matrix, List<Setting> source,
                                  float sx, float sy, float sw, int mouseX, int mouseY,
                                  float visibleTop, float visibleBottom) {
        float cy = sy;
        for (Setting setting : source) {
            if (!settingVisible(setting)) {
                continue;
            }
            float sh = settingHeight(setting, sw);
            if (cy + sh > visibleTop && cy < visibleBottom) {
                float top = Math.max(cy, visibleTop);
                settingBounds.put(setting, new Bounds(sx, cy, sw, sh));
                visibleSettingBounds.put(setting, new Bounds(sx, top, sw, Math.min(cy + sh, visibleBottom) - top));
                drawSetting(context, matrix, setting, sx, cy, sw, sh, mouseX, mouseY,
                        visibleTop, visibleBottom);
            }
            cy += sh;
        }
        return cy;
    }

    private void drawSetting(DrawContext context, MatrixStack matrix, Setting setting, float sx, float sy, float sw,
                             float sh, int mouseX, int mouseY, float visibleTop, float visibleBottom) {
        if (setting instanceof ru.recoin.implement.features.modules.movement.fireworkbooster.BoosterSectionHeaderSetting) {
            drawSimpleRow(matrix, settingName(setting.getName()), "", sx, sy, sw, false);
        } else if (setting instanceof ValueSetting value) {
            drawValue(matrix, value, sx, sy, sw, mouseX, mouseY);
        } else if (setting instanceof BooleanSetting bool) {
            drawBoolean(matrix, bool, sx, sy, sw);
        } else if (setting instanceof SelectSetting select) {
            drawChoice(matrix, select, select.getList(),
                    select.getSelected() == null ? List.of() : List.of(select.getSelected()),
                    sx, sy, sw, mouseX, mouseY, visibleTop, visibleBottom);
        } else if (setting instanceof MultiSelectSetting multi) {
            drawChoice(matrix, multi, multi.getList(), multi.getSelected(), sx, sy, sw, mouseX, mouseY, visibleTop, visibleBottom);
        } else if (setting instanceof BindSetting bind) {
            drawBind(matrix, bind, sx, sy, sw);
        } else if (setting instanceof ColorSetting color) {
            drawColor(matrix, color, sx, sy, sw);
        } else if (setting instanceof MultiColorSetting multiColor) {
            drawMultiColor(matrix, multiColor, sx, sy, sw, visibleTop, visibleBottom);
        } else if (setting instanceof GroupSetting group) {
            drawGroup(context, matrix, group, sx, sy, sw, mouseX, mouseY, visibleTop, visibleBottom);
        } else if (setting instanceof ButtonSetting button) {
            drawActionRow(matrix, setting, settingName(setting.getName()), buttonName(button), sx, sy, sw, mouseX, mouseY);
        } else if (setting instanceof TextSetting text) {
            String value = Objects.requireNonNullElse(text.getText(), "");
            boolean active = editingText == text;
            if (active) {
                value += System.currentTimeMillis() % 1000 < 500 ? "_" : "";
            } else if (value.isEmpty()) {
                value = MenuDescriptionLocalizer.isRussian() ? "Введите текст..." : "Type something...";
            }
            drawSettingField(matrix, text, value, MenuIcon.TEXT, active, sx, sy, sw);
        } else {
            drawSimpleRow(matrix, settingName(setting.getName()), "", sx, sy, sw, false);
        }
    }

    private void drawValue(MatrixStack matrix, ValueSetting value, float sx, float sy, float sw, int mouseX, int mouseY) {
        String text = value.isInteger() ? String.valueOf((int) value.getValue()) : BigDecimal.valueOf(value.getValue())
                .setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        String name = displayName(value);
        FontRenderer font = MenuStyle.font(12);
        float labelW = Math.min(sw * 0.46F, font.getStringWidth(name));
        float valueW = Math.max(26.0F, MenuStyle.font(10).getStringWidth(text) + 10.0F);
        float centerY = sy + 12.5F;
        float trackX = sx + labelW + 9.0F;
        float trackW = Math.max(12, sx + sw - valueW - 8.0F - trackX);
        Bounds track = new Bounds(trackX, sy, trackW, 25.0F);
        sliderBounds.put(value, track);
        if (draggingValue == value) {
            applyValueDrag(value, mouseX, track.x, track.width);
        }
        MenuKit.leftCentered(matrix, font, MenuStyle.fit(name, labelW + 0.1F, 12), sx, centerY, TEXT);
        MenuStyle.fill(matrix, sx + sw - valueW, centerY - 8.5F, valueW, 17, 5, FIELD);
        MenuKit.centered(matrix, MenuStyle.font(10), text, sx + sw - valueW / 2, centerY, TEXT);
        float target = value.getMax() <= value.getMin() ? 0.0F
                : MathHelper.clamp((value.getValue() - value.getMin()) / (value.getMax() - value.getMin()), 0.0F, 1.0F);
        float progress = MenuControls.sliderProgress(sliderAnimation.getOrDefault(value, target), target);
        sliderAnimation.put(value, progress);
        MenuStyle.fill(matrix, trackX, centerY - 1.5F, trackW, 3, 1.5F, FIELD);
        if (progress > 0.0F) MenuStyle.fill(matrix, trackX, centerY - 1.5F, trackW * progress, 3, 1.5F, accent());
        float knobX = trackX + trackW * progress;
        float radius = 3.5F + MenuStyle.toggleProgress(fieldAnimations, value, draggingValue == value || track.hover(mouseX, mouseY));
        MenuStyle.fill(matrix, knobX - radius, centerY - radius, radius * 2, radius * 2, radius, accent());
        float inner = radius - 1;
        MenuStyle.fill(matrix, knobX - inner, centerY - inner, inner * 2, inner * 2, inner, TEXT);
    }

    private void drawBoolean(MatrixStack matrix, BooleanSetting bool, float sx, float sy, float sw) {
        MenuKit.leftCentered(matrix, MenuStyle.font(12), MenuStyle.fit(displayName(bool), sw - 27, 12), sx, sy + 12.5F, TEXT);
        drawSettingToggle(matrix, bool, bool.isValue(), sx + sw - 20, sy + 5.5F);
    }

    private float choiceProgress(Setting setting) {
        return MenuStyle.toggleProgress(choiceAnimations, setting, inlineChoices == setting);
    }

    private void drawChoice(MatrixStack matrix, Setting setting, List<String> values, List<String> selected,
                            float sx, float sy, float sw, int mouseX, int mouseY, float visibleTop, float visibleBottom) {
        String summary = selected.stream().map(value -> optionName(setting.getName(), value))
                .collect(java.util.stream.Collectors.joining(", "));
        drawSettingField(matrix, setting, summary, MenuIcon.CARET, inlineChoices == setting, sx, sy, sw);
        float top = Math.max(visibleTop, sy + FIELD_ROW_H);
        float bottom = Math.min(visibleBottom, sy + FIELD_ROW_H + choiceProgress(setting) * values.size() * CHOICE_ROW_H);
        if (bottom <= top) return;
        var scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), sx, top, sw, bottom - top);
        try {
            List<ChipBounds> choices = new ArrayList<>();
            float cy = sy + FIELD_ROW_H;
            for (String value : values) {
                Bounds row = new Bounds(sx, cy, sw, CHOICE_ROW_H);
                if (cy + CHOICE_ROW_H > top && cy < bottom) {
                    boolean active = selected.contains(value);
                    MenuStyle.fill(matrix, sx, cy, sw, CHOICE_ROW_H - 2, 5,
                            row.hover(mouseX, mouseY) ? 0x14FFFFFF : FIELD);
                    MenuKit.leftCentered(matrix, MenuStyle.font(11), MenuStyle.fit(optionName(setting.getName(), value), sw - 30, 11),
                            sx + 9, cy + CHOICE_ROW_H / 2 - 1, active ? TEXT : MUTED);
                    if (active) MenuKit.icon(matrix, "\uE05A", sx + sw - 12, cy + CHOICE_ROW_H / 2 - 1, 9, accent());
                    float hitTop = Math.max(cy, top);
                    choices.add(new ChipBounds(value, new Bounds(sx, hitTop, sw, Math.min(cy + CHOICE_ROW_H, bottom) - hitTop)));
                }
                cy += CHOICE_ROW_H;
            }
            if (inlineChoices == setting) chipBounds.put(setting, choices);
        } finally {
            scissor.pop();
        }
    }

    private void drawBind(MatrixStack matrix, BindSetting bind, float sx, float sy, float sw) {
        boolean active = bindingSetting == bind;
        String key = active ? "..." : bind.getKey() == GLFW.GLFW_KEY_UNKNOWN ? "None" : StringUtil.getBindName(bind.getKey());
        drawSettingField(matrix, bind, key, MenuIcon.BIND, active, sx, sy, sw);
    }

    private void drawSettingField(MatrixStack matrix, Setting setting, String value, MenuIcon icon, boolean active,
                                  float sx, float sy, float sw) {
        MenuKit.leftCentered(matrix, MenuStyle.font(12), MenuStyle.fit(displayName(setting), sw, 12), sx, sy + 14, TEXT);
        float top = sy + FIELD_TOP;
        float center = top + FIELD_HEIGHT / 2.0F;
        MenuStyle.fill(matrix, sx, top, sw, FIELD_HEIGHT, 8, FIELD);
        float focus = MenuStyle.toggleProgress(fieldAnimations, setting, active);
        if (focus > 0.001F) MenuStyle.outline(matrix, sx, top, sw, FIELD_HEIGHT, 8, 1, ColorUtil.multAlpha(accent(), 0.5F * focus));
        MenuKit.leftCentered(matrix, MenuStyle.font(10), MenuStyle.fit(value, sw - 32, 10), sx + 9, center,
                ColorUtil.overCol(NAV_MUTED, TEXT, focus));
        icon.draw(matrix, sx + sw - 12, center, NAV_MUTED);
    }

    private void drawColor(MatrixStack matrix, ColorSetting color, float sx, float sy, float sw) {
        drawSearchLabel(matrix, displayName(color), sw - 27, 9, sx, sy + 4.5F, TEXT);
        MenuControls.color(matrix, sx + sw - 18, sy + 1.5F, color.getColor(),
                clickBounce(profileColorClicks.getOrDefault(color, 0L), System.nanoTime()));
    }

    private void drawMultiColor(MatrixStack matrix, MultiColorSetting multiColor, float sx, float sy, float sw,
                                float visibleTop, float visibleBottom) {
        float cy = sy;
        for (ColorSetting color : multiColor.getAllColors()) {
            if (!settingVisible(color)) {
                continue;
            }
            if (cy + 21 > visibleTop && cy < visibleBottom) {
                float top = Math.max(cy, visibleTop);
                settingBounds.put(color, new Bounds(sx, cy, sw, 21));
                visibleSettingBounds.put(color, new Bounds(sx, top, sw, Math.min(cy + 21, visibleBottom) - top));
                drawColor(matrix, color, sx, cy, sw);
            }
            cy += 21.0F;
        }
    }

    private void drawGroup(DrawContext context, MatrixStack matrix, GroupSetting group, float sx, float sy, float sw,
                           int mouseX, int mouseY, float visibleTop, float visibleBottom) {
        MenuKit.leftCentered(matrix, MenuStyle.font(12), MenuStyle.fit(displayName(group), sw - 27, 12), sx, sy + 12.5F, TEXT);
        if (group.isCheckbox()) {
            drawSettingToggle(matrix, group, group.isValue(), sx + sw - 20, sy + 5.5F);
        }
        float top = Math.max(visibleTop, sy + 25);
        float bottom = Math.min(visibleBottom, sy + settingHeight(group, sw));
        if (bottom <= top) return;
        var clip = Main.getInstance().getScissorManager();
        clip.push(matrix.peek().getPositionMatrix(), sx, top, sw, bottom - top);
        try {
            drawSettingList(context, matrix, group.getSubSettings(), sx + 6, sy + 25, sw - 6, mouseX, mouseY, top, bottom);
        } finally {
            clip.pop();
        }
    }

    private void drawSimpleRow(MatrixStack matrix, String name, String value, float sx, float sy, float sw, boolean active) {
        value = MenuStyle.fit(value, sw * 0.52F, 9);
        float valueWidth = value.isEmpty() ? 0.0F : MenuStyle.font(9).getStringWidth(value) + 12.0F;
        float labelWidth = value.isEmpty() ? sw : Math.max(0.0F, sw - valueWidth - 4.0F);
        drawSearchLabel(matrix, name, labelWidth, 9, sx, sy + 4.5F, TEXT);
        if (!value.isEmpty()) {
            float w = valueWidth;
            rectangle.render(ShapeProperties.create(matrix, sx + sw - w, sy + 3.0F, w, 15.0F)
                    .round(5.0F).quality(16).color(active ? ColorUtil.multAlpha(accent(), 0.35F) : MenuStyle.cardHover()).build());
            drawImmediateOutline(matrix, sx + sw - w, sy + 3.0F, w, 15.0F, 5.0F,
                    active ? ColorUtil.multAlpha(accent(), 0.70F)
                            : ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.55F));
            MenuStyle.font(9).drawCenteredString(matrix, value, sx + sw - w / 2.0F, sy + 4.5F, TEXT);
        }
    }

    private void drawActionRow(MatrixStack matrix, Setting setting, String name, String value, float sx, float sy, float sw,
                               int mouseX, int mouseY) {
        float valueWidth = MenuStyle.font(9).getStringWidth(value) + 12.0F;
        float x = sx + sw - valueWidth;
        float y = sy + 3.0F;
        boolean hovered = new Bounds(x, y, valueWidth, 15.0F).hover(mouseX, mouseY);
        float state = (float) MathUtil.interpolateSmooth(MenuStyle.BUTTON_HOVER_SMOOTH,
                actionHover.getOrDefault(setting, 0.0F), hovered ? 1.0F : 0.0F);
        actionHover.put(setting, state);

        drawSearchLabel(matrix, name, Math.max(0, sw - valueWidth - 4), 9, sx, sy + 4.5F, TEXT);

        int fill = ColorUtil.overCol(MenuStyle.cardHover(), ColorUtil.multAlpha(accent(), 0.32F), state);
        int outline = ColorUtil.overCol(
                ColorUtil.multAlpha(Hud.getInstance().themeOutlineColor(), 0.55F),
                ColorUtil.multAlpha(accent(), 0.70F), state);
        drawImmediateRect(matrix, x, y, valueWidth, 15.0F, 5.0F, 0.2F, fill);
        drawImmediateOutline(matrix, x, y, valueWidth, 15.0F, 5.0F, outline);
        MenuStyle.font(9).drawCenteredString(matrix, value, x + valueWidth / 2.0F, sy + 4.5F, TEXT);
    }

    private String buttonName(ButtonSetting setting) {
        String name = setting.getButtonName();
        if (name == null || name.isBlank()) {
            return MenuDescriptionLocalizer.isRussian() ? "Запуск" : "Run";
        }
        return optionName(name);
    }

    private void drawImmediateRect(MatrixStack matrix, float x, float y, float w, float h,
                                   float round, float softness, int color) {
        MenuStyle.fill(matrix, x, y, w, h, round, color);
    }

    private void drawImmediateOutline(MatrixStack matrix, float x, float y, float w, float h,
                                      float round, int color) {
        MenuStyle.outline(matrix, x, y, w, h, round, 0.65F, color);
    }

    private void drawImmediateOutline(MatrixStack matrix, float x, float y, float w, float h,
                                      float round, float thickness, int color) {
        MenuStyle.outline(matrix, x, y, w, h, round, thickness, color);
    }
    private void drawSettingToggle(MatrixStack matrix, Setting setting, boolean enabled, float x, float y) {
        MenuControls.toggle(matrix, x, y, 20, 14, MenuStyle.toggleProgress(profileToggleAnimation, setting, enabled));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        moduleToggledOnClick = false;
        if (captureBindingMouse(button)) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && logoButton != null && logoButton.hover(mouseX, mouseY)) {
            logoClickNanos = System.nanoTime();
            return true;
        }
        if (profileOpen && profileSettingsPanel != null && profileSettingsPanel.hover(mouseX, mouseY)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && mouseY < profileSettingsPanel.y + 90) {
                draggingProfilePanel = true;
                profileDragX = (float) mouseX - profileSettingsPanel.x;
                profileDragY = (float) mouseY - profileSettingsPanel.y;
                profileScrollTarget = profileScroll;
            } else {
                profileScrollTarget = profileScroll;
                clickProfileSetting(mouseX, mouseY, button);
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && profileSettingsButton != null
                && profileSettingsButton.hover(mouseX, mouseY)) {
            updateProfileOpenAnimation();
            profileOpen = !profileOpen;
            profileOpenAnimationStart = profileOpenAnimation;
            profileOpenAnimationTarget = profileOpen ? 1.0F : 0.0F;
            profileOpenAnimationStartNanos = System.nanoTime();
            draggingProfilePanel = false;
            profileSettingsContent = null;
            profileControlBounds.clear();
            if (profileOpen) {
                profileScroll = 0.0F;
                profileScrollTarget = 0.0F;
                profileScrollTime = 0L;
                draggingValue = null;
                editingText = null;
                bindingModule = null;
                bindingSetting = null;
            }
            return true;
        }
        if (profileOpen) {
            updateProfileOpenAnimation();
            profileOpen = false;
            profileOpenAnimationStart = profileOpenAnimation;
            profileOpenAnimationTarget = 0.0F;
            profileOpenAnimationStartNanos = System.nanoTime();
            draggingProfilePanel = false;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && bindingModule == null && bindingSetting == null) {
            for (Map.Entry<ModuleCategory, Bounds> entry : navigation.entrySet()) {
                if (navigationViewport.hover(mouseX, mouseY) && entry.getValue().hover(mouseX, mouseY)) {
                    playerPreviewModule = null;
                    MenuScreen.INSTANCE.setCategory(entry.getKey());
                    section = "";
                    inlineChoices = null;
                    moduleHoverStart.clear();
                    themeEditorOpen = false;
                    return true;
                }
            }
            for (Map.Entry<String, Bounds> entry : extraNavigation.entrySet()) {
                if (navigationViewport.hover(mouseX, mouseY) && entry.getValue().hover(mouseX, mouseY)) {
                    openSection(entry.getKey());
                    return true;
                }
            }
            for (Map.Entry<Module, Bounds> entry : favoriteBounds.entrySet()) {
                if (coveredByRaisedModule(entry.getKey(), mouseX, mouseY)) continue;
                if (entry.getValue().hover(mouseX, mouseY)) {
                    if (!favorites.add(entry.getKey())) favorites.remove(entry.getKey());
                    raisedFavoriteModule = entry.getKey();
                    starColorStarts.put(entry.getKey(), starColors.getOrDefault(entry.getKey(), favorites.contains(entry.getKey()) ? 0.0F : 1.0F));
                    starClicks.put(entry.getKey(), System.nanoTime());
                    return true;
                }
            }
        }
        if ("Configs".equals(section) && configs.mouseClicked(mouseX, mouseY, button)) return true;
        if ("Friends".equals(section) && siteFriends.mouseClicked(mouseX, mouseY, button)) return true;
        if ("Bots".equals(section) && bots.mouseClicked(mouseX, mouseY, button)) return true;
        if ("Recording".equals(section) && recording.mouseClicked(mouseX, mouseY, button)) return true;
        if ("Scripts".equals(section) && scriptsPanel.mouseClicked(mouseX, mouseY, button)) return true;
        if (!"Scripts".equals(section)) ScriptsPanel.blurAll();
        if ("Casino".equals(section) && casino.mouseClicked(mouseX, mouseY, button)) return true;
        if ("AutoBuy".equals(section) && embeddedAutoBuyBounds != null
                && embeddedAutoBuyBounds.hover(mouseX, mouseY) && autoBuyPage != null) {
            autoBuyPage.mouseClickedEmbedded(mouseX, mouseY, button);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if ("Themes".equals(section)) {
                for (ThemeBounds theme : themeBounds) {
                    if (!theme.bounds.hover(mouseX, mouseY)) continue;
                    clickedTheme = theme.name;
                    themeClickTime = System.currentTimeMillis();
                    Hud.getInstance().themeSetting.setSelected(theme.name);

                    return true;
                }
            }
            if (themeEditorOpen && themeCloseBounds != null && themeCloseBounds.hover(mouseX, mouseY)) {
                section = "";
                themeEditorOpen = false;
                return true;
            }
            if (themeEditorOpen && themePlusBounds != null && themePlusBounds.hover(mouseX, mouseY)) {
                Hud.getInstance().themeSetting.setSelected("Custom");


                return true;
            }
            if (themeEditorOpen) {
                for (Map.Entry<Integer, Bounds> entry : themeColorCountBounds.entrySet()) {
                    if (entry.getValue().hover(mouseX, mouseY)) {
                        Hud.getInstance().customThemeColorCount.setSelected(String.valueOf(entry.getKey()));
                        Hud.getInstance().themeSetting.setSelected("Custom");
                        return true;
                    }
                }
                for (ThemeBounds theme : themeBounds) {
                    if (!theme.bounds.hover(mouseX, mouseY)) continue;
                    clickedTheme = theme.name;
                    themeClickTime = System.currentTimeMillis();
                    Hud.getInstance().themeSetting.setSelected(theme.name);


                    return true;
                }
            }
        }
        boolean insidePanel = panels.values().stream().anyMatch(panel -> panel.hover(mouseX, mouseY))
                || themeEditorPanel != null && themeEditorPanel.hover(mouseX, mouseY)
                || themePageBounds != null && themePageBounds.hover(mouseX, mouseY)
                || cosmeticsPageBounds != null && cosmeticsPageBounds.hover(mouseX, mouseY)
                || "AutoBuy".equals(section) && autoBuyModuleBounds != null && autoBuyModuleBounds.hover(mouseX, mouseY);
        if (!insidePanel) {
            bindingSetting = null;
            bindingModule = null;
            return false;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            for (Map.Entry<Module, Bounds> entry : moduleTitleBounds.entrySet()) {
                if (coveredByRaisedModule(entry.getKey(), mouseX, mouseY)) continue;
                if (entry.getValue().hover(mouseX, mouseY)) {
                    toggle(entry.getKey());
                    bindingModule = null;
                    return true;
                }
            }
            if ("Cosmetics".equals(section) && cosmeticsPageBounds != null) {
                return clickCosmetics(mouseX, mouseY);
            }
        }
        List<Map.Entry<Setting, Bounds>> clickedSettings = visibleSettingBounds.entrySet().stream()
                .filter(entry -> !coveredByRaisedModule(null, mouseX, mouseY) && entry.getValue().hover(mouseX, mouseY))
                .sorted(Comparator.comparingDouble(entry -> entry.getValue().width * entry.getValue().height))
                .toList();
        for (Map.Entry<Setting, Bounds> entry : clickedSettings) {
            Setting setting = entry.getKey();
            if (clickSetting(setting, mouseX, mouseY, button)) {
                return true;
            }
        }

        for (Map.Entry<Module, Bounds> entry : visibleModuleBounds.entrySet()) {
            if (coveredByRaisedModule(entry.getKey(), mouseX, mouseY)) continue;
            if (!entry.getValue().hover(mouseX, mouseY)) {
                continue;
            }
            if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                beginBinding(entry.getKey());
                return true;
            }
            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                toggle(entry.getKey());
                bindingModule = null;
                return true;
            }
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                Bounds card = moduleBounds.get(entry.getKey());
                if (bindingModule != entry.getKey() && card != null
                        && new Bounds(card.x + card.width - 43, card.y + 9, 28, 22).hover(mouseX, mouseY)) {
                    entry.getKey().switchState();
                    moduleToggledOnClick = true;
                } else {
                    Bounds key = moduleBindBounds.get(entry.getKey());
                    if (key != null && key.hover(mouseX, mouseY)) beginBinding(entry.getKey());
                }
                return true;
            }
        }
        bindingSetting = null;
        return false;
    }

    private boolean clickCosmetics(double mouseX, double mouseY) {
        if (cosmeticEditorBounds != null && cosmeticEditorBounds.hover(mouseX, mouseY)) {
            MinecraftClient.getInstance().setScreen(new ru.recoin.implement.screens.cosmetics.CosmeticEditorScreen());
            return true;
        }
        if (cosmeticFilterBounds != null && cosmeticFilterBounds.hover(mouseX, mouseY)) {
            cosmeticFilterOpen = !cosmeticFilterOpen;
            filterChangedAt = System.nanoTime();
            return true;
        }
        for (CosmeticTabBounds tab : cosmeticTabs) {
            if (!tab.bounds.hover(mouseX, mouseY)) continue;
            filterChangedAt = System.nanoTime();
            cosmeticTab = tab.name;
            cosmeticFilterOpen = false;
            resetCosmeticScroll();
            return true;
        }
        Module module = cosmeticsModule();
        if (module == null) return false;
        if (cosmeticMasterBounds != null && cosmeticMasterBounds.hover(mouseX, mouseY)) {
            module.switchState();
            moduleToggledOnClick = true;
            return true;
        }
        for (CosmeticToggleBounds toggle : cosmeticToggles) {
            if (!toggle.bounds.hover(mouseX, mouseY)) continue;
            boolean masterWasOff = toggle.primary && !module.isState();
            if (toggle.setting instanceof GroupSetting group) {
                group.setValue(masterWasOff || !group.isValue());
            } else if (toggle.setting instanceof BooleanSetting bool) {
                bool.setValue(masterWasOff || !bool.isValue());
            }
            if (masterWasOff) {
                cosmeticPreview.setting.setSelected(cosmeticPreview.value);
                module.switchState();
                moduleToggledOnClick = true;
            } else if (toggle.primary && !Objects.equals(cosmeticPreview.setting.getSelected(), cosmeticPreview.value)) {
                cosmeticPreview.setting.setSelected(cosmeticPreview.value);
            }
            return true;
        }
        if (cosmeticPaneBounds == null || !cosmeticPaneBounds.hover(mouseX, mouseY)) return false;
        for (CosmeticItemBounds item : cosmeticItemBounds) {
            if (!item.bounds.hover(mouseX, mouseY)) continue;
            CosmeticEntry entry = item.entry;
            cosmeticPreview = entry;
            if (!CosmeticCollections.isLocked(entry.value)) entry.setting.setSelected(entry.value);
            return true;
        }
        return false;
    }

    private boolean coveredByRaisedModule(Module module, double mouseX, double mouseY) {
        if (raisedFavoriteModule == null || raisedFavoriteModule == module) return false;
        Bounds raised = visibleModuleBounds.get(raisedFavoriteModule);
        return raised != null && raised.hover(mouseX, mouseY);
    }

    private boolean clickSetting(Setting setting, double mouseX, double mouseY, int button) {
        Bounds b = settingBounds.get(setting);
        if (setting instanceof ValueSetting value) {
            Bounds track = sliderBounds.get(value);
            if (track == null) return false;
            if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                value.setValue(value.getDefaultValue());
                draggingValue = null;
                return true;
            }
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT
                    || !new Bounds(track.x - 4, track.y, track.width + 8, track.height).hover(mouseX, mouseY)) return false;
            if (value == Hud.getInstance().guiScaleSetting) scaleBeforeDrag = value.getValue();
            draggingValue = value;
            applyValueDrag(value, mouseX, track.x, track.width);
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (setting instanceof BooleanSetting bool) {
            bool.setValue(!bool.isValue());
            return true;
        }
        if (setting instanceof SelectSetting || setting instanceof MultiSelectSetting) {
            if (new Bounds(b.x, b.y + FIELD_TOP, b.width, FIELD_HEIGHT).hover(mouseX, mouseY)) {
                inlineChoices = inlineChoices == setting ? null : setting;
                return true;
            }
            for (ChipBounds chip : chipBounds.getOrDefault(setting, List.of())) {
                if (!chip.bounds.hover(mouseX, mouseY)) continue;
                if (setting instanceof SelectSetting select) {
                    select.setSelected(chip.value);
                    inlineChoices = null;
                } else if (setting instanceof MultiSelectSetting multi) {
                    if (multi.isSelected(chip.value)) multi.getSelected().remove(chip.value);
                    else multi.getSelected().add(chip.value);
                }
                return true;
            }
            return false;
        }
        if (setting instanceof BindSetting bind) {
            if (!new Bounds(b.x, b.y + FIELD_TOP, b.width, FIELD_HEIGHT).hover(mouseX, mouseY)) return false;
            if (mouseX >= b.x + b.width - 25) {
                bind.setKey(GLFW.GLFW_KEY_UNKNOWN);
                bindingSetting = null;
            } else {
                cancelBinding();
                editingText = null;
                search.blur();
                bindingSetting = bind;
            }
            return true;
        }
        if (setting instanceof ColorSetting color) {
            profileColorClicks.put(color, System.nanoTime());
            openColorWindow(color, b);
            return true;
        }
        if (setting instanceof GroupSetting group) {
            if (group.isCheckbox() && new Bounds(b.x, b.y, b.width, 25).hover(mouseX, mouseY)) {
                group.setValue(!group.isValue());
                return true;
            }
            return false;
        }
        if (setting instanceof TextSetting text) {
            if (!new Bounds(b.x, b.y + FIELD_TOP, b.width, FIELD_HEIGHT).hover(mouseX, mouseY)) return false;
            editingText = text;
            if (text.getText() == null) {
                text.setText("");
            }
            return true;
        }
        if (setting instanceof ButtonSetting buttonSetting) {
            String buttonName = buttonName(buttonSetting);
            float valueWidth = MenuStyle.font(9).getStringWidth(buttonName) + 12.0F;
            if (b == null || !new Bounds(b.x + b.width - valueWidth, b.y + 3.0F, valueWidth, 15.0F).hover(mouseX, mouseY)) {
                return false;
            }
            if (buttonSetting.getRunnable() != null) {
                buttonSetting.getRunnable().run();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingProfilePanel && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            float panelHeight = Math.min(382.0F, height - 32.0F);
            profileOffsetX = (float) mouseX - profileDragX - x - SIDEBAR_WIDTH - 6.0F;
            profileOffsetY = (float) mouseY - profileDragY - y - height + panelHeight + 8.0F;
            return true;
        }
        if ("AutoBuy".equals(section) && autoBuyPage != null
                && autoBuyPage.mouseDraggedEmbedded(mouseX, mouseY)) {
            return true;
        }
        if ("Scripts".equals(section) && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && scriptsPanel.mouseDragged(mouseX, mouseY)) {
            return true;
        }
        if (draggingValue != null) {
            Bounds track = sliderBounds.get(draggingValue);
            if (track != null) {
                applyValueDrag(draggingValue, mouseX, track.x, track.width);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingProfilePanel) {
            draggingProfilePanel = false;
            return true;
        }
        if ("AutoBuy".equals(section) && autoBuyPage != null
                && autoBuyPage.mouseReleasedEmbedded()) {
            return true;
        }
        if ("Scripts".equals(section)) scriptsPanel.mouseReleased();
        draggingValue = null;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (profileOpen && profileSettingsPanel != null && profileSettingsPanel.hover(mouseX, mouseY)) {
            if (!draggingProfilePanel && draggingValue == null && profileSettingsContent != null) {
                float maxScroll = Math.max(0.0F, profileContentHeight - profileSettingsContent.height);
                profileScrollTarget = MathHelper.clamp(profileScrollTarget + (float) amount * 22.0F, -maxScroll, 0.0F);
            }
            return true;
        }
        if (navigationViewport != null && navigationViewport.hover(mouseX, mouseY)) {
            navigationScrollTarget = MathHelper.clamp(navigationScrollTarget - (float) amount * NAV_ROW_HEIGHT, 0, navigationMaxScroll);
            return true;
        }
        if ("Configs".equals(section) && configs.mouseScrolled(mouseX, mouseY, amount)) return true;
        if ("Friends".equals(section) && siteFriends.mouseScrolled(mouseX, mouseY, amount)) return true;
        if ("Bots".equals(section) && bots.mouseScrolled(mouseX, mouseY, amount)) return true;
        if ("Scripts".equals(section) && scriptsPanel.mouseScrolled(mouseX, mouseY, amount)) return true;
        if ("AutoBuy".equals(section) && embeddedAutoBuyBounds != null
                && embeddedAutoBuyBounds.hover(mouseX, mouseY) && autoBuyPage != null) {
            return autoBuyPage.mouseScrolledEmbedded(mouseX, mouseY, amount);
        }
        if ("Cosmetics".equals(section) && cosmeticPaneBounds != null
                && cosmeticPaneBounds.hover(mouseX, mouseY)) {
            if (cosmeticFilterOpen) return true;
            cosmeticsScrollTarget = MathHelper.clamp(
                    cosmeticsScrollTarget + (float) amount * 26.0F, -cosmeticsMaxScroll, 0.0F);
            return true;
        }
        if ("Themes".equals(section) && themePageBounds != null && themePageBounds.hover(mouseX, mouseY)) {
            int count = Hud.getInstance().themeSetting.getList().size();
            int rows = (count + 2) / 3;
            float max = Math.max(0.0F, rows * 87.0F - themePageBounds.height + 8.0F);
            themePageScrollTarget = MathHelper.clamp(themePageScrollTarget + (float) amount * 18.0F, -max, 0.0F);
            return true;
        }
        if (themeEditorOpen && themeEditorList != null && themeEditorList.hover(mouseX, mouseY)) {
            float contentH = (Hud.getInstance().themeSetting.getList().size() - 1) * 14.0F;
            float max = Math.max(0.0F, contentH - themeEditorList.height);
            themeEditorScroll = MathHelper.clamp(
                    themeEditorScroll + (float) amount * 18.0F, -max, 0.0F);
            return true;
        }
        for (Map.Entry<ModuleCategory, Bounds> entry : panels.entrySet()) {
            if (entry.getValue().hover(mouseX, mouseY)) {
                ModuleCategory category = entry.getKey();
                float max = Math.max(0.0F, contentHeight(category) - entry.getValue().height);
                String key = scrollKey(category);
                scroll.put(key, MathHelper.clamp(scroll.getOrDefault(key, 0.0F) + (float) amount * 22.0F, -max, 0.0F));
                return true;
            }
        }
        return false;
    }

    private void beginBinding(Module module) {
        cancelBinding();
        editingText = null;
        inlineChoices = null;
        search.blur();
        bindingModule = module;
    }

    public void cancelBinding() {
        bindingModule = null;
        bindingSetting = null;
    }

    public boolean captureBindingMouse(int button) {
        if (bindingModule == null && bindingSetting == null) return false;
        if (button > GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            if (bindingModule != null) bindingModule.setKey(button);
            if (bindingSetting != null) bindingSetting.setKey(button);
            Main.getInstance().getFileController().requestSave();
        }
        cancelBinding();
        return true;
    }

    public boolean captureBindingKey(int keyCode) {
        if (bindingModule == null && bindingSetting == null) return false;
        if (keyCode == GLFW.GLFW_KEY_UNKNOWN) return true;
        Module module = bindingModule;
        BindSetting setting = bindingSetting;
        cancelBinding();
        editingText = null;
        search.blur();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) return true;
        int key = keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE
                ? GLFW.GLFW_KEY_UNKNOWN : keyCode;
        if (module != null) module.setKey(key);
        if (setting != null) setting.setKey(key);
        Main.getInstance().getFileController().requestSave();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (captureBindingKey(keyCode)) return true;
        if ("Configs".equals(section) && configs.keyPressed(keyCode, modifiers)) return true;
        if ("Friends".equals(section) && siteFriends.keyPressed(keyCode, modifiers)) return true;
        if ("Bots".equals(section) && bots.keyPressed(keyCode, modifiers)) return true;
        if ("Scripts".equals(section) && scriptsPanel.keyPressed(keyCode, modifiers)) return true;
        if (profileOpen && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            updateProfileOpenAnimation();
            profileOpen = false;
            profileOpenAnimationStart = profileOpenAnimation;
            profileOpenAnimationTarget = 0.0F;
            profileOpenAnimationStartNanos = System.nanoTime();
            draggingProfilePanel = false;
            return true;
        }
        if ("AutoBuy".equals(section) && autoBuyPage != null
                && autoBuyPage.keyPressedEmbedded(keyCode, modifiers)) {
            return true;
        }
        if (cosmeticFilterOpen && "Cosmetics".equals(section) && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            cosmeticFilterOpen = false;
            return true;
        }
        if (inlineChoices != null && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            inlineChoices = null;
            return true;
        }
        if (editingText != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                editingText = null;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                String value = Objects.requireNonNullElse(editingText.getText(), "");
                if (!value.isEmpty()) {
                    editingText.setText(value.substring(0, value.length() - 1));
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_DELETE) {
                editingText.setText("");
                return true;
            }
            return false;
        }
        return false;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if ("Configs".equals(section) && !SearchComponent.typing && configs.charTyped(chr)) return true;
        if ("Friends".equals(section) && !SearchComponent.typing && siteFriends.charTyped(chr)) return true;
        if ("Bots".equals(section) && !SearchComponent.typing && bots.charTyped(chr)) return true;
        if ("Scripts".equals(section) && !SearchComponent.typing && scriptsPanel.charTyped(chr)) return true;
        if ("AutoBuy".equals(section) && autoBuyPage != null
                && autoBuyPage.charTypedEmbedded(chr)) {
            return true;
        }
        if (editingText == null || Character.isISOControl(chr)) {
            return false;
        }
        String value = Objects.requireNonNullElse(editingText.getText(), "");
        int max = editingText.getMax() > 0 ? editingText.getMax() : Integer.MAX_VALUE;
        if (value.length() < max) {
            editingText.setText(value + chr);
        }
        return true;
    }

    private void applyValueDrag(ValueSetting value, double mouseX, float x, float w) {
        float percent = MathHelper.clamp(((float) mouseX - x) / Math.max(1.0F, w), 0.0F, 1.0F);
        float next = value.getMin() + (value.getMax() - value.getMin()) * percent;
        if (value.getStep() > 0.0F) {
            next = value.getMin() + Math.round((next - value.getMin()) / value.getStep()) * value.getStep();
        }
        if (value.isInteger()) {
            next = (int) next;
        }
        value.setValue(next);
    }

    private void openColorWindow(ColorSetting color, Bounds bounds) {
        AbstractWindow existing = null;
        for (AbstractWindow window : windowManager.getWindows()) {
            if (window instanceof ColorWindow) {
                existing = window;
                break;
            }
        }
        if (existing != null) {
            windowManager.delete(existing);
            if (((ColorWindow) existing).getSetting() == color) {
                return;
            }
        }
        float pickerX = bounds.x + bounds.width + 6.0F;
        float pickerY = bounds.y - 12.0F;
        if (pickerX + 150.0F > window.getScaledWidth()) {
            pickerX = bounds.x - 156.0F;
        }
        if (pickerY + 165.0F > window.getScaledHeight()) {
            pickerY = window.getScaledHeight() - 170.0F;
        }
        if (pickerY < 10.0F) {
            pickerY = 10.0F;
        }
        windowManager.add(new ColorWindow(color)
                .position(pickerX, pickerY)
                .size(150, 165)
                .draggable(true));
    }

    private float updateExpand(Module module, boolean open) {
        float target = open ? 1.0F : 0.0F;
        float current = expandAnimation.getOrDefault(module, 0.0F);
        float next = (float) MathUtil.interpolateSmooth(0.75D, current, target);
        if (Math.abs(next - target) < 0.0015F) {
            next = target;
        }
        if (next <= 0.0015F && !open) {
            expandAnimation.remove(module);
        } else {
            expandAnimation.put(module, next);
        }
        return next;
    }

    private float updateBindChip(Module module, boolean binding) {
        float target = binding ? 1.0F : 0.0F;
        float current = bindChipAnimation.getOrDefault(module, 0.0F);
        float next = (float) MathUtil.interpolateSmooth(1.1D, current, target);
        if (Math.abs(next - target) < 0.002F) {
            next = target;
        }
        if (next <= 0.0F && !binding) {
            bindChipAnimation.remove(module);
        } else {
            bindChipAnimation.put(module, next);
        }
        return next;
    }

    private float smoothStep(float edgeStart, float edgeEnd, float value) {
        float t = MathHelper.clamp((value - edgeStart) / (edgeEnd - edgeStart), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private float contentHeight(ModuleCategory category) {
        float[] columns = {0, 0};
        float settingsWidth = (panels.get(category).width - GAP) / 2.0F;
        List<Module> list = filtered(category);
        for (int i = 0; i < list.size(); i++) {
            Module module = list.get(i);
            float expand = expandAnimation.getOrDefault(module, 0.0F);
            columns[i % 2] += moduleHeight(module, settingsWidth, expand) + ROW_GAP;
        }
        return Math.max(0, Math.max(columns[0], columns[1]) - ROW_GAP);
    }

    private float moduleHeight(Module module, float width, float expand) {
        return ROW_H + (expand > 0.002F ? (settingsHeight(module, width) + SETTINGS_BOTTOM_PAD) * expand : 0);
    }

    private float settingsHeight(Module module, float width) {
        return settingListHeight(module.settings(), width - PAD * 2);
    }

    private float settingListHeight(List<Setting> source, float w) {
        float h = 0.0F;
        for (Setting setting : source) {
            if (settingVisible(setting)) {
                h += settingHeight(setting, w);
            }
        }
        return h;
    }

    private float settingHeight(Setting setting, float w) {
        if (setting instanceof ValueSetting || setting instanceof BooleanSetting) return 25.0F;
        if (setting instanceof BindSetting || setting instanceof TextSetting) return FIELD_ROW_H;
        if (setting instanceof SelectSetting select) {
            return FIELD_ROW_H + choiceProgress(setting) * select.getList().size() * CHOICE_ROW_H;
        }
        if (setting instanceof MultiSelectSetting multi) {
            return FIELD_ROW_H + choiceProgress(setting) * multi.getList().size() * CHOICE_ROW_H;
        }
        if (setting instanceof MultiColorSetting multiColor) {
            float h = 0.0F;
            for (ColorSetting color : multiColor.getAllColors()) {
                if (settingVisible(color)) {
                    h += 21.0F;
                }
            }
            return h;
        }
        if (setting instanceof GroupSetting group) {
            float progress = group.isCheckbox() ? MenuStyle.toggleProgress(profileToggleAnimation, group, group.isValue()) : 1;
            return progress <= 0 ? 25 : 25 + progress * settingListHeight(group.getSubSettings(), w - 6);
        }
        return 21.0F;
    }

    private void toggle(Module module) {
        inlineChoices = null;
        if (!expanded.remove(module) && hasSettings(module)) {
            expanded.add(module);
            playerPreviewModule = ru.recoin.implement.screens.menu.MenuPlayerPreview.supports(module) ? module : null;
        } else if (playerPreviewModule == module) {
            playerPreviewModule = null;
        }
    }

    private boolean hasSettings(Module module) {
        for (Setting setting : module.settings()) {
            if (settingVisible(setting)) {
                return true;
            }
        }
        return false;
    }

    private List<Module> filtered(ModuleCategory category) {
        String q = search.getText().trim().toLowerCase(Locale.ROOT);
        if (!q.isEmpty()) {
            var stream = modules.values().stream().flatMap(List::stream).distinct()
                    .filter(module -> !module.getName().equalsIgnoreCase("Cosmetics"));
            if ("Favorites".equals(section)) stream = stream.filter(favorites::contains);
            return stream.filter(module -> MenuSearch.matches(module.getVisibleName() + " " + module.getName(), q))
                    .sorted(Comparator.<Module, Boolean>comparing(module -> !favorites.contains(module))
                            .thenComparing(module -> module.getVisibleName().toLowerCase(Locale.ROOT)))
                    .toList();
        }
        List<Module> list = section.isEmpty() ? modules.getOrDefault(category, List.of()).stream()
                .filter(module -> !module.getName().equalsIgnoreCase("Cosmetics")).toList()
                : modules.values().stream().flatMap(List::stream).filter(module -> switch (section) {
                    case "AutoBuy" -> module.getName().toLowerCase(Locale.ROOT).contains("autobuy");
                    case "Cosmetics" -> module.getName().equalsIgnoreCase("Cosmetics");
                    case "Favorites" -> favorites.contains(module);
                    case "Scripts" -> module.getCategory() == ModuleCategory.SCRIPTS;
                    default -> false;
                }).toList();
        return list.stream().sorted(Comparator.comparing(module -> !favorites.contains(module)))
                .toList();
    }

    private String scrollKey(ModuleCategory category) {
        String base = section.isEmpty() ? "category:" + category.name() : "section:" + section;
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        return query.isEmpty() ? base : base + ":search:" + query;
    }

    private boolean settingVisible(Setting setting) {
        Hud hud = Hud.getInstance();
        if (hud != null && (setting == hud.guiScaleSetting || setting == hud.guiOpacitySetting
                || setting == hud.shadowStrengthSetting || setting == hud.guiAccentColorSetting
                || setting == hud.guiBackgroundColorSetting || setting == hud.interface3DSetting
                || setting == hud.languageSetting)) return false;
        if (setting.isInternal()) return false;
        return setting.isVisible();
    }

    private void drawSearchLabel(MatrixStack matrix, String text, float width, float size, float x, float y, int color) {
        MenuStyle.font(size).drawString(matrix, MenuStyle.fit(text, width, size), x, y, color);
    }

    public static String settingName(String name) {
        String additional = ModuleSettingLocalizer.label(name);
        if (additional != null) return additional;
        if (MenuDescriptionLocalizer.isRussian()) {
            String translated = CrystalSettingsLocalizer.settingName(name);
            if (translated != null) return translated;
        }
        if (!MenuDescriptionLocalizer.isRussian()) {
            return switch (name) {
            case "Сила блюра HUD" -> "HUD Blur Strength";
            case "Режим использования" -> "Action Mode";
            case "Действия в чат" -> "Actions in Chat";
            case "Анти спам" -> "Anti Spam";
            case "Разложить сет" -> "Apply Layout";
            case "Режим поиска территории" -> "Area Search Mode";
            case "Броня" -> "Armor";
            case "Авто /event delay" -> "Auto /event delay";
            case "Авто еда и инвиз" -> "Auto Food & Invis";
            case "Отчёты AutoSell" -> "AutoSell Reports";
            case "Отходить после лута" -> "Back Away After Loot";
            case "Базовая анархия" -> "Base Anarchy";
            case "Цвет полезных зелий" -> "Buff Potion Color";
            case "Калькулятор" -> "Calculator";
            case "Задержка" -> "Delay";
            case "Радиус данжа" -> "Dungeon Radius";
            case "Чары" -> "Enchants";
            case "Энд-анархия" -> "End Anarchy";
            case "Варп в Энде" -> "End Warp";
            case "Анархии для фарма" -> "Farm Anarchies";
            case "Обход Funtime" -> "FunTime Bypass";
            case "Бесконечный чат" -> "Infinite Chat";
            case "Предметы" -> "Items";
            case "Раскладка" -> "Layout";
            case "Редактор раскладок" -> "Layout Editor";
            case "Предметы для лута" -> "Loot Items";
            case "Приоритеты лута" -> "Loot Priorities";
            case "Булава" -> "Mace";
            case "Авто булава", "Авто Булава" -> "Auto Mace";
            case "Основная анархия" -> "Main Anarchy";
            case "Режим" -> "Mode";
            case "Без повреждений" -> "No Damage";
             case "Только в AFK" -> "Only in AFK";
             case "Only Through Partial Blocks" -> "Only Through Non-Full Blocks";
            case "Открыть меню зелий" -> "Open Potion Menu";
            case "Выполнять действия" -> "Perform Actions";
            case "Способ использования зелий" -> "Potion Throw Mode";
            case "Звук при покупке" -> "Purchase Sound";
            case "Рандомизировать удары" -> "Randomize Crits";
            case "Реагировать на недоступность" -> "React to Warning";
            case "Репортить обидчиков" -> "Report Killers";
            case "Отладка" -> "Debug";
            case "Анархия ресурсов" -> "Resource Anarchy";
            case "Учитывать баланс" -> "Respect Balance";
            case "Анархия продажи" -> "Sell Anarchy";
            case "Продажа по ср.цене" -> "Sell at Avg Price";
            case "Режим сервера" -> "Server Mode";
            case "Показывать шанс попадания" -> "Show Hit Chance";
            case "Источник" -> "Source";
            case "Скорость" -> "Speed";
            case "Зелья скорости (брать и пить)" -> "Speed Potions";
            case "Свапать анархии" -> "Swap Anarchies";
            case "Теги" -> "Tags";
            case "Брать скорость" -> "Take Speed";
            case "Анархия мусора" -> "Trash Anarchy";
            case "Использовать скорость" -> "Use Speed";
            case "Бегать рядом" -> "Walk Nearby";
                default -> name;
            };
        }
        return switch (name) {
            case "AI Debug Log" -> "AI лог дебага";
            case "AI Human Misses" -> "AI промахи";
            case "HUD Blur Color" -> "Цвет блюра HUD";
            case "ML Rotation" -> "ML ротация";
            case "Pitch" -> "Pitch";
            case "Yaw" -> "Yaw";
            case "Animation Mode" -> "\u0420\u0435\u0436\u0438\u043c \u0430\u043d\u0438\u043c\u0430\u0446\u0438\u0438";
            case "Bright" -> "\u042f\u0440\u043a\u043e\u0441\u0442\u044c";
            case "Auto Mace" -> "Авто Булава";
            case "Auto Disable" -> "Авто выкл.";
            case "AutoDebuff" -> "Авто дебафф";
            case "Auto Deposit" -> "Авто депозит";
            case "Auto Food And Invisibility" -> "Авто еда и невидимость";
            case "Auto Emeralds" -> "Авто изумруды";
            case "Auto Loot" -> "Авто лут";
            case "Weapons" -> "Оружие";
            case "Auto Experience" -> "Авто опыт";
            case "Auto Open" -> "Авто открытие";
            case "Auto Repair" -> "Авто починка";
            case "Auto Tp Accept" -> "Авто принятие ТП";
            case "Auto Clan Accept" -> "Авто принятие в клан";
            case "Auto Jump" -> "Авто прыжок";
            case "Auto Shulker" -> "Авто шалкер";
            case "Auto ReParse" -> "Авто-парсинг цен";
            case "Auto Fix Slowdown" -> "Авто-фикс зависания";
            case "Farm Anarchies" -> "Анархии для фарма";
            case "Anarchy" -> "Анархия";
            case "Base Anarchy" -> "Анархия базы";
            case "Animate" -> "Анимации";
            case "Color Animation" -> "Анимация цвета";
            case "Particle Color Animation" -> "Анимация цвета частиц";
            case "Balatro" -> "Балатро";
            case "No Level 3" -> "Без 3 уровня";
            case "No Inventory" -> "Без инвентаря";
            case "No Combined" -> "Без комбо";
            case "No Firework Chestplate" -> "Без фейерверка в нагруднике";
            case "No Thorns" -> "Без шипов";
            case "No Silk Touch" -> "Без шёлкового касания";
            case "Anti Fly" -> "Бинд анти флая";
            case "Gods Aura" -> "Бинд божьей ауры";
            case "Throw" -> "Бинд броска";
            case "Explosive Trap" -> "Бинд взрывной трапки";
            case "Explosive Thing" -> "Бинд взрывчатки";
            case "Disorientation" -> "Бинд дезориентации";
            case "Menu Bind" -> "Бинд меню";
            case "Default Trap" -> "Бинд обычной трапки";
            case "Fire Charge" -> "Бинд огненного шара";
            case "Plast" -> "Бинд пласта";
            case "Search Key" -> "Бинд поиска на AH";
            case "Experience Scroll" -> "Бинд свитка опыта";
            case "SnowBall" -> "Бинд снежка";
            case "Message Bind" -> "Бинд сообщения";
            case "Stun" -> "Бинд стана";
            case "Trap" -> "Бинд трапки";
            case "Toggle Lead" -> "Бинд упреждения";
            case "Clear Dust" -> "Бинд явной пыли";
            case "Hit Invisible" -> "Бить невидимок";
            case "Attack Invisible" -> "Бить невидимых";
            case "Blocks" -> "Блоки";
            case "Quick Start" -> "Быстрый старт";
            case "Watermark Centered" -> "Ватермарк по центру";
            case "Wind Charge" -> "Ветровой заряд";
            case "Target ESP" -> "Визуализация цели";
            case "Active Module" -> "Включенный модуль";
            case "Appearance" -> "Внешний вид";
            case "Time" -> "Время";
            case "Source Life Time" -> "Время жизни источника";
            case "Sky Time" -> "Время неба";
            case "Off Hand X" -> "Вторая рука X";
            case "Off Hand Y" -> "Вторая рука Y";
            case "Off Hand Z" -> "Вторая рука Z";
            case "Second item" -> "Второй предмет";
            case "Collector Items" -> "Выбранные предметы";
            case "Unload Gunpowder" -> "Выгружать порох";
            case "Disable On World" -> "Выкл. при смене мира";
            case "Disable on World Change" -> "Выключать при смене мира";
            case "Inactive Module" -> "Выключенный модуль";
            case "Height" -> "Высота";
            case "Mace Height" -> "Высота булавы";
            case "Aim Height" -> "Высота наведения";
            case "Fall Height" -> "Высота падения";
            case "Vertical Range" -> "Высота сканирования";
            case "Spawn Height" -> "Высота спавна";
            case "Geometrics" -> "Геометрия";
            case "Volume" -> "Громкость";
            case "Range" -> "Дальность";
            case "Find Range" -> "Дальность поиска";
            case "Move Head" -> "Двигать голову";
            case "Engine" -> "Движок";
            case "Dual Shader" -> "Двойной шейдер";
            case "Dynamic Cooldown" -> "Динамическая скорость";
            case "Dynamic" -> "Динамический";
            case "Dispersion" -> "Дисперсия";
            case "Distance" -> "Дистанция";
            case "TNT Distance" -> "Дистанция TNT";
            case "TNT Minecart" -> "Вагонетка с TNT";
            case "TNT Minecart Distance" -> "Дистанция вагонетки TNT";
            case "Attack Distance" -> "Дистанция атаки";
            case "Creeper Distance" -> "Дистанция крипера";
            case "Crystal Distance" -> "Дистанция кристалла";
            case "Link Distance" -> "Дистанция связей";
            case "Follow Range" -> "Дистанция следования";
            case "Target Pearl Trigger Distance" -> "Дистанция срабатывания";
            case "Fog Distance" -> "Дистанция тумана";
            case "Trail Length" -> "Длина следа";
            case "Duration" -> "Длительность";
            case "Swing Duration" -> "Длительность удара";
            case "Friend Add" -> "Добавить друга";
            case "Additional Distance" -> "Доп. дистанция";
            case "Extra Aim Distance" -> "Доп. дистанция наведения";
            case "Extra Delay" -> "Доп. задержка";
            case "Friends" -> "Друзья";
            case "Smoke" -> "Дым";
            case "Animals" -> "Животные";
            case "Delayed Box" -> "Задержанный бокс";
            case "Maximum Separation" -> "Максимальный отрыв";
            case "Show Box" -> "Показывать бокс";
            case "Delay" -> "Задержка";
            case "Delay (ms)" -> "Задержка (мс)";
            case "Potion Delay" -> "Задержка варки";
            case "Action Delay" -> "Задержка действий";
            case "Point Dwell" -> "Задержка на точке";
            case "Fill", "Filled" -> "Заливка";
            case "Detect Auction Slowdown" -> "Замер лагов аукциона";
            case "Freeze" -> "Заморозка";
            case "Wind Charge Under Self" -> "Заряд под себя";
            case "Replant" -> "Засаживать";
            case "Armor Enchants" -> "Зачарования брони";
            case "Sword Enchants" -> "Зачарования меча";
            case "Purchase Sound" -> "Звук покупки";
            case "Elytra Health" -> "Здоровье на элитрах";
            case "Potion To Brew" -> "Зелье для варки";
            case "Potions" -> "Зелья";
            case "Combiner Potions" -> "Зелья комбайнера";
            case "Potions Side" -> "Зелья сбоку";
            case "Speed Potions (take and drink)" -> "Зелья скорости (брать и пить)";
            case "Ignore" -> "Игнорировать";
            case "Ignore Hunger" -> "Игнорировать голод";
            case "Ignore Blindness" -> "Игнорировать слепоту";
            case "Ignore Naked" -> "Игнорировать голых";
            case "Ignore The Walls" -> "Игнорировать стены";
            case "Players" -> "Игроки";
            case "Name" -> "Имя";
            case "Custom Theme Name" -> "Имя темы";
            case "Smoke Intensity" -> "Интенсивность дыма";
            case "Glow Intensity" -> "Интенсивность свечения";
            case "Blend Intensity" -> "Интенсивность смешивания";
            case "Snow Intensity" -> "Интенсивность снега";
            case "Click Interval" -> "Интервал кликов";
            case "Look Away Interval" -> "Интервал отвода";
            case "ReParse Every (min)" -> "Интервал парсинга (мин)";
            case "Parser Discount (%)" -> "Скидка парсера (%)";
            case "Auto Point" -> "Информация об ивенте";
            case "Distortion" -> "Искажение";
            case "Use Bonemeal" -> "Использовать костную муку";
            case "Use Speed" -> "Использовать скорость";
            case "Use Chests" -> "Использовать сундуки";
            case "Use FireWork" -> "Использовать фейерверк";
            case "Sources" -> "Источники";
            case "Sword Relist Cooldown" -> "КД мечей на AH";
            case "Relist Cooldown" -> "КД перевыставления";
            case "Rescan Cooldown (sec)" -> "КД повторного скана (сек)";
            case "Confirm Cooldown (ms)" -> "КД подтверждения (мс)";
            case "Buy Cooldown (ms)" -> "КД покупки (мс)";
            case "Camera Clip" -> "Камера сквозь блоки";
            case "Custom Ratio" -> "Кастомное соотношение";
            case "Custom Sky Color" -> "Кастомный цвет неба";
            case "Quality" -> "Качество";
            case "Bind", "Key" -> "Клавиша";
            case "Item use key" -> "Клавиша использования";
            case "Button" -> "Кнопка мыши";
            case "Fold Items Button" -> "Кнопка сложить предметы";
            case "Oscillate X" -> "Колебания X";
            case "Oscillate Y" -> "Колебания Y";
            case "Count" -> "Количество";
            case "Source Amount" -> "Количество источника";
            case "Sell Quantity" -> "Количество продажи";
            case "Firefly Count" -> "Количество светлячков";
            case "Geometrics Count" -> "Количество фигур";
            case "Color Count" -> "Количество цветов";
            case "Regular Count" -> "Количество частиц";
            case "Bloom Particle Count" -> "Количество частиц";
            case "Sprint Control" -> "Контроль спринта";
            case "Inactive Outline" -> "Контур выключенного";
            case "Coordinates" -> "Координаты";
            case "Down" -> "Копать вниз";
            case "Correction", "Move correction" -> "Коррекция движения";
            case "Target Red On Hit" -> "Красный при ударе";
            case "Craft All" -> "Крафтить все";
            case "Crits Only Space" -> "Криты только с пробелом";
            case "Line Of Sight" -> "Линия видимости";
            case "Break Shield", "Shield Break" -> "Ломать щит";
            case "Max CPS" -> "Макс. CPS";
            case "Pitch Max" -> "Макс. Pitch";
            case "Max Distance" -> "Макс. дистанция";
            case "Max Delay" -> "Макс. задержка";
            case "Max Health" -> "Макс. здоровье";
            case "Wait Chest Up To (sec)" -> "Макс. ожидание сундука (сек)";
            case "Max Links" -> "Макс. связей";
            case "Pitch Speed Max" -> "Макс. скорость Pitch";
            case "Yaw Speed Max" -> "Макс. скорость Yaw";
            case "Max Damage" -> "Макс. урон";
            case "Max Price" -> "Макс. цена";
            case "Max Brightness" -> "Макс. яркость";
            case "Scale" -> "Масштаб";
            case "Collector Menu" -> "Меню сборщика";
            case "Swap Anarchies" -> "Менять анархии";
            case "Watermark Metrics" -> "Метрики ватермарка";
            case "Micro Movement" -> "Микро движения";
            case "Micro Movements" -> "Микродвижения";
            case "Min CPS" -> "Мин. CPS";
            case "Pitch Min" -> "Мин. Pitch";
            case "Min Delay" -> "Мин. задержка";
            case "Minimum Durability" -> "Мин. прочность";
            case "Pitch Speed Min" -> "Мин. скорость Pitch";
            case "Yaw Speed Min" -> "Мин. скорость Yaw";
            case "Min Brightness" -> "Мин. яркость";
            case "Minimalist HUD" -> "Минималистичный HUD";
            case "Mobs" -> "Мобы";
            case "Multi-Point", "Multipoint" -> "Мультипоинт";
            case "Direction" -> "Направление";
            case "Attack Setting", "Attack setting" -> "Настройки атаки";
            case "Player Settings" -> "Настройки игроков";
            case "World Setting" -> "Настройки мира";
            case "Chroma Saturation" -> "Насыщенность хромы";
            case "No Attack In Containers" -> "Не бить в контейнерах";
            case "No Attack When Eat" -> "Не бить во время еды";
            case "No Aim in Inventory" -> "Не наводиться в инвентаре";
            case "Don't Swap While Eating" -> "Не свапать во время еды";
            case "Inactive Slider" -> "Неактивный ползунок";
            case "Invisible", "Invisibles" -> "Невидимые";
            case "Invisible Armor" -> "Невидимые в броне";
            case "Opacity" -> "Непрозрачность";
            case "Outline" -> "Обводка";
            case "Bypass" -> "Обход";
            case "Web Vertical Speed" -> "Скорость вверх/вниз";
            case "Regular" -> "Обычные";
            case "Free Hotbar" -> "Освобождать хотбар";
            case "Main Hand X" -> "Основная рука X";
            case "Main Hand Y" -> "Основная рука Y";
            case "Main Hand Z" -> "Основная рука Z";
            case "Main Color" -> "Основной цвет";
            case "Main Shader" -> "Основной шейдер";
            case "Look Away" -> "Отводить прицел";
            case "Aim Reset" -> "Отводка прицела";
            case "UnPress Shield" -> "Отжимать щит";
            case "Disable Blur In" -> "Отключать блюр в";
            case "Disable in PvP" -> "Отключать в PvP";
            case "Disable Outline In" -> "Отключать обводку в";
            case "Disable Shadows In" -> "Отключать тени в";
            case "Disable Blur" -> "Отключить блюр";
            case "Disable Outline" -> "Отключить обводку";
            case "Disable Shadows" -> "Отключить тени";
            case "Cancel Packets" -> "Отменять пакеты";
            case "Indent" -> "Отступ";
            case "Attack Indent" -> "Отступ перезарядки";
            case "Retreat After Loot" -> "Отходить после лута";
            case "Passwords Folder" -> "Папка паролей";
            case "Effect Parameters" -> "Параметры эффекта";
            case "Password" -> "Пароль";
            case "First item" -> "Первый предмет";
            case "Toggle" -> "Переключение";
            case "Smoothness" -> "Плавность";
            case "Overlay Lerp" -> "Плавность наложения";
            case "Star Density" -> "Плотность звёзд";
            case "Rotate" -> "Поворачивать";
            case "Pick Up" -> "Подбирать лут";
            case "Confirmation" -> "Подтверждение";
            case "Show Distance" -> "Показывать дистанцию";
            case "Show Health" -> "Показывать здоровье";
            case "Show Name" -> "Показывать имя";
            case "Draw FOV", "Draw FOV radius" -> "Показывать поле зрения";
            case "Target Show On Hover" -> "Показывать при наведении";
            case "FOV" -> "Поле зрения";
            case "Rotation FOV" -> "Поле зрения ротации";
            case "Slider" -> "Ползунок";
            case "Stripes" -> "Полосы";
            case "Refill To" -> "Пополнять до";
            case "Loot Items" -> "Предметы для лута";
            case "Refraction" -> "Преломление";
            case "Zoom" -> "Приближение";
            case "Priority" -> "Приоритет";
            case "Loot Priority" -> "Приоритет лута";
            case "Block Check" -> "Проверка блоков";
            case "Ray Trace" -> "Проверка лучом";
            case "Fall Check" -> "Проверка падения";
            case "Wall Check" -> "Проверка стен";
            case "Advanced" -> "Продвинутые";
            case "Alpha" -> "Прозрачность";
            case "Misses" -> "Промахи";
            case "Durability" -> "Прочность";
            case "Target FunTime Durability" -> "Прочность FunTime";
            case "Target Enemy Cooldowns" -> "Кулдауны противника";
            case "Wind Charge Jump" -> "Прыжок с зарядом";
            case "EXP Bottle" -> "Пузырёк опыта";
            case "Radius" -> "Радиус";
            case "Villager Radius" -> "Радиус жителей";
            case "Search Radius" -> "Радиус поиска";
            case "Glow Radius" -> "Радиус свечения";
            case "Farm Radius", "Scan Radius" -> "Радиус сканирования";
            case "Spawn Radius" -> "Радиус спавна";
            case "Chunk Radius" -> "Радиус чанков";
            case "Noise" -> "Разброс";
            case "Noise Range" -> "Разброс задержки";
            case "Separate Watermark Elements" -> "Разделять ватермарк";
            case "Size" -> "Размер";
            case "Off Hand Size" -> "Размер второй руки";
            case "Main Hand Size" -> "Размер основной руки";
            case "Blur Size" -> "Размер размытия";
            case "Firefly Scale" -> "Размер светлячков";
            case "Geometrics Scale" -> "Размер фигур";
            case "Regular Scale" -> "Размер частиц";
            case "Background Blur" -> "Размытие фона";
            case "Pitch Random" -> "Рандомизация Pitch";
            case "Yaw Random" -> "Рандомизация Yaw";
            case "XZ Expand" -> "Расширение XZ";
            case "Y Expand" -> "Расширение Y";
            case "Theme Editor" -> "Редактор тем";
            case "Mode" -> "Режим";
            case "PvP Mode" -> "Режим PvP";
            case "Attack Mode" -> "Режим атаки";
            case "Dual Shader Mode" -> "Режим двойного шейдера";
            case "Multipoint Mode" -> "Режим мультипоинта";
            case "Item Mode" -> "Режим обхода";
            case "Count Mode" -> "Режим подсчёта";
            case "Work Mode" -> "Режим работы";
            case "Glow Mode" -> "Режим свечения";
            case "Blend Mode" -> "Режим смешивания";
            case "Stack Mode" -> "Режим стака";
            case "Point Mode" -> "Режим точек";
            case "Color Mode" -> "Режим цвета";
            case "Particle Color Mode" -> "Режим цвета частиц";
            case "Emerald Reserve" -> "Резерв изумрудов";
            case "Report Griefers" -> "Репортить гриферов";
            case "Camera Rotation" -> "Ротация камеры";
            case "Ores" -> "Руды";
            case "Sprint Reset" -> "Сброс спринта";
            case "Reset Points" -> "Сбросить точки";
            case "Elytra Swap" -> "Свап элитр";
            case "Firefly" -> "Светлячки";
            case "Glow" -> "Свечение";
            case "Free Look" -> "Свободный обзор";
            case "Custom Delay" -> "Своя задержка";
            case "Server" -> "Сервер";
            case "Network" -> "Сеть";
            case "Glow Power" -> "Сила свечения";
            case "Keep Sprint Strength" -> "Сила сохранения";
            case "Shader 1 Strength" -> "Сила шейдера 1";
            case "Shader 2 Strength" -> "Сила шейдера 2";
            case "HitBox Sync" -> "Синхр. хитбокса";
            case "Through Blocks" -> "Сквозь блоки";
            case "Through Walls" -> "Сквозь стены";
            case "Store Drop" -> "Складывать добычу";
            case "Wheelie Bind" -> "Бинд езды на заднем колесе";
            case "Bike Top Speed" -> "Максимальная скорость байка";
            case "Bike Acceleration" -> "Разгон байка";
            case "Bike Manual Gears" -> "Ручные передачи";
            case "Bike Gear Up" -> "Передача выше";
            case "Bike Gear Down" -> "Передача ниже";
            case "Bike Dashboard" -> "Приборная панель";
            case "Bike Particles" -> "Пыль и брызги";
            case "Bike Tire Tracks" -> "Следы шин";
            case "Bike Handlebar View" -> "Вид от руля";
            case "Bike Camera Shake" -> "Тряска камеры";
            case "Speed" -> "Скорость";
            case "Acceleration" -> "Ускорение";
            case "Speed 1" -> "Скорость 1";
            case "Speed 2" -> "Скорость 2";
            case "Attack Pitch Speed" -> "Скорость атаки Pitch";
            case "Attack Yaw Speed" -> "Скорость атаки Yaw";
            case "Balatro Speed" -> "Скорость балатро";
            case "Return Speed" -> "Скорость возврата";
            case "Gradient Speed" -> "Скорость градиента";
            case "Overlay Aim Speed" -> "Скорость доводки";
            case "Smoke Speed" -> "Скорость дыма";
            case "Source Speed" -> "Скорость источника";
            case "Oscillate Speed" -> "Скорость колебаний";
            case "Stripe Speed" -> "Скорость полос";
            case "Ghost Speed" -> "Скорость призраков";
            case "Point Switch Speed" -> "Скорость смены точек";
            case "Snow Speed" -> "Скорость снега";
            case "Chunk Rise Duration" -> "Время подъёма чанков";
            case "Chroma Speed" -> "Скорость хромы";
            case "Hide Anarchy" -> "Скрывать номер анархии";
            case "Hide Screen" -> "Скрывать экран";
            case "Stealth Mode (Warden)" -> "Скрытный режим (Варден)";
            case "Hide Hand Texture" -> "Скрыть текстуру руки";
            case "Pitch Follow" -> "Следование Pitch";
            case "Restore Word" -> "Слово восстановления";
            case "Slots" -> "Слоты";
            case "Pitch Offset" -> "Смещение Pitch";
            case "Yaw Offset" -> "Смещение Yaw";
            case "Side Point Offset" -> "Смещение боковых точек";
            case "Collect Loot After Death" -> "Собирать лут после смерти";
            case "Ratio" -> "Соотношение";
            case "Keep Enchanted Totems" -> "Сохранять зачарованные тотемы";
            case "Keep Sprint" -> "Сохранять спринт";
            case "Prediction" -> "Предикт";
            case "Spawn" -> "Спавн";
            case "Solid" -> "Сплошной";
            case "Lag Statistics In Chat" -> "Статистика задержек в чате";
            case "Glass" -> "Стекло";
            case "Style" -> "Стиль";
            case "Cube Type" -> "Стиль куба";
            case "Ghost Type" -> "Стиль призраков";
            case "Consumables Timer" -> "Таймер расходников";
            case "Attack Timing" -> "Тайминг удара";
            case "AutoMessage Text" -> "Текст авто-сообщения";
            case "Inactive Text" -> "Текст неактивного";
            case "Theme" -> "Тема";
            case "Ticks" -> "Тики";
            case "Type" -> "Тип";
            case "Swing Type" -> "Тип взмаха";
            case "Leave Type" -> "Тип выхода";
            case "Correction Type" -> "Тип коррекции";
            case "Stealer Type" -> "Тип лута";
            case "Aim Type" -> "Тип наведения";
            case "Rotation Type" -> "Тип ротации";
            case "Entity Type" -> "Тип сущностей";
            case "Crop Type" -> "Тип урожая";
            case "Target Type" -> "Тип целей";
            case "Particle Type" -> "Тип частиц";
            case "Bot Token" -> "Токен бота";
            case "Line Width" -> "Толщина обводки";
            case "X Only" -> "Только X";
            case "Only Yaw" -> "Только Yaw";
            case "Only PvP" -> "Только в PvP";
            case "Armored Only", "Only Armored" -> "Только в броне";
            case "Only Friends" -> "Только друзья";
            case "Enchanted Only" -> "Только зачарованные";
            case "Only Players", "Players Only" -> "Только игроки";
            case "Only Critical" -> "Только криты";
            case "Only Through Partial Blocks" -> "Только через неполные блоки";
            case "Only Ground" -> "Только на земле";
            case "Correct Movement" -> "Корректировать движение";
            case "Only Attack Aura" -> "Только с Attack Aura";
            case "Only Weapon", "Weapon Only" -> "Только с оружием";
            case "Route Point" -> "Точка маршрута";
            case "Trap+Plast" -> "Трапка + пласт";
            case "Notifications" -> "Уведомления";
            case "Look Away Angle" -> "Угол отвода";
            case "Hold" -> "Удержание";
            case "Enhance" -> "Улучшать зелья";
            case "Forward Lead" -> "Упреждение";
            case "Head Lead" -> "Упреждение по голове";
            case "Triggers" -> "Условия";
            case "Alpha Factor" -> "Фактор прозрачности";
            case "Physics" -> "Физика";
            case "Particle Physics" -> "Физика частиц";
            case "Count Filter" -> "Фильтр количества";
            case "Warden Home" -> "Хоум вардена";
            case "Storage" -> "Хранилище";
            case "Chroma" -> "Хрома";
            case "Chromatic Aberration" -> "Хроматическая аберрация";
            case "Client Color", "Color" -> "Цвет";
            case "Color 1" -> "Цвет 1";
            case "Color 2" -> "Цвет 2";
            case "Color 3" -> "Цвет 3";
            case "Color 4" -> "Цвет 4";
            case "Smoke Color" -> "Цвет дыма";
            case "Global Interface Color" -> "Цвет интерфейса";
            case "Sky Color" -> "Цвет неба";
            case "Outline Color" -> "Цвет обводки";
            case "Panel Color" -> "Цвет панелей";
            case "Stripe Color 1" -> "Цвет полосы 1";
            case "Stripe Color 2" -> "Цвет полосы 2";
            case "Glow Color" -> "Цвет свечения";
            case "Snow Color" -> "Цвет снега";
            case "Text Color" -> "Цвет текста";
            case "Colors" -> "Цвета";
            case "Gradient Colors" -> "Цвета градиента";
            case "Theme Blur Color" -> "Цветной блюр";
            case "Repaired Armor" -> "Целая броня";
            case "Targets" -> "Цели";
            case "Sword Price" -> "Цена мечей";
            case "Sell Price" -> "Цена продажи";
            case "What To Buy" -> "Что покупать";
            case "Chance" -> "Шанс";
            case "Miss Chance" -> "Шанс промаха";
            case "Shader 1" -> "Шейдер 1";
            case "Shader 2" -> "Шейдер 2";
            case "Fill Shader" -> "Шейдер заливки";
            case "Sky Shader" -> "Шейдер неба";
            case "Width" -> "Ширина";
            case "Stripe Width" -> "Ширина полос";
            case "Elements" -> "Элементы";
            case "Interface Elements" -> "Элементы интерфейса";
            case "Ender Pearl" -> "Эндер-жемчуг";
            case "Hand Effect" -> "Эффект руки";
            case "Background Effect" -> "Эффект фона";
            case "Language" -> "Язык";
            case "Totem Pop Sound" -> "Звук сноса тотема";
            case "Hit Sound" -> "Звук удара";
            case "Reset Totem Sound", "Clear Totem Sound" -> "Сбросить звук сноса тотема";
            case "Clear Hit Sound" -> "Сбросить звук удара";
            case "Clear Screen", "Clear Text" -> "Очистить экран";
            case "Bases File" -> "Файл с базами";
            case "Min Height" -> "Мин. высота";
            case "Max Height" -> "Макс. высота";
            case "Turn Distance" -> "Дистанция поворота";
            case "Brightness" -> "Яркость";
            case "Sky Brightness" -> "Яркость неба";
            case "Chroma Brightness" -> "Яркость хромы";
            default -> translateWords(name);
        };
    }

    public static String optionName(String value) {
        return optionName(null, value);
    }

    public static String optionName(String settingName, String value) {
        if ("Rotation Type".equals(settingName) && "AI".equals(value)) return "FunTime (AI)";
        if (MenuDescriptionLocalizer.isRussian()) {
            String translated = CrystalSettingsLocalizer.optionName(settingName, value);
            if (translated != null) return translated;
        }
        if ("Smooth".equals(value) && ("Rotation Type".equals(settingName)
                || "Engine".equals(settingName) || "Pitch Follow".equals(settingName))) return value;
        String additional = ModuleSettingLocalizer.option(value);
        if (additional != null) return additional;
        if (!MenuDescriptionLocalizer.isRussian()) {
            return switch (value) {
            case "Со всех контейнеров" -> "All Containers";
            case "Блум" -> "Bloom";
            case "Броня" -> "Armor";
            case "Стрелы" -> "Arrows";
            case "Пробитие 3" -> "Breach 3";
            case "Полезные зелья" -> "Buff Potions";
            case "Вредные зелья" -> "Debuff Potions";
            case "Обычный" -> "Default";
            case "Плотность 5" -> "Density 5";
            case "Дон зелья" -> "Don Potions";
            case "Яйца" -> "Eggs";
            case "Зачарованные золотые яблоки" -> "Enchanted Golden Apples";
            case "Заговор огня 2" -> "Fire Aspect 2";
            case "Огнестойкость" -> "Fire Resistance";
            case "С инвентаря" -> "From Inventory";
            case "Золотые яблоки" -> "Golden Apples";
            case "Легит" -> "Legit";
            case "Заряд Ветра" -> "Wind Charge";
            case "Высокий" -> "High";
            case "Прыжок" -> "Jump";
            case "Клавиша" -> "Keybind";
            case "Раскладка 1" -> "Layout 1";
            case "Раскладка 2" -> "Layout 2";
            case "Раскладка 3" -> "Layout 3";
            case "Низкий" -> "Low";
            case "Средний" -> "Medium";
            case "Починка" -> "Mending";
            case "Движение" -> "Move";
            case "Яд" -> "Poison";
            case "Защита 5" -> "Protection 5";
            case "Поворот" -> "Rotate";
            case "Закругленный" -> "Rounded";
            case "Русский" -> "Russian";
            case "Поиск снизу" -> "Search Bottom";
            case "Поиск сверху" -> "Search Top";
            case "Колесо выбора" -> "Selection Wheel";
            case "Острота 7" -> "Sharpness 7";
            case "Скорость" -> "Speed";
            case "Player Head" -> "Sphere";
            case "Сферы" -> "Spheres";
            case "Квадратный" -> "Square";
            case "Сила" -> "Strength";
            case "Вид 1" -> "Style 1";
            case "Вид 2" -> "Style 2";
            case "Вид 3" -> "Style 3";
            case "Взмах" -> "Swing";
            case "Талисманы" -> "Talismans";
            case "Шипы" -> "Thorns";
            case "Totem of Undying" -> "Totem/Talisman";
            case "Прочность 5" -> "Unbreaking 5";
            case "Ценные предметы" -> "Valuables";
            case "Оружие" -> "Weapons";
            case "Окисление" -> "Wind Burst";
                default -> value;
            };
        }
        if ("Smooth".equals(value)) {
            if ("Rotation Type".equals(settingName) || "Engine".equals(settingName) || "Pitch Follow".equals(settingName)) {
                return "Smooth";
            }
            return "Плавная";
        }
        return switch (value) {
            case "Select" -> "Выбрать";
            case "Clear" -> "Очистить";
            case "Reset" -> "Сбросить";
            case "Open" -> "Открыть";
            case "AI" -> "AI";
            case "BPS" -> "BPS";
            case "COORDS" -> "COORDS";
            case "English" -> "English";
            case "FPS" -> "FPS";
            case "FT Rod" -> "FT Rod";
            case "Focused" -> "Focused";
            case "Free" -> "Free";
            case "FunTime" -> "FunTime";
            case "FunTime Elytra" -> "FunTime Elytra";
            case "FunTime FOV" -> "FunTime FOV";
            case "Funtime Custom" -> "Funtime Custom";
            case "GUI" -> "GUI";
            case "Grim" -> "Grim";
            case "Grim Collision" -> "Grim Collision";
            case "Grim New" -> "Grim New";
            case "Grim Old" -> "Grim Old";
            case "Grim V2" -> "Grim V2";
            case "HUD" -> "HUD";
            case "HVH" -> "HVH";
            case "Holy" -> "Holy";
            case "HolyWorld" -> "HolyWorld";
            case "Jump Reset" -> "Jump Reset";
            case "Legit" -> "Легит";
            case "Matrix" -> "Matrix";
            case "Oracle" -> "Oracle";
            case "PING" -> "PING";
            case "Polar" -> "Polar";
            case "ReallyWorld" -> "ReallyWorld";
            case "Snap" -> "Snap";
            case "Spooky" -> "Spooky";
            case "SpookyTime", "Spookytime" -> "SpookyTime";
            case "Wind Charge" -> "Заряд Ветра";
            case "TIME" -> "TIME";
            case "TNT" -> "TNT";
            case "TPS" -> "TPS";
            case "Target" -> "Target";
            case "Vanilla" -> "Vanilla";
            case "Auto" -> "Авто";
            case "Auto Armor" -> "Авто броня";
            case "Auto Sell" -> "Авто продажа";
            case "Nether Wart" -> "Адский нарост";
            case "Diamond" -> "Алмаз";
            case "Aura" -> "Аура";
            case "Balatro" -> "Балатро";
            case "Unarmored" -> "Без брони";
            case "White" -> "Белая";
            case "ServerHelper Binds" -> "Бинды сервера";
            case "Name Tag" -> "Бирка";
            case "Turquoise" -> "Бирюзовая";
            case "Block" -> "Блок";
            case "Bloom" -> "Блум";
            case "Box", "Flat Box" -> "Бокс";
            case "Boss Bar" -> "Боссбар";
            case "Barrels" -> "Бочки";
            case "Armor" -> "Броня";
            case "Mace" -> "Булава";
            case "Fast" -> "Быстрый";
            case "Watermark" -> "Ватермарк";
            case "Water Bucket" -> "Ведро воды";
            case "Vertex" -> "Вертексы";
            case "Swipe" -> "Взмах";
            case "Vignette" -> "Виньетка";
            case "Virus" -> "Вирус";
            case "On" -> "Вкл.";
            case "Down" -> "Вниз";
            case "Water" -> "Вода";
            case "Wave" -> "Волна";
            case "Time" -> "Время";
            case "All" -> "Все";
            case "Always" -> "Всегда";
            case "Staff Join" -> "Вход стаффа";
            case "Off" -> "Выкл.";
            case "High" -> "Высокий";
            case "Gamma" -> "Гамма";
            case "Main Menu" -> "Главное меню";
            case "Deep Space" -> "Глубокий космос";
            case "Naked Player", "Naked Players" -> "Голые игроки";
            case "World Border" -> "Граница мира";
            case "Day" -> "День";
            case "Dynamic Cooldown" -> "Динамическая скорость";
            case "Dynamic" -> "Динамичный";
            case "Distance" -> "Дистанция";
            case "Dollar" -> "Доллар";
            case "Ancient Debris" -> "Древние обломки";
            case "Friends" -> "Друзья";
            case "Duo" -> "Дуо";
            case "Smoke" -> "Дым";
            case "Eat", "Food" -> "Еда";
            case "Iron" -> "Железо";
            case "Animal", "Animals" -> "Животные";
            case "Liquid" -> "Жидкий";
            case "Villager", "Villagers" -> "Жители";
            case "Sunset" -> "Закат";
            case "Faded" -> "Затухающий";
            case "Stardust" -> "Звёздная пыль";
            case "Starfield" -> "Звёздное поле";
            case "Stars" -> "Звёзды";
            case "Health" -> "Здоровье";
            case "Potions" -> "Зелья";
            case "Green" -> "Зелёная";
            case "Golden Carrot" -> "Золотая морковь";
            case "Gold" -> "Золото";
            case "Golden Apple" -> "Золотое яблоко";
            case "Gold Ingot" -> "Золотой слиток";
            case "Ignore The Walls" -> "Игнор стен";
            case "Player", "Players" -> "Игроки";
            case "Emerald" -> "Изумруд";
            case "Inventory" -> "Инвентарь";
            case "Invert" -> "Инвертированный";
            case "Use Item" -> "Используется предмет";
            case "Healing" -> "Исцеление";
            case "Break CoolDown" -> "КД ломания";
            case "Item Cooldown" -> "Использование предметов";
            case "Camouflage" -> "Камуфляж";
            case "Potatoes" -> "Картофель";
            case "Custom" -> "Кастом";
            case "Quartet" -> "Квартет";
            case "Quartz Block" -> "Кварцевый блок";
            case "Buttons" -> "Кнопки";
            case "Entity Collision" -> "Коллизия сущностей";
            case "Potion Combiner" -> "Комбайнер зелий";
            case "Potion Expire" -> "Конец зелья";
            case "Coron" -> "Корона";
            case "Red" -> "Красная";
            case "Red-Black" -> "Красно-чёрная";
            case "Creeper" -> "Крипер";
            case "Anchor" -> "Якорь";
            case "Crystal" -> "Кристалл";
            case "Crystals" -> "Кристаллы";
            case "Crits Only Space" -> "Криты с пробелом";
            case "Circle" -> "Круг";
            case "Cube" -> "Куб";
            case "Cooldowns" -> "Кулдауны";
            case "Cursor" -> "Курсор";
            case "Berry" -> "Кусты ягод";
            case "Left" -> "ЛКМ";
            case "Lapis", "Lapis Lazuli" -> "Лазурит";
            case "Ribbons" -> "Ленты";
            case "Break Shield" -> "Ломать щит";
            case "Media Player" -> "Медиа";
            case "Totem Counter" -> "Счётчик тотемов";
            case "Bot Views" -> "Экраны ботов";
            case "Blink" -> "Мерцание";
            case "Sword" -> "Меч";
            case "Swords" -> "Мечи";
            case "Minimum" -> "Минимум";
            case "Mob", "Mobs" -> "Мобы";
            case "Carrots" -> "Морковь";
            case "Player Aim" -> "Наводка игрока";
            case "Anvils" -> "Наковальни";
            case "Overlay" -> "Наложение";
            case "No Attack In Containers" -> "Не бить в контейнерах";
            case "No Attack When Eat" -> "Не бить во время еды";
            case "Invisibility" -> "Невидимость";
            case "NameTag" -> "Неймтег";
            case "Multiple" -> "Несколько";
            case "None" -> "Нет";
            case "Low Durability" -> "Низкая прочность";
            case "Low" -> "Низкий";
            case "New" -> "Новый";
            case "Night Vision" -> "Ночное зрение";
            case "Night" -> "Ночь";
            case "Block Update" -> "Обновление блоков";
            case "Updated" -> "Обновлённый";
            case "Default", "Normal" -> "Обычный";
            case "Block Overlay" -> "Оверлей блоков";
            case "Fire Resistance" -> "Огнестойкость";
            case "Fire" -> "Огонь";
            case "Single" -> "Одиночный";
            case "Orange" -> "Оранжевая";
            case "UnPress Shield" -> "Отжимать щит";
            case "Open Container" -> "Открыт контейнер";
            case "Right", "Right Click" -> "ПКМ";
            case "Fall" -> "Падение";
            case "Packet" -> "Пакетный";
            case "Cobweb" -> "Паутина";
            case "Module Switch" -> "Перекл. модулей";
            case "Feast" -> "Пир";
            case "Pyramid" -> "Пирамида";
            case "Plasma" -> "Плазма";
            case "Flame" -> "Пламя";
            case "Bad Effects" -> "Плохие эффекты";
            case "Bind" -> "По бинду";
            case "Weather" -> "Погода";
            case "Item Pick Up" -> "Подбор предмета";
            case "Private Search" -> "Поиск приватов";
            case "Noon" -> "Полдень";
            case "FOV" -> "Поле зрения";
            case "Sliders" -> "Ползунки";
            case "Midnight" -> "Полночь";
            case "Fly" -> "Полёт";
            case "Crops" -> "Посевы";
            case "Emerge" -> "Появление";
            case "Item", "Items" -> "Предметы";
            case "Hand Items" -> "Предметы в руках";
            case "Prefix" -> "Префикс";
            case "Ghosts" -> "Призраки";
            case "3D Lines" -> "3D Линии";
            case "Jump" -> "Прыжок";
            case "Experience Bottle" -> "Пузырёк опыта";
            case "Wheat" -> "Пшеница";
            case "Difference" -> "Разница";
            case "Dawn" -> "Рассвет";
            case "Regeneration" -> "Регенерация";
            case "Redstone" -> "Редстоун";
            case "Pink" -> "Розовая";
            case "Powder Snow" -> "Рыхлый снег";
            case "Sugar Cane" -> "Сахарный тростник";
            case "Firefly" -> "Светлячки";
            case "Glow" -> "Свечение";
            case "Glowing Players" -> "Свечение игроков";
            case "Beetroots" -> "Свёкла";
            case "Self" -> "Себя";
            case "Aurora" -> "Северное сияние";
            case "Saddle" -> "Седло";
            case "Hearts" -> "Сердечки";
            case "Wither Hearts" -> "Сердечки иссушения";
            case "Network" -> "Сеть";
            case "Strength" -> "Сила";
            case "Strength + Speed" -> "Сила + Скорость";
            case "Power" -> "Сильная";
            case "Strong Healing" -> "Сильное исцеление";
            case "Sync" -> "Синхрон";
            case "Blue" -> "Синяя";
            case "Scoreboard" -> "Скорборд";
            case "Speed" -> "Скорость";
            case "Trail" -> "След";
            case "Add" -> "Сложение";
            case "Mix" -> "Смешивание";
            case "Snowflake" -> "Снежинки";
            case "Solo" -> "Соло";
            case "Solid" -> "Сплошной";
            case "Medium" -> "Средний";
            case "Old" -> "Старый";
            case "Staff" -> "Стафф";
            case "Glass" -> "Стекло";
            case "Walls" -> "Стены";
            case "Arrows" -> "Стрелы";
            case "Chests" -> "Сундуки";
            case "Player Head" -> "Сфера";
            case "Sphere" -> "Сферы";
            case "Tab", "TabList" -> "Таб";
            case "Target Hud" -> "Таргет-худ";
            case "Current Rotation" -> "Текущая ротация";
            case "Theme" -> "Тема";
            case "Test" -> "Тест";
            case "Type 1" -> "Тип 1";
            case "Type 2" -> "Тип 2";
            case "Only Critical" -> "Только криты";
            case "Only Weapon" -> "Только оружие";
            case "Totem Pop" -> "Тотем";
            case "Totem of Undying" -> "Тотем/талисман";
            case "Exact" -> "Точное";
            case "Triple" -> "Тройной";
            case "Fog" -> "Туман";
            case "Nebula" -> "Туманность";
            case "Tonnel" -> "Туннель";
            case "Warden Darkness" -> "Тьма Вардена";
            case "Deep Blue" -> "Тёмно-синяя";
            case "Notifications" -> "Уведомления";
            case "Angle" -> "Угол";
            case "Coal" -> "Уголь";
            case "Multiply" -> "Умножение";
            case "Universal" -> "Универсальный";
            case "Firework", "Firework Rocket", "Fireworks" -> "Фейерверк";
            case "Purple" -> "Фиолетовая";
            case "Hub" -> "Хаб";
            case "Tail" -> "Хвост";
            case "Bread" -> "Хлеб";
            case "HotBar" -> "Хотбар";
            case "Hot Keys" -> "Хоткеи";
            case "Array List" -> "Активные модули";
            case "Chroma" -> "Хрома";
            case "Aura Target" -> "Цель киллауры";
            case "Particles" -> "Частицы";
            case "Block Breaking Particles" -> "Частицы ломания блоков";
            case "Sculk" -> "Скалк";
            case "Sculk Sensors" -> "Скалк-сенсоры";
            case "Sculk Particles" -> "Частицы скалка";
            case "Signs" -> "Таблички";
            case "Item Frames" -> "Рамки";
            case "Black Flash" -> "Чёрная вспышка";
            case "Black Hole" -> "Чёрная дыра";
            case "Shulkers" -> "Шалкеры";
            case "FunTime Mine" -> "Шахта FunTime";
            case "Sky Shader" -> "Шейдер неба";
            case "Shield" -> "Щит";
            case "Screen" -> "Экран";
            case "Elytra" -> "Элитры";
            case "Ender Pearl" -> "Эндер-жемчуг";
            case "Ender Chests" -> "Эндер-сундуки";
            case "Energy" -> "Энергия";
            default -> translateWords(value);
        };
    }

    public static String translateWords(String value) {
        if (value == null) return null;
        return TRANSLATION_CACHE.computeIfAbsent(value, DropdownMenuComponent::translateWordsUncached);
    }

    private static String translateWordsUncached(String value) {
        if (value == null || value.isBlank() || value.chars().anyMatch(ch -> ch >= 'А' && ch <= 'я')) return value;
        return translateKnownWords(value);
    }

    public static String translateMixedWords(String value) {
        if (value == null || value.isBlank()) return value;
        return MIXED_TRANSLATION_CACHE.computeIfAbsent(value, DropdownMenuComponent::translateKnownWords);
    }

    private static String translateKnownWords(String value) {
        String result = value;
        String[][] words = {
                {"Enabled", "Включено"}, {"Disable", "Отключить"}, {"Show", "Показывать"},
                {"Use", "Использовать"}, {"Only", "Только"}, {"When", "Когда"},
                {"Target", "Цель"}, {"Targets", "Цели"}, {"Player", "Игрок"},
            {"Players", "Игроки"}, {"Movement", "Движение"}, {"Rotation", "Ротация"},
                {"Bow", "Лук"}, {"Trident", "Трезубец"}, {"Weapons", "Оружие"},
                {"Camera", "Камера"}, {"Attack", "Атака"}, {"Distance", "Дистанция"},
                {"Range", "Дальность"}, {"Height", "Высота"}, {"Width", "Ширина"},
                {"Radius", "Радиус"}, {"Speed", "Скорость"}, {"Delay", "Задержка"},
                {"Duration", "Длительность"}, {"Chance", "Шанс"}, {"Color", "Цвет"},
                {"Mode", "Режим"}, {"Type", "Тип"}, {"Item", "Предмет"},
                {"Items", "Предметы"}, {"Hand", "Рука"}, {"Main", "Основная"},
                {"Off", "Вторая"}, {"Size", "Размер"}, {"Scale", "Масштаб"},
                {"Glow", "Свечение"}, {"Power", "Сила"}, {"Alpha", "Прозрачность"},
                {"Outline", "Обводка"}, {"Fill", "Заливка"}, {"Shader", "Шейдер"},
                {"Key", "Клавиша"}, {"Auto", "Авто"}, {"Custom", "Кастом"},
                {"Minimum", "Минимум"}, {"Maximum", "Максимум"}, {"Min", "Мин."},
                {"Max", "Макс."}, {"Smooth", "Плавная"}, {"Physics", "Физика"},
                {"World", "Мир"}, {"Render", "Отображение"}, {"Effects", "Эффекты"},
                {"Armor", "Броня"}, {"Health", "Здоровье"}, {"Damage", "Урон"},
                {"Check", "Проверка"}, {"Ignore", "Игнорировать"}, {"Through", "Через"},
                {"Walls", "Стены"}, {"Inventory", "Инвентарь"}, {"Background", "Фон"},
                {"Find", "Поиск"}, {"Lead", "Упреждение"}, {"Forward", "Вперёд"},
                {"Delayed", "Задержанный"}, {"Box", "Бокс"}, {"FOV", "Поле зрения"},
                {"Rocket", "Ракета"}, {"Firework", "Фейерверк"}, {"Pitch", "Наклон"},
                {"TNT", "Тротил"}, {"AI", "ИИ"}
        };
        String[][] extraWords = {
                {"Aim Reset", "\u041e\u0442\u0432\u043e\u0434\u043a\u0430"},
                {"Priority", "\u041f\u0440\u0438\u043e\u0440\u0438\u0442\u0435\u0442"},
                {"Mace", "\u0411\u0443\u043b\u0430\u0432\u0430"},
                {"Separate", "\u0420\u0430\u0437\u0434\u0435\u043b\u044f\u0442\u044c"},
                {"Watermark", "\u0412\u0430\u0442\u0435\u0440\u043c\u0430\u0440\u043a"},
                {"Language", "\u042f\u0437\u044b\u043a"},
                {"Line", "\u041b\u0438\u043d\u0438\u044f"},
                {"Threshold", "\u041f\u043e\u0440\u043e\u0433"},
                {"Triggers", "\u0423\u0441\u043b\u043e\u0432\u0438\u044f"},
                {"Trigger", "\u0423\u0441\u043b\u043e\u0432\u0438\u0435"},
                {"Keep", "\u0421\u043e\u0445\u0440\u0430\u043d\u044f\u0442\u044c"},
                {"Enchanted", "\u0417\u0430\u0447\u0430\u0440\u043e\u0432\u0430\u043d\u043d\u044b\u0435"},
                {"Totems", "\u0422\u043e\u0442\u0435\u043c\u044b"},
                {"Eating", "\u0435\u0434\u044b"},
                {"While", "\u0432\u043e \u0432\u0440\u0435\u043c\u044f"},
                {"Solid", "\u0421\u043f\u043b\u043e\u0448\u043d\u043e\u0439"},
                {"Select", "\u0412\u044b\u0431\u0440\u0430\u0442\u044c"},
                {"Selects", "\u0412\u044b\u0431\u0438\u0440\u0430\u0435\u0442"},
                {"Allows", "\u041f\u043e\u0437\u0432\u043e\u043b\u044f\u0435\u0442"},
                {"Enable", "\u0412\u043a\u043b\u044e\u0447\u0438\u0442\u044c"},
                {"Automatically", "\u0410\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0438"},
                {"Additional", "\u0414\u043e\u043f\u043e\u043b\u043d\u0438\u0442\u0435\u043b\u044c\u043d\u0430\u044f"},
                {"Scanner", "\u0421\u043a\u0430\u043d\u0435\u0440"},
                {"Ores", "\u0420\u0443\u0434\u044b"},
                {"Ore", "\u0420\u0443\u0434\u0430"},
                {"Container", "\u041a\u043e\u043d\u0442\u0435\u0439\u043d\u0435\u0440"},
                {"Containers", "\u041a\u043e\u043d\u0442\u0435\u0439\u043d\u0435\u0440\u044b"},
                {"Interaction", "\u0412\u0437\u0430\u0438\u043c\u043e\u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435"},
                {"Volume", "\u0413\u0440\u043e\u043c\u043a\u043e\u0441\u0442\u044c"},
                {"Sounds", "\u0417\u0432\u0443\u043a\u0438"},
                {"Sound", "\u0417\u0432\u0443\u043a"},
                {"Animation", "\u0410\u043d\u0438\u043c\u0430\u0446\u0438\u044f"},
                {"Animated", "\u0410\u043d\u0438\u043c\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u044b\u0439"},
                {"Appearance", "\u0412\u0438\u0434"},
                {"Behavior", "\u041f\u043e\u0432\u0435\u0434\u0435\u043d\u0438\u0435"},
                {"Amount", "\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e"},
                {"First", "\u041f\u0435\u0440\u0432\u044b\u0439"},
                {"Second", "\u0412\u0442\u043e\u0440\u043e\u0439"},
                {"Triple", "\u0422\u0440\u043e\u0439\u043d\u043e\u0439"},
                {"Sphere", "\u0421\u0444\u0435\u0440\u0430"},
                {"Count", "\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e"},
                {"Strength", "\u0421\u0438\u043b\u0430"},
                {"Intensity", "\u0418\u043d\u0442\u0435\u043d\u0441\u0438\u0432\u043d\u043e\u0441\u0442\u044c"},
                {"Brightness", "\u042f\u0440\u043a\u043e\u0441\u0442\u044c"},
                {"Shown", "\u041f\u043e\u043a\u0430\u0437\u044b\u0432\u0430\u0435\u043c\u044b\u0435"},
                {"Displayed", "\u041e\u0442\u043e\u0431\u0440\u0430\u0436\u0430\u0435\u043c\u044b\u0435"},
                {"Around", "\u0412\u043e\u043a\u0440\u0443\u0433"},
                {"Seconds", "\u0421\u0435\u043a\u0443\u043d\u0434\u044b"},
                {"Anarchy", "\u0410\u043d\u0430\u0440\u0445\u0438\u044f"},
                {"Command", "\u041a\u043e\u043c\u0430\u043d\u0434\u0430"},
                {"Fix", "\u0418\u0441\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435"},
                {"Slowdown", "\u0417\u0430\u043c\u0435\u0434\u043b\u0435\u043d\u0438\u0435"},
                {"Loot", "\u041b\u0443\u0442"},
                {"Repair", "\u041f\u043e\u0447\u0438\u043d\u043a\u0430"},
                {"Parse", "\u041f\u0430\u0440\u0441\u0438\u043d\u0433"},
                {"Point", "\u041c\u0435\u0442\u043a\u0430"},
                {"Shulker", "\u0428\u0430\u043b\u043a\u0435\u0440"},
                {"Crossbow", "\u0410\u0440\u0431\u0430\u043b\u0435\u0442"},
                {"Background", "\u0424\u043e\u043d"},
                {"Blend", "\u0421\u043c\u0435\u0448\u0438\u0432\u0430\u043d\u0438\u0435"},
                {"Saturation", "\u041d\u0430\u0441\u044b\u0449\u0435\u043d\u043d\u043e\u0441\u0442\u044c"},
                {"Chromatic", "\u0425\u0440\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0430\u044f"},
                {"Aberration", "\u0410\u0431\u0435\u0440\u0440\u0430\u0446\u0438\u044f"},
                {"Chunk", "\u0427\u0430\u043d\u043a"},
                {"Clear", "\u041e\u0447\u0438\u0441\u0442\u0438\u0442\u044c"},
                {"Cache", "\u041a\u044d\u0448"},
                {"Click", "\u041a\u043b\u0438\u043a"},
                {"Close", "\u0417\u0430\u043a\u0440\u044b\u0432\u0430\u0442\u044c"},
                {"Screen", "\u042d\u043a\u0440\u0430\u043d"},
                {"Correction", "\u041a\u043e\u0440\u0440\u0435\u043a\u0446\u0438\u044f"},
                {"Creeper", "\u041a\u0440\u0438\u043f\u0435\u0440"},
                {"Ratio", "\u0421\u043e\u043e\u0442\u043d\u043e\u0448\u0435\u043d\u0438\u0435"},
                {"Debug", "\u041e\u0442\u043b\u0430\u0434\u043e\u0447\u043d\u044b\u0435"},
                {"Detect", "\u041e\u043f\u0440\u0435\u0434\u0435\u043b\u044f\u0442\u044c"},
                {"Eating", "\u0415\u0434\u0430"},
                {"Elytra", "\u042d\u043b\u0438\u0442\u0440\u044b"},
                {"Entity", "\u0421\u0443\u0449\u043d\u043e\u0441\u0442\u044c"},
                {"Experience", "\u041e\u043f\u044b\u0442"},
                {"Extra", "\u0414\u043e\u043f."},
                {"Fall", "\u041f\u0430\u0434\u0435\u043d\u0438\u0435"},
                {"Firefly", "\u0421\u0432\u0435\u0442\u043b\u044f\u0447\u043a\u0438"},
                {"Forward", "\u0412\u043f\u0435\u0440\u0435\u0434"},
                {"Ghost", "\u041f\u0440\u0438\u0437\u0440\u0430\u043a"},
                {"Hunger", "\u0413\u043e\u043b\u043e\u0434"},
                {"Naked", "\u0411\u0435\u0437 \u0431\u0440\u043e\u043d\u0438"},
                {"Invisible", "\u041d\u0435\u0432\u0438\u0434\u0438\u043c\u044b\u0435"},
                {"Links", "\u0421\u0432\u044f\u0437\u0438"},
                {"Link", "\u0421\u0432\u044f\u0437\u044c"},
                {"Health", "\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435"},
                {"Micro", "\u041c\u0438\u043a\u0440\u043e"},
                {"Ground", "\u0417\u0435\u043c\u043b\u044f"},
                {"Idle", "\u0411\u0435\u0437\u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435"},
                {"Panel", "\u041f\u0430\u043d\u0435\u043b\u044c"},
                {"Plast", "\u041f\u043b\u0430\u0441\u0442"},
                {"Quick", "\u0411\u044b\u0441\u0442\u0440\u044b\u0439"},
                {"Start", "\u0421\u0442\u0430\u0440\u0442"},
                {"Randomize", "\u0421\u043b\u0443\u0447\u0430\u0439\u043d\u043e"},
                {"Refresh", "\u041e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435"},
                {"Regular", "\u041e\u0431\u044b\u0447\u043d\u044b\u0435"},
                {"Restore", "\u0412\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435"},
                {"Server", "\u0421\u0435\u0440\u0432\u0435\u0440"},
                {"Slot", "\u0421\u043b\u043e\u0442"},
                {"Slots", "\u0421\u043b\u043e\u0442\u044b"},
                {"Smoke", "\u0414\u044b\u043c"},
                {"Snap", "\u0420\u044b\u0432\u043e\u043a"},
                {"Snow", "\u0421\u043d\u0435\u0433"},
                {"Source", "\u0418\u0441\u0442\u043e\u0447\u043d\u0438\u043a"},
                {"Sources", "\u0418\u0441\u0442\u043e\u0447\u043d\u0438\u043a\u0438"},
                {"Spawn", "\u0421\u043f\u0430\u0432\u043d"},
                {"Sprint", "\u0421\u043f\u0440\u0438\u043d\u0442"},
                {"Stealer", "\u041b\u0443\u0442\u0435\u0440"},
                {"Stripe", "\u041f\u043e\u043b\u043e\u0441\u0430"},
                {"Throw", "\u0411\u0440\u043e\u0441\u043e\u043a"},
                {"Time", "\u0412\u0440\u0435\u043c\u044f"},
                {"Trap", "\u041b\u043e\u0432\u0443\u0448\u043a\u0430"},
                {"Work", "\u0420\u0430\u0431\u043e\u0442\u0430"},
                {"Zoom", "\u0417\u0443\u043c"},
                {"Fold", "\u0421\u043b\u043e\u0436\u0438\u0442\u044c"},
                {"Button", "\u041a\u043d\u043e\u043f\u043a\u0430"},
                {"Durability", "\u041f\u0440\u043e\u0447\u043d\u043e\u0441\u0442\u044c"},
                {"Indent", "\u041e\u0442\u0441\u0442\u0443\u043f"},
                {"Rotate", "\u0412\u0440\u0430\u0449\u0430\u0442\u044c"},
                {"Freeze", "\u0417\u0430\u043c\u043e\u0440\u043e\u0437\u043a\u0430"},
                {"Blocks", "\u0411\u043b\u043e\u043a\u0438"},
                {"Phrase", "\u0424\u0440\u0430\u0437\u0430"},
                {"Confirm", "\u041f\u043e\u0434\u0442\u0432\u0435\u0440\u0436\u0434\u0435\u043d\u0438\u0435"},
                {"Cooldown", "\u041a\u0443\u043b\u0434\u0430\u0443\u043d"},
                {"Buy", "\u041f\u043e\u043a\u0443\u043f\u043a\u0430"},
                {"Profit", "\u041f\u0440\u0438\u0431\u044b\u043b\u044c"},
                {"Value", "\u0426\u0435\u043d\u0430"},
                {"Settings", "\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0438"},
                {"Setting", "\u041d\u0430\u0441\u0442\u0440\u043e\u0439\u043a\u0430"},
                {"All", "\u0412\u0441\u0435"},
                {"Always", "\u0412\u0441\u0435\u0433\u0434\u0430"},
                {"Ancient", "\u0414\u0440\u0435\u0432\u043d\u0438\u0435"},
                {"Debris", "\u041e\u0431\u043b\u043e\u043c\u043a\u0438"},
                {"Animal", "\u0416\u0438\u0432\u043e\u0442\u043d\u043e\u0435"},
                {"Animals", "\u0416\u0438\u0432\u043e\u0442\u043d\u044b\u0435"},
                {"Anvils", "\u041d\u0430\u043a\u043e\u0432\u0430\u043b\u044c\u043d\u0438"},
                {"Arrows", "\u0421\u0442\u0440\u0435\u043b\u044b"},
                {"Bad", "\u0412\u0440\u0435\u0434\u043d\u044b\u0435"},
                {"Barrels", "\u0411\u043e\u0447\u043a\u0438"},
                {"Berry", "\u042f\u0433\u043e\u0434\u0430"},
                {"Black", "\u0427\u0451\u0440\u043d\u0430\u044f"},
                {"Hole", "\u0434\u044b\u0440\u0430"},
                {"Block", "\u0411\u043b\u043e\u043a"},
                {"Breaking", "\u0420\u0430\u0437\u0440\u0443\u0448\u0435\u043d\u0438\u0435"},
                {"Update", "\u041e\u0431\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435"},
                {"Boss", "\u0411\u043e\u0441\u0441"},
                {"Bar", "\u043f\u0430\u043d\u0435\u043b\u044c"},
                {"Bread", "\u0425\u043b\u0435\u0431"},
                {"Buttons", "\u041a\u043d\u043e\u043f\u043a\u0438"},
                {"ChestPlate", "\u041d\u0430\u0433\u0440\u0443\u0434\u043d\u0438\u043a"},
                {"Chests", "\u0421\u0443\u043d\u0434\u0443\u043a\u0438"},
                {"Coal", "\u0423\u0433\u043e\u043b\u044c"},
                {"Cobweb", "\u041f\u0430\u0443\u0442\u0438\u043d\u0430"},
                {"Copper", "\u041c\u0435\u0434\u044c"},
                {"Crystals", "\u041a\u0440\u0438\u0441\u0442\u0430\u043b\u043b\u044b"},
                {"Crystal", "\u041a\u0440\u0438\u0441\u0442\u0430\u043b\u043b"},
                {"Diamond", "\u0410\u043b\u043c\u0430\u0437"},
                {"Difference", "\u0420\u0430\u0437\u043d\u0438\u0446\u0430"},
                {"Donation", "\u0414\u043e\u043d\u0430\u0442\u043d\u044b\u0435"},
                {"Potions", "\u0417\u0435\u043b\u044c\u044f"},
                {"Easing", "\u0421\u0433\u043b\u0430\u0436\u0438\u0432\u0430\u043d\u0438\u0435"},
                {"Effects", "\u042d\u0444\u0444\u0435\u043a\u0442\u044b"},
                {"Eggs", "\u042f\u0439\u0446\u0430"},
                {"Emerald", "\u0418\u0437\u0443\u043c\u0440\u0443\u0434"},
                {"Ender", "\u042d\u043d\u0434\u0435\u0440"},
                {"Bottle", "\u041f\u0443\u0437\u044b\u0440\u0451\u043a"},
                {"Furnaces", "\u041f\u0435\u0447\u0438"},
                {"Glowing", "\u0421\u0432\u0435\u0442\u044f\u0449\u0438\u0435\u0441\u044f"},
                {"Gold", "\u0417\u043e\u043b\u043e\u0442\u043e"},
                {"Golden", "\u0417\u043e\u043b\u043e\u0442\u043e\u0435"},
                {"Apple", "\u042f\u0431\u043b\u043e\u043a\u043e"},
                {"Carrot", "\u041c\u043e\u0440\u043a\u043e\u0432\u044c"},
                {"Ingot", "\u0421\u043b\u0438\u0442\u043e\u043a"},
                {"Hand", "\u0420\u0443\u043a\u0430"},
                {"Hearts", "\u0421\u0435\u0440\u0434\u0446\u0430"},
                {"Items", "\u041f\u0440\u0435\u0434\u043c\u0435\u0442\u044b"},
                {"Jump", "\u041f\u0440\u044b\u0436\u043e\u043a"},
                {"Lapis", "\u041b\u0430\u0437\u0443\u0440\u0438\u0442"},
                {"Left", "\u0412\u043b\u0435\u0432\u043e"},
                {"Lightning", "\u041c\u043e\u043b\u043d\u0438\u044f"},
                {"Low", "\u041d\u0438\u0437\u043a\u0430\u044f"},
                {"Menu", "\u041c\u0435\u043d\u044e"},
                {"Mob", "\u041c\u043e\u0431"},
                {"Mobs", "\u041c\u043e\u0431\u044b"},
                {"Naked", "\u0411\u0435\u0437 \u0431\u0440\u043e\u043d\u0438"},
                {"Name", "\u0418\u043c\u044f"},
                {"Tag", "\u0422\u0435\u0433"},
                {"Nether", "\u041d\u0435\u0437\u0435\u0440"},
                {"Netherite", "\u041d\u0435\u0437\u0435\u0440\u0438\u0442"},
                {"Boots", "\u0411\u043e\u0442\u0438\u043d\u043a\u0438"},
                {"Helmet", "\u0428\u043b\u0435\u043c"},
                {"Leggings", "\u041f\u043e\u043d\u043e\u0436\u0438"},
                {"Scrap", "\u041b\u043e\u043c"},
                {"Sword", "\u041c\u0435\u0447"},
                {"Network", "\u0421\u0435\u0442\u044c"},
                {"Night", "\u041d\u043e\u0447\u044c"},
                {"Vision", "\u0417\u0440\u0435\u043d\u0438\u0435"},
                {"None", "\u041d\u0435\u0442"},
                {"Normal", "\u041e\u0431\u044b\u0447\u043d\u044b\u0439"},
                {"Overlay", "\u041e\u0432\u0435\u0440\u043b\u0435\u0439"},
                {"Powder", "\u0420\u044b\u0445\u043b\u044b\u0439"},
                {"Prefix", "\u041f\u0440\u0435\u0444\u0438\u043a\u0441"},
                {"Private", "\u041f\u0440\u0438\u0432\u0430\u0442\u043d\u044b\u0439"},
                {"Search", "\u041f\u043e\u0438\u0441\u043a"},
                {"Quartz", "\u041a\u0432\u0430\u0440\u0446"},
                {"Random", "\u0421\u043b\u0443\u0447\u0430\u0439\u043d\u044b\u0439"},
                {"Redstone", "\u0420\u0435\u0434\u0441\u0442\u043e\u0443\u043d"},
                {"Right", "\u0412\u043f\u0440\u0430\u0432\u043e"},
                {"Saddle", "\u0421\u0435\u0434\u043b\u043e"},
                {"Scoreboard", "\u0421\u043a\u043e\u0440\u0431\u043e\u0440\u0434"},
                {"Self", "\u0421\u0435\u0431\u044f"},
                {"Shield", "\u0429\u0438\u0442"},
                {"Shrink", "\u0421\u0436\u0430\u0442\u0438\u0435"},
                {"Shulkers", "\u0428\u0430\u043b\u043a\u0435\u0440\u044b"},
                {"Sparks", "\u0418\u0441\u043a\u0440\u044b"},
                {"Spheres", "\u0421\u0444\u0435\u0440\u044b"},
                {"Staff", "\u041c\u043e\u0434\u0435\u0440\u0430\u0446\u0438\u044f"},
                {"Swing", "\u0412\u0437\u043c\u0430\u0445"},
                {"Talismans", "\u0422\u0430\u043b\u0438\u0441\u043c\u0430\u043d\u044b"},
                {"Valuable", "\u0426\u0435\u043d\u043d\u044b\u0435"},
                {"Vertex", "\u0412\u0435\u0440\u0448\u0438\u043d\u044b"},
                {"Villager", "\u0416\u0438\u0442\u0435\u043b\u044c"},
                {"Villagers", "\u0416\u0438\u0442\u0435\u043b\u0438"},
                {"Walls", "\u0421\u0442\u0435\u043d\u044b"},
                {"Warden", "\u0412\u0430\u0440\u0434\u0435\u043d"},
                {"Darkness", "\u0422\u0435\u043c\u043d\u043e\u0442\u0430"},
                {"Water", "\u0412\u043e\u0434\u0430"},
                {"Bucket", "\u0412\u0435\u0434\u0440\u043e"},
                {"Weapons", "\u041e\u0440\u0443\u0436\u0438\u0435"},
                {"Weather", "\u041f\u043e\u0433\u043e\u0434\u0430"}
        };
        for (String[] pair : words) result = result.replaceAll("(?i)\\b" + Pattern.quote(pair[0]) + "\\b", pair[1]);
        for (String[] pair : extraWords) result = result.replaceAll("(?i)\\b" + Pattern.quote(pair[0]) + "\\b", pair[1]);
        return result;
    }

    private int accent() {
        return MenuStyle.accent();
    }

    private MenuIcon categoryIcon(ModuleCategory category) {
        return switch (category) {
            case COMBAT -> MenuIcon.COMBAT;
            case MOVEMENT -> MenuIcon.MOVEMENT;
            case PLAYER -> MenuIcon.PLAYER;
            case RENDER -> MenuIcon.VISUALS;
            case MISC -> MenuIcon.MISC;
            case SCRIPTS -> MenuIcon.SCRIPTS;
        };
    }

    private record Bounds(float x, float y, float width, float height) {
        boolean hover(double mouseX, double mouseY) {
            return MathUtil.isHovered(mouseX, mouseY, x, y, width, height);
        }
    }

    private static final class ModuleMotion {
        private float x;
        private float y;
        private float fromX;
        private float fromY;
        private float targetX;
        private float targetY;
        private long started;

        private ModuleMotion(float x, float y) {
            this.x = this.fromX = this.targetX = x;
            this.y = this.fromY = this.targetY = y;
        }

        private void moveTo(float nextX, float nextY, long now, boolean reorder) {
            update(now);
            if (reorder && (Math.abs(nextX - targetX) > 0.01F || Math.abs(nextY - targetY) > 0.01F)) {
                fromX = x;
                fromY = y;
                started = now;
            }
            targetX = nextX;
            targetY = nextY;
            if (started == 0L) {
                x = targetX;
                y = targetY;
            } else {
                update(now);
            }
        }

        private void update(long now) {
            if (started == 0L) return;
            float t = MathHelper.clamp((now - started) / 200_000_000.0F, 0, 1);
            float eased = t * t * (3 - 2 * t);
            x = MathHelper.lerp(eased, fromX, targetX);
            y = MathHelper.lerp(eased, fromY, targetY);
            if (t >= 1) started = 0L;
        }

        private boolean isMoving() {
            return started != 0L;
        }
    }

    private record ChipBounds(String value, Bounds bounds) {
    }

    private record ThemeBounds(String name, Bounds bounds) {
    }

    private record CosmeticEntry(GroupSetting group, SelectSetting setting, String value, int index) {
    }

    private record CosmeticItemBounds(CosmeticEntry entry, Bounds bounds) {
    }

    private record CosmeticToggleBounds(Setting setting, Bounds bounds, boolean primary) {
    }

    private record CosmeticTabBounds(String name, Bounds bounds) {
    }

}
