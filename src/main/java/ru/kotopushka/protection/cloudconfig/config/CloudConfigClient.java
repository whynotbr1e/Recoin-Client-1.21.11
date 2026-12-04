package ru.kotopushka.protection.cloudconfig.config;

import com.google.gson.JsonObject;
import ru.kotopushka.protection.cloudconfig.transport.CloudConfigTransport;
import ru.kotopushka.protection.cloudconfig.transport.HttpCloudConfigTransport;
import ru.kotopushka.protection.cloudconfig.internal.json.JsonCodec;
import ru.kotopushka.protection.cloudconfig.internal.protocol.config.ConfigListResponse;
import ru.kotopushka.protection.cloudconfig.internal.protocol.config.ConfigPayload;
import ru.kotopushka.protection.cloudconfig.internal.protocol.config.ConfigResponse;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Objects;

/** Maps account config operations to the fleet backend API. */
public final class CloudConfigClient implements CloudConfigService {
    private static final String PATH = "/api/v1/site/configs";
    private final CloudConfigTransport transport;
    private final JsonCodec json;

    public CloudConfigClient(URI origin, String token) {
        this(new HttpCloudConfigTransport(origin, token));
    }

    public CloudConfigClient(CloudConfigTransport transport) {
        this.transport = Objects.requireNonNull(transport, "transport");
        this.json = new JsonCodec();
    }

    @Override
    public CloudConfig create(String title, String description, String content) throws IOException, InterruptedException {
        return requireConfig(send("POST", PATH, payload(title, description, content), ConfigResponse.class));
    }

    @Override
    public List<CloudConfig> list() throws IOException, InterruptedException {
        ConfigListResponse response = send("GET", PATH + "/mine", null, ConfigListResponse.class);
        if (response.items() == null || response.items().stream().anyMatch(Objects::isNull)) throw new IOException("Invalid config list response");
        return List.copyOf(response.items());
    }

    @Override
    public CloudConfig get(long id) throws IOException, InterruptedException {
        return requireValid(send("GET", PATH + "/" + id(id), null, CloudConfig.class));
    }

    @Override
    public CloudConfig update(long id, String title, String description, String content) throws IOException, InterruptedException {
        return requireConfig(send("PUT", PATH + "/" + id(id), payload(title, description, content), ConfigResponse.class));
    }

    @Override
    public void delete(long id) throws IOException, InterruptedException {
        send("DELETE", PATH + "/" + id(id), null, JsonObject.class);
    }

    private static long id(long id) {
        if (id <= 0) throw new IllegalArgumentException("Config id must be positive");
        return id;
    }

    private static CloudConfig requireConfig(ConfigResponse response) throws IOException {
        return requireValid(response.config());
    }

    private static CloudConfig requireValid(CloudConfig config) throws IOException {
        if (config == null || config.id() <= 0) throw new IOException("Invalid config response");
        return config;
    }

    private static ConfigPayload payload(String title, String description, String content) {
        return new ConfigPayload(Objects.requireNonNull(title, "title"), description == null ? "" : description,
                Objects.requireNonNull(content, "content"), false);
    }

    private <T> T send(String method, String path, Object body, Class<T> resultType) throws IOException, InterruptedException {
        CloudConfigTransport.Response response = transport.send(method, path, body == null ? null : json.encode(body));
        return json.decode(response, resultType);
    }
}
