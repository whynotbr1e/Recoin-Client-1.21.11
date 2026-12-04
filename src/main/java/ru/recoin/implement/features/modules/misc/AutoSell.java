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
import ru.recoin.common.util.auction.AuctionListingUtil;
import ru.recoin.common.util.auction.AuctionPriceParser;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.render.AuctionHelper;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class AutoSell extends Module {
    private final SelectSetting source = new SelectSetting("Источник", "Откуда брать предметы для продажи")
            .value("Со всех контейнеров", "С инвентаря")
            .selected("Со всех контейнеров");
    private final TextSetting resourceAnarchy = new TextSetting("Анархия ресурсов",
            "Анархия, на которой AutoSell забирает предметы из контейнеров")
            .setText("314").setMax(6)
            .visible(() -> source.isSelected("Со всех контейнеров"));
    private final TextSetting sellAnarchy = new TextSetting("Анархия продажи",
            "Анархия, на которой AutoSell выставляет предметы на аукцион")
            .setText("314").setMax(6);
    private final TextSetting trashAnarchy = new TextSetting("Анархия мусора",
            "Анархия с контейнером возле таблички «Мусор»")
            .setText("314").setMax(6);
    private final BooleanSetting relistUnsold = new BooleanSetting("Перевыставлять", "Повторная продажа непроданных лотов")
            .setValue(true);
    private boolean enabledAuctionHelper;
    private boolean started;
    private boolean startPending;
    private long nextRoamTime;
    private RelistPhase relistPhase = RelistPhase.IDLE;
    private long nextRelistAt;
    private long relistActionAt;
    private long relistStartedAt;
    private int relistBaselineCount;
    private ItemStack relistTarget = ItemStack.EMPTY;
    private final Set<Integer> attemptedSlots = new HashSet<>();

    private enum RelistPhase { IDLE, SWITCH_ANARCHY, OPEN_AUCTION, OPEN_STORAGE, WAIT_ITEM }

    public AutoSell() {
        super("AutoSell", "Auto Sell", ModuleCategory.MISC);
        setup(source, resourceAnarchy, sellAnarchy, trashAnarchy, relistUnsold);
    }

    public static AutoSell getInstance() {
        return Instance.get(AutoSell.class);
    }

    @Override
    public void activate() {
        AuctionHelper helper = AuctionHelper.getInstance();
        if (helper == null) return;
        enabledAuctionHelper = !helper.isState();
        if (enabledAuctionHelper) helper.setState(true);
        AuctionRelist relist = Instance.get(AuctionRelist.class);
        startPending = relist != null && relist.isState() && relist.isBusy();
        if (!startPending) startSelling(helper);
        relistPhase = RelistPhase.IDLE;
        nextRelistAt = 0L;
        nextRoamTime = System.currentTimeMillis() + 20_000L + (long) (Math.random() * 15_000L);
    }

    @Override
    public void deactivate() {
        AuctionHelper helper = AuctionHelper.getInstance();
        if (helper != null && helper.isAutoSellActive()) helper.stopAutoSell("§c[AutoSell] Остановлено");
        if (helper != null && enabledAuctionHelper && helper.isState()) helper.setState(false);
        enabledAuctionHelper = false;
        started = false;
        startPending = false;
        relistPhase = RelistPhase.IDLE;
        nextRelistAt = 0L;
        attemptedSlots.clear();
        Object baritone = ru.recoin.common.util.other.BaritoneCompat.getPrimaryBaritone();
        if (baritone != null) {
            ru.recoin.common.util.other.BaritoneCompat.cancelPathing(baritone);
        }
        nextRoamTime = 0L;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        AuctionHelper helper = AuctionHelper.getInstance();
        long now = System.currentTimeMillis();
        if (helper == null) {
            setState(false);
            return;
        }
        if (startPending) {
            AuctionRelist relist = Instance.get(AuctionRelist.class);
            if (relist != null && relist.isState() && relist.isBusy()) return;
            startPending = false;
            startSelling(helper);
        }
        if (!started && !helper.isAutoSellActive() && nextRelistAt == 0L
                && relistPhase == RelistPhase.IDLE) {
            setState(false);
            return;
        }
        if (started && !helper.isAutoSellActive()) {
            started = false;
            if (relistUnsold.isValue()) scheduleRelist(now);
            else {
                setState(false);
                return;
            }
        }
        if (!started && !helper.isAutoSellActive() && relistUnsold.isValue()) {
            processRelist(helper, now);
        }
        if (mc.player != null && mc.currentScreen == null
                && !helper.isAutoSellActive() && relistPhase == RelistPhase.IDLE) {
            if (nextRoamTime == 0L) {
                nextRoamTime = now + 25_000L + (long) (Math.random() * 20_000L);
            } else if (now >= nextRoamTime) {
                Object baritone = ru.recoin.common.util.other.BaritoneCompat.getPrimaryBaritone();
                if (baritone != null) {
                    int dx = (int) (Math.random() * 5.0D) - 2;
                    int dz = (int) (Math.random() * 5.0D) - 2;
                    if (dx != 0 || dz != 0) {
                        ru.recoin.common.util.other.BaritoneCompat.goNear(baritone, mc.player.getBlockPos().add(dx, 0, dz), 1);
                    }
                }
                nextRoamTime = now + 30_000L + (long) (Math.random() * 25_000L);
            }
        }
    }

    public boolean isRelistingAuction() {
        return relistPhase != RelistPhase.IDLE;
    }

    private void startSelling(AuctionHelper helper) {
        helper.startAutoSell(
                source.isSelected("Со всех контейнеров"),
                parseAnarchy(resourceAnarchy),
                parseAnarchy(sellAnarchy),
                parseAnarchy(trashAnarchy)
        );
        started = helper.isAutoSellActive();
    }

    private void scheduleRelist(long now) {
        relistPhase = RelistPhase.IDLE;
        relistTarget = ItemStack.EMPTY;
        attemptedSlots.clear();
        nextRelistAt = now + 300_000L + ThreadLocalRandom.current().nextLong(60_001L);
    }

    private void processRelist(AuctionHelper helper, long now) {
        if (mc.player == null || mc.player.networkHandler == null || mc.interactionManager == null) return;
        if (relistPhase == RelistPhase.IDLE) {
            if (nextRelistAt == 0L || now < nextRelistAt || mc.currentScreen != null) return;
            AuctionRelist relist = Instance.get(AuctionRelist.class);
            if (relist != null && relist.isState() && relist.isBusy()) return;
            int sale = parseAnarchy(sellAnarchy);
            if (sale <= 0) return;
            attemptedSlots.clear();
            relistStartedAt = now;
            if (!helper.isCurrentAnarchy(sale)) {
                mc.player.networkHandler.sendChatCommand("an" + sale);
                relistPhase = RelistPhase.SWITCH_ANARCHY;
                relistActionAt = now + 10_000L;
            } else {
                mc.player.networkHandler.sendChatCommand("ah");
                relistPhase = RelistPhase.OPEN_AUCTION;
                relistActionAt = now + 500L;
            }
            return;
        }
        if (now - relistStartedAt > 30_000L) {
            closeRelistScreen();
            scheduleRelist(now);
            return;
        }
        if (relistPhase == RelistPhase.SWITCH_ANARCHY) {
            if (now < relistActionAt || !helper.isCurrentAnarchy(parseAnarchy(sellAnarchy))) return;
            mc.player.networkHandler.sendChatCommand("ah");
            relistPhase = RelistPhase.OPEN_AUCTION;
            relistActionAt = now + 500L;
            return;
        }
        if (relistPhase == RelistPhase.WAIT_ITEM) {
            if (mc.currentScreen instanceof HandledScreen<?> screen
                    && !screen.getScreenHandler().getCursorStack().isEmpty()) {
                for (Slot slot : screen.getScreenHandler().slots) {
                    if (slot.inventory == mc.player.getInventory() && !slot.hasStack()) {
                        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slot.id, 0,
                                SlotActionType.PICKUP, mc.player);
                        break;
                    }
                }
                relistActionAt = now + 1_000L;
                return;
            }
            if (countInInventory(relistTarget) > relistBaselineCount) {
                closeRelistScreen();
                helper.startAutoSellRelist(relistTarget, parseAnarchy(sellAnarchy), parseAnarchy(trashAnarchy));
                started = helper.isAutoSellActive();
                relistPhase = RelistPhase.IDLE;
                relistTarget = ItemStack.EMPTY;
                nextRelistAt = 0L;
                if (!started) scheduleRelist(now);
            } else if (now >= relistActionAt) {
                relistPhase = RelistPhase.OPEN_STORAGE;
                relistActionAt = now;
            }
            return;
        }
        if (now < relistActionAt || !(mc.currentScreen instanceof HandledScreen<?> screen)) return;
        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        if (relistPhase == RelistPhase.OPEN_AUCTION) {
            if (!title.contains("аукцион") && !title.contains("auction")) return;
            Slot storage = findNamedSlot(screen, "хранилищ", "storage");
            if (storage == null) return;
            mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, storage.id, 0,
                    SlotActionType.PICKUP, mc.player);
            relistPhase = RelistPhase.OPEN_STORAGE;
            relistActionAt = now + 500L;
            return;
        }
        if (!title.contains("хранилищ") && !title.contains("storage")) return;
        Slot listing = findRelistListing(screen);
        if (listing == null) {
            closeRelistScreen();
            scheduleRelist(now);
            return;
        }
        relistTarget = listing.getStack().copy();
        relistBaselineCount = countInInventory(relistTarget);
        attemptedSlots.add(listing.id);
        mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, listing.id, 0,
                SlotActionType.PICKUP, mc.player);
        relistPhase = RelistPhase.WAIT_ITEM;
        relistActionAt = now + 3_000L;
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

    private Slot findRelistListing(HandledScreen<?> screen) {
        int count = Math.max(0, screen.getScreenHandler().slots.size() - 36);
        for (int i = 0; i < count; i++) {
            Slot slot = screen.getScreenHandler().getSlot(i);
            if (slot == null || !slot.hasStack() || attemptedSlots.contains(slot.id)) continue;
            ItemStack stack = slot.getStack();
            List<Text> tooltip = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
            if (AuctionListingUtil.isUnavailable(stack, tooltip)) continue;
            if (AuctionPriceParser.getTooltipTotal(tooltip) > 0L) return slot;
        }
        return null;
    }

    private int countInInventory(ItemStack target) {
        if (target.isEmpty() || mc.player == null) return 0;
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() == target.getItem()
                    && stack.getName().getString().equals(target.getName().getString())) total += stack.getCount();
        }
        return total;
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
