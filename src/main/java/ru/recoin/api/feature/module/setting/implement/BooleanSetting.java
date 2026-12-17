package ru.recoin.api.feature.module.setting.implement;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.feature.module.setting.Setting;

import java.util.function.Supplier;

@Getter
@Setter
@Accessors(chain = true)
public class BooleanSetting extends Setting {
    private boolean value;
    private boolean lockedValue;

    public void lockWhen(Supplier<Boolean> condition, boolean value) {
        lockedValue = value;
        super.lockWhen(condition);
    }
    private Supplier<Boolean> lockedOff = () -> false;
    private int key = GLFW.GLFW_KEY_UNKNOWN;
    private int type = 1;

    public BooleanSetting(String name, String description) {
        super(name, description);
    }

    public BooleanSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }

    public boolean isValue() {
        return isLocked() ? lockedValue : value && !isLockedOff();
    }

    public boolean getConfiguredValue() {
        return value;
    }

    public boolean isLockedOff() {
        return lockedOff.get();
    }

    public BooleanSetting lockedOffWhen(Supplier<Boolean> condition) {
        lockedOff = condition;
        return this;
    }
}
