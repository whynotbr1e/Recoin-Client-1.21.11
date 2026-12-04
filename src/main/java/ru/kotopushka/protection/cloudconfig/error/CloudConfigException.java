package ru.kotopushka.protection.cloudconfig.error;

import java.io.IOException;

/** An HTTP error returned by the cloud config service. */
public final class CloudConfigException extends IOException {
    private final int statusCode;

    public CloudConfigException(int statusCode, String message) {
        super(message);
        this.statusCode = statusCode;
    }

    public int statusCode() {
        return statusCode;
    }
}
