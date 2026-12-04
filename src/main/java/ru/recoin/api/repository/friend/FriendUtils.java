package ru.recoin.api.repository.friend;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.*;
import java.util.List;


@Getter
@UtilityClass
public class FriendUtils {
    @Getter
    public final List<Friend> friends = new FriendList();
    @Getter(AccessLevel.NONE)
    private final Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    @Getter(AccessLevel.NONE)
    private int namesVersion = -1;
    @Getter(AccessLevel.NONE)
    private final Set<String> cloudNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    public synchronized void setCloudFriends(Collection<String> friends) {
        cloudNames.clear();
        friends.stream().filter(Objects::nonNull).filter(name -> !name.isBlank()).forEach(cloudNames::add);
    }

    public void addFriend(PlayerEntity player) {
        addFriend(player.getName().getString());
    }

    public void addFriend(String name) {
        friends.add(new Friend(name));
    }

    public void removeFriend(PlayerEntity player) {
        removeFriend(player.getName().getString());
    }

    public void removeFriend(String name) {
        friends.removeIf(friend -> friend.getName().equalsIgnoreCase(name));
    }

    public boolean isFriend(Entity entity) {
        if (entity instanceof PlayerEntity player) return isFriend(player.getGameProfile().name());
        return false;
    }

    public synchronized boolean isFriend(String friend) {
        if (friend == null) return false;
        if (cloudNames.contains(friend)) return true;
        if (friends.isEmpty()) return false;
        int version = ((FriendList) friends).version();
        if (version != namesVersion) {
            names.clear();
            for (Friend entry : friends) {
                if (entry.getName() != null) names.add(entry.getName());
            }
            namesVersion = version;
        }
        return names.contains(friend);
    }

    public void clear() {
        friends.clear();
    }

    private static final class FriendList extends ArrayList<Friend> {
        private int version() {
            return modCount;
        }
    }
}
