package ru.recoin.api.system.discord;

import com.google.gson.JsonArray;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.util.Identifier;
import ru.recoin.core.Main;
import ru.recoin.core.client.UserProfile;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Setter
@Getter
public class DiscordManager {
    private static final String CLIENT_ID = "1426534625882279976";
    private static final String TELEGRAM_URL = "https://t.me/RecoinDLC";
    private static final String LARGE_IMAGE_URL =
            "https://raw.githubusercontent.com/kodekbogvibecode-ops/recoin-rpc-assets/main/recoin_rpc.gif";
    private static final String LARGE_IMAGE_KEY = "recoin";
    private static final Gson GSON = new Gson();

    private final DiscordDaemonThread discordDaemonThread = new DiscordDaemonThread();
    private final long startTimestamp = System.currentTimeMillis() / 1000L;
    private boolean running;
    private volatile boolean paused;
    private DiscordInfo info = new DiscordInfo("Unknown", "", "");
    private Identifier avatarId;
    private RandomAccessFile ipc;
    private boolean failureLogged;

    public void init() {
        running = true;
        updatePresence();
        discordDaemonThread.start();
    }

    private synchronized void updatePresence() {
        if (paused) return;
        try {
            if (ipc == null) {
                ipc = connectIpc();
                System.out.println("Discord RPC IPC connected");
            }

            JsonObject activity = new JsonObject();
            activity.addProperty("details", "Build: 2.7 #global");
            activity.addProperty("state", "UID: " + UserProfile.getUidString());

            JsonObject timestamps = new JsonObject();
            timestamps.addProperty("start", startTimestamp);
            activity.add("timestamps", timestamps);

            JsonObject assets = new JsonObject();
            assets.addProperty("large_image", LARGE_IMAGE_URL.isBlank() ? LARGE_IMAGE_KEY : LARGE_IMAGE_URL);
            assets.addProperty("large_text", "UID: " + UserProfile.getUid());
            activity.add("assets", assets);

            JsonArray buttons = new JsonArray();
            JsonObject telegramButton = new JsonObject();
            telegramButton.addProperty("label", "Telegram");
            telegramButton.addProperty("url", TELEGRAM_URL);
            buttons.add(telegramButton);
            activity.add("buttons", buttons);

            JsonObject args = new JsonObject();
            args.addProperty("pid", ProcessHandle.current().pid());
            args.add("activity", activity);

            JsonObject payload = new JsonObject();
            payload.addProperty("cmd", "SET_ACTIVITY");
            payload.add("args", args);
            payload.addProperty("nonce", UUID.randomUUID().toString());

            writeFrame(1, payload);
            failureLogged = false;
        } catch (Throwable throwable) {
            closeIpc();
            if (!failureLogged) {
                failureLogged = true;
                System.err.println("Discord RPC update failed: " + throwable.getClass().getSimpleName() + " - " + throwable.getMessage());
            }
        }
    }

    public void stopRPC() {
        running = false;
        try {
            JsonObject payload = new JsonObject();
            writeFrame(2, payload);
        } catch (Throwable ignored) {
        }
        closeIpc();
    }

    public synchronized void setPaused(boolean paused) {
        if (this.paused == paused) return;
        this.paused = paused;
        if (paused) {
            try {
                if (ipc != null) {
                    JsonObject args = new JsonObject();
                    args.addProperty("pid", ProcessHandle.current().pid());
                    args.add("activity", com.google.gson.JsonNull.INSTANCE);
                    JsonObject payload = new JsonObject();
                    payload.addProperty("cmd", "SET_ACTIVITY");
                    payload.add("args", args);
                    payload.addProperty("nonce", UUID.randomUUID().toString());
                    writeFrame(1, payload);
                }
            } catch (IOException ignored) {
            } finally {
                closeIpc();
            }
        } else if (running) {
            updatePresence();
        }
    }

    public void load() throws IOException {
    }

    private RandomAccessFile connectIpc() throws IOException {
        IOException lastException = null;
        for (int i = 0; i < 10; i++) {
            try {
                RandomAccessFile file = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");

                JsonObject handshake = new JsonObject();
                handshake.addProperty("v", 1);
                handshake.addProperty("client_id", CLIENT_ID);
                writeFrame(file, 0, handshake);
                return file;
            } catch (IOException exception) {
                lastException = exception;
            }
        }

        throw lastException == null ? new IOException("Discord IPC pipe not found") : lastException;
    }

    private void writeFrame(int opcode, JsonObject payload) throws IOException {
        if (ipc == null) {
            throw new IOException("Discord IPC is not connected");
        }
        writeFrame(ipc, opcode, payload);
    }

    private void writeFrame(RandomAccessFile file, int opcode, JsonObject payload) throws IOException {
        byte[] data = GSON.toJson(payload).getBytes(StandardCharsets.UTF_8);
        ByteBuffer header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
        header.putInt(opcode);
        header.putInt(data.length);
        file.write(header.array());
        file.write(data);
    }

    private void closeIpc() {
        if (ipc == null) {
            return;
        }
        try {
            ipc.close();
        } catch (IOException ignored) {
        }
        ipc = null;
    }

    private class DiscordDaemonThread extends Thread {
        @Override
        public void run() {
            setName("Discord-RPC");

            while (Main.getInstance().getDiscordManager().isRunning()) {
                updatePresence();
                try {
                    Thread.sleep(15000L);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    public record DiscordInfo(String userName, String avatarUrl, String userId) {
    }
}
