package ru.recoin.implement.features.modules.misc;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class AutoAccept extends Module {
    static final Pattern CLAN_INVITE_PATTERN = Pattern.compile(
            "(?:\\[[^\\]]*]\\s*)*([A-Za-z0-9_]{3,16})\\s+приглашает\\s+Вас\\s+в\\s+клан",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    final String[] teleportMessages = new String[]{
            "has requested teleport",
            "просит телепортироваться",
            "хочет телепортироваться к вам",
            "просит к вам телепортироваться",
            "запросил телепортацию",
            "запросил телепорт",
            "хочет телепортироваться",
            "отправил запрос на телепортацию",
            "телепортироваться к вам"
    };

    final BooleanSetting autoTpAccept = new BooleanSetting("Auto Tp Accept", "Automatically accepts teleport requests")
            .setValue(true);
    final BooleanSetting autoClanAccept = new BooleanSetting("Auto Clan Accept", "Automatically accepts clan invites")
            .setValue(true);
    final BooleanSetting friendSetting = new BooleanSetting("Only Friends", "Will only accept requests from friends")
            .setValue(false);
    final BooleanSetting nickFilter = new BooleanSetting("Только ники", "Принимать телепорт только от ников из списка")
            .setValue(false).visible(autoTpAccept::isValue);
    final TextSetting nickList = new TextSetting("Ники", "Ники через запятую или пробел")
            .setText("").visible(() -> autoTpAccept.isValue() && nickFilter.isValue());

    boolean canAcceptTeleport;
    String pendingClanInvite;

    public AutoAccept() {
        super("AutoAccept", "Auto Accept", ModuleCategory.MISC);
        setup(autoTpAccept, autoClanAccept, friendSetting, nickFilter, nickList);
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (!(e.getPacket() instanceof GameMessageS2CPacket packet)) {
            return;
        }

        String message = packet.content().getString();

        if (autoTpAccept.isValue() && isTeleportMessage(message)) {
            boolean friends = friendSetting.isValue();
            boolean nicks = nickFilter.isValue();
            canAcceptTeleport = !friends && !nicks
                    || friends && FriendUtils.getFriends().stream().anyMatch(friend -> message.contains(friend.getName()))
                    || nicks && fromListedNick(message);
        }

        String clanNick = autoClanAccept.isValue() ? extractClanInviteNick(message) : null;
        if (clanNick != null) {
            boolean validPlayer = !friendSetting.isValue() || FriendUtils.isFriend(clanNick);
            if (validPlayer) {
                pendingClanInvite = clanNick;
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.player.networkHandler == null || ServerUtil.isPvp()) {
            return;
        }

        if (autoTpAccept.isValue() && canAcceptTeleport) {
            mc.player.networkHandler.sendChatCommand("tpaccept");
            canAcceptTeleport = false;
        }

        if (autoClanAccept.isValue() && pendingClanInvite != null && !pendingClanInvite.isEmpty()) {
            mc.player.networkHandler.sendChatMessage("/clan accept " + pendingClanInvite);
            pendingClanInvite = null;
        }
    }

    private boolean isTeleportMessage(String message) {
        String lowered = message.toLowerCase();
        return Arrays.stream(teleportMessages)
                .map(String::toLowerCase)
                .anyMatch(lowered::contains);
    }

    private boolean fromListedNick(String message) {
        String text = nickList.getText();
        if (text == null || text.isBlank()) return false;
        for (String nick : text.split("[,;\\s]+")) {
            if (nick.isEmpty()) continue;
            Pattern pattern = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(nick) + "(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
            if (pattern.matcher(message).find()) return true;
        }
        return false;
    }

    private String extractClanInviteNick(String message) {
        String stripped = message.replace('\u270B', ' ').trim();
        Matcher matcher = CLAN_INVITE_PATTERN.matcher(stripped);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }
}
