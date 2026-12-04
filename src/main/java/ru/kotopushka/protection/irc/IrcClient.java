package ru.kotopushka.protection.irc;

import ru.kotopushka.protection.irc.internal.json.JsonCodec;
import ru.kotopushka.protection.irc.internal.protocol.MessageResponse;
import ru.kotopushka.protection.irc.internal.protocol.MessagesResponse;
import ru.kotopushka.protection.irc.internal.protocol.SendMessage;
import ru.kotopushka.protection.irc.transport.HttpIrcTransport;
import ru.kotopushka.protection.irc.transport.IrcTransport;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Objects;

/** Synchronous game chat client scoped to the authenticated account's tenant. */
public final class IrcClient implements IrcService {
    private static final String PATH = "/api/v1/site/irc/messages";
    private final IrcTransport transport;
    private final JsonCodec json = new JsonCodec();

    public IrcClient(URI tenant, String token) { this(new HttpIrcTransport(tenant, token)); }
    public IrcClient(IrcTransport transport) { this.transport = Objects.requireNonNull(transport, "transport"); }

    @Override public ChatMessage send(String text) throws IOException, InterruptedException {
        Objects.requireNonNull(text, "text");
        String cleaned = text.strip();
        if (cleaned.isEmpty() || cleaned.length() > 256 || cleaned.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Message must contain 1 to 256 characters without control characters");
        }
        MessageResponse response = json.decode(transport.send("POST", PATH, json.encode(new SendMessage(cleaned))), MessageResponse.class);
        return valid(response.message());
    }

    @Override public List<ChatMessage> messages(long afterId) throws IOException, InterruptedException {
        if (afterId < 0) throw new IllegalArgumentException("Message cursor must not be negative");
        MessagesResponse response = json.decode(transport.send("GET", PATH + "?after=" + afterId, null), MessagesResponse.class);
        if (response.messages() == null) throw new IOException("Invalid chat response");
        for (ChatMessage message : response.messages()) valid(message);
        return List.copyOf(response.messages());
    }

    private static ChatMessage valid(ChatMessage message) throws IOException {
        if (message == null || message.id() <= 0 || message.uid() <= 0 || message.nickname() == null || message.text() == null) {
            throw new IOException("Invalid chat message");
        }
        return message;
    }
}
