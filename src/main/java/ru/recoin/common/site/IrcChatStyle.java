package ru.recoin.common.site;

import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import ru.kotopushka.protection.irc.ChatMessage;

public final class IrcChatStyle {
    private IrcChatStyle() {}

    public static Text message(ChatMessage message, String server) {
        IrcTags.Message decoded = IrcTags.decode(message.text(), message.nickname());
        MutableText result = Text.literal("[IRC] ").styled(style -> style.withColor(0x9290E8).withBold(true))
                .append(Text.literal(SiteService.clean(message.nickname())).styled(style -> style.withColor(0xF2F2F2).withBold(false)));
        if (!decoded.tag().equals(IrcTags.NONE)) result.append(Text.literal(" [" + decoded.tag().label() + "]")
                .styled(style -> style.withColor(decoded.tag().color()).withBold(true)));
        String serverLabel = SiteService.clean(server).strip();
        if (!serverLabel.isEmpty()) result.append(Text.literal(" [" + serverLabel + "]")
                .styled(style -> style.withColor(0x8DB7DA).withBold(true)));
        return result.append(Text.literal(" : ").styled(style -> style.withColor(0x888895).withBold(false)))
                .append(Text.literal(SiteService.clean(decoded.text())).styled(style -> style.withColor(0xE7E7ED).withBold(false)));
    }

    public static Text tagChoice(IrcTags.Tag tag, boolean selected, boolean allowed) {
        MutableText line = Text.literal((selected ? "● " : "  ") + "[" + tag.label() + "]")
                .styled(style -> style.withColor(tag.color()).withBold(true));
        if (!allowed) return line.append(Text.literal(" — только для владельцев")
                .styled(style -> style.withColor(0x858590).withBold(false)));
        return line.styled(style -> style
                .withHoverEvent(new HoverEvent.ShowText(Text.literal("Выбрать тег «" + tag.label() + "»")))
                .withClickEvent(new ClickEvent.RunCommand("/recoin:irc-tag " + tag.id())));
    }
}
