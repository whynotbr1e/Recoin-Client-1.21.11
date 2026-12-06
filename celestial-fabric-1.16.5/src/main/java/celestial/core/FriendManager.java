package celestial.core;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public final class FriendManager {
    private final Set<String> friends = new LinkedHashSet<>();

    public boolean isFriend(String name) {
        if (name == null) return false;
        return friends.contains(name.toLowerCase());
    }

    public boolean toggle(String name) {
        if (name == null || name.isEmpty()) return false;
        String lower = name.toLowerCase();
        if (friends.remove(lower)) {
            return false;
        }
        friends.add(lower);
        return true;
    }

    public void add(String name) {
        if (name != null && !name.isEmpty()) friends.add(name.toLowerCase());
    }

    public void remove(String name) {
        if (name != null) friends.remove(name.toLowerCase());
    }

    public Set<String> getAll() {
        return Collections.unmodifiableSet(friends);
    }
}
