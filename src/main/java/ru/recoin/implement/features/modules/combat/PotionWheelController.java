package ru.recoin.implement.features.modules.combat;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.BundleItem;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.network.packet.c2s.play.BundleItemSelectedC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.item.PotionTrackerUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.movement.ScreenWalk;
import ru.recoin.implement.screens.menu.MenuStyle;
import ru.recoin.implement.screens.wheel.WheelKit;

import ru.recoin.implement.features.modules.misc.ServerHelper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

public final class PotionWheelController extends Module {
    private static final int MIN_SLOTS = 2;
    private static final String EMPTY_SLOT = "-";
    private static final String DEFAULT_LAYOUT = "-;-";

    private final BindSetting wheelBind = new BindSetting(
            "Открыть меню зелий",
            "Удерживайте клавишу для открытия колеса"
    ).setKey(GLFW.GLFW_KEY_V).setType(0);

    public BindSetting getWheelBind() {
        return wheelBind;
    }

    private final TextSetting savedLayout = new TextSetting(
            "PotionWheelLayout",
            "Hidden potion wheel layout"
    ).visible(() -> false).setText(DEFAULT_LAYOUT);

    public TextSetting getSavedLayout() {
        return savedLayout;
    }

    private final BooleanSupplier enabled;
    private final PotionUseHandler potionUseHandler = new PotionUseHandler();
    private PotionWheelScreen activeScreen;

    public PotionUseHandler getPotionUseHandler() {
        return potionUseHandler;
    }

    public PotionWheelController(BooleanSupplier enabled) {
        super("PotionWheelController", "Potion Wheel Controller", ModuleCategory.MISC);
        this.enabled = enabled;
        setup(wheelBind, savedLayout);
    }

    public void onKey(KeyEvent event) {
        if (!enabled.getAsBoolean()) return;

        int key = wheelBind.getKey();
        if (key == GLFW.GLFW_KEY_UNKNOWN
                || event.key() != key
                || event.type() != PlayerIntersectionUtil.getKeyType(key)) {
            return;
        }

        if (event.action() == GLFW.GLFW_RELEASE) {
            PotionWheelScreen screen = activeScreen;
            if (screen != null && mc.currentScreen == screen) {
                screen.releaseSelection();
            }
            return;
        }

        if (event.action() != GLFW.GLFW_PRESS) {
            return;
        }

        if (event.screen() != null || mc.currentScreen != null
                || mc.player == null || mc.world == null) {
            return;
        }

        List<PotionType> layout = readLayout();
        activeScreen = new PotionWheelScreen(this, layout, event.type(), key);
        mc.setScreen(activeScreen);
    }

    @Override
    public void deactivate() {
        PotionWheelScreen screen = activeScreen;
        activeScreen = null;
        if (screen != null && mc.currentScreen == screen) {
            mc.setScreen(null);
        }
        super.deactivate();
    }

    private void onScreenRemoved(PotionWheelScreen screen) {
        if (activeScreen == screen) {
            activeScreen = null;
        }
    }

    private List<PotionType> readLayout() {
        List<PotionType> result = new ArrayList<>();
        String encoded = savedLayout.getText();
        if (encoded != null && !encoded.isBlank()) {
            String[] tokens = encoded.split(";", -1);
            for (String token : tokens) {
                result.add(PotionType.fromId(token));
            }
        }

        while (result.size() < MIN_SLOTS) {
            result.add(null);
        }
        return result;
    }

    private void saveLayout(List<PotionType> layout) {
        String encoded = layout.stream()
                .map(type -> type == null ? EMPTY_SLOT : type.id)
                .collect(Collectors.joining(";"));
        savedLayout.setText(encoded);
    }

    private void throwPotion(PotionType type) {
        if (type == null || mc.player == null || mc.interactionManager == null) {
            return;
        }

        if (!potionUseHandler.use(type::matches)) {
            Notifications.getInstance().addList(
                    Text.literal(type.displayName + " — нет в инвентаре или мешках"),
                    2200,
                    type.fallbackStack()
            );
        }
    }

    private record PotionEntry(ItemStack displayStack, int count) {
    }

    private enum PotionType {
        FIRECRACKER("firecracker", "Хлопушка", 0xFF0000),
        HOLY_WATER("holy_water", "Святая вода", 0xFFFFFF),
        WRATH("wrath", "Зелье Гнева", 0x993333),
        PALADIN("paladin", "Зелье Палладина", 0x00FFFF),
        ASSASSIN("assassin", "Зелье Ассасина", 0x333333),
        RADIATION("radiation", "Зелье Радиации", 0x32CC32),
        SLEEPING("sleeping", "Снотворное", 0x484848);

        private final String id;
        private final String displayName;
        private final int iconColor;
        private ItemStack cachedFallback;

        PotionType(String id, String displayName, int iconColor) {
            this.id = id;
            this.displayName = displayName;
            this.iconColor = iconColor;
        }

        private boolean matches(ItemStack stack) {
            if (stack == null || stack.isEmpty() || stack.get(DataComponentTypes.POTION_CONTENTS) == null
                    || !PotionTrackerUtil.isSplashLikePotion(stack)) return false;
            String shown = stack.getName().getString().toLowerCase(Locale.ROOT);
            return shown.contains(displayName.toLowerCase(Locale.ROOT)) || matchesEffects(stack);
        }

        private static PotionType fromStack(ItemStack stack) {
            if (stack == null || stack.isEmpty()
                    || stack.get(DataComponentTypes.POTION_CONTENTS) == null
                    || !PotionTrackerUtil.isSplashLikePotion(stack)) {
                return null;
            }
            for (PotionType type : values()) {
                if (type.matches(stack)) return type;
            }
            return null;
        }

        private boolean matchesEffects(ItemStack stack) {
            PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (contents == null) return false;
            List<StatusEffectInstance> effects = new ArrayList<>();
            contents.getEffects().forEach(effects::add);
            return switch (this) {
                case FIRECRACKER -> effect(effects, StatusEffects.SLOWNESS, 9, 200)
                        && effect(effects, StatusEffects.SPEED, 4, 0)
                        && effect(effects, StatusEffects.BLINDNESS, 9, 100)
                        && effect(effects, StatusEffects.GLOWING, 0, 3600);
                case HOLY_WATER -> effect(effects, StatusEffects.REGENERATION, 1, 900)
                        && effect(effects, StatusEffects.INVISIBILITY, 1, 12000)
                        && effect(effects, StatusEffects.INSTANT_HEALTH, 1, 0);
                case WRATH -> effect(effects, StatusEffects.STRENGTH, 4, 600)
                        && effect(effects, StatusEffects.SLOWNESS, 3, 600);
                case PALADIN -> effect(effects, StatusEffects.RESISTANCE, 0, 12000)
                        && effect(effects, StatusEffects.FIRE_RESISTANCE, 0, 12000)
                        && effect(effects, StatusEffects.HEALTH_BOOST, 2, 1200)
                        && effect(effects, StatusEffects.INVISIBILITY, 0, 18000);
                case ASSASSIN -> effect(effects, StatusEffects.STRENGTH, 3, 1200)
                        && effect(effects, StatusEffects.SPEED, 2, 6000)
                        && effect(effects, StatusEffects.HASTE, 0, 1200)
                        && effect(effects, StatusEffects.INSTANT_DAMAGE, 1, 0);
                case RADIATION -> effect(effects, StatusEffects.POISON, 1, 0)
                        && effect(effects, StatusEffects.WITHER, 1, 0)
                        && effect(effects, StatusEffects.SLOWNESS, 2, 0)
                        && effect(effects, StatusEffects.HUNGER, 4, 0)
                        && effect(effects, StatusEffects.GLOWING, 0, 0);
                case SLEEPING -> effect(effects, StatusEffects.WEAKNESS, 1, 1800)
                        && effect(effects, StatusEffects.MINING_FATIGUE, 1, 200)
                        && effect(effects, StatusEffects.WITHER, 2, 1800)
                        && effect(effects, StatusEffects.BLINDNESS, 0, 200);
            };
        }

        private static boolean effect(List<StatusEffectInstance> effects,
                                      RegistryEntry<StatusEffect> type, int amplifier, int duration) {
            return effects.stream().anyMatch(effect -> effect.getEffectType().equals(type)
                    && effect.getAmplifier() == amplifier && effect.getDuration() >= duration);
        }

        private ItemStack fallbackStack() {
            if (cachedFallback == null) {
                ItemStack stack = Items.SPLASH_POTION.getDefaultStack();
                stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal(displayName));
                stack.set(DataComponentTypes.POTION_CONTENTS, new PotionContentsComponent(
                        Optional.empty(),
                        Optional.of(iconColor),
                        List.of(),
                        Optional.empty()
                ));
                cachedFallback = stack;
            }
            return cachedFallback.copyWithCount(1);
        }

        private static PotionType fromId(String value) {
            if (value == null || value.isBlank() || EMPTY_SLOT.equals(value)) {
                return null;
            }
            String normalized = value.trim().toLowerCase(Locale.ROOT);
            for (PotionType type : values()) {
                if (type.id.equals(normalized)) return type;
            }
            return null;
        }
    }

    private static final class PotionWheelScreen extends Screen {
        private static final float INNER_RADIUS = 56.0F;
        private static final float OUTER_RADIUS = 86.0F;
        private static final float DIRECTION_DEAD_ZONE = 18.0F;
        private static final float SEGMENT_GAP_DEGREES = 3.4F;
        private static final int PICKER_COLUMNS = 4;
        private static final float PICKER_CELL_W = 88.0F;
        private static final float PICKER_CELL_H = 68.0F;
        private static final float PICKER_GAP = 4.0F;
        private static final float PICKER_PADDING = 8.0F;
        private static final float PICKER_HEAD = 34.0F;
        private static final float PICKER_WIDTH = PICKER_PADDING * 2.0F + PICKER_CELL_W * PICKER_COLUMNS + PICKER_GAP * (PICKER_COLUMNS - 1);
        private static final float PICKER_HEIGHT = PICKER_HEAD + PICKER_CELL_H * 2.0F + PICKER_GAP + PICKER_PADDING;

        private final PotionWheelController owner;
        private final List<PotionType> slots;
        private final InputUtil.Type openingType;
        private final int openingCode;
        private final Map<PotionType, PotionEntry> entries = new EnumMap<>(PotionType.class);

        private boolean consumeOpeningMousePress;
        private boolean consumeOpeningKeyPress;
        private int pickerSlot = -1;
        private int draggedSlot = -1;
        private float[] hoverProgress = new float[0];
        private final long[] lastHoverFrame = new long[1];
        private long openedAt = System.currentTimeMillis();
        private int lastPickerSlot = -1;
        private int lastMouseX;
        private int lastMouseY;

        private PotionWheelScreen(PotionWheelController owner, List<PotionType> slots,
                                  InputUtil.Type openingType, int openingCode) {
            super(Text.literal("Potion Thrower"));
            this.owner = owner;
            this.slots = new ArrayList<>(slots);
            this.openingType = openingType;
            this.openingCode = openingCode;
            this.consumeOpeningMousePress = openingType == InputUtil.Type.MOUSE;
            this.consumeOpeningKeyPress = openingType == InputUtil.Type.KEYSYM;
        }

        @Override
        public void tick() {
            if (!owner.enabled.getAsBoolean() || client == null || client.player == null || client.world == null) {
                close();
            }
        }

        @Override
        public void renderBackground(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        }

        private void paint(DrawContext context, int mouseX, int mouseY) {
            float centerX = width / 2.0F;
            float centerY = height / 2.0F - 6.0F;
            int hovered = pickerSlot < 0 ? getHoverIndex(mouseX, mouseY, centerX, centerY, slots.size()) : -1;
            WheelKit.begin(context, centerX, centerY, openedAt);
            WheelKit.dim(context, width, height, pickerSlot >= 0 ? 0x80000000 : 0x2E000000);
            MatrixStack matrices = MatrixStackCompat.from(context.getMatrices());
            if (pickerSlot >= 0) {
                drawPicker(context, matrices, mouseX, mouseY, centerX, centerY);
            } else {
                WheelKit.ringBlur(centerX, centerY, INNER_RADIUS, OUTER_RADIUS, SEGMENT_GAP_DEGREES, slots.size());
                drawWheelRing(context, matrices, centerX, centerY, hovered);
                drawWheelContents(context, matrices, centerX, centerY);
                drawWheelCaption(context, matrices, centerX, centerY, hovered);
            }
            WheelKit.end(context);
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            refreshEntries();
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            Render2DUtil.setActiveContext(context);
            Render2DUtil.setQueuedShapeActive(true);
            try {
                if (pickerSlot != lastPickerSlot) {
                    lastPickerSlot = pickerSlot;
                    openedAt = System.currentTimeMillis();
                }
                paint(context, mouseX, mouseY);
            } finally {
                Render2DUtil.setQueuedShapeActive(false);
                Render2DUtil.setActiveContext(null);
            }
        }

        private void refreshEntries() {
            Map<PotionType, Integer> counts = new EnumMap<>(PotionType.class);
            Map<PotionType, ItemStack> displayStacks = new EnumMap<>(PotionType.class);
            for (PotionType type : PotionType.values()) {
                counts.put(type, 0);
            }

            PlayerInventoryUtil.slots()
                    .filter(slot -> slot.inventory instanceof PlayerInventory)
                    .forEach(slot -> {
                        collectStack(slot.getStack(), counts, displayStacks);

                        BundleContentsComponent contents = slot.getStack()
                                .get(DataComponentTypes.BUNDLE_CONTENTS);
                        if (contents == null || contents.isEmpty()) return;
                        for (int index = 0; index < contents.size(); index++) {
                            collectStack(contents.get(index), counts, displayStacks);
                        }
                    });

            entries.clear();
            for (PotionType type : PotionType.values()) {
                ItemStack displayStack = displayStacks.get(type);
                entries.put(type, new PotionEntry(
                        displayStack == null ? type.fallbackStack() : displayStack,
                        counts.get(type)
                ));
            }
        }

        private void collectStack(ItemStack stack, Map<PotionType, Integer> counts,
                                  Map<PotionType, ItemStack> displayStacks) {
            PotionType type = PotionType.fromStack(stack);
            if (type == null) return;
            counts.merge(type, stack.getCount(), Integer::sum);
            displayStacks.putIfAbsent(type, stack.copyWithCount(1));
        }

        private void drawWheelRing(DrawContext context, MatrixStack matrices, float centerX, float centerY, int hovered) {
            int count = slots.size();
            if (hoverProgress.length != count) hoverProgress = Arrays.copyOf(hoverProgress, count);
            WheelKit.animate(hoverProgress, hovered, lastHoverFrame);
            for (int index = 0; index < count; index++) {
                PotionType type = slots.get(index);
                PotionEntry entry = type == null ? null : entries.get(type);
                boolean missing = type != null && (entry == null || entry.count == 0);
                WheelKit.sector(context, centerX, centerY, INNER_RADIUS, OUTER_RADIUS, index, count, SEGMENT_GAP_DEGREES,
                        hoverProgress[index], type == null, missing, type == null ? WheelKit.ACCENT : accentColor(type));
            }
            WheelKit.hub(matrices, centerX, centerY);
            if (hovered >= 0 && hovered < count) {
                PotionType type = slots.get(hovered);
                PotionEntry entry = type == null ? null : entries.get(type);
                boolean missing = type != null && (entry == null || entry.count == 0);
                WheelKit.pointer(context, centerX, centerY, WheelKit.slotAngle(hovered, count),
                        missing ? WheelKit.MISSING : type == null ? WheelKit.ACCENT : accentColor(type));
            }
        }

        private void drawWheelContents(DrawContext context, MatrixStack matrices, float centerX, float centerY) {
            int count = slots.size();
            for (int index = 0; index < count; index++) {
                float angle = WheelKit.slotAngle(index, count);
                float h = index < hoverProgress.length ? hoverProgress[index] : 0.0F;
                float radius = WheelKit.slotRadius(INNER_RADIUS, OUTER_RADIUS, h);
                float itemX = centerX + (float) Math.cos(angle) * radius;
                float itemY = centerY + (float) Math.sin(angle) * radius;
                PotionType type = slots.get(index);
                if (type == null) {
                    WheelKit.plus(matrices, itemX, itemY, 9.5F, h > 0.5F ? WheelKit.TEXT : WheelKit.MUTED);
                    continue;
                }
                PotionEntry entry = entries.get(type);
                if (entry != null) WheelKit.drawStack(context, entry.displayStack, itemX, itemY, 18.0F);
            }
            context.drawDeferredElements();
            for (int index = 0; index < count; index++) {
                PotionType type = slots.get(index);
                PotionEntry entry = type == null ? null : entries.get(type);
                if (entry == null) continue;
                float angle = WheelKit.slotAngle(index, count);
                float h = index < hoverProgress.length ? hoverProgress[index] : 0.0F;
                float radius = WheelKit.slotRadius(INNER_RADIUS, OUTER_RADIUS, h);
                WheelKit.count(matrices, entry.count, centerX + (float) Math.cos(angle) * radius, centerY + (float) Math.sin(angle) * radius, 18.0F);
            }
        }

        private void drawWheelCaption(DrawContext context, MatrixStack matrices, float centerX, float centerY, int hovered) {
            PotionType type = hovered >= 0 && hovered < slots.size() ? slots.get(hovered) : null;
            boolean over = hovered >= 0 && hovered < slots.size();
            if (!over) {
                WheelKit.hubText(matrices, centerX, centerY, false, "Зелья", WheelKit.TEXT, "наведи на слот", WheelKit.MUTED);
            } else if (type == null) {
                WheelKit.hubBadge(matrices, centerX, centerY, 0xFFFFFFFF);
                WheelKit.plus(matrices, centerX, WheelKit.hubIconY(centerY), 11.0F, 0xFFD5D8E0);
                WheelKit.hubText(matrices, centerX, centerY, true, "Пустой слот", WheelKit.TEXT, "ЛКМ: выбрать", WheelKit.MUTED);
            } else {
                PotionEntry entry = entries.get(type);
                int amount = entry == null ? 0 : entry.count;
                if (amount > 0) {
                    WheelKit.drawStack(context, entry.displayStack, centerX, WheelKit.hubIconY(centerY), 24.0F);
                    WheelKit.hubText(matrices, centerX, centerY, true, type.displayName, WheelKit.TEXT, "×" + amount, accentColor(type));
                } else {
                    WheelKit.hubBadge(matrices, centerX, centerY, WheelKit.MISSING);
                    WheelKit.warning(matrices, centerX, WheelKit.hubIconY(centerY), 12.0F, WheelKit.MISSING);
                    WheelKit.hubText(matrices, centerX, centerY, true, type.displayName, WheelKit.MISSING, "нет в инвентаре", WheelKit.MUTED);
                }
            }
            boolean empty = over && type == null;
            WheelKit.pills(matrices, centerX, centerY + 120.0F, List.of(
                    new WheelKit.Pill('L', empty ? "Выбрать" : "Бросить", over ? 1.0F : 0.45F),
                    new WheelKit.Pill('R', empty ? "Убрать слот" : "Очистить", over ? 1.0F : 0.45F),
                    new WheelKit.Pill('M', "Добавить слот", 1.0F)));
        }

        private void drawPicker(DrawContext context, MatrixStack matrices, int mouseX, int mouseY, float centerX, float centerY) {
            float x = centerX - PICKER_WIDTH / 2.0F;
            float y = centerY - PICKER_HEIGHT / 2.0F - 10.0F;
            int hoveredCell = getPickerCell(mouseX, mouseY, x, y);
            PotionType selected = pickerSlot >= 0 && pickerSlot < slots.size() ? slots.get(pickerSlot) : null;
            WheelKit.panelBlur(x, y, PICKER_WIDTH, PICKER_HEIGHT, 10.0F);
            MenuStyle.fill(matrices, x, y, PICKER_WIDTH, PICKER_HEIGHT, 10.0F, WheelKit.PANEL);
            MenuStyle.outline(matrices, x, y, PICKER_WIDTH, PICKER_HEIGHT, 10.0F, 0.6F, WheelKit.PANEL_OUTLINE);
            WheelKit.slotIndicator(context, x + PICKER_PADDING, y + 8.0F, pickerSlot, slots.size());
            WheelKit.top(Fonts.getSize(19, Fonts.Type.INTER_BOLD), 19, matrices, "Выбери зелье", x + 32.0F, y + 7.0F, WheelKit.TEXT);
            WheelKit.top(Fonts.getSize(14, Fonts.Type.INTER_SEMI), 14, matrices, "Слот " + (pickerSlot + 1) + " из " + slots.size(), x + 32.0F, y + 19.0F, WheelKit.MUTED);

            PotionType[] types = PotionType.values();
            FontRenderer nameFont = Fonts.getSize(15, Fonts.Type.INTER_SEMI);
            FontRenderer subFont = Fonts.getSize(14, Fonts.Type.INTER_SEMI);
            for (int index = 0; index <= types.length; index++) {
                PotionType type = index < types.length ? types[index] : null;
                float cellX = x + PICKER_PADDING + index % PICKER_COLUMNS * (PICKER_CELL_W + PICKER_GAP);
                float cellY = y + PICKER_HEAD + index / PICKER_COLUMNS * (PICKER_CELL_H + PICKER_GAP);
                boolean sel = type != null && type == selected;
                boolean hov = index == hoveredCell;
                int fill = sel ? ColorUtil.multAlpha(WheelKit.ACCENT, 0.16F) : 0x0AFFFFFF;
                int stroke = sel ? ColorUtil.multAlpha(WheelKit.ACCENT, 0.9F) : 0x0FFFFFFF;
                MenuStyle.fill(matrices, cellX, cellY, PICKER_CELL_W, PICKER_CELL_H, 7.0F, fill);
                WheelKit.hoverFill(matrices, cellX, cellY, PICKER_CELL_W, PICKER_CELL_H, 7.0F, WheelKit.hover("potion" + index, hov));
                MenuStyle.outline(matrices, cellX, cellY, PICKER_CELL_W, PICKER_CELL_H, 7.0F, sel ? 1.0F : 0.6F, stroke);
                float cx = cellX + PICKER_CELL_W / 2.0F;
                if (type == null) {
                    MenuStyle.fill(matrices, cx - 11.0F, cellY + 10.0F, 22.0F, 22.0F, 6.0F, 0x0FFFFFFF);
                    WheelKit.plus(matrices, cx, cellY + 21.0F, 10.0F, 0xFFD5D8E0);
                    WheelKit.topCentered(nameFont, 15, matrices, "Пустой слот", cx, cellY + 38.0F, WheelKit.TEXT);
                    WheelKit.topCentered(subFont, 14, matrices, "Очистить", cx, cellY + 50.0F, WheelKit.MUTED);
                    continue;
                }
                PotionEntry entry = entries.get(type);
                ItemStack icon = entry == null ? type.fallbackStack() : entry.displayStack;
                int amount = entry == null ? 0 : entry.count;
                WheelKit.drawStack(context, icon, cx, cellY + 21.0F, 26.0F);
                WheelKit.topCentered(nameFont, 15, matrices, WheelKit.fit(nameFont, type.displayName, PICKER_CELL_W - 6.0F), cx, cellY + 38.0F, amount > 0 ? WheelKit.TEXT : 0xFFD5D8E0);
                WheelKit.topCentered(subFont, 14, matrices, amount > 0 ? amount + " шт." : "Нет в инвентаре", cx, cellY + 50.0F,
                        amount > 0 ? sel ? WheelKit.ACCENT : WheelKit.MUTED : 0xFFFF6B78);
            }
            WheelKit.pills(matrices, centerX, y + PICKER_HEIGHT + 9.0F, List.of(
                    new WheelKit.Pill('L', "Выбрать", 1.0F),
                    new WheelKit.Pill('R', "Назад", 1.0F)));
        }

        private static String fit(FontRenderer font, String text, float width) {
            if (font.getStringWidth(text) <= width) return text;
            int end = text.length();
            while (end > 0 && font.getStringWidth(text.substring(0, end) + "…") > width) end--;
            return text.substring(0, end) + "…";
        }

        private static int accentColor(PotionType type) {
            int rgb = type.iconColor;
            int r = rgb >> 16 & 255;
            int g = rgb >> 8 & 255;
            int b = rgb & 255;
            float boost = Math.max(r, Math.max(g, b)) < 150 ? 0.45F : 0.12F;
            r += Math.round((255 - r) * boost);
            g += Math.round((255 - g) * boost);
            b += Math.round((255 - b) * boost);
            return 0xFF000000 | r << 16 | g << 8 | b;
        }

        @Override
        public boolean mouseClicked(Click click, boolean doubled) {
            int button = click.buttonInfo().button();
            double mouseX = click.x();
            double mouseY = click.y();

            if (consumeOpeningMousePress && button == openingCode) {
                consumeOpeningMousePress = false;
                return true;
            }
            consumeOpeningMousePress = false;

            float centerX = width / 2.0F;
            float centerY = height / 2.0F - 6.0F;

            if (pickerSlot >= 0) {
                if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                    int cell = getPickerCell(mouseX, mouseY, centerX - PICKER_WIDTH / 2.0F, centerY - PICKER_HEIGHT / 2.0F - 10.0F);
                    if (cell >= 0) {
                        slots.set(pickerSlot, cell < PotionType.values().length ? PotionType.values()[cell] : null);
                        owner.saveLayout(slots);
                    }
                    pickerSlot = -1;
                    return true;
                }

                if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                    pickerSlot = -1;
                    return true;
                }
            }

            int hovered = getHoverIndex(mouseX, mouseY, centerX, centerY, slots.size());
            if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                slots.add(null);
                owner.saveLayout(slots);
                return true;
            }

            if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                if (hovered >= 0) {
                    if (slots.get(hovered) != null) {
                        slots.set(hovered, null);
                        owner.saveLayout(slots);
                    } else if (slots.size() > MIN_SLOTS) {
                        slots.remove(hovered);
                        owner.saveLayout(slots);
                    } else {
                        pickerSlot = hovered;
                    }
                }
                return true;
            }

            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                if (hovered >= 0) {
                    PotionType type = slots.get(hovered);
                    if (type != null) {
                        draggedSlot = hovered;
                    } else {
                        pickerSlot = hovered;
                    }
                }
                return true;
            }

            return true;
        }

        @Override
        public boolean mouseReleased(Click click) {
            if (click.buttonInfo().button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || draggedSlot < 0) {
                return super.mouseReleased(click);
            }
            float centerX = width / 2.0F;
            float centerY = height / 2.0F - 6.0F;
            int target = getHoverIndex(click.x(), click.y(), centerX, centerY, slots.size());
            int source = draggedSlot;
            draggedSlot = -1;
            if (target >= 0 && target != source) {
                PotionType first = slots.get(source);
                slots.set(source, slots.get(target));
                slots.set(target, first);
                owner.saveLayout(slots);
            } else {
                PotionType type = slots.get(source);
                close();
                owner.throwPotion(type);
            }
            return true;
        }

        private void releaseSelection() {
            if (draggedSlot >= 0) {
                PotionType type = slots.get(draggedSlot);
                draggedSlot = -1;
                close();
                owner.throwPotion(type);
            } else {
                close();
            }
        }

        private boolean isShiftDown() {
            return client != null && (InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT)
                    || InputUtil.isKeyPressed(client.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT));
        }

        @Override
        public boolean keyPressed(KeyInput input) {
            if (consumeOpeningKeyPress && input.key() == openingCode) {
                consumeOpeningKeyPress = false;
                return true;
            }
            consumeOpeningKeyPress = false;

            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                close();
                return true;
            }
            return true;
        }

        @Override
        public boolean shouldPause() {
            return false;
        }

        @Override
        public void close() {
            if (client != null && client.currentScreen == this) {
                WheelKit.fade(context -> paint(context, lastMouseX, lastMouseY));
                client.setScreen(null);
            }
        }

        @Override
        public void removed() {
            owner.onScreenRemoved(this);
            super.removed();
        }

        private int getHoverIndex(double mouseX, double mouseY,
                                  float centerX, float centerY, int count) {
            float dx = (float) mouseX - centerX;
            float dy = (float) mouseY - centerY;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (distance < DIRECTION_DEAD_ZONE) {
                return -1;
            }

            float angle = (float) Math.atan2(dy, dx);
            float segment = (float) Math.PI * 2.0F / count;
            float start = -((float) Math.PI / 2.0F) - segment / 2.0F;
            while (angle < start) {
                angle += (float) Math.PI * 2.0F;
            }
            return Math.floorMod((int) Math.floor((angle - start) / segment), count);
        }

        private int getPickerCell(double mouseX, double mouseY, float x, float y) {
            int column = (int) Math.floor((mouseX - x - PICKER_PADDING) / (PICKER_CELL_W + PICKER_GAP));
            int row = (int) Math.floor((mouseY - y - PICKER_HEAD) / (PICKER_CELL_H + PICKER_GAP));
            if (column < 0 || column >= PICKER_COLUMNS || row < 0 || row > 1) return -1;
            int cell = row * PICKER_COLUMNS + column;
            return cell <= PotionType.values().length ? cell : -1;
        }

        private float getSegmentCenterAngle(int index, int count) {
            float segment = (float) Math.PI * 2.0F / count;
            return -((float) Math.PI / 2.0F) + index * segment;
        }
    }
}
