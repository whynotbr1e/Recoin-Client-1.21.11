package ru.recoin.common.util.auction;

import net.minecraft.component.ComponentMap;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AuctionPriceParser {
    private static final Pattern PRICE_PATTERN = Pattern.compile("\\$\\s*([\\d\\s.,]+)");
    private static final Pattern KEYWORD_PRICE_PATTERN = Pattern.compile(
            "(?i)(?:цена|стоимость|price|cost|buy(?:out)?)[^\\d]{0,16}([\\d\\s.,]+)");
    private static final Pattern TOOLTIP_TOTAL_PRICE = Pattern.compile(
            "(?:цена|стоимость|price|cost)\\s*:?\\s*[$₽]?\\s*([0-9][0-9\\s.,]*)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TOOLTIP_TRAILING_CURRENCY = Pattern.compile(
            "(?:цена|стоимость|price|cost)\\s*:?\\s*([0-9][0-9\\s.,]*)\\s*[$₽]|([0-9][0-9\\s.,]*)\\s*[$₽]",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TOOLTIP_CURRENCY_PRICE = Pattern.compile("[$₽]\\s*([0-9][0-9\\s.,]*)");
    private static final Pattern FUNTIME_TOTAL_PRICE = Pattern.compile(
            "^\\s*(?:[$₽]\\s*)?цен[аa]\\s*:\\s*[$₽]?\\s*([0-9][0-9\\s.,]*)\\s*$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern MARKET_PRICE = Pattern.compile(
            "(?:цена|стоимость|price|cost)(?:\\s+(?:лота|товара|покупки|всего))?\\s*[:：-]?\\s*[$₽]?\\s*([0-9]+(?:[\\s.,][0-9]+)*)(?:\\s*([kкmм]))?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern MARKET_UNIT_PRICE = Pattern.compile(
            "(?:(?:цена|стоимость|price|cost)\\s*)?(?:за\\s*(?:1\\s*)?шт(?:ук[уы])?|/\\s*шт|per\\s*(?:item|unit))\\s*[:：-]?\\s*[$₽]?\\s*([0-9]+(?:[\\s.,][0-9]+)*)(?:\\s*([kкmм]))?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    public int getPrice(ItemStack stack) {
        ComponentMap tag = stack.getComponents();
        if (tag == null) return -1;

        String components = tag.toString();
        int directPrice = tryParse(components, PRICE_PATTERN);
        if (directPrice >= 0) return directPrice;
        return tryParse(components, KEYWORD_PRICE_PATTERN);
    }

    public static long getTooltipTotal(List<Text> tooltip) {
        if (tooltip == null) return -1L;
        long ft = getFunTimeTooltipTotal(tooltip);
        if (ft >= 0L) return ft;

        long currencyFallback = -1L;
        for (Text text : tooltip) {
            String raw = text.getString();
            String line = Formatting.strip(raw);
            if (line == null || line.isBlank()) continue;
            line = line.toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
            if (isPerItemLine(line)) continue;

            long exact = parseLong(line, TOOLTIP_TOTAL_PRICE);
            if (exact >= 0L) return exact;

            exact = parseLong(line, TOOLTIP_TRAILING_CURRENCY);
            if (exact >= 0L) return exact;

            if (currencyFallback < 0L) currencyFallback = parseLong(line, TOOLTIP_CURRENCY_PRICE);
        }
        return currencyFallback;
    }

    private static final Pattern NIGHTIX_TOTAL = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(?:цен[аa]|стоимость|price|итого|сумма|total|общая|за весь лот|за все)"
            + "(?:\\s+(?:лота|товара|покупки|всего))?\\s*[:：]?\\s*[$₽¤]?\\s*"
            + "([0-9]+(?:[\\s.,][0-9]+)*)(?:\\s*([kкmм]))?\\s*(?:[$₽¤]|р\\.?|rub|монет[аы]?|coins?)?\\s*$");

    public static long getNightixTotal(List<Text> tooltip) {
        long total = -1L;
        // Skip the custom item name. Never treat a unit price as the stack total.
        for (int i = 1; i < tooltip.size(); i++) {
            String line = Formatting.strip(tooltip.get(i).getString());
            if (line == null) continue;
            line = line.toLowerCase(Locale.ROOT).replace('ё', 'е')
                    .replace('\u00a0', ' ').replace('\u202f', ' ').trim();
            if (isPerItemLine(line)) continue;
            long price = parseMarketPrice(line, NIGHTIX_TOTAL);
            if (price <= 0L) continue;
            if (total > 0L && total != price) return -1L;
            total = price;
        }
        return total;
    }

    public static long getFunTimeTooltipTotal(List<Text> tooltip) {
        if (tooltip == null) return -1L;
        for (int i = 0; i < tooltip.size(); i++) {
            String raw = tooltip.get(i).getString();
            String line = Formatting.strip(raw);
            if (line == null) continue;
            line = line.toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
            if (isPerItemLine(line)) continue;
            long price = parseLong(line, FUNTIME_TOTAL_PRICE);
            if (price >= 0L) return price;
        }
        return -1L;
    }

    public static long getMarketUnitPrice(List<Text> tooltip, int count) {
        if (tooltip == null) return -1L;
        long unitPrice = -1L;
        for (Text text : tooltip) {
            String line = Formatting.strip(text.getString());
            if (line == null || line.isBlank()) continue;
            line = line.toLowerCase(Locale.ROOT).replace('ё', 'е')
                    .replace('\u00a0', ' ').replace('\u202f', ' ').trim();
            long price = parseMarketPrice(line, isPerItemLine(line) ? MARKET_UNIT_PRICE : MARKET_PRICE);
            if (price <= 0L && isPerItemLine(line)) price = parseMarketPrice(line, MARKET_PRICE);
            if (price <= 0L) continue;
            if (isPerItemLine(line)) {
                if (unitPrice < 0L) unitPrice = price;
            } else {
                return Math.max(1L, price / Math.max(1, count));
            }
        }
        long total = getTooltipTotal(tooltip);
        if (total > 0L) return Math.max(1L, total / Math.max(1, count));
        return unitPrice;
    }

    public static long getMarketTotalPrice(List<Text> tooltip) {
        for (Text text : tooltip) {
            String line = Formatting.strip(text.getString());
            if (line == null) continue;
            line = line.toLowerCase(Locale.ROOT).replace('ё', 'е')
                    .replace('\u00a0', ' ').replace('\u202f', ' ').trim();
            if (isPerItemLine(line)) continue;
            long price = parseMarketPrice(line, MARKET_PRICE);
            if (price > 0L) return price;
        }
        return getTooltipTotal(tooltip);
    }

    private static long parseMarketPrice(String line, Pattern pattern) {
        Matcher matcher = pattern.matcher(line);
        if (!matcher.find()) return -1L;
        String amount = matcher.group(1);
        String suffix = matcher.group(2);
        try {
            if (suffix != null) {
                double value = Double.parseDouble(amount.replace(" ", "").replace(',', '.'));
                double multiplier = suffix.equalsIgnoreCase("m") || suffix.equalsIgnoreCase("м") ? 1_000_000.0D : 1_000.0D;
                double price = value * multiplier;
                return price > 0.0D && price <= Long.MAX_VALUE ? Math.round(price) : -1L;
            }
            String digits = amount.replaceAll("[^0-9]", "");
            return digits.isEmpty() ? -1L : Long.parseLong(digits);
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    public static boolean isPerItemLine(String line) {
        return line.contains("за штуку") || line.contains("за 1 шт") || line.contains("/шт")
                || line.contains("за шт") || line.contains("per item") || line.contains("per unit") || line.contains("unit price");
    }

    private static long parseLong(String line, Pattern pattern) {
        Matcher matcher = pattern.matcher(line);
        if (!matcher.find()) return -1L;
        String match = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
        if (match == null) match = matcher.group();
        String digits = match.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return -1L;
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ignored) {
            return -1L;
        }
    }

    private int tryParse(String input, Pattern pattern) {
        Matcher matcher = pattern.matcher(input);
        if (!matcher.find()) return -1;
        String price = matcher.group(1).replaceAll("[^\\d]", "");
        if (price.isEmpty()) return -1;
        try {
            return Integer.parseInt(price);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
