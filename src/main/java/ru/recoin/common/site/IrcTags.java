package ru.recoin.common.site;

import java.util.List;
import java.util.Locale;

public final class IrcTags {
    public record Tag(String id, String label, int color, String role) {
        public boolean allowed(String senderRole) {
            return role.isEmpty() || role.equals(normalizeRole(senderRole));
        }
    }
    public record Message(Tag tag, String text) {}
    public static final Tag NONE = new Tag("none", "Без тега", 0xA7A7B4, "");
    public static final List<Tag> ALL = List.of(
            new Tag("air", "Воздухан", 0x69D5FF, ""),
            new Tag("king", "Король сучек", 0xFF79C6, ""),
            new Tag("kneel", "На колени", 0xFF636F, ""),
            new Tag("codec", "Кодек", 0xB794FF, ""),
            new Tag("recoin", "Рекоин бустит", 0x72F0A5, ""),
            new Tag("ymb", "YMB", 0xFFD66D, ""),
            new Tag("666", "666", 0xEF4545, ""),
            new Tag("overlord", "Повелитель", 0xEA8CFF, ""),
            new Tag("owner", "OWNER", 0xFFAA3E, "owner"),
            new Tag("youtube", "YOUTUBE", 0xFF3B55, "youtube"));

    private IrcTags() {}

    public static Tag find(String value) {
        String normalized = value.strip();
        if (normalized.equalsIgnoreCase("none") || normalized.equalsIgnoreCase("off") || normalized.equalsIgnoreCase("без тега")) return NONE;
        return ALL.stream().filter(tag -> tag.id().equalsIgnoreCase(normalized) || tag.label().equalsIgnoreCase(normalized))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Неизвестный тег. Список: .irc tags"));
    }

    public static String normalizeRole(String role) {
        if (role == null) return "";
        return switch (role.strip().toLowerCase(Locale.ROOT)) {
            case "owner", "владелец", "овнер" -> "owner";
            case "youtube", "youtuber", "media", "медиа", "ютубер" -> "youtube";
            default -> "";
        };
    }

    public static String encode(Tag tag, String text, String senderRole) {
        if (!tag.allowed(senderRole)) throw new IllegalArgumentException("Тег " + tag.label() + " доступен только соответствующей роли");
        String cleaned = text.strip();
        String prefix = tag.equals(NONE) ? "" : "[" + tag.label() + "] ";
        int limit = 256 - prefix.length();
        if (cleaned.isEmpty() || cleaned.length() > limit || cleaned.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Сообщение: от 1 до " + limit + " символов без переносов строк");
        }
        return prefix + cleaned;
    }

    public static Tag transmittedTag(String text) {
        if (text == null) return NONE;
        return ALL.stream().filter(tag -> text.startsWith("[" + tag.label() + "] ")).findFirst().orElse(NONE);
    }

    public static Message decode(String text, String senderRole) {
        Tag tag = transmittedTag(text);
        if (tag.equals(NONE)) {
            Tag roleTag = ALL.stream().filter(t -> !t.role().isEmpty() && t.allowed(senderRole)).findFirst().orElse(NONE);
            return new Message(roleTag, text == null ? "" : text);
        }
        if (!tag.allowed(senderRole)) return new Message(NONE, text);
        return new Message(tag, text.substring(tag.label().length() + 3));
    }
}
