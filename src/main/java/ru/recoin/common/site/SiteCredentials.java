package ru.recoin.common.site;

import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public final class SiteCredentials {
    public record ResolvedValue(String value, String source) {}
    public static final URI ORIGIN = URI.create("https://recoindlc.fun");
    private static volatile String capturedLauncherToken = "";
    private static volatile boolean launcherTokenCaptured;
    private final Properties values;

    private SiteCredentials(Properties values) {
        this.values = values;
    }

    public static void captureLauncherSessionToken() {
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client == null || client.getSession() == null) return;
            launcherTokenCaptured = true;
            String token = client.getSession().getAccessToken();
            if (isUsableToken(token)) {
                capturedLauncherToken = token.strip();
            }
        } catch (Throwable ignored) {}
    }

    public static SiteCredentials load(Path clientDirectory) throws IOException {
        Properties values = new Properties();
        String override = System.getProperty("recoin.site.credentials", System.getenv("RECOIN_SITE_CREDENTIALS"));
        Path file = override == null || override.isBlank() ? clientDirectory.resolve("site.properties") : Path.of(override);
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                values.load(reader);
            }
        }
        return new SiteCredentials(values);
    }

    private ResolvedValue resolveValue(String key, String... names) {
        for (String name : names) {
            String value = System.getenv(name);
            if (value != null && !value.isBlank()) return new ResolvedValue(value.strip(), "env:" + name);
            value = System.getProperty(name);
            if (value != null && !value.isBlank()) return new ResolvedValue(value.strip(), "prop:" + name);
        }
        String fileValue = values.getProperty(key, "").strip();
        return fileValue.isEmpty() ? new ResolvedValue("", "") : new ResolvedValue(fileValue, "site.properties:" + key);
    }

    private String value(String key, String... names) {
        return resolveValue(key, names).value();
    }

    public String token() { return tokenResolved().value(); }

    public ResolvedValue tokenResolved() {
        ResolvedValue nativeValue = firstUsableNative(
                new NativeSource("User.getToken", com.adl.nativeprotect.User::getToken),
                new NativeSource("User.profile(token)", () -> com.adl.nativeprotect.User.getInstance().profile("token"))
        );
        if (!nativeValue.value().isEmpty()) return nativeValue;
        ResolvedValue configured = resolveValue("token", "RECOIN_SITE_TOKEN", "PROTECTION_TOKEN",
                "FLEET_TOKEN", "LAUNCHER_TOKEN", "PROTECTION_SESSION", "PROTECTION_SESSION_TOKEN",
                "protection.token", "fleet.token", "recoin.site.token");
        return isUsableToken(configured.value()) ? configured : new ResolvedValue("", "");
    }

    public String accessToken() { return accessTokenResolved().value(); }

    public ResolvedValue accessTokenResolved() {
        ResolvedValue nativeValue = firstUsableNative(
                new NativeSource("User.getAccessToken", com.adl.nativeprotect.User::getAccessToken),
                new NativeSource("User.profile(accessToken)", () -> com.adl.nativeprotect.User.getInstance().profile("accessToken"))
        );
        if (!nativeValue.value().isEmpty()) return nativeValue;
        ResolvedValue configured = resolveValue("accessToken", "RECOIN_SITE_ACCESS_TOKEN", "PROTECTION_ACCESS_TOKEN",
                "FLEET_ACCESS_TOKEN", "LAUNCHER_ACCESS_TOKEN",
                "protection.accessToken", "fleet.accessToken", "recoin.site.accessToken");
        return isUsableToken(configured.value()) ? configured : new ResolvedValue("", "");
    }

    public String launcherSessionToken() {
        if (!launcherTokenCaptured) captureLauncherSessionToken();
        return capturedLauncherToken;
    }

    public String developerCode() {
        return value("developerCode", "FLEET_DEV_CODE", "RECOIN_DEV_CODE", "fleet.devCode", "recoin.devCode");
    }

    public String hardwareId() {
        String nativeValue = firstNonBlank(
                safeNative(com.adl.nativeprotect.User::getHardwareId),
                safeNative(() -> com.adl.nativeprotect.User.getInstance().profile("hwid")),
                safeNative(() -> com.adl.nativeprotect.User.getInstance().profile("hardwareId"))
        );
        if (!nativeValue.isBlank()) return nativeValue;
        return value("hardwareId", "PROTECTION_HWID", "RECOIN_SITE_HWID", "FLEET_HWID",
                "protection.hwid", "fleet.hwid", "recoin.site.hwid");
    }

    private record NativeSource(String source, java.util.function.Supplier<String> supplier) {}

    private static ResolvedValue firstUsableNative(NativeSource... sources) {
        for (NativeSource candidate : sources) {
            String value = safeNative(candidate.supplier());
            if (isUsableToken(value)) return new ResolvedValue(value, candidate.source());
        }
        return new ResolvedValue("", "");
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) return candidate.strip();
        }
        return "";
    }

    private static boolean isUsableToken(String value) {
        if (value == null) return false;
        String stripped = value.strip();
        if (stripped.isEmpty()) return false;
        String lower = stripped.toLowerCase(Locale.ROOT);
        if (lower.equals("0") || lower.equals("null") || lower.equals("none")
                || lower.equals("-") || lower.equals("offline") || lower.equals("fabricmc")) {
            return false;
        }
        return stripped.chars().noneMatch(ch -> ch <= 32 || ch >= 127 || ch == ';' || ch == ',');
    }

    private static String safeNative(java.util.function.Supplier<String> supplier) {
        try {
            String value = supplier.get();
            return value == null ? "" : value.strip();
        } catch (Throwable ignored) {
            return "";
        }
    }
    public boolean shareServer() { return Boolean.parseBoolean(values.getProperty("shareServer", "false")); }

    @Override
    public String toString() { return "SiteCredentials[redacted]"; }
}
