package celestial.core;

import celestial.CelestialClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.LiteralText;
import org.lwjgl.glfw.GLFW;

public final class CommandManager {
    private static final String PREFIX = "§7(§dCelestial§7) §8» §f";

    public boolean handleChat(String message) {
        if (message == null || !message.startsWith(".")) return false;
        String raw = message.substring(1).trim();
        if (raw.isEmpty()) return false;
        String[] args = raw.split("\\s+");
        String cmd = args[0].toLowerCase();

        switch (cmd) {
            case "help":
                reply("Команды: §d.friend §7(add/del/list)§f, §d.staff §7(add/del/list)§f, §d.cfg §7(save/load/del/list)§f, §d.bind §7<модуль> <клавиша>§f, §d.toggle §7<модуль>§f, §d.theme §7<имя>");
                return true;
            case "friend":
            case "f":
                handleFriend(args);
                return true;
            case "staff":
                handleStaff(args);
                return true;
            case "cfg":
            case "config":
                handleConfig(args);
                return true;
            case "toggle":
            case "t":
                if (args.length < 2) { reply("Использование: .toggle <модуль>"); return true; }
                Module tm = findModule(joinFrom(args, 1));
                if (tm == null) reply("Модуль не найден.");
                else { tm.toggle(); reply(tm.name + ": " + (tm.isEnabled() ? "§aON" : "§cOFF")); }
                return true;
            case "bind":
                if (args.length < 3) { reply("Использование: .bind <модуль> <клавиша|none>"); return true; }
                String keyStr = args[args.length - 1].toUpperCase();
                StringBuilder modName = new StringBuilder();
                for (int i = 1; i < args.length - 1; i++) {
                    if (i > 1) modName.append(' ');
                    modName.append(args[i]);
                }
                Module bm = findModule(modName.toString());
                if (bm == null) { reply("Модуль не найден."); return true; }
                int code = parseKey(keyStr);
                bm.setKey(code);
                reply("Бинд для §d" + bm.name + "§f установлен: §e" + Setting.keyLabel(code));
                return true;
            case "theme":
                if (args.length < 2) { reply("Текущая тема: §d" + CelestialClient.INSTANCE.themeManager.getCurrent().name); return true; }
                String tName = joinFrom(args, 1);
                CelestialClient.INSTANCE.themeManager.setByName(tName);
                reply("Тема: §d" + CelestialClient.INSTANCE.themeManager.getCurrent().name);
                return true;
            default:
                reply("Неизвестная команда. Введите §d.help");
                return true;
        }
    }

    private void handleFriend(String[] args) {
        if (args.length < 2) { reply("Использование: .friend <add|del|list> [ник]"); return; }
        switch (args[1].toLowerCase()) {
            case "add":
                if (args.length < 3) { reply("Укажите ник."); return; }
                CelestialClient.INSTANCE.friendManager.add(args[2]);
                reply("Друг §a" + args[2] + "§f добавлен.");
                break;
            case "del":
            case "remove":
                if (args.length < 3) { reply("Укажите ник."); return; }
                CelestialClient.INSTANCE.friendManager.remove(args[2]);
                reply("Друг §c" + args[2] + "§f удалён.");
                break;
            case "list":
                reply("Друзья: §d" + String.join(", ", CelestialClient.INSTANCE.friendManager.getAll()));
                break;
        }
    }

    private void handleStaff(String[] args) {
        if (args.length < 2) { reply("Использование: .staff <add|del|list> [ник]"); return; }
        switch (args[1].toLowerCase()) {
            case "add":
                if (args.length < 3) { reply("Укажите ник."); return; }
                CelestialClient.INSTANCE.staffManager.add(args[2]);
                reply("Персонал §e" + args[2] + "§f добавлен.");
                break;
            case "del":
            case "remove":
                if (args.length < 3) { reply("Укажите ник."); return; }
                CelestialClient.INSTANCE.staffManager.remove(args[2]);
                reply("Персонал §c" + args[2] + "§f удалён.");
                break;
            case "list":
                reply("Персонал: §e" + String.join(", ", CelestialClient.INSTANCE.staffManager.getAll()));
                break;
        }
    }

    private void handleConfig(String[] args) {
        if (args.length < 2) { reply("Использование: .cfg <save|load|del|list> [имя]"); return; }
        switch (args[1].toLowerCase()) {
            case "save":
                CelestialClient.INSTANCE.configManager.save(args.length >= 3 ? args[2] : "default");
                reply("Конфиг сохранён.");
                break;
            case "load":
                boolean ok = CelestialClient.INSTANCE.configManager.load(args.length >= 3 ? args[2] : "default");
                reply(ok ? "Конфиг загружен." : "Конфиг не найден.");
                break;
            case "del":
                CelestialClient.INSTANCE.configManager.delete(args.length >= 3 ? args[2] : "default");
                reply("Конфиг удалён.");
                break;
            case "list":
                reply("Конфиги: §d" + String.join(", ", CelestialClient.INSTANCE.configManager.listConfigs()));
                break;
        }
    }

    private static Module findModule(String q) {
        String clean = q.replace(" ", "").toLowerCase();
        for (Module m : CelestialClient.INSTANCE.moduleManager.getAll()) {
            if (m.name.equalsIgnoreCase(q) || m.name.replace(" ", "").equalsIgnoreCase(clean)) {
                return m;
            }
        }
        return null;
    }

    private static int parseKey(String s) {
        if (s.equals("NONE") || s.equals("OFF")) return GLFW.GLFW_KEY_UNKNOWN;
        if (s.length() == 1) {
            char c = s.charAt(0);
            if (c >= 'A' && c <= 'Z') return GLFW.GLFW_KEY_A + (c - 'A');
            if (c >= '0' && c <= '9') return GLFW.GLFW_KEY_0 + (c - '0');
        }
        if (s.equals("RSHIFT")) return GLFW.GLFW_KEY_RIGHT_SHIFT;
        if (s.equals("LSHIFT")) return GLFW.GLFW_KEY_LEFT_SHIFT;
        if (s.equals("SPACE")) return GLFW.GLFW_KEY_SPACE;
        if (s.equals("TAB")) return GLFW.GLFW_KEY_TAB;
        return GLFW.GLFW_KEY_UNKNOWN;
    }

    private static String joinFrom(String[] arr, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < arr.length; i++) {
            if (i > start) sb.append(' ');
            sb.append(arr[i]);
        }
        return sb.toString();
    }

    public static void reply(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            mc.player.sendMessage(new LiteralText(PREFIX + text), false);
        }
    }
}
