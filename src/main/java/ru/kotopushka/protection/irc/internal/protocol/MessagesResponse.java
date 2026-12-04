package ru.kotopushka.protection.irc.internal.protocol;

import java.util.List;
import ru.kotopushka.protection.irc.ChatMessage;

public record MessagesResponse(List<ChatMessage> messages) {}
