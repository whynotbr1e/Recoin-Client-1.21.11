package ru.recoin.common.util.bot;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.session.Session;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.network.ClientConnection;
import net.minecraft.util.hit.HitResult;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

@Getter
@FieldDefaults(level = AccessLevel.PACKAGE)
public final class BotSession {
    public net.minecraft.text.Text wardenHeader;
    public enum State { CONNECTING, LOGIN, PLAYING, DISCONNECTED }

    final String name;
    final String address;
    volatile State state;
    volatile String status = "";

    volatile ClientConnection connection;
    Session mcSession;
    BotBrain brain;

    ClientWorld world;
    ClientPlayerEntity player;
    ClientPlayerInteractionManager interactionManager;
    Entity camera;
    Entity targetedEntity;
    HitResult crosshairTarget;
    int itemUseCooldown;
    boolean[] keys;
    Screen screen;

    final Queue<Runnable> tasks = new ConcurrentLinkedQueue<>();
    final Deque<String> chat = new ArrayDeque<>();
    int backgroundTicks;
    float tickMillis;
    long disconnectedAt;

    BotSession(String name, String address, State state) {
        this.name = name;
        this.address = address;
        this.state = state;
    }

    BotBrain brain() {
        if (brain == null) brain = new BotBrain();
        return brain;
    }

    void addChat(String line) {
        synchronized (chat) {
            chat.addLast(line);
            while (chat.size() > 50) chat.removeFirst();
        }
    }

    public List<String> recentChat(int count) {
        synchronized (chat) {
            List<String> all = List.copyOf(chat);
            return all.subList(Math.max(0, all.size() - count), all.size());
        }
    }

    public boolean isActive() {
        return BotSessions.active() == this;
    }

    public int loadedChunks() {
        return world == null ? 0 : world.getChunkManager().getLoadedChunkCount();
    }

    public int entityCount() {
        return world == null ? 0 : world.getRegularEntityCount();
    }

    public float health() {
        return player == null ? 0.0F : player.getHealth();
    }
}
