package ru.recoin.common.trait;

import ru.recoin.api.feature.module.setting.Setting;

public interface Setupable {
    void setup(Setting... settings);
}