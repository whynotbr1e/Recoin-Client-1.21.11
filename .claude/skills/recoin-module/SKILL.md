---
name: recoin-module
description: How to create, change or debug Recoin DLC modules, their settings, registration and config persistence, plus chat commands. Use whenever a task touches ru.recoin.implement.features.modules, ModuleRepository, a Setting class, ModuleFile configs, or implement/features/commands.
---

# Модули Recoin DLC

Клиентский Fabric-мод (MC 1.21.11, Yarn mappings, Java 21, Lombok). Весь живой код лежит в `src/main/java/ru/recoin`. Перед новой фичей поищи уже существующий модуль с похожим поведением в `implement/features/modules/<category>/`.

## Базовый класс

`ru.recoin.api.feature.module.Module` (extends `SettingRepository`, implements `QuickImports`):

- Конструкторы: `super(name, category)` или `super(name, visibleName, category)`.
- Хуки жизненного цикла: **`activate()` / `deactivate()`**. Методов `onEnable`/`onDisable` нет. Хуки вызываются только когда `mc.player` и `mc.world` не null.
- При включении модуль регистрируется в `EventManager`, при выключении снимается с регистрации. Поэтому обработчики событий работают только у включённого модуля.
- `mc` (MinecraftClient), `rectangle`, `blur`, `gson` и т. д. приходят из `ru.recoin.common.QuickImports`.
- Категории (`ModuleCategory`): `COMBAT, MOVEMENT, RENDER, PLAYER, MISC`. Пакет `modules/particles` использует `RENDER`, отдельной категории PARTICLES нет.

## Шаблон

```java
package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Example extends Module {
    public static Example getInstance() {
        return Instance.get(Example.class);
    }

    SelectSetting mode = new SelectSetting("Mode", "Режим").value("A", "B").selected("A");
    BooleanSetting onlyGround = new BooleanSetting("Only Ground", "Только на земле").setValue(true);
    ValueSetting power = new ValueSetting("Power", "Сила").setValue(1.0F).range(0.1F, 3.0F).step(0.1F)
            .visible(() -> mode.isSelected("B"));

    public Example() {
        super("Example", "Example", ModuleCategory.MOVEMENT);
        setup(mode, onlyGround, power);
    }

    @Override
    public void deactivate() {
        // сбрасывай здесь всё, что модуль менял: клавиши, таймеры, кэши
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (onlyGround.isValue() && !mc.player.isOnGround()) return;
    }
}
```

## Обязательные шаги

1. **Настройки**: объяви поля и передай их все в `setup(...)` в конструкторе. Настройка, которую не передали в `setup`, не появится ни в GUI, ни в конфиге.
2. **Регистрация**: добавь `new Example()` в `register(...)` внутри `ModuleRepository.setup()` (`api/feature/module/ModuleRepository.java`). Зависимые модули создаются как локальная переменная и передаются в конструктор (пример: `AutoInventory` → `InventoryManager`).
3. **Доступ из других мест**: используй `Example.getInstance()` (через `Instance.get`) или `Main.getInstance().getModuleProvider()`.

## Настройки (`api/feature/module/setting/implement`)

| Класс | Сборка | Чтение |
|---|---|---|
| `BooleanSetting` | `.setValue(bool)` | `isValue()` |
| `ValueSetting` | `.setValue(f).range(min,max).step(s)` | `getValue()`, `getInt()` |
| `SelectSetting` | `.value(...).selected("X")` | `isSelected("X")`, `getSelected()` |
| `MultiSelectSetting` | `.value(...).selected(...)` | `isSelected("X")` |
| `ColorSetting` | `.value(argb).presets(...)` | `getColor()`, `getColorWithAlpha()` |
| `MultiColorSetting`, `BindSetting`, `TextSetting`, `ButtonSetting`, `GroupSetting` | см. исходник | |

У каждой настройки есть `.visible(Supplier<Boolean>)` для условного показа.

## Конфиг: что нельзя ломать

`api/file/impl/ModuleFile.java` сохраняет модуль под ключом `module.getName().toLowerCase()`, а каждую настройку под ключом `setting.getName()`. Если переименовать модуль или настройку, у пользователей тихо пропадут сохранённые значения. Не переименовывай без явной просьбы, а если всё-таки надо, добавь миграцию.

## Команды

Команды наследуют `ru.recoin.api.feature.command.Command` с `super("name")` и `execute(String label, IArgConsumer args)`. Регистрация идёт в списке `implement/features/commands/defaults/DefaultCommands.java`. Аргументы читай через `args.requireExactly(n)`, `args.getString()`. Вывод в чат делай через `logDirect(text, Formatting.X)`. Пример: `VClipCommand`.

## Подводные камни

- `EventManager.register` смотрит только на `getDeclaredMethods()`. Обработчики `@EventHandler`, объявленные в суперклассе, **не регистрируются**: пиши их в самом классе модуля.
- `@Native` (`com.adl.nativeprotect`) на `ModuleRepository` и в `Main` нужен для защиты. Не снимай его и не переноси логику из таких методов.
- Сообщения пользователю в коде на русском. Файлы в UTF-8, кириллицу не «чинить».
