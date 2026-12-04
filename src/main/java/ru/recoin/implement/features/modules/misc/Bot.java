package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.common.util.other.Instance;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class Bot extends Module {
    static Bot instance;

    final ButtonSetting openMenu = new ButtonSetting(
        "Меню ботов",
        "Список ботов, чат, инвентари и настройки входа."
    ).setButtonName("Открыть меню").setRunnable(() -> {
        if (mc != null && mc.currentScreen != null) {
        }
    });

    public Bot() {
        super("Bot", "Фоновые боты по нику: чат, инвентарь, команды без второго Майна.", ModuleCategory.MISC);
        setup(openMenu);
        instance = this;
    }

    public static Bot getInstance() {
        return Instance.get(Bot.class);
    }

    @Override
    public void activate() {
        super.activate();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        if (mc != null) {
            mc.execute(() -> {
            });
        }
    }
}