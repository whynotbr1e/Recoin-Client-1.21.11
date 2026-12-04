package ru.kotopushka.protection.irc;

/** Server-assigned message ID, public sender UID and Unix timestamp in milliseconds. */
public record ChatMessage(long id, long uid, String nickname, String text, long timestamp, String role) {
    public ChatMessage(long id, long uid, String nickname, String text, long timestamp) {
        this(id, uid, nickname, text, timestamp, null);
    }
}
