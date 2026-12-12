package ru.recoin.common.site;

import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class IrcTags {
    public record Tag(String id, String label, int color) {}
    public record Message(Tag tag, String text) {}

    private static final Set<String> OWNERS = Set.of("parad1zerr", "famelov");
    public static final Tag NONE = new Tag("none", "Без тега", 0xA7A7B4);
    public static final Tag OWNER = new Tag("owner", "OWNER", 0xFFAA3E);
    private static final Tag YOUTUBE = new Tag("youtube", "YOUTUBE", 0xFF3B55);
    public static final List<Tag> ALL = List.of(
            OWNER,
            new Tag("air", "Воздухан", 0x69D5FF),
            new Tag("king", "Король сучек", 0xFF79C6),
            new Tag("kneel", "На колени", 0xFF636F),
            new Tag("codec", "Кодек", 0xB794FF),
            new Tag("recoin", "Рекоин бустит", 0x72F0A5),
            new Tag("ymb", "YMB", 0xFFD66D),
            new Tag("666", "666", 0xEF4545),
            new Tag("overlord", "Повелитель", 0xEA8CFF),
            YOUTUBE,
            new Tag("vibecoder", "Вайбкодер", 0x64EAD0),
            new Tag("pepsi", "Пепсикольный", 0x5D8FFF),
            new Tag("loh", "лох обоссаный", 0xD9AE54),
            new Tag("spooky-fame", "фейм спуктайм", 0xB765EF),
            new Tag("rake", "РЕЙК ТОЛСТЫЙ РЕЙК", 0xFF8A64),
            new Tag("potbelly", "ПУЗАТЫЙ", 0xBCE889),
            new Tag("hata", "ПУЗАТА ХАТА", 0xD4BEFF),
            new Tag("unbeatable", "НЭПЕРЕМОЖНЫЙ", 0x72ABFF),
            new Tag("liar", "ПИЗДАБОЛ", 0xFFB3CA),
            new Tag("tomorrow", "СЕГОДНЯ-ЗАВТРА", 0xFFE3A0),
            new Tag("pitbike", "НА ПИТБАЙКЕ", 0xFF985E),
            new Tag("virtualizer", "ВИРТУАЛИЗАТОР", 0x93F0F9),
            new Tag("native", "НАТИВНЫЙ", 0x8FEA7B),
            new Tag("obfuscator", "КАСТОМ ОБФУСКАТОР", 0xBC79FA),
            new Tag("tsundere", "ЦУНДЕРЕ", 0xFF669A),
            new Tag("sweetie", "НЯШКА ВКУСНЯШКА", 0xFFC9F4),
            new Tag("night-build", "НОЧНАЯ СБОРКА", 0x879BFA),
            new Tag("bug-hunter", "ОХОТНИК ЗА БАГАМИ", 0xE5EF7A),
            new Tag("hotfix", "ХОТФИКС НА КОЛЕНКЕ", 0xFFB878),
            new Tag("menu", "ЛЕГЕНДА ЛОББИ", 0x64C6E0),
            new Tag("compiles", "У МЕНЯ СОБИРАЕТСЯ", 0xB6F2BC));

    private IrcTags() {}

    public static boolean canChoose(Tag tag, String nickname) {
        if (!tag.equals(OWNER) && !tag.equals(YOUTUBE)) return true;
        return nickname != null && OWNERS.contains(nickname.strip().toLowerCase(Locale.ROOT));
    }

    public static Tag find(String value) {
        String normalized = value.strip();
        if (normalized.equalsIgnoreCase("none") || normalized.equalsIgnoreCase("off") || normalized.equalsIgnoreCase("без тега")) return NONE;
        return ALL.stream().filter(tag -> tag.id().equalsIgnoreCase(normalized) || tag.label().equalsIgnoreCase(normalized))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Неизвестный тег. Список: .irc tags"));
    }

    public static String encode(Tag tag, String text, String nickname) {
        if (!canChoose(tag, nickname)) throw new IllegalArgumentException("Этот тег IRC доступен только владельцам");
        String cleaned = text.strip();
        String prefix = tag.equals(NONE) ? "" : "[" + tag.label() + "] ";
        int limit = 256 - prefix.length();
        if (cleaned.isEmpty() || cleaned.length() > limit || cleaned.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Сообщение: от 1 до " + limit + " символов без переносов строк");
        }
        return prefix + cleaned;
    }

    public static Message decode(String text, String nickname) {
        if (text == null) return new Message(NONE, "");
        for (Tag tag : ALL) {
            String prefix = "[" + tag.label() + "] ";
            if (text.startsWith(prefix) && canChoose(tag, nickname)) return new Message(tag, text.substring(prefix.length()));
        }
        return new Message(NONE, text);
    }
}
