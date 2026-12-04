package ru.recoin.implement.features.modules.misc;

import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;

import java.awt.Desktop;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AutoAuth extends Module {
    private static final long COMMAND_COOLDOWN_MS = 3_000L;

    private final TextSetting password = new TextSetting(
            "Password", "Password used for automatic /register and /login"
    ).setText("").setMin(1).setMax(64);

    private final ButtonSetting openPasswordsFolder = new ButtonSetting(
            "Passwords Folder", "Open the folder containing account-password entries"
    ).setButtonName("Open").setRunnable(this::openPasswordsFolder);

    private String activeAccount;
    private String lastSavedPassword = "";
    private String lastCommand = "";
    private long lastCommandAt;

    public AutoAuth() {
        super("AutoAuth", "Auto Auth", ModuleCategory.MISC);
        setup(password, openPasswordsFolder);
    }

    @Override
    public void activate() {
        synchronizeAccount();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        synchronizeAccount();
        saveChangedPassword();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        lastCommand = "";
        lastCommandAt = 0L;
        synchronizeAccount();
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isSend() || !(event.getPacket() instanceof GameMessageS2CPacket packet)) {
            return;
        }

        String message = Formatting.strip(packet.content().getString());
        if (message == null || message.isBlank()) {
            return;
        }

        synchronizeAccount();
        String lowered = message.toLowerCase(Locale.ROOT);
        String value = normalizedPassword();
        if (value.isEmpty() || containsWhitespace(value)) {
            return;
        }

        saveChangedPassword();

        if (isRegisterPrompt(lowered)) {
            String command = lowered.contains("/reg ") && !lowered.contains("/register")
                    ? "reg " : "register ";
            sendAuthCommand(command + value + " " + value);
        } else if (isLoginPrompt(lowered)) {
            String command = lowered.contains("/l ") && !lowered.contains("/login")
                    ? "l " : "login ";
            sendAuthCommand(command + value);
        }
    }

    private void synchronizeAccount() {
        String account = currentAccount();
        if (account.isEmpty() || account.equals(activeAccount)) {
            return;
        }

        if (activeAccount != null) {
            savePassword(activeAccount, normalizedPassword());
        }

        Map<String, String> entries = readEntries();
        String stored = findPassword(entries, account);
        if (stored != null) {
            password.setText(stored);
            lastSavedPassword = stored;
        } else if (activeAccount == null && !normalizedPassword().isEmpty()) {
            lastSavedPassword = "";
        } else {
            password.setText("");
            lastSavedPassword = "";
        }
        activeAccount = account;
    }

    private void saveChangedPassword() {
        String account = currentAccount();
        String value = normalizedPassword();
        if (account.isEmpty() || value.isEmpty() || value.equals(lastSavedPassword)) {
            return;
        }
        if (savePassword(account, value)) {
            activeAccount = account;
            lastSavedPassword = value;
        }
    }

    private synchronized boolean savePassword(String account, String value) {
        if (account == null || account.isBlank() || value == null || value.isBlank()) {
            return false;
        }

        Map<String, String> entries = readEntries();
        entries.keySet().removeIf(key -> key.equalsIgnoreCase(account));
        entries.put(account, value.replace("\r", "").replace("\n", ""));

        Path folder = passwordsFolder();
        Path file = passwordsFile();
        Path temporary = folder.resolve("accounts.txt.tmp");
        try {
            Files.createDirectories(folder);
            List<String> lines = new ArrayList<>(entries.size());
            entries.forEach((name, savedPassword) -> lines.add(name + ":" + savedPassword));
            Files.write(temporary, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            LoggerUtil.error("Could not save AutoAuth password", exception);
            return false;
        }
    }

    private synchronized Map<String, String> readEntries() {
        Map<String, String> entries = new LinkedHashMap<>();
        Path file = passwordsFile();
        if (!Files.isRegularFile(file)) {
            return entries;
        }

        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                int separator = line.indexOf(':');
                if (separator <= 0) {
                    continue;
                }
                String account = line.substring(0, separator).trim();
                String value = line.substring(separator + 1);
                if (!account.isEmpty() && !value.isEmpty()) {
                    entries.put(account, value);
                }
            }
        } catch (IOException exception) {
            LoggerUtil.error("Could not read AutoAuth passwords", exception);
        }
        return entries;
    }

    private String findPassword(Map<String, String> entries, String account) {
        return entries.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(account))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private void sendAuthCommand(String command) {
        long now = System.currentTimeMillis();
        if (command.equals(lastCommand) && now - lastCommandAt < COMMAND_COOLDOWN_MS) {
            return;
        }
        lastCommand = command;
        lastCommandAt = now;
        mc.execute(() -> {
            if (mc.player != null && mc.player.networkHandler != null) {
                mc.player.networkHandler.sendChatCommand(command);
            }
        });
    }

    private boolean isRegisterPrompt(String message) {
        return message.contains("/register")
                || message.contains("/reg ")
                || message.contains("please register")
                || message.contains("you need to register")
                || message.contains("register with")
                || message.contains("\u0437\u0430\u0440\u0435\u0433\u0438\u0441\u0442\u0440\u0438\u0440\u0443\u0439\u0442\u0435\u0441\u044c")
                || message.contains("\u043d\u0435 \u0437\u0430\u0440\u0435\u0433\u0438\u0441\u0442\u0440\u0438\u0440\u043e\u0432\u0430\u043d")
                || message.contains("\u043f\u0440\u0438\u0434\u0443\u043c\u0430\u0439\u0442\u0435 \u043f\u0430\u0440\u043e\u043b\u044c");
    }

    private boolean isLoginPrompt(String message) {
        return message.contains("/login")
                || message.contains("/l ")
                || message.contains("please login")
                || message.contains("please log in")
                || message.contains("you need to login")
                || message.contains("\u0430\u0432\u0442\u043e\u0440\u0438\u0437\u0443\u0439\u0442\u0435\u0441\u044c")
                || message.contains("\u0432\u0432\u0435\u0434\u0438\u0442\u0435 \u043f\u0430\u0440\u043e\u043b\u044c")
                || message.contains("\u0432\u043e\u0439\u0434\u0438\u0442\u0435 \u0432 \u0430\u043a\u043a\u0430\u0443\u043d\u0442");
    }

    private void openPasswordsFolder() {
        Path folder = passwordsFolder();
        try {
            Files.createDirectories(folder);
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(folder.toFile());
            } else {
                new ProcessBuilder("explorer.exe", folder.toAbsolutePath().toString()).start();
            }
        } catch (Exception exception) {
            LoggerUtil.error("Could not open AutoAuth passwords folder", exception);
        }
    }

    private Path passwordsFolder() {
        return Main.getInstance().getClientInfoProvider().clientDir().toPath().resolve("passwords");
    }

    private Path passwordsFile() {
        return passwordsFolder().resolve("accounts.txt");
    }

    private String currentAccount() {
        return mc.getSession() == null ? "" : mc.getSession().getUsername().trim();
    }

    private String normalizedPassword() {
        String value = password.getText();
        return value == null ? "" : value.trim();
    }

    private boolean containsWhitespace(String value) {
        return value.chars().anyMatch(Character::isWhitespace);
    }
}
