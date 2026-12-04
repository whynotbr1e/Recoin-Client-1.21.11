package ru.recoin.common.util.warden;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class WardenText {
    private static final Pattern CLOCK = Pattern.compile("(?<![\\d:.])(\\d{1,3})\\s*[:.]\\s*(\\d{2})(?:\\s*[:.]\\s*(\\d{2}))?(?![\\d:.])");
    private static final Pattern UNIT = Pattern.compile("(\\d+)\\s*(час(?:а|ов)?|hours?|h|мин(?:ут[аы]?)?|minutes?|м|m|сек(?:унд[аы]?)?|seconds?|с|s)(?!\\p{L})", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern COMBAT = Pattern.compile("pvp|пвп|combat|комбат|в бою|режим боя|боевой режим|(?U)(?:^|\\W)кт(?:\\W|$)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private WardenText() {}

    public static String clean(String text) {
        return text == null ? "" : text.replaceAll("(?i)§[0-9a-fk-orx]", "").replace('\u00a0', ' ')
                .replace('：', ':').toLowerCase(Locale.ROOT).strip();
    }

    public static long duration(String text) {
        String value = clean(text);
        Matcher clock = CLOCK.matcher(value);
        if (clock.find()) {
            long first = Long.parseLong(clock.group(1));
            long second = Long.parseLong(clock.group(2));
            if (second >= 60L) return -1L;
            if (clock.group(3) == null) return (first * 60L + second) * 1000L;
            long third = Long.parseLong(clock.group(3));
            return third < 60L ? (first * 3600L + second * 60L + third) * 1000L : -1L;
        }
        Matcher unit = UNIT.matcher(value);
        long seconds = 0L;
        boolean found = false;
        while (unit.find()) {
            String suffix = unit.group(2);
            long multiplier = suffix.startsWith("ч") || suffix.startsWith("h") ? 3600L
                    : suffix.startsWith("м") || suffix.startsWith("m") ? 60L : 1L;
            try {
                seconds = Math.addExact(seconds, Math.multiplyExact(Long.parseLong(unit.group(1)), multiplier));
            } catch (ArithmeticException | NumberFormatException ignored) {
                return -1L;
            }
            found = true;
        }
        return found && seconds <= Long.MAX_VALUE / 1000L ? seconds * 1000L : -1L;
    }

    public static boolean combatActive(String text) {
        String value = clean(text);
        return COMBAT.matcher(value).find() && !value.contains("закончил") && !value.contains("заверш")
                && !value.contains("не в бою") && !value.contains("отключ") && duration(value) != 0L;
    }
}
