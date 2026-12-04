package ru.kotopushka.protection.friends;

import java.util.List;

public record FriendLists(List<Player> friends, List<Player> incoming, List<Player> outgoing) {
    public FriendLists {
        friends = List.copyOf(friends);
        incoming = List.copyOf(incoming);
        outgoing = List.copyOf(outgoing);
    }
}
