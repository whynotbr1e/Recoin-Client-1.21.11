package ru.recoin.implement.screens.mainmenu;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;


final class RandomNicknamePool {
    private static final String[] STARTS = {
            "X", "Thunder", "Ash", "Ayu", "Blaze", "Cry", "Dusk", "Echo", "Fae", "Frost",
            "Ghost", "Hex", "Ivy", "Jade", "Kiro", "Luna", "Mist", "Nova", "Onyx", "Pyro",
            "Raven", "Sky", "Twi", "Void", "Zen"
    };
    private static final String[] CORES = {
            "a", "storm", "bri", "cha", "dri", "e", "fa", "glo", "ka", "li",
            "mo", "na", "ori", "pra", "qui", "ra", "shi", "tor", "vex", "wy"
    };
    private static final String[] ENDS = {
            "x", "on", "ix", "ar", "en", "is", "or", "us", "yn", "el",
            "ia", "os", "um", "er", "ax", "ez", "in", "ox", "ry", "zen",
            "an", "ir", "ol", "yx", "ex", "ak", "ek", "ik", "ok", "ul",
            "as", "es", "at", "et", "it", "ot", "ay", "ey", "al", "il",
            "ur", "un", "ys", "yr", "ae", "io", "ka", "ra", "ze", "za",
            "ne", "ro", "mo", "vo", "xa", "dan", "ren", "ryn", "rix", "vor"
    };
    private static final int COUNT = STARTS.length * CORES.length * ENDS.length;

    private RandomNicknamePool() {
    }

    static String next(Set<String> usedNames, List<String> accounts) {
        Set<String> unavailable = new HashSet<>();
        for (String used : usedNames) unavailable.add(used.toLowerCase(Locale.ROOT));
        for (String account : accounts) unavailable.add(account.toLowerCase(Locale.ROOT));

        int start = ThreadLocalRandom.current().nextInt(COUNT);
        for (int offset = 0; offset < COUNT; offset++) {
            String candidate = nameAt((start + offset) % COUNT);
            if (!unavailable.contains(candidate.toLowerCase(Locale.ROOT))) return candidate;
        }
        return null;
    }

    static int size() {
        return COUNT;
    }

    // Same order as the nested loops, without materializing the full pool on first use.
    private static String nameAt(int index) {
        int prefix = index / ENDS.length;
        return STARTS[prefix / CORES.length] + CORES[prefix % CORES.length] + ENDS[index % ENDS.length];
    }
}
