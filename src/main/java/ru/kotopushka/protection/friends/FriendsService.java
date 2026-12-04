package ru.kotopushka.protection.friends;

import java.io.IOException;
import java.util.List;

public interface FriendsService {
    FriendLists list() throws IOException, InterruptedException;
    List<Player> search(String query) throws IOException, InterruptedException;
    FriendLists sendRequest(long uid) throws IOException, InterruptedException;
    FriendLists acceptRequest(long uid) throws IOException, InterruptedException;
    FriendLists declineRequest(long uid) throws IOException, InterruptedException;
    FriendLists cancelRequest(long uid) throws IOException, InterruptedException;
    FriendLists removeFriend(long uid) throws IOException, InterruptedException;
    void updatePresence(String activity, String server) throws IOException, InterruptedException;
    void clearPresence() throws IOException, InterruptedException;
}
