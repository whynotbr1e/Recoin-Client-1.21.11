package ru.recoin.core.client;

public final class UserProfile {
    private static final String DEFAULT_AVATAR = "recoin:textures/profile/default-avatar.png";
    private static final String DEFAULT_LOGO = "recoin:textures/logo_theme.png";
    private static final long RETRY_COOLDOWN_MS = 2_000L;

    private static volatile String cachedUsername;
    private static volatile String cachedProfileUsername;
    private static volatile String cachedExpire;
    private static volatile String cachedRole;
    private static volatile int cachedUid = Integer.MIN_VALUE;
    private static volatile long nextUsernameRetryAt;
    private static volatile long nextProfileRetryAt;
    private static volatile long nextExpireRetryAt;
    private static volatile long nextRoleRetryAt;
    private static volatile long nextUidRetryAt;

    private UserProfile() {
    }

    public static String getUsername() {
        String value = cachedUsername;
        if (value != null) return value;
        long now = System.currentTimeMillis();
        if (now < nextUsernameRetryAt) return "";
        String fetched = com.adl.nativeprotect.User.getUsername();
        if (fetched != null && !fetched.isBlank()) {
            cachedUsername = fetched;
            return fetched;
        }
        nextUsernameRetryAt = now + RETRY_COOLDOWN_MS;
        return fetched != null ? fetched : "";
    }

    public static String getProfileUsername() {
        String value = cachedProfileUsername;
        if (value != null) return value;
        long now = System.currentTimeMillis();
        if (now < nextProfileRetryAt) return null;
        String fetched = null;
        try {
            fetched = com.adl.nativeprotect.User.getInstance().profile("username");
        } catch (Throwable ignored) {
        }
        if (fetched != null && !fetched.isBlank()) {
            cachedProfileUsername = fetched;
            return fetched;
        }
        nextProfileRetryAt = now + RETRY_COOLDOWN_MS;
        return fetched;
    }

    public static int getUid() {
        int value = cachedUid;
        if (value != Integer.MIN_VALUE) return value;
        long now = System.currentTimeMillis();
        if (now < nextUidRetryAt) return 0;
        int fetched = com.adl.nativeprotect.User.getUid();
        if (fetched > 0) {
            cachedUid = fetched;
            return fetched;
        }
        nextUidRetryAt = now + RETRY_COOLDOWN_MS;
        return fetched;
    }

    public static String getUidString() {
        return Integer.toString(getUid());
    }

    public static String getExpire() {
        String value = cachedExpire;
        if (value != null) return value;
        long now = System.currentTimeMillis();
        if (now < nextExpireRetryAt) return "";
        String fetched = com.adl.nativeprotect.User.getExpire();
        if (fetched != null && !fetched.isBlank()) {
            cachedExpire = fetched;
            return fetched;
        }
        nextExpireRetryAt = now + RETRY_COOLDOWN_MS;
        return fetched != null ? fetched : "";
    }

    public static String getSubscriptionLabel() {
        String value = getExpire();
        if (value == null || value.isBlank()) return "Подписка: нет данных";
        value = value.trim();
        if (value.equalsIgnoreCase("lifetime") || value.equalsIgnoreCase("forever")) return "Подписка: навсегда";
        try {
            java.time.LocalDate expiry;
            if (value.matches("\\d{10,13}")) {
                long timestamp = Long.parseLong(value);
                expiry = java.time.Instant.ofEpochMilli(value.length() == 10 ? timestamp * 1000 : timestamp)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate();
            } else {
                expiry = java.time.LocalDate.parse(value.length() >= 10 ? value.substring(0, 10) : value);
            }
            long days = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), expiry);
            return days < 0 ? "Подписка истекла" : "Подписка: " + days + " дн.";
        } catch (java.time.DateTimeException | NumberFormatException ignored) {
            return "Подписка: " + value;
        }
    }

    public static String getRole() {
        String value = cachedRole;
        if (value != null) return value;
        long now = System.currentTimeMillis();
        if (now < nextRoleRetryAt) return "";
        String fetched = com.adl.nativeprotect.User.getRole();
        if (fetched != null && !fetched.isBlank()) {
            cachedRole = fetched;
            return fetched;
        }
        nextRoleRetryAt = now + RETRY_COOLDOWN_MS;
        return fetched != null ? fetched : "";
    }

    public static String getAvatar() {
        return DEFAULT_AVATAR;
    }

    public static String getSubscriptionEndLabel() {
        return subscriptionEndLabel(true, true);
    }

    public static String getSubscriptionDateLabel(boolean russian) {
        return subscriptionEndLabel(russian, false);
    }

    private static String subscriptionEndLabel(boolean russian, boolean includeDays) {
        String value = getExpire();
        if (value == null || value.isBlank()) return russian ? "Подписка: нет данных" : "No expiry data";
        value = value.trim();
        if (value.equalsIgnoreCase("lifetime") || value.equalsIgnoreCase("forever"))
            return russian ? "Подписка: навсегда" : "Lifetime";
        try {
            java.time.LocalDate expiry;
            if (value.matches("\\d{10,13}")) {
                long timestamp = Long.parseLong(value);
                expiry = java.time.Instant.ofEpochMilli(value.length() == 10 ? timestamp * 1000 : timestamp)
                        .atZone(java.time.ZoneId.systemDefault()).toLocalDate();
            } else {
                expiry = java.time.LocalDate.parse(value.length() >= 10 ? value.substring(0, 10) : value);
            }
            long days = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.now(), expiry);
            String date = expiry.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
            if (!includeDays) {
                if (days < 0) return (russian ? "Истекла " : "Expired ") + date;
                return (russian ? "До " : "Till: ") + date;
            }
            return days < 0 ? "Истекла " + date : "до " + date + " · " + days + " дн.";
        } catch (java.time.DateTimeException | NumberFormatException ignored) {
            return (russian ? "Подписка: " : "Subscription: ") + value;
        }
    }

    public static boolean isDefaultAvatar() {
        return true;
    }

    public static String getLogo() {
        return DEFAULT_LOGO;
    }
}
