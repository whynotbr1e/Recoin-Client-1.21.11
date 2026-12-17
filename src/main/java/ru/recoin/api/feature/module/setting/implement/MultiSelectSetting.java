package ru.recoin.api.feature.module.setting.implement;

import lombok.Getter;
import lombok.Setter;
import ru.recoin.api.feature.module.setting.Setting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

@Getter
@Setter
public class MultiSelectSetting extends Setting {
    private List<String> list, selected = new ArrayList<>();
    private List<String> lockedValues;

    public void lockWhen(Supplier<Boolean> condition, String... values) {
        lockedValues = List.of(values);
        if (!list.containsAll(lockedValues)) throw new IllegalArgumentException(getName());
        super.lockWhen(condition);
    }

    public List<String> getSelected() { return isLocked() ? new ArrayList<>(lockedValues) : selected; }
    public List<String> getConfiguredSelection() { return selected; }

    public MultiSelectSetting(String name, String description) {
        super(name, description);
    }

    public MultiSelectSetting value(String... settings) {
        list = Arrays.asList(settings);
        return this;
    }

    public MultiSelectSetting selected(String... settings) {
        selected.clear();
        selected.addAll(Arrays.asList(settings));
        return this;
    }

    public MultiSelectSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }

    public boolean isSelected(String name) {
        return (isLocked() ? lockedValues : selected).contains(name);
    }
}
