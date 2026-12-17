package ru.recoin.implement.features.modules.misc.funpay;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.features.modules.misc.AuctionRelist;
import ru.recoin.implement.features.modules.misc.AutoSell;
import ru.recoin.implement.features.modules.player.AutoBuy;

import java.util.Locale;
import java.util.regex.Pattern;

public final class MinecraftDelivery implements GameDelivery.Game {
    private static final Pattern SELLER = Pattern.compile("^[^\\p{L}\\p{N}]*Продавец:\\s*([A-Za-z0-9_]{3,16})\\s*$", 66);
    private static final Pattern PRICE = Pattern.compile("^[^\\p{L}\\p{N}]*Цен[аa]:\\s*\\$?([0-9][0-9 ,\\u00a0\\u202f]*)\\s*$", 66);
    private static final Pattern SCOREBOARD_BALANCE = Pattern.compile("Монет:\\s*\\$?([0-9][0-9 ,\\u00a0\\u202f]*)(?!\\s*[.,\\p{L}])", 66);
    private final MinecraftClient mc;
    private ScreenHandler beforeSearch;
    private ScreenHandler listingScreen;
    private ItemStack listingStack = ItemStack.EMPTY;

    public MinecraftDelivery(MinecraftClient mc) {
        this.mc = mc;
    }

    @Override
    public boolean matches(DeliverySettings settings) {
        return mc.player != null && mc.world != null && mc.getNetworkHandler() != null
                && !mc.isInSingleplayer() && ServerUtil.isSpookyTime()
                && mc.player.getGameProfile().name().equalsIgnoreCase(settings.account())
                && ServerUtil.getAnarchy() == settings.anarchy();
    }

    @Override
    public boolean playerPresent(String nickname) {
        var connection = mc.getNetworkHandler();
        return connection != null && connection.getPlayerList().stream()
                .anyMatch(entry -> nickname.equalsIgnoreCase(entry.getProfile().name()));
    }

    @Override
    public boolean auctionAvailable() {
        var buy = Instance.get(AutoBuy.class);
        var sell = Instance.get(AutoSell.class);
        var relist = Instance.get(AuctionRelist.class);
        return (buy == null || !buy.isState()) && (sell == null || !sell.isState())
                && (relist == null || !relist.isState());
    }

    @Override
    public void command(String command) {
        var connection = mc.getNetworkHandler();
        if (connection == null) throw new IllegalStateException("Игровое соединение закрыто.");
        connection.sendChatCommand(command);
    }

    @Override
    public void openAuction(String nickname) {
        beforeSearch = mc.player.currentScreenHandler;
        listingScreen = null;
        listingStack = ItemStack.EMPTY;
        command("ah " + nickname);
    }

    @Override
    public GameDelivery.AuctionListing findListing(String nickname, long budget) {
        if (mc.player.getInventory().getEmptySlot() < 0 || !(mc.currentScreen instanceof GenericContainerScreen screen)) return null;
        var handler = screen.getScreenHandler();
        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        if (handler == beforeSearch || handler != mc.player.currentScreenHandler || title.contains("подтвержден")
                || !(title.contains("аукцион") || title.contains("☃"))) return null;
        for (int i = 0; i < handler.getRows() * 9; i++) {
            var slot = handler.getSlot(i);
            var listing = parseListing(slot.getStack());
            if (listing != null && listing.seller().equalsIgnoreCase(nickname) && listing.price() <= budget) {
                listingScreen = handler;
                listingStack = slot.getStack().copy();
                return new GameDelivery.AuctionListing(handler.syncId, handler.getRevision(), slot.id, listing.seller(), listing.price());
            }
        }
        return null;
    }

    @Override
    public boolean buy(GameDelivery.AuctionListing listing) {
        if (!auctionAvailable() || mc.player == null || mc.interactionManager == null
                || mc.player.getInventory().getEmptySlot() < 0) return false;
        var handler = mc.player.currentScreenHandler;
        if (handler != listingScreen || handler.syncId != listing.window() || handler.getRevision() != listing.revision()) return false;
        ItemStack stack = handler.getSlot(listing.slot()).getStack();
        var current = parseListing(stack);
        if (current == null || !current.seller().equalsIgnoreCase(listing.seller()) || current.price() != listing.price()
                || stack.getCount() != listingStack.getCount() || !ItemStack.areItemsAndComponentsEqual(stack, listingStack)) return false;
        mc.interactionManager.clickSlot(handler.syncId, listing.slot(), 0, SlotActionType.QUICK_MOVE, mc.player);
        closeAuction();
        return true;
    }

    @Override
    public long scoreboardBalance() {
        if (mc.world == null) return -1L;
        Scoreboard scoreboard = mc.world.getScoreboard();
        if (scoreboard == null) return -1L;
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (objective == null) return -1L;
        for (ScoreboardEntry entry : scoreboard.getScoreboardEntries(objective)) {
            String text = Team.decorateName(scoreboard.getScoreHolderTeam(entry.owner()), entry.name())
                    .getString().replaceAll("§.", "").strip();
            var matcher = SCOREBOARD_BALANCE.matcher(text);
            if (matcher.find()) {
                return GameDelivery.parseCoins(matcher.group(1).replaceAll("[ \\u00a0\\u202f]", ""));
            }
        }
        return -1L;
    }

    @Override
    public void closeAuction() {
        beforeSearch = null;
        listingScreen = null;
        listingStack = ItemStack.EMPTY;
        if (mc.player != null && mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
        }
        if (mc.currentScreen instanceof GenericContainerScreen) {
            mc.setScreen(null);
        }
    }

    private static ListingPrice parseListing(ItemStack stack) {
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore == null) return null;
        String seller = "";
        long price = -1;
        for (var line : lore.lines()) {
            String text = line.getString().replaceAll("§.", "").strip();
            var sellerMatch = SELLER.matcher(text);
            var priceMatch = PRICE.matcher(text);
            if (sellerMatch.matches()) {
                if (!seller.isEmpty()) return null;
                seller = sellerMatch.group(1);
            } else if (priceMatch.matches()) {
                if (price != -1) return null;
                price = GameDelivery.parseCoins(priceMatch.group(1).replaceAll("[ \\u00a0\\u202f]", ""));
            }
        }
        return seller.isEmpty() || price <= 0 ? null : new ListingPrice(seller, price);
    }

    private record ListingPrice(String seller, long price) {}
}
