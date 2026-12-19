package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.features.draggables.ModuleArrayList;
import ru.recoin.implement.features.draggables.WardenFlyHud;
import ru.recoin.implement.features.draggables.AncientBotHud;
import ru.recoin.implement.screens.menu.MenuScreen;

import java.awt.*;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Hud extends Module {
    @NonFinal
    private static volatile Hud instance;

    public static Hud getInstance() {
        Hud hud = instance;
        if (hud == null) instance = hud = Instance.get(Hud.class);
        return hud;
    }

    @NonFinal
    private String cachedThemeName = "";
    @NonFinal
    private int cachedThemeColor = 0xFF6C9AFD;
    @NonFinal
    private int cachedGradientStart = 0xFF6C9AFD;
    @NonFinal
    private int cachedGradientEnd = 0xFF8C7FFF;
    @NonFinal
    private int targetThemeColor = 0xFF6C9AFD;
    @NonFinal
    private int targetGradientStart = 0xFF6C9AFD;
    @NonFinal
    private int targetGradientEnd = 0xFF8C7FFF;
    @NonFinal
    private long cachedThemeColorTime;
    @NonFinal
    private transient int appliedAccentColor = 0xFF6C9AFD;

    public MultiSelectSetting interfaceSettings = new MultiSelectSetting("Elements", "Customize the interface elements")
                .value("Watermark", "Banner", "Hot Keys", ModuleArrayList.NAME, "ServerHelper Binds", "Potions", "Staff", "Target Hud", "Armor", "Cooldowns", "Inventory", "Notifications", "Media Player", "Totem Counter", "Bot Views", WardenFlyHud.NAME,
                        AncientBotHud.NAME, "Coordinates", "Speed")
                .selected("Watermark", "Hot Keys", "Potions", "Staff", "Target Hud", "Armor", "Cooldowns", "Notifications", "Totem Counter", AncientBotHud.NAME);

    public SelectSetting arrayListCategory = new SelectSetting("Категория Array List", "Какие включённые модули показывать в Array List")
            .value("Все", "Combat", "Movement", "Player", "Misc", "Scripts")
            .visible(() -> interfaceSettings.isSelected(ModuleArrayList.NAME));

    public ValueSetting botViewCount = new ValueSetting("Экранов ботов", "Количество мини-экранов в HUD")
            .range(1, 8).step(1).setValue(4).visible(() -> interfaceSettings.isSelected("Bot Views"));
    public ValueSetting botViewFps = new ValueSetting("FPS экранов ботов", "Частота обновления каждого мини-экрана")
            .range(1, 10).step(1).setValue(5).visible(() -> interfaceSettings.isSelected("Bot Views"));

    public TextSetting bannerPromoCode = new TextSetting("Banner Promo Code", "Promo code displayed on the HUD banner")
            .setText("FAMELOV").setMax(24).visible(() -> interfaceSettings.isSelected("Banner"));
    public ValueSetting bannerDiscount = new ValueSetting("Banner Discount", "Banner discount percentage")
            .range(0, 100).setValue(10).visible(() -> interfaceSettings.isSelected("Banner"));

    public SelectSetting languageSetting = new SelectSetting("Language", "Client interface language")
            .value("Русский", "English").selected("Русский").visible(() -> false);

    public MultiSelectSetting notificationSettings = new MultiSelectSetting("Notifications", "Choose when the notification will appear")
            .value("Module Switch", "Staff Join", "Item Pick Up", "Item Cooldown", "Totem Pop", "Auto Armor", "Break Shield", "Potion Expire", "Low Durability")
            .selected("Module Switch", "Item Cooldown")
            .visible(() -> false);

    public BooleanSetting targetRedOnHit = new BooleanSetting("Target Red On Hit", "Target HUD hit tint").setValue(true).visible(() -> false);
    public BooleanSetting cooldownReadyChat = new BooleanSetting("Cooldown Ready Chat",
            "Сообщать в чат об окончании КД дезки, трапки, заряда ветра, хоруса и перки")
            .setValue(true).visible(() -> false);
    public BooleanSetting targetHitParticles = new BooleanSetting("Target Hit Particles", "Target HUD hit particles").setValue(true).visible(() -> false);
    public BooleanSetting targetShowOnHover = new BooleanSetting("Target Show On Hover", "Show Target HUD while looking at an entity").setValue(true).visible(() -> false);
    public BooleanSetting targetFunTimeDurability = new BooleanSetting("Target FunTime Durability", "Show FunTime armor durability bars").setValue(false).visible(() -> false);
    public BooleanSetting targetEnemyCooldowns = new BooleanSetting("Target Enemy Cooldowns", "Show enemy item cooldowns under Target HUD").setValue(true).visible(() -> false);
    public BooleanSetting targetWinLose = new BooleanSetting("Target Win Lose", "Сравнивать ваше HP с HP противника во время боя")
            .setValue(true).visible(() -> false);
    public BooleanSetting targetEating = new BooleanSetting("Target Eating", "Предмет, таймер и круг еды на голове цели")
            .setValue(true).visible(() -> false);
    public BooleanSetting mediaPlayerLyrics = new BooleanSetting("Media Player Lyrics", "Show synced lyrics under the media player")
            .setValue(false).visible(() -> false);
    public SelectSetting mediaPlayerLyricsDelay = new SelectSetting("Media Player Lyrics Delay", "Lyrics delay in milliseconds")
            .value("0", "300", "600", "1000", "1500").selected("0").visible(() -> false);
    public SelectSetting targetHealthStyle =new SelectSetting("Target Health Style", "Target HUD health indicator")
            .value("Ring", "Bar", "Thick Bar", "Circle").selected("Ring").visible(() -> false);
    public SelectSetting serverHelperBindsStyle = new SelectSetting("ServerHelper Binds Style", "ServerHelper binds view")
            .value("Combined", "Separate").selected("Separate").selected("Combined").visible(() -> false);
    public SelectSetting compactBindsStyle = new SelectSetting("Compact ServerHelper Binds Style", "ServerHelper binds in Compact HUD")
            .value("Combined", "Separate").selected("Combined").visible(() -> false);
    public BooleanSetting potionsSide = new BooleanSetting("Potions Side", "Render effects as separate side blocks").visible(() -> false);
    public SelectSetting armorDurabilityMode = new SelectSetting("Armor Durability", "Armor durability text")
            .value("Percent", "Units", "None").visible(() -> false);
    public SelectSetting armorHudStyle = new SelectSetting("Armor HUD View", "Select armor HUD view")
            .value("Вид 1", "Вид 2").selected("Вид 1").visible(() -> false);
    public SelectSetting armorHudOrientation = new SelectSetting("Armor HUD Orientation", "Horizontal or vertical armor slots")
            .value("Horizontal", "Vertical").selected("Horizontal").visible(() -> false);
    public BooleanSetting armorHudSeparateSlots = new BooleanSetting("Separate Armor Slots", "Add spacing between armor slots")
            .setValue(false).visible(() -> false);
    public BooleanSetting watermarkCentered = new BooleanSetting("Watermark Centered", "Place watermark at the top center").visible(() -> false);
    public BooleanSetting watermarkRecoinText = new BooleanSetting("Watermark Recoin Text", "Show Recoin title after watermark logo")
            .setValue(true).visible(() -> false);
    public BooleanSetting watermarkSantaHat = new BooleanSetting("Watermark Santa Hat", "Show Santa hat on the watermark")
            .setValue(true).visible(() -> false);
    public BooleanSetting watermarkSeparateElements = new BooleanSetting("Separate Watermark Elements",
            "Render watermark metrics as separate blocks").visible(() -> false);
    public MultiSelectSetting watermarkMetrics = new MultiSelectSetting("Watermark Metrics", "Visible watermark metrics")
            .value("BPS", "COORDS", "PING", "TIME", "TPS", "FPS")
            .selected("FPS", "PING", "TIME")
            .visible(() -> false);
    public MultiSelectSetting compactWatermarkParts = new MultiSelectSetting("Compact Watermark Parts",
            "Visible fields in the compact watermark")
            .value("Logo", "Name", "Server")
            .selected("Logo", "Name")
            .visible(() -> false);

    public BooleanSetting disableBlurSetting = new BooleanSetting("Disable Blur", "Disable interface blur");
    public MultiSelectSetting disableBlurTargets = new MultiSelectSetting("Disable Blur In", "Choose where blur is disabled")
            .value("HUD", "GUI")
            .selected("HUD", "GUI")
            .visible(() -> disableBlurSetting.isValue());
    public BooleanSetting disableShadowsSetting = new BooleanSetting("Disable Shadows", "Disable interface shadows");
    public MultiSelectSetting disableShadowsTargets = new MultiSelectSetting("Disable Shadows In", "Choose where shadows are disabled")
            .value("HUD", "GUI")
            .selected("HUD", "GUI")
            .visible(() -> disableShadowsSetting.isValue());

    public BooleanSetting disableOutlineSetting = new BooleanSetting("Disable Outline", "Disable interface outlines");
    public MultiSelectSetting disableOutlineTargets = new MultiSelectSetting("Disable Outline In", "Choose where outlines are disabled")
            .value("HUD", "GUI")
            .selected("HUD", "GUI")
            .visible(() -> disableOutlineSetting.isValue());

    public ValueSetting guiScaleSetting = new ValueSetting("GUI Scale", "Масштаб интерфейса")
            .range(0.6F, 1.4F).step(0.05F).setValue(1.0F).visible(() -> false);
    public ValueSetting guiOpacitySetting = new ValueSetting("Прозрачность GUI", "Прозрачность фона меню")
            .range(0.1F, 1.0F).step(0.05F).setValue(1.0F).visible(() -> false);
    public ValueSetting shadowStrengthSetting = new ValueSetting("Сила теней", "Сила отображения теней интерфейса")
            .range(0.0F, 1.0F).step(0.05F).setValue(0.0F).visible(() -> false);
    public SelectSetting blurQualitySetting = new SelectSetting("Качество блюра", "Качество размытия в HUD и GUI")
            .value("Низкое", "Среднее", "Высокое").selected("Среднее").visible(() -> false);
    public BooleanSetting interface3DSetting = new BooleanSetting("3D Interface","Отдаление и распад GUI на частицы при закрытии")
            .setValue(true).visible(() -> false);
    public BooleanSetting interfaceWorldSetting = new BooleanSetting("GUI в мире", "При закрытии меню остаётся панелью в мире и плавно исчезает")
            .setValue(true).visible(() -> false);
    public ValueSetting hudOpacitySetting = new ValueSetting("Прозрачность HUD", "Прозрачность фона элементов HUD")
            .range(0.1F, 1.0F).step(0.05F).setValue(1.0F);
    public ValueSetting hudBlurStrengthSetting = new ValueSetting("Сила блюра HUD", "Сила размытия фона элементов HUD")
            .range(0.1F, 2.0F).step(0.05F).setValue(1.0F);
    public ValueSetting hudRoundnessSetting = new ValueSetting("Закругленность худа",
            "Закругление углов HUD (назад — закругленнее, прямо — квадратнее)")
            .range(0.0F, 1.0F).step(0.05F).setValue(0.5F);
    public ColorSetting hudBlurColorSetting = new ColorSetting("HUD Blur Color", "Цвет блюра элементов HUD")
            .setColor(0xFF121212)
            .presets(0xFF121212, 0xFF000000, 0xFF111827, 0xFFFFFFFF, 0xFF6C9AFD, 0xFF8C7FFF,
                    0xFF45D5FF, 0xFF55E6B2, 0xFFFF6B9A);
    public SelectSetting hudStyleSetting = new SelectSetting("Стиль HUD", "Оформление элементов HUD")
            .value("Блюр", "Жидкое стекло")
            .selected("Блюр");
    public BooleanSetting hudShimmer = new BooleanSetting("Блики HUD", "Показывать бегущие блики на элементах HUD во время игры");
    public ColorSetting guiAccentColorSetting =new ColorSetting("GUI Accent Color", "Цвет иконок и элементов управления GUI")
            .setColor(0xFF6C9AFD)
            .presets(0xFF6C9AFD, 0xFF8C7FFF, 0xFF45D5FF, 0xFF55E6B2, 0xFFFF6B9A, 0xFFFFFFFF)
            .visible(() -> false);
    public ColorSetting guiBackgroundColorSetting = new ColorSetting("GUI Background Color", "Цвет тонирования блюра GUI")
            .setColor(0xFF000000)
            .presets(0xFF000000, 0xFF111827, 0xFF182538, 0xFF17252B, 0xFF251A2B,
                    0xFF2B2020, 0xFF292718, 0xFF18291F, 0xFF20242C)
            .visible(() -> false);

    public SelectSetting themeSetting = new SelectSetting("Theme", "Select client color theme")
            .value("Blue", "Deep Blue", "White", "Green", "Pink", "Purple", "Red", "Red-Black", "Orange", "Turquoise",
                    "Cyberpunk", "Neon Violet", "Midnight Rose", "Toxic Lime", "Blood Moon", "Ocean Wave", "Lavender Dream",
                    "Matrix", "Sunset", "Rainbow", "Gold", "Emerald", "Azure", "Arctic", "Amethyst", "Lime", "Cherry", "Rose")
            .selected("Blue")
            .visible(() -> false);

    public ButtonSetting openThemeEditor = new ButtonSetting("Theme Editor", "Open the theme editor column")
            .setButtonName("Открыть")
            .setRunnable(() -> { })
            .visible(() -> false);

    public SelectSetting customThemeColorCount = new SelectSetting("Color Count", "How many colors custom theme uses")
            .value("1", "2", "3", "4")
            .selected("2")
            .visible(() -> false);

    public ColorSetting customThemeColor1 = new ColorSetting("Color 1", "First custom theme color")
            .setColor(0xFF6C9AFD)
            .visible(() -> false);

    public ColorSetting customThemeColor2 = new ColorSetting("Color 2", "Second custom theme color")
            .setColor(0xFF8C7FFF)
            .visible(() -> false);

    public ColorSetting customThemeColor3 = new ColorSetting("Color 3", "Third custom theme color")
            .setColor(0xFF45D5FF)
            .visible(() -> false);

    public ColorSetting customThemeColor4 = new ColorSetting("Color 4", "Fourth custom theme color")
            .setColor(0xFF55E6B2)
            .visible(() -> false);

    public ColorSetting customTextColor = new ColorSetting("Text Color", "Custom theme text color")
            .setColor(0xFFE6E6E6).visible(() -> false);
    public ColorSetting customPanelColor = new ColorSetting("Panel Color", "Custom theme panel color")
            .setColor(0xF002030A).visible(() -> false);
    public ColorSetting customOutlineColor = new ColorSetting("Outline Color", "Custom theme outline color")
            .setColor(0xFF44547A).visible(() -> false);
    public ColorSetting customInactiveOutlineColor = new ColorSetting("Inactive Outline", "Outline color of disabled modules")
            .setColor(0xFF303947).visible(() -> false);
    public ColorSetting customActiveModuleColor = new ColorSetting("Active Module", "Background color of enabled modules")
            .setColor(0xFF253756).visible(() -> false);
    public ColorSetting customInactiveModuleColor = new ColorSetting("Inactive Module", "Background color of disabled modules")
            .setColor(0xFF171A21).visible(() -> false);
    public ColorSetting customInactiveTextColor = new ColorSetting("Inactive Text", "Text color of disabled modules")
            .setColor(0xFF929AB0).visible(() -> false);
    public ColorSetting customSliderColor = new ColorSetting("Slider", "Active slider color")
            .setColor(0xFF6C9AFD).visible(() -> false);
    public ColorSetting customInactiveSliderColor = new ColorSetting("Inactive Slider", "Inactive slider color")
            .setColor(0xFF303947).visible(() -> false);
    public TextSetting customThemeName = new TextSetting("Custom Theme Name", "Name of the custom theme")
            .setText("Custom").visible(() -> false);

    public ColorSetting colorSetting = new ColorSetting("Global Interface Color", "Select the interface accent color").setColor(0xFF3544E8).presets(
            0xFF6C9AFD, 0xFF4D7CFF, 0xFF45D5FF, 0xFF55E6B2, 0xFF5FEB7D,
            0xFFFF6B9A, 0xFFFF5555, 0xFFFFA576, 0xFFFFD166, 0xFF8C7FFF
    );

    public Hud() {
        super("Interface", ModuleCategory.RENDER);
        setup(languageSetting, interfaceSettings, arrayListCategory, botViewCount, botViewFps, bannerPromoCode, bannerDiscount, openThemeEditor,
                guiScaleSetting, guiOpacitySetting, blurQualitySetting, hudStyleSetting, hudShimmer,
                hudOpacitySetting, hudBlurStrengthSetting, hudRoundnessSetting, hudBlurColorSetting, interface3DSetting, interfaceWorldSetting,
                notificationSettings, cooldownReadyChat,
                targetRedOnHit, targetHitParticles, targetShowOnHover, targetFunTimeDurability, targetEnemyCooldowns,
                targetWinLose, targetEating, targetHealthStyle,
                serverHelperBindsStyle, compactBindsStyle, mediaPlayerLyrics, mediaPlayerLyricsDelay, potionsSide, armorDurabilityMode, armorHudStyle, armorHudOrientation, armorHudSeparateSlots,
                watermarkCentered, watermarkRecoinText, watermarkSantaHat, watermarkSeparateElements, watermarkMetrics, compactWatermarkParts,
                disableBlurSetting, disableBlurTargets,
                disableShadowsSetting, disableShadowsTargets,
                disableOutlineSetting, disableOutlineTargets,
                themeSetting, customThemeColorCount, customThemeColor1, customThemeColor2,
                customThemeColor3, customThemeColor4, customTextColor, customPanelColor, customOutlineColor,
                customInactiveOutlineColor, customActiveModuleColor, customInactiveModuleColor,
                customInactiveTextColor, customSliderColor, customInactiveSliderColor, customThemeName,
                shadowStrengthSetting, guiAccentColorSetting, guiBackgroundColorSetting);
    }

    public boolean isHud2() {
        return true;
    }

    public java.util.List<ru.recoin.api.feature.module.setting.Setting> getGuiSettings() {
        return java.util.List.of(guiScaleSetting, guiOpacitySetting, shadowStrengthSetting, guiAccentColorSetting,
                guiBackgroundColorSetting, blurQualitySetting, interface3DSetting, interfaceWorldSetting, languageSetting);
    }

    public float getShadowStrength() {
        return shadowStrengthSetting != null ? shadowStrengthSetting.getValue() : 1.0F;
    }

    public float resolveHudRadius(float baseRadius, float width, float height) {
        if (baseRadius <= 0.0F || width <= 0.0F || height <= 0.0F) return 0.0F;
        float value = hudRoundnessSetting != null ? Math.clamp(hudRoundnessSetting.getValue(), 0.0F, 1.0F) : 0.5F;
        // Left (0.0) increases rounding toward pill corners; default (0.5) = 1.0x; right (1.0) = 0.0 (square).
        float scale = value <= 0.5F ? 2.2F - 2.4F * value : (1.0F - value) * 2.0F;
        float maxRadius = Math.max(0.0F, Math.min(width, height) * 0.5F);
        return Math.min(maxRadius, Math.max(0.0F, baseRadius * scale));
    }

    public float getBlurBufferScale() {
        if (blurQualitySetting == null) return 0.35F;
        return switch (blurQualitySetting.getSelected()) {
            case "Низкое" -> 0.2F;
            case "Высокое" -> 0.6F;
            default -> 0.35F;
        };
    }

    public boolean shouldDisableBlur(boolean hud, boolean gui) {
        return shouldDisableIn(disableBlurSetting, disableBlurTargets, hud, gui);
    }

    public boolean shouldDisableShadows(boolean hud, boolean gui) {
        return shouldDisableIn(disableShadowsSetting, disableShadowsTargets, hud, gui);
    }

    public boolean shouldDisableOutline(boolean hud, boolean gui) {
        return shouldDisableIn(disableOutlineSetting, disableOutlineTargets, hud, gui);
    }

    public boolean isLiquidGlassHud() {
        return hudStyleSetting.isSelected("Жидкое стекло");
    }

    public boolean shouldUseSimpleHudPanels() {
        return shouldDisableBlur(true, false)
                && shouldDisableShadows(true, false)
                && shouldDisableOutline(true, false);
    }

    public static final float BASE_HUD_SCALE = 0.9F;

    public float getHudScale() {
        if (!isHud2()) return 1.0F;
        return BASE_HUD_SCALE * Math.min(1.0F, 2.0F / (float) window.getScaleFactor());
    }

    public float updateHudScale(float delta) {
        return getHudScale();
    }

    public float getRenderedHudScale() {
        return getHudScale();
    }

    public float getClickGuiScale() {
        return guiScaleSetting.getValue();
    }

    public boolean isRussianLanguage() {
        return !languageSetting.isSelected("English");
    }

    private boolean shouldDisableIn(BooleanSetting setting, MultiSelectSetting targets, boolean hud, boolean gui) {
        return setting.isValue()
                && ((hud && targets.isSelected("HUD")) || (gui && targets.isSelected("GUI")));
    }

    public int themeColor() {
        refreshThemeCache(System.currentTimeMillis());
        return cachedThemeColor;
    }

    public void syncThemeAccent() {
        int color = guiAccentColorSetting.getColor();
        if (color == appliedAccentColor) return;
        appliedAccentColor = color;
        if (color == themeColorFor(themeSetting.getSelected())) return;
        customThemeColorCount.setSelected("1");
        customThemeColor1.setColor(color);
        customOutlineColor.setColor(color);
        customActiveModuleColor.setColor(ColorUtil.overCol(0xFF171A21, color, 0.25F));
        themeSetting.setSelected("Custom");
        cachedThemeName = "";
        colorSetting.setColor(color);
    }

    public void applyThemePreset(String name) {
        themeSetting.setSelected(name);
        int color = themeColorFor(name);
        guiAccentColorSetting.setColor(color);
        appliedAccentColor = guiAccentColorSetting.getColor();
        cachedThemeName = "";
        refreshThemeCache(System.currentTimeMillis());
    }

    public int themeGradientStart() {
        refreshThemeCache(System.currentTimeMillis());
        return cachedGradientStart;
    }

    public int themeGradientEnd() {
        refreshThemeCache(System.currentTimeMillis());
        return cachedGradientEnd;
    }

    public int themeTextColor() {
        return isCustomTheme() ? customTextColor.getColor() : 0xFFE6E6E6;
    }

    public int themePanelColor() {
        return isCustomTheme() ? customPanelColor.getColor() : 0xF002030A;
    }

    public int themeOutlineColor() {
        return isCustomTheme() ? customOutlineColor.getColor() : 0xFF44547A;
    }

    public int themeInactiveOutlineColor() {
        return isCustomTheme() ? customInactiveOutlineColor.getColor() : 0xFF303947;
    }

    public int themeActiveModuleColor() {
        return isCustomTheme() ? customActiveModuleColor.getColor() : 0xFF253756;
    }

    public int themeInactiveModuleColor() {
        return isCustomTheme() ? customInactiveModuleColor.getColor() : 0xFF171A21;
    }

    public int themeInactiveTextColor() {
        return isCustomTheme() ? customInactiveTextColor.getColor() : 0xFF929AB0;
    }

    public int themeSliderColor() {
        return isCustomTheme() ? customSliderColor.getColor() : themeColor();
    }

    public int themeInactiveSliderColor() {
        return isCustomTheme() ? customInactiveSliderColor.getColor() : 0xFF303947;
    }

    public int themeGradientStartFor(String name) {
        return themeGradientStartFor(name, System.currentTimeMillis());
    }

    public int themeGradientEndFor(String name) {
        return themeGradientEndFor(name, System.currentTimeMillis());
    }

    public int themeColorFor(String name) {
        if ("Custom".equals(name)) {
            return customThemeAccentColor();
        }
        return ColorUtil.overCol(themeGradientStartFor(name), themeGradientEndFor(name), 0.5F);
    }

    public int[] themeColorsFor(String name) {
        if ("Custom".equals(name)) {
            return customThemeColors();
        }
        return new int[]{themeGradientStartFor(name), themeGradientEndFor(name)};
    }

    public int themeFadeColor(int speed, int index) {
        if (!isCustomTheme()) {
            return ColorUtil.fade(speed, index, themeGradientStart(), themeGradientEnd());
        }

        int colorCount = getCustomThemeColorCount();
        if (colorCount == 1) {
            return customThemeColor(0);
        }

        float cycle = ((System.currentTimeMillis() / (float) speed + index) % 360.0F) / 360.0F;
        float scaled = cycle * colorCount;
        int first = (int) Math.floor(scaled) % colorCount;
        int second = (first + 1) % colorCount;
        return ColorUtil.overCol(customThemeColor(first), customThemeColor(second), scaled - (float) Math.floor(scaled));
    }

    private void refreshThemeCache(long now) {
        syncThemeAccent();
        String theme = themeSetting.getSelected();
        boolean animated = "Sunset".equals(theme) || "Rainbow".equals(theme);
        boolean custom = "Custom".equals(theme);
        boolean switched = !theme.equals(cachedThemeName);
        if (switched || custom || (animated && now - cachedThemeColorTime > 50L)) {
            cachedThemeName = theme;
            if (custom) {
                int count = getCustomThemeColorCount();
                int first = customThemeColor(0);
                int last = first;
                int accent = first;
                for (int i = 1; i < count; i++) {
                    last = customThemeColor(i);
                    accent = ColorUtil.overCol(accent, last, 1.0F / (i + 1));
                }
                targetGradientStart = first;
                targetGradientEnd = last;
                targetThemeColor = accent;
            } else {
                targetGradientStart = themeGradientStartFor(theme, now);
                targetGradientEnd = themeGradientEndFor(theme, now);
                targetThemeColor = ColorUtil.overCol(targetGradientStart, targetGradientEnd, 0.5F);
            }
            cachedThemeColorTime = now;
            if (switched) {
                cachedGradientStart = targetGradientStart;
                cachedGradientEnd = targetGradientEnd;
                cachedThemeColor = targetThemeColor;
            }
        }
        if (cachedGradientStart != targetGradientStart) {
            cachedGradientStart = ColorUtil.overCol(cachedGradientStart, targetGradientStart, 0.13F);
        }
        if (cachedGradientEnd != targetGradientEnd) {
            cachedGradientEnd = ColorUtil.overCol(cachedGradientEnd, targetGradientEnd, 0.13F);
        }
        if (cachedThemeColor != targetThemeColor) {
            cachedThemeColor = ColorUtil.overCol(cachedThemeColor, targetThemeColor, 0.13F);
        }
        colorSetting.setColor(cachedThemeColor);
    }

    public int themeGradientStartFor(String name, long now) {
        return switch (name) {
            case "Custom" -> customThemeColor(0);
            case "Blue" -> 0xFF6C9AFD;
            case "Deep Blue" -> 0xFF1A4DFF;
            case "Green" -> 0xFF55E6B2;
            case "Pink" -> 0xFFFF6B9A;
            case "Purple" -> 0xFF8C7FFF;
            case "Red" -> 0xFFFF5555;
            case "Red-Black" -> 0xFFB51F2E;
            case "Orange" -> 0xFFFFA576;
            case "Turquoise" -> 0xFF45D5D5;
            case "Azure" -> 0xFF3FA7FF;
            case "Arctic" -> 0xFF9FE7FF;
            case "Cyan" -> 0xFF45D5FF;
            case "Mint" -> 0xFF55E6B2;
            case "Emerald" -> 0xFF2ED573;
            case "Lime" -> 0xFFA6FF4D;
            case "Rose" -> 0xFFFF6B9A;
            case "Cherry" -> 0xFFFF5555;
            case "Coral" -> 0xFFFF7F6E;
            case "Peach" -> 0xFFFFB38A;
            case "Amber" -> 0xFFFFA726;
            case "Gold" -> 0xFFFFD166;
            case "Violet" -> 0xFF8C7FFF;
            case "Amethyst" -> 0xFFC77DFF;
            case "Steel" -> 0xFF9AA7B8;
            case "White" -> 0xFFE7EEF8;
            case "Cyberpunk" -> 0xFFFFE600;
            case "Neon Violet" -> 0xFF9D00FF;
            case "Midnight Rose" -> 0xFF2B1055;
            case "Toxic Lime" -> 0xFF00FF66;
            case "Blood Moon" -> 0xFFFF1E27;
            case "Ocean Wave" -> 0xFF0A58CA;
            case "Lavender Dream" -> 0xFFB39DDB;
            case "Matrix" -> 0xFF0D2818;
            case "Sunset" -> Color.HSBtoRGB(smoothCycle(now, 16000L, 0.015F, 0.085F), 0.68F, 1.0F) | 0xFF000000;
            case "Rainbow" -> Color.HSBtoRGB((now % 18000L) / 18000.0F, 0.56F, 1.0F) | 0xFF000000;
            default -> 0xFF6C9AFD;
        };
    }

    public int themeGradientEndFor(String name, long now) {
        return switch (name) {
            case "Custom" -> customThemeColor(Math.max(0, getCustomThemeColorCount() - 1));
            case "Blue" -> 0xFF8C7FFF;
            case "Deep Blue" -> 0xFF061BBA;
            case "Green" -> 0xFF2ED573;
            case "Pink" -> 0xFFC77DFF;
            case "Purple" -> 0xFFC77DFF;
            case "Red" -> 0xFFFF7F6E;
            case "Red-Black" -> 0xFF1A1015;
            case "Orange" -> 0xFFFFD166;
            case "Turquoise" -> 0xFF55E6B2;
            case "Azure" -> 0xFF6C9AFD;
            case "Arctic" -> 0xFF45D5FF;
            case "Cyan" -> 0xFF55E6B2;
            case "Mint" -> 0xFF2ED573;
            case "Emerald" -> 0xFFA6FF4D;
            case "Lime" -> 0xFFFFD166;
            case "Rose" -> 0xFFC77DFF;
            case "Cherry" -> 0xFFFF6B9A;
            case "Coral" -> 0xFFFFB38A;
            case "Peach" -> 0xFFFFD166;
            case "Amber" -> 0xFFFFD166;
            case "Gold" -> 0xFFFFA726;
            case "Violet" -> 0xFFC77DFF;
            case "Amethyst" -> 0xFFFF6B9A;
            case "Steel" -> 0xFF6C9AFD;
            case "White" -> 0xFF9FE7FF;
            case "Cyberpunk" -> 0xFF00F0FF;
            case "Neon Violet" -> 0xFFFF007F;
            case "Midnight Rose" -> 0xFFFF2A7A;
            case "Toxic Lime" -> 0xFF00E5FF;
            case "Blood Moon" -> 0xFFFF7700;
            case "Ocean Wave" -> 0xFF20C997;
            case "Lavender Dream" -> 0xFF80D8FF;
            case "Matrix" -> 0xFF00FF88;
            case "Sunset" -> {
                float hue = smoothCycle(now, 16000L, 0.015F, 0.085F) + 0.12F;
                yield Color.HSBtoRGB(hue - (float) Math.floor(hue), 0.72F, 1.0F) | 0xFF000000;
            }
            case "Rainbow" -> {
                float hue = ((now % 18000L) / 18000.0F) + 0.18F;
                yield Color.HSBtoRGB(hue - (float) Math.floor(hue), 0.56F, 1.0F) | 0xFF000000;
            }
            default -> 0xFF8C7FFF;
        };
    }

    private boolean isCustomTheme() {
        return themeSetting.isSelected("Custom");
    }

    private int getCustomThemeColorCount() {
        String selected = customThemeColorCount.getSelected();
        if (selected != null && selected.length() == 1) {
            int value = selected.charAt(0) - '0';
            if (value >= 1 && value <= 4) return value;
        }
        try {
            return Math.max(1, Math.min(4, Integer.parseInt(selected)));
        } catch (NumberFormatException ignored) {
            return 2;
        }
    }

    private int[] customThemeColors() {
        int count = getCustomThemeColorCount();
        int[] colors = new int[count];
        for (int i = 0; i < count; i++) {
            colors[i] = customThemeColor(i);
        }
        return colors;
    }

    private int customThemeColor(int index) {
        return switch (Math.max(0, Math.min(3, index))) {
            case 0 -> customThemeColor1.getColor();
            case 1 -> customThemeColor2.getColor();
            case 2 -> customThemeColor3.getColor();
            default -> customThemeColor4.getColor();
        };
    }

    private int customThemeAccentColor() {
        int count = getCustomThemeColorCount();
        int color = customThemeColor(0);
        for (int i = 1; i < count; i++) {
            color = ColorUtil.overCol(color, customThemeColor(i), 1.0F / (i + 1));
        }
        return color;
    }

    private float smoothCycle(long periodMs, float min, float max) {
        return smoothCycle(System.currentTimeMillis(), periodMs, min, max);
    }

    private float smoothCycle(long now, long periodMs, float min, float max) {
        double phase = (now % periodMs) / (double) periodMs;
        double wave = (Math.sin(phase * Math.PI * 2.0D - Math.PI / 2.0D) + 1.0D) / 2.0D;
        return min + (max - min) * (float) wave;
    }

}
