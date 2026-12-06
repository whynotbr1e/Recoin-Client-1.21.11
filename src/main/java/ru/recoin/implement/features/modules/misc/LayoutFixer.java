package ru.recoin.implement.features.modules.misc;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.chat.ChatCommandEvent;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class LayoutFixer extends Module {
    private static final String RUSSIAN_KEYS = "йцукенгшщзхъфывапролджэячсмитьбю";
    private static final String ENGLISH_KEYS = "qwertyuiop[]asdfghjkl;'zxcvbnm,.";
    private static final Pattern ANARCHY = Pattern.compile("an[0-9]+");
    private static final Set<String> COMMANDS = Set.of(
            "ah", "ah search", "ah sell", "ah resell", "clan", "clan help", "clan top", "clan leave",
            "clan coords", "clan create", "clan withdraw", "clan menu", "clan invest", "clan storage",
            "cs", "spawn", "hub", "rtp", "tpa", "back", "top", "m", "msg", "tell", "w", "r", "pay",
            "shop", "buyer", "salary", "free", "dmarket", "kit", "vk", "tg", "design", "event",
            "event delay", "afk", "piona", "aqua", "fonix", "focus1", "honey", "melix", "hardy",
            "warp", "god", "fly", "speed", "flyspeed"
    );

    public LayoutFixer() {
        super("LayoutFixer", "Layout Fixer", ModuleCategory.MISC);
    }

    @EventHandler(Priority.HIGHEST)
    public void onChatCommand(ChatCommandEvent event) {
        event.setCommand(fixLayout(event.getCommand()));
    }

    private static String fixLayout(String command) {
        int end = 0;
        String prefix = "";
        String corrected = command;
        boolean changedLayout = false;
        for (int word = 0; word < 2; word++) {
            int start = end;
            while (start < command.length() && command.charAt(start) == ' ') start++;
            if (start == command.length()) break;

            end = command.indexOf(' ', start);
            if (end < 0) end = command.length();
            String originalWord = command.substring(start, end).toLowerCase(Locale.ROOT);
            String fixedWord = toEnglishKeys(originalWord);
            changedLayout |= !fixedWord.equals(originalWord);
            prefix = word == 0 ? fixedWord : prefix + " " + fixedWord;

            if (changedLayout && (COMMANDS.contains(prefix) || (word == 0 && ANARCHY.matcher(prefix).matches()))) {
                corrected = prefix + command.substring(end);
            }
        }
        return corrected;
    }

    private static String toEnglishKeys(String word) {
        StringBuilder result = new StringBuilder(word.length());
        for (int i = 0; i < word.length(); i++) {
            char key = word.charAt(i);
            int index = RUSSIAN_KEYS.indexOf(key);
            result.append(index >= 0 ? ENGLISH_KEYS.charAt(index) : key);
        }
        return result.toString();
    }
}
