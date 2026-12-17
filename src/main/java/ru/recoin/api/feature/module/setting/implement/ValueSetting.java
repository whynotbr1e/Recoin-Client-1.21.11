package ru.recoin.api.feature.module.setting.implement;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import ru.recoin.api.feature.module.setting.Setting;

import java.util.function.Supplier;

@Getter
@Setter
@Accessors(chain = true)
public class ValueSetting extends Setting {
    private float value, min, max, step;
    private float lockedValue;

    public void lockWhen(Supplier<Boolean> condition, float value) {
        lockedValue = normalizeValue(value);
        super.lockWhen(condition);
    }

    public float getValue() { return isLocked() ? lockedValue : value; }
    public float getConfiguredValue() { return value; }
    private float defaultValue;
    private boolean integer;
    private boolean defaultValueInitialized;

    public ValueSetting(String name, String description) {
        super(name, description);
    }

    public ValueSetting range(float min, float max) {
        this.min = min;
        this.max = max;
        this.value = normalizeValue(value);
        return this;
    }

    public ValueSetting range(int min, int max) {
        this.min = min;
        this.max = max;
        this.integer = true;
        this.value = normalizeValue(value);
        return this;
    }

    public int getInt() {
        return (int) getValue();
    }

    public ValueSetting setValue(float value) {
        this.value = normalizeValue(value);
        if (!defaultValueInitialized) {
            this.defaultValue = this.value;
            this.defaultValueInitialized = true;
        }
        return this;
    }

    public ValueSetting step(float step) {
        this.step = step;
        this.value = normalizeValue(value);
        this.defaultValue = normalizeValue(defaultValue);
        return this;
    }

    public ValueSetting visible(Supplier<Boolean> visible) {
        setVisible(visible);
        return this;
    }

    private float normalizeValue(float value) {
        float normalized = value;
        if (max > min) {
            normalized = Math.max(min, Math.min(max, normalized));
        }
        if (integer) {
            normalized = (int) normalized;
        } else if (step > 0.0F) {
            normalized = min + Math.round((normalized - min) / step) * step;
            if (max > min) {
                normalized = Math.max(min, Math.min(max, normalized));
            }
        }
        return normalized;
    }
}
