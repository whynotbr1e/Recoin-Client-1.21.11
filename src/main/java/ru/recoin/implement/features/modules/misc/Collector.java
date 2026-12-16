package ru.recoin.implement.features.modules.misc;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.common.util.auction.AuctionListingUtil;
import ru.recoin.common.util.auction.AuctionPriceParser;
import ru.recoin.common.util.entity.EntityCompat;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.misc.collector.CollectorCatalog;
import ru.recoin.implement.features.modules.misc.collector.CollectorItem;
import ru.recoin.implement.features.modules.player.AntiAFK;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.features.modules.render.AuctionHelper;
import ru.recoin.implement.screens.autobuy.CollectorScreen;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

import static ru.recoin.implement.features.modules.misc.collector.CollectorItem.normalize;

public final class Collector extends Module {
    private static final Pattern PAGE_NUMBER = Pattern.compile("(\\d{1,5})\\s*/\\s*(\\d{1,5})");
    private static final long RESPONSE_TIMEOUT = 4_000L;
    private static final long PURCHASE_TIMEOUT = 8_000L;
    private static final Comparator<Offer> BY_PRICE = Comparator.comparingLong(Offer::price);
    private final Path config = FabricLoader.getInstance().getConfigDir().resolve("recoin/collect.json");
    private List<CollectorItem> catalog = CollectorCatalog.defaults();
    private List<CollectorItem> queue = List.of();
    private java.util.function.LongConsumer priceCallback;
    private long quoteTotal;
    private boolean missingQuote;

    private int itemIndex;
    private int retryFailures;
    private int lastPageScanned;
    private int expectedPage;
    private boolean wokeForSearch;
    private boolean refreshRequested;
    private boolean purchaseRetryRequested;
    private long nextAction;
    private long deadline;
    private CollectorItem current;
    private GenericContainerScreen ownedScreen;
    private Offer cheapest;
    private Offer selectedOffer;
    private Purchase purchase;
    private String status = "Готов к запуску";

    public Collector() {
        super("Collector", ModuleCategory.MISC);
        try {
            CollectorCatalog.load(config, catalog);
        } catch (IOException invalid) {
            catalog = CollectorCatalog.defaults();
            status = "Ошибка чтения collect.json";
        }
        setup(new ButtonSetting("Запустить работу", "Собрать инвентарь через аукцион SpookyTime")
                        .setButtonName("Запустить").setRunnable(this::start),
                new ButtonSetting("Открыть редактор", "Предметы, количество и фильтры закупки")
                        .setButtonName("Открыть").setRunnable(() -> mc.setScreen(new CollectorScreen(this, mc.currentScreen))),
                new ButtonSetting("Остановить работу", "Прервать текущий сбор")
                        .setButtonName("Остановить").setRunnable(this::stop).visible(this::isCollecting));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (current != null) onGameMessage(normalize(message.getString()));
        });
    }

    public List<CollectorItem> items() { return catalog; }
    public boolean isCollecting() { return current != null; }
    public String status() { return status; }

    public void stop() { if (isCollecting()) finish("Сбор остановлен"); }

    public boolean save() {
        try {
            CollectorCatalog.save(config, catalog);
            return true;
        } catch (IOException failure) {
            report("Не удалось записать настройки Collector");
            return false;
        }
    }

    public void start() {
        start(catalog.stream().filter(CollectorItem::enabled).toList());
    }

    public void start(List<CollectorItem> items) {
        begin(items, null);
    }

    public void quote(List<CollectorItem> items, java.util.function.LongConsumer callback) {
        begin(items, callback);
    }

    private void begin(List<CollectorItem> items, java.util.function.LongConsumer callback) {
        if (isCollecting()) return;
        if (!ServerUtil.isSpookyTime() || mc.player == null || ServerUtil.getAnarchy() <= 0) {
            report("Войдите на анархию SpookyTime");
            return;
        }
        if (otherAuctionRunning() || mc.currentScreen instanceof GenericContainerScreen) {
            report("Закройте аукцион и остановите другие закупки");
            return;
        }
        if (items.isEmpty()) {
            report("Выберите предметы в редакторе");
            return;
        }
        if (!isState()) setState(true);
        queue = List.copyOf(items);
        priceCallback = callback;
        quoteTotal = 0;
        missingQuote = false;
        itemIndex = retryFailures = 0;
        mc.setScreen(null);
        advance();
    }

    @Override
    public void clearWorldState() {
        if (isCollecting()) finish("Сбор остановлен при смене мира");
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (isCollecting() && ownedScreen != null && mc.currentScreen == ownedScreen) {
            event.setDirectional(false, false, false, false);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (!isCollecting() || mc.player == null || mc.interactionManager == null) return;
        if (!ServerUtil.isSpookyTime() || otherAuctionRunning()) {
            finish("Сбор остановлен: аукцион занят или изменился сервер");
            return;
        }
        long now = System.currentTimeMillis();
        if (ownedScreen != null && !(mc.currentScreen instanceof GenericContainerScreen)) {
            ownedScreen = null;
            if (purchase == null) resetScan();
        }
        int count = countInInventory(current);
        if (purchase != null) {
            tickPurchase(now, count);
            return;
        }
        if (priceCallback == null && (!current.enabled() || count >= current.target())) {
            advance();
            return;
        }
        if (priceCallback == null && mc.player.getInventory().getEmptySlot() < 0) {
            finish("В инвентаре нет свободных слотов");
            return;
        }
        if (now < nextAction) return;
        if (deadline != 0L && now >= deadline) {
            if (priceCallback != null) {
                missingQuote = true;
                advance();
                return;
            }
            retrySearch("Аукцион не ответил вовремя");
            return;
        }
        if (mc.currentScreen instanceof GenericContainerScreen screen) {
            String title = normalize(screen.getTitle().getString());
            if (screen != ownedScreen) {
                if ((!refreshRequested && deadline == 0L)
                        || (!isResults(title) && !(refreshRequested && isConfirmation(title)))) return;
                ownedScreen = screen;
            }
            if (refreshRequested) {
                refreshAuction(screen);
            } else if (isResults(title)) tickResults(screen.getScreenHandler(), title, count);
        } else if (mc.currentScreen == null && deadline == 0L && mc.player.age >= 200
                && mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
            openSearch();
        }
    }

    private void tickResults(GenericContainerScreenHandler menu, String title, int count) {
        if (!menu.getCursorStack().isEmpty()) return;
        Page page = page(title, menu);
        if (expectedPage != 0 && page.number != expectedPage) return;
        expectedPage = 0;
        deadline = 0L;
        List<Offer> offers = offers(menu, page.number);
        if (priceCallback != null) {
            long unit = offers.stream().mapToLong(offer -> Math.ceilDiv(offer.price, offer.stack.getCount()))
                    .min().orElse(0L);
            if (unit == 0L) missingQuote = true;
            else quoteTotal += unit * current.target();
            advance();
            return;
        }
        if (current.scanPages()) {
            scan(menu, page, offers, count);
            return;
        }
        long minimum = offers.stream().mapToLong(Offer::price).min().orElse(0L);
        int missing = current.target() - count;
        int room = missing + Math.round(current.target() * 0.2F);
        List<Offer> affordable = offers.stream().filter(offer -> offer.price - minimum <= minimum
                && offer.stack.getCount() <= room).toList();
        Offer preferred = affordable.stream().filter(offer -> offer.stack.getCount() >= missing).min(BY_PRICE)
                .orElseGet(() -> affordable.stream().min(BY_PRICE).orElse(null));
        if (preferred != null) {
            beginPurchase(menu, preferred, count);
        } else if (page.number < page.total && page.number < 2 && turn(menu, page.number, true)) {
            delay(550, 120);
        } else {
            retrySearch("Подходящих лотов пока нет, продолжаю поиск");
        }
    }

    private void scan(GenericContainerScreenHandler menu, Page page, List<Offer> offers, int count) {
        if (selectedOffer == null) {
            if (page.number > lastPageScanned) {
                Offer local = offers.stream().min(BY_PRICE).orElse(null);
                if (local != null && (cheapest == null || local.price < cheapest.price)) cheapest = local;
                lastPageScanned = page.number;
            }
            if (page.number < Math.min(4, page.total) && turn(menu, page.number, true)) {
                delay(400, 120);
                return;
            }
            selectedOffer = cheapest;
            if (selectedOffer == null) {
                retrySearch("Подходящих лотов пока нет, продолжаю поиск");
                return;
            }
        }
        if (page.number == selectedOffer.page) {
            Offer found = offers.stream().filter(offer -> offer.price == selectedOffer.price).findFirst()
                    .orElseGet(() -> offers.stream().min(BY_PRICE).orElse(null));
            if (found == null) retrySearch("Лот исчез, повторяю поиск");
            else beginPurchase(menu, found, count);
        } else if (turn(menu, page.number, page.number < selectedOffer.page)) {
            delay(400, 120);
        } else {
            retrySearch("Не удалось открыть страницу с лотом");
        }
    }

    private List<Offer> offers(GenericContainerScreenHandler menu, int page) {
        List<Offer> offers = new ArrayList<>();
        ItemStack held = inventoryStacks().stream().filter(stack -> matches(current, stack)).findFirst().orElse(ItemStack.EMPTY);
        for (int i = 0; i < menu.getInventory().size(); i++) {
            Slot slot = menu.getSlot(i);
            ItemStack stack = slot.getStack();
            if (!current.acceptsType(stack)) continue;
            List<Text> tooltip = tooltip(stack);
            if (!current.matches(stack, tooltip) || AuctionListingUtil.isUnavailable(stack, tooltip)
                    || tooltip.stream().anyMatch(line -> normalize(line.getString()).contains("нажмите, чтобы забрать"))) continue;
            if (!held.isEmpty() && (!normalize(held.getName().getString()).equals(normalize(stack.getName().getString()))
                    || hasPotion(stack) && !Objects.equals(held.get(DataComponentTypes.POTION_CONTENTS),
                    stack.get(DataComponentTypes.POTION_CONTENTS)))) continue;
            double durability = stack.getMaxDamage() <= 0 ? 1.0
                    : (stack.getMaxDamage() - stack.getDamage()) / (double) stack.getMaxDamage();
            if (stack.isOf(Items.ELYTRA) && durability < 0.5 || stack.contains(DataComponentTypes.EQUIPPABLE)
                    && current.requiresMending() && durability < 0.7) continue;
            long price = AuctionPriceParser.getMarketTotalPrice(tooltip);
            if (price > 0L) offers.add(new Offer(page, slot.id, price, stack.copy()));
        }
        return offers;
    }

    private void beginPurchase(GenericContainerScreenHandler menu, Offer offer, int count) {
        long balance = AuctionHelper.readScoreboardBalance();
        if (balance != Long.MAX_VALUE && offer.price > balance) {
            finish("Недостаточно монет для покупки «" + current.name() + "»");
            return;
        }
        purchaseRetryRequested = false;
        purchase = new Purchase(offer, count, System.currentTimeMillis() + PURCHASE_TIMEOUT, false);
        click(menu, offer.slot);
        delay(200, 90);
    }

    private void tickPurchase(long now, int count) {
        GenericContainerScreen confirmation = null;
        if (mc.currentScreen instanceof GenericContainerScreen screen) {
            String title = normalize(screen.getTitle().getString());
            if (isConfirmation(title)) confirmation = screen;
            if (confirmation != null || isResults(title)) ownedScreen = screen;
        }
        if (count > purchase.inventoryBefore) {
            purchase = null;
            retryFailures = 0;
            resetScan();
            refreshRequested = count < current.target();
            delay(300, 80);
            return;
        }
        if (now >= purchase.deadline) {
            retrySearch("Покупка не подтверждена, повторяю поиск «" + current.name() + "»");
            return;
        }
        if (now < nextAction) return;
        if (purchaseRetryRequested && confirmation == null) {
            resetScan();
            refreshRequested = true;
            return;
        }
        if (purchase.confirmed || confirmation == null) return;
        var menu = confirmation.getScreenHandler();
        Slot confirm = confirmationButton(menu);
        if (confirm == null || !menu.getCursorStack().isEmpty()) return;
        long price = confirmationPrice(menu, confirm, purchase.offer.stack);
        if (price <= 0L || price > purchase.offer.price) {
            finish("Покупка отменена: цена в подтверждении выросла или не читается");
            return;
        }
        click(menu, confirm.id);
        purchaseRetryRequested = false;
        purchase = new Purchase(purchase.offer, purchase.inventoryBefore, now + PURCHASE_TIMEOUT, true);
    }

    private static Slot confirmationButton(GenericContainerScreenHandler menu) {
        Slot green = null;
        for (int i = 0; i < menu.getInventory().size(); i++) {
            Slot slot = menu.getSlot(i);
            ItemStack item = slot.getStack();
            if (item.isEmpty()) continue;
            String name = normalize(item.getName().getString()).replace('y', 'у').replace('k', 'к');
            if (name.contains("купить") || name.contains("подтвердить")) return slot;
            if ((item.isOf(Items.LIME_STAINED_GLASS_PANE) || item.isOf(Items.GREEN_STAINED_GLASS_PANE)
                    || item.isOf(Items.LIME_STAINED_GLASS) || item.isOf(Items.GREEN_STAINED_GLASS))
                    && (green == null || i == 10)) green = slot;
        }
        return green;
    }

    private static long confirmationPrice(GenericContainerScreenHandler menu, Slot button, ItemStack expected) {
        long price = AuctionPriceParser.getMarketTotalPrice(tooltip(button.getStack()));
        for (int i = 0; i < menu.getInventory().size(); i++) {
            ItemStack stack = menu.getSlot(i).getStack();
            if (stack.isOf(expected.getItem()) && stack.getCount() == expected.getCount()
                    && normalize(stack.getName().getString()).equals(normalize(expected.getName().getString()))) {
                price = Math.max(price, AuctionPriceParser.getMarketTotalPrice(tooltip(stack)));
            }
        }
        return price;
    }

    private void onGameMessage(String message) {
        if (message.contains("не так быстро") || message.contains("слишком быстро")) {
            long wait = retryWait();
            if (purchase != null) {
                purchase = new Purchase(purchase.offer, purchase.inventoryBefore,
                        System.currentTimeMillis() + wait + PURCHASE_TIMEOUT, false);
                purchaseRetryRequested = true;
            } else {
                resetScan();
                refreshRequested = true;
            }
            status = "Сервер просит подождать, повторю покупку";
            delay(wait, 250);
        } else if (message.contains("не хватает монет") || message.contains("недостаточно монет")) {
            if (purchase != null) finish("Недостаточно монет для продолжения сбора");
        } else if (purchase != null && (message.contains("товар уже купили") || message.contains("товар не актуален")
                || message.contains("лот уже куплен"))) {
            retrySearch("Лот уже куплен, повторяю поиск");
        } else if (deadline != 0L && (message.contains("недоступна в режиме afk") || message.contains("недоступна в режиме афк"))) {
            if (wokeForSearch || mc.currentScreen != null) finish("Аукцион недоступен в режиме AFK");
            else {
                wokeForSearch = true;
                AntiAFK.wakeForInteraction();
                retrySearch("Повторяю поиск после выхода из AFK");
            }
        }
    }

    private void advance() {
        if (current != null && priceCallback == null) {
            if (current.enabled()) report("Собрано: " + current.name());
        }
        closeAuction();
        resetScan();
        retryFailures = 0;
        wokeForSearch = false;
        current = null;
        while (itemIndex < queue.size()) {
            CollectorItem item = queue.get(itemIndex++);
            if (item.enabled() && (priceCallback != null || countInInventory(item) < item.target())) {
                current = item;
                report("Ищу: " + item.name());
                delay(1000, 300);
                return;
            }
        }
        if (priceCallback != null) {
            long result = missingQuote ? 0L : quoteTotal;
            var callback = priceCallback;
            priceCallback = null;
            finish(result > 0L ? "Стоимость сборки рассчитана" : "Для части предметов цены не найдены");
            callback.accept(result);
        } else finish("Все выбранные предметы собраны");
    }

    private void retrySearch(String reason) {
        resetScan();
        refreshRequested = true;
        status = reason;
        delay(retryWait(), 250);
    }

    private long retryWait() {
        long wait = Math.min(8_000L, 1_500L << Math.min(retryFailures, 3));
        retryFailures = Math.min(retryFailures + 1, 3);
        return wait;
    }

    private void openSearch() {
        refreshRequested = false;
        mc.player.networkHandler.sendChatCommand("ah search " + searchName(current));
        deadline = System.currentTimeMillis() + RESPONSE_TIMEOUT;
        delay(1000, 150);
    }

    private void refreshAuction(GenericContainerScreen screen) {
        var menu = screen.getScreenHandler();
        if (!menu.getCursorStack().isEmpty()) return;
        String title = normalize(screen.getTitle().getString());
        if (isResults(title)) {
            // Restart from page one when scanning several pages for the cheapest listing.
            if (page(title, menu).number > 1) {
                if (turn(menu, page(title, menu).number, false)) {
                    delay(1000, 150);
                    return;
                }
            } else {
                for (int i = Math.max(0, menu.getInventory().size() - 9); i < menu.getInventory().size(); i++) {
                    String name = normalize(menu.getSlot(i).getStack().getName().getString());
                    if (name.contains("обнов") || name.contains("refresh") || name.contains("перезагруз")) {
                        click(menu, menu.getSlot(i).id);
                        refreshRequested = false;
                        deadline = System.currentTimeMillis() + RESPONSE_TIMEOUT;
                        delay(1000, 150);
                        return;
                    }
                }
            }
        }
        // The server replaces the menu; keep the auction open throughout the retry.
        openSearch();
    }

    private void resetScan() {
        lastPageScanned = expectedPage = 0;
        deadline = 0L;
        cheapest = selectedOffer = null;
        purchase = null;
        refreshRequested = purchaseRetryRequested = false;
    }

    private void finish(String message) {
        closeAuction();
        resetScan();
        current = null;
        queue = List.of();
        priceCallback = null;
        report(message);
    }

    private void closeAuction() {
        if (ownedScreen != null && mc.currentScreen == ownedScreen && mc.player != null) mc.player.closeHandledScreen();
        ownedScreen = null;
    }

    private boolean turn(GenericContainerScreenHandler menu, int currentPage, boolean forward) {
        for (int i = Math.max(0, menu.getInventory().size() - 9); i < menu.getInventory().size(); i++) {
            String name = normalize(menu.getSlot(i).getStack().getName().getString());
            if (forward ? name.contains("следующ") || name.contains("вперед") || name.contains("next")
                    : name.contains("предыдущ") || name.contains("назад") || name.contains("previous")) {
                click(menu, i);
                expectedPage = currentPage + (forward ? 1 : -1);
                deadline = System.currentTimeMillis() + RESPONSE_TIMEOUT;
                return true;
            }
        }
        return false;
    }

    public int countInInventory(CollectorItem item) {
        if (mc.player == null) return 0;
        return inventoryStacks().stream().filter(stack -> matches(item, stack)).mapToInt(ItemStack::getCount).sum();
    }

    private static List<ItemStack> inventoryStacks() {
        var inventory = mc.player.getInventory();
        List<ItemStack> stacks = new ArrayList<>(inventory.getMainStacks());
        stacks.addAll(EntityCompat.getArmorItems(mc.player));
        stacks.add(mc.player.getOffHandStack());
        return stacks;
    }

    private static boolean matches(CollectorItem item, ItemStack stack) {
        return item.acceptsType(stack) && item.matches(stack, tooltip(stack));
    }

    private static List<Text> tooltip(ItemStack stack) {
        return stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
    }

    private static boolean hasPotion(ItemStack stack) { return stack.contains(DataComponentTypes.POTION_CONTENTS); }

    private static String searchName(CollectorItem item) {
        if (item.crusher()) return item.crusherName();
        if (item.name().equals("Меч Крушителя")) return "Незеритовый меч";
        if (item.name().equals("Булава Крушителя")) return "Булава";
        return switch (item.name()) {
            case "Зелье Палладина" -> "Зелье Паладина";
            case "Мешок опыта", "Мешок зелий Паладина" -> "Мешок";
            case "Перка" -> "Эндер-жемчуг";
            default -> item.name();
        };
    }

    private boolean isResults(String title) {
        return !isConfirmation(title) && !title.contains("хранилищ") && !title.contains("продан")
                && (title.contains(normalize(searchName(current))) || title.contains("поиск")
                || title.contains("аукцион") || title.contains("auction") || title.contains("товары"));
    }

    private static boolean isConfirmation(String title) {
        return title.contains("подтвержден") || title.contains("подозрительная цена") || title.contains("confirm");
    }

    private static Page page(String title, GenericContainerScreenHandler menu) {
        var match = PAGE_NUMBER.matcher(title);
        if (match.find()) return new Page(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)));
        for (int i = Math.max(0, menu.getInventory().size() - 9); i < menu.getInventory().size(); i++) {
            ItemStack stack = menu.getSlot(i).getStack();
            if (stack.isEmpty()) continue;
            for (Text line : tooltip(stack)) {
                match = PAGE_NUMBER.matcher(line.getString());
                if (match.find()) return new Page(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)));
            }
        }
        return new Page(1, 1);
    }

    private static void click(GenericContainerScreenHandler handler, int slot) {
        if (mc.player.currentScreenHandler == handler && handler.getCursorStack().isEmpty()) {
            mc.interactionManager.clickSlot(handler.syncId, slot, 0, SlotActionType.QUICK_MOVE, mc.player);
        }
    }

    private static boolean otherAuctionRunning() {
        AutoBuy buyer = AutoBuy.getInstance();
        if (buyer != null && buyer.isState() && (buyer.isAuctionEnabled() || buyer.isPriceParseActive())) return true;
        AuctionHelper helper = AuctionHelper.getInstance();
        return helper != null && helper.isState() && helper.isAutoSellActive();
    }

    private void delay(long base, long jitter) {
        nextAction = System.currentTimeMillis() + base + ThreadLocalRandom.current().nextLong(jitter + 1L);
    }

    private void report(String message) {
        status = message;
        if (mc.player != null) mc.player.sendMessage(Text.literal("§7[Collector] §f" + message), false);
    }

    private record Page(int number, int total) {}
    private record Offer(int page, int slot, long price, ItemStack stack) {}
    private record Purchase(Offer offer, int inventoryBefore, long deadline, boolean confirmed) {}
}
