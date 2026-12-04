package ru.kotopushka.protection.irc.error;

import java.io.IOException;

/** An HTTP error returned by the chat service. */
public final class IrcException extends IOException {
    private final int statusCode;

    public IrcException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }
}
