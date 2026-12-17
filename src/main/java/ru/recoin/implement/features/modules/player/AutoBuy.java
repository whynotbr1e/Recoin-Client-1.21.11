package ru.recoin.implement.features.modules.player;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.auction.AuctionPriceParser;
import ru.recoin.common.util.auction.AuctionListingUtil;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.keyboard.KeyEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.features.modules.render.AuctionHelper;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ThreadLocalRandom;

public final class AutoBuy extends Module {
    private static final Pattern PRICE_LINE = Pattern.compile("(?:цена|стоимость|price|cost|за|[$₽])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern COMPACT_PRICE = Pattern.compile("([0-9]+(?:[.,][0-9]+)?)\\s*([kкmм])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern PLAIN_PRICE = Pattern.compile("([0-9][0-9\\s.,]{0,18})");
    private static final Pattern PURCHASE_PRICE = Pattern.compile("(?:за|for)\\s*[$₽]?\\s*([0-9][0-9\\s.,]*)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final long PURCHASE_TIMEOUT = 10_000L;
    private static final long PARSE_RESULT_TIMEOUT = 2_000L;
    private static final long PARSE_SCREEN_TIMEOUT = 4_000L;
    private static final List<CatalogItem> FUNTIME = FunTimeCatalog.ORDERED_ITEMS;
    private static final List<CatalogItem> SPOOKY = FUNTIME.stream().map(item -> switch (item.name()) {
        case "Явная пыль" -> ci(item.name(), Items.GLOWSTONE_DUST);
        case "Дезориентация" -> ci(item.name(), Items.POTION);
        case "Трапка" -> ci(item.name(), Items.POPPED_CHORUS_FRUIT);
        default -> item;
    }).toList();
    private static final Set<String> SPOOKY_NAMES = FunTimeCatalog.BY_NAME.keySet();
    public final SelectSetting serverMode = new SelectSetting("Режим сервера", "Auction parser")
            .value("FunTime", "SpookyTime").selected("FunTime");

    private boolean isFunTime() {
        return serverMode.isSelected("FunTime");
    }
    public final BooleanSetting autoReparse = new BooleanSetting("Auto ReParse", "Повторный парсинг цен").setValue(false);
    public final ValueSetting reparseEvery = new ValueSetting("ReParse Every (min)", "Интервал парсинга")
            .setValue(30).range(5, 240).step(5).visible(autoReparse::isValue);
    public final ValueSetting parserDiscount = new ValueSetting("Parser Discount (%)", "Процент ниже минимальной цены")
            .setValue(20).range(0, 100).step(1).visible(() -> false);
    public final ValueSetting buyCooldown = new ValueSetting("Buy Cooldown (ms)", "Задержка покупки")
            .setValue(100).range(100, 5000).step(50);
    public final ValueSetting confirmCooldown = new ValueSetting("Confirm Cooldown (ms)", "Задержка подтверждения")
            .setValue(50).range(0, 1000).step(10);
    public final BooleanSetting detectAuctionSlowdown = new BooleanSetting("Detect Auction Slowdown", "Замер лагов аукциона").setValue(true);
    public final BooleanSetting autoFixSlowdown = new BooleanSetting("Auto Fix Slowdown", "Переоткрыть зависший аукцион")
            .setValue(true).visible(detectAuctionSlowdown::isValue);
    public final BooleanSetting lagStatsInChat = new BooleanSetting("Lag Statistics In Chat", "Статистика задержек")
            .setValue(true).visible(detectAuctionSlowdown::isValue);
    private final LinkedHashMap<String, Long> prices = new LinkedHashMap<>();
    private final Deque<Purchase> purchaseHistory = new ArrayDeque<>();
    private final Deque<PurchaseAttempt> purchaseAttempts = new ArrayDeque<>();
    private Candidate pendingPurchase;
    private Candidate observedLot;
    private Candidate lastFunTimeClick;
    private long lastFunTimeClickAt;
    private long buyAt;
    private long confirmAt;
    private long refreshAt;
    private long refreshTimeout;
    private int refreshSyncId;
    private int refreshRevision;
    private boolean funTimeActive;
    private long pendingPurchaseAt;
    private long lastRejectedConfirmNotice;
    private long nextAction;
    private long lastParseReset;
    private long nextAnarchySwap;
    private long auctionReopenAt;
    private boolean auctionEnabled;
    private final Deque<String> parseQueue = new ArrayDeque<>();
    private String parseItemName;
    private long parseSearchSentAt;
    private long nextParseCommandAt;
    private int parsePreviousSyncId;
    private int parseUpdatedCount;
    private int parseSkippedCount;
    private boolean parseActive;
    private long shakeUpdatedAt;
    private long nextShakeTargetAt;
    private float shakeYaw;
    private float shakePitch;
    private float shakeTargetYaw;
    private float shakeTargetPitch;
    private float shakeSpeed;
    private float appliedShakeYaw;
    private float appliedShakePitch;
    private long refreshSentAt;
    private long refreshSignature;
    private long lagTotal;
    private long lagMaximum;
    private int lagSamples;
    private long nextLagReportAt;

    public AutoBuy() {
        super("AutoBuy", "Auto Buy", ModuleCategory.MISC);
        setup(serverMode, autoReparse, reparseEvery, parserDiscount,
                buyCooldown, confirmCooldown, detectAuctionSlowdown, autoFixSlowdown,
                lagStatsInChat);
    }

    public static AutoBuy getInstance() {
        return Instance.get(AutoBuy.class);
    }

    @Override
    public void activate() {
        auctionEnabled = false;
        resetFunTime();
        pendingPurchase = null;
        purchaseAttempts.clear();
        cancelPriceParse();
        long now = System.currentTimeMillis();
        lastParseReset = now;
        scheduleNextAnarchySwap(now);
        resetSlowdownTracking(now);
        super.activate();
    }

    @Override
    public void deactivate() {
        auctionEnabled = false;
        resetFunTime();
        pendingPurchase = null;
        purchaseAttempts.clear();
        cancelPriceParse();
        resetCameraShake();
        super.deactivate();
    }

    @EventHandler
    public void onParseCancelKey(KeyEvent event) {
        if (parseActive && event.isKeyDown(GLFW.GLFW_KEY_ESCAPE, true)) {
            cancelPriceParse();
            sendParseMessage("Парсинг отменён");
        }
    }

    private void resetFunTime() {
        funTimeActive = isFunTime();
        observedLot = lastFunTimeClick = null;
        buyAt = confirmAt = refreshAt = refreshTimeout = nextAction = 0L;
        pendingPurchase = null;
        auctionReopenAt = 0L;
    }

    private static boolean sameLot(Candidate previous, ItemStack stack, long price) {
        return previous != null && previous.price == price && previous.stack.getCount() == stack.getCount()
                && ItemStack.areItemsAndComponentsEqual(previous.stack, stack);
    }

    private boolean readyToBuy(Candidate lot, long now) {
        if (!sameLot(observedLot, lot.stack, lot.price) || observedLot.slot != lot.slot
                || !observedLot.name.equals(lot.name)) {
            observedLot = lot;
            buyAt = now + ThreadLocalRandom.current().nextInt(150, 201);
            return false;
        }
        if (now < buyAt) return false;
        observedLot = null;
        lastFunTimeClick = lot;
        lastFunTimeClickAt = now;
        confirmAt = 0L;
        return true;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        boolean funTime = isFunTime();
        if (funTimeActive != funTime) {
            resetFunTime();
            cancelPriceParse();
            scheduleNextAnarchySwap(System.currentTimeMillis());
        }
        if (mc.player == null || mc.interactionManager == null) return;
        long now = System.currentTimeMillis();
        if (funTime && !auctionEnabled && !parseActive && !autoReparse.isValue()) return;
        if (funTime && pendingPurchase != null && now - pendingPurchaseAt >= 5000L) pendingPurchase = null;
        boolean waiting = funTime && auctionEnabled && pendingPurchase != null;
        purchaseAttempts.removeIf(attempt -> now - attempt.clickedAt > PURCHASE_TIMEOUT);
        if (!waiting && autoReparse.isValue() && !parseActive
                && now - lastParseReset >= (long)(reparseEvery.getValue() * 60_000L)
                && mc.currentScreen instanceof HandledScreen<?> current && isAuctionScreen(current)) {
            startPriceParse(now);
        }
        if (parseActive) {
            tickPriceParse(now);
            return;
        }
        if (auctionEnabled && auctionReopenAt != 0L && now >= auctionReopenAt) {
            auctionReopenAt = 0L;
            if (mc.currentScreen != null) mc.player.closeHandledScreen();
            mc.player.networkHandler.sendChatCommand("ah");
            nextAction = now + 1_000L;
            return;
        }
        if (!(mc.currentScreen instanceof HandledScreen<?> screen)) {
            observedLot = null;
            return;
        }
        if (now < nextAction && !waiting) return;
        String title = normalize(screen.getTitle().getString());
        if (isConfirm(title)) {
            if (!auctionEnabled) return;
            if (funTime && !waiting) return;
            if (waiting) {
                if (confirmAt == 0L) confirmAt = now + ThreadLocalRandom.current().nextInt(150, 221);
                if (now < confirmAt) return;
            }
            Slot confirm = findConfirm(screen);
            if (waiting && confirm == null) return;
            boolean allowed = confirm != null && pendingPurchase != null
                    && now - pendingPurchaseAt < 5_000L && confirmPriceAllowed(screen, pendingPurchase);
            if (allowed) {
                click(screen, confirm);
            } else {
                purchaseAttempts.removeIf(attempt -> attempt.candidate == pendingPurchase);
                mc.player.closeHandledScreen();
                auctionReopenAt = now + 300L;
                if (now - lastRejectedConfirmNotice > 5_000L) {
                    sendParseMessage("Покупка отменена: цену подтверждения нельзя безопасно проверить");
                    lastRejectedConfirmNotice = now;
                }
            }
            pendingPurchase = null;
            nextAction = now + confirmCooldown.getInt();
            return;
        }
        if (!isAuction(title) || (funTime && !auctionEnabled)) return;
        if (waiting) {
            if (now - pendingPurchaseAt < 1300L || now < nextAction) return;
            pendingPurchase = null;
        }
        if (trackAuctionSlowdown(screen, now)) return;
        if (funTime && now < refreshTimeout) {
            var handler = screen.getScreenHandler();
            if (handler.syncId == refreshSyncId && handler.getRevision() == refreshRevision) return;
            refreshTimeout = 0L;
        }

        Candidate best = null;
        double bestRatio = Double.POSITIVE_INFINITY;
        long balance = auctionEnabled ? AuctionHelper.readScoreboardBalance() : Long.MAX_VALUE;
        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (!slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            List<Text> tooltip = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (AuctionListingUtil.isUnavailable(stack, tooltip)) continue;
            long totalPrice = funTime ? AuctionPriceParser.getNightixTotal(tooltip)
                    : AuctionPriceParser.getTooltipTotal(tooltip);
            if (totalPrice <= 0) continue;
            if (funTime && now - lastFunTimeClickAt < 5000L && sameLot(lastFunTimeClick, stack, totalPrice)) continue;
            for (Map.Entry<String, Long> wanted : prices.entrySet()) {
                CatalogItem item = catalogItem(wanted.getKey());
                if (item == null || !matchesListing(item, stack, tooltip)) continue;
                long limit = wanted.getValue() * Math.max(1, stack.getCount());
                if (totalPrice > limit || totalPrice > balance) continue;
                double ratio = funTime ? (double) totalPrice / limit : totalPrice;
                if (ratio < bestRatio) {
                    bestRatio = ratio;
                    best = new Candidate(slot, totalPrice, wanted.getKey(), stack.copy());
                }
                if (funTime) break;
            }
        }
        if (!auctionEnabled) return;
        if (best != null) {
            if (funTime && !readyToBuy(best, now)) return;
            pendingPurchase = best;
            pendingPurchaseAt = now;
            purchaseAttempts.addLast(new PurchaseAttempt(best, now));
            while (purchaseAttempts.size() > 16) purchaseAttempts.removeFirst();
            mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, best.slot.id, 0,
                    SlotActionType.QUICK_MOVE, mc.player);
            nextAction = now + buyCooldown.getInt();
            return;
        }
        if (funTime) {
            observedLot = null;
            if (now >= nextAnarchySwap) {
                swapToNextAnarchy();
                scheduleNextAnarchySwap(now);
                auctionReopenAt = now + ThreadLocalRandom.current().nextInt(10000, 11001);
                nextAction = auctionReopenAt;
                return;
            }
            if (now < refreshAt) return;
            refreshAt = now + ThreadLocalRandom.current().nextInt(500, 801);
        }
        Slot refresh = findRefreshButton(screen);
        if (refresh != null) {
            if (funTime) {
                refreshSyncId = screen.getScreenHandler().syncId;
                refreshRevision = screen.getScreenHandler().getRevision();
                refreshTimeout = now + 1500L;
            }
            click(screen, refresh);
            if (detectAuctionSlowdown.isValue()) {
                refreshSentAt = now;
                refreshSignature = auctionSignature(screen);
            }
        }
        if (!funTime) nextAction = now + 300L;
    }

    public List<CatalogItem> catalog() {
        return serverMode.isSelected("SpookyTime") ? SPOOKY : FUNTIME;
    }
    public Map<String, Long> selectedPrices() {
        Map<String, Long> visible = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : prices.entrySet()) {
            if (isFunTime() ? FunTimeCatalog.BY_NAME.containsKey(entry.getKey())
                    : SPOOKY_NAMES.contains(entry.getKey())) {
                visible.put(entry.getKey(), entry.getValue());
            }
        }
        return Collections.unmodifiableMap(visible);
    }
    public boolean selected(String name) { return prices.containsKey(name); }
    public void toggle(CatalogItem item) {
        if (prices.containsKey(item.name)) prices.remove(item.name); else prices.put(item.name, 500_000L);
    }
    public void changePrice(String name, long delta) {
        prices.computeIfPresent(name, (key, value) -> Math.max(1L, Math.min(1_000_000_000L, value + delta)));
    }

    public void setPrice(CatalogItem item, long value) {
        prices.put(item.name(), Math.max(1L, Math.min(1_000_000_000L, value)));
    }

    public void searchOnAuction(CatalogItem item) {
        if (mc.player == null || mc.player.networkHandler == null) return;
        mc.setScreen(null);
        mc.player.networkHandler.sendChatCommand("ah search " + item.name());
    }

    public boolean isAuctionEnabled() {
        return auctionEnabled;
    }

    public List<Purchase> purchaseHistory() {
        return List.copyOf(purchaseHistory);
    }

    public void toggleAuctionEnabled() {
        auctionEnabled = !auctionEnabled;
        if (isFunTime() || funTimeActive) resetFunTime();
        long now = System.currentTimeMillis();
        nextAction = now;
        if (auctionEnabled) scheduleNextAnarchySwap(now);
        else {
            auctionReopenAt = 0L;
            resetCameraShake();
        }
    }

    public void requestPriceParse() {
        if (!(mc.currentScreen instanceof HandledScreen<?> screen) || !isAuctionScreen(screen)) {
            sendParseMessage("Открой аукцион перед запуском парсера");
            return;
        }
        if (parseActive) {
            sendParseMessage("Парсер уже ищет предметы");
            return;
        }
        startPriceParse(System.currentTimeMillis());
    }

    private void startPriceParse(long now) {
        parseQueue.clear();
        selectedPrices().keySet().forEach(parseQueue::addLast);
        if (parseQueue.isEmpty()) {
            sendParseMessage("Сначала выбери предметы в AutoBuy");
            lastParseReset = now;
            return;
        }
        if (isFunTime()) {
            observedLot = pendingPurchase = null;
            auctionReopenAt = 0L;
        }
        parseActive = true;
        parseItemName = null;
        parseSearchSentAt = 0L;
        nextParseCommandAt = now;
        parsePreviousSyncId = -1;
        parseUpdatedCount = parseSkippedCount = 0;
        lastParseReset = now;
        sendParseMessage("Поиск цен для " + parseQueue.size() + " предметов запущен");
    }

    private void tickPriceParse(long now) {
        if (mc.player == null || mc.player.networkHandler == null) {
            cancelPriceParse();
            return;
        }
        if (mc.currentScreen != null && !(mc.currentScreen instanceof HandledScreen<?>)) {
            cancelPriceParse();
            sendParseMessage("Парсинг остановлен: открыто другое меню");
            return;
        }
        if (parseItemName == null) {
            if (now < nextParseCommandAt) return;
            if (parseQueue.isEmpty()) {
                finishPriceParse(now);
                return;
            }
            parseItemName = parseQueue.removeFirst();
            parsePreviousSyncId = mc.currentScreen instanceof HandledScreen<?> screen
                    ? screen.getScreenHandler().syncId : -1;
            if (mc.currentScreen instanceof HandledScreen<?>) mc.player.closeHandledScreen();
            mc.player.networkHandler.sendChatCommand("ah search " + parseItemName);
            parseSearchSentAt = now;
            nextParseCommandAt = now + 1_500L;
            return;
        }
        if (mc.currentScreen instanceof HandledScreen<?> screen
                && screen.getScreenHandler().syncId != parsePreviousSyncId
                && now - parseSearchSentAt >= 800L) {
            long marketPrice = parseAuctionPrice(screen, parseItemName);
            if (marketPrice > 0L) {
                double multiplier = 1.0D - getParserDiscount() / 100.0D;
                prices.put(parseItemName, Math.max(1L,
                        Math.min(1_000_000_000L, Math.round(marketPrice * multiplier))));
                parseUpdatedCount++;
                parseItemName = null;
                nextParseCommandAt = Math.max(nextParseCommandAt, now + 500L);
                return;
            }
            if (now - parseSearchSentAt >= PARSE_RESULT_TIMEOUT) {
                skipParseItem(now);
                return;
            }
        }
        if (now - parseSearchSentAt >= PARSE_SCREEN_TIMEOUT) {
            skipParseItem(now);
        }
    }

    private void skipParseItem(long now) {
        parseSkippedCount++;
        parseItemName = null;
        nextParseCommandAt = Math.max(nextParseCommandAt, now + 500L);
    }

    private long parseAuctionPrice(HandledScreen<?> screen, String name) {
        boolean funTime = isFunTime();
        CatalogItem wanted = funTime ? FunTimeCatalog.BY_NAME.get(name)
                : SPOOKY.stream().filter(item -> item.name().equals(name)).findFirst().orElse(null);
        if (wanted == null) return -1L;
        String expectedName = normalize(name);
        List<Long> unitPrices = new ArrayList<>();
        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (!slot.hasStack()) continue;
            ItemStack stack = slot.getStack();
            List<Text> tooltip = stack.getTooltip(Item.TooltipContext.create(mc.world), mc.player,
                    mc.options.advancedItemTooltips ? TooltipType.ADVANCED : TooltipType.BASIC);
            if (AuctionListingUtil.isUnavailable(stack, tooltip)) continue;
            boolean sameItem = stack.getItem() == wanted.item();
            boolean sameName = normalize(stack.getName().getString()).contains(expectedName);
            if (!sameItem && !sameName) continue;
            if (funTime) {
                if (!FunTimeItemMatcher.matches(wanted, stack, tooltip)) continue;
                long total = AuctionPriceParser.getNightixTotal(tooltip);
                if (total > 0) unitPrices.add(Math.max(1L, total / Math.max(1, stack.getCount())));
                continue;
            }
            if (!sameName && !stackText(stack).contains(expectedName)) continue;
            long unitPrice = AuctionPriceParser.getMarketUnitPrice(tooltip, stack.getCount());
            if (unitPrice > 0L) unitPrices.add(unitPrice);
        }
        if (unitPrices.isEmpty()) return -1L;
        if (funTime) return Collections.min(unitPrices);
        unitPrices.sort(Long::compareTo);
        int sampleSize = Math.min(5, unitPrices.size());
        double sum = 0.0D;
        for (int i = 0; i < sampleSize; i++) sum += unitPrices.get(i);
        return Math.max(1L, Math.round(sum / sampleSize));
    }

    private void finishPriceParse(long now) {
        int updated = parseUpdatedCount;
        int skipped = parseSkippedCount;
        cancelPriceParse();
        sendParseMessage("Цены обновлены: " + updated + ", без подходящих лотов: " + skipped);
        if (mc.player != null && mc.player.networkHandler != null) {
            if (mc.currentScreen instanceof HandledScreen<?>) mc.player.closeHandledScreen();
            mc.player.networkHandler.sendChatCommand("ah");
            nextAction = now + 1_000L;
        }
    }

    private void cancelPriceParse() {
        parseActive = false;
        parseQueue.clear();
        parseItemName = null;
        parseSearchSentAt = nextParseCommandAt = 0L;
        parsePreviousSyncId = -1;
    }

    @EventHandler
    public void onPurchaseMessage(PacketEvent event) {
        if (!event.isReceive() || !(event.getPacket() instanceof GameMessageS2CPacket packet)) return;
        String message = packet.content().getString().toLowerCase(Locale.ROOT);
        if (message.contains("у вас купили") || message.contains("у вас приобрели")) return;
        boolean successful = message.contains("вы успешно купили") || message.contains("вы приобрели")
                || message.contains("успешная покупка") || message.contains("успешно куплен")
                || message.contains("предмет куплен") || message.contains("товар куплен")
                || message.contains("успешно приобр") || message.contains("покупка совершена")
                || message.contains("you bought") || message.contains("purchase successful");
        if (!successful) return;
        mc.execute(() -> recordPurchase(message));
    }

    private void recordPurchase(String message) {
        long now = System.currentTimeMillis();
        purchaseAttempts.removeIf(attempt -> now - attempt.clickedAt > PURCHASE_TIMEOUT);
        Matcher priceMatcher = PURCHASE_PRICE.matcher(message);
        long paidPrice = -1L;
        if (priceMatcher.find()) {
            try {
                paidPrice = Long.parseLong(priceMatcher.group(1).replaceAll("[^0-9]", ""));
            } catch (NumberFormatException ignored) {
                paidPrice = -1L;
            }
        }
        PurchaseAttempt matched = null;
        for (Iterator<PurchaseAttempt> iterator = purchaseAttempts.descendingIterator(); iterator.hasNext();) {
            PurchaseAttempt attempt = iterator.next();
            Candidate candidate = attempt.candidate;
            if (!message.contains(normalize(candidate.name))
                    && !message.contains(normalize(candidate.stack.getName().getString()))) continue;
            if (matched == null) matched = attempt;
            if (paidPrice > 0L && candidate.price == paidPrice) {
                matched = attempt;
                break;
            }
        }
        if (matched == null) return;
        purchaseAttempts.remove(matched);
        Candidate bought = matched.candidate;
        if (pendingPurchase == bought) pendingPurchase = null;
        purchaseHistory.addFirst(new Purchase(bought.stack.copy(), bought.name,
                paidPrice > 0L ? paidPrice : bought.price, now));
        while (purchaseHistory.size() > 81) purchaseHistory.removeLast();
    }

    private CatalogItem catalogItem(String name) {
        if (isFunTime()) return FunTimeCatalog.BY_NAME.get(name);
        for (CatalogItem item : SPOOKY) if (item.name().equals(name)) return item;
        return null;
    }

    private boolean matchesListing(CatalogItem item, ItemStack stack, List<Text> tooltip) {
        if (isFunTime()) return FunTimeItemMatcher.matches(item, stack, tooltip);
        return matchesSpookyListing(item, stack, tooltip);
    }

    public static List<CatalogItem> spookyAccessories() {
        return SPOOKY.stream().filter(item -> item.name().startsWith("Сфера ")
                || item.name().startsWith("Талисман ")).toList();
    }

    public static CatalogItem spookyItem(String name) {
        return SPOOKY.stream().filter(item -> item.name().equals(name)).findFirst().orElseThrow();
    }

    public static boolean matchesSpookyListing(CatalogItem item, ItemStack stack, List<Text> tooltip) {
        if (stack.getItem() != item.item()) return false;
        if (!FunTimeItemMatcher.matchesSpooky(item.name(), stack, tooltip)) return false;
        String expected = normalize(item.name());
        String actual = normalize(stack.getName().getString());
        return actual.equals(expected) || actual.matches(".*(?<![\\p{L}\\p{N}])" + Pattern.quote(expected)
                + "(?![\\p{L}\\p{N}]).*");
    }

    private boolean confirmPriceAllowed(HandledScreen<?> screen, Candidate purchase) {
        Long limit = prices.get(purchase.name);
        if (limit == null || purchase.price > limit * Math.max(1, purchase.stack.getCount())) return false;
        long confirmedPrice = -1L;
        boolean itemVerified = !isFunTime();
        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSlots; i++) {
            ItemStack stack = screen.getScreenHandler().getSlot(i).getStack();
            if (stack.isEmpty()) continue;
            if (!isGreenConfirmItem(stack) && (stack.getItem() != purchase.stack.getItem()
                    || !normalize(stack.getName().getString()).equals(normalize(purchase.stack.getName().getString())))) continue;
            List<Text> tooltip = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (AuctionListingUtil.isUnavailable(stack, tooltip)) continue;
            if (isFunTime() && !isGreenConfirmItem(stack)) {
                CatalogItem wanted = catalogItem(purchase.name);
                if (wanted == null || stack.getCount() != purchase.stack.getCount()
                        || !matchesListing(wanted, stack, tooltip)) return false;
                itemVerified = true;
            }
            long price = isFunTime() ? AuctionPriceParser.getNightixTotal(tooltip) : AuctionPriceParser.getTooltipTotal(tooltip);
            if (price > 0L) confirmedPrice = Math.max(confirmedPrice, price);
        }
        return itemVerified && confirmedPrice > 0L && confirmedPrice <= purchase.price
                && confirmedPrice <= limit * Math.max(1, purchase.stack.getCount());
    }

    private void sendParseMessage(String message) {
        if (mc.player == null) return;
        mc.player.sendMessage(ru.recoin.common.QuickLogger.clientMessage(Text.literal("§7[AutoBuy] §f" + message)), false);
    }

    public int getParserDiscount() {
        return parserDiscount.getInt();
    }

    public boolean isPriceParseActive() {
        return parseActive;
    }

    public void setParserDiscount(int discount) {
        parserDiscount.setValue(Math.max(0, Math.min(100, discount)));
    }

    public boolean isAuctionScreen(HandledScreen<?> screen) {
        return screen != null && isAuction(normalize(screen.getTitle().getString()));
    }

    private void swapToNextAnarchy() {
        if (mc.player == null || mc.player.networkHandler == null) return;
        int current = ServerUtil.getAnarchy();
        int next;
        if (current >= 1 && current < 114) next = current + 1;
        else if (current == 114) next = 201;
        else if (current >= 201 && current < 236) next = current + 1;
        else if (current == 236) next = 301;
        else if (current >= 301 && current < 325) next = current + 1;
        else if (current == 325) next = 501;
        else if (current >= 501 && current < 516) next = current + 1;
        else if (current == 516) next = 901;
        else if (current >= 901 && current < 904) next = current + 1;
        else next = 1;
        mc.player.networkHandler.sendChatCommand("an" + next);
    }

    private void click(HandledScreen<?> screen, Slot slot) {
        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slot.id, 0, SlotActionType.PICKUP, mc.player);
    }
    private Slot findConfirm(HandledScreen<?> screen) {
        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        Slot green = null;
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (!slot.hasStack() || !isGreenConfirmItem(slot.getStack())) continue;
            if (i == 10) return slot;
            if (green == null) green = slot;
        }
        return green;
    }
    private boolean isGreenConfirmItem(ItemStack stack) {
        return stack.isOf(Items.LIME_STAINED_GLASS_PANE)
                || stack.isOf(Items.GREEN_STAINED_GLASS_PANE)
                || stack.isOf(Items.LIME_STAINED_GLASS)
                || stack.isOf(Items.GREEN_STAINED_GLASS);
    }
    private String stackText(ItemStack stack) {
        StringBuilder text = new StringBuilder(normalize(stack.getName().getString()));
        for (Text line : stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC))
            text.append(' ').append(normalize(line.getString()));
        return text.toString();
    }
    @EventHandler
    public void onRender(DrawEvent event) {
        if (mc.player != null) applyServerCameraShake();
    }

    private Slot findRefreshButton(HandledScreen<?> screen) {
        Slot result = null;
        int containerSlots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (!slot.hasStack()) continue;
            String text = stackText(slot.getStack());
            if (text.contains("обнов") || text.contains("refresh") || text.contains("перезагруз")
                    || (isFunTime() && text.contains("⟲"))) {
                if (result == null || slot.id > result.id) result = slot;
            }
        }
        return result;
    }

    private void scheduleNextAnarchySwap(long now) {
        nextAnarchySwap = now + ThreadLocalRandom.current().nextLong(50_000L, 65_001L);
    }

    public boolean isCameraShakeActive() {
        return isState() && isFunTime() && auctionEnabled && mc.player != null
                && mc.currentScreen instanceof HandledScreen<?> screen
                && isAuctionScreen(screen);
    }

    public float[] cameraShake(float yaw, float pitch) {
        if (!isCameraShakeActive()) {
            resetCameraShake();
            return new float[]{yaw, pitch};
        }
        long now = System.nanoTime();
        if (shakeUpdatedAt == 0L) shakeUpdatedAt = now;
        float delta = Math.min(0.05F, (now - shakeUpdatedAt) / 1_000_000_000.0F);
        shakeUpdatedAt = now;
        if (now >= nextShakeTargetAt) {
            shakeTargetYaw = (float) ThreadLocalRandom.current().nextDouble(-1.35D, 1.35D);
            shakeTargetPitch = (float) ThreadLocalRandom.current().nextDouble(-0.85D, 0.85D);
            shakeSpeed = (float) ThreadLocalRandom.current().nextDouble(10.0D, 22.0D);
            nextShakeTargetAt = now + ThreadLocalRandom.current().nextLong(35_000_000L, 90_000_001L);
        }
        float factor = Math.min(1.0F, delta * shakeSpeed);
        shakeYaw += (shakeTargetYaw - shakeYaw) * factor;
        shakePitch += (shakeTargetPitch - shakePitch) * factor;
        return new float[]{yaw + shakeYaw, Math.max(-90.0F, Math.min(90.0F, pitch + shakePitch))};
    }

    private void resetCameraShake() {
        shakeUpdatedAt = nextShakeTargetAt = 0L;
        shakeYaw = shakePitch = shakeTargetYaw = shakeTargetPitch = 0.0F;
    }

    private void applyServerCameraShake() {
        if (!isCameraShakeActive()) {
            if (appliedShakeYaw != 0.0F || appliedShakePitch != 0.0F) {
                mc.player.setYaw(mc.player.getYaw() - appliedShakeYaw);
                mc.player.setPitch(Math.max(-90.0F, Math.min(90.0F, mc.player.getPitch() - appliedShakePitch)));
            }
            appliedShakeYaw = appliedShakePitch = 0.0F;
            resetCameraShake();
            return;
        }
        cameraShake(0.0F, 0.0F);
        mc.player.setYaw(mc.player.getYaw() + shakeYaw - appliedShakeYaw);
        mc.player.setPitch(Math.max(-90.0F, Math.min(90.0F,
                mc.player.getPitch() + shakePitch - appliedShakePitch)));
        appliedShakeYaw = shakeYaw;
        appliedShakePitch = shakePitch;
    }

    private boolean trackAuctionSlowdown(HandledScreen<?> screen, long now) {
        if (!detectAuctionSlowdown.isValue()) {
            refreshSentAt = 0L;
            return false;
        }
        if (refreshSentAt != 0L && auctionSignature(screen) != refreshSignature) {
            long latency = now - refreshSentAt;
            lagTotal += latency;
            lagMaximum = Math.max(lagMaximum, latency);
            lagSamples++;
            refreshSentAt = 0L;
        }
        if (lagStatsInChat.isValue() && lagSamples > 0 && now >= nextLagReportAt) {
            mc.player.sendMessage(ru.recoin.common.QuickLogger.clientMessage(Text.literal(String.format(Locale.ROOT,
                    "§7[AutoBuy] Отклик аукциона: §f%d ms §7(макс. §f%d ms§7)",
                    lagTotal / lagSamples, lagMaximum))), false);
            lagTotal = lagMaximum = 0L;
            lagSamples = 0;
            nextLagReportAt = now + 5_000L;
        }
        if (refreshSentAt != 0L && now - refreshSentAt >= 3_500L && autoFixSlowdown.isValue()) {
            refreshSentAt = 0L;
            mc.player.closeHandledScreen();
            mc.player.networkHandler.sendChatCommand("ah");
            nextAction = now + 1_000L;
            return true;
        }
        return false;
    }

    private long auctionSignature(HandledScreen<?> screen) {
        long signature = 1L;
        int slots = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < slots; i++) {
            ItemStack stack = screen.getScreenHandler().getSlot(i).getStack();
            signature = signature * 31L + stack.getItem().hashCode();
            signature = signature * 31L + stack.getCount();
            signature = signature * 31L + stack.getComponents().hashCode();
        }
        return signature;
    }

    private void resetSlowdownTracking(long now) {
        refreshSentAt = refreshSignature = lagTotal = lagMaximum = 0L;
        lagSamples = 0;
        nextLagReportAt = now + 5_000L;
    }
    private boolean isAuction(String title) {
        return title.contains("аукцион") || title.contains("auction") || title.contains("поиск") || title.contains("товары");
    }
    private boolean isConfirm(String title) {
        return title.contains("подтверж") || title.contains("покуп") || title.contains("confirm");
    }
    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("§.", "").trim();
    }
    private static CatalogItem ci(String name, Item item) { return new CatalogItem(name, item); }
    public record CatalogItem(String name, Item item) {}
    public record Purchase(ItemStack stack, String name, long price, long timestamp) {}
    private record Candidate(Slot slot, long price, String name, ItemStack stack) {}
    private record PurchaseAttempt(Candidate candidate, long clickedAt) {}
}
