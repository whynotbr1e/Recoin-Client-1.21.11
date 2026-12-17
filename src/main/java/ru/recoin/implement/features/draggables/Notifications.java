package ru.recoin.implement.features.draggables;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityEquipmentUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import ru.recoin.implement.features.modules.combat.AutoTotem;
import java.util.Locale;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.ColorHelper;
import ru.recoin.api.feature.draggable.AbstractDraggable;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class Notifications extends AbstractDraggable {
    private static final float CLASSIC_HEIGHT = 9.5F;
    private static final float CLASSIC_LINE_HEIGHT = 6.0F;
    private static final float CLASSIC_GAP = 2.0F;
    private static final float CLASSIC_TEXT_INSET = 11.0F;
    private static final int CLASSIC_SUCCESS = 0xFF24C87A;
    private static final int CLASSIC_FAILURE = 0xFFFF555F;
    private static final float CARD_HEIGHT = 11.5F;
    private static final float CARD_GAP = 3.0F;
    private static final float LINE_HEIGHT = 8.0F;
    private static final float STATUS = 7.5F;
    private static final float ICON = 5.0F;
    private static final float SUBTITLE_GAP = 3.0F;
    private static final String PREVIEW_TEXT = "Это уведомление, для того чтобы настроить нажми ПКМ";
    private static final String CLASSIC_PREVIEW_TEXT = "Это уведомление, кликни на меня для настройки";
    private static final int POTION_WARNING_TICKS = 10 * 20;
    private static final Map<RegistryEntry<StatusEffect>, String> TRACKED_EFFECTS = Map.of(
            StatusEffects.STRENGTH, "Сила",
            StatusEffects.SPEED, "Скорость",
            StatusEffects.INVISIBILITY, "Невидимость",
            StatusEffects.FIRE_RESISTANCE, "Огнестойкость",
            StatusEffects.ABSORPTION, "Поглощение"
    );

    public static Notifications getInstance() {
        return Instance.getDraggable(Notifications.class);
    }

    protected final List<Notification> list = new ArrayList<>();
    private final List<Stack> stacks = new ArrayList<>();
    private final HashSet<RegistryEntry<StatusEffect>> warnedEffects = new HashSet<>();
    private final Map<String, Item> warnedDurability = new HashMap<>();
    private final Map<UUID, ItemStack> recentTotems = new HashMap<>();
    private final Map<PlayerEntity, Integer> totemPopCounts = new HashMap<>();
    private final Map<Integer, ContainerComponent> lastKnownContainers = new HashMap<>();
    private final PendingModuleSwitch enabledModuleSwitches = new PendingModuleSwitch(true);
    private final PendingModuleSwitch disabledModuleSwitches = new PendingModuleSwitch(false);

    public Notifications() {
        super("Notifications", 0, 50, 100, 22, true, 0.78F);
    }

    protected Notifications(String name, int x, int y, int width, int height, boolean canDrag) {
        super(name, x, y, width, height, canDrag);
    }

    @Override
    public boolean canDragX() {
        return false;
    }

    @Override
    public void tick() {
        flushModuleSwitches();
        list.forEach(notif -> {
            if (System.currentTimeMillis() > notif.removeTime || (notif.text.getString().contains(PREVIEW_TEXT) && !PlayerIntersectionUtil.isChat(mc.currentScreen))) {
                notif.anim.setDirection(Direction.BACKWARDS);
            }
        });
        list.removeIf(notif -> notif.anim.isFinished(Direction.BACKWARDS));
        updatePotionWarnings();
        updateDurabilityWarnings();
        updateTotemSnapshots();
        while (!stacks.isEmpty()) {
            addTextIfNotEmpty(TypePickUp.INVENTORY, "Подобраны предметы: ");
            addTextIfNotEmpty(TypePickUp.SHULKER_INVENTORY, "Добавлено в шалкер: ");
            addTextIfNotEmpty(TypePickUp.SHULKER, "Подобран шалкер с предметами: ");
        }
    }

    private void updatePotionWarnings() {
        if (mc.player == null || mc.world == null
                || !Hud.getInstance().notificationSettings.isSelected("Potion Expire")) {
            warnedEffects.clear();
            return;
        }

        for (Map.Entry<RegistryEntry<StatusEffect>, String> tracked : TRACKED_EFFECTS.entrySet()) {
            RegistryEntry<StatusEffect> effect = tracked.getKey();
            StatusEffectInstance instance = mc.player.getStatusEffect(effect);
            if (instance == null || instance.isInfinite()) {
                warnedEffects.remove(effect);
                continue;
            }

            int duration = instance.getDuration();
            if (duration > POTION_WARNING_TICKS) {
                warnedEffects.remove(effect);
            } else if (duration > 0 && warnedEffects.add(effect)) {
                addList(Text.literal(tracked.getValue() + " закончится через 10 секунд"), 3000);
            }
        }
    }

    private void updateDurabilityWarnings() {
        if (mc.player == null || !Hud.getInstance().notificationSettings.isSelected("Low Durability")) {
            warnedDurability.clear();
            return;
        }
        checkDurability("head", mc.player.getEquippedStack(EquipmentSlot.HEAD));
        checkDurability("chest", mc.player.getEquippedStack(EquipmentSlot.CHEST));
        checkDurability("legs", mc.player.getEquippedStack(EquipmentSlot.LEGS));
        checkDurability("feet", mc.player.getEquippedStack(EquipmentSlot.FEET));
        checkDurability("main", mc.player.getMainHandStack());
        checkDurability("off", mc.player.getOffHandStack());
    }

    private void checkDurability(String slot, ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isDamageable()) {
            warnedDurability.remove(slot);
            return;
        }
        int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamage());
        float fraction = remaining / (float) Math.max(1, stack.getMaxDamage());
        if (fraction > 0.15F) {
            warnedDurability.remove(slot);
            return;
        }
        if (warnedDurability.put(slot, stack.getItem()) != stack.getItem()) {
            int percent = Math.max(0, Math.round(fraction * 100.0F));
            addIconList(Text.literal("Низкая прочность: ").append(coloredName(stack))
                    .append(Text.literal(" (" + percent + "%)")), 5000, "\uE07E", 0xFFFF4D57);
        }
    }
    @Override
    public void packet(PacketEvent e) {
        var packet = e.getPacket();
        mc.execute(() -> handlePacket(packet));
    }

    private void handlePacket(net.minecraft.network.packet.Packet<?> packet) {
        if (!PlayerIntersectionUtil.nullCheck()) {
            switch (packet) {
                case EntityEquipmentUpdateS2CPacket equipment -> {
                    if (mc.world != null && mc.world.getEntityById(equipment.getEntityId()) instanceof PlayerEntity player) {
                        for (var pair : equipment.getEquipmentList()) {
                            ItemStack stack = pair.getSecond();
                            if (stack != null && !stack.isEmpty() && (stack.isOf(Items.TOTEM_OF_UNDYING) || isTalisman(stack))) {
                                recentTotems.put(player.getUuid(), stack.copyWithCount(1));
                            }
                        }
                    }
                }
                case EntityStatusS2CPacket status when Hud.getInstance().notificationSettings.isSelected("Totem Pop") && status.getStatus() == 35 -> {
                    if (status.getEntity(mc.world) instanceof PlayerEntity player) {
                        ItemStack usedStack = findTotemStack(player);
                        int count = totemPopCounts.merge(player, 1, Integer::sum);
                        MutableText text = Text.literal(player.getName().getString()).append(" потерял тотем");
                        if (isEnchantedTotem(usedStack)) {
                            text.append(Text.literal(" ✔").formatted(Formatting.GREEN));
                        }
                        text.append(" x" + count);

                        recentTotems.remove(player.getUuid());
                        addList(text, 3000, usedStack.isEmpty()
                                ? Items.TOTEM_OF_UNDYING.getDefaultStack() : usedStack.copyWithCount(1));
                    }
                }
                case ItemPickupAnimationS2CPacket item when Hud.getInstance().notificationSettings.isSelected("Item Pick Up")
                        && item.getCollectorEntityId() == Objects.requireNonNull(mc.player).getId()
                        && Objects.requireNonNull(mc.world).getEntityById(item.getEntityId()) instanceof ItemEntity entity -> {
                    ItemStack itemStack = entity.getStack();
                    if (itemStack == null || itemStack.isEmpty()) break;
                    ContainerComponent component = itemStack.get(DataComponentTypes.CONTAINER);
                    var bundle = itemStack.get(DataComponentTypes.BUNDLE_CONTENTS);
                    if (bundle != null && !bundle.isEmpty()) {
                        bundle.stream().forEach(stack -> {
                            if (!stack.isEmpty()) {
                                addPickupStack(TypePickUp.SHULKER, stack.getItem(), pickupName(stack), stack.getCount());
                            }
                        });
                    } else if (component == null) {
                        Text itemText = pickupName(itemStack);
                        if (itemText != null && !itemText.getString().isBlank()) {
                            addPickupStack(TypePickUp.INVENTORY, itemStack.getItem(), itemText, itemStack.getCount());
                        }
                    } else {
                        component.stream().forEach(stack -> {
                            if (!stack.isEmpty()) {
                                addPickupStack(TypePickUp.SHULKER, stack.getItem(), pickupName(stack), stack.getCount());
                            }
                        });
                    }
                }
                case ScreenHandlerSlotUpdateS2CPacket slot when Hud.getInstance().notificationSettings.isSelected("Item Pick Up") -> {
                    int slotId = slot.getSlot();
                    if (slot.getSyncId() != 0 || slotId < 0 || mc.player == null
                            || slotId >= mc.player.currentScreenHandler.slots.size()) {
                        break;
                    }

                    ContainerComponent updatedContainer = slot.getStack().get(DataComponentTypes.CONTAINER);
                    ContainerComponent currentContainer = lastKnownContainers.get(slotId);
                    if (currentContainer == null) {
                        currentContainer = mc.player.currentScreenHandler.getSlot(slotId).getStack().get(DataComponentTypes.CONTAINER);
                    }

                    if (updatedContainer != null) {
                        lastKnownContainers.put(slotId, updatedContainer);
                        if (currentContainer != null) {
                            Map<Item, Integer> currentCounts = new HashMap<>();
                            currentContainer.stream().forEach(s -> currentCounts.merge(s.getItem(), s.getCount(), Integer::sum));

                            Map<Item, Integer> updatedCounts = new HashMap<>();
                            Map<Item, Text> names = new HashMap<>();
                            updatedContainer.stream().forEach(s -> {
                                updatedCounts.merge(s.getItem(), s.getCount(), Integer::sum);
                                names.putIfAbsent(s.getItem(), pickupName(s));
                            });

                            updatedCounts.forEach((item, updatedCount) -> {
                                int oldCount = currentCounts.getOrDefault(item, 0);
                                int diff = updatedCount - oldCount;
                                if (diff > 0) {
                                    Text itemName = names.get(item);
                                    addPickupStack(TypePickUp.SHULKER_INVENTORY, item, itemName, diff);
                                }
                            });
                        }
                    } else {
                        lastKnownContainers.remove(slotId);
                    }
                }
                default -> {
                }
            }
        }
    }

    protected static MutableText coloredName(ItemStack stack) {
        MutableText name = stack.getName().copy();
        if (name.getStyle().getColor() != null) return name;
        return name.formatted(stack.getRarity().getFormatting());
    }

    private static Text pickupName(ItemStack stack) {
        MutableText name = coloredName(stack);
        if (!isDonationItem(stack)) return name;
        MutableText bold = Text.empty();
        name.visit((style, string) -> {
            bold.append(Text.literal(string).setStyle(style.withBold(true)));
            return Optional.empty();
        }, Style.EMPTY);
        return bold;
    }

    private static boolean isDonationItem(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (data != null && data.copyNbt().contains("don-item")) return true;
        String name = stack.getName().getString();
        return name.contains("★") || name.contains("✦");
    }

    private boolean isEnchantedTotem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        return AutoTotem.isEnchantedTotem(stack);
    }

    private boolean isTalisman(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        if (name.contains("талисман") || name.contains("talisman")) return true;
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            for (var line : lore.lines()) {
                String str = line.getString().toLowerCase(Locale.ROOT);
                if (str.contains("талисман") || str.contains("talisman")) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isCustomTotem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (isTalisman(stack)) return true;
        if (!stack.isOf(Items.TOTEM_OF_UNDYING)) return false;
        String name = stack.getName().getString().toLowerCase(Locale.ROOT).trim();
        return !name.equals("тотем бессмертия")
                && !name.equals("тотем")
                && !name.equals("totem of undying")
                && !name.equals("totem");
    }

    private void updateTotemSnapshots() {
        if (mc.world == null) {
            recentTotems.clear();
            totemPopCounts.clear();
            return;
        }
        for (PlayerEntity player : mc.world.getPlayers()) {
            ItemStack offHand = player.getOffHandStack();
            ItemStack mainHand = player.getMainHandStack();
            ItemStack best = ItemStack.EMPTY;
            if (isTalisman(offHand) || isCustomTotem(offHand)) {
                best = offHand;
            } else if (isTalisman(mainHand) || isCustomTotem(mainHand)) {
                best = mainHand;
            } else if (isEnchantedTotem(offHand)) {
                best = offHand;
            } else if (isEnchantedTotem(mainHand)) {
                best = mainHand;
            } else if (offHand.isOf(Items.TOTEM_OF_UNDYING)) {
                best = offHand;
            } else if (mainHand.isOf(Items.TOTEM_OF_UNDYING)) {
                best = mainHand;
            }
            if (!best.isEmpty()) {
                recentTotems.put(player.getUuid(), best.copyWithCount(1));
            }
        }
        recentTotems.keySet().removeIf(uuid -> mc.world.getPlayerByUuid(uuid) == null);
        totemPopCounts.keySet().removeIf(player -> mc.world.getPlayerByUuid(player.getUuid()) != player);
    }

    private ItemStack findTotemStack(PlayerEntity player) {
        ItemStack offHand = player.getOffHandStack();
        ItemStack mainHand = player.getMainHandStack();
        if (isTalisman(offHand) || isCustomTotem(offHand)) return offHand.copy();
        if (isTalisman(mainHand) || isCustomTotem(mainHand)) return mainHand.copy();
        if (isEnchantedTotem(offHand)) return offHand.copy();
        if (isEnchantedTotem(mainHand)) return mainHand.copy();
        if (offHand.isOf(Items.TOTEM_OF_UNDYING)) return offHand.copy();
        if (mainHand.isOf(Items.TOTEM_OF_UNDYING)) return mainHand.copy();
        ItemStack recent = recentTotems.get(player.getUuid());
        if (recent != null && !recent.isEmpty()) {
            return recent.copy();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void setScreen(SetScreenEvent e) {
        if (e.getScreen() instanceof ChatScreen) {
            addList(PREVIEW_TEXT, 99999999);
        }
    }

    @Override
    public void drawDraggable(DrawContext context) {
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        if (NursultanHud.active()) {
            drawClassic(context, matrix);
            return;
        }
        FontRenderer titleFont = HudKit.font(11);
        FontRenderer subtitleFont = HudKit.font(9);
        float pivotHeight = getHeight();
        float scale = getRenderedScale();
        float anchorOffset = scale > 0.0F
                ? (pivotHeight - Math.round(CARD_HEIGHT)) * (scale - 1.0F) / (2.0F * scale) : 0.0F;

        float widest = 60.0F;
        float totalHeight = 0.0F;
        for (Notification notification : list) {
            widest = Math.max(widest, cardWidth(titleFont, subtitleFont, notification));
            totalHeight += (cardHeight(notification) + CARD_GAP) * notification.anim.getOutput().floatValue();
        }
        setWidth(Math.max(1, Math.round(widest)));
        setHeight(Math.max(Math.round(CARD_HEIGHT), Math.round(totalHeight)));
        setX((window.getScaledWidth() - getWidth()) / 2);

        float offsetY = anchorOffset;
        for (Notification notification : list) {
            float anim = notification.anim.getOutput().floatValue();
            float width = cardWidth(titleFont, subtitleFont, notification);
            float height = cardHeight(notification);
            float startY = getY() + offsetY;
            float startX = getX() + (getWidth() - width) / 2;

            HudStyle.withAlpha(anim, () -> MathUtil.setAlpha(anim, () -> {
                HudKit.panel(matrix, startX, startY, width, height, 3.5F, 0, 0.0F);
                float boxX = startX + 2.0F;
                float boxY = startY + (CARD_HEIGHT - STATUS) * 0.5F;
                int tone = statusColor(notification);
                HudKit.rect(matrix, boxX, boxY, STATUS, STATUS, 2.0F, ColorUtil.multAlpha(tone, 0.08F));
                float centerX = boxX + STATUS * 0.5F;
                float centerY = boxY + STATUS * 0.5F;
                if (notification.switchState != null) {
                    boolean enabled = notification.switchState == SwitchState.ENABLED;
                    HudKit.iconCenter(context, enabled ? HudKit.CHECK_CIRCLE : HudKit.MINUS_CIRCLE, centerX, centerY, ICON, tone);
                } else if (notification.icon != null) {
                    HudStyle.icon(matrix, notification.icon, centerX - ICON * 0.5F, boxY, STATUS, tone);
                } else if (notification.effect != null) {
                    HudKit.effect(context, notification.effect, centerX - 2.75F, centerY - 2.75F, 5.5F);
                } else if (notification.stack != null) {
                    HudKit.item(context, notification.stack, centerX - 3.0F, centerY - 3.0F, 6.0F);
                } else {
                    HudKit.iconCenter(context, HudKit.BELL, centerX, centerY, ICON, tone);
                }

                float textX = boxX + STATUS + 3.5F;
                String subtitle = subtitle(notification);
                Text title = title(notification);
                String plain = titleLines(title).getFirst().getString();
                drawTitle(matrix, titleFont, title, textX - titleFont.getStringBounds(plain).x(),
                        HudStyle.textY(titleFont, plain, startY, CARD_HEIGHT));
                if (subtitle != null) {
                    float dividerX = textX + titleWidth(titleFont, title) + SUBTITLE_GAP;
                    HudKit.rect(matrix, dividerX, startY + (CARD_HEIGHT - 5.0F) * 0.5F, 0.5F, 5.0F, 0.0F, HudKit.TRACK);
                    HudStyle.text(matrix, subtitleFont, subtitle, dividerX + 0.5F + SUBTITLE_GAP, startY, CARD_HEIGHT, HudKit.MUTED);
                }
            }));
            offsetY += (height + CARD_GAP) * anim;
        }
    }

    private final List<ClassicNotice> classicRows = new ArrayList<>();

    private void drawClassic(DrawContext context, MatrixStack matrix) {
        FontRenderer font = HudKit.font(8);
        FontRenderer bold = Fonts.getSize(8, Fonts.Type.INTER_BOLD);
        List<ClassicNotice> notices = classicRows;
        notices.clear();
        float width = 32.0F;
        float height = 0.0F;
        float scale = getRenderedScale();
        float anchor = scale > 0.0F ? (getHeight() - Math.round(CLASSIC_HEIGHT)) * (scale - 1.0F) / (2.0F * scale) : 0.0F;
        for (Notification notification : list) {
            float progress = HudStyle.clamp01(notification.anim.getOutput().floatValue());
            if (progress <= 0.0F) continue;
            boolean preview = notification.text.getString().equals(PREVIEW_TEXT);
            Text title = preview ? Text.literal(CLASSIC_PREVIEW_TEXT) : title(notification);
            List<MutableText> lines = titleLines(title);
            float cardWidth = CLASSIC_TEXT_INSET + titleWidth(font, bold, lines) + 3.0F;
            float cardHeight = CLASSIC_HEIGHT + (lines.size() - 1) * CLASSIC_LINE_HEIGHT;
            notices.add(new ClassicNotice(notification, lines, cardWidth, cardHeight, progress, preview));
            width = Math.max(width, cardWidth);
            height += (cardHeight + CLASSIC_GAP + (preview ? 3.0F : 0.0F)) * progress;
        }
        setWidth((int) Math.ceil(width));
        setHeight((int) Math.ceil(Math.max(CLASSIC_HEIGHT, height)));
        setX((window.getScaledWidth() - getWidth()) / 2);

        float top = getY() + anchor;
        for (ClassicNotice notice : notices) {
            float x = getX() + (getWidth() - notice.width()) * 0.5F;
            float y = top - (1.0F - notice.progress()) * 3.0F;
            HudStyle.withAlpha(notice.progress(), () -> {
                NursultanHud.panel(matrix, x, y, notice.width(), notice.height(), 2.0F);
                drawClassicIcon(context, matrix, notice, x + 5.5F, y + CLASSIC_HEIGHT * 0.5F);
                drawTitle(matrix, font, bold, notice.lines(), x + CLASSIC_TEXT_INSET,
                        HudStyle.textY(font, "", y, CLASSIC_HEIGHT), CLASSIC_LINE_HEIGHT);
                if (notice.preview()) drawPreviewPointer(matrix, x + notice.width() * 0.5F, y + notice.height());
            });
            top += (notice.height() + CLASSIC_GAP + (notice.preview() ? 3.0F : 0.0F)) * notice.progress();
        }
        notices.clear();
    }

    private void drawClassicIcon(DrawContext context, MatrixStack matrix, ClassicNotice notice, float x, float y) {
        Notification notification = notice.notification();
        if (notice.preview() || notification.switchState == SwitchState.ENABLED) {
            HudKit.iconCenter(context, HudKit.CHECK_CIRCLE, x, y, 5.25F, CLASSIC_SUCCESS);
        } else if (notification.switchState == SwitchState.DISABLED) {
            HudKit.iconCenter(context, HudKit.MINUS_CIRCLE, x, y, 5.25F, CLASSIC_FAILURE);
        } else if (notification.icon != null) {
            HudStyle.icon(matrix, notification.icon, x - 2.5F, y - 2.5F, 5.0F, statusColor(notification));
        } else if (notification.effect != null) {
            HudKit.effect(context, notification.effect, x - 2.5F, y - 2.5F, 5.0F);
        } else if (notification.stack != null) {
            HudKit.item(context, notification.stack, x - 2.5F, y - 2.5F, 5.0F);
        } else {
            HudKit.iconCenter(context, HudKit.BELL, x, y, 5.25F, NursultanHud.ACCENT);
        }
    }

    private static void drawPreviewPointer(MatrixStack matrix, float x, float y) {
        HudKit.rect(matrix, x - 1.5F, y, 3.0F, 1.0F, 0.0F, NursultanHud.TEXT);
        HudKit.rect(matrix, x - 1.0F, y + 1.0F, 2.0F, 1.0F, 0.0F, NursultanHud.TEXT);
        HudKit.rect(matrix, x - 0.5F, y + 2.0F, 1.0F, 1.0F, 0.0F, NursultanHud.TEXT);
    }

    private record ClassicNotice(Notification notification, List<MutableText> lines, float width, float height,
                                 float progress, boolean preview) {}

    private float cardWidth(FontRenderer titleFont, FontRenderer subtitleFont, Notification notification) {
        float text = titleWidth(titleFont, title(notification));
        String subtitle = subtitle(notification);
        if (subtitle != null) text += SUBTITLE_GAP * 2.0F + 0.5F + HudKit.width(subtitleFont, subtitle);
        return 2.0F + STATUS + 3.5F + text + 4.5F;
    }

    private void drawTitle(MatrixStack matrix, FontRenderer titleFont, Text title, float x, float y) {
        drawTitle(matrix, titleFont, Fonts.getSize(11, Fonts.Type.INTER_BOLD), titleLines(title), x, y, LINE_HEIGHT);
    }

    private void drawTitle(MatrixStack matrix, FontRenderer titleFont, FontRenderer bold, List<MutableText> lines,
                           float x, float y, float lineHeight) {
        for (int i = 0; i < lines.size(); i++) {
            float[] cursor = {x};
            float lineY = y + i * lineHeight;
            lines.get(i).visit((style, string) -> {
                FontRenderer font = style.isBold() ? bold : titleFont;
                font.drawText(matrix, Text.literal(string).setStyle(style), cursor[0], lineY);
                cursor[0] += font.getStringWidth(string);
                return Optional.empty();
            }, Style.EMPTY);
        }
    }

    private float titleWidth(FontRenderer titleFont, Text title) {
        return titleWidth(titleFont, Fonts.getSize(11, Fonts.Type.INTER_BOLD), titleLines(title));
    }

    private float titleWidth(FontRenderer titleFont, FontRenderer bold, List<MutableText> lines) {
        float widest = 0.0F;
        for (MutableText line : lines) {
            float[] width = {0.0F};
            line.visit((style, string) -> {
                width[0] += (style.isBold() ? bold : titleFont).getStringWidth(string);
                return Optional.empty();
            }, Style.EMPTY);
            widest = Math.max(widest, width[0]);
        }
        return widest;
    }

    private List<MutableText> titleLines(Text title) {
        List<MutableText> lines = new ArrayList<>();
        lines.add(Text.empty());
        title.visit((style, string) -> {
            if (string.indexOf('\n') < 0) {
                lines.getLast().append(Text.literal(string).setStyle(style));
                return Optional.empty();
            }
            String[] parts = string.split("\n", -1);
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) lines.add(Text.empty());
                lines.getLast().append(Text.literal(parts[i]).setStyle(style));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return lines;
    }

    private float cardHeight(Notification notification) {
        String text = notification.text.getString();
        int breaks = 0;
        for (int i = text.indexOf('\n'); i >= 0; i = text.indexOf('\n', i + 1)) breaks++;
        return CARD_HEIGHT + breaks * LINE_HEIGHT;
    }

    private Text title(Notification notification) {
        if (notification.switchState == null) return notification.text;
        boolean russian = Hud.getInstance().isRussianLanguage();
        boolean enabled = notification.switchState == SwitchState.ENABLED;
        String state = russian ? (enabled ? " включён" : " выключен") : (enabled ? " enabled" : " disabled");
        return Text.empty().append(notification.text).append(Text.literal(state));
    }

    private String subtitle(Notification notification) {
        if (notification.switchState == null) return null;
        boolean russian = Hud.getInstance().isRussianLanguage();
        boolean enabled = notification.switchState == SwitchState.ENABLED;
        if (russian) return enabled ? "Модуль активирован" : "Модуль деактивирован";
        return enabled ? "Module activated" : "Module deactivated";
    }

    private int statusColor(Notification notification) {
        if (notification.switchState == SwitchState.DISABLED) return HudKit.DANGER;
        if (notification.switchState == null && notification.icon != null && notification.iconColor != 0) {
            return notification.iconColor;
        }
        return HudKit.accent();
    }

    private void addPickupStack(TypePickUp type, Item item, Text name, int count) {
        if (count <= 0 || item == null) return;
        for (int i = 0; i < stacks.size(); i++) {
            Stack existing = stacks.get(i);
            if (existing.type == type && existing.item == item) {
                stacks.set(i, new Stack(type, item, name, existing.count + count));
                return;
            }
        }
        stacks.add(new Stack(type, item, name, count));
    }

    private void addTextIfNotEmpty(TypePickUp type, String prefix) {
        List<Stack> matching = new ArrayList<>();
        for (int i = 0; i < stacks.size(); i++) {
            Stack stack = stacks.get(i);
            if (stack.type == type) {
                matching.add(stack);
                stacks.remove(i--);
            }
        }
        if (matching.isEmpty()) return;

        Map<Item, Stack> grouped = new java.util.LinkedHashMap<>();
        for (Stack s : matching) {
            grouped.merge(s.item, s, (existing, next) ->
                    new Stack(type, s.item, s.name, existing.count + next.count));
        }

        MutableText text = Text.empty();
        int index = 0;
        int total = grouped.size();
        for (Stack entry : grouped.values()) {
            MutableText itemText = Text.empty().append(entry.name);
            if (entry.count > 1) {
                itemText.append(Formatting.RESET + " [" + Formatting.RED + entry.count + Formatting.GRAY + "x" + Formatting.RESET + "]");
            }
            text.append(itemText);
            if (text.getString().length() > 150) break;
            if (++index < total) text.append(" ,  ");
        }

        if (!text.equals(Text.empty())) {
            for (int i = 0; i < list.size(); i++) {
                Notification n = list.get(i);
                if (n.text.getString().startsWith(prefix) && n.removeTime - System.currentTimeMillis() > 3000) {
                    MutableText combined = Text.empty().append(n.text).append(" ,  ").append(text);
                    list.set(i, new Notification(combined, n.anim, System.currentTimeMillis() + 8000,
                            n.stack, n.effect, n.switchState, n.icon, n.iconColor, System.currentTimeMillis()));
                    return;
                }
            }
            addList(Text.empty().append(prefix).append(text), 8000);
        }
    }

    public void addList(String text, long removeTime) {
        addList(Text.empty().append(text), removeTime, null, null);
    }

    public void addList(Text text, long removeTime) {
        addList(text, removeTime, null, null, getPotionExpireEffect(text));
    }

    public void addList(String text, long removeTime, SoundEvent sound) {
        addList(Text.empty().append(text), removeTime, sound);
    }

    public void addList(String text, long removeTime, Item item) {
        addList(Text.empty().append(text), removeTime, item);
    }

    public void addList(Text text, long removeTime, SoundEvent sound) {
        addList(text, removeTime, sound, null);
    }

    public void addList(Text text, long removeTime, Item item) {
        addList(text, removeTime, null, item);
    }

    public void addList(Text text, long removeTime, ItemStack stack) {
        addStackList(text, removeTime, null, stack, null, null, null, 0);
    }

    public void addList(Text text, long removeTime, SoundEvent sound, Item item) {
        addList(text, removeTime, sound, item, null);
    }

    public void addList(Text text, long removeTime, SoundEvent sound, Item item, RegistryEntry<StatusEffect> effect) {
        addList(text, removeTime, sound, item, effect, null);
    }

    public void addModuleSwitchList(Text text, long removeTime, SoundEvent sound, boolean enabled) {
        addList(text, removeTime, sound, null, null, enabled ? SwitchState.ENABLED : SwitchState.DISABLED, null, 0);
    }

    public void queueModuleSwitch(String moduleName, boolean enabled, SoundEvent sound) {
        queueModuleSwitch(moduleName, null, enabled, sound);
    }

    public void queueModuleSwitch(String moduleName, String icon, boolean enabled, SoundEvent sound) {
        if (!mc.isOnThread()) {
            mc.execute(() -> queueModuleSwitch(moduleName, icon, enabled, sound));
            return;
        }
        PendingModuleSwitch pending = enabled ? enabledModuleSwitches : disabledModuleSwitches;
        pending.names.add(moduleName);
        if (pending.icon == null) pending.icon = icon;
        if (pending.sound == null) pending.sound = sound;
        pending.flushAt = System.currentTimeMillis() + 30L;
    }

    private void flushModuleSwitches() {
        flushModuleSwitch(enabledModuleSwitches);
        flushModuleSwitch(disabledModuleSwitches);
    }

    private void flushModuleSwitch(PendingModuleSwitch pending) {
        if (pending.names.isEmpty() || System.currentTimeMillis() < pending.flushAt) return;

        MutableText text = Text.empty();
        int index = 0;
        for (String name : pending.names) {
            if (index++ > 0) text.append(Text.literal(", "));
            text.append(Text.literal(name));
        }
        addList(text, 2000, pending.sound, null, null,
                pending.enabled ? SwitchState.ENABLED : SwitchState.DISABLED, pending.icon, 0);
        pending.names.clear();
        pending.sound = null;
        pending.icon = null;
        pending.flushAt = 0L;
    }

    public void addIconList(Text text, long removeTime, String icon, int iconColor) {
        addList(text, removeTime, null, null, null, null, icon, iconColor);
    }

    private void addList(Text text, long removeTime, SoundEvent sound, Item item, RegistryEntry<StatusEffect> effect, SwitchState switchState) {
        addList(text, removeTime, sound, item, effect, switchState, null, 0);
    }

    private void addList(Text text, long removeTime, SoundEvent sound, Item item, RegistryEntry<StatusEffect> effect,
                         SwitchState switchState, String icon, int iconColor) {
        addStackList(text, removeTime, sound, item == null ? null : item.getDefaultStack(), effect, switchState, icon, iconColor);
    }

    private void addStackList(Text text, long removeTime, SoundEvent sound, ItemStack stack, RegistryEntry<StatusEffect> effect,
                              SwitchState switchState, String icon, int iconColor) {
        if (!mc.isOnThread()) {
            mc.execute(() -> addStackList(text, removeTime, sound, stack, effect, switchState, icon, iconColor));
            return;
        }
        list.add(new Notification(text, new DecelerateAnimation().setMs(300).setValue(1),
                System.currentTimeMillis() + removeTime, stack == null ? null : stack.copyWithCount(1),
                effect, switchState, icon, iconColor, System.currentTimeMillis()));
        if (list.size() > 12) list.removeFirst();
        list.sort(Comparator.comparingDouble(notif -> -notif.removeTime));
        if (sound != null) SoundManager.playSound(sound);
    }

    public void clear() {
        list.clear();
        stacks.clear();
        warnedEffects.clear();
        warnedDurability.clear();
        recentTotems.clear();
        totemPopCounts.clear();
        lastKnownContainers.clear();
    }

    private static final class PendingModuleSwitch {
        private final boolean enabled;
        private final LinkedHashSet<String> names = new LinkedHashSet<>();
        private SoundEvent sound;
        private String icon;
        private long flushAt;

        private PendingModuleSwitch(boolean enabled) {
            this.enabled = enabled;
        }
    }

    private RegistryEntry<StatusEffect> getPotionExpireEffect(Text text) {
        if (text == null) return null;
        String value = text.getString();
        if (value.isEmpty() || !value.contains("10")) return null;
        for (Map.Entry<RegistryEntry<StatusEffect>, String> entry : TRACKED_EFFECTS.entrySet()) {
            if (value.contains(entry.getValue())) return entry.getKey();
        }
        return null;
    }

    public record Notification(Text text, Animation anim, long removeTime, ItemStack stack,
                               RegistryEntry<StatusEffect> effect, SwitchState switchState,
                               String icon, int iconColor, long createdAt) {
    }

    public enum SwitchState {
        ENABLED,
        DISABLED
    }

    public record Stack(TypePickUp type, Item item, Text name, int count) {
    }

    public enum TypePickUp {
        INVENTORY, SHULKER, SHULKER_INVENTORY
    }
}
