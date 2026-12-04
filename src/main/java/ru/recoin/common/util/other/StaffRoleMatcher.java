package ru.recoin.common.util.other;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;

public final class StaffRoleMatcher {
    private static final int LIMIT = 2048;
    private static final List<String> PREFIXES = List.of("★", "helper", "moder", "staff", "admin", "curator",
            "trainee", "intern", "стажер", "сотрудник", "помощник", "админ", "модер", "хелпер", "куратор");
    private record DisplayRole(String display, boolean staff) {}
    private final UnaryOperator<String> stripFormatting;
    private final Map<String, Boolean> roles = new HashMap<>();
    private final Map<String, DisplayRole> displayRoles = new HashMap<>();

    public StaffRoleMatcher(UnaryOperator<String> stripFormatting) {
        this.stripFormatting = stripFormatting;
    }

    public boolean matches(String text) {
        Boolean cached = roles.get(text);
        if (cached != null) return cached;
        boolean staff = scan(stripFormatting.apply(text));
        if (roles.size() >= LIMIT) roles.clear();
        roles.put(text, staff);
        return staff;
    }

    public boolean matchesDisplay(String display, String playerName) {
        DisplayRole cached = displayRoles.get(playerName);
        if (cached != null && cached.display().equals(display)) return cached.staff();
        boolean staff = scan(stripFormatting.apply(display).replace(playerName, ""));
        if (displayRoles.size() >= LIMIT) displayRoles.clear();
        displayRoles.put(playerName, new DisplayRole(display, staff));
        return staff;
    }

    public void clear() {
        roles.clear();
        displayRoles.clear();
    }

    private static boolean scan(String text) {
        String normalized = text.toLowerCase(Locale.ROOT).replace('ё', 'е');
        for (String role : PREFIXES) if (normalized.contains(role)) return true;
        return false;
    }
}
