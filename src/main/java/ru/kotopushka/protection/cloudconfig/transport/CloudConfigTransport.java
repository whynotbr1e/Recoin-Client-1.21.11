package ru.kotopushka.protection.cloudconfig.transport;

import java.io.IOException;
import java.util.Objects;

/** Sends a JSON request to the configured tenant and returns its HTTP response. */
@FunctionalInterface
public interface CloudConfigTransport {
    Response send(String method, String path, String jsonBody) throws IOException, InterruptedException;

    record Response(int statusCode, String body) {
        public Response {
            Objects.requireNonNull(body, "body");
        }
    }
}
