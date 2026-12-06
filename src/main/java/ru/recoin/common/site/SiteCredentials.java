package ru.recoin.common.site;

import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class SiteCredentials {
    public static final URI ORIGIN = URI.create("https://recoindlc.fun");
    private final Properties values;

    private SiteCredentials(Properties values) {
        this.values = values;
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

    private String value(String key, String... environment) {
        for (String name : environment) {
            String value = System.getenv(name);
            if (value != null && !value.isBlank()) return value.strip();
        }
        return values.getProperty(key, "").strip();
    }

    public String token() {
        String nativeValue = safeNative(com.adl.nativeprotect.User::getToken);
        if (!nativeValue.isBlank()) return nativeValue;
        return value("token", "RECOIN_SITE_TOKEN", "PROTECTION_TOKEN");
    }

    public String accessToken() {
        String nativeValue = safeNative(com.adl.nativeprotect.User::getAccessToken);
        if (!nativeValue.isBlank()) return nativeValue;
        return value("accessToken", "RECOIN_SITE_ACCESS_TOKEN", "PROTECTION_ACCESS_TOKEN");
    }

    public String developerCode() { return value("developerCode", "FLEET_DEV_CODE", "RECOIN_DEV_CODE"); }

    public String hardwareId() {
        String nativeValue = safeNative(com.adl.nativeprotect.User::getHardwareId);
        if (!nativeValue.isBlank()) return nativeValue;
        return value("hardwareId", "PROTECTION_HWID", "RECOIN_SITE_HWID");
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
