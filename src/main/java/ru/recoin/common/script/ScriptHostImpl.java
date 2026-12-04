package ru.recoin.common.script;

import hex.script.api.Clipboard;
import hex.script.api.ModuleInfo;
import hex.script.api.Notifications;
import hex.script.api.ScriptHost;
import hex.script.api.ScriptServices;
import hex.script.api.Storage;
import hex.script.api.Tasks;
import lombok.Getter;
import lombok.experimental.Accessors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import ru.recoin.api.feature.module.Module;
import ru.recoin.common.script.adapter.ScriptAssets;
import ru.recoin.common.script.adapter.ScriptClient;
import ru.recoin.common.script.adapter.ScriptCombat;
import ru.recoin.common.script.adapter.ScriptContainer;
import ru.recoin.common.script.adapter.ScriptEffects;
import ru.recoin.common.script.adapter.ScriptEntities;
import ru.recoin.common.script.adapter.ScriptGpu;
import ru.recoin.common.script.adapter.ScriptKeys;
import ru.recoin.common.script.adapter.ScriptPackets;
import ru.recoin.common.script.adapter.ScriptRender2D;
import ru.recoin.common.script.adapter.ScriptRender3D;
import ru.recoin.common.script.adapter.ScriptScoreboard;
import ru.recoin.common.script.adapter.ScriptSlots;
import ru.recoin.common.script.adapter.ScriptSocial;
import ru.recoin.common.script.adapter.ScriptTab;
import ru.recoin.common.script.adapter.ScriptWorld;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.core.Main;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Getter
@Accessors(fluent = true)
public final class ScriptHostImpl {
    public static final int API_VERSION = 30;
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private final ScriptEvents events;
    private final ScriptHooks hooks = new ScriptHooks();
    private final ScriptAssets assets = new ScriptAssets();
    private final ScriptGpu gpu = new ScriptGpu();
    private final ScriptRender2D render2D = new ScriptRender2D(assets);
    private final ScriptRender3D render3D = new ScriptRender3D(gpu);
    private final ScriptEntities entities = new ScriptEntities();
    private final ScriptWorld world = new ScriptWorld(entities.entities());
    private final ScriptContainer container = new ScriptContainer();
    private final ScriptClient client = new ScriptClient();
    private final ScriptTab tab = new ScriptTab();
    private final ScriptScoreboard scoreboard = new ScriptScoreboard();
    private final ScriptEffects effects = new ScriptEffects();
    private final ScriptSlots slots = new ScriptSlots();
    private final ScriptSocial social = new ScriptSocial();
    private final ScriptCombat combat = new ScriptCombat();
    private final ScriptKeys keys = new ScriptKeys();
    private final ScriptPackets packets = new ScriptPackets();

    private final Map<Object, Map<String, Storage>> storages = new HashMap<>();
    private final Map<Object, Tasks> tasks = new HashMap<>();
    private final Map<Object, Clipboard> clipboards = new HashMap<>();
    private final Set<Object> clipboardWarned = new HashSet<>();
    private final Notifications notifications = new Notifications(this::notify);
    private ModuleInfo[] moduleInfos = new ModuleInfo[0];
    private boolean modulesDirty = true;

    private final ScriptServices services;
    private final ScriptHost host;

    ScriptHostImpl(ScriptEvents events) {
        this.events = events;
        this.services = new ScriptServices(
                this::storage, this::tasks, assets::assets, this::clipboard, () -> notifications, ScriptCommands::register,
                gpu::shaders, combat::rotations, combat::interaction, combat::prediction, social::waypoints, social::party, gpu::gpu,
                world::world, world::player, world::inventory, effects::sounds, effects::particles, client::info, assets::registry,
                container::container, tab::tab, scoreboard::scoreboard, entities::entities, packets::packets, keys::keys, keys::control,
                slots::slots, ScriptLog.INSTANCE::chat, ScriptLog.INSTANCE::log, gpu::worldgen);
        this.host = new ScriptHost(() -> API_VERSION, this::chat, render2D::render, events::subscribe, events::subscribe,
                events::unsubscribe, this::unsubscribeAll, events::names, ScriptEntities::target, this::modules, () -> services,
                hooks::hook, hooks::fire, hooks::listening);
    }

    private void chat(String message) {
        if (message == null || mc.player == null) return;
        mc.inGameHud.getChatHud().addMessage(ru.recoin.common.QuickLogger.clientMessage(Text.literal(message)));
    }

    void unsubscribeAll(Object owner) {
        events.unsubscribeAll(owner);
        hooks.remove(owner);
    }

    void invalidateModules() {
        modulesDirty = true;
    }

    private ModuleInfo[] modules() {
        if (!modulesDirty || Main.getInstance() == null) return moduleInfos;
        modulesDirty = false;
        List<Module> list = Main.getInstance().getModuleProvider().getModules();
        if (moduleInfos.length != list.size()) moduleInfos = new ModuleInfo[list.size()];
        for (int i = 0; i < list.size(); i++) {
            Module module = list.get(i);
            ModuleInfo info = moduleInfos[i];
            if (info == null) moduleInfos[i] = info = new ModuleInfo();
            int key = module.getKey();
            info.set(module.getName(), key < 0 ? "" : StringUtil.getBindName(key), module.getCategory().getReadableName(), module.isState(),
                    key >= 0, module.getAnimation().getOutput().floatValue());
        }
        return moduleInfos;
    }

    private void notify(String message, long millis, int kind) {
        if (message == null || message.isEmpty()) return;
        try {
            ru.recoin.implement.features.draggables.Notifications.getInstance().addList(message, Math.max(250L, millis));
        } catch (Throwable e) {
            chat(message);
        }
    }

    private Storage createStorage(Object owner, String name) {
        ScriptStorageFile file = new ScriptStorageFile(ScriptSettingsStore.owner(owner), name);
        return new Storage(name, file::get, file::put, file::keys, file::save, file::clear);
    }

    private Storage storage(Object owner, String name) {
        String clean = ScriptPaths.safeName(name);
        return storages.computeIfAbsent(owner, key -> new HashMap<>()).computeIfAbsent(clean, key -> createStorage(owner, key));
    }

    private Tasks tasks(Object owner) {
        return tasks.computeIfAbsent(owner, key -> new Tasks(
                (delay, period, times, body) -> ScriptTasks.schedule(key, delay, period, times, body),
                id -> ScriptTasks.cancel(key, id),
                () -> ScriptTasks.cancelAll(key)));
    }

    private Clipboard clipboard(Object owner) {
        return clipboards.computeIfAbsent(owner, key -> new Clipboard(() -> readClipboard(key), this::writeClipboard));
    }

    private String readClipboard(Object owner) {
        if (clipboardWarned.add(owner)) ScriptLog.INSTANCE.warn(owner, "читает системный буфер обмена");
        try {
            return mc.keyboard.getClipboard();
        } catch (Throwable e) {
            return "";
        }
    }

    private void writeClipboard(String text) {
        try {
            mc.keyboard.setClipboard(text);
        } catch (Throwable ignored) {
        }
    }

    void tickServices() {
        slots.tick();
        social.tick();
        scoreboard.invalidate();
    }

    void saveStorages() {
        for (Map<String, Storage> map : storages.values()) {
            for (Storage storage : map.values()) storage.save();
        }
    }

    void forget(Object owner) {
        ScriptCommands.remove(owner);
        slots.forget(owner);
        clipboards.remove(owner);
        clipboardWarned.remove(owner);
        ScriptLog.INSTANCE.forget(owner);
        Map<String, Storage> map = storages.remove(owner);
        if (map != null) for (Storage storage : map.values()) storage.save();
        tasks.remove(owner);
    }

    void release(Object owner) {
        slots.forget(owner);
    }
}
