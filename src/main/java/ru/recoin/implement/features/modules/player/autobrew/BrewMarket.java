package ru.recoin.implement.features.modules.player.autobrew;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.SetPlayerInventoryS2CPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.auction.AuctionListingUtil;
import ru.recoin.common.util.auction.AuctionPriceParser;
import ru.recoin.implement.features.modules.player.AntiAFK;
import ru.recoin.implement.features.modules.player.AutoBuy;
import ru.recoin.implement.features.modules.render.AuctionHelper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

final class BrewMarket implements QuickImports {
    static final int SALE_COUNT = 8;
    private final BrewTimings timings;
    private final Consumer<String> report;
    private final Map<String, Long> retries = new HashMap<>();

    private State state;
    private String query;
    private Predicate<ItemStack> matches;
    private ItemStack sale = ItemStack.EMPTY;
    private int saleSlot = -1;
    private int previousSlot = -1;
    private ScreenHandler ownedScreen;
    private Candidate cheapest;
    private int pages;
    private int page;
    private int pendingPage;
    private int pageHash;
    private boolean returning;
    private int inventoryBefore;
    private long deadline;
    private long nextAction;
    private long remaining;
    private long lotLimit;
    private long salePrice;
    private boolean woke;
    private boolean confirmed;
    private boolean budgetReported;
    private volatile boolean afkDenied;
    private volatile PurchaseInventory purchaseInventory;

    private enum State { SEARCH, RETRY_SEARCH, PAGE, BUY, SELECT_SALE, SELL, VERIFY_SALE }

    private record Candidate(int page, int slot, ItemStack stack, long total) {
        double unit() {
            return total / (double) stack.getCount();
        }
    }

    private static final class PurchaseInventory {
        final int syncId;
        final int firstSlot;
        final Predicate<ItemStack> filter;
        volatile int confirmationSyncId = -1;
        volatile int firstConfirmationSlot;
        volatile boolean received;

        PurchaseInventory(ScreenHandler menu, Predicate<ItemStack> filter) {
            syncId = menu.syncId;
            firstSlot = containerSize(menu);
            this.filter = filter;
        }

        boolean playerSlot(int id, int slot) {
            return id == 0 && slot >= 9 && slot < 45
                    || id == syncId && slot >= firstSlot && slot < firstSlot + 36
                    || id == confirmationSyncId && id >= 0 && slot >= firstConfirmationSlot && slot < firstConfirmationSlot + 36;
        }

        void accept(ItemStack stack) {
            if (!stack.isEmpty() && filter.test(stack) && !showsAuctionPrice(stack)) received = true;
        }
    }

    BrewMarket(BrewTimings timings, Consumer<String> report) {
        this.timings = timings;
        this.report = report;
    }

    void reset(long budget) {
        release();
        retries.clear();
        remaining = budget;
        budgetReported = false;
    }

    boolean active() {
        return state != null;
    }

    boolean canSearch(String term) {
        return state == null && mc.currentScreen == null && mc.player.currentScreenHandler == mc.player.playerScreenHandler
                && mc.player.playerScreenHandler.getCursorStack().isEmpty()
                && System.currentTimeMillis() >= retries.getOrDefault(term, 0L) && !otherAuctionRunning();
    }

    boolean buy(String term, Predicate<ItemStack> filter, int maxPages, long maxLot) {
        if (remaining <= 0) {
            if (!budgetReported) {
                budgetReported = true;
                report.accept("Достигнут бюджет закупки AutoBrew");
            }
            return false;
        }
        if (!canSearch(term)) return false;
        lotLimit = maxLot;
        begin(term, filter, maxPages);
        return true;
    }

    boolean sell(int hotbarSlot, int maxPages) {
        String term = "скорка";
        if (!canSearch(term)) return false;
        ItemStack stack = mc.player.getInventory().getStack(hotbarSlot);
        if (stack.getCount() != SALE_COUNT || !BrewProducts.combined(stack)) return false;
        sale = stack.copy();
        saleSlot = hotbarSlot;
        var effects = sale.get(DataComponentTypes.POTION_CONTENTS);
        begin(term, listing -> BrewProducts.combined(listing)
                && Objects.equals(effects, listing.get(DataComponentTypes.POTION_CONTENTS)), maxPages);
        return true;
    }

    private void begin(String term, Predicate<ItemStack> filter, int maxPages) {
        query = term;
        matches = filter;
        pages = maxPages;
        page = 1;
        cheapest = null;
        returning = false;
        woke = false;
        afkDenied = false;
        search();
    }

    private void search() {
        mc.player.networkHandler.sendChatCommand("ah search " + query);
        advance(State.SEARCH);
    }

    void onMessage(String message) {
        String text = BrewProducts.normalize(message);
        if (text.contains("недоступна в режиме afk") || text.contains("недоступна в режиме афк")) afkDenied = true;
    }

    void onInventoryPacket(Packet<?> packet) {
        PurchaseInventory purchase = purchaseInventory;
        if (purchase == null || purchase.received) return;
        if (packet instanceof SetPlayerInventoryS2CPacket slot && slot.slot() >= 0 && slot.slot() < 36) {
            purchase.accept(slot.contents());
        } else if (packet instanceof ScreenHandlerSlotUpdateS2CPacket slot
                && purchase.playerSlot(slot.getSyncId(), slot.getSlot())) {
            purchase.accept(slot.getStack());
        } else if (packet instanceof InventoryS2CPacket inventory) {
            for (int i = 0; i < inventory.contents().size() && !purchase.received; i++) {
                if (purchase.playerSlot(inventory.syncId(), i)) purchase.accept(inventory.contents().get(i));
            }
        }
    }

    void tick() {
        if (!active()) return;
        long now = System.currentTimeMillis();
        if (state == State.BUY && now >= nextAction && purchaseInventory != null && purchaseInventory.received
                && count(stack -> matches.test(stack) && !showsAuctionPrice(stack)) > inventoryBefore) {
            report.accept("Куплено: " + query);
            finish(null);
            return;
        }
        if (state == State.VERIFY_SALE && count(matches) <= inventoryBefore - SALE_COUNT) {
            report.accept("Выставлено 8 зелий за " + salePrice);
            finish(null);
            return;
        }
        if (otherAuctionRunning()) {
            finish("аукцион используется другим модулем");
            return;
        }
        if (now < nextAction) return;
        if (afkDenied) {
            afkDenied = false;
            if (woke || mc.currentScreen != null || state != State.SEARCH && state != State.VERIFY_SALE) {
                finish("аукцион недоступен в AFK");
                return;
            }
            woke = true;
            AntiAFK.wakeForInteraction();
            advance(state == State.SEARCH ? State.RETRY_SEARCH : State.SELL);
            return;
        }
        if (state == State.RETRY_SEARCH) {
            search();
            return;
        }
        if (now >= deadline) {
            finish("сервер не подтвердил операцию");
            return;
        }
        if (state == State.SELECT_SALE || state == State.SELL) {
            selectOrSell();
            return;
        }
        if (!(mc.currentScreen instanceof HandledScreen<?> screen)
                || !(screen.getScreenHandler() instanceof GenericContainerScreenHandler menu)) return;
        String title = BrewProducts.normalize(screen.getTitle().getString());
        if (state == State.BUY || state == State.VERIFY_SALE) {
            if (!confirmed && (confirmation(title) || state == State.VERIFY_SALE && title.contains("продаж"))) {
                if (ownedScreen != menu) {
                    ownedScreen = menu;
                    if (purchaseInventory != null) {
                        purchaseInventory.firstConfirmationSlot = containerSize(menu);
                        purchaseInventory.confirmationSyncId = menu.syncId;
                    }
                    nextAction = now + timings.auction.getInt();
                } else {
                    confirm(menu);
                }
            }
            return;
        }
        if (!auction(title)) return;
        if (ownedScreen != menu) {
            ownedScreen = menu;
            nextAction = now + timings.auction.getInt();
            return;
        }
        if (state == State.PAGE) {
            if (pageHash(menu) == pageHash) return;
            page = pendingPage;
            state = State.SEARCH;
        }
        scan(menu);
    }

    private void scan(ScreenHandler menu) {
        if (!returning) {
            int size = containerSize(menu);
            long balance = sale.isEmpty() ? AuctionHelper.readScoreboardBalance() : Long.MAX_VALUE;
            for (int slot = 0; slot < size; slot++) {
                ItemStack stack = menu.getSlot(slot).getStack();
                if (stack.isEmpty() || !matches.test(stack)) continue;
                List<Text> tooltip = tooltip(stack);
                long total = AuctionPriceParser.getFunTimeTooltipTotal(tooltip);
                if (total <= 0 || AuctionListingUtil.isUnavailable(stack, tooltip)) continue;
                if (sale.isEmpty() && (total > Math.min(Math.min(lotLimit, remaining), balance)
                        || !BrewClicks.hasRoom(menu, mc.player.getInventory(), stack))) continue;
                Candidate candidate = new Candidate(page, slot, stack.copy(), total);
                if (cheapest == null || candidate.unit() < cheapest.unit()
                        || candidate.unit() == cheapest.unit() && candidate.total < cheapest.total) cheapest = candidate;
            }
            int next = page < pages ? pageButton(menu, true) : -1;
            if (next >= 0) {
                turn(menu, next, page + 1);
                return;
            }
        }
        if (cheapest == null) {
            if (!sale.isEmpty() && query.equals("скорка")) {
                closeOwned();
                query = "несоздаваемое зелье";
                page = 1;
                advance(State.RETRY_SEARCH);
                return;
            }
            finish(sale.isEmpty() ? "нет подходящих лотов в пределах лимита" : "нет цен для совмещённого зелья");
        } else if (!sale.isEmpty()) {
            salePrice = Math.max(1L, Math.round(cheapest.unit() * SALE_COUNT));
            closeOwned();
            advance(State.SELECT_SALE);
        } else if (page > cheapest.page) {
            returning = true;
            int back = pageButton(menu, false);
            if (back >= 0) {
                turn(menu, back, page - 1);
            } else {
                closeOwned();
                page = 1;
                advance(State.RETRY_SEARCH);
            }
        } else if (page < cheapest.page) {
            int next = pageButton(menu, true);
            if (next < 0) finish("не удалось вернуться к выбранному лоту");
            else turn(menu, next, page + 1);
        } else {
            purchase(menu);
        }
    }

    private void purchase(ScreenHandler menu) {
        ItemStack current = menu.getSlot(cheapest.slot).getStack();
        List<Text> tooltip = tooltip(current);
        if (!matches.test(current) || current.getCount() != cheapest.stack.getCount()
                || !BrewProducts.normalize(current.getName().getString()).equals(BrewProducts.normalize(cheapest.stack.getName().getString()))
                || AuctionListingUtil.isUnavailable(current, tooltip)
                || AuctionPriceParser.getFunTimeTooltipTotal(tooltip) != cheapest.total
                || cheapest.total > AuctionHelper.readScoreboardBalance()
                || !BrewClicks.hasRoom(menu, mc.player.getInventory(), current)) {
            finish("выбранный лот изменился");
            return;
        }
        inventoryBefore = count(stack -> matches.test(stack) && !showsAuctionPrice(stack));
        remaining -= cheapest.total;
        confirmed = false;
        purchaseInventory = new PurchaseInventory(menu, matches);
        click(menu, cheapest.slot, SlotActionType.QUICK_MOVE);
        advance(State.BUY);
    }

    private void confirm(ScreenHandler menu) {
        int button = -1;
        long price = -1L;
        boolean otherPreview = false;
        boolean itemPreview = false;
        for (int i = 0; i < containerSize(menu); i++) {
            ItemStack stack = menu.getSlot(i).getStack();
            if (stack.isEmpty()) continue;
            if (green(stack)) button = button < 0 || i == 10 ? i : button;
            if (green(stack) || matches.test(stack)) {
                price = Math.max(price, AuctionPriceParser.getFunTimeTooltipTotal(tooltip(stack)));
                if (!green(stack)) {
                    itemPreview = true;
                    int count = state == State.BUY ? cheapest.stack.getCount() : SALE_COUNT;
                    if (stack.getCount() != count) otherPreview = true;
                }
            } else if (AuctionPriceParser.getFunTimeTooltipTotal(tooltip(stack)) > 0) {
                otherPreview = true;
            }
        }
        boolean allowed = state == State.BUY ? price > 0 && price <= cheapest.total : itemPreview && price == salePrice;
        if (button < 0 || otherPreview || !allowed) {
            finish("не удалось проверить подтверждение и цену");
            return;
        }
        click(menu, button, SlotActionType.PICKUP);
        confirmed = true;
        advance(state);
    }

    private void selectOrSell() {
        if (mc.currentScreen != null || !ItemStack.areEqual(mc.player.getInventory().getStack(saleSlot), sale)) {
            finish("лот из 8 зелий изменился");
            return;
        }
        var inventory = mc.player.getInventory();
        if (state == State.SELECT_SALE) {
            previousSlot = inventory.getSelectedSlot();
            inventory.setSelectedSlot(saleSlot);
            advance(State.SELL);
            return;
        }
        if (inventory.getSelectedSlot() != saleSlot) {
            finish("выбран другой слот");
            return;
        }
        inventoryBefore = count(matches);
        confirmed = false;
        mc.player.networkHandler.sendChatCommand("ah sell " + salePrice);
        advance(State.VERIFY_SALE);
    }

    private int count(Predicate<ItemStack> filter) {
        int count = 0;
        var inventory = mc.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && filter.test(stack)) count += stack.getCount();
        }
        return count;
    }

    private void turn(ScreenHandler menu, int slot, int nextPage) {
        pendingPage = nextPage;
        pageHash = pageHash(menu);
        click(menu, slot, SlotActionType.PICKUP);
        advance(State.PAGE);
    }

    private void advance(State next) {
        state = next;
        long now = System.currentTimeMillis();
        nextAction = now + timings.auction.getInt();
        deadline = now + timings.responseTimeout();
    }

    private void finish(String reason) {
        if (reason != null) report.accept(query + ": " + reason);
        String retryKey = sale.isEmpty() ? query : "скорка";
        retries.put(retryKey, System.currentTimeMillis() + (reason == null ? timings.auction.getInt() : timings.retry.getInt()));
        release();
    }

    private void release() {
        closeOwned();
        if (previousSlot >= 0 && mc.player != null && mc.player.getInventory().getSelectedSlot() == saleSlot) {
            mc.player.getInventory().setSelectedSlot(previousSlot);
        }
        state = null;
        purchaseInventory = null;
        sale = ItemStack.EMPTY;
        saleSlot = -1;
        previousSlot = -1;
    }

    void cancel() {
        release();
    }

    private void closeOwned() {
        if (ownedScreen != null && mc.player != null && mc.player.currentScreenHandler == ownedScreen
                && ownedScreen.getCursorStack().isEmpty()) mc.player.closeHandledScreen();
        ownedScreen = null;
    }

    private int pageHash(ScreenHandler menu) {
        int hash = 1;
        for (int i = 0; i < containerSize(menu); i++) {
            ItemStack stack = menu.getSlot(i).getStack();
            hash = 31 * hash + stack.getItem().hashCode();
            hash = 31 * hash + stack.getCount() + stack.getName().getString().hashCode();
            if (matches.test(stack)) hash = 31 * hash + Long.hashCode(AuctionPriceParser.getFunTimeTooltipTotal(tooltip(stack)));
        }
        return hash;
    }

    private static boolean otherAuctionRunning() {
        AutoBuy buy = AutoBuy.getInstance();
        if (buy != null && buy.isState() && (buy.isAuctionEnabled() || buy.isPriceParseActive())) return true;
        AuctionHelper helper = AuctionHelper.getInstance();
        return helper != null && helper.isState() && helper.isAutoSellActive();
    }

    private static int pageButton(ScreenHandler menu, boolean next) {
        for (int i = Math.max(0, containerSize(menu) - 9); i < containerSize(menu); i++) {
            String name = BrewProducts.normalize(menu.getSlot(i).getStack().getName().getString());
            if (next ? name.contains("следующ") || name.contains("вперед") || name.contains("next")
                    : name.contains("предыдущ") || name.contains("назад") || name.contains("previous")) return i;
        }
        return -1;
    }

    private static int containerSize(ScreenHandler menu) {
        return Math.max(0, menu.slots.size() - 36);
    }

    private static List<Text> tooltip(ItemStack stack) {
        return stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
    }

    private static boolean showsAuctionPrice(ItemStack stack) {
        var lore = stack.get(DataComponentTypes.LORE);
        return lore != null && AuctionPriceParser.getFunTimeTooltipTotal(lore.lines()) > 0;
    }

    private static boolean auction(String title) {
        return !confirmation(title) && (title.contains("аукцион") || title.contains("auction") || title.contains("поиск") || title.contains("товары"));
    }

    private static boolean confirmation(String title) {
        return title.contains("подтверж") || title.contains("покуп") || title.contains("confirm");
    }

    private static boolean green(ItemStack stack) {
        return stack.isOf(Items.LIME_STAINED_GLASS_PANE) || stack.isOf(Items.GREEN_STAINED_GLASS_PANE)
                || stack.isOf(Items.LIME_STAINED_GLASS) || stack.isOf(Items.GREEN_STAINED_GLASS);
    }

    private static void click(ScreenHandler menu, int slot, SlotActionType type) {
        mc.interactionManager.clickSlot(menu.syncId, slot, 0, type, mc.player);
    }
}
