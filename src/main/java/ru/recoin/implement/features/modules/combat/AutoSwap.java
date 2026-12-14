package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.registry.Registries;
import lombok.experimental.NonFinal;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.ScreenWalkInventorySync;
import ru.recoin.common.util.item.VortexTalismanMatcher;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.item.ClickSlotEvent;
import ru.recoin.implement.screens.wheel.WheelKit;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.draggables.Notifications;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.function.Predicate;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AutoSwap extends Module {
    private final float[] hoverProgress = new float[3];
    private final long[] lastHoverFrame = new long[1];
    @lombok.experimental.NonFinal long wheelOpenedAt;
    @lombok.experimental.NonFinal int frozenHover = -1;
    SelectSetting mode = new SelectSetting("Mode", "Select auto swap mode")
            .value("Default", "Triple")
            .selected("Default");

    BindSetting bind = new BindSetting("Item use key", "Uses item when pressed");
    BindSetting vortexBind = new BindSetting("Вихрь", "Берет талисман Вихря во вторую руку");

    SelectSetting firstItem = new SelectSetting("First item", "Select first swap item.")
            .value("Shield", "Golden Apple", "Player Head", "Firework Rocket", "Totem of Undying", "Food");

    SelectSetting secondItem = new SelectSetting("Second item", "Select second swap item.")
            .value("Shield", "Golden Apple", "Player Head", "Firework Rocket", "Totem of Undying", "Food");

    MultiSelectSetting ignore = new MultiSelectSetting("Ignore", "Talismans ignored during auto swap")
            .value("Mraka", "Tirana", "Demona");

    TextSetting wheelSlotOne = new TextSetting("WheelSlotOne", "Hidden wheel slot").visible(() -> false).setText("");
    TextSetting wheelSlotTwo = new TextSetting("WheelSlotTwo", "Hidden wheel slot").visible(() -> false).setText("");
    TextSetting wheelSlotThree = new TextSetting("WheelSlotThree", "Hidden wheel slot").visible(() -> false).setText("");

    @NonFinal
    List<WheelEntry> wheelEntries = List.of();
    Map<String, ItemStack> wheelDisplayCache = new HashMap<>();
    @NonFinal
    boolean wheelOpen;
    @NonFinal
    boolean cursorUnlocked;
    @NonFinal
    boolean wheelBindHeld;
    @NonFinal
    int pendingWheelSlot = -1;
    @NonFinal
    boolean pickerOpenPending;
    @NonFinal
    ItemStack pendingNotificationStack = ItemStack.EMPTY;
    @NonFinal
    String observedOffhandSignature = "";
    @NonFinal
    long pendingNotificationUntil;

    public AutoSwap() {
        super("AutoSwap", "Auto Swap", ModuleCategory.COMBAT);
        firstItem.visible(() -> mode.isSelected("Default"));
        secondItem.visible(() -> mode.isSelected("Default"));
        setup(mode, firstItem, secondItem, ignore, bind, vortexBind,
                wheelSlotOne, wheelSlotTwo, wheelSlotThree);
    }

    @Override
    public void deactivate() {
        wheelBindHeld = false;
        wheelOpen = false;
        pendingWheelSlot = -1;
        pickerOpenPending = false;
        updateCursorState(false);
        pendingNotificationStack = ItemStack.EMPTY;
        pendingNotificationUntil = 0L;
        super.deactivate();
    }

    @Override
    public void activate() {
        observedOffhandSignature = mc.player == null ? "" : stackKey(mc.player.getOffHandStack());
        super.activate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null) return;
        if (pickerOpenPending && mc.currentScreen == null) {
            pickerOpenPending = false;
            mc.setScreen(new InventoryScreen(mc.player));
        }
        String current = stackKey(mc.player.getOffHandStack());
        boolean changed = !current.equals(observedOffhandSignature);
        observedOffhandSignature = current;
        if (pendingNotificationUntil > 0L && System.currentTimeMillis() > pendingNotificationUntil) {
            pendingNotificationStack = ItemStack.EMPTY;
            pendingNotificationUntil = 0L;
        }
        if (changed && !pendingNotificationStack.isEmpty()
                && current.equals(stackKey(pendingNotificationStack))) {
            notifySwap(pendingNotificationStack);
            pendingNotificationStack = ItemStack.EMPTY;
            pendingNotificationUntil = 0L;
        }
    }

    @EventHandler
    public void onKey(KeyEvent e) {
        if (e.key() != bind.getKey() || mc.currentScreen != null) {
            return;
        }

        if (!mode.isSelected("Triple")) {
            if (e.isKeyDown(bind.getKey(), true)) {
                performDefaultSwap();
            }
            return;
        }

        if (e.action() == GLFW.GLFW_PRESS) {
            wheelBindHeld = true;
            openWheel();
            return;
        }

        if (e.action() == GLFW.GLFW_RELEASE) {
            if (wheelOpen && wheelBindHeld) {
                pickWheelSlot();
            } else {
                closeWheel();
            }
            wheelBindHeld = false;
        }
    }

    public void onVortexKey(KeyEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null
                || !event.isKeyDown(vortexBind.getKey(), event.screen() == null || event.screen() instanceof InventoryScreen)) {
            return;
        }
        ScreenWalkInventorySync.whenIdle(this::equipVortexTalisman);
    }

    private void equipVortexTalisman() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null
                || (mc.currentScreen != null && !(mc.currentScreen instanceof InventoryScreen))
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler
                || !mc.player.currentScreenHandler.getCursorStack().isEmpty()
                || VortexTalismanMatcher.matches(mc.player.getOffHandStack())) {
            return;
        }

        var slot = PlayerInventoryUtil.getSlot(candidate -> candidate.inventory == mc.player.getInventory()
                && candidate.getIndex() >= 0 && candidate.getIndex() < 36
                && VortexTalismanMatcher.matches(candidate.getStack()));
        if (slot != null) {
            ScreenWalkInventorySync.swapHand(slot, Hand.OFF_HAND, true);
        }
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        if (!wheelOpen) {
            return;
        }

        if (mc.currentScreen != null) {
            closeWheel();
            wheelBindHeld = false;
            return;
        }

        updateCursorState(true);
    }

    private void paintWheel(net.minecraft.client.gui.DrawContext context) {
        int count = 3;
        float centerX = mc.getWindow().getScaledWidth() / 2.0F;
        float centerY = mc.getWindow().getScaledHeight() / 2.0F;
        float mouseX = getScaledMouseX();
        float mouseY = getScaledMouseY();
        float innerRadius = 56.0F;
        float outerRadius = 86.0F;
        int hovered = wheelOpen ? getHoverIndex(mouseX, mouseY, centerX, centerY, 44.0F, 110.0F, count) : frozenHover;
        frozenHover = hovered;
        net.minecraft.client.util.math.MatrixStack matrixStack = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        WheelKit.animate(hoverProgress, hovered, lastHoverFrame);
        WheelKit.begin(context, centerX, centerY, wheelOpenedAt);
        WheelKit.dim(context, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), 0x2E000000);

        WheelKit.ringBlur(centerX, centerY, innerRadius, outerRadius, 3.4F, count);
        for (int i = 0; i < count; i++) {
            WheelEntry entry = i < wheelEntries.size() ? wheelEntries.get(i) : null;
            boolean empty = entry == null || entry.displayStack.isEmpty();
            boolean missing = entry != null && !entry.signature.isBlank() && entry.totalCount <= 0;
            WheelKit.sector(context, centerX, centerY, innerRadius, outerRadius, i, count, 3.4F, hoverProgress[i], empty, missing, WheelKit.ACCENT);
        }
        WheelKit.hub(matrixStack, centerX, centerY);
        if (hovered >= 0) {
            WheelEntry entry = hovered < wheelEntries.size() ? wheelEntries.get(hovered) : null;
            boolean missing = entry != null && !entry.signature.isBlank() && entry.totalCount <= 0;
            WheelKit.pointer(context, centerX, centerY, WheelKit.slotAngle(hovered, count), missing ? WheelKit.MISSING : WheelKit.ACCENT);
        }

        for (int i = 0; i < count && i < wheelEntries.size(); i++) {
            float angle = WheelKit.slotAngle(i, count);
            float radius = WheelKit.slotRadius(innerRadius, outerRadius, hoverProgress[i]);
            float itemX = centerX + (float) Math.cos(angle) * radius;
            float itemY = centerY + (float) Math.sin(angle) * radius;
            WheelEntry entry = wheelEntries.get(i);
            if (!entry.displayStack.isEmpty()) {
                WheelKit.drawStack(context, entry.displayStack, itemX, itemY, 17.0F);
            } else {
                WheelKit.plus(matrixStack, itemX, itemY, 9.5F, hoverProgress[i] > 0.5F ? WheelKit.TEXT : WheelKit.MUTED);
            }
        }

        WheelEntry hoveredEntry = hovered >= 0 && hovered < wheelEntries.size() ? wheelEntries.get(hovered) : null;
        boolean hoverEmpty = hoveredEntry != null && hoveredEntry.displayStack.isEmpty();
        boolean hoverMissing = hoveredEntry != null && !hoveredEntry.signature.isBlank() && hoveredEntry.totalCount <= 0;
        if (hoveredEntry == null) {
            ItemStack offhand = mc.player == null ? ItemStack.EMPTY : mc.player.getOffHandStack();
            if (!offhand.isEmpty()) WheelKit.drawStack(context, offhand, centerX, WheelKit.hubIconY(centerY), 24.0F);
            WheelKit.hubText(matrixStack, centerX, centerY, !offhand.isEmpty(), "Левая рука",
                    WheelKit.TEXT, offhand.isEmpty() ? "Пусто" : offhand.getName().getString(), WheelKit.MUTED);
        } else if (hoverEmpty) {
            WheelKit.hubBadge(matrixStack, centerX, centerY, 0xFFFFFFFF);
            WheelKit.plus(matrixStack, centerX, WheelKit.hubIconY(centerY), 11.0F, 0xFFD5D8E0);
            WheelKit.hubText(matrixStack, centerX, centerY, true, "Пустой слот", WheelKit.TEXT, "ПКМ: выбрать", WheelKit.MUTED);
        } else if (hoverMissing) {
            WheelKit.hubBadge(matrixStack, centerX, centerY, WheelKit.MISSING);
            WheelKit.warning(matrixStack, centerX, WheelKit.hubIconY(centerY), 12.0F, WheelKit.MISSING);
            WheelKit.hubText(matrixStack, centerX, centerY, true, hoveredEntry.displayStack.getName().getString(), WheelKit.MISSING, "Нет в инвентаре", WheelKit.MUTED);
        } else {
            WheelKit.drawStack(context, hoveredEntry.displayStack, centerX, WheelKit.hubIconY(centerY), 24.0F);
            WheelKit.hubText(matrixStack, centerX, centerY, true, hoveredEntry.displayStack.getName().getString(), WheelKit.TEXT,
                    hoveredEntry.totalCount + " шт. в инвентаре", WheelKit.MUTED);
        }
        context.drawDeferredElements();
        for (int i = 0; i < count && i < wheelEntries.size(); i++) {
            WheelEntry entry = wheelEntries.get(i);
            if (entry.displayStack.isEmpty() || entry.signature.isBlank()) continue;
            float angle = WheelKit.slotAngle(i, count);
            float radius = WheelKit.slotRadius(innerRadius, outerRadius, hoverProgress[i]);
            WheelKit.count(matrixStack, entry.totalCount, centerX + (float) Math.cos(angle) * radius, centerY + (float) Math.sin(angle) * radius, 17.0F);
        }

        float swapAlpha = hoveredEntry == null ? 0.6F : hoverEmpty || hoverMissing ? 0.4F : 1.0F;
        float setupAlpha = hoveredEntry == null ? 0.6F : 1.0F;
        float clearAlpha = hoveredEntry == null ? 0.6F : hoverEmpty ? 0.4F : 1.0F;
        WheelKit.pills(matrixStack, centerX, centerY + 120.0F, List.of(
                new WheelKit.Pill('L', "Свапнуть", swapAlpha),
                new WheelKit.Pill('R', "Настроить", setupAlpha),
                new WheelKit.Pill('M', "Очистить", clearAlpha)));
        WheelKit.end(context);
    }

    @EventHandler
    public void onMouse(KeyEvent e) {
        if (!wheelOpen || e.type() != InputUtil.Type.MOUSE || mc.currentScreen != null) {
            return;
        }

        if (e.action() == GLFW.GLFW_PRESS) {
            if (e.key() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                openWheelItemPicker();
            } else if (e.key() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                pickWheelSlot();
                wheelBindHeld = false;
            } else if (e.key() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
                clearHoveredWheelSlot();
            }
        }
    }

    private void clearHoveredWheelSlot() {
        int hovered = getHoveredWheelIndex();
        if (hovered >= 0 && hovered < 3) {
            setWheelSlotSignature(hovered, "");
            wheelEntries = buildWheelEntries();
        }
    }

    @EventHandler
    public void onClickSlot(ClickSlotEvent e) {
        if (pendingWheelSlot < 0 || !(mc.currentScreen instanceof InventoryScreen)
                || mc.player == null || e.getSlotId() < 0) {
            return;
        }

        Slot slot = mc.player.currentScreenHandler.getSlot(e.getSlotId());
        if (slot == null || slot.getStack().isEmpty()) {
            setWheelSlotSignature(pendingWheelSlot, "");
            pendingWheelSlot = -1;
            wheelEntries = buildWheelEntries();
            e.cancel();
            mc.setScreen(null);
            return;
        }

        String signature = stackKey(slot.getStack());
        wheelDisplayCache.put(signature, slot.getStack().copyWithCount(1));
        setWheelSlotSignature(pendingWheelSlot, signature);
        pendingWheelSlot = -1;
        wheelEntries = buildWheelEntries();
        e.cancel();
        mc.setScreen(null);
    }

    private void performDefaultSwap() {
        AutoTotem autoTotem = AutoTotem.getInstance();
        if (autoTotem != null && autoTotem.blocksManualSwap()) {
            return;
        }

        Predicate<ItemStack> firstMatcher = getItemMatcher(firstItem.getSelected());
        Predicate<ItemStack> secondMatcher = getItemMatcher(secondItem.getSelected());
        Slot validSlot = firstMatcher.test(mc.player.getOffHandStack())
                ? getBestSlotByMatcher(secondMatcher)
                : getBestSlotByMatcher(firstMatcher);
        if (validSlot != null) {
            ItemStack swappedStack = validSlot.getStack().copyWithCount(1);
            ScreenWalkInventorySync.deltaSwapHand(validSlot, Hand.OFF_HAND, true);
            awaitSwapNotification(swappedStack);
        }
    }

    private void openWheel() {
        wheelOpenedAt = System.currentTimeMillis();
        WheelKit.show(this::paintWheel);
        wheelEntries = buildWheelEntries();
        wheelOpen = true;
        updateCursorState(true);
    }

    private void closeWheel() {
        wheelOpen = false;
        WheelKit.hide();
        updateCursorState(false);
    }

    private void updateCursorState(boolean shouldUnlock) {
        if (mc.mouse == null) {
            return;
        }

        if (shouldUnlock) {
            if (!cursorUnlocked) {
                mc.mouse.unlockCursor();
                cursorUnlocked = true;
            }
            return;
        }

        if (cursorUnlocked) {
            if (mc.currentScreen == null) {
                mc.mouse.lockCursor();
            }
            cursorUnlocked = false;
        }
    }

    private void pickWheelSlot() {
        AutoTotem autoTotem = AutoTotem.getInstance();
        if (autoTotem != null && autoTotem.blocksManualSwap()) {
            closeWheel();
            return;
        }

        int count = 3;
        float centerX = mc.getWindow().getScaledWidth() / 2.0F;
        float centerY = mc.getWindow().getScaledHeight() / 2.0F;
        int hovered = getHoverIndex(getScaledMouseX(), getScaledMouseY(), centerX, centerY, 44.0F, 110.0F, count);

        if (hovered < 0 || hovered >= wheelEntries.size()) {
            closeWheel();
            return;
        }

        WheelEntry entry = wheelEntries.get(hovered);
        Slot slot = getBestSlot(entry.signature);
        if (!entry.signature.isBlank() && slot != null) {
            ItemStack swappedStack = slot.getStack().copyWithCount(1);
            ScreenWalkInventorySync.deltaSwapHand(slot, Hand.OFF_HAND, true);
            awaitSwapNotification(swappedStack);
        }
        closeWheel();
    }

    private void notifySwap(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }

        Notifications.getInstance().addList(Text.literal("Свапнул на ").append(stack.getName()), 2500, stack);
    }

    private void awaitSwapNotification(ItemStack stack) {
        pendingNotificationStack = stack.copyWithCount(1);
        pendingNotificationUntil = System.currentTimeMillis() + 1800L;
    }

    private List<WheelEntry> buildWheelEntries() {
        List<WheelEntry> entries = new ArrayList<>();
        entries.add(createWheelEntry(wheelSlotOne.getText()));
        entries.add(createWheelEntry(wheelSlotTwo.getText()));
        entries.add(createWheelEntry(wheelSlotThree.getText()));
        return entries;
    }

    private WheelEntry createWheelEntry(String signature) {
        if (signature == null || signature.isBlank()) {
            return new WheelEntry(ItemStack.EMPTY, 0, "");
        }

        Slot slot = getBestSlot(signature);
        ItemStack offhand = mc.player != null ? mc.player.getOffHandStack() : ItemStack.EMPTY;
        if (slot == null && !stackKey(offhand).equals(signature)) {
            ItemStack remembered = wheelDisplayCache.getOrDefault(signature, fallbackDisplayStack(signature));
            return new WheelEntry(remembered.copyWithCount(1), 0, signature);
        }

        ItemStack displayStack = slot != null ? slot.getStack().copyWithCount(1) : offhand.copyWithCount(1);
        wheelDisplayCache.put(signature, displayStack.copy());
        int totalCount = getMatchingCount(signature);
        return new WheelEntry(displayStack, totalCount, signature);
    }

    private ItemStack fallbackDisplayStack(String signature) {
        int separator = signature.indexOf('|');
        String itemId = separator >= 0 ? signature.substring(0, separator) : signature;
        net.minecraft.util.Identifier id = net.minecraft.util.Identifier.tryParse(itemId);
        if (id == null || !Registries.ITEM.containsId(id)) return ItemStack.EMPTY;
        return Registries.ITEM.get(id).getDefaultStack();
    }

    private Slot getBestSlot(String signature) {
        return PlayerInventoryUtil.getSlot(s -> !PlayerInventoryUtil.isBundleBackedSlot(s)
                        && !isIgnoredTalisman(s.getStack())
                        && stackKey(s.getStack()).equals(signature) && s.id != 46 && s.id != 45,
                Comparator.comparing(slot -> slot.getStack().hasEnchantments()));
    }

    private Slot getBestSlotByMatcher(Predicate<ItemStack> matcher) {
        return PlayerInventoryUtil.getSlot(
                slot -> !PlayerInventoryUtil.isBundleBackedSlot(slot)
                        && !isIgnoredTalisman(slot.getStack())
                        && matcher.test(slot.getStack()) && slot.id != 46 && slot.id != 45,
                Comparator.<Slot>comparingInt(slot -> foodValue(slot.getStack()))
                        .thenComparing(slot -> slot.getStack().hasEnchantments())
        );
    }

    private boolean isIgnoredTalisman(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isOf(Items.TOTEM_OF_UNDYING) || ignore.getSelected().isEmpty()) {
            return false;
        }
        String name = normalizeText(stack.getName().getString());
        String lore = getNormalizedLore(stack);
        if (ignore.isSelected("Mraka") && matchesMrakaTalisman(stack, name, lore)) {
            return true;
        }
        if (ignore.isSelected("Tirana") && matchesTiranaTalisman(stack, name, lore)) {
            return true;
        }
        return ignore.isSelected("Demona") && matchesDemonaTalisman(stack, name, lore);
    }

    private boolean matchesMrakaTalisman(ItemStack stack, String name, String lore) {
        if (name.contains("мрак") || name.contains("mrak") || name.contains("gloom") || lore.contains("мрак сгущается рядом")) {
            return true;
        }
        return hasOffhandAttribute(stack, EntityAttributes.ARMOR, 1.5D, false)
                && hasOffhandAttribute(stack, EntityAttributes.MAX_HEALTH, 1.5D, false);
    }

    private boolean matchesTiranaTalisman(ItemStack stack, String name, String lore) {
        if (name.contains("тиран") || name.contains("tiran") || name.contains("tyrant") || lore.contains("тиран подавляет слабых")) {
            return true;
        }
        return hasOffhandAttribute(stack, EntityAttributes.ATTACK_DAMAGE, 2.0D, false)
                && hasOffhandAttribute(stack, EntityAttributes.ARMOR, 2.0D, false)
                && hasOffhandAttribute(stack, EntityAttributes.MAX_HEALTH, -4.0D, false);
    }

    private boolean matchesDemonaTalisman(ItemStack stack, String name, String lore) {
        if (name.contains("демон") || name.contains("demon") || lore.contains("печать разжигает ярость")) {
            return true;
        }
        return hasOffhandAttribute(stack, EntityAttributes.ATTACK_DAMAGE, 2.5D, false)
                && hasOffhandAttribute(stack, EntityAttributes.ATTACK_SPEED, 0.10D, true);
    }

    private boolean hasOffhandAttribute(ItemStack stack, RegistryEntry<EntityAttribute> attribute, double expectedValue, boolean multiplied) {
        AttributeModifiersComponent modifiers = stack.getOrDefault(
                DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);
        for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
            if (!entry.slot().matches(EquipmentSlot.OFFHAND) || !entry.attribute().equals(attribute)) {
                continue;
            }
            EntityAttributeModifier.Operation op = entry.modifier().operation();
            boolean opMatches = multiplied
                    ? (op == EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE
                    || op == EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    : op == EntityAttributeModifier.Operation.ADD_VALUE;
            if (opMatches && Math.abs(entry.modifier().value() - expectedValue) < 0.005D) {
                return true;
            }
        }
        return false;
    }

    private String getNormalizedLore(ItemStack stack) {
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (Text line : lore.lines()) {
            builder.append(' ').append(line.getString());
        }
        return normalizeText(builder.toString());
    }

    private String normalizeText(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String stripped = Formatting.strip(raw);
        if (stripped == null) {
            return "";
        }
        return stripped.toLowerCase(Locale.ROOT)
                .replace('ё', 'е')
                .replace('\u00A0', ' ')
                .replace('\u202F', ' ')
                .replaceAll("\\s+", " ");
    }

    private void openWheelItemPicker() {
        int hovered = getHoveredWheelIndex();
        if (hovered < 0 || hovered >= 3) {
            return;
        }

        pendingWheelSlot = hovered;
        closeWheel();
        pickerOpenPending = true;
    }

    private int getHoveredWheelIndex() {
        int count = 3;
        float centerX = mc.getWindow().getScaledWidth() / 2.0F;
        float centerY = mc.getWindow().getScaledHeight() / 2.0F;
        return getHoverIndex(getScaledMouseX(), getScaledMouseY(), centerX, centerY, 44.0F, 110.0F, count);
    }

    private float[] getWheelSlotCenter(int index, float centerX, float centerY) {
        float radius = 72.0F;
        float angle = getSegmentCenterAngle(index, 3);
        return new float[]{
                centerX + (float) Math.cos(angle) * radius,
                centerY + (float) Math.sin(angle) * radius
        };
    }

    private void setWheelSlotSignature(int index, String signature) {
        switch (index) {
            case 0 -> wheelSlotOne.setText(signature);
            case 1 -> wheelSlotTwo.setText(signature);
            case 2 -> wheelSlotThree.setText(signature);
            default -> {
            }
        }
    }

    private int getMatchingCount(String signature) {
        int count = PlayerInventoryUtil.getCount(slot -> !PlayerInventoryUtil.isBundleBackedSlot(slot)
                && stackKey(slot.getStack()).equals(signature) && slot.id != 45);
        if (stackKey(mc.player.getOffHandStack()).equals(signature)) {
            count += mc.player.getOffHandStack().getCount();
        }
        return count;
    }

    private String stackKey(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }

        ItemStack copy = stack.copyWithCount(1);

        return Registries.ITEM.getId(copy.getItem()).toString()
                + "|"
                + copy.getComponentChanges().toString();
    }

    private float getScaledMouseX() {
        return (float) (mc.mouse.getX() * mc.getWindow().getScaledWidth() / mc.getWindow().getWidth());
    }

    private float getScaledMouseY() {
        return (float) (mc.mouse.getY() * mc.getWindow().getScaledHeight() / mc.getWindow().getHeight());
    }

    private int getHoverIndex(float mouseX, float mouseY, float centerX, float centerY, float innerRadius, float outerRadius, int count) {
        float dx = mouseX - centerX;
        float dy = mouseY - centerY;
        float distanceFromCenter = (float) Math.sqrt(dx * dx + dy * dy);
        if (distanceFromCenter < 18.0F) {
            return -1;
        }

        float angle = (float) Math.atan2(dy, dx);
        float segment = (float) Math.PI * 2.0F / count;
        float start = -((float) Math.PI / 2.0F) - segment / 2.0F;
        while (angle < start) {
            angle += (float) Math.PI * 2.0F;
        }
        int index = (int) Math.floor((angle - start) / segment);
        return Math.floorMod(index, count);
    }

    private float getSegmentCenterAngle(int index, int count) {
        float segment = (float) Math.PI * 2.0F / count;
        return -((float) Math.PI / 2.0F) + index * segment;
    }

    private Predicate<ItemStack> getItemMatcher(String itemType) {
        return switch (itemType) {
            case "Shield" -> stack -> stack.isOf(Items.SHIELD);
            case "Golden Apple" -> stack -> stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE);
            case "Player Head" -> stack -> stack.isOf(Items.PLAYER_HEAD);
            case "Firework Rocket" -> stack -> stack.isOf(Items.FIREWORK_ROCKET);
            case "Totem of Undying" -> stack -> stack.isOf(Items.TOTEM_OF_UNDYING);
            case "Food" -> stack -> stack.get(DataComponentTypes.FOOD) != null;
            default -> stack -> false;
        };
    }

    private int foodValue(ItemStack stack) {
        FoodComponent food = stack.get(DataComponentTypes.FOOD);
        return food == null ? 0 : Math.round(food.nutrition() * food.saturation());
    }

    private record WheelEntry(ItemStack displayStack, int totalCount, String signature) {
    }
}
