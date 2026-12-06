package celestial.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public final class StaffManager {
    private final Set<String> staff = new LinkedHashSet<>();
    private final Set<String> prefixes = new LinkedHashSet<>(Arrays.asList(
            "admin", "moder", "helper", "curator", "st.moder", "ml.moder",
            "gl.admin", "owner", "dev", "yt", "media", "staff", "модер", "админ", "хелпер"
    ));

    public boolean isStaff(String name) {
        if (name == null) return false;
        return staff.contains(name.toLowerCase());
    }

    public boolean matchesPrefix(String displayName) {
        if (displayName == null) return false;
        String lower = displayName.toLowerCase();
        for (String p : prefixes) {
            if (lower.contains(p)) return true;
        }
        return false;
    }

    public void add(String name) {
        if (name != null && !name.isEmpty()) staff.add(name.toLowerCase());
    }

    public void remove(String name) {
        if (name != null) staff.remove(name.toLowerCase());
    }

    public Set<String> getAll() {
        return Collections.unmodifiableSet(staff);
    }
}
