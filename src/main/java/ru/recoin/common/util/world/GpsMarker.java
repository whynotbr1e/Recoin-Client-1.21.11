package ru.recoin.common.util.world;

import lombok.Getter;
import lombok.experimental.UtilityClass;

@UtilityClass
public class GpsMarker {
    @Getter
    private boolean active;
    @Getter
    private int x;
    @Getter
    private int z;

    public void set(int x, int z) {
        GpsMarker.x = x;
        GpsMarker.z = z;
        active = true;
    }

    public void clear() {
        active = false;
    }
}
