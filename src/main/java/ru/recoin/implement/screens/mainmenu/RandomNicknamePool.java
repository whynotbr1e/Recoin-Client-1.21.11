package ru.recoin.implement.screens.mainmenu;

import java.util.ArrayList;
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
    private static final List<String> NAMES = buildNames();

    private RandomNicknamePool() {
    }

    static String next(Set<String> usedNames, List<String> accounts) {
        Set<String> unavailable = new HashSet<>();
        for (String used : usedNames) unavailable.add(used.toLowerCase(Locale.ROOT));
        for (String account : accounts) unavailable.add(account.toLowerCase(Locale.ROOT));

        int start = ThreadLocalRandom.current().nextInt(NAMES.size());
        for (int offset = 0; offset < NAMES.size(); offset++) {
            String candidate = NAMES.get((start + offset) % NAMES.size());
            if (!unavailable.contains(candidate.toLowerCase(Locale.ROOT))) return candidate;
        }
        return null;
    }

    static int size() {
        return NAMES.size();
    }

    private static List<String> buildNames() {
        List<String> names = new ArrayList<>(30_000);
        Set<String> unique = new HashSet<>(30_000);
        for (String start : STARTS) {
            for (String core : CORES) {
                for (String end : ENDS) {
                    String name = start + core + end;
                    if (name.length() < 3 || name.length() > 15 || !name.matches("[A-Za-z]+")) {
                        throw new IllegalStateException("Invalid generated nickname: " + name);
                    }
                    if (!unique.add(name.toLowerCase(Locale.ROOT))) {
                        throw new IllegalStateException("Duplicate generated nickname: " + name);
                    }
                    names.add(name);
                }
            }
        }
        if (names.size() != 30_000) {
            throw new IllegalStateException("Expected 30000 nicknames, got " + names.size());
        }
        return List.copyOf(names);
    }
}
