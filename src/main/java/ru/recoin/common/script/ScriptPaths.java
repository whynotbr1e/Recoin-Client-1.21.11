package ru.recoin.common.script;

import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.nio.file.Path;

@UtilityClass
public class ScriptPaths {
    public File root() {
        return new File(new File(MinecraftClient.getInstance().runDirectory, "recoin"), "scripts");
    }

    public File api() {
        return new File(root(), ".api");
    }

    public File apiJar() {
        return new File(api(), "script-api.jar");
    }

    public Path data(String owner) {
        return new File(root(), ".data").toPath().resolve(owner);
    }

    public String safeName(String raw) {
        if (raw == null || raw.isEmpty()) return "storage";
        StringBuilder builder = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = Character.toLowerCase(raw.charAt(i));
            builder.append(Character.isLetterOrDigit(c) || c == '_' || c == '-' ? c : '_');
        }
        return builder.toString();
    }
}
