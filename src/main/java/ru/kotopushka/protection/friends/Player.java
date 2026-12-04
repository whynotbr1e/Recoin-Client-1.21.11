package ru.kotopushka.protection.friends;

/** Website presence and, for accepted friends, the latest game heartbeat. */
public record Player(long uid, String nickname, boolean online, String status, String avatar, GamePresence game,
                     String role, Rank rank) {
    public record Rank(String name, String color) {}

    public Player(long uid, String nickname, boolean online, String status, String avatar, GamePresence game) {
        this(uid, nickname, online, status, avatar, game, null, null);
    }
}
