package ru.recoin.api.feature.module.setting;

import lombok.Getter;
import lombok.Setter;

import java.util.function.Supplier;

@Getter
public class Setting {
    private final String name;
    private String description;

    @Setter
    private Supplier<Boolean> visible;

    @Setter
    private boolean internal;
    private Supplier<Boolean> lockCondition;

    protected void lockWhen(Supplier<Boolean> condition) {
        lockCondition = condition;
    }

    public boolean isLocked() {
        return lockCondition != null && lockCondition.get();
    }

    public Setting(String name) {
        this.name = name;
    }

    public Setting(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public boolean isVisible() {
        return visible == null || visible.get();
    }
}
