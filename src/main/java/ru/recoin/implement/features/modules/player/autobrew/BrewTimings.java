package ru.recoin.implement.features.modules.player.autobrew;

import ru.recoin.api.feature.module.setting.implement.GroupSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;

final class BrewTimings {
    final ValueSetting click = milliseconds("Клик", "Интервал кликов в контейнерах", 150, 50, 2000);
    final ValueSetting transfer = milliseconds("Перенос", "Интервал переноса предметов через курсор", 125, 50, 2000);
    final ValueSetting screen = milliseconds("Открытие окна", "Пауза для загрузки слотов и свойств окна", 250, 100, 5000);
    final ValueSetting inventory = milliseconds("Закрытие инвентаря", "Пауза после последнего клика в инвентаре", 300, 100, 5000);
    final ValueSetting interact = milliseconds("Блоки и предметы", "Интервал взаимодействия с блоками и использования предметов", 450, 100, 5000);
    final ValueSetting auction = milliseconds("Аукцион", "Пауза между поиском, страницами и кликами на аукционе", 900, 250, 10000);
    final ValueSetting timeout = milliseconds("Ответ сервера", "Сколько ждать открытия окна или подтверждения операции", 8000, 2000, 30000);
    final ValueSetting retry = milliseconds("Повтор", "Пауза перед повтором после отказа или отсутствия лотов", 15000, 1000, 120000);

    final GroupSetting settings = new GroupSetting("Задержки", "Настраиваемые задержки AutoBrew в миллисекундах", false)
            .settings(click, transfer, screen, inventory, interact, auction, timeout, retry);

    private static ValueSetting milliseconds(String name, String description, int value, int min, int max) {
        return new ValueSetting(name, description).range(min, max).setValue(value);
    }

    long responseTimeout() {
        return Math.max(timeout.getInt(), Math.max(screen.getInt(), auction.getInt()) * 2L);
    }
}
