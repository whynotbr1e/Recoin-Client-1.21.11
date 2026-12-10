package ru.recoin.common.util.mining;

import java.util.Locale;
import java.util.regex.Pattern;

public final class MiningServerRules {
    private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9a-fk-orx]");
    private static final Pattern ANARCHY = Pattern.compile("(?iu)(?:анархи[яи]|анка|anarchy|\\ban\\b)\\s*[-–—:#№]?\\s*(\\d{1,4})(?!\\d)");
    private static final Pattern SERVER_NUMBER = Pattern.compile("(?iu)(?:spooky\\s*time|fun\\s*time)(?:\\.(?:net|su))?\\s*[-–—:#№]\\s*(\\d{1,4})(?!\\d)");
    private static final Pattern HUB = Pattern.compile("(?iu)(?:^|[\\s|:»—–-])(?:хаб|лобби|hub|lobby)(?:$|[\\s#№:|—–-])");
    private static final Pattern COUNTDOWN = Pattern.compile("(?<!\\d)(\\d{1,2}):(\\d{2})(?!\\d)");

    private MiningServerRules() { }

    public static boolean supports(String address, String brand) {
        String host = clean(address).toLowerCase(Locale.ROOT);
        String software = clean(brand).toLowerCase(Locale.ROOT);
        return host.contains("spookytime") || host.contains("funtime")
                || software.contains("spookycore") || software.contains("botfilter");
    }

    public static String anarchy(String text) {
        String title = clean(text);
        for (Pattern pattern : new Pattern[]{ANARCHY, SERVER_NUMBER}) {
            var matcher = pattern.matcher(title);
            if (matcher.find()) return Integer.toString(Integer.parseInt(matcher.group(1)));
        }
        return "";
    }

    public static boolean isHub(String title) { return HUB.matcher(clean(title)).find(); }

    public static Long countdownMillis(String text) {
        var matcher = COUNTDOWN.matcher(clean(text));
        if (!matcher.find()) return null;
        int minutes = Integer.parseInt(matcher.group(1));
        int seconds = Integer.parseInt(matcher.group(2));
        return seconds < 60 ? (minutes * 60L + seconds) * 1000L : null;
    }

    public static boolean isMineTitle(String text) {
        return clean(text).toLowerCase(Locale.ROOT).replace(" ", "").replace("-", "").contains("автошахт");
    }

    public static String clean(String text) {
        return text == null ? "" : FORMATTING.matcher(text).replaceAll("").replace('\u00a0', ' ').strip();
    }
}
