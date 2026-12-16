package ru.recoin.common.util.warden.navigation;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.Settings;
import baritone.api.event.events.PathEvent;
import baritone.api.event.events.PlayerUpdateEvent;
import baritone.api.event.events.TickEvent;
import baritone.api.event.events.WorldEvent;
import baritone.api.event.events.type.EventState;
import baritone.api.event.listener.AbstractGameEventListener;
import baritone.api.utils.SettingsUtil;
import baritone.command.ExampleBaritoneControl;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.mixins.warden.BaritoneFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

public final class WardenBaritone {
    private static final MinecraftClient MC = MinecraftClient.getInstance();
    private static final Map<ClientPlayNetworkHandler, Context> CONTEXTS = new ConcurrentHashMap<>();
    private static final Map<Settings.Setting<?>, Object> SAVED_SETTINGS = new HashMap<>();

    public static final class Context {
        public final IBaritone baritone;
        public volatile ClientPlayerEntity player;
        public volatile ClientWorld world;
        private volatile long failedAt;
        private BlockPos goal;
        private boolean profile;
        private BiFunction<EventState, TickEvent.Type, TickEvent> backgroundTick;

        private Context(IBaritone baritone) {
            this.baritone = baritone;
            player = MC.player;
            world = MC.world;
            ((baritone.Baritone) baritone).registerBehavior(ExampleBaritoneControl::new);
            baritone.getGameEventHandler().registerEventListener(new AbstractGameEventListener() {
                @Override
                public void onPathEvent(PathEvent event) {
                    if (event == PathEvent.CALC_FAILED) failedAt = System.currentTimeMillis();
                }
            });
        }
    }

    private WardenBaritone() {}

    public static Context current() {
        ClientPlayNetworkHandler handler = MC.getNetworkHandler();
        return handler == null ? null : CONTEXTS.get(handler);
    }

    public static Context owner(IBaritone baritone) {
        for (Context context : CONTEXTS.values()) {
            if (context.baritone == baritone) return context;
        }
        return null;
    }

    public static List<IBaritone> all(List<IBaritone> original) {
        if (CONTEXTS.isEmpty()) return original;
        List<IBaritone> result = new ArrayList<>();
        Context current = current();
        if (current != null && MC.isOnThread()) refresh(current);
        if (current != null) result.add(current.baritone);
        for (Context context : CONTEXTS.values()) {
            if (context != current) result.add(context.baritone);
        }
        result.addAll(original);
        return result;
    }

    public static boolean acceptsEvents(IBaritone baritone) {
        Context current = current();
        Context owner = owner(baritone);
        return owner == null ? current == null && !BotSessions.isBackground()
                : current == owner && MC.player != null && MC.world != null && MC.interactionManager != null;
    }

    private static Context ensure() {
        if (MC.player == null || MC.world == null) return null;
        Context context = current();
        if (context == null) {
            BaritoneAPI.getProvider();
            context = new Context(BaritoneFactory.recoin$create(MC));
            CONTEXTS.put(MC.getNetworkHandler(), context);
            context.baritone.getGameEventHandler().onWorldEvent(new WorldEvent(MC.world, EventState.POST));
        } else {
            refresh(context);
        }
        return context;
    }

    private static void refresh(Context context) {
        context.player = MC.player;
        if (context.world != MC.world) {
            context.world = MC.world;
            context.goal = null;
            context.baritone.getPathingBehavior().forceCancel();
            context.baritone.getGameEventHandler().onWorldEvent(new WorldEvent(MC.world, EventState.POST));
        }
    }

    public static void command(String command) {
        if (command == null) return;
        String text = command.strip().replaceFirst("^#", "");
        if (text.equalsIgnoreCase("stop") || text.equalsIgnoreCase("cancel")) {
            stop();
            return;
        }
        Context context = ensure();
        if (context == null) return;
        if (text.startsWith("go ") || text.startsWith("goto ")) {
            String[] parts = text.split("\\s+");
            if (parts.length != 4) return;
            BlockPos goal;
            try {
                goal = new BlockPos(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]), Integer.parseInt(parts[3]));
            } catch (NumberFormatException error) {
                return;
            }
            if (goal.equals(context.goal) && (hasPath() || calculating())) return;
            NavigationManager navigation = NavigationManager.getInstance();
            if (navigation.getCurrentTask() != null) navigation.stopTask();
            enforceNoBreak();
            if (context.baritone.getCommandManager().execute("go " + goal.getX() + " " + goal.getY() + " " + goal.getZ())) {
                context.goal = goal;
                context.failedAt = 0;
            }
        }
    }

    public static void profile(boolean enabled, String[] options) {
        if (!enabled) {
            release(MC.getNetworkHandler());
            return;
        }
        Context context = ensure();
        if (context == null || context.profile) return;
        context.profile = true;
        for (String option : options) {
            String[] parts = option.strip().replaceFirst("^#", "").split("\\s+", 3);
            if (parts.length != 3 || !parts[0].equalsIgnoreCase("set")) continue;
            Settings.Setting<?> setting = BaritoneAPI.getSettings().byLowerName.get(parts[1].toLowerCase(Locale.ROOT));
            if (setting == null) throw new IllegalArgumentException("Unknown Baritone setting: " + parts[1]);
            SAVED_SETTINGS.putIfAbsent(setting, setting.value);
            SettingsUtil.parseAndApply(BaritoneAPI.getSettings(), parts[1].toLowerCase(Locale.ROOT), parts[2]);
        }
        enforceNoBreak();
    }

    public static void enforceNoBreak() {
        Settings settings = BaritoneAPI.getSettings();
        SAVED_SETTINGS.putIfAbsent(settings.allowBreak, settings.allowBreak.value);
        SAVED_SETTINGS.putIfAbsent(settings.allowPlace, settings.allowPlace.value);
        settings.allowBreak.value = false;
        settings.allowPlace.value = false;
    }

    public static void stop() {
        Context context = current();
        if (context == null) return;
        context.goal = null;
        context.baritone.getPathingBehavior().forceCancel();
        context.baritone.getInputOverrideHandler().clearAllKeys();
    }

    @SuppressWarnings("unchecked")
    public static void release(ClientPlayNetworkHandler handler) {
        if (handler == null) return;
        Context context = CONTEXTS.get(handler);
        if (context == null) return;
        context.baritone.getPathingBehavior().forceCancel();
        context.baritone.getInputOverrideHandler().clearAllKeys();
        if (context.player != null && context.player.input instanceof baritone.utils.PlayerMovementInput) {
            context.player.input = context.player == MC.player && !BotSessions.isBackground() ? new KeyboardInput(MC.options) : new Input();
        }
        ((baritone.Baritone) context.baritone).getWorldProvider().closeWorld();
        CONTEXTS.remove(handler);
        if (CONTEXTS.values().stream().noneMatch(value -> value.profile)) {
            SAVED_SETTINGS.forEach((setting, value) -> ((Settings.Setting<Object>) setting).value = value);
            SAVED_SETTINGS.clear();
        }
    }

    public static boolean active() {
        Context context = current();
        return context != null && (hasPath() || calculating() || context.baritone.getPathingControlManager().mostRecentInControl().isPresent());
    }

    public static boolean hasPath() {
        Context context = current();
        return context != null && context.baritone.getPathingBehavior().getCurrent() != null;
    }

    public static boolean calculating() {
        Context context = current();
        return context != null && context.baritone.getPathingBehavior().getInProgress().isPresent();
    }

    public static boolean goalIs(BlockPos goal) {
        Context context = current();
        return context != null && goal != null && goal.equals(context.goal);
    }

    public static boolean failedSince(long time) {
        Context context = current();
        return context != null && context.failedAt != 0 && context.failedAt >= time;
    }

    public static void tickBackground(boolean post) {
        Context context = current();
        if (context == null || MC.player == null || MC.world == null) return;
        refresh(context);
        if (!post) {
            context.backgroundTick = TickEvent.createNextProvider();
            context.baritone.getGameEventHandler().onTick(context.backgroundTick.apply(EventState.PRE, TickEvent.Type.IN));
        } else if (context.backgroundTick != null) {
            context.baritone.getGameEventHandler().onPlayerUpdate(new PlayerUpdateEvent(EventState.POST));
            context.baritone.getGameEventHandler().onPostTick(context.backgroundTick.apply(EventState.POST, TickEvent.Type.IN));
            context.backgroundTick = null;
        }
    }
}
