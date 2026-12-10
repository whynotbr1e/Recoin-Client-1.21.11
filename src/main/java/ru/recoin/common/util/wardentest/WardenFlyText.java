package ru.recoin.common.util.wardentest;

import ru.recoin.implement.features.modules.render.Hud;

/**
 * Bilingual RU/EN text helper for WardenFly status, errors, and HUD labels.
 */
public final class WardenFlyText {
    private WardenFlyText() {
    }

    public static boolean isRussian() {
        try {
            Hud hud = Hud.getInstance();
            return hud == null || hud.isRussianLanguage();
        } catch (RuntimeException ignored) {
            return true;
        }
    }

    public static String tr(String ru, String en) {
        return isRussian() ? ru : en;
    }

    private static final java.util.Map<String, String> STATUS_TRANSLATIONS = java.util.Map.ofEntries(
        java.util.Map.entry("Сервер не ответил на запрос точек warden*", "Server did not respond to warden* points request"),
        java.util.Map.entry("Включаю полёт", "Enabling flight"),
        java.util.Map.entry("Сервер не подтвердил полёт после снабжения", "Server did not confirm flight after resupply"),
        java.util.Map.entry("В инвентаре нет модификатора полёта", "No flight modifier in inventory"),
        java.util.Map.entry("Перехожу к снабжению", "Moving to resupply"),
        java.util.Map.entry("Складываю добычу в сундук", "Depositing loot into chest"),
        java.util.Map.entry("Сундук для добычи заполнен; предметы оставлены в инвентаре", "Loot chest is full; items left in inventory"),
        java.util.Map.entry("Складываю элитры и модификаторы в снабжение", "Storing elytra and modifiers in supply"),
        java.util.Map.entry("Сундук снабжения заполнен; лишние элитры и модификаторы оставлены в инвентаре", "Supply chest is full; extra elytra and modifiers left in inventory"),
        java.util.Map.entry("В сундуке снабжения нет модификатора полёта", "No flight modifier in supply chest"),
        java.util.Map.entry("В сундуке снабжения нет исправных элитр", "No usable elytra in supply chest"),
        java.util.Map.entry("Надеваю элитры", "Equipping elytra"),
        java.util.Map.entry("В инвентаре нет исправных элитр для экипировки", "No usable elytra in inventory to equip"),
        java.util.Map.entry("элитры не появились в слоте нагрудника", "elytra did not appear in chestplate slot"),
        java.util.Map.entry("Сервер закрыл сундук до завершения переноса предметов", "Server closed the chest before item transfer finished"),
        java.util.Map.entry("Сервер не подтвердил перенос предметов из сундука", "Server did not confirm item transfer from chest"),
        java.util.Map.entry("Сервер не прислал содержимое сундука", "Server did not send chest contents"),
        java.util.Map.entry("Сервер не подтвердил перенос предмета", "Server did not confirm item transfer"),
        java.util.Map.entry("Сундук был закрыт до завершения переноса", "Chest was closed before transfer finished"),
        java.util.Map.entry("Телепорт на точку дома", "Teleporting to home point"),
        java.util.Map.entry("Выключен", "Disabled"),
        java.util.Map.entry("Восстановление после смерти", "Recovering after death"),
        java.util.Map.entry("Надеваю элитры после сундука", "Equipping elytra after chest"),
        java.util.Map.entry("KTLeave завершён", "KTLeave finished"),
        java.util.Map.entry("KTLeave: выход из боя", "KTLeave: leaving combat"),
        java.util.Map.entry("Инвентарь заполнен, возврат на склад", "Inventory full, returning to storage"),
        java.util.Map.entry("Лут получен, возврат на точку", "Loot collected, returning to home"),
        java.util.Map.entry("Восстановление полёта через точку дома", "Restoring flight via home point"),
        java.util.Map.entry("Сундук пропущен, продолжаю обход", "Chest skipped, continuing patrol"),
        java.util.Map.entry("Выход через /hub", "Leaving via /hub"),
        java.util.Map.entry("Включаю /fly", "Enabling /fly"),
        java.util.Map.entry("Возврат за снабжением", "Returning for resupply"),
        java.util.Map.entry("Вне региона Warden, телепорт на точку дома", "Outside Warden region, teleporting to home"),
        java.util.Map.entry("Подбираю ресурсы на точке дома", "Picking up items at home point"),
        java.util.Map.entry("Ресурсы подобраны, телепорт на склад", "Items picked up, teleporting to storage"),
        java.util.Map.entry("На анархии осталось времени до перезапуска", "Anarchy restart is imminent"),
        java.util.Map.entry("Надеваю элитры после осмотра сундука", "Equipping elytra after inspecting chest"),
        java.util.Map.entry("Круг завершён, обновляю таймеры", "Loop complete, refreshing timers"),
        java.util.Map.entry("Подойди к региону Warden", "Move closer to the Warden region"),
        java.util.Map.entry("Нет пути к сундуку, пропускаю", "No path to chest, skipping"),
        java.util.Map.entry("Лечу над сундуком", "Flying over chest"),
        java.util.Map.entry("Спуск к сундуку", "Descending to chest"),
        java.util.Map.entry("Открытие сундука", "Opening chest"),
        java.util.Map.entry("Жду снятия элитр на сервере", "Waiting for server to unequip elytra"),
        java.util.Map.entry("Сундука нет на месте, пропускаю", "Chest missing, skipping"),
        java.util.Map.entry("Оставляю ресурсы на точке и выхожу через /hub", "Dropping items at home and leaving via /hub"),
        java.util.Map.entry("Возврат с добычей на точку", "Returning to home with loot"),
        java.util.Map.entry("Уже в регионе Warden, /home не нужен", "Already in Warden region, /home skipped"),
        java.util.Map.entry("Возврат на точку подтверждён", "Return to home confirmed"),
        java.util.Map.entry("Прибыл на клан хом склада", "Arrived at storage clan home"),
        java.util.Map.entry("Добыча сложена, возврат на варден", "Loot stored, returning to Warden"),
        java.util.Map.entry("Жду инвентарь, чтобы снять элитры", "Waiting for inventory to remove elytra"),
        java.util.Map.entry("Нет свободного слота, чтобы снять элитры перед лутанием", "No free slot to remove elytra before looting"),
        java.util.Map.entry("Загрузка мира", "Loading world")
    );

    public static String status(String ru) {
        return isRussian() ? ru : STATUS_TRANSLATIONS.getOrDefault(ru, ru);
    }
}
