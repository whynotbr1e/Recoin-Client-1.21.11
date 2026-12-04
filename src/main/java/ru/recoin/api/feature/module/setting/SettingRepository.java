package ru.recoin.api.feature.module.setting;

import com.google.common.collect.Lists;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.common.trait.Setupable;

import java.util.Arrays;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SettingRepository implements Setupable {
    List<Setting> settings = Lists.newArrayList();

    @Override
    public final void setup(Setting... setting) {
        settings.addAll(Arrays.asList(setting));
    }

    public Setting get(String name) {
        for (int i = 0; i < settings.size(); i++) {
            Setting setting = settings.get(i);
            if (setting.getName().equalsIgnoreCase(name)) return setting;
        }
        return null;
    }

    public List<Setting> settings() {
        return settings;
    }
}
