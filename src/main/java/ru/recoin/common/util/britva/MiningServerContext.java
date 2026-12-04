package ru.recoin.common.util.britva;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import ru.recoin.api.feature.module.Module;
import ru.recoin.common.QuickLogger;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import java.util.Map;
import java.util.WeakHashMap;

public final class MiningServerContext {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final Map<Module, long[]> guardStates = new WeakHashMap<>();

    private MiningServerContext() { }

    public static Object owner() {
        return BotSessions.contextSession() != null ? BotSessions.contextSession() : MC.getSession().getUuidOrNull();
    }

    public static String accountName() { return MC.getSession().getUsername(); }

    public static boolean isKnownAccountName(String name) {
        return accountName().equalsIgnoreCase(name) || BotSessions.find(name) != null;
    }

    public static <T extends Module> T module(Class<T> type) {
        if (BotSessions.isBackground()) {
            Module module = BotSessions.module(BotSessions.contextSession(), "AutoMine", false);
            return type.isInstance(module) ? type.cast(module) : null;
        }
        return Main.getInstance().getModuleRepository().modules().stream().filter(type::isInstance)
                .map(type::cast).findFirst().orElse(null);
    }

    public static boolean checkSupportedServer(Module module) {
        if (MC.player == null || MC.world == null) return true;
        long[] state = guardStates.computeIfAbsent(module, ignored -> new long[2]);
        long now = System.currentTimeMillis();
        if (now - state[0] < 3000) return true;
        state[0] = now;
        var info = MC.getNetworkHandler() != null ? MC.getNetworkHandler().getServerInfo() : null;
        if (info == null && !BotSessions.isBackground()) info = MC.getCurrentServerEntry();
        String address = info != null ? info.address : "";
        String brand = MC.getNetworkHandler() != null ? MC.getNetworkHandler().getBrand() : null;
        if (MiningServerRules.supports(address, brand)) {
            state[1] = 0;
            return true;
        }
        if (++state[1] < 2) return true;
        state[1] = 0;
        message("§c[AutoMine] поддерживает FunTime и SpookyTime");
        disable(module);
        return false;
    }

    public static boolean isHub() {
        if (MC.world == null || MC.player == null) return false;
        if (!anarchy().isEmpty()) return false;
        for (var objective : MC.world.getScoreboard().getObjectives()) {
            if (MiningServerRules.isHub(objective.getDisplayName().getString())) return true;
        }
        var sidebar = MC.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (sidebar != null && sidebarLines(sidebar).stream().anyMatch(MiningServerRules::isHub)) return true;
        String dimension = MC.world.getRegistryKey().getValue().getPath();
        if (dimension.equals("hub") || dimension.equals("lobby")) return true;
        for (var entity : MC.world.getEntities()) {
            if (entity != MC.player && "s_funtime_3".equals(entity.getName().getString())) return true;
        }
        return false;
    }

    public static String anarchy() {
        if (MC.world == null) return "";
        var scoreboard = MC.world.getScoreboard();
        var sidebar = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
        if (sidebar != null) {
            String number = MiningServerRules.anarchy(sidebar.getDisplayName().getString());
            if (!number.isEmpty()) return number;
            for (String line : sidebarLines(sidebar)) {
                number = MiningServerRules.anarchy(line);
                if (!number.isEmpty()) return number;
            }
        }
        for (var objective : scoreboard.getObjectives()) {
            String number = MiningServerRules.anarchy(objective.getDisplayName().getString());
            if (!number.isEmpty()) return number;
        }
        return "";
    }

    private static java.util.List<String> sidebarLines(ScoreboardObjective objective) {
        var scoreboard = MC.world.getScoreboard();
        return scoreboard.getScoreboardEntries(objective).stream()
                .map(entry -> Team.decorateName(scoreboard.getScoreHolderTeam(entry.owner()), entry.name()).getString()).toList();
    }

    public static void disable(Module module) {
        if (BotSessions.isBackground()) BotSessions.setModule(BotSessions.contextSession(), module.getName(), false);
        else module.setState(false);
    }

    public static BlockHitResult raycast(double range, boolean clientRotation) {
        if (MC.player == null || MC.world == null) return null;
        Vec3d eye = MC.player.getEyePos();
        Rotation rotation = clientRotation ? new Rotation(MC.player.getYaw(), MC.player.getPitch()) : effectiveRotation();
        Vec3d end = eye.add(Vec3d.fromPolar(rotation.pitch(), rotation.yaw()).multiply(range));
        BlockHitResult hit = MC.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, MC.player));
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    public static Rotation effectiveRotation() {
        var controller = RotationController.INSTANCE;
        if (controller != null && controller.hasActiveRotation()) {
            var angle = controller.getRotation();
            return new Rotation(angle.getYaw(), angle.getPitch());
        }
        return new Rotation(MC.player.getYaw(), MC.player.getPitch());
    }

    public static void message(String message) { message(message, Formatting.GRAY); }

    public static void message(String message, Formatting formatting) {
        if (MC.player != null) MC.player.sendMessage(QuickLogger.clientMessage(Text.literal(message).formatted(formatting)), false);
    }

    public static void trace(String category, String text) {
        if (Boolean.getBoolean("recoin.mine.trace")) org.apache.logging.log4j.LogManager.getLogger("AutoMine")
                .info("[{}] {}: {}", accountName(), category, text);
    }
}
