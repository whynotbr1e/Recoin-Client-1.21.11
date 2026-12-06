package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.auction.AuctionListingUtil;
import ru.recoin.common.util.auction.AuctionPriceParser;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.render.AuctionHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class AutoSell extends Module {
    private static final long REPRICE_INTERVAL = 300_000L;
    private final SelectSetting mode = new SelectSetting("Режим AutoSell", "Сценарий торговли")
            .value("FunTime", "SpookyTime");
    private final ValueSetting openDelay = delay("Перед открытием контейнера", 250);
    private final ValueSetting lootDelay = delay("Между взятиями", 150);
    private final ValueSetting searchDelay = delay("Перед поиском цены", 600);
    private final ValueSetting scanDelay = delay("Обработка страницы аукциона", 400);
    private final ValueSetting sellDelay = delay("Перед выставлением", 750);
    private final ValueSetting relistDelay = delay("Между действиями в хранилище", 500);
    private final ValueSetting discardMinutes = new ValueSetting("Возраст мусора, мин",
            "Сколько лот должен оставаться непроданным перед утилизацией на третьей анархии")
            .range(15, 720).step(5).setValue(60).visible(this::selectedSpooky);

    public record Pacing(boolean spooky, int open, int loot, int search, int scan, int sell, int relist) {}
    private record Lot(ItemStack stack, long price, long firstListed, long listedAt) {}
    private final List<Lot> lots = new ArrayList<>();
    private final List<ItemStack> startingInventory = new ArrayList<>();
    private final List<ItemStack> inventoryBeforeReturn = new ArrayList<>();
    private Pacing pacing;
    private Lot retrievedLot;
    private int returnedSlot;
    private long trashSwitchAt;
    private int sale;
    private int resources;
    private int trash;

    private boolean selectedSpooky() {
        return mode.isSelected("SpookyTime");
    }

    private ValueSetting delay(String name, int value) {
        return new ValueSetting(name, "Задержка действия в миллисекундах")
                .range(0, 5000).step(50).setValue(value).visible(() -> !selectedSpooky());
    }

    private Pacing readPacing() {
        return selectedSpooky() ? new Pacing(true, 0, 0, 0, 0, 0, 0)
                : new Pacing(false, openDelay.getInt(), lootDelay.getInt(), searchDelay.getInt(),
                    scanDelay.getInt(), sellDelay.getInt(), relistDelay.getInt());
    }

    private final SelectSetting source = new SelectSetting("Источник", "Откуда брать предметы для продажи")
            .value("Со всех контейнеров", "С инвентаря")
            .selected("Со всех контейнеров").visible(() -> !selectedSpooky());
    private final TextSetting resourceAnarchy = new TextSetting("Анархия ресурсов",
            "Анархия, на которой AutoSell забирает предметы из контейнеров")
            .setText("314").setMax(6)
            .visible(() -> selectedSpooky() || source.isSelected("Со всех контейнеров"));
    private final TextSetting sellAnarchy = new TextSetting("Анархия продажи",
            "Анархия, на которой AutoSell выставляет предметы на аукцион")
            .setText("314").setMax(6);
    private final TextSetting trashAnarchy = new TextSetting("Анархия мусора",
            "Куда отправлять залежавшиеся лоты SpookyTime или непродаваемые ресурсы FunTime")
            .setText("314").setMax(6);
    private final BooleanSetting relistUnsold = new BooleanSetting("Перевыставлять", "Повторная продажа непроданных лотов")
            .setValue(true).visible(() -> !selectedSpooky());
    private boolean enabledAuctionHelper;
    private boolean started;
    private boolean startPending;
    private RelistPhase relistPhase = RelistPhase.IDLE;
    private long nextRelistAt;
    private long relistActionAt;
    private long relistStartedAt;
    private boolean triedOwnListings;
    private boolean waitingForOwnListing;
    private final Set<Integer> attemptedSlots = new HashSet<>();

    private enum RelistPhase { IDLE, SWITCH_ANARCHY, OPEN_AUCTION, OPEN_OWN, OPEN_STORAGE, WAIT_ITEM, TRASH }

    public AutoSell() {
        super("AutoSell", "Auto Sell", ModuleCategory.MISC);
        setup(mode, source, resourceAnarchy, sellAnarchy, trashAnarchy, relistUnsold,
                openDelay, lootDelay, searchDelay, scanDelay, sellDelay, relistDelay, discardMinutes);
    }

    public static AutoSell getInstance() {
        return Instance.get(AutoSell.class);
    }

    @Override
    public void activate() {
        AuctionHelper helper = AuctionHelper.getInstance();
        if (helper == null) return;
        pacing = readPacing();
        resources = parseAnarchy(resourceAnarchy);
        sale = parseAnarchy(sellAnarchy);
        trash = parseAnarchy(trashAnarchy);
        if (pacing.spooky() && (resources <= 0 || sale <= 0 || trash <= 0
                || resources == sale || sale == trash || resources == trash)) {
            mc.player.sendMessage(Text.literal("AutoSell SpookyTime: укажи три разные анархии"), false);
            pacing = null;
            return;
        }
        lots.clear();
        startingInventory.clear();
        if (pacing.spooky()) {
            for (int i = 0; i < 36; i++) {
                ItemStack stack = mc.player.getInventory().getStack(i);
                if (!stack.isEmpty()) startingInventory.add(stack.copy());
            }
        }
        enabledAuctionHelper = !helper.isState();
        if (enabledAuctionHelper) helper.setState(true);
        AuctionRelist relist = Instance.get(AuctionRelist.class);
        startPending = relist != null && relist.isState() && relist.isBusy();
        relistPhase = RelistPhase.IDLE;
        nextRelistAt = System.currentTimeMillis() + REPRICE_INTERVAL;
        if (!startPending) startSelling(helper);
    }

    @Override
    public void deactivate() {
        AuctionHelper helper = AuctionHelper.getInstance();
        if (helper != null && helper.isAutoSellActive()) helper.stopAutoSell("§c[AutoSell] Остановлено");
        if (helper != null && enabledAuctionHelper && helper.isState()) helper.setState(false);
        enabledAuctionHelper = false;
        pacing = null;
        started = false;
        startPending = false;
        relistPhase = RelistPhase.IDLE;
        nextRelistAt = 0L;
        attemptedSlots.clear();
        inventoryBeforeReturn.clear();
        startingInventory.clear();
        retrievedLot = null;
        lots.clear();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        AuctionHelper helper = AuctionHelper.getInstance();
        long now = System.currentTimeMillis();
        if (helper == null) {
            setState(false);
            return;
        }
        if (pacing == null || !helper.isState()) {
            setState(false);
            return;
        }
        if (startPending) {
            if (otherRelistBusy()) return;
            startPending = false;
            startSelling(helper);
            if (!started) {
                setState(false);
                return;
            }
        }
        if (relistPhase != RelistPhase.IDLE) {
            processRelist(helper, now);
            return;
        }
        if (started && !helper.isAutoSellActive()) {
            started = false;
            if (!pacing.spooky() && !relistUnsold.isValue()) {
                setState(false);
                return;
            }
        }
        if (nextRelistAt != 0L && (pacing.spooky() || relistUnsold.isValue()) && now >= nextRelistAt
                && mc.currentScreen == null && !otherRelistBusy()
                && (!helper.isAutoSellActive() || (pacing.spooky() && helper.canPauseAutoSell()))) {
            beginRelist(helper, now);
        } else if (!helper.isAutoSellActive() && !started && nextRelistAt == 0L) {
            setState(false);
        }
    }

    public boolean isRelistingAuction() {
        return isState() && pacing != null;
    }

    public boolean isCheckingStorage() {
        return relistPhase != RelistPhase.IDLE;
    }

    private boolean otherRelistBusy() {
        AuctionRelist relist = Instance.get(AuctionRelist.class);
        return relist != null && relist.isState() && relist.isBusy();
    }

    public boolean isCollectedStock(ItemStack stack, int total) {
        int reserved = 0;
        for (ItemStack original : startingInventory) {
            if (ItemStack.areItemsAndComponentsEqual(original, stack)) reserved += original.getCount();
        }
        return total - reserved >= stack.getCount();
    }

    public void recordListing(ItemStack stack, long price, long firstListed, long now) {
        if (pacing == null || !pacing.spooky() || stack.isEmpty()) return;
        lots.add(new Lot(stack.copy(), price, firstListed == 0L ? now : firstListed, now));
        nextRelistAt = Math.min(nextRelistAt, now + REPRICE_INTERVAL);
    }

    public void recordPurchase(long price) {
        if (price <= 0) return;
        Lot oldest = null;
        for (Lot lot : lots) {
            if (lot.price() != price) continue;
            if (oldest != null && (!matchesListingDisplay(lot.stack(), oldest)
                    || !ItemStack.areItemsAndComponentsEqual(lot.stack(), oldest.stack()))) {
                lots.removeIf(candidate -> candidate.price() == price);
                return;
            }
            if (oldest == null || lot.listedAt() < oldest.listedAt()) oldest = lot;
        }
        if (oldest != null) lots.remove(oldest);
    }

    private void startSelling(AuctionHelper helper) {
        helper.startAutoSell(pacing.spooky() || source.isSelected("Со всех контейнеров"),
                resources, sale, trash, pacing);
        started = helper.isAutoSellActive();
        if (!started) nextRelistAt = 0L;
    }

    private void finishRelist(long now, long delay) {
        relistPhase = RelistPhase.IDLE;
        retrievedLot = null;
        inventoryBeforeReturn.clear();
        attemptedSlots.clear();
        nextRelistAt = now + delay;
    }

    private void beginRelist(AuctionHelper helper, long now) {
        if (sale <= 0 || mc.player == null || mc.player.networkHandler == null) return;
        attemptedSlots.clear();
        triedOwnListings = false;
        waitingForOwnListing = false;
        relistStartedAt = now;
        if (!helper.isCurrentAnarchy(sale)) {
            mc.player.networkHandler.sendChatCommand("an" + sale);
            relistPhase = RelistPhase.SWITCH_ANARCHY;
            relistActionAt = 0;
        } else {
            openAuction(now);
        }
    }

    public void waitForAuction(long delay, long now) {
        if (relistPhase != RelistPhase.OPEN_AUCTION) return;
        relistPhase = RelistPhase.SWITCH_ANARCHY;
        relistStartedAt = now + delay;
        relistActionAt = now + delay;
    }

    private void openAuction(long now) {
        mc.player.networkHandler.sendChatCommand("ah");
        relistPhase = RelistPhase.OPEN_AUCTION;
        relistActionAt = now + pacing.relist();
    }

    private void processRelist(AuctionHelper helper, long now) {
        if (mc.player == null || mc.player.networkHandler == null || mc.interactionManager == null) return;
        if (relistPhase == RelistPhase.TRASH) {
            processTrash(helper, now);
            return;
        }
        if (now - relistStartedAt >= 45_000L) {
            if (mc.currentScreen instanceof HandledScreen<?> screen
                    && screen.getScreenHandler().getCursorStack().isEmpty()) closeRelistScreen();
            finishRelist(now, 15_000L);
            return;
        }
        if (relistPhase == RelistPhase.SWITCH_ANARCHY) {
            if (!helper.isCurrentAnarchy(sale)) return;
            if (relistActionAt == 0) relistActionAt = now + 10_000L;
            if (now >= relistActionAt) openAuction(now);
            return;
        }
        if (!helper.isCurrentAnarchy(sale)) return;
        if (relistPhase == RelistPhase.WAIT_ITEM) {
            finishReturn(helper, now);
            return;
        }
        if (now < relistActionAt || !(mc.currentScreen instanceof HandledScreen<?> screen)) return;
        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        if (relistPhase == RelistPhase.OPEN_AUCTION) {
            if (!title.contains("аукцион") && !title.contains("auction")) return;
            if (pacing.spooky() && !triedOwnListings) {
                triedOwnListings = true;
                Slot owned = findNamedSlot(screen, "мои лоты", "мои товары", "my listings", "your listings");
                if (owned != null) {
                    click(screen, owned, SlotActionType.PICKUP);
                    relistPhase = RelistPhase.OPEN_OWN;
                    relistActionAt = now + pacing.relist();
                    return;
                }
            }
            Slot storage = findNamedSlot(screen, "хранилищ", "storage", "stash");
            if (storage == null) return;
            click(screen, storage, SlotActionType.PICKUP);
            relistPhase = RelistPhase.OPEN_STORAGE;
            relistActionAt = now + pacing.relist();
            return;
        }
        boolean ownedListing = relistPhase == RelistPhase.OPEN_OWN;
        if (ownedListing ? !isOwnListingTitle(title)
                : !title.contains("хранилищ") && !title.contains("storage") && !title.contains("stash")) {
            if (ownedListing && now - relistActionAt >= 2_000L) {
                closeRelistScreen();
                openAuction(now);
            }
            return;
        }
        if (!screen.getScreenHandler().getCursorStack().isEmpty()) return;
        Slot listing = findRelistListing(screen, now);
        if (listing == null) {
            closeRelistScreen();
            if (ownedListing) {
                openAuction(now);
                return;
            }
            long delay = pacing.spooky() && !lots.isEmpty() ? nextLotCheck(now) : REPRICE_INTERVAL;
            finishRelist(now, delay);
            if (pacing.spooky() && !helper.isAutoSellActive() && delay >= 30_000L
                    && mc.player.getInventory().getEmptySlot() != -1) startSelling(helper);
            return;
        }
        if (mc.player.getInventory().getEmptySlot() == -1
                || !screen.getScreenHandler().getCursorStack().isEmpty()) {
            closeRelistScreen();
            finishRelist(now, REPRICE_INTERVAL);
            return;
        }
        inventoryBeforeReturn.clear();
        for (int i = 0; i < 36; i++) inventoryBeforeReturn.add(mc.player.getInventory().getStack(i).copy());
        attemptedSlots.add(listing.id);
        waitingForOwnListing = ownedListing;
        int button = ownedListing ? removalButton(tooltip(listing.getStack())) : 0;
        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, listing.id, button,
                SlotActionType.PICKUP, mc.player);
        relistPhase = RelistPhase.WAIT_ITEM;
        relistActionAt = now + 3_000L + pacing.relist();
    }

    private long nextLotCheck(long now) {
        long due = lots.stream().mapToLong(lot -> lot.listedAt() + REPRICE_INTERVAL).min().orElse(now);
        return due > now ? Math.max(500L, due - now) : 30_000L;
    }

    private void finishReturn(AuctionHelper helper, long now) {
        if (mc.currentScreen instanceof HandledScreen<?> screen
                && !screen.getScreenHandler().getCursorStack().isEmpty()) {
            if (!matchesListingDisplay(screen.getScreenHandler().getCursorStack(), retrievedLot)) {
                finishRelist(now, REPRICE_INTERVAL);
                return;
            }
            for (Slot slot : screen.getScreenHandler().slots) {
                if (slot.inventory == mc.player.getInventory() && slot.getIndex() < 36 && !slot.hasStack()) {
                    click(screen, slot, SlotActionType.PICKUP);
                    return;
                }
            }
            finishRelist(now, REPRICE_INTERVAL);
            return;
        }
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!inventoryBeforeReturn.get(i).isEmpty() || !sameReturnedStack(stack)) continue;
            closeRelistScreen();
            if (helper.isAutoSellActive()) helper.stopAutoSell("§7[AutoSell] Обрабатываю возвращённый лот");
            started = false;
            Lot lot = retrievedLot;
            lots.remove(lot);
            if (pacing.spooky() && now - lot.firstListed() >= discardMinutes.getInt() * 60_000L) {
                returnedSlot = i;
                trashSwitchAt = now;
                relistPhase = RelistPhase.TRASH;
                mc.player.networkHandler.sendChatCommand("an" + trash);
                return;
            }
            finishRelist(now, pacing.spooky() ? 4_000L : REPRICE_INTERVAL);
            helper.startAutoSellRelist(stack, sale, trash, pacing, lot.price(), lot.firstListed());
            started = helper.isAutoSellActive();
            return;
        }
        if (now >= relistActionAt) {
            retrievedLot = null;
            relistPhase = waitingForOwnListing ? RelistPhase.OPEN_OWN : RelistPhase.OPEN_STORAGE;
        }
    }

    private boolean sameReturnedStack(ItemStack stack) {
        return matchesListingDisplay(stack, retrievedLot)
                && (!pacing.spooky() || ItemStack.areItemsAndComponentsEqual(stack, retrievedLot.stack()));
    }

    private boolean matchesListingDisplay(ItemStack stack, Lot lot) {
        return lot != null && stack.getItem() == lot.stack().getItem()
                && stack.getCount() == lot.stack().getCount()
                && stack.getName().getString().equals(lot.stack().getName().getString());
    }

    private void processTrash(AuctionHelper helper, long now) {
        if (now - trashSwitchAt > 30_000L) {
            finishRelist(now, REPRICE_INTERVAL);
            return;
        }
        if (!helper.isCurrentAnarchy(trash) || mc.currentScreen != null
                || mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
        ItemStack stack = mc.player.getInventory().getStack(returnedSlot);
        if (sameReturnedStack(stack)) {
            for (Slot slot : mc.player.playerScreenHandler.slots) {
                if (slot.inventory == mc.player.getInventory() && slot.getIndex() == returnedSlot) {
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot.id, 1,
                            SlotActionType.THROW, mc.player);
                    break;
                }
            }
        }
        finishRelist(now, 2_000L);
    }

    private void click(HandledScreen<?> screen, Slot slot, SlotActionType action) {
        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slot.id, 0, action, mc.player);
    }

    private Slot findNamedSlot(HandledScreen<?> screen, String... keywords) {
        int count = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < count; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack()) continue;
            String name = slot.getStack().getName().getString().toLowerCase(Locale.ROOT);
            for (String keyword : keywords) if (name.contains(keyword)) return slot;
        }
        return null;
    }

    private boolean isOwnListingTitle(String title) {
        return title.contains("мои лоты") || title.contains("мои товары")
                || title.contains("my listings") || title.contains("your listings");
    }

    private List<Text> tooltip(ItemStack stack) {
        return stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
    }

    private int removalButton(List<Text> tooltip) {
        for (Text line : tooltip) {
            String text = line.getString().toLowerCase(Locale.ROOT);
            if (!text.contains("снять") && !text.contains("забрать")
                    && !text.contains("cancel listing") && !text.contains("withdraw")) continue;
            if (text.contains("shift") || text.contains("шифт")) continue;
            if (text.contains("пкм") || text.contains("right click")) return 1;
            if (text.contains("лкм") || text.contains("left click")) return 0;
        }
        return -1;
    }

    private Slot findRelistListing(HandledScreen<?> screen, long now) {
        int count = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < count; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack() || attemptedSlots.contains(slot.id)) continue;
            ItemStack stack = slot.getStack();
            List<Text> tooltip = tooltip(stack);
            if (AuctionListingUtil.isUnavailable(stack, tooltip)
                    || relistPhase == RelistPhase.OPEN_OWN && removalButton(tooltip) < 0) continue;
            long price = AuctionPriceParser.getTooltipTotal(tooltip);
            if (price <= 0) continue;
            if (!pacing.spooky()) {
                retrievedLot = new Lot(stack.copy(), price, now, now);
                return slot;
            }
            Lot newest = null;
            for (Lot lot : lots) {
                if (lot.price() != price || !matchesListingDisplay(stack, lot)) continue;
                if (newest == null || lot.listedAt() > newest.listedAt()) newest = lot;
            }
            if (newest != null && now - newest.listedAt() >= REPRICE_INTERVAL) {
                retrievedLot = newest;
                return slot;
            }
        }
        return null;
    }

    private void closeRelistScreen() {
        if (mc.player != null && mc.currentScreen instanceof HandledScreen<?>) mc.player.closeHandledScreen();
    }

    private int parseAnarchy(TextSetting setting) {
        String digits = setting.getText() == null ? "" : setting.getText().replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return -1;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
