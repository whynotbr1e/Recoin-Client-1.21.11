package ru.recoin.common.util.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.misc.WardenFly;
import ru.recoin.implement.features.modules.misc.AppleFarmer;
import ru.recoin.implement.features.modules.misc.AutoWarden;
import ru.recoin.implement.features.modules.misc.AutoMine;
import ru.recoin.implement.features.modules.misc.BaseFinder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

final class BotBrain {
    static final Map<String, Supplier<Module>> MODULES = new LinkedHashMap<>();

    static {
        MODULES.put("WardenFly", () -> new WardenFly(true));
        MODULES.put("AppleFarmer", () -> new AppleFarmer(true));
        MODULES.put("AutoWarden", AutoWarden::new);
        MODULES.put("AutoMine", AutoMine::new);
        MODULES.put("BaseFinder", BaseFinder::new);
    }

    final BotEventBus bus = new BotEventBus();
    final RotationController rotation;
    private final Map<String, Module> modules = new LinkedHashMap<>();
    private final java.util.Set<String> configured = new java.util.HashSet<>();
    private NavigationManager.Session nav;
    private final NavInput navInput = new NavInput();

    BotBrain() {
        rotation = new RotationController();
        Main.getInstance().getEventManager().unregister(rotation);
        bus.register(rotation);
    }

    AppleFarmer appleFarmer() {
        return (AppleFarmer) modules.get("AppleFarmer");
    }

    WardenFly wardenFly() {
        return (WardenFly) modules.get("WardenFly");
    }

    boolean isEnabled(String name) {
        Module module = modules.get(name);
        return module != null && module.state;
    }

    List<String> enabledModules() {
        return modules.values().stream().filter(module -> module.state).map(Module::getName).toList();
    }

    void setModule(String name, boolean enabled) {
        Supplier<Module> factory = MODULES.get(name);
        if (factory == null) return;
        Module module = modules.get(name);
        if (enabled) {
            if (module == null) {
                module = factory.get();
                modules.put(name, module);
            }
            if (module.state) return;
            if (!configured.contains(name)) {
                copySettings(name, module);
                if (BotPreferences.applyModule(MinecraftClient.getInstance().getSession().getUsername(), module)) configured.add(name);
            }
            module.state = true;
            bus.register(module);
            try {
                module.activate();
            } catch (Throwable error) {
                LoggerUtil.error("[Bots] " + name + " failed to start", error);
            }
        } else if (module != null && module.state) {
            module.state = false;
            try {
                module.deactivate();
            } catch (Throwable error) {
                LoggerUtil.error("[Bots] " + name + " failed to stop", error);
            }
            bus.unregister(module);
        }
    }

    private void copySettings(String name, Module target) {
        Module source = Main.getInstance().getModuleRepository().modules().stream()
                .filter(module -> module.getName().equals(name) && module.getClass() == target.getClass())
                .findFirst().orElse(null);
        if (source == null) return;
        for (Setting from : source.settings()) {
            Setting to = target.get(from.getName());
            if (to == null || to.getClass() != from.getClass()) continue;
            if (from instanceof BooleanSetting value) ((BooleanSetting) to).setValue(value.isValue());
            else if (from instanceof ValueSetting value) ((ValueSetting) to).setValue(value.getValue());
            else if (from instanceof TextSetting value) ((TextSetting) to).setText(value.getText());
            else if (from instanceof SelectSetting value) ((SelectSetting) to).selected(value.getSelected());
            else if (from instanceof MultiSelectSetting value) ((MultiSelectSetting) to).setSelected(new java.util.ArrayList<>(value.getSelected()));
        }
    }

    Module module(String name, boolean editing) {
        Module module = modules.get(name);
        if (module == null && MODULES.containsKey(name)) {
            module = MODULES.get(name).get();
            copySettings(name, module);
            BotPreferences.applyModule(MinecraftClient.getInstance().getSession().getUsername(), module);
            modules.put(name, module);
        }
        if (editing && module != null) configured.add(name);
        return module;
    }

    Object baritone() {
        if (nav == null) nav = NavigationManager.emptySession();
        return this;
    }

    boolean hasBaritone() {
        return nav != null;
    }

    NavigationManager.Session navSession() {
        if (nav == null) nav = NavigationManager.emptySession();
        return nav;
    }

    void setNavSession(NavigationManager.Session session) {
        nav = session;
    }

    void preTick(boolean inWorld) {
        if (nav == null || !inWorld) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        NavigationManager manager = NavigationManager.getInstance();
        manager.onTick();
        if (mc.player == null) return;
        if (manager.getCurrentTask() == null) {
            if (mc.player.input == navInput) mc.player.input = new Input();
            return;
        }
        navInput.next = manager.applyInput(PlayerInput.DEFAULT);
        mc.player.input = navInput;
    }

    static Object clientBaritone() {
        return NavigationManager.getInstance();
    }

    static Object takeGoal(Object holder) {
        NavigationManager.Session session;
        if (holder instanceof BotBrain brain) {
            session = brain.navSession();
            brain.nav = NavigationManager.emptySession();
        } else if (holder instanceof NavigationManager manager) {
            session = manager.exchangeSession(NavigationManager.emptySession());
        } else {
            return null;
        }
        return session.task() != null ? session : null;
    }

    static void resumeGoal(Object holder, Object goal) {
        if (!(goal instanceof NavigationManager.Session session)) return;
        if (holder instanceof BotBrain brain) brain.nav = session;
        else if (holder instanceof NavigationManager manager) manager.exchangeSession(session);
    }

    void shutdown() {
        for (String name : List.copyOf(modules.keySet())) setModule(name, false);
        if (nav != null && nav.task() != null) {
            try {
                nav.task().onStop();
            } catch (Throwable ignored) {
            }
        }
        nav = null;
    }

    private static final class NavInput extends Input {
        PlayerInput next = PlayerInput.DEFAULT;

        @Override
        public void tick() {
            playerInput = next;
            float forward = next.forward() == next.backward() ? 0.0F : next.forward() ? 1.0F : -1.0F;
            float strafe = next.left() == next.right() ? 0.0F : next.left() ? 1.0F : -1.0F;
            movementVector = new Vec2f(strafe, forward).normalize();
        }
    }
}
