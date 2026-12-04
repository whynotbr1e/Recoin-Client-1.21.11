package ru.recoin.implement.features.modules.player;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.implement.events.render.TextFactoryEvent;

import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class NameProtect extends Module {
    static java.util.regex.Pattern ANARCHY_NUMBER = java.util.regex.Pattern.compile("(?iu)Анархия[-\\s]*(?:#|№)?\\s*\\d+");
    static java.util.regex.Pattern ANARCHY_PREFIX = java.util.regex.Pattern.compile("(?iu).*Анархия[-\\s]*(?:#|№)?\\s*$");
    static java.util.regex.Pattern ANARCHY_TEXT = java.util.regex.Pattern.compile("(?iu)[АA]н[аa][рp][хx]ия[-\\s]*(?:#|№)?\\s*(\\d+)");
    static java.util.regex.Pattern NUMBER_ONLY = java.util.regex.Pattern.compile("\\s*\\d+\\s*");
    static java.util.regex.Pattern FIRST_NUMBER = java.util.regex.Pattern.compile("\\d+");
    static char NICK_START = '';
    static char NICK_END = '';

    TextSetting nameSetting = new TextSetting("Name", "Nickname that will replace yours")
            .setText("t.me/RecoinDLC").setMax(16);
    BooleanSetting friendsSetting = new BooleanSetting("Friends", "Hide friends' nicknames").setValue(true);
    BooleanSetting hideAnarchy = new BooleanSetting("Hide Anarchy", "Replace the anarchy number").setValue(false);
    @NonFinal boolean awaitingAnarchyNumber;

    public NameProtect() {
        super("StreamerMode", "Streamer Mode", ModuleCategory.PLAYER);
        setup(nameSetting, friendsSetting, hideAnarchy);
    }

    public String protect(String text) {
        if (text == null || !isState()) return text;
        String result = text.replace(mc.getSession().getUsername(), nameSetting.getText());
        if (friendsSetting.isValue()) {
            for (var friend : FriendUtils.getFriends()) result = result.replace(friend.getName(), nameSetting.getText());
        }
        return result;
    }

    @EventHandler
    public void onTextFactory(TextFactoryEvent event) {
        String nick = NICK_START + nameSetting.getText() + NICK_END;
        event.replaceText(mc.getSession().getUsername(), nick);
        if (friendsSetting.isValue()) {
            FriendUtils.getFriends().forEach(friend -> event.replaceText(friend.getName(), nick));
        }
        if (!hideAnarchy.isValue() || event.getText() == null) {
            awaitingAnarchyNumber = false;
            return;
        }

        String text = event.getText();
        String replaced = ANARCHY_NUMBER.matcher(text).replaceAll("Анархия-67");
        if (!replaced.equals(text)) {
            awaitingAnarchyNumber = false;
            event.setText(replaced);
            return;
        }

        if (ANARCHY_PREFIX.matcher(text).matches()) {
            awaitingAnarchyNumber = true;
        } else if (awaitingAnarchyNumber) {
            if (NUMBER_ONLY.matcher(text).matches()) event.setText(FIRST_NUMBER.matcher(text).replaceFirst("67"));
            awaitingAnarchyNumber = false;
        }
    }

    private static final java.util.Map<String, java.util.regex.Pattern> NAME_PATTERNS = new java.util.concurrent.ConcurrentHashMap<>();

    private static java.util.regex.Pattern namePattern(String name) {
        java.util.regex.Pattern pattern = NAME_PATTERNS.get(name);
        if (pattern == null) {
            if (NAME_PATTERNS.size() > 512) NAME_PATTERNS.clear();
            pattern = java.util.regex.Pattern.compile("(?i)(?<![A-Za-z0-9_])" + java.util.regex.Pattern.quote(name) + "(?![A-Za-z0-9_])");
            NAME_PATTERNS.put(name, pattern);
        }
        return pattern;
    }

    public static MutableText protectAnarchy(MutableText decorated) {
        if (decorated == null) return Text.empty();
        MutableText replaced = replaceProtected(decorated);
        return replaced != null ? replaced : decorated;
    }

    public static Text protectView(Text source) {
        if (source == null) return Text.empty();
        MutableText replaced = replaceProtected(source);
        return replaced != null ? replaced : source;
    }

    public static MutableText protectText(Text source) {
        if (source == null) return Text.empty();
        MutableText replaced = replaceProtected(source);
        return replaced != null ? replaced : source.copy();
    }

    private static MutableText replaceProtected(Text source) {
        NameProtect module = ru.recoin.common.util.other.Instance.get(NameProtect.class);
        if (module == null || !module.isState() || mc.getSession() == null) return null;

        StringBuilder plain = new StringBuilder();
        java.util.List<Style> styles = new java.util.ArrayList<>();
        source.visit((style, part) -> {
            plain.append(part);
            for (int i = 0; i < part.length(); i++) styles.add(style);
            return java.util.Optional.empty();
        }, Style.EMPTY);

        String text = plain.toString();
        String replacedNick = NICK_START + module.nameSetting.getText() + NICK_END;
        java.util.List<int[]> ranges = new java.util.ArrayList<>();
        java.util.List<String> replacements = new java.util.ArrayList<>();
        java.util.List<String> names = new java.util.ArrayList<>();
        names.add(mc.getSession().getUsername());
        if (module.friendsSetting.isValue()) FriendUtils.getFriends().forEach(friend -> names.add(friend.getName()));
        for (String name : names) {
            if (name == null || name.isEmpty()) continue;
            java.util.regex.Matcher matcher = namePattern(name).matcher(text);
            while (matcher.find()) addRange(ranges, replacements, matcher.start(), matcher.end(), replacedNick);
        }
        if (module.hideAnarchy.isValue()) {
            java.util.regex.Matcher matcher = ANARCHY_TEXT.matcher(text);
            while (matcher.find()) addRange(ranges, replacements, matcher.start(1), matcher.end(1), "67");
        }
        if (ranges.isEmpty()) return null;

        Integer[] order = new Integer[ranges.size()];
        for (int i = 0; i < order.length; i++) order[i] = i;
        java.util.Arrays.sort(order, java.util.Comparator.comparingInt(i -> ranges.get(i)[0]));

        MutableText result = Text.empty();
        int pos = 0;
        for (int idx : order) {
            int[] range = ranges.get(idx);
            appendStyled(result, text, styles, pos, range[0]);
            result.append(Text.literal(replacements.get(idx)).setStyle(styles.get(range[0])));
            pos = range[1];
        }
        appendStyled(result, text, styles, pos, text.length());
        return result;
    }

    private static void addRange(java.util.List<int[]> ranges, java.util.List<String> replacements, int start, int end, String replacement) {
        for (int[] range : ranges) {
            if (start < range[1] && end > range[0]) return;
        }
        ranges.add(new int[]{start, end});
        replacements.add(replacement);
    }

    private static void appendStyled(MutableText result, String text, java.util.List<Style> styles, int from, int to) {
        int start = from;
        for (int i = from + 1; i <= to; i++) {
            if (i == to || !styles.get(i).equals(styles.get(start))) {
                if (i > start) result.append(Text.literal(text.substring(start, i)).setStyle(styles.get(start)));
                start = i;
            }
        }
    }

    public static boolean hasNick(String text) {
        return text != null && text.indexOf(NICK_START) >= 0;
    }

    public static String fontText(String text) {
        if (!hasNick(text)) return text;
        return text.replace(String.valueOf(NICK_START), ColorUtil.formatting(ColorUtil.getClientColor()))
                .replace(String.valueOf(NICK_END), "§r");
    }

    public static CharacterVisitor nickVisitor(CharacterVisitor visitor) {
        return new NickVisitor(visitor, ColorUtil.getClientColor() & 0xFFFFFF);
    }

    private static final class NickVisitor implements CharacterVisitor {
        private final CharacterVisitor visitor;
        private final int color;
        private boolean active;
        private int skipped;

        private NickVisitor(CharacterVisitor visitor, int color) {
            this.visitor = visitor;
            this.color = color;
        }

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            if (codePoint == NICK_START || codePoint == NICK_END) {
                active = codePoint == NICK_START;
                skipped++;
                return true;
            }
            return visitor.accept(index - skipped, active ? style.withColor(color).withBold(true) : style, codePoint);
        }
    }
}
