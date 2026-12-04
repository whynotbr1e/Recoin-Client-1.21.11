package com.adl.nativeprotect;

public final class User {

    private static final User instance = new User();

    public static User getInstance() {
        return instance;
    }

    private User() {
    }

    @Native
    public static String getUsername() {
        String v = System.getenv("PROTECTION_USERNAME");
        return v == null ? "kotopushka1337" : v;
    }

    @Native
    public static int getUid() {
        String v = System.getenv("PROTECTION_UID");
        if (v == null || v.isEmpty()) return 0;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return 1337;
        }
    }

    @Native
    public static String getExpire() {
        String v = System.getenv("PROTECTION_EXPIRE");
        return v == null ? "2036-06-06" : v;
    }

    @Native
    public static String getRole() {
        String v = System.getenv("PROTECTION_ROLE");
        return v == null ? "admin" : v;
    }

    public String profile(String profile) {
        if (profile == null) return "";
        return switch (profile) {
            case "username" -> getUsername();
            case "uid" -> Integer.toString(getUid());
            case "role" -> getRole();
            case "subTime", "expire" -> getExpire();
            default -> "";
        };
    }
}
