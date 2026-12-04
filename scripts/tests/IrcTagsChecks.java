import ru.recoin.common.site.IrcTags;
import java.util.HashSet;

public final class IrcTagsChecks {
    public static void main(String[] args) {
        var colors = new HashSet<Integer>();
        for (var tag : IrcTags.ALL) {
            check(colors.add(tag.color()), "Unique tag color: " + tag.id());
            check(IrcTags.find(tag.label()).equals(tag), "Label lookup: " + tag.id());
            String encoded = IrcTags.encode(tag, "Привет", tag.role());
            var decoded = IrcTags.decode(encoded, tag.role());
            check(decoded.tag().equals(tag), "Transmitted tag: " + tag.id());
            check(decoded.text().equals("Привет"), "Message content: " + tag.id());
        }
        check(IrcTags.ALL.size() == 10, "Eight public and two role tags");
        check(IrcTags.find("КОРОЛЬ СУЧЕК").id().equals("king"), "Case insensitive lookup");
        check(IrcTags.decode("Старое сообщение", "").tag().equals(IrcTags.NONE), "Legacy message without tag");
        check(IrcTags.decode("[OWNER] Я владелец", "").tag().equals(IrcTags.NONE), "Unverified owner rejected");
        check(IrcTags.decode("[YOUTUBE] Видео", "user").tag().equals(IrcTags.NONE), "Unverified media rejected");
        check(IrcTags.decode("[YOUTUBE] Видео", "media").tag().id().equals("youtube"), "Media role alias");
        check(IrcTags.decode("Привет", "owner").tag().id().equals("owner"), "Server role on legacy message");
        check(IrcTags.decode("[OWNER] Я владелец", "").text().equals("[OWNER] Я владелец"), "Unverified text preserved");
        check(IrcTags.encode(IrcTags.NONE, "Без тега", "").equals("Без тега"), "Disable tag");
        expect(() -> IrcTags.encode(IrcTags.find("owner"), "text", "admin"));
        expect(() -> IrcTags.encode(IrcTags.find("youtube"), "text", "user"));
        expect(() -> IrcTags.encode(IrcTags.find("king"), "a".repeat(256), ""));
        expect(() -> IrcTags.encode(IrcTags.NONE, "a\nb", ""));
        expect(() -> IrcTags.find("invented"));
        int limit = 256 - (IrcTags.find("recoin").label().length() + 3);
        check(IrcTags.encode(IrcTags.find("recoin"), "a".repeat(limit), "").length() == 256, "Backend length limit includes tag");
        System.out.println("IRC tag checks passed: colors, transmission, roles, legacy messages and length limits");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void expect(Runnable operation) {
        try { operation.run(); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Expected validation failure");
    }
}
