package ru.recoin.implement.features.modules.misc.autocraft;

import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.common.util.auction.AuctionListingUtil;
import ru.recoin.common.util.auction.AuctionPriceParser;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftPlan.Offer;
import ru.recoin.implement.features.modules.misc.autocraft.AutoCraftPlan.Tool;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AutoCraftMarket {
    private static final Pattern QUANTITY = Pattern.compile("(?:кол-во|количество|quantity)\\s*[:：]\\s*([0-9]{1,4})(?![0-9])");
    private static final Pattern SHORT_PRICE = Pattern.compile("(?:цена|стоимость|price|cost|[$₽]|за\\s+штуку|/\\s*шт|per item)"
            + "(?:\\s+(?:лота|товара|всего))?\\s*[:：]?\\s*[$₽]?\\s*([0-9]+(?: [0-9]{3})*(?:[.,][0-9]+)?)"
            + "\\s*([kк]{1,3}|[mмbб]|тыс|млрд|млн)(?![\\p{L}\\p{N}])");

    private AutoCraftMarket() {
    }

    public static List<Offer> offers(GenericContainerScreen screen, PlayerEntity player,
                                     Predicate<ItemStack> matches, boolean shop) {
        List<Offer> offers = new ArrayList<>();
        for (int slot = 0; slot < screen.getScreenHandler().getRows() * 9; slot++) {
            ItemStack stack = screen.getScreenHandler().getSlot(slot).getStack();
            if (stack.isEmpty() || !matches.test(stack)) continue;
            List<Text> tooltip = tooltip(stack, player);
            if (AuctionListingUtil.isUnavailable(stack, tooltip)) continue;
            int quantity = quantity(stack, tooltip, shop);
            long price = price(tooltip, quantity);
            if (price > 0L) offers.add(new Offer(slot, quantity, price));
        }
        return offers;
    }

    public static boolean isTool(ItemStack stack, Tool tool) {
        if (stack.isEmpty()) return false;
        String name = normalize(stack.getName().getString());
        if (!name.contains("изумруд") && !name.contains("emerald")) return false;
        return tool == Tool.SWORD ? name.contains("меч") || name.contains("sword")
                : name.contains("кирк") || name.contains("pickaxe");
    }

    public static boolean isShop(GenericContainerScreen screen) {
        String title = normalize(screen.getTitle().getString());
        return title.contains("магазин") || title.contains("shop")
                || title.contains("ресурс") || title.contains("материал") || title.contains("товары");
    }

    public static int resourceCategory(GenericContainerScreen screen, PlayerEntity player) {
        for (int slot = 0; slot < screen.getScreenHandler().getRows() * 9; slot++) {
            ItemStack stack = screen.getScreenHandler().getSlot(slot).getStack();
            if (stack.isEmpty()) continue;
            String name = normalize(stack.getName().getString());
            if ((name.equals("ресурсы") || name.equals("материалы") || name.equals("resources")
                    || name.equals("materials")) && price(tooltip(stack, player), 1) <= 0L) return slot;
        }
        return -1;
    }

    public static int confirmedPurchase(GenericContainerScreen screen, PlayerEntity player, Offer offer,
                                        Predicate<ItemStack> matches, boolean shop) {
        int button = -1;
        long confirmedPrice = -1L;
        boolean wrongQuantity = false;
        for (int slot = 0; slot < screen.getScreenHandler().getRows() * 9; slot++) {
            ItemStack stack = screen.getScreenHandler().getSlot(slot).getStack();
            if (stack.isEmpty()) continue;
            String name = normalize(stack.getName().getString());
            boolean green = stack.isOf(Items.LIME_STAINED_GLASS_PANE) || stack.isOf(Items.GREEN_STAINED_GLASS_PANE)
                    || stack.isOf(Items.LIME_STAINED_GLASS) || stack.isOf(Items.GREEN_STAINED_GLASS);
            boolean confirm = green || name.contains("подтвердить") || name.equals("купить") || name.equals("confirm");
            boolean preview = matches.test(stack);
            if (!preview && !confirm) continue;
            List<Text> tooltip = tooltip(stack, player);
            if (AuctionListingUtil.isUnavailable(stack, tooltip)) continue;
            if (confirm && (button < 0 || slot == 10)) button = slot;
            int quantity = preview ? quantity(stack, tooltip, shop) : offer.quantity();
            if (preview && quantity != offer.quantity()) wrongQuantity = true;
            confirmedPrice = Math.max(confirmedPrice, price(tooltip, quantity));
        }
        return !wrongQuantity && confirmedPrice > 0L && confirmedPrice <= offer.price() ? button : -1;
    }

    public static boolean isConfirmation(GenericContainerScreen screen) {
        String title = normalize(screen.getTitle().getString());
        return title.contains("подтверж") || title.contains("покупка") || title.contains("confirm") || title.contains("purchase");
    }

    private static long price(List<Text> tooltip, int quantity) {
        long shortUnit = -1L;
        for (Text text : tooltip) {
            String line = normalize(text.getString());
            Matcher match = SHORT_PRICE.matcher(line);
            if (!match.find()) continue;
            long amount = shortPrice(match);
            if (amount <= 0L) return -1L;
            if (!AuctionPriceParser.isPerItemLine(line)) return amount;
            shortUnit = amount;
        }
        long total = AuctionPriceParser.getTooltipTotal(tooltip);
        if (total > 0L) return total;
        if (tooltip.stream().noneMatch(line -> AuctionPriceParser.isPerItemLine(normalize(line.getString())))) return -1L;
        long unit = shortUnit > 0L ? shortUnit : AuctionPriceParser.getMarketUnitPrice(tooltip, quantity);
        return unit > 0L && unit <= Long.MAX_VALUE / quantity ? unit * quantity : -1L;
    }

    private static long shortPrice(Matcher match) {
        String suffix = match.group(2);
        int power = switch (suffix) {
            case "m", "м", "млн" -> 6;
            case "b", "б", "млрд" -> 9;
            case "тыс" -> 3;
            default -> 3 * suffix.length();
        };
        try {
            return new BigDecimal(match.group(1).replace(" ", "").replace(',', '.'))
                    .movePointRight(power).setScale(0, RoundingMode.CEILING).longValueExact();
        } catch (ArithmeticException e) {
            return -1L;
        }
    }

    private static int quantity(ItemStack stack, List<Text> tooltip, boolean shop) {
        if (shop) {
            for (Text text : tooltip) {
                Matcher matcher = QUANTITY.matcher(normalize(text.getString()));
                if (!matcher.find()) continue;
                int quantity = Integer.parseInt(matcher.group(1));
                if (quantity > 0) return quantity;
            }
        }
        return Math.max(1, stack.getCount());
    }

    private static List<Text> tooltip(ItemStack stack, PlayerEntity player) {
        return stack.getTooltip(Item.TooltipContext.DEFAULT, player, TooltipType.BASIC);
    }

    private static String normalize(String text) {
        return Formatting.strip(text).toLowerCase(Locale.ROOT).replace('ё', 'е')
                .replace('\u00a0', ' ').replace('\u202f', ' ').strip();
    }
}
