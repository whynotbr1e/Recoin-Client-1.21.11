package ru.recoin.common.script;

import hex.script.api.Button;
import hex.script.api.CheckBox;
import hex.script.api.ColorPicker;
import hex.script.api.Combo;
import hex.script.api.Hotkey;
import hex.script.api.Input;
import hex.script.api.Selectable;
import hex.script.api.Slider;
import lombok.Getter;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ScriptModule extends Module {
    @Getter
    private final LoadedScript loaded;
    private final List<Runnable> syncs = new ArrayList<>();
    private boolean guard;

    ScriptModule(LoadedScript loaded, String name) {
        super(name, name, ModuleCategory.SCRIPTS);
        this.loaded = loaded;
        for (hex.script.api.Setting<?> setting : ScriptSettingsStore.settings(loaded.getScript())) {
            Setting mapped = map(setting);
            if (mapped == null) continue;
            mapped.setVisible(setting::visible);
            setup(mapped);
        }
    }

    @Override
    public void setState(boolean state) {
        super.setState(state);
        if (guard) return;
        guard = true;
        try {
            if (state) ScriptRuntime.INSTANCE.enable(loaded);
            else ScriptRuntime.INSTANCE.disable(loaded);
        } finally {
            guard = false;
        }
    }

    void mirror(boolean state) {
        if (guard || this.state == state) return;
        guard = true;
        try {
            setState(state);
        } finally {
            guard = false;
        }
    }

    void sync() {
        for (Runnable sync : syncs) {
            try {
                sync.run();
            } catch (Throwable ignored) {
            }
        }
    }

    private Setting map(hex.script.api.Setting<?> setting) {
        String description = setting.description() == null || setting.description().isEmpty() ? setting.name() : setting.description();
        if (setting instanceof CheckBox box) return checkBox(box, description);
        if (setting instanceof Slider slider) return slider(slider, description);
        if (setting instanceof Selectable selectable) return selectable(selectable, description);
        if (setting instanceof Combo combo) return combo(combo, description);
        if (setting instanceof ColorPicker picker) return color(picker, description);
        if (setting instanceof Hotkey hotkey) return hotkey(hotkey, description);
        if (setting instanceof Button button) return button(button, description);
        if (setting instanceof Input input) return input(input, description);
        return null;
    }

    private Setting checkBox(CheckBox box, String description) {
        BooleanSetting mapped = new BooleanSetting(box.name(), description).setValue(box.value());
        boolean[] last = {box.value()};
        syncs.add(() -> {
            if (mapped.isValue() != last[0]) {
                box.value(mapped.isValue());
                last[0] = mapped.isValue();
            } else if (box.value() != last[0]) {
                mapped.setValue(box.value());
                last[0] = box.value();
            }
        });
        return mapped;
    }

    private Setting slider(Slider slider, String description) {
        ValueSetting mapped = new ValueSetting(slider.name(), description).range(slider.min(), slider.max()).step(slider.step()).setValue(slider.value());
        float[] last = {mapped.getValue()};
        syncs.add(() -> {
            if (mapped.getValue() != last[0]) {
                slider.value(mapped.getValue());
                last[0] = mapped.getValue();
            } else if (slider.value() != last[0]) {
                mapped.setValue(slider.value());
                last[0] = mapped.getValue();
            }
        });
        return mapped;
    }

    private Setting selectable(Selectable selectable, String description) {
        List<String> options = selectable.options();
        if (options.isEmpty()) return null;
        SelectSetting mapped = new SelectSetting(selectable.name(), description).value(options.toArray(new String[0])).selected(selectable.value());
        String[] last = {selectable.value()};
        syncs.add(() -> {
            if (!Objects.equals(mapped.getSelected(), last[0])) {
                selectable.value(mapped.getSelected());
                last[0] = selectable.value();
            } else if (!Objects.equals(selectable.value(), last[0])) {
                mapped.setSelected(selectable.value());
                last[0] = selectable.value();
            }
        });
        return mapped;
    }

    private Setting combo(Combo combo, String description) {
        List<String> options = combo.options();
        MultiSelectSetting mapped = new MultiSelectSetting(combo.name(), description).value(options.toArray(new String[0]));
        mapped.selected(combo.value().toArray(new String[0]));
        for (String option : options) {
            boolean[] last = {combo.has(option)};
            syncs.add(() -> {
                boolean mine = mapped.isSelected(option);
                if (mine != last[0]) {
                    combo.set(option, mine);
                    last[0] = mine;
                } else if (combo.has(option) != last[0]) {
                    last[0] = combo.has(option);
                    if (last[0]) mapped.getSelected().add(option);
                    else mapped.getSelected().remove(option);
                }
            });
        }
        return mapped;
    }

    private Setting color(ColorPicker picker, String description) {
        ColorSetting mapped = new ColorSetting(picker.name(), description).value(picker.value());
        int[] last = {mapped.getColor()};
        syncs.add(() -> {
            if (mapped.getColor() != last[0]) {
                picker.value(mapped.getColor());
                last[0] = mapped.getColor();
            } else if (picker.value() != last[0]) {
                mapped.setColor(picker.value());
                last[0] = mapped.getColor();
            }
        });
        return mapped;
    }

    private Setting hotkey(Hotkey hotkey, String description) {
        BindSetting mapped = new BindSetting(hotkey.name(), description).setKey(hotkey.key());
        int[] last = {hotkey.key()};
        syncs.add(() -> {
            if (mapped.getKey() != last[0]) {
                hotkey.key(mapped.getKey());
                last[0] = mapped.getKey();
            } else if (hotkey.key() != last[0]) {
                mapped.setKey(hotkey.key());
                last[0] = hotkey.key();
            }
        });
        return mapped;
    }

    private Setting button(Button button, String description) {
        return new ButtonSetting(button.name(), description).setButtonName(button.name()).setRunnable(button::press);
    }

    private Setting input(Input input, String description) {
        TextSetting mapped = new TextSetting(input.name(), description).setText(input.value()).setMin(0).setMax(256);
        String[] last = {input.value()};
        syncs.add(() -> {
            String text = mapped.getText() == null ? "" : mapped.getText();
            if (!text.equals(last[0])) {
                input.value(text);
                last[0] = text;
            } else if (!Objects.equals(input.value(), last[0])) {
                mapped.setText(input.value());
                last[0] = input.value();
            }
        });
        return mapped;
    }
}
