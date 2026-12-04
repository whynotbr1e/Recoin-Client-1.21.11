package ru.kotopushka.protection.friends.error;

import java.io.IOException;

/** An HTTP error returned by the friends service. */
public final class FriendsException extends IOException {
    private final int statusCode;

    public FriendsException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }
}
