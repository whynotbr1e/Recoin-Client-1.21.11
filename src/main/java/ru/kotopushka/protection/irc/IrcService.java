package ru.kotopushka.protection.irc;

import java.io.IOException;
import java.util.List;

public interface IrcService {
    ChatMessage send(String text) throws IOException, InterruptedException;
    List<ChatMessage> messages(long afterId) throws IOException, InterruptedException;
}
