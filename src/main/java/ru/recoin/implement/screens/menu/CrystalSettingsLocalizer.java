package ru.recoin.implement.screens.menu;

public final class CrystalSettingsLocalizer {
    private CrystalSettingsLocalizer() {
    }

    public static String settingName(String name) {
        return switch (name) {
            case "Page" -> "Раздел";
            case "Await" -> "Ожидать кристалл";
            case "Timing" -> "Тайминг";
            case "Sequential" -> "Очередность";
            case "Rotate" -> "Поворот";
            case "Radius" -> "Радиус";
            case "Target Range" -> "Радиус цели";
            case "Target Priority" -> "Приоритет цели";
            case "Target Logic" -> "Приоритет цели";
            case "Prediction Ticks" -> "Прогноз движения, тики";
            case "Use Anchors" -> "Использовать якоря";
            case "Action Delay" -> "Задержка действий";
            case "Candidates" -> "Позиций на действие";
            case "Self Damage Weight" -> "Приоритет защиты себя";
            case "Disable On Kill" -> "Выкл. после убийства";
            case "Place Range" -> "Радиус установки";
            case "Place Wall Range" -> "Установка через стены";
            case "Place Delay" -> "Задержка установки";
            case "Low Place Delay" -> "КД установки при добивании";
            case "Auto Obsidian" -> "Автообсидиан";
            case "Interact" -> "Взаимодействие";
            case "Strict Center" -> "Центр грани";
            case "1.12" -> "Правила 1.12";
            case "Break Range" -> "Радиус взрыва";
            case "Break Wall Range" -> "Взрыв через стены";
            case "Break Delay" -> "Задержка взрыва";
            case "Low Break Delay" -> "КД взрыва при добивании";
            case "Inhibit" -> "Не бить повторно";
            case "Crystal Age" -> "Возраст кристалла";
            case "Min Damage" -> "Мин. урон цели";
            case "Minimum Target Damage" -> "Мин. урон цели";
            case "Max Self Damage" -> "Макс. урон себе";
            case "Self Damage Limit" -> "Макс. урон себе";
            case "Face Place HP" -> "Здоровье для добивания";
            case "Armor Breaker" -> "Слабая броня";
            case "Armor %" -> "Прочность брони, %";
            case "Protect Friends" -> "Защита друзей";
            case "Efficiency" -> "Выгодный урон";
            case "Efficiency Factor" -> "Соотношение урона";
            case "Override Self Damage" -> "Превысить лимит себе";
            case "Sacrifice Totem" -> "Потратить тотем";
            case "Face Place Key" -> "Клавиша добивания";
            case "Ignore Terrain" -> "Игнорировать блоки";
            case "Mining" -> "Добыча блоков";
            case "Eating" -> "Еда";
            case "Pause HP" -> "Пауза при здоровье";
            case "Inventory" -> "Инвентарь";
            case "Middle Click" -> "Средняя кнопка мыши";
            case "Aura" -> "Аура";
            case "Switch" -> "Переключение";
            case "Auto Gapple" -> "Пауза при яблоке";
            case "Anti Weakness" -> "Против слабости";
            case "Render Position" -> "Показать позицию";
            case "Target ESP" -> "Подсветка цели";
            case "Render Color" -> "Цвет подсветки";
            default -> null;
        };
    }

    public static String optionName(String settingName, String value) {
        if (settingName == null || value == null) return null;
        return switch (settingName) {
            case "Page" -> switch (value) {
                case "Main" -> "Основное";
                case "Place" -> "Установка";
                case "Break" -> "Взрыв";
                case "Damages" -> "Урон";
                case "Pause" -> "Пауза";
                case "Switch" -> "Переключение";
                case "Render" -> "Отображение";
                default -> null;
            };
            case "Timing" -> switch (value) {
                case "Normal" -> "Обычный";
                case "Sequential" -> "Последовательный";
                default -> null;
            };
            case "Sequential" -> switch (value) {
                case "Off" -> "Выкл.";
                case "Strict" -> "Строгий";
                case "Strong" -> "Усиленный";
                default -> null;
            };
            case "Rotate" -> switch (value) {
                case "Silent" -> "Скрытый";
                case "Off" -> "Выкл.";
                default -> null;
            };
            case "Target Priority", "Target Logic" -> switch (value) {
                case "Distance" -> "Дистанция";
                case "Health" -> "Здоровье";
                default -> null;
            };
            case "Interact" -> switch (value) {
                case "Default" -> "Обычный";
                case "Strict" -> "Строгий";
                default -> null;
            };
            case "Switch" -> switch (value) {
                case "None" -> "Нет";
                case "Normal" -> "Обычный";
                case "Silent" -> "Скрытый";
                case "Inventory" -> "Инвентарь";
                case "ScreenWalk" -> "При открытом меню";
                default -> null;
            };
            case "Anti Weakness" -> switch (value) {
                case "None" -> "Нет";
                case "Silent" -> "Скрытый";
                case "Inventory" -> "Инвентарь";
                default -> null;
            };
            default -> null;
        };
    }

    public static String description(String description) {
        return switch (description) {
            case "Settings page" -> "Раздел настроек";
            case "Wait for the placed crystal to spawn" -> "Ждать появления установленного кристалла";
            case "When to execute actions" -> "Когда выполнять действия";
            case "Placement and attack order" -> "Порядок установки и взрыва";
            case "Rotate toward crystals" -> "Поворачиваться к кристаллам";
            case "Target search range" -> "Радиус поиска цели";
            case "Target sorting" -> "Как выбирать цель";
            case "Movement prediction horizon" -> "На сколько тиков вперёд учитывать движение и падение";
            case "Compare anchor and crystal explosions" -> "Выбирать между якорями и кристаллами по выгоде взрыва";
            case "Minimum ticks between actions" -> "Минимальная пауза между действиями; 0 — каждый тик";
            case "Positions checked per action type" -> "Лимит подробных расчётов для каждого типа действия";
            case "Penalty for damage to you in position scoring" -> "Чем выше значение, тем сильнее предпочтение позиций с меньшим уроном себе";
            case "Turn off after a target you attacked dies" -> "Выключать модуль после смерти атакованной цели";
            case "Crystal placement range" -> "Максимальная дальность установки кристалла";
            case "Placement range through walls" -> "Дальность установки через стены";
            case "Ticks between placements" -> "Тиков между установками";
            case "Ticks between face-place actions" -> "Тиков между установками при добивании";
            case "Place obsidian when no suitable crystal base exists" -> "Ставить обсидиан для кристалла автоматически";
            case "Block interaction mode" -> "Способ взаимодействия с блоком";
            case "Aim at the center of the block face" -> "Наводиться в центр грани блока";
            case "Require 2 air blocks above base" -> "Требовать два пустых блока над основанием";
            case "Crystal attack range" -> "Максимальная дальность удара по кристаллу";
            case "Crystal attack range through walls" -> "Дальность удара по кристаллу через стены";
            case "Ticks between attacks" -> "Тиков между взрывами";
            case "Ticks between face-place attacks" -> "Тиков между взрывами при добивании";
            case "Skip already attacked crystals" -> "Не бить недавно атакованные кристаллы повторно";
            case "Minimum crystal age before attacking" -> "Минимальный возраст кристалла перед ударом";
            case "Minimum target damage" -> "Минимальный урон цели";
            case "Maximum self damage" -> "Максимальный допустимый урон себе";
            case "Lower threshold below this HP" -> "Снижать порог урона при низком здоровье цели";
            case "Lower threshold on low armor" -> "Снижать порог урона при слабой броне цели";
            case "Armor durability threshold" -> "Порог прочности брони";
            case "Check friend damage" -> "Учитывать урон друзьям";
            case "Require a target-to-self damage ratio" -> "Требовать выгодное соотношение урона";
            case "Minimum target-to-self damage ratio" -> "Минимальное соотношение урона цели и себе";
            case "Allow safe lethal or totem-pop trades" -> "Разрешить превысить лимит урона себе ради убийства";
            case "Allow a totem pop to secure a kill" -> "Разрешить потерю тотема ради убийства";
            case "Hold to ignore minimum damage" -> "Удерживать для игнорирования минимума урона";
            case "Calculate damage as if blocks do not absorb the explosion" -> "Считать урон без защиты блоков";
            case "Pause while mining" -> "Останавливать работу при добыче блоков";
            case "Pause while eating" -> "Останавливать работу во время еды";
            case "Pause below this HP" -> "Останавливать работу при здоровье ниже порога";
            case "Pause while a screen is open" -> "Останавливать работу при открытом меню";
            case "Pause while the pick block key is held" -> "Останавливать работу при нажатой средней кнопке мыши";
            case "Pause while Aura has a target" -> "Останавливать работу, когда Аура атакует цель";
            case "Crystal switching mode" -> "Как брать обсидиан и кристаллы из инвентаря";
            case "Pause while using a golden apple" -> "Останавливать работу при использовании золотого яблока";
            case "Temporarily switch to a weapon before attacking" -> "Брать оружие перед ударом при эффекте слабости";
            case "Show the planned crystal placement" -> "Показывать место установки";
            case "Highlight the selected target" -> "Подсвечивать выбранную цель";
            case "Placement and target highlight color" -> "Цвет места установки и подсветки цели";
            default -> null;
        };
    }
}
