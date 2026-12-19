package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.inventory.Inventory;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.TrappedChestBlock;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Formatting;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.pathing.goals.GoalNear;
import ru.recoin.implement.features.modules.misc.AutoSell;
import net.minecraft.item.Items;
import net.minecraft.item.PotionItem;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.GroupSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.auction.AuctionPriceParser;
import ru.recoin.common.util.auction.AuctionListingUtil;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.chat.ChatCommandEvent;
import ru.recoin.implement.events.container.DrawSlotsEvent;
import ru.recoin.implement.events.container.HandledScreenEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import net.minecraft.component.type.LoreComponent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class AuctionHelper extends Module {
    static final long AUTO_SELL_AUCTION_RETRY_MS = 2_500L;
    public static final int QUICK_BUY_ARMOR_DURABILITY = 85;
    private static final String CRUSHER_SWORD_NAME = "Меч Крушителя";
    private static final Comparator<AuctionItem> BY_LOT_PRICE = Comparator.comparingLong(AuctionItem::totalPrice)
            .thenComparingDouble(AuctionItem::unitPrice)
            .thenComparing(Comparator.comparingInt(AuctionItem::armorDurability).reversed())
            .thenComparingInt(AuctionItem::slotId);
    private static final Comparator<AuctionItem> BY_UNIT_PRICE = Comparator.comparingDouble(AuctionItem::unitPrice)
            .thenComparing(BY_LOT_PRICE);
    private static final Pattern ANARCHY_TITLE = Pattern.compile("(?iu)(?:анархия|anarchy)\\s*[-#№:]?\\s*(\\d{1,3})");
    private static final Pattern FORMAT_CODES = Pattern.compile("§[0-9a-fk-orxX]");
    private static final Pattern NON_ASCII_DIGITS = Pattern.compile("[^0-9]");
    static final Pattern AUCTION_WAIT_PATTERN = Pattern.compile(
            "подождите\\D{0,16}(\\d+)\\s*сек",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    static final Pattern SCOREBOARD_BALANCE_PATTERN = Pattern.compile(
            "(?i)(?:монет|баланс|coins|money|\\$)[^0-9]*([0-9][0-9 ,._]*)");
    static final Pattern SCOREBOARD_DIGITS_PATTERN = Pattern.compile("[0-9][0-9 ,._]*");

    public static AuctionHelper getInstance() {
        return Instance.get(AuctionHelper.class);
    }

    String title = "";
    List<AuctionItem> pageItems = new ArrayList<>();
    double averageEffectivePrice = 0.0D;
    double minEffectivePrice = Double.MAX_VALUE;
    HandledScreen<?> lastAnalyzedScreen;
    long lastAnalyzedSignature = Long.MIN_VALUE;
    long cachedScoreboardBalance = Long.MAX_VALUE;
    long lastBalanceCheckTime = 0L;
    boolean isScanningPage = false;

    boolean wasPressed = false;
    boolean averageSellWasPressed = false;

    BindSetting searchKey = new BindSetting("Search Key", "Key to search item in hand on AH");
    BindSetting averageSellKey = new BindSetting("Продажа по ср.цене", "Продаёт предмет в руке по средней цене первых пяти страниц");
    BooleanSetting bypassFunTime = new BooleanSetting("Обход Funtime", "Использовать увеличенные задержки для обхода проверок FunTime")
            .setValue(false);

    BooleanSetting purchaseSound = new BooleanSetting("Звук при покупке", "Apple Pay после успешной покупки на аукционе")
            .setValue(true);
    long lastPurchaseSound;
    AverageSellState averageSellState = AverageSellState.IDLE;
    ItemStack averageSellStack = ItemStack.EMPTY;
    Set<Long> averagePageSignatures = new HashSet<>();
    double averagePriceSum;
    int averagePriceCount;
    int averagePages;
    long averageNextActionAt;
    long averagePageDeadline;
    long averageStartedAt;
    long averageLastSeenAuction;
    boolean averageAuctionOpened;
    long averageScanDeadline;
    String averagePendingCommand;
    private record PriceCacheEntry(double unitPrice, long timestamp) {}
    private final Map<String, PriceCacheEntry> averagePriceCache = new HashMap<>();

    private String getAveragePriceCacheKey(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        ItemStack comparable = stack.copy();
        comparable.remove(DataComponentTypes.TRIM);
        return resolveSearchName(stack) + "|" + comparable.getComponents();
    }

    boolean autoSellActive;
    AutoSellState autoSellState = AutoSellState.IDLE;
    long autoSellNextActionAt;
    BlockPos autoSellContainerPos;
    boolean autoSellAllContainers;
    int autoSellHotbarSlot;
    ItemStack autoSellOnlyItem = ItemStack.EMPTY;
    long autoSellRevenue;
    long autoSellLastSellPrice;
    int autoSellSoldLots;
    final List<BlockPos> autoSellContainers = new ArrayList<>();
    final List<ItemStack> autoSellRejectedItems = new ArrayList<>();
    int autoSellContainerIndex;
    int autoSellResourceAnarchy;
    int autoSellSaleAnarchy;
    int autoSellTrashAnarchy;
    boolean autoSellNeedNextContainer;
    boolean autoSellReopenCurrentContainer;
    boolean autoSellSourcesExhausted;
    boolean autoSellFinishAfterTrash;
    boolean autoSellSaleSwitchIssued;
    boolean autoSellRetrySwitchPending;
    boolean autoSellContainerInteractSent;
    long autoSellAuctionReadyAt;
    long autoSellContainerOpenStartedAt;
    Angle autoSellContainerAngle;
    AutoSell.Pacing autoSellPacing;
    GoalNear autoSellGoal;
    IBaritone autoSellBaritone;
    boolean previousBaritoneBreak;
    boolean previousBaritonePlace;
    long autoSellRelistPrice;
    long autoSellFirstListed;
    ItemStack pendingAutoSellStack = ItemStack.EMPTY;
    int pendingAutoSellCount;

    BooleanSetting calculator = new BooleanSetting("Калькулятор", "Вычислять выражения в /ah sell")
            .setValue(true);
    BooleanSetting considerBalance = new BooleanSetting("Учитывать баланс", "Подсвечивать только доступные по балансу лоты")
            .setValue(false);

    ValueSetting minimumDurability = new ValueSetting("Minimum Durability", "Hide damageable items below this durability percentage")
            .setValue(0.0F).range(0.0F, 100.0F).step(1.0F);
    BooleanSetting enchantedOnly = new BooleanSetting("Enchanted Only", "Hide items without enchantments")
            .setValue(false);
    BooleanSetting knockbackSwords = new BooleanSetting("Knockback II Swords", "Highlight the cheapest swords with Knockback II")
            .setValue(false);
    SelectSetting countMode = new SelectSetting("Count Mode", "Exact or minimum stack size")
            .value("Exact", "Minimum").selected("Exact");
    ValueSetting countValue = new ValueSetting("Count", "Required item count")
            .setValue(1.0F).range(1.0F, 64.0F).step(1.0F);
    GroupSetting countGroup = new GroupSetting("Count Filter", "Filter auction lots by item count")
            .settings(countMode, countValue).setValue(false);

    MultiSelectSetting armorEnchants = new MultiSelectSetting("Чары", "Показывать только броню с выбранными чарами")
            .value("Защита 5", "Прочность 5", "Починка", "Шипы");

    BooleanSetting armorNoDurability = new BooleanSetting("Без повреждений", "Скрывать поврежденную броню")
            .setValue(false);
    GroupSetting armorGroup = new GroupSetting("Броня", "Фильтр чар на броне", false)
            .settings(armorEnchants, armorNoDurability);

    MultiSelectSetting maceEnchants = new MultiSelectSetting("Чары булавы", "Показывать только булавы с выбранными чарами")
            .value("Пробитие 3", "Плотность 5");
    GroupSetting maceGroup = new GroupSetting("Булава", "Фильтр чар на булаве", false)
            .settings(maceEnchants);

    BooleanSetting noSilkTouch = new BooleanSetting("No Silk Touch", "Hide pickaxes without silk touch")
            .setValue(false)
            .visible(this::isPickaxeContext);

    BooleanSetting noLevel3 = new BooleanSetting("No Level 3", "Hide potions without level 3 effects")
            .setValue(false)
            .visible(this::isPotionContext);

    BooleanSetting noCombined = new BooleanSetting("No Combined", "Hide potions without strength + speed")
            .setValue(false)
            .visible(this::isPotionContext);

    public AuctionHelper() {
        super("AuctionHelper", "Auction Helper", ModuleCategory.RENDER);
        searchKey.setKey(GLFW.GLFW_KEY_UNKNOWN);
        averageSellKey.setKey(GLFW.GLFW_KEY_UNKNOWN);

        setup(searchKey, averageSellKey, bypassFunTime, purchaseSound, calculator, considerBalance,
                minimumDurability, enchantedOnly, knockbackSwords, countGroup, armorGroup, maceGroup,
                noSilkTouch, noLevel3, noCombined);

        ItemTooltipCallback.EVENT.register((stack, ctx, type, lines) -> appendPerUnitTooltip(stack, lines));
    }

    @EventHandler
    public void onChatCommand(ChatCommandEvent event) {
        if (!calculator.isValue() || event.getCommand() == null) {
            return;
        }

        String command = event.getCommand().trim();
        String prefix = "ah sell ";
        String normalized = command.startsWith("/") ? command.substring(1) : command;
        if (!normalized.regionMatches(true, 0, prefix, 0, prefix.length())) {
            return;
        }

        String expression = stripThousandsSeparators(normalized.substring(prefix.length()).trim());
        if (expression.isEmpty() || !hasOperator(expression) && !expression.matches("\\d+")) {
            return;
        }

        try {
            double value = new ExpressionParser(expression).parse();
            if (!Double.isFinite(value) || value > Long.MAX_VALUE || value < Long.MIN_VALUE) {
                return;
            }
            event.setCommand("ah sell " + Math.round(value));
        } catch (IllegalArgumentException ignored) {
        }
    }

    private static String stripThousandsSeparators(String expression) {
        return expression.replaceAll("(?<=\\d)[.,](?=\\d{3}(?!\\d))", "");
    }

    private static boolean hasOperator(String expression) {
        return expression.chars().anyMatch(ch -> ch == '+' || ch == '-' || ch == '*' || ch == '/');
    }

    public String getCalculatorPreview(String input) {
        if (!isState() || !calculator.isValue() || input == null) {
            return null;
        }

        String command = input.trim();
        String normalized = command.startsWith("/") ? command.substring(1) : command;
        String prefix = "ah sell ";
        if (!normalized.regionMatches(true, 0, prefix, 0, prefix.length())) {
            return null;
        }

        String expression = stripThousandsSeparators(normalized.substring(prefix.length()).trim());
        if (expression.isEmpty() || !hasOperator(expression)) {
            return null;
        }

        try {
            double value = new ExpressionParser(expression).parse();
            if (!Double.isFinite(value) || value > Long.MAX_VALUE || value < Long.MIN_VALUE) {
                return null;
            }
            return "= " + Math.round(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!(event.getPacket() instanceof GameMessageS2CPacket packet)) {
            return;
        }

        String message = packet.content().getString().toLowerCase();
        mc.execute(() -> handleChatMessage(message));
    }

    private void handleChatMessage(String message) {
        if (purchaseSound.isValue() && isPurchaseConfirmation(message)
                && System.currentTimeMillis() - lastPurchaseSound > 750L) {
            lastPurchaseSound = System.currentTimeMillis();
            SoundManager.playSound(SoundManager.APPLE_PAY, 1.0F, 1.0F);
        }

        mc.execute(() -> handleAutoSellMessage(message));

        if (averageSellState == AverageSellState.IDLE) {
            return;
        }
        if (message.contains("такого предмета")
                && (message.contains("не существует") || message.contains("не найден"))) {
            if (autoSellActive) {
                rejectCurrentAutoSellItem("предмет не существует на аукционе");
            } else {
                cancelAverageSell("§c[AH] Предмет не существует, поиск остановлен", false);
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player != null && mc.currentScreen == null) {
            if (!autoSellActive) handleAverageSellKey();
            processAutoSell();

        }

        if (mc.player != null && mc.currentScreen == null && searchKey.getKey() != GLFW.GLFW_KEY_UNKNOWN
                && !autoSellActive && averageSellState == AverageSellState.IDLE) {
            boolean isKeyDown = GLFW.glfwGetKey(mc.getWindow().getHandle(), searchKey.getKey()) == GLFW.GLFW_PRESS;

            if (isKeyDown) {
                if (!wasPressed) {
                    ItemStack handStack = mc.player.getMainHandStack();
                    if (!handStack.isEmpty()) {
                        String rawName = handStack.getName().getString();
                        String cleanedName = resolveSearchName(handStack);

                        if (!cleanedName.isEmpty()) {
                            clientMessage(Text.literal("§7Отправлено на поиск: §f" + cleanedName));
                            mc.player.networkHandler.sendChatCommand(getSearchCommand() + " " + cleanedName);
                        } else {
                            clientMessage(Text.literal("§cНе удалось очистить имя: §f" + rawName));
                        }
                    }
                    wasPressed = true;
                }
            } else {
                wasPressed = false;
            }
        }

        long now = System.currentTimeMillis();

        if (mc.currentScreen instanceof HandledScreen<?> screen) {
            title = screen.getTitle().getString();
            processAutoSellContainer(screen);
            if (isAuctionScreen(screen)) {
                averageLastSeenAuction = now;
                refreshPageAnalysis(screen);
                if (averageSellState != AverageSellState.IDLE) averageAuctionOpened = true;
                processAverageSell(screen);
                return;
            }
        }

        if (averageAuctionOpened && averageSellState != AverageSellState.IDLE
                && averageSellState != AverageSellState.FINALIZING
                && now - averageLastSeenAuction > 1_500L) {
            if (autoSellActive) {
                scheduleAutoSellAuctionRetry("аукцион закрылся", AUTO_SELL_AUCTION_RETRY_MS);
            } else {
                cancelAverageSell("§c[AH] Поиск средней цены отменён: аукцион закрыт", false);
            }
            reset();
            title = "";
            return;
        }

        if (averageSellState == AverageSellState.WAITING_AUCTION) {
            if (averagePendingCommand != null && now >= averageNextActionAt) {
                mc.player.networkHandler.sendChatCommand(averagePendingCommand);
                averagePendingCommand = null;
                averageStartedAt = now;
            }
            long timeout = useManualFunTimeBypass() ? 5_000L : 3_000L;
            if (!averageAuctionOpened && averagePendingCommand == null && now - averageStartedAt > timeout) {
                if (autoSellActive) {
                    scheduleAutoSellAuctionRetry("аукцион не открылся", AUTO_SELL_AUCTION_RETRY_MS);
                } else {
                    cancelAverageSell("§c[AH] Аукцион не открылся, поиск остановлен", false);
                }
            }
        } else if (averageSellState == AverageSellState.FINALIZING && now >= averageNextActionAt) {
            finishAverageSell();
        } else if (averageSellState != AverageSellState.IDLE
                && now - averageStartedAt > (useManualFunTimeBypass() ? 25_000L : 20_000L)) {
            if (autoSellActive) {
                scheduleAutoSellAuctionRetry("аукцион не ответил", AUTO_SELL_AUCTION_RETRY_MS);
            } else {
                cancelAverageSell("§c[AH] Не удалось обработать аукцион");
            }
        }

        reset();
        title = "";
    }

    private void handleAverageSellKey() {
        int key = averageSellKey.getKey();
        if (key == GLFW.GLFW_KEY_UNKNOWN) return;

        boolean down = GLFW.glfwGetKey(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
        if (down && !averageSellWasPressed && averageSellState == AverageSellState.IDLE) {
            startAverageSell();
        }
        averageSellWasPressed = down;
    }

    public void startAutoSell(boolean allContainers, int resourceAnarchy, int saleAnarchy, int trashAnarchy,
                              AutoSell.Pacing pacing) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (saleAnarchy <= 0 || trashAnarchy <= 0 || (allContainers && resourceAnarchy <= 0)) {
            log("§cAutoSell: проверь номера анархий в настройках");
            return;
        }

        clearAverageSell();
        autoSellPacing = pacing;
        autoSellRelistPrice = 0;
        autoSellFirstListed = 0;
        pendingAutoSellStack = ItemStack.EMPTY;
        autoSellAllContainers = allContainers;
        autoSellResourceAnarchy = resourceAnarchy;
        autoSellSaleAnarchy = saleAnarchy;
        autoSellTrashAnarchy = trashAnarchy;
        autoSellHotbarSlot = 0;
        autoSellOnlyItem = ItemStack.EMPTY;
        autoSellRevenue = 0L;
        autoSellLastSellPrice = 0L;
        autoSellSoldLots = 0;
        autoSellContainers.clear();
        autoSellRejectedItems.clear();
        autoSellContainerIndex = 0;
        autoSellContainerPos = null;
        autoSellNeedNextContainer = false;
        autoSellReopenCurrentContainer = false;
        autoSellSourcesExhausted = !allContainers;
        autoSellFinishAfterTrash = false;
        autoSellSaleSwitchIssued = false;
        autoSellRetrySwitchPending = false;
        autoSellContainerInteractSent = false;
        autoSellAuctionReadyAt = 0L;
        autoSellContainerOpenStartedAt = 0L;
        autoSellContainerAngle = null;

        autoSellActive = true;
        autoSellNextActionAt = System.currentTimeMillis();
        averageSellWasPressed = false;
        if (allContainers) {
            requestResourceAnarchy();
            log("§aAutoSell: перехожу на анархию ресурсов §f" + resourceAnarchy);
        } else {
            requestSaleAnarchy();
            log("§aAutoSell: перехожу на анархию продажи §f" + saleAnarchy);
        }
    }

    private void processAutoSell() {
        if (!autoSellActive || mc.player == null || mc.currentScreen != null) return;
        AutoSell ownerModule = AutoSell.getInstance();
        if (ownerModule != null && ownerModule.isCheckingStorage()) return;

        long now = System.currentTimeMillis();
        if (autoSellState == AutoSellState.WAITING_SELL_RESULT && !pendingAutoSellStack.isEmpty()) {
            if (countAutoSellStack(pendingAutoSellStack) < pendingAutoSellCount) {
                AutoSell owner = AutoSell.getInstance();
                if (owner != null) owner.recordListing(pendingAutoSellStack, autoSellLastSellPrice, autoSellFirstListed, now);
                pendingAutoSellStack = ItemStack.EMPTY;
                if (!autoSellOnlyItem.isEmpty()) {
                    stopAutoSell("§a[AutoSell] Лот перевыставлен");
                    return;
                }
                autoSellNextActionAt = now;
            } else if (now >= autoSellNextActionAt) {
                autoSellRejectedItems.add(pendingAutoSellStack);
                pendingAutoSellStack = ItemStack.EMPTY;
                log("§eAutoSell: сервер не подтвердил выставление, пропускаю предмет");
                autoSellState = AutoSellState.SELL_NEXT;
                autoSellNextActionAt = now;
            }
        }
        if (now < autoSellNextActionAt) return;

        if (autoSellState == AutoSellState.GOING_RESOURCE) {
            if (!isOnAnarchy(autoSellResourceAnarchy)) {
                sendAnarchy(autoSellResourceAnarchy);
                autoSellNextActionAt = now + 1_500L;
                return;
            }
            autoSellState = AutoSellState.RESOURCE_READY;
            autoSellNextActionAt = now;
            return;
        }

        if (autoSellState == AutoSellState.RESOURCE_READY) {
            if (!isOnAnarchy(autoSellResourceAnarchy)) {
                requestResourceAnarchy();
                return;
            }
            prepareResourceContainer();
            return;
        }

        if (autoSellState == AutoSellState.GOING_SALE) {
            if (!isOnAnarchy(autoSellSaleAnarchy)) {
                autoSellSaleSwitchIssued = true;
                sendAnarchy(autoSellSaleAnarchy);
                autoSellNextActionAt = now + 1_500L;
                return;
            }
            autoSellState = AutoSellState.SALE_READY;
            autoSellAuctionReadyAt = autoSellSaleSwitchIssued ? now + 10_000L : now;
            autoSellNextActionAt = autoSellAuctionReadyAt;
            if (autoSellSaleSwitchIssued) {
                log("§eAutoSell: жду 10 секунд до использования /ah");
            }
            return;
        }

        if (autoSellState == AutoSellState.SALE_READY) {
            autoSellState = AutoSellState.SELL_NEXT;
            autoSellNextActionAt = now;
            return;
        }

        if (autoSellState == AutoSellState.GOING_TRASH) {
            if (!isOnAnarchy(autoSellTrashAnarchy)) {
                sendAnarchy(autoSellTrashAnarchy);
                autoSellNextActionAt = now + 1_500L;
                return;
            }
            autoSellState = AutoSellState.TRASH_READY;
            autoSellNextActionAt = now + 1_500L;
            return;
        }

        if (autoSellState == AutoSellState.TRASH_READY) {
            BlockPos trash = findTrashContainer(12);
            if (trash == null) {
                log("§eAutoSell: не найден контейнер возле таблички «Мусор», повторяю поиск");
                autoSellNextActionAt = now + 2_000L;
                return;
            }
            autoSellContainerPos = trash;
            autoSellState = AutoSellState.OPENING_TRASH;
            openAutoSellContainer();
            return;
        }

        if (autoSellState == AutoSellState.OPENING_TRASH) {
            tryOpenAutoSellContainer();
            if (now - autoSellContainerOpenStartedAt > containerOpenTimeout()) {
                autoSellState = AutoSellState.TRASH_READY;
                autoSellNextActionAt = now + 1_000L;
                clearAutoSellContainerRotation();
                log("§eAutoSell: контейнер «Мусор» не открылся, повторяю");
            }
            return;
        }

        if (autoSellState == AutoSellState.OPENING_CONTAINER) {
            tryOpenAutoSellContainer();
            if (now - autoSellContainerOpenStartedAt > containerOpenTimeout()) {
                clearAutoSellContainerRotation();
                if (autoSellAllContainers && openNextAutoSellContainer()) {
                    log("§eAutoSell: контейнер недоступен, пропускаю");
                } else if (autoSellAllContainers) {
                    autoSellSourcesExhausted = true;
                    autoSellReopenCurrentContainer = false;
                    sellCollectedItemsOrFinish();
                } else {
                    stopAutoSell("§c[AutoSell] Контейнер не открылся");
                }
            }
            return;
        }

        if (autoSellState == AutoSellState.RETRY_AUCTION) {
            if (!isOnAnarchy(autoSellSaleAnarchy)) {
                sendAnarchy(autoSellSaleAnarchy);
                autoSellRetrySwitchPending = true;
                autoSellNextActionAt = now + 1_500L;
                return;
            }
            if (autoSellRetrySwitchPending) {
                autoSellRetrySwitchPending = false;
                autoSellAuctionReadyAt = Math.max(autoSellAuctionReadyAt, now + 10_000L);
            }
            if (now < autoSellAuctionReadyAt) {
                autoSellNextActionAt = autoSellAuctionReadyAt;
                return;
            }
            if (mc.player.getMainHandStack().isEmpty()) {
                autoSellState = AutoSellState.SELL_NEXT;
                autoSellNextActionAt = now;
                return;
            }
            autoSellState = AutoSellState.SELLING;
            startAverageSell();
            return;
        }

        if (autoSellState == AutoSellState.SELL_NEXT) {
            if (averageSellState != AverageSellState.IDLE) return;

            Slot slot = findNextAutoSellSlot();
            if (slot == null) {
                finishAutoSellBatch();
                return;
            }

            moveSlotToSelectedHotbar(slot);
            autoSellState = AutoSellState.SELLING;
            startAverageSell();
            return;
        }

        if (autoSellState == AutoSellState.WAITING_SELL_RESULT && averageSellState == AverageSellState.IDLE) {
            autoSellState = AutoSellState.SELL_NEXT;
            autoSellNextActionAt = now;
        }
    }

    private void processAutoSellContainer(HandledScreen<?> screen) {
        if (!autoSellActive || mc.player == null || (!autoSellContainerInteractSent
                && autoSellState != AutoSellState.LOOTING_CONTAINER && autoSellState != AutoSellState.DUMPING_TRASH)
                || !(screen.getScreenHandler() instanceof net.minecraft.screen.GenericContainerScreenHandler
                    || screen.getScreenHandler() instanceof net.minecraft.screen.ShulkerBoxScreenHandler)
                || isAuctionScreen(screen)) return;
        if (autoSellState == AutoSellState.OPENING_TRASH || autoSellState == AutoSellState.DUMPING_TRASH) {
            processTrashContainer(screen);
            return;
        }
        if (autoSellState != AutoSellState.OPENING_CONTAINER && autoSellState != AutoSellState.LOOTING_CONTAINER) return;

        long now = System.currentTimeMillis();
        if (now < autoSellNextActionAt) return;

        autoSellState = AutoSellState.LOOTING_CONTAINER;
        clearAutoSellContainerRotation();
        int containerSize = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        Slot source = null;
        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot != null && slot.hasStack()) {
                source = slot;
                break;
            }
        }

        if (source == null) {
            mc.player.closeHandledScreen();
            autoSellNeedNextContainer = true;
            autoSellReopenCurrentContainer = false;
            autoSellState = AutoSellState.RESOURCE_READY;
            autoSellNextActionAt = now;
            log("§7AutoSell: контейнер пуст, проверяю следующий");
            return;
        }

        if (mc.player.getInventory().getEmptySlot() == -1) {
            mc.player.closeHandledScreen();
            autoSellReopenCurrentContainer = true;
            autoSellNeedNextContainer = false;
            autoSellSourcesExhausted = false;
            requestSaleAnarchy();
            log("§7AutoSell: инвентарь заполнен, начинаю продажу");
            return;
        }

        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, source.id, 0,
                SlotActionType.QUICK_MOVE, mc.player);
        autoSellNextActionAt = now + autoSellPacing.loot();
    }

    private void processTrashContainer(HandledScreen<?> screen) {
        long now = System.currentTimeMillis();
        if (now < autoSellNextActionAt) return;

        autoSellState = AutoSellState.DUMPING_TRASH;
        clearAutoSellContainerRotation();
        for (Slot slot : screen.getScreenHandler().slots) {
            if (slot == null || !slot.hasStack() || slot.inventory != mc.player.getInventory()) continue;
            if (!isRejectedAutoSellItem(slot.getStack())) continue;

            mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slot.id, 0,
                    SlotActionType.QUICK_MOVE, mc.player);
            autoSellNextActionAt = now + autoSellPacing.loot();
            return;
        }

        mc.player.closeHandledScreen();
        autoSellRejectedItems.clear();
        autoSellContainerPos = null;
        if (autoSellFinishAfterTrash || autoSellSourcesExhausted || !autoSellAllContainers) {
            stopAutoSell("§a[AutoSell] Продажа завершена, непродаваемые предметы сложены в «Мусор»");
            return;
        }
        if (!autoSellReopenCurrentContainer && !autoSellNeedNextContainer) {
            autoSellNeedNextContainer = true;
        }
        requestResourceAnarchy();
    }

    private boolean isPurchaseConfirmation(String message) {
        if (message == null) return false;
        if (message.contains("у вас купили") || message.contains("у вас приобрели")) return false;
        return message.contains("вы успешно купили") || message.contains("вы приобрели")
                || message.contains("успешная покупка") || message.contains("успешно куплен")
                || message.contains("предмет куплен") || message.contains("товар куплен")
                || message.contains("успешно приобр") || message.contains("покупка совершена")
                || message.contains("you bought") || message.contains("purchase successful");
    }

    private void handleAutoSellMessage(String message) {
        boolean purchase = (message.contains("у вас купили") || message.contains("у вас приобрели"))
                && message.contains("/ah");
        long purchasedPrice = purchase ? extractPurchasedPrice(message) : 0;
        AutoSell owner = AutoSell.getInstance();
        if (purchase && owner != null && owner.isState()) owner.recordPurchase(purchasedPrice);
        long auctionWait = extractAuctionWaitMillis(message);
        if (owner != null && owner.isCheckingStorage() && !purchase) {
            if (auctionWait > 0 && (message.contains("аукцион") || message.contains("/ah"))) {
                owner.waitForAuction(auctionWait, System.currentTimeMillis());
            }
            return;
        }
        if (!autoSellActive) return;
        if (auctionWait > 0L && (message.contains("аукцион") || message.contains("/ah"))) {
            scheduleAutoSellAuctionRetry("сервер просит подождать", auctionWait);
            return;
        }
        if ((message.contains("аукцион") || message.contains("/ah"))
                && (message.contains("закрыт") || message.contains("недоступ")
                || message.contains("временно не работает"))) {
            scheduleAutoSellAuctionRetry("аукцион временно недоступен", AUTO_SELL_AUCTION_RETRY_MS);
            return;
        }

        if (autoSellLastSellPrice > 0L
                && autoSellState == AutoSellState.WAITING_SELL_RESULT
                && message.contains("слишком")
                && (message.contains("дорог") || message.contains("высок")
                || message.contains("больш"))) {
            pendingAutoSellStack = ItemStack.EMPTY;
            rejectCurrentAutoSellItem("сервер отклонил цену");
            return;
        }

        if (purchase) {
            autoSellRevenue += purchasedPrice;
            autoSellSoldLots++;
        }

        if (message.contains("не удалось выставить")
                || (message.contains("освободите") && (message.contains("хранилище") || message.contains("слот")))
                || message.contains("ah rent")) {
            pendingAutoSellStack = ItemStack.EMPTY;
            autoSellState = AutoSellState.WAITING_SLOT;
            autoSellNextActionAt = Long.MAX_VALUE;
            log("§eAutoSell: слоты аукциона заняты, жду покупку");
            return;
        }

        if (autoSellState == AutoSellState.WAITING_SLOT
                && (message.contains("у вас купили") || message.contains("у вас приобрели") || message.contains("купили"))
                && message.contains("/ah")) {
            autoSellHotbarSlot = 0;
            autoSellState = AutoSellState.SELL_NEXT;
            autoSellNextActionAt = System.currentTimeMillis() + autoSellPacing.sell();
            log("§aAutoSell: освободился слот, выставляю следующий лот");
        }
    }

    private long extractPurchasedPrice(String message) {
        if (message == null) return 0L;
        int dollar = message.lastIndexOf('$');
        String tail = dollar >= 0 ? message.substring(dollar + 1) : message;
        String digits = NON_ASCII_DIGITS.matcher(tail).replaceAll("");
        if (digits.isEmpty()) return 0L;
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private void requestResourceAnarchy() {
        autoSellState = AutoSellState.GOING_RESOURCE;
        autoSellNextActionAt = System.currentTimeMillis();
    }

    private void requestSaleAnarchy() {
        autoSellSaleSwitchIssued = !isOnAnarchy(autoSellSaleAnarchy);
        autoSellHotbarSlot = 0;
        autoSellState = AutoSellState.GOING_SALE;
        autoSellNextActionAt = System.currentTimeMillis();
    }

    private void requestTrashAnarchy(boolean finishAfterTrash) {
        autoSellFinishAfterTrash = finishAfterTrash;
        autoSellState = AutoSellState.GOING_TRASH;
        autoSellNextActionAt = System.currentTimeMillis();
    }

    private boolean isOnAnarchy(int anarchy) {
        if (anarchy <= 0) return false;
        if (ServerUtil.getAnarchy() == anarchy) return true;
        if (mc.world == null) return false;
        net.minecraft.scoreboard.ScoreboardObjective sidebar = mc.world.getScoreboard()
                .getObjectiveForSlot(net.minecraft.scoreboard.ScoreboardDisplaySlot.SIDEBAR);
        if (sidebar == null) return false;
        String title = Formatting.strip(sidebar.getDisplayName().getString());
        if (title == null) return false;
        java.util.regex.Matcher matcher = ANARCHY_TITLE.matcher(title);
        return matcher.find() && Integer.parseInt(matcher.group(1)) == anarchy;
    }

    public boolean isCurrentAnarchy(int anarchy) {
        return isOnAnarchy(anarchy);
    }

    public void startAutoSellRelist(ItemStack item, int saleAnarchy, int trashAnarchy, AutoSell.Pacing pacing,
                                   long previousPrice, long firstListed) {
        if (item == null || item.isEmpty()) return;
        startAutoSell(false, saleAnarchy, saleAnarchy, trashAnarchy, pacing);
        if (autoSellActive) {
            autoSellOnlyItem = item.copy();
            autoSellRelistPrice = previousPrice;
            autoSellFirstListed = firstListed;
        }
    }

    public boolean canPauseAutoSell() {
        return autoSellState == AutoSellState.WAITING_SLOT;
    }

    private void sendAnarchy(int anarchy) {
        if (mc.player != null && mc.player.networkHandler != null && anarchy > 0 && !isOnAnarchy(anarchy)) {
            mc.player.networkHandler.sendChatCommand("an" + anarchy);
        }
    }

    private void prepareResourceContainer() {
        if (autoSellContainers.isEmpty()) {
            autoSellContainers.addAll(findContainers(autoSellPacing.spooky() ? 16 : 8));
            autoSellContainerIndex = 0;
            autoSellContainerPos = autoSellContainers.isEmpty() ? null : autoSellContainers.getFirst();
            autoSellNeedNextContainer = false;
            if (autoSellContainerPos == null) {
                stopAutoSell("§c[AutoSell] На анархии ресурсов рядом не найден контейнер");
                return;
            }
        } else if (autoSellReopenCurrentContainer) {
            autoSellReopenCurrentContainer = false;
            if (autoSellContainerIndex < 0 || autoSellContainerIndex >= autoSellContainers.size()) {
                autoSellSourcesExhausted = true;
                sellCollectedItemsOrFinish();
                return;
            }
            autoSellContainerPos = autoSellContainers.get(autoSellContainerIndex);
        } else if (autoSellNeedNextContainer) {
            autoSellNeedNextContainer = false;
            if (!openNextAutoSellContainer()) {
                autoSellSourcesExhausted = true;
                autoSellContainerPos = null;
                sellCollectedItemsOrFinish();
                return;
            }
            return;
        }

        autoSellState = AutoSellState.OPENING_CONTAINER;
        openAutoSellContainer();
        log("§aAutoSell: открываю контейнер " + (autoSellContainerIndex + 1)
                + "/" + autoSellContainers.size());
    }

    private void finishAutoSellBatch() {
        if (!autoSellRejectedItems.isEmpty() && !autoSellPacing.spooky()) {
            requestTrashAnarchy(autoSellSourcesExhausted || !autoSellAllContainers);
            log("§eAutoSell: переношу непродаваемые предметы в «Мусор»");
            return;
        }
        if (autoSellAllContainers && !autoSellSourcesExhausted
                && mc.player.getInventory().getEmptySlot() != -1) {
            requestResourceAnarchy();
            return;
        }
        stopAutoSell("§a[AutoSell] Продажа завершена: предметов больше нет");
    }

    private void sellCollectedItemsOrFinish() {
        autoSellHotbarSlot = 0;
        if (hasSellableAutoSellItems()) {
            requestSaleAnarchy();
            log("§7AutoSell: контейнеры собраны, начинаю выставлять предметы");
            return;
        }
        if (!autoSellRejectedItems.isEmpty() && !autoSellPacing.spooky()) {
            requestTrashAnarchy(true);
            return;
        }
        stopAutoSell("§a[AutoSell] Продажа завершена: все контейнеры обработаны");
    }

    private boolean hasSellableAutoSellItems() {
        if (mc.player == null) return false;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && matchesAutoSellTarget(stack) && !isRejectedAutoSellItem(stack)) {
                return true;
            }
        }
        return false;
    }

    private long extractAuctionWaitMillis(String message) {
        if (message == null || message.isBlank()) return -1L;
        Matcher matcher = AUCTION_WAIT_PATTERN.matcher(message);
        if (!matcher.find()) return -1L;
        try {
            return Math.max(AUTO_SELL_AUCTION_RETRY_MS,
                    Long.parseLong(matcher.group(1)) * 1_000L + 250L);
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    private void scheduleAutoSellAuctionRetry(String reason, long delayMs) {
        if (!autoSellActive) return;
        if (mc.player != null && mc.currentScreen instanceof HandledScreen<?>) {
            mc.player.closeHandledScreen();
        }
        clearAverageSell();
        long wait = Math.max(AUTO_SELL_AUCTION_RETRY_MS, delayMs);
        autoSellState = AutoSellState.RETRY_AUCTION;
        autoSellNextActionAt = System.currentTimeMillis() + wait;
        autoSellAuctionReadyAt = autoSellNextActionAt;
        log("§eAutoSell: " + reason + ", повторю через "
                + String.format(Locale.ROOT, "%.1f", wait / 1_000.0D) + " сек.");
    }

    private void rejectCurrentAutoSellItem(String reason) {
        ItemStack rejected = averageSellStack.isEmpty()
                ? (mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandStack().copy())
                : averageSellStack.copy();
        if (!rejected.isEmpty() && autoSellRejectedItems.stream()
                .noneMatch(stack -> ItemStack.areItemsAndComponentsEqual(stack, rejected))) {
            autoSellRejectedItems.add(rejected);
        }
        if (mc.player != null && mc.currentScreen instanceof HandledScreen<?>) {
            mc.player.closeHandledScreen();
        }
        clearAverageSell();
        autoSellState = AutoSellState.SELL_NEXT;
        autoSellNextActionAt = System.currentTimeMillis() + 250L;
        log("§eAutoSell: " + reason + (autoSellPacing.spooky() ? ", оставляю в инвентаре" : ", отправлю предмет в «Мусор»"));
    }

    private boolean isRejectedAutoSellItem(ItemStack stack) {
        return stack != null && !stack.isEmpty() && autoSellRejectedItems.stream()
                .anyMatch(rejected -> ItemStack.areItemsAndComponentsEqual(rejected, stack));
    }

    private boolean matchesAutoSellTarget(ItemStack stack) {
        if (!autoSellOnlyItem.isEmpty()) {
            return stack.getCount() == autoSellOnlyItem.getCount()
                    && ItemStack.areItemsAndComponentsEqual(stack, autoSellOnlyItem);
        }
        AutoSell owner = AutoSell.getInstance();
        return !autoSellPacing.spooky() || owner != null && owner.isCollectedStock(stack, countAutoSellStack(stack));
    }

    private BlockPos findNearestContainer(int radius) {
        List<BlockPos> containers = findContainers(radius);
        return containers.isEmpty() ? null : containers.getFirst();
    }

    private List<BlockPos> findContainers(int radius) {
        if (mc.player == null || mc.world == null) return List.of();

        BlockPos base = mc.player.getBlockPos();
        List<BlockPos> result = new ArrayList<>();
        BlockPos trashContainer = findTrashContainer(radius + 2);

        for (BlockPos pos : BlockPos.iterate(base.add(-radius, -radius, -radius), base.add(radius, radius, radius))) {
            if (!isAutoSellContainer(pos)) continue;
            if (isTrashContainerPart(pos, trashContainer)) continue;
            result.add(pos.toImmutable());
        }
        Vec3d eye = mc.player.getEyePos();
        result.sort(java.util.Comparator.comparingDouble(pos -> pos.toCenterPos().squaredDistanceTo(eye)));
        return result;
    }

    private BlockPos findTrashContainer(int radius) {
        if (mc.player == null || mc.world == null) return null;

        BlockPos base = mc.player.getBlockPos();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos signPos : BlockPos.iterate(
                base.add(-radius, -radius, -radius),
                base.add(radius, radius, radius))) {
            if (!(mc.world.getBlockEntity(signPos) instanceof SignBlockEntity sign)
                    || !isTrashSign(sign)) {
                continue;
            }

            for (BlockPos candidate : BlockPos.iterate(
                    signPos.add(-2, -2, -2),
                    signPos.add(2, 2, 2))) {
                if (!isAutoSellContainer(candidate)) continue;
                double distance = candidate.getSquaredDistance(signPos);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = candidate.toImmutable();
                }
            }
        }
        return best;
    }

    private boolean isTrashContainerPart(BlockPos pos, BlockPos trashContainer) {
        if (trashContainer == null) return false;
        if (pos.equals(trashContainer)) return true;
        Block first = mc.world.getBlockState(pos).getBlock();
        Block second = mc.world.getBlockState(trashContainer).getBlock();
        return first instanceof ChestBlock && second instanceof ChestBlock
                && pos.getSquaredDistance(trashContainer) <= 1.0D;
    }

    private boolean isTrashSign(SignBlockEntity sign) {
        return signTextContainsTrash(sign.getFrontText().getMessages(false))
                || signTextContainsTrash(sign.getBackText().getMessages(false));
    }

    private boolean signTextContainsTrash(Text[] lines) {
        for (Text line : lines) {
            if (line != null && line.getString().toLowerCase(Locale.ROOT).contains("мусор")) {
                return true;
            }
        }
        return false;
    }

    private boolean openNextAutoSellContainer() {
        if (++autoSellContainerIndex >= autoSellContainers.size()) return false;
        autoSellContainerPos = autoSellContainers.get(autoSellContainerIndex);
        autoSellState = AutoSellState.OPENING_CONTAINER;
        autoSellNextActionAt = System.currentTimeMillis();
        openAutoSellContainer();
        log("§7AutoSell: следующий контейнер " + (autoSellContainerIndex + 1) + "/" + autoSellContainers.size());
        return true;
    }

    private boolean isAutoSellContainer(BlockPos pos) {
        if (mc.world == null) return false;

        BlockEntity blockEntity = mc.world.getBlockEntity(pos);
        if (blockEntity instanceof Inventory) {
            return true;
        }

        Block block = mc.world.getBlockState(pos).getBlock();
        return block instanceof ChestBlock
                || block instanceof TrappedChestBlock
                || block instanceof BarrelBlock
                || block instanceof ShulkerBoxBlock;
    }

    private void openAutoSellContainer() {
        if (mc.player == null || mc.interactionManager == null || autoSellContainerPos == null) return;
        clearAutoSellContainerRotation();
        autoSellContainerOpenStartedAt = System.currentTimeMillis();
        autoSellNextActionAt = autoSellContainerOpenStartedAt + autoSellPacing.open();
    }

    private long containerOpenTimeout() {
        return autoSellPacing.spooky() ? 30_000L : 3_000L + autoSellPacing.open();
    }

    private void tryOpenAutoSellContainer() {
        if (autoSellContainerInteractSent || mc.player == null || mc.interactionManager == null) return;
        if (autoSellContainerAngle == null) {
            BlockHitResult visible = findAutoSellContainerHit(autoSellContainerPos);
            if (visible == null) {
                if (autoSellPacing.spooky() && autoSellGoal == null) {
                    IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
                    if (baritone == null || baritone.getPathingBehavior().isPathing()
                            || baritone.getCustomGoalProcess().isActive()) return;
                    var settings = BaritoneAPI.getSettings();
                    previousBaritoneBreak = settings.allowBreak.value;
                    previousBaritonePlace = settings.allowPlace.value;
                    settings.allowBreak.value = false;
                    settings.allowPlace.value = false;
                    autoSellBaritone = baritone;
                    autoSellGoal = new GoalNear(autoSellContainerPos, 2);
                    baritone.getCustomGoalProcess().setGoalAndPath(autoSellGoal);
                }
                return;
            }
            cancelAutoSellPath();
            autoSellContainerAngle = AngleUtil.calculateAngle(visible.getPos());
        }
        float yawDelta = MathHelper.wrapDegrees(autoSellContainerAngle.getYaw() - mc.player.getYaw());
        float pitchDelta = autoSellContainerAngle.getPitch() - mc.player.getPitch();
        float maxStep = autoSellPacing.spooky() ? 180.0F : 16.0F;
        mc.player.setYaw(mc.player.getYaw() + MathHelper.clamp(yawDelta, -maxStep, maxStep));
        mc.player.setPitch(mc.player.getPitch() + MathHelper.clamp(pitchDelta, -maxStep, maxStep));
        if (!autoSellPacing.spooky() && (Math.abs(yawDelta) > 1.0F || Math.abs(pitchDelta) > 1.0F)) return;
        if (!(mc.player.raycast(mc.player.getBlockInteractionRange(), 1.0F, false) instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(autoSellContainerPos)) return;

        ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        if (result.isAccepted()) mc.player.swingHand(Hand.MAIN_HAND);
        autoSellContainerInteractSent = true;
    }

    private BlockHitResult findAutoSellContainerHit(BlockPos pos) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d center = pos.toCenterPos();
        BlockHitResult nearest = null;
        double maxDistance = mc.player.getBlockInteractionRange();
        double best = maxDistance * maxDistance;
        for (Direction side : CONTAINER_SIDES) {
            Vec3d point = center.add(side.getOffsetX() * .49, side.getOffsetY() * .49, side.getOffsetZ() * .49);
            BlockHitResult ray = mc.world.raycast(new RaycastContext(eye, point,
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
            double distance = eye.squaredDistanceTo(ray.getPos());
            if (ray.getType() == HitResult.Type.BLOCK && ray.getBlockPos().equals(pos) && distance <= best) {
                nearest = ray;
                best = distance;
            }
        }
        return nearest;
    }

    private void cancelAutoSellPath() {
        if (autoSellBaritone != null) {
            if (autoSellBaritone.getCustomGoalProcess().getGoal() == autoSellGoal) {
                autoSellBaritone.getCustomGoalProcess().onLostControl();
            }
            var settings = BaritoneAPI.getSettings();
            if (!settings.allowBreak.value) settings.allowBreak.value = previousBaritoneBreak;
            if (!settings.allowPlace.value) settings.allowPlace.value = previousBaritonePlace;
        }
        autoSellBaritone = null;
        autoSellGoal = null;
    }

    private void clearAutoSellContainerRotation() {
        cancelAutoSellPath();
        autoSellContainerAngle = null;
        autoSellContainerInteractSent = false;
        autoSellContainerOpenStartedAt = 0L;
    }

    private Slot findNextAutoSellSlot() {
        if (mc.player == null) return null;

        while (autoSellHotbarSlot < 9) {
            int index = autoSellHotbarSlot++;
            Slot hotbar = findPlayerInventorySlot(index);
            if (hotbar != null && hotbar.hasStack() && matchesAutoSellTarget(hotbar.getStack())
                    && !isRejectedAutoSellItem(hotbar.getStack())) return hotbar;
        }

        for (int inventoryIndex = 9; inventoryIndex <= 35; inventoryIndex++) {
            Slot source = findPlayerInventorySlot(inventoryIndex);
            if (source == null || !source.hasStack() || !matchesAutoSellTarget(source.getStack())
                    || isRejectedAutoSellItem(source.getStack())) continue;
            for (int hotbarIndex = 0; hotbarIndex < 9; hotbarIndex++) {
                Slot target = findPlayerInventorySlot(hotbarIndex);
                if (target != null && !target.hasStack()) {
                    PlayerInventoryUtil.clickSlot(source.id, hotbarIndex, SlotActionType.SWAP, false);
                    autoSellHotbarSlot = 0;
                    return findPlayerInventorySlot(hotbarIndex);
                }
            }
        }

        return null;
    }

    private Slot findPlayerInventorySlot(int index) {
        if (mc.player == null) return null;
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot != null && slot.inventory == mc.player.getInventory() && slot.getIndex() == index) return slot;
        }
        return null;
    }

    private void moveSlotToSelectedHotbar(Slot slot) {
        if (mc.player == null || slot == null) return;

        int index = slot.getIndex();
        if (index < 0 || index > 8) return;
        mc.player.getInventory().setSelectedSlot(index);
        mc.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(index));
    }

    public void stopAutoSell(String message) {
        if (mc.player != null) {
            clientMessage(Text.literal(message));
        }
        autoSellActive = false;
        pendingAutoSellStack = ItemStack.EMPTY;
        clearAverageSell();
        autoSellOnlyItem = ItemStack.EMPTY;
        autoSellState = AutoSellState.IDLE;
        autoSellContainerPos = null;
        autoSellContainers.clear();
        autoSellRejectedItems.clear();
        autoSellContainerIndex = 0;
        autoSellNeedNextContainer = false;
        autoSellReopenCurrentContainer = false;
        autoSellSourcesExhausted = false;
        autoSellFinishAfterTrash = false;
        autoSellSaleSwitchIssued = false;
        autoSellLastSellPrice = 0L;
        clearAutoSellContainerRotation();
        autoSellAuctionReadyAt = 0L;
        autoSellNextActionAt = 0L;
    }

    public boolean isAutoSellActive() {
        return autoSellActive;
    }

    public long getAutoSellRevenue() {
        return autoSellRevenue;
    }

    public int getAutoSellSoldLots() {
        return autoSellSoldLots;
    }

    private boolean useManualFunTimeBypass() {
        return !autoSellActive && bypassFunTime.isValue();
    }

    private int countAutoSellStack(ItemStack expected) {
        int count = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (ItemStack.areItemsAndComponentsEqual(stack, expected)) count += stack.getCount();
        }
        return count;
    }

    private void submitAutoSell(long price, long now) {
        pendingAutoSellStack = mc.player.getMainHandStack().copy();
        pendingAutoSellCount = countAutoSellStack(pendingAutoSellStack);
        autoSellLastSellPrice = price;
        autoSellState = AutoSellState.WAITING_SELL_RESULT;
        autoSellNextActionAt = now + 3_000L;
        mc.player.networkHandler.sendChatCommand("ah sell " + price);
    }

    private void startAverageSell() {
        ItemStack handStack = mc.player.getMainHandStack();
        if (handStack.isEmpty()) {
            clientMessage(Text.literal("§c[AH] Возьми продаваемый предмет в руку"));
            return;
        }

        String name = resolveSearchName(handStack);
        if (name.isEmpty()) {
            clientMessage(Text.literal("§c[AH] Не удалось определить название предмета"));
            return;
        }

        String cacheKey = getAveragePriceCacheKey(handStack);
        PriceCacheEntry cached = averagePriceCache.get(cacheKey);
        long now = System.currentTimeMillis();
        if (cached != null && !autoSellActive && (now - cached.timestamp <= 30_000L)) {
            averageSellStack = handStack.copy();
            long sellPrice = Math.max(1L, Math.round(cached.unitPrice * Math.max(1, averageSellStack.getCount())));
            mc.player.networkHandler.sendChatCommand("ah sell " + sellPrice);
            long secLeft = Math.max(1L, (30_000L - (now - cached.timestamp)) / 1000L);
            clientMessage(Text.literal("§a[AH] Продажа по сохранённой цене (" + secLeft + " сек): §f" + sellPrice));
            return;
        }

        averageSellStack = handStack.copy();
        averagePageSignatures.clear();
        averagePriceSum = 0.0D;
        averagePriceCount = 0;
        averagePages = 0;
        averageAuctionOpened = false;
        averageStartedAt = System.currentTimeMillis();
        averageLastSeenAuction = averageStartedAt;

        if (autoSellActive) {
            averageNextActionAt = now + autoSellPacing.search();
            averagePageDeadline = averageNextActionAt + 5_000L;
            averageScanDeadline = 0L;
            averageSellState = AverageSellState.WAITING_AUCTION;
            if (autoSellPacing.search() == 0) {
                averagePendingCommand = null;
                mc.player.networkHandler.sendChatCommand(getSearchCommand() + " " + name);
            } else {
                averagePendingCommand = getSearchCommand() + " " + name;
            }
        } else if (useManualFunTimeBypass()) {
            long enterDelay = 1000L + (long) (Math.random() * 2000L);
            averageNextActionAt = averageStartedAt + enterDelay;
            averagePageDeadline = averageStartedAt + 8_000L;
            averageScanDeadline = 0L;
            averageSellState = AverageSellState.WAITING_AUCTION;
            averagePendingCommand = getSearchCommand() + " " + name;
            log("§aПоиск (" + String.format(Locale.ROOT, "%.1f", enterDelay / 1000.0F) + " сек): §f" + name);
        } else {
            averageNextActionAt = averageStartedAt + 300L;
            averagePageDeadline = averageStartedAt + 3_000L;
            averageScanDeadline = 0L;
            averageSellState = AverageSellState.WAITING_AUCTION;
            averagePendingCommand = null;
            mc.player.networkHandler.sendChatCommand(getSearchCommand() + " " + name);
            log("§aЗапущен поиск: §f" + name);
        }
        log("§7Считаю среднюю цену по 5 самым дешёвым лотам с каждой страницы, максимум 5 страниц");
    }

    private void processAverageSell(HandledScreen<?> screen) {
        if (averageSellState == AverageSellState.IDLE || averageSellState == AverageSellState.FINALIZING
                || averagePendingCommand != null) return;

        long now = System.currentTimeMillis();
        averageSellState = AverageSellState.SCANNING;
        if (now < averageNextActionAt) return;

        if (autoSellActive && autoSellPacing.scan() > 0) {
            if (averageScanDeadline == 0L) averageScanDeadline = now + autoSellPacing.scan();
            if (now < averageScanDeadline) return;
        } else if (useManualFunTimeBypass()) {
            if (averageScanDeadline == 0L) {
                averageScanDeadline = now + 3000L + (long) (Math.random() * 2000L);
                log("§7Анализирую цены (" + String.format(Locale.ROOT, "%.1f", (averageScanDeadline - now) / 1000.0F) + " сек)...");
            }
            if (now < averageScanDeadline) return;
        }

        long signature = getPageSignature(screen);
        if (averagePageSignatures.contains(signature)) {
            if (now > averagePageDeadline) {
                prepareAverageSell();
            }
            return;
        }

        averagePageSignatures.add(signature);
        int previousCount = averagePriceCount;
        collectAveragePrices(screen);
        averagePages++;
        log("§7Страница " + averagePages + ": найдено §f"
                + (averagePriceCount - previousCount) + " §7цен");

        int maxPages = useManualFunTimeBypass() ? 1 : 5;
        if (averagePages >= maxPages) {
            prepareAverageSell();
            return;
        }

        Slot nextPage = findNextPageSlot(screen);
        if (nextPage == null || mc.interactionManager == null) {
            log("§eСледующей страницы нет, считаю по " + averagePages + " стр.");
            prepareAverageSell();
            return;
        }

        log("§7Открываю страницу " + (averagePages + 1));
        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, nextPage.id, 0,
                SlotActionType.PICKUP, mc.player);
        long pageTurnDelay = autoSellActive ? autoSellPacing.scan() : useManualFunTimeBypass() ? 220L : 400L;
        averageNextActionAt = now + pageTurnDelay;
        averagePageDeadline = now + 1_200L;
    }

    private void collectAveragePrices(HandledScreen<?> screen) {
        List<AverageCandidate> candidates = new ArrayList<>();

        int containerSize = Math.max(0, screen.getScreenHandler().slots.size() - 36);

        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack()) continue;

            ItemStack stack = slot.getStack();
            if (!stack.isOf(averageSellStack.getItem())) continue;
            if (!sameAuctionVariant(stack, averageSellStack)) continue;

            if (!similarEnchants(stack, averageSellStack)) continue;

            List<Text> tooltip = stack.getTooltip(
                    Item.TooltipContext.create(mc.world),
                    mc.player,
                    mc.options.advancedItemTooltips ? TooltipType.ADVANCED : TooltipType.BASIC
            );
            if (AuctionListingUtil.isUnavailable(stack, tooltip)) continue;

            long totalPrice = extractPrice(tooltip);
            if (totalPrice <= 0L) continue;

            int quantity = Math.max(1, extractQuantity(tooltip, stack));
            double pricePerUnit = (double) totalPrice / quantity;

            candidates.add(new AverageCandidate(pricePerUnit, totalPrice, quantity));
        }

        candidates.sort((a, b) -> Double.compare(a.pricePerUnit(), b.pricePerUnit()));

        int limit = Math.min(5, candidates.size());

        for (int i = 0; i < limit; i++) {
            AverageCandidate candidate = candidates.get(i);
            averagePriceSum += candidate.pricePerUnit();
            averagePriceCount++;
        }
    }

    private long getPageSignature(HandledScreen<?> screen) {
        long hash = 1125899906842597L;
        int containerSize = Math.max(0, screen.getScreenHandler().slots.size() - 36);

        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack()) continue;

            ItemStack stack = slot.getStack();

            hash = 31L * hash + i;
            hash = 31L * hash + stack.getItem().hashCode();
            hash = 31L * hash + stack.getCount();
            hash = 31L * hash + stack.getName().getString().hashCode();
            hash = 31L * hash + stack.getComponents().hashCode();

            List<Text> tooltip = stack.getTooltip(
                    Item.TooltipContext.create(mc.world),
                    mc.player,
                    mc.options.advancedItemTooltips ? TooltipType.ADVANCED : TooltipType.BASIC
            );

            for (Text line : tooltip) {
                hash = 31L * hash + line.getString().hashCode();
            }
        }

        return hash;
    }

    private Slot findNextPageSlot(HandledScreen<?> screen) {
        int containerSize = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack()) continue;

            ItemStack stack = slot.getStack();
            StringBuilder description = new StringBuilder(stack.getName().getString().toLowerCase());
            stack.getTooltip(Item.TooltipContext.create(mc.world), mc.player, TooltipType.BASIC)
                    .forEach(line -> description.append(' ').append(line.getString().toLowerCase()));
            String value = description.toString();
            if (value.contains("следующая") || value.contains("вперёд") || value.contains("вперед")
                    || value.contains("next page") || value.contains("next")) {
                return slot;
            }
        }

        return null;
    }

    private void prepareAverageSell() {
        if (averagePriceCount == 0 && autoSellActive && autoSellPacing.spooky() && autoSellRelistPrice > 0) {
            averagePriceSum = (double) autoSellRelistPrice / Math.max(1, averageSellStack.getCount());
            averagePriceCount = 1;
        }
        if (averagePriceCount == 0) {
            if (autoSellActive) {
                rejectCurrentAutoSellItem("для предмета не найдено цен");
                return;
            }
            cancelAverageSell("§c[AH] На страницах не найдено цен", true);
            return;
        }
        if (autoSellActive) {
            averageSellState = AverageSellState.FINALIZING;
            averageNextActionAt = System.currentTimeMillis() + autoSellPacing.sell();
            if (mc.player != null) mc.player.closeHandledScreen();
        } else if (useManualFunTimeBypass()) {
            long sellPrice = Math.max(1L, Math.round(
                    averagePriceSum / averagePriceCount * Math.max(1, averageSellStack.getCount())));
            int digits = String.valueOf(sellPrice).length();
            long typingDelay = 2000L + Math.min(2000L, digits * 250L) + (long) (Math.random() * 1000L);
            typingDelay = Math.max(2000L, Math.min(5000L, typingDelay));
            averageSellState = AverageSellState.FINALIZING;
            averageNextActionAt = System.currentTimeMillis() + typingDelay;
            if (mc.player != null) mc.player.closeHandledScreen();
            log("§7Выставление через " + String.format(Locale.ROOT, "%.1f", typingDelay / 1000.0F) + " сек...");
        } else {
            averageSellState = AverageSellState.FINALIZING;
            averageNextActionAt = System.currentTimeMillis() + 250L;
            if (mc.player != null) mc.player.closeHandledScreen();
        }
    }

    private void finishAverageSell() {
        if (mc.player == null || averagePriceCount == 0 || averageSellStack.isEmpty()) {
            clearAverageSell();
            return;
        }
        long sellPrice = Math.max(1L, Math.round(
                averagePriceSum / averagePriceCount * Math.max(1, averageSellStack.getCount())));
        if (autoSellActive && (!ItemStack.areItemsAndComponentsEqual(mc.player.getMainHandStack(), averageSellStack)
                || mc.player.getMainHandStack().getCount() != averageSellStack.getCount())) {
            stopAutoSell("§e[AutoSell] Предмет в руке изменился");
            return;
        }
        if (autoSellActive && autoSellPacing.spooky() && autoSellRelistPrice > 0) {
            long step = Math.clamp(autoSellRelistPrice - sellPrice, 100_000L, 200_000L);
            sellPrice = Math.max(1, autoSellRelistPrice - step);
        }
        double unitPrice = averagePriceSum / averagePriceCount;
        String cacheKey = getAveragePriceCacheKey(averageSellStack);
        if (!cacheKey.isEmpty() && !autoSellActive) {
            averagePriceCache.put(cacheKey, new PriceCacheEntry(unitPrice, System.currentTimeMillis()));
        }
        if (autoSellActive) submitAutoSell(sellPrice, System.currentTimeMillis());
        else mc.player.networkHandler.sendChatCommand("ah sell " + sellPrice);
        clientMessage(Text.literal("§a[AH] Продажа по средней цене: §f" + sellPrice
                + " §7(" + averagePriceCount + " лотов, " + averagePages + " стр.)"));
        clearAverageSell();
    }

    private void cancelAverageSell(String message) {
        cancelAverageSell(message, false);
    }

    private void cancelAverageSell(String message, boolean closeAuction) {
        if (closeAuction && mc.player != null && mc.currentScreen instanceof HandledScreen<?>) {
            mc.player.closeHandledScreen();
        }
        clientMessage(Text.literal(message));
        clearAverageSell();
        if (autoSellActive) {
            stopAutoSell("§c[AutoSell] Остановлено из-за ошибки продажи");
        }
    }

    private void log(String message) {
        if (mc.player != null) {
            clientMessage(Text.literal("§8[§aAH§8] " + message));
        }
    }

    private void clientMessage(Text message) {
        if (mc.player != null) {
            mc.player.sendMessage(ru.recoin.common.QuickLogger.clientMessage(message), false);
        }
    }

    private void clearAverageSell() {
        averageSellState = AverageSellState.IDLE;
        averageSellStack = ItemStack.EMPTY;
        averagePageSignatures.clear();
        averagePriceSum = 0.0D;
        averagePriceCount = 0;
        averagePages = 0;
        averageAuctionOpened = false;
        averageLastSeenAuction = 0L;
        averageScanDeadline = 0L;
        averagePendingCommand = null;
    }

    private int extractQuantity(List<Text> tooltip, ItemStack stack) {
        for (Text lineText : tooltip) {
            String s = lineText.getString().toLowerCase();
            if (s.contains("\u043a\u043e\u043b\u0438\u0447")
                    || s.contains("\u043a\u043e\u043b-\u0432\u043e")
                    || s.contains("amount") || s.contains("count") || s.contains("quantity")) {
                String digits = NON_ASCII_DIGITS.matcher(s).replaceAll("");
                if (!digits.isEmpty()) {
                    try {
                        int q = Integer.parseInt(digits);
                        if (q > 0) return q;
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return Math.max(1, stack.getCount());
    }

    private boolean similarEnchants(ItemStack a, ItemStack b) {
        ItemEnchantmentsComponent ea = EnchantmentHelper.getEnchantments(a);
        ItemEnchantmentsComponent eb = EnchantmentHelper.getEnchantments(b);
        if (ea.getSize() != eb.getSize()) {
            return false;
        }
        for (RegistryEntry<Enchantment> entry : ea.getEnchantments()) {
            if (ea.getLevel(entry) != eb.getLevel(entry)) {
                return false;
            }
        }
        return true;
    }

    private boolean sameAuctionVariant(ItemStack auctionStack, ItemStack sellingStack) {
        if (auctionStack.isOf(Items.PLAYER_HEAD) && sellingStack.isOf(Items.PLAYER_HEAD)) {
            String auctionSphere = sphereIdentity(auctionStack);
            String sellingSphere = sphereIdentity(sellingStack);
            if (!auctionSphere.isEmpty() || !sellingSphere.isEmpty()) {
                return !auctionSphere.isEmpty() && auctionSphere.equals(sellingSphere);
            }
            return Objects.equals(auctionStack.get(DataComponentTypes.PROFILE), sellingStack.get(DataComponentTypes.PROFILE))
                    && sameCustomName(auctionStack, sellingStack);
        }

        if (auctionStack.getItem() instanceof PotionItem && sellingStack.getItem() instanceof PotionItem) {
            return Objects.equals(auctionStack.get(DataComponentTypes.POTION_CONTENTS),
                    sellingStack.get(DataComponentTypes.POTION_CONTENTS))
                    && sameCustomName(auctionStack, sellingStack);
        }

        if (!auctionStack.isOf(Items.NETHERITE_PICKAXE)
                || !sellingStack.isOf(Items.NETHERITE_PICKAXE)) {
            return true;
        }
        return isTrapPickaxe(auctionStack) == isTrapPickaxe(sellingStack);
    }

    private boolean sameCustomName(ItemStack first, ItemStack second) {
        return Objects.equals(first.get(DataComponentTypes.CUSTOM_NAME), second.get(DataComponentTypes.CUSTOM_NAME));
    }

    private String sphereIdentity(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isOf(Items.PLAYER_HEAD)) {
            return "";
        }

        String donationId = sphereDonationId(stack);
        if (!donationId.isEmpty()) {
            return donationId;
        }

        String visibleName = cleanSphereName(stack.getName().getString()).toLowerCase(Locale.ROOT);
        if (visibleName.contains("сфера") || visibleName.contains("sphere")) {
            return visibleName;
        }

        Text customName = stack.get(DataComponentTypes.CUSTOM_NAME);
        if (customName != null) {
            String normalized = cleanSphereName(customName.getString()).toLowerCase(Locale.ROOT);
            if (normalized.contains("сфера") || normalized.contains("sphere")) {
                return normalized;
            }
        }
        return "";
    }

    private String sphereDonationId(ItemStack stack) {
        NbtComponent component = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (component == null) {
            return "";
        }
        NbtCompound customData = component.copyNbt();
        String donationId = customData.getString("don-item").orElse("")
                .trim().toLowerCase(Locale.ROOT);
        return donationId.contains("sphere") ? donationId : "";
    }

    private String cleanSphereName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "";
        }
        return FORMAT_CODES.matcher(rawName).replaceAll("")
                .replaceAll("[^\\p{L}\\p{N} ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static final Direction[] CONTAINER_SIDES = Direction.values();

    private boolean isTrapPickaxe(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isOf(Items.NETHERITE_PICKAXE)) {
            return false;
        }

        String name = stack.getName().getString()
                .replaceAll("§[0-9a-fk-orxX]", "")
                .toLowerCase(Locale.ROOT);
        return name.contains("трапк");
    }

    private void appendPerUnitTooltip(ItemStack stack, List<Text> lines) {
        if (isScanningPage || !isState() || stack == null || stack.isEmpty() || lines == null || lines.isEmpty()) {
            return;
        }
        if (!(mc.currentScreen instanceof HandledScreen<?> screen) || !isAuctionScreen(screen)) {
            return;
        }

        int priceLineIndex = -1;
        long totalPrice = -1L;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).getString();
            if (!isPriceLine(line)) {
                continue;
            }
            String digits = NON_ASCII_DIGITS.matcher(line).replaceAll("");
            if (digits.isEmpty()) {
                continue;
            }
            try {
                totalPrice = Long.parseLong(digits);
                priceLineIndex = i;
                break;
            } catch (NumberFormatException ignored) {
            }
        }

        if (priceLineIndex < 0 || totalPrice <= 0L) {
            return;
        }

        int quantity = extractQuantity(lines, stack);
        if (quantity <= 1) {
            return;
        }

        long perUnit = Math.max(1L, totalPrice / quantity);
        lines.add(priceLineIndex + 1, Text.literal("§a$ §fЦена за штуку: §a" + formatPrice(perUnit)));
    }
    private String formatPrice(long price) {
        return String.format(Locale.US, "%,d", price);
    }

    private String resolveSearchName(ItemStack stack) {
        String special = specialSearchName(stack);
        if (special != null) {
            return special;
        }
        String tier = tierSearchName(stack.getName().getString());
        return tier != null ? tier : cleanItemName(stack.getName().getString());
    }

    private String specialSearchName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }

        String rawLower = stack.getName().getString().toLowerCase(Locale.ROOT).replace('ё', 'е');
        if (rawLower.contains("крушител")) {
            if (stack.isOf(Items.NETHERITE_HELMET)) return "Шлем Крушителя";
            if (stack.isOf(Items.NETHERITE_CHESTPLATE)) return "Нагрудник Крушителя";
            if (stack.isOf(Items.NETHERITE_LEGGINGS)) return "Поножи Крушителя";
            if (stack.isOf(Items.NETHERITE_BOOTS)) return "Ботинки Крушителя";
            if (stack.isOf(Items.NETHERITE_SWORD)) return CRUSHER_SWORD_NAME;
            if (stack.isOf(Items.NETHERITE_PICKAXE)) return "Кирка Крушителя";
            if (stack.isOf(Items.BOW)) return "Лук Крушителя";
            if (stack.isOf(Items.CROSSBOW)) return "Арбалет Крушителя";
            if (stack.isOf(Items.TRIDENT)) return "Трезубец Крушителя";
            if (stack.isOf(Items.MACE)) return "Булава Крушителя";
            if (stack.isOf(Items.ELYTRA)) return "Элитры Крушителя";
            if (stack.isOf(Items.FISHING_ROD)) return "Удочка Крушителя";
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) return "Талисман Крушителя";
        }

        if (stack.isOf(Items.TOTEM_OF_UNDYING)) {
            if (rawLower.contains("демон")) return "Талисман Демона";
            if (rawLower.contains("раздор")) return "Талисман Раздора";
            if (rawLower.contains("ярост")) return "Талисман Ярости";
            if (rawLower.contains("карател")) return "Талисман Карателя";
            if (rawLower.contains("вихр")) return "Талисман Вихря";
        }

        if (stack.isOf(Items.PLAYER_HEAD)) {
            String visibleName = cleanSphereName(stack.getName().getString());
            String lowerVisibleName = visibleName.toLowerCase(Locale.ROOT);
            if (lowerVisibleName.contains("сфера") || lowerVisibleName.contains("sphere")) {
                return visibleName;
            }

            Text customName = stack.get(DataComponentTypes.CUSTOM_NAME);
            if (customName != null) {
                String visibleCustomName = cleanSphereName(customName.getString());
                String lowerCustomName = visibleCustomName.toLowerCase(Locale.ROOT);
                if (lowerCustomName.contains("сфера") || lowerCustomName.contains("sphere")) {
                    return visibleCustomName;
                }
            }

            String donationId = sphereDonationId(stack);
            if (!donationId.isEmpty()) {
                int marker = donationId.lastIndexOf("sphere-");
                String type = donationId.substring(marker + "sphere-".length()).replace('_', '-');
                return switch (type) {
                    case "hydra" -> "Сфера Гидры";
                    case "ares" -> "Сфера Ареса";
                    case "beast", "bestia" -> "Сфера Бестии";
                    case "icar", "icarus" -> "Сфера Икара";
                    case "satyr" -> "Сфера Сатира";
                    case "eris", "erida" -> "Сфера Эрида";
                    case "chaos" -> "Сфера Хаоса";
                    case "titan" -> "Сфера Титана";
                    case "chimera" -> "Сфера Химеры";
                    case "andromeda" -> "Сфера Андромеды";
                    case "pandora" -> "Сфера Пандоры";
                    default -> "Сфера " + type.replace('-', ' ');
                };
            }
        }

        if (stack.isOf(Items.ENDER_PEARL)) {
            return "Эндер жемчуг";
        }

        if (stack.isOf(Items.EXPERIENCE_BOTTLE)) {
            int level = extractExperienceBottleLevel(stack);
            if (level == 15 || level == 30 || level == 45 || level == 50) {
                return "Пузырек с уровнем " + level;
            }
        }

        return null;
    }

    private int extractExperienceBottleLevel(ItemStack stack) {
        StringBuilder text = new StringBuilder(stack.getName().getString());
        if (mc.player != null && mc.world != null) {
            stack.getTooltip(
                    Item.TooltipContext.create(mc.world),
                    mc.player,
                    mc.options.advancedItemTooltips ? TooltipType.ADVANCED : TooltipType.BASIC
            ).forEach(line -> text.append(' ').append(line.getString()));
        }

        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(15|30|45|50)")
                .matcher(text.toString());
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }

    private String tierSearchName(String rawName) {
        if (rawName == null) {
            return null;
        }
        String lower = rawName.toLowerCase().replaceAll("\u00a7[0-9a-fk-orxX]", "");
        if (!lower.contains("tier") && !lower.contains("\u0442\u0430\u0435\u0440") && !lower.contains("\u0442\u0438\u0440")) {
            return null;
        }
        String[][] colors = {
                {"white", "\u0432\u0430\u0439\u0442"}, {"\u0432\u0430\u0439\u0442", "\u0432\u0430\u0439\u0442"},
                {"black", "\u0431\u043b\u044d\u043a"}, {"\u0431\u043b\u044d\u043a", "\u0431\u043b\u044d\u043a"}, {"\u0431\u043b\u0435\u043a", "\u0431\u043b\u044d\u043a"},
                {"red", "\u0440\u0435\u0434"}, {"blue", "\u0431\u043b\u044e"}, {"green", "\u0433\u0440\u0438\u043d"},
                {"yellow", "\u0435\u043b\u043b\u043e\u0443"}, {"purple", "\u043f\u0435\u0440\u043f\u043b"}, {"orange", "\u043e\u0440\u0438\u043d\u0434\u0436"},
                {"gray", "\u0433\u0440\u0435\u0439"}, {"grey", "\u0433\u0440\u0435\u0439"}, {"pink", "\u043f\u0438\u043d\u043a"},
                {"cyan", "\u0446\u0438\u0430\u043d"}, {"lime", "\u043b\u0430\u0439\u043c"}, {"brown", "\u0431\u0440\u0430\u0443\u043d"}
        };
        for (String[] color : colors) {
            if (lower.contains(color[0])) {
                return "\u0442\u0430\u0435\u0440 " + color[1];
            }
        }
        return null;
    }

    private String cleanItemName(String rawName) {
        if (rawName == null || rawName.isEmpty()) {
            return "";
        }

        String clearColor = FORMAT_CODES.matcher(rawName).replaceAll("");
        StringBuilder normalized = new StringBuilder(clearColor.length());
        for (int i = 0; i < clearColor.length(); i++) {
            char c = clearColor.charAt(i);
            normalized.append(isItemNameCharacter(c) ? c : ' ');
        }
        String text = normalized.toString();

        String[] rawWords = text.trim().split("\\s+");
        List<String> words = new ArrayList<>();
        for (String w : rawWords) {
            if (!w.isEmpty()) {
                words.add(w);
            }
        }
        if (words.isEmpty()) {
            return "";
        }

        int startIndex = 0;
        while (startIndex < words.size()) {
            String word = words.get(startIndex);
            if (isJunkWord(word) || !hasLetters(word)) {
                startIndex++;
            } else {
                break;
            }
        }
        if (startIndex >= words.size()) {
            startIndex = 0;
        }

        int endIndex = words.size() - 1;
        while (endIndex > startIndex) {
            String word = words.get(endIndex);
            if (isJunkWord(word) || !hasLetters(word)) {
                endIndex--;
            } else {
                break;
            }
        }

        List<String> cleanedWords = new ArrayList<>();
        for (int i = startIndex; i <= endIndex; i++) {
            String word = words.get(i);
            if (i == startIndex) {
                word = word.replaceFirst("^[^a-zA-Zа-яА-ЯёЁ]+", "");
            }
            if (i == endIndex) {
                word = word.replaceFirst("[^a-zA-Zа-яА-ЯёЁ]+$", "");
            }
            if (!word.isEmpty()) {
                cleanedWords.add(word);
            }
        }

        return String.join(" ", cleanedWords).trim();
    }

    private boolean isItemNameCharacter(char c) {
        return c >= 'a' && c <= 'z'
                || c >= 'A' && c <= 'Z'
                || c >= '0' && c <= '9'
                || c >= 0x0410 && c <= 0x042F
                || c >= 0x0430 && c <= 0x044F
                || c == 0x0401
                || c == 0x0451
                || c == '-'
                || c == ' ';
    }

    private boolean hasLetters(String word) {
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= 'а' && c <= 'я') || (c >= 'А' && c <= 'Я')
                    || c == 'ё' || c == 'Ё') {
                return true;
            }
        }
        return false;
    }

    private boolean isJunkWord(String word) {
        if (word == null || word.isEmpty()) {
            return true;
        }
        String lower = word.toLowerCase(Locale.ROOT);
        if (lower.length() >= 2) {
            boolean allCharactersSame = true;
            char firstChar = lower.charAt(0);
            for (int i = 1; i < lower.length(); i++) {
                if (lower.charAt(i) != firstChar) {
                    allCharactersSame = false;
                    break;
                }
            }
            if (allCharactersSame) {
                return true;
            }
        }
        return false;
    }

    @EventHandler
    public void onDrawSlots(DrawSlotsEvent event) {
        HandledScreen<?> screen = event.getScreen();
        if (!isAuctionScreen(screen)) {
            return;
        }

        refreshPageAnalysis(screen);

        if (pageItems.isEmpty()) {
            return;
        }

        long balance = considerBalance.isValue() ? getCachedScoreboardBalance() : Long.MAX_VALUE;
        DrawContext context = event.getDrawContext();

        int drawn = 0;
        for (AuctionItem item : pageItems) {
            if (item.totalPrice() > balance) {
                continue;
            }

            Slot slot = screen.getScreenHandler().getSlot(item.slotId());
            if (slot == null || !slot.hasStack()
                    || AuctionListingUtil.isUnavailable(slot.getStack(), getItemTooltipLines(slot.getStack()))) {
                continue;
            }

            int color = (drawn == 0)
                    ? ColorUtil.getColor(0, 255, 0, 120)
                    : ColorUtil.getColor(255, 255, 0, 120);

            context.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, color);

            drawn++;
            if (drawn >= 3) {
                break;
            }
        }
    }

    @EventHandler
    public void onHandledScreen(HandledScreenEvent event) {
        if (!(mc.currentScreen instanceof HandledScreen<?> screen)) {
            return;
        }

        if (isAuctionStorageScreen(screen)) {
            int offsetX = (screen.width - event.getBackgroundWidth()) / 2;
            int offsetY = (screen.height - event.getBackgroundHeight()) / 2;
            drawStorageTotal(event.getDrawContext(), screen, event.getBackgroundWidth(), offsetX, offsetY);
        }
    }

    public QuickBuyOffers getQuickBuyOffers(HandledScreen<?> screen) {
        if (!isState() || mc.player == null || mc.currentScreen != screen || !isQuickBuyScreen(screen)) return null;
        refreshPageAnalysis(screen);

        long balance = considerBalance.isValue() ? getCachedScoreboardBalance() : Long.MAX_VALUE;
        AuctionItem cheapestUnit = null;
        AuctionItem cheapestLot = null;
        AuctionItem durableArmor = null;
        AuctionItem knockbackCrusherSword = null;
        boolean hasArmor = false;
        boolean onlyCrusherSwords = !pageItems.isEmpty();
        for (AuctionItem item : pageItems) {
            boolean crusherSword = item.snapshot().isOf(Items.NETHERITE_SWORD)
                    && CRUSHER_SWORD_NAME.equals(specialSearchName(item.snapshot()));
            onlyCrusherSwords &= crusherSword;
            if (item.totalPrice() <= 0L || item.totalPrice() > balance) continue;
            if (cheapestUnit == null || BY_UNIT_PRICE.compare(item, cheapestUnit) < 0) cheapestUnit = item;
            if (cheapestLot == null || BY_LOT_PRICE.compare(item, cheapestLot) < 0) cheapestLot = item;
            if (item.armorDurability() >= 0) hasArmor = true;
            if (item.armorDurability() >= QUICK_BUY_ARMOR_DURABILITY
                    && (durableArmor == null || BY_LOT_PRICE.compare(item, durableArmor) < 0)) {
                durableArmor = item;
            }
            if (crusherSword && mc.world != null && hasEnchantment(item.snapshot(), Enchantments.KNOCKBACK)
                    && (knockbackCrusherSword == null || BY_LOT_PRICE.compare(item, knockbackCrusherSword) < 0)) {
                knockbackCrusherSword = item;
            }
        }
        String pageTitle = Formatting.strip(screen.getTitle().getString()).toLowerCase(Locale.ROOT);
        boolean crusherSwordPage = onlyCrusherSwords || pageTitle.contains(CRUSHER_SWORD_NAME.toLowerCase(Locale.ROOT));
        return new QuickBuyOffers(cheapestUnit, cheapestLot, durableArmor, hasArmor, knockbackCrusherSword, crusherSwordPage);
    }

    public boolean canQuickBuy(HandledScreen<?> screen) {
        if (mc.player == null || mc.interactionManager == null || mc.currentScreen != screen
                || mc.player.currentScreenHandler != screen.getScreenHandler()
                || !screen.getScreenHandler().getCursorStack().isEmpty()
                || autoSellActive || averageSellState != AverageSellState.IDLE) return false;
        AutoBuy autoBuy = AutoBuy.getInstance();
        return autoBuy == null || !autoBuy.isState() || (!autoBuy.isAuctionEnabled() && !autoBuy.isPriceParseActive());
    }

    public void quickBuy(HandledScreen<?> screen, AuctionItem offer) {
        if (!isState() || offer == null || lastAnalyzedScreen != screen || !canQuickBuy(screen)
                || !isQuickBuyScreen(screen)) return;

        var handler = screen.getScreenHandler();
        int slotId = offer.slotId();
        if (slotId < 0 || slotId >= handler.slots.size() - 36) return;
        ItemStack current = handler.getSlot(slotId).getStack();
        List<Text> tooltip = getItemTooltipLines(current);
        if (!ItemStack.areEqual(current, offer.snapshot()) || AuctionListingUtil.isUnavailable(current, tooltip)
                || extractPrice(tooltip) != offer.totalPrice() || extractQuantity(tooltip, current) != offer.count()) {
            clientMessage(Text.literal("§e[AH] Лот изменился. Выбери его заново."));
            return;
        }
        if (considerBalance.isValue() && offer.totalPrice() > getCachedScoreboardBalance()) return;
        mc.interactionManager.clickSlot(handler.syncId, slotId, 0, SlotActionType.QUICK_MOVE, mc.player);
    }

    private boolean isQuickBuyScreen(HandledScreen<?> screen) {
        if (!(screen instanceof GenericContainerScreen) || !isAuctionScreen(screen) || isAuctionStorageScreen(screen)) {
            return false;
        }
        String name = screen.getTitle().getString().toLowerCase(Locale.ROOT).replace('ё', 'е');
        return !name.contains("подтверж") && !name.contains("покупка") && !name.contains("покупки")
                && !name.contains("confirm") && !name.contains("purchase")
                && !name.contains("мои лоты") && !name.contains("my listings")
                && !name.contains("история") && !name.contains("history");
    }

    private long getCachedScoreboardBalance() {
        long now = System.currentTimeMillis();
        if (now - lastBalanceCheckTime < 500L) {
            return cachedScoreboardBalance;
        }
        lastBalanceCheckTime = now;
        cachedScoreboardBalance = readScoreboardBalance();
        return cachedScoreboardBalance;
    }

    public static long readScoreboardBalance() {
        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.world == null) return Long.MAX_VALUE;
        Scoreboard scoreboard = client.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) return Long.MAX_VALUE;
        for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(objective)) {
            String rawLine = Team.decorateName(scoreboard.getScoreHolderTeam(entry.owner()), entry.name()).getString();
            String line = Formatting.strip(rawLine);
            if (line == null || line.isBlank()) continue;
            String lower = line.toLowerCase(Locale.ROOT);
            if (!lower.contains("монет") && !lower.contains("баланс") && !lower.contains("coins") && !lower.contains("money") && !lower.contains("$")) continue;
            Matcher matcher = SCOREBOARD_BALANCE_PATTERN.matcher(line);
            if (matcher.find()) {
                String digits = NON_ASCII_DIGITS.matcher(matcher.group(1)).replaceAll("");
                if (!digits.isEmpty()) {
                    try { return Long.parseLong(digits); } catch (NumberFormatException ignored) { }
                }
            }
            Matcher fallback = SCOREBOARD_DIGITS_PATTERN.matcher(line);
            while (fallback.find()) {
                String digits = NON_ASCII_DIGITS.matcher(fallback.group()).replaceAll("");
                if (!digits.isEmpty()) {
                    try { return Long.parseLong(digits); } catch (NumberFormatException ignored) { }
                }
            }
        }
        return Long.MAX_VALUE;
    }

    private boolean isAuctionStorageScreen(HandledScreen<?> screen) {
        String lower = screen.getTitle().getString().toLowerCase(Locale.ROOT);

        return lower.contains("хранилище")
                || lower.contains("storage")
                || lower.contains("stash");
    }

    private void drawStorageTotal(DrawContext context, HandledScreen<?> screen, int backgroundWidth, int offsetX, int offsetY) {
        long total = calculateStorageTotal(screen);

        Text text = Text.literal("$ ")
                .formatted(Formatting.GREEN)
                .append(Text.literal("Всего: ").formatted(Formatting.WHITE))
                .append(Text.literal(formatPrice(total)).formatted(Formatting.GREEN));

        int titleCenterX = offsetX + backgroundWidth / 2;

        int x = titleCenterX + -85;
        int y = offsetY + 7;

        context.drawText(mc.textRenderer, text, x, y, 0xFFFFFFFF, true);
    }

    private final Map<ItemStack, StoragePriceEntry> storagePriceCache = new IdentityHashMap<>();

    private record StoragePriceEntry(ItemStack snapshot, boolean advanced, Object world, Object player,
                                     String language, long price) {
    }

    private long storagePrice(ItemStack stack) {
        boolean advanced = mc.options.advancedItemTooltips;
        String language = mc.getLanguageManager().getLanguage();
        StoragePriceEntry entry = storagePriceCache.get(stack);
        if (entry != null && entry.advanced() == advanced && entry.world() == mc.world && entry.player() == mc.player
                && language.equals(entry.language()) && entry.snapshot().getCount() == stack.getCount()
                && ItemStack.areItemsAndComponentsEqual(entry.snapshot(), stack)) {
            return entry.price();
        }
        long price = -1L;
        if (!isStorageUtilityItem(stack)) {
            List<Text> tooltip = stack.getTooltip(
                    Item.TooltipContext.create(mc.world),
                    mc.player,
                    advanced ? TooltipType.ADVANCED : TooltipType.BASIC
            );
            price = extractPrice(tooltip);
        }
        if (storagePriceCache.size() >= 256) storagePriceCache.clear();
        storagePriceCache.put(stack, new StoragePriceEntry(stack.copy(), advanced, mc.world, mc.player, language, price));
        return price;
    }

    private long calculateStorageTotal(HandledScreen<?> screen) {
        long total = 0L;

        int containerSize = Math.max(0, screen.getScreenHandler().slots.size() - 36);

        for (int i = 0; i < containerSize; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack()) {
                continue;
            }

            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) {
                continue;
            }

            long price = storagePrice(stack);
            if (price <= 0L) {
                continue;
            }

            if (Long.MAX_VALUE - total < price) {
                return Long.MAX_VALUE;
            }

            total += price;
        }

        return total;
    }

    private boolean isStorageUtilityItem(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);

        return name.contains("сложить")
                || name.contains("забрать")
                || name.contains("выбросить")
                || name.contains("назад")
                || name.contains("вперёд")
                || name.contains("вперед")
                || name.contains("страниц")
                || name.contains("next")
                || name.contains("back")
                || name.contains("take")
                || name.contains("drop")
                || name.contains("put");
    }

    private void refreshPageAnalysis(HandledScreen<?> screen) {
        long signature = computeContainerSignature(screen);
        if (screen != lastAnalyzedScreen || signature != lastAnalyzedSignature) {
            scanAndAnalyzePage(screen);
            lastAnalyzedScreen = screen;
            lastAnalyzedSignature = signature;
        }
    }

    private void scanAndAnalyzePage(HandledScreen<?> screen) {
        isScanningPage = true;
        try {
            pageItems.clear();
            minEffectivePrice = Double.MAX_VALUE;
            averageEffectivePrice = 0.0D;

            double totalEffectivePrice = 0.0D;
            int pricedItemCount = 0;
            int containerSize = Math.max(0, screen.getScreenHandler().slots.size() - 36);
            boolean filterKnockback = knockbackSwords.isValue();

            for (int i = 0; i < containerSize; i++) {
                Slot slot = screen.getScreenHandler().getSlot(i);
                if (slot == null || !slot.hasStack()) {
                    continue;
                }

                ItemStack stack = slot.getStack();
                if (stack.isEmpty()) {
                    continue;
                }
                if (filterKnockback && (!stack.isIn(ItemTags.SWORDS)
                        || mc.world == null || getEnchantmentLevel(stack, Enchantments.KNOCKBACK) != 2)) {
                    continue;
                }
                if (i >= 45 && isAuctionUtilityName(Formatting.strip(stack.getName().getString()))) {
                    continue;
                }

                if (shouldHideStack(stack)) continue;
                List<Text> tooltip = getItemTooltipLines(stack);
                if (AuctionListingUtil.isUnavailable(stack, tooltip) || shouldHidePotion(stack, tooltip)) {
                    continue;
                }

                long totalPrice = extractPrice(tooltip);
                if (totalPrice < 0L) {
                    continue;
                }

                int count = Math.max(1, stack.getCount());
                int maxDurability = stack.getMaxDamage();
                int currentDurability = maxDurability > 0 ? maxDurability - stack.getDamage() : 0;

                double pricePerUnit = (double) totalPrice / count;
                double durabilityFactor = 1.0D;
                if (maxDurability > 0) {
                    durabilityFactor = (double) currentDurability / maxDurability;
                    durabilityFactor = Math.max(0.1D, durabilityFactor);
                }

                double effectivePrice = pricePerUnit / durabilityFactor;
                int armorDurability = maxDurability > 0 && stack.isIn(ItemTags.ARMOR_ENCHANTABLE)
                        ? (int) (100L * currentDurability / maxDurability) : -1;
                pageItems.add(new AuctionItem(slot.id, totalPrice, extractQuantity(tooltip, stack),
                        armorDurability, effectivePrice, stack.copy()));
                totalEffectivePrice += effectivePrice;
                pricedItemCount++;
                if (effectivePrice < minEffectivePrice) {
                    minEffectivePrice = effectivePrice;
                }
            }

            if (pricedItemCount > 0) {
                averageEffectivePrice = totalEffectivePrice / pricedItemCount;
                pageItems.sort(filterKnockback
                        ? Comparator.comparingLong(AuctionItem::totalPrice)
                        : Comparator.comparingDouble(AuctionItem::effectivePrice));
            }
        } finally {
            isScanningPage = false;
        }
    }

    private long computeContainerSignature(HandledScreen<?> screen) {
        if (screen == null || screen.getScreenHandler() == null) return 0L;
        long hash = Objects.hash(screen.getScreenHandler().syncId, knockbackSwords.isValue(),
                minimumDurability.getValue(), enchantedOnly.isValue(), countGroup.isValue(), countValue.getInt(),
                countMode.getSelected(), armorGroup.isValue(), armorNoDurability.isValue(), armorEnchants.getSelected(),
                maceGroup.isValue(), maceEnchants.getSelected(), noSilkTouch.isValue(), noLevel3.isValue(), noCombined.isValue());
        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack()) {
                hash = 31L * hash;
                continue;
            }
            ItemStack stack = slot.getStack();
            int itemId = Item.getRawId(stack.getItem());
            int count = stack.getCount();
            hash = 31L * hash + ((long) itemId << 20) + ((long) count << 12) + stack.getComponents().hashCode();
        }
        return hash;
    }

    private List<Text> getItemTooltipLines(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Collections.emptyList();
        if (stack.getItem() instanceof PotionItem) {
            return stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
        }
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore != null && !lore.lines().isEmpty()) {
            return lore.lines();
        }
        return stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
    }

    private boolean shouldHideStack(ItemStack stack) {

        if (stack.isDamageable() && minimumDurability.getValue() > 0.0F
                && (stack.getMaxDamage() - stack.getDamage()) / (float) stack.getMaxDamage()
                < minimumDurability.getValue() / 100.0F) {
            return true;
        }

        if (enchantedOnly.isValue() && !stack.hasEnchantments()) {
            return true;
        }

        if (countGroup.isValue()) {
            int requiredCount = countValue.getInt();
            if (countMode.isSelected("Exact") && stack.getCount() != requiredCount) {
                return true;
            }
            if (countMode.isSelected("Minimum") && stack.getCount() < requiredCount) {
                return true;
            }
        }

        if (armorGroup.isValue() && stack.get(DataComponentTypes.EQUIPPABLE) != null) {
            if (armorNoDurability.isValue() && stack.getMaxDamage() > 0 && stack.isDamaged()) {
                return true;
            }
            for (String required : armorEnchants.getSelected()) {
                if (!armorHasEnchant(stack, required)) {
                    return true;
                }
            }
        }

        if (maceGroup.isValue() && stack.isOf(Items.MACE)) {
            for (String required : maceEnchants.getSelected()) {
                if (!maceHasEnchant(stack, required)) {
                    return true;
                }
            }
        }

        if (stack.isIn(ItemTags.PICKAXES) && noSilkTouch.isValue() && !hasEnchantment(stack, Enchantments.SILK_TOUCH)) {
            return true;
        }

        return false;
    }

    private boolean shouldHidePotion(ItemStack stack, List<Text> tooltip) {
        if ((noLevel3.isValue() || noCombined.isValue()) && stack.getItem() instanceof PotionItem) {
            List<String> tooltipStrings = tooltip.stream()
                    .map(text -> Formatting.strip(text.getString()).toLowerCase(Locale.ROOT).replace('ё', 'е'))
                    .toList();
            if (noLevel3.isValue() && !hasLevel3Potion(tooltipStrings)) {
                return true;
            }
            if (noCombined.isValue() && !isCombinedPotion(tooltipStrings)) {
                return true;
            }
        }

        return false;
    }

    private String getSearchCommand() {
        return "ah search";
    }

    private boolean armorHasEnchant(ItemStack stack, String required) {
        return switch (required) {
            case "Защита 5" -> getEnchantmentLevel(stack, Enchantments.PROTECTION) >= 5;
            case "Прочность 5" -> getEnchantmentLevel(stack, Enchantments.UNBREAKING) >= 5;
            case "Починка" -> hasEnchantment(stack, Enchantments.MENDING);
            case "Шипы" -> hasEnchantment(stack, Enchantments.THORNS);
            default -> true;
        };
    }

    private boolean maceHasEnchant(ItemStack stack, String required) {
        return switch (required) {
            case "Пробитие 3" -> getEnchantmentLevel(stack, Enchantments.BREACH) >= 3;
            case "Плотность 5" -> getEnchantmentLevel(stack, Enchantments.DENSITY) >= 5;
            default -> true;
        };
    }

    private long extractPrice(List<Text> tooltip) {
        if (tooltip == null || tooltip.isEmpty()) return -1L;
        long ftPrice = AuctionPriceParser.getFunTimeTooltipTotal(tooltip);
        if (ftPrice >= 0L) return ftPrice;
        long totalPrice = AuctionPriceParser.getTooltipTotal(tooltip);
        if (totalPrice >= 0L) return totalPrice;
        for (Text lineText : tooltip) {
            String raw = lineText.getString();
            String line = Formatting.strip(raw);
            if (line == null || line.isBlank()) continue;
            line = line.toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
            if (AuctionPriceParser.isPerItemLine(line)) continue;
            if (isPriceLine(line)) {
                String priceString = NON_ASCII_DIGITS.matcher(line).replaceAll("");
                if (!priceString.isEmpty()) {
                    try {
                        return Long.parseLong(priceString);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return -1L;
    }

    private boolean isPriceLine(String line) {
        String lower = line.toLowerCase(Locale.ROOT).replace('ё', 'е');
        return lower.contains("цена")
                || lower.contains("стоимость")
                || lower.contains("курс")
                || lower.contains("price")
                || lower.contains("cost")
                || lower.contains("buy")
                || lower.contains("$")
                || lower.contains("₽")
                || lower.contains("монет");
    }

    private boolean hasLevel3Potion(List<String> tooltip) {
        for (String line : tooltip) {
            if ((line.contains("сила") || line.contains("скорость")) && (line.contains("iii") || line.contains("3") || line.contains("усиленн"))) {
                return true;
            }
        }
        return false;
    }

    private boolean isCombinedPotion(List<String> tooltip) {
        boolean hasStrength = tooltip.stream().anyMatch(line -> line.contains("сила"));
        boolean hasSpeed = tooltip.stream().anyMatch(line -> line.contains("скорость"));
        return hasStrength && hasSpeed;
    }

    private boolean hasEnchantment(ItemStack stack, net.minecraft.registry.RegistryKey<Enchantment> key) {
        return getEnchantmentLevel(stack, key) > 0;
    }

    private int getEnchantmentLevel(ItemStack stack, net.minecraft.registry.RegistryKey<Enchantment> key) {
        Registry<Enchantment> enchantments = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
        RegistryEntry<Enchantment> entry = enchantments.getEntry(key.getValue()).orElse(null);
        return entry == null ? 0 : EnchantmentHelper.getLevel(entry, stack);
    }

    private boolean isAuctionByTitle(String screenTitle) {
        if (screenTitle == null) return false;
        String lower = Formatting.strip(screenTitle).toLowerCase(Locale.ROOT).replace('ё', 'е');
        return lower.contains("аукцион")
                || lower.contains("поиск")
                || lower.contains("биржа")
                || lower.contains("категория")
                || lower.contains("рынок")
                || lower.contains("товары")
                || lower.contains("auction")
                || lower.contains("market")
                || lower.contains("category")
                || lower.contains("search");
    }

    private boolean isAuctionScreen(HandledScreen<?> screen) {
        if (screen == null) return false;
        if (isAuctionByTitle(screen.getTitle().getString())) {
            return true;
        }

        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        if (containerSlots < 45) {
            return false;
        }

        int utilitySlots = 0;
        for (int i = 45; i < Math.min(containerSlots, 54); i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack()) {
                continue;
            }

            String name = Formatting.strip(slot.getStack().getName().getString());
            if (isAuctionUtilityName(name)) {
                utilitySlots++;
            }
        }

        return utilitySlots >= 2;
    }

    private boolean isAuctionUtilityName(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase(Locale.ROOT).replace('ё', 'е');
        return lower.contains("обнов")
                || lower.contains("назад")
                || lower.contains("вперед")
                || lower.contains("страниц")
                || lower.contains("поиск")
                || lower.contains("аукцион")
                || lower.contains("биржа")
                || lower.contains("талисман")
                || lower.contains("предмет")
                || lower.contains("шмот")
                || lower.contains("фильтр")
                || lower.contains("сортировк")
                || lower.contains("баланс")
                || lower.contains("мои лоты")
                || lower.contains("refresh")
                || lower.contains("back")
                || lower.contains("next")
                || lower.contains("page")
                || lower.contains("search")
                || lower.contains("auction")
                || lower.contains("market")
                || lower.contains("filter");
    }

    private boolean isArmorContext() {
        String lower = title.toLowerCase(Locale.ROOT).replace('ё', 'е');
        return !(lower.contains("кирка") || lower.contains("силы") || lower.contains("скорости"));
    }

    private boolean isPickaxeContext() {
        String lower = title.toLowerCase(Locale.ROOT).replace('ё', 'е');
        return !(lower.contains("шлем")
                || lower.contains("нагрудник")
                || lower.contains("поножи")
                || lower.contains("ботинки")
                || lower.contains("броня")
                || lower.contains("силы")
                || lower.contains("скорости"));
    }

    private boolean isPotionContext() {
        String lower = title.toLowerCase(Locale.ROOT).replace('ё', 'е');
        return !(lower.contains("шлем")
                || lower.contains("нагрудник")
                || lower.contains("поножи")
                || lower.contains("ботинки")
                || lower.contains("броня")
                || lower.contains("кирка"));
    }

    private void reset() {
        pageItems.clear();
        averageEffectivePrice = 0.0D;
        minEffectivePrice = Double.MAX_VALUE;
        lastAnalyzedScreen = null;
        lastAnalyzedSignature = Long.MIN_VALUE;
    }

    public record AuctionItem(int slotId, long totalPrice, int count, int armorDurability,
                              double effectivePrice, ItemStack snapshot) {
        public double unitPrice() {
            return (double) totalPrice / count;
        }
    }

    public record QuickBuyOffers(AuctionItem cheapestUnit, AuctionItem cheapestLot, AuctionItem durableArmor,
                                 boolean hasArmor, AuctionItem knockbackCrusherSword, boolean crusherSwordPage) {
    }
    private record AverageCandidate(double pricePerUnit, long totalPrice, int quantity) {
    }

    private enum AverageSellState {
        IDLE,
        WAITING_AUCTION,
        SCANNING,
        FINALIZING
    }

    private enum AutoSellState {
        IDLE,
        GOING_RESOURCE,
        RESOURCE_READY,
        GOING_SALE,
        SALE_READY,
        GOING_TRASH,
        TRASH_READY,
        OPENING_CONTAINER,
        LOOTING_CONTAINER,
        OPENING_TRASH,
        DUMPING_TRASH,
        SELL_NEXT,
        SELLING,
        RETRY_AUCTION,
        WAITING_SELL_RESULT,
        WAITING_SLOT
    }

    private static final class ExpressionParser {
        private final String expression;
        private int position;

        private ExpressionParser(String expression) {
            this.expression = expression;
        }

        private double parse() {
            double value = parseExpression();
            skipSpaces();
            if (position != expression.length()) {
                throw new IllegalArgumentException("Unexpected character");
            }
            return value;
        }

        private double parseExpression() {
            double value = parseTerm();
            while (true) {
                skipSpaces();
                if (consume('+')) value += parseTerm();
                else if (consume('-')) value -= parseTerm();
                else return value;
            }
        }

        private double parseTerm() {
            double value = parseFactor();
            while (true) {
                skipSpaces();
                if (consume('*')) {
                    value *= parseFactor();
                } else if (consume('/')) {
                    double divisor = parseFactor();
                    if (divisor == 0.0D) throw new IllegalArgumentException("Division by zero");
                    value /= divisor;
                } else {
                    return value;
                }
            }
        }

        private double parseFactor() {
            skipSpaces();
            if (consume('+')) return parseFactor();
            if (consume('-')) return -parseFactor();

            if (consume('(')) {
                double value = parseExpression();
                skipSpaces();
                if (!consume(')')) throw new IllegalArgumentException("Missing closing bracket");
                return value;
            }

            int start = position;
            boolean decimalPoint = false;
            while (position < expression.length()) {
                char current = expression.charAt(position);
                if (Character.isDigit(current)) {
                    position++;
                } else if ((current == '.' || current == ',') && !decimalPoint) {
                    decimalPoint = true;
                    position++;
                } else {
                    break;
                }
            }

            if (start == position) throw new IllegalArgumentException("Expected number");
            return Double.parseDouble(expression.substring(start, position).replace(',', '.'));
        }

        private boolean consume(char expected) {
            if (position < expression.length() && expression.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void skipSpaces() {
            while (position < expression.length() && Character.isWhitespace(expression.charAt(position))) {
                position++;
            }
        }
    }
}
