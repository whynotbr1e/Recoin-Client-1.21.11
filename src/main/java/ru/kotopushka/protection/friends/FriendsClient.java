package ru.kotopushka.protection.friends;

import com.google.gson.JsonObject;
import ru.kotopushka.protection.friends.internal.json.JsonCodec;
import ru.kotopushka.protection.friends.internal.protocol.FriendListsResponse;
import ru.kotopushka.protection.friends.internal.protocol.PlayerSearchResponse;
import ru.kotopushka.protection.friends.transport.FriendsTransport;
import ru.kotopushka.protection.friends.transport.HttpFriendsTransport;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/** Friends and presence of the authenticated account in one tenant. */
public final class FriendsClient implements FriendsService {
    private static final String PATH = "/api/v1/site/friends";
    private final FriendsTransport transport;
    private final JsonCodec json = new JsonCodec();

    public FriendsClient(URI origin, String token) { this(new HttpFriendsTransport(origin, token)); }
    public FriendsClient(FriendsTransport transport) { this.transport = Objects.requireNonNull(transport, "transport"); }

    @Override public FriendLists list() throws IOException, InterruptedException { return lists("GET", PATH); }

    @Override public List<Player> search(String query) throws IOException, InterruptedException {
        String path = PATH + "/search?q=" + URLEncoder.encode(Objects.requireNonNull(query, "query"), StandardCharsets.UTF_8);
        return valid(send("GET", path, null, PlayerSearchResponse.class).players());
    }

    @Override public FriendLists sendRequest(long uid) throws IOException, InterruptedException { return action("request", uid); }
    @Override public FriendLists acceptRequest(long uid) throws IOException, InterruptedException { return action("accept", uid); }
    @Override public FriendLists declineRequest(long uid) throws IOException, InterruptedException { return action("decline", uid); }
    @Override public FriendLists cancelRequest(long uid) throws IOException, InterruptedException { return action("cancel", uid); }
    @Override public FriendLists removeFriend(long uid) throws IOException, InterruptedException { return action("remove", uid); }

    @Override public void updatePresence(String activity, String server) throws IOException, InterruptedException {
        Objects.requireNonNull(activity, "activity");
        if (activity.isBlank() || activity.length() > 64 || (server != null && server.length() > 255)) {
            throw new IllegalArgumentException("Invalid game presence");
        }
        send("POST", PATH + "/presence", new GamePresence(activity, server), JsonObject.class);
    }

    @Override public void clearPresence() throws IOException, InterruptedException {
        send("DELETE", PATH + "/presence", null, JsonObject.class);
    }

    private FriendLists action(String action, long uid) throws IOException, InterruptedException {
        if (uid <= 0) throw new IllegalArgumentException("Public UID must be positive");
        JsonObject body = new JsonObject();
        body.addProperty("uid", uid);
        FriendListsResponse r = send("POST", PATH + "/" + action, body, FriendListsResponse.class);
        return new FriendLists(valid(r.friends()), valid(r.incoming()), valid(r.outgoing()));
    }

    private FriendLists lists(String method, String path) throws IOException, InterruptedException {
        FriendListsResponse r = send(method, path, null, FriendListsResponse.class);
        return new FriendLists(valid(r.friends()), valid(r.incoming()), valid(r.outgoing()));
    }

    private static List<Player> valid(List<Player> players) throws IOException {
        if (players == null || players.stream().anyMatch(p -> p == null || p.uid() <= 0 || p.nickname() == null)) {
            throw new IOException("Invalid friends response");
        }
        return List.copyOf(players);
    }

    private <T> T send(String method, String path, Object body, Class<T> type) throws IOException, InterruptedException {
        return json.decode(transport.send(method, path, body == null ? null : json.encode(body)), type);
    }
}
