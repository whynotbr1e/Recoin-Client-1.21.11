package ru.recoin.common.util.world;

import lombok.Getter;
import lombok.experimental.UtilityClass;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.scoreboard.*;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.apache.commons.lang3.StringUtils;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.implement.events.packet.PacketEvent;

@Getter
@UtilityClass
public class ServerUtil implements QuickImports {
    private final java.util.regex.Pattern FORMATTING = java.util.regex.Pattern.compile("§.");
    private final java.util.regex.Pattern NON_DIGIT = java.util.regex.Pattern.compile("\\D");
    private final StopWatch pvpWatch = new StopWatch();
    public String server = "Vanilla";
    public float TPS = 20;
    public long timestamp;
    public net.minecraft.client.network.ServerInfo lastServerInfo;
    public net.minecraft.client.network.ServerInfo lastAttemptedServerInfo;
    @Getter
    public int anarchy;
    @Getter
    public boolean pvpEnd;

    public void tick() {
        if (mc.getCurrentServerEntry() != null) {
            lastServerInfo = mc.getCurrentServerEntry();
        } else if (mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null) {
            lastServerInfo = mc.getNetworkHandler().getServerInfo();
        }
        anarchy = getAnarchyMode();
        server = getServer();
        pvpEnd = inPvpEnd();
        if (inPvp()) pvpWatch.reset();
    }

    public void packet(PacketEvent e) {
        switch (e.getPacket()) {
            case WorldTimeUpdateS2CPacket time -> {
                long nanoTime = System.nanoTime();

                float maxTPS = 20;
                float rawTPS = maxTPS * (1e9f / (nanoTime - timestamp));

                TPS = MathHelper.clamp(rawTPS, 0, maxTPS);
                timestamp = nanoTime;
            }
            default -> {}
        }
    }

    private String getServer() {
        if (PlayerIntersectionUtil.nullCheck() || mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null || mc.getNetworkHandler().getBrand() == null) return "Vanilla";
        String serverIp = mc.getNetworkHandler().getServerInfo().address.toLowerCase();
        String brand = mc.getNetworkHandler().getBrand().toLowerCase();

        if (brand.contains("botfilter")) return "FunTime";
        else if (brand.contains("§6spooky§ccore") || serverIp.contains("spooky")) return "SpookyTime";
        else if (serverIp.contains("funtime") || serverIp.contains("skytime") || serverIp.contains("space-times") || serverIp.contains("funsky")) return "CopyTime";
        else if (brand.contains("holyworld") || brand.contains("vk.com/idwok")) return "HolyWorld";
        else if (serverIp.contains("reallyworld")) return "ReallyWorld";
        else if (serverIp.contains("dexland")) return "DexLand";
        else if (serverIp.contains("mineblaze")) return "MineBlaze";
        return "Vanilla";
    }

    public boolean isCurrentSpookyTimeConnection() {
        var connection = mc.getNetworkHandler();
        if (connection == null || mc.isInSingleplayer()) return false;
        String brand = connection.getBrand();
        if (brand != null && "SpookyCore".equalsIgnoreCase(FORMATTING.matcher(brand).replaceAll(""))) return true;
        var info = connection.getServerInfo();
        if (info == null || info.address == null) return false;
        String host = StringUtils.substringBefore(info.address, ":").trim().toLowerCase(java.util.Locale.ROOT);
        host = StringUtils.removeEnd(host, ".");
        return host.equals("spookytime.net") || host.endsWith(".spookytime.net");
    }

    public boolean isSpookyTime() {
        if ("SpookyTime".equalsIgnoreCase(server)) return true;
        if (mc.getNetworkHandler() == null && lastServerInfo != null && lastServerInfo.address != null) {
            String addr = lastServerInfo.address.toLowerCase(java.util.Locale.ROOT);
            if (addr.contains("spooky") || addr.contains("spookytime")) return true;
        }
        if (mc.getNetworkHandler() != null && mc.getNetworkHandler().getServerInfo() != null) {
            String addr = mc.getNetworkHandler().getServerInfo().address.toLowerCase(java.util.Locale.ROOT);
            if (addr.contains("spooky") || addr.contains("spookytime")) return true;
        }
        return false;
    }

    private int getAnarchyMode() {
        if (mc.world == null) return -1;
        Scoreboard scoreboard = mc.world.getScoreboard();
        if (scoreboard == null) return -1;
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        switch (server) {
            case "FunTime", "SpookyTime", "CopyTime" -> {
                if (objective != null) {
                    String clean = FORMATTING.matcher(objective.getDisplayName().getString()).replaceAll("").trim();
                    String[] parts = clean.split("-");
                    if (parts.length > 1) {
                        String digits = NON_DIGIT.matcher(parts[1]).replaceAll("");
                        if (!digits.isEmpty()) {
                            try {
                                return Integer.parseInt(digits);
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                    String allDigits = NON_DIGIT.matcher(clean).replaceAll("");
                    if (!allDigits.isEmpty()) {
                        try {
                            return Integer.parseInt(allDigits);
                        } catch (NumberFormatException ignored) {
                        }
                    }
                }
            }
            case "HolyWorld" -> {
                if (objective != null) {
                    for (ScoreboardEntry scoreboardEntry : scoreboard.getScoreboardEntries(objective)) {
                        String text = Team.decorateName(scoreboard.getScoreHolderTeam(scoreboardEntry.owner()), scoreboardEntry.name()).getString();
                        if (!text.isEmpty()) {
                            String string = StringUtils.substringBetween(text, "#", " -в—†-");
                            if (string != null && !string.isEmpty()) {
                                try {
                                    return Integer.parseInt(string.replace(" (1.20)", "").trim());
                                } catch (NumberFormatException ignored) {
                                }
                            }
                        }
                    }
                }
            }
        }
        return -1;
    }

    public boolean isPvp() {
        return inPvp() || !pvpWatch.finished(300);
    }

    public boolean inPvp() {
        if (mc.inGameHud == null || mc.inGameHud.getBossBarHud() == null) return false;
        return mc.inGameHud.getBossBarHud().bossBars.values().stream().map(c -> c.getName().getString().toLowerCase())
                .anyMatch(s -> {
                    if (s.contains("законч") || s.contains("оконч") || s.contains("заверш") || s.contains(": 0") || s.contains(" 0 с") || s.contains("0s") || s.contains(" 0s")) {
                        return false;
                    }
                    return s.contains("pvp") || s.contains("пвп") || s.contains("рпвп")
                            || s.contains("дуэль") || s.contains("дуель");
                });
    }

    public boolean inPvpEnd() {
        if (mc.inGameHud == null || mc.inGameHud.getBossBarHud() == null) return true;
        return mc.inGameHud.getBossBarHud().bossBars.values().stream().map(c -> c.getName().getString().toLowerCase())
                .anyMatch(s -> s.contains("законч") || s.contains("оконч") || s.contains("заверш")
                        || s.contains(" 0 ") || s.endsWith(" 0") || s.contains("0s") || s.contains("0с"));
    }

    public String getWorldType() {
        return mc.world.getRegistryKey().getValue().getPath();
    }

    public boolean isCopyTime() {return server.equals("CopyTime") || server.equals("SpookyTime") || server.equals("FunTime");}
    public boolean isFunTime() {return server.equals("FunTime");}
    public boolean isReallyWorld() {return server.equals("ReallyWorld");}
    public boolean isHolyWorld() {return server.equals("HolyWorld");}
    public boolean isVanilla() {return server.equals("Vanilla");}

    public boolean isSpaceTimes() {
        if (mc.getNetworkHandler() == null || mc.getNetworkHandler().getServerInfo() == null) return false;
        return mc.getNetworkHandler().getServerInfo().address.toLowerCase().contains("space-times");
    }
}
