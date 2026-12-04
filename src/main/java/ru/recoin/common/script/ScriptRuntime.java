package ru.recoin.common.script;

import hex.script.api.Bridge;
import hex.script.api.Point;
import hex.script.api.Script;
import hex.script.api.event.ChatEvent;
import hex.script.api.event.KeyEvent;
import hex.script.api.event.MouseEvent;
import hex.script.api.event.ScreenEvent;
import hex.script.api.event.ScrollEvent;
import hex.script.api.event.TickEvent;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.events.callables.EventCancellable;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.event.types.Priority;
import ru.recoin.api.feature.module.Module;
import ru.recoin.common.script.adapter.ScriptClient;
import ru.recoin.common.script.adapter.ScriptItems;
import ru.recoin.common.script.adapter.ScriptPackets;
import ru.recoin.common.script.adapter.ScriptTexts;
import ru.recoin.common.script.mcp.McpServer;
import ru.recoin.core.Main;
import ru.recoin.implement.events.block.BlockBreakingEvent;
import ru.recoin.implement.events.block.BlockUpdateEvent;
import ru.recoin.implement.events.block.PlaceBlockEvent;
import ru.recoin.implement.events.container.SetScreenEvent;
import ru.recoin.implement.events.item.ClickSlotEvent;
import ru.recoin.implement.events.item.UsingItemEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.GlobalTickEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.JumpEvent;
import ru.recoin.implement.events.player.MotionEvent;
import ru.recoin.implement.events.player.MoveEvent;
import ru.recoin.implement.events.player.PostTickEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public enum ScriptRuntime {
    INSTANCE;

    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private final ScriptEvents events = new ScriptEvents();
    private final ScriptHostImpl host = new ScriptHostImpl(events);
    private final ScriptLoader loader = new ScriptLoader();
    private final List<LoadedScript> scripts = new ArrayList<>();
    private final Map<Module, Boolean> moduleStates = new HashMap<>();
    private final Map<LoadedScript, String> snapshots = new HashMap<>();
    private int saveTicks;
    private int generation;
    private final MouseEvent mouseEvent = new MouseEvent();
    private final ScrollEvent scrollEvent = new ScrollEvent();
    private final KeyEvent keyEvent = new KeyEvent();
    private final ScreenEvent screenEvent = new ScreenEvent();
    private final TickEvent tickEvent = new TickEvent();
    private final ChatEvent chatEvent = new ChatEvent();
    private Text chatText;
    private boolean initialized;
    private boolean unloading;
    private boolean inChat;
    private int active;
    private int lastSlot = -1;
    private String sdk = "не распаковывался";

    public ScriptEvents events() {
        return events;
    }

    public ScriptHostImpl host() {
        return host;
    }

    public ScriptLoader loader() {
        return loader;
    }

    public List<LoadedScript> scripts() {
        return scripts;
    }

    public int activeCount() {
        return active;
    }

    public String sdk() {
        return sdk;
    }

    public void init() {
        if (initialized) return;
        initialized = true;
        Bridge.install(host.host());
        sdk = ScriptApiExporter.export();
        Main.getInstance().getEventManager().register(this);
        Main.getInstance().getEventManager().register(host.keys());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> shutdown());
        reload();
        McpServer.INSTANCE.init();
    }

    public void shutdown() {
        McpServer.INSTANCE.stop();
        unloading = true;
        try {
            for (LoadedScript script : scripts) {
                disable(script);
                ScriptSettingsStore.save(script.getScript());
            }
            host.saveStorages();
        } finally {
            unloading = false;
        }
    }

    private void autosave() {
        if (++saveTicks < 40) return;
        saveTicks = 0;
        for (LoadedScript script : scripts) {
            StringBuilder snapshot = new StringBuilder();
            for (hex.script.api.Setting<?> setting : ScriptSettingsStore.settings(script.getScript())) {
                try {
                    snapshot.append(setting.id()).append('=').append(setting.write()).append('\n');
                } catch (Throwable ignored) {
                }
            }
            String value = snapshot.toString();
            String previous = snapshots.put(script, value);
            if (previous != null && !previous.equals(value)) ScriptSettingsStore.save(script.getScript());
        }
    }

    public int generation() {
        return generation;
    }

    public int reload() {
        generation++;
        unload();
        List<LoadedScript> loaded = loader.load();
        for (LoadedScript script : loaded) {
            ScriptSettingsStore.load(script.getScript());
            scripts.add(script);
        }
        createModules();
        for (String error : loader.errors()) ScriptLog.INSTANCE.client(ScriptLog.WARN, "[script] " + error);
        ScriptLog.INSTANCE.quiet(ScriptLog.INFO, "[script] загружено скриптов: " + scripts.size());
        return scripts.size();
    }

    private void unload() {
        unloading = true;
        try {
            for (int i = scripts.size() - 1; i >= 0; i--) {
                LoadedScript script = scripts.get(i);
                disable(script);
                ScriptSettingsStore.save(script.getScript());
                host.forget(script.getScript());
                removeModule(script.getModule());
                script.setModule(null);
            }
            scripts.clear();
            snapshots.clear();
            host.saveStorages();
            host.assets().reset();
            host.gpu().clear();
            loader.close();
            active = 0;
        } finally {
            unloading = false;
        }
    }

    private void createModules() {
        if (Main.getInstance() == null) return;
        for (LoadedScript script : scripts) {
            String name = uniqueName(script.getName());
            ScriptModule module = new ScriptModule(script, name);
            script.setModule(module);
            Main.getInstance().getModuleRepository().modules().add(module);
            Main.getInstance().getModuleProvider().getNameMap().put(name.toLowerCase(Locale.ROOT), module);
            if (ScriptSettingsStore.enabled(script.getScript())) module.setState(true);
        }
        host.invalidateModules();
    }

    private String uniqueName(String base) {
        String name = base;
        int index = 2;
        while (Main.getInstance().getModuleProvider().get(name) != null) name = base + " " + index++;
        return name;
    }

    private void removeModule(ScriptModule module) {
        if (module == null || Main.getInstance() == null) return;
        Main.getInstance().getEventManager().unregister(module);
        Main.getInstance().getModuleRepository().modules().remove(module);
        Main.getInstance().getModuleProvider().getNameMap().remove(module.getName().toLowerCase(Locale.ROOT));
        moduleStates.remove(module);
    }

    public LoadedScript find(String name) {
        for (LoadedScript script : scripts) {
            if (script.getName().equalsIgnoreCase(name)) return script;
            if (script.getModule() != null && script.getModule().getName().equalsIgnoreCase(name)) return script;
        }
        return null;
    }

    public boolean toggle(LoadedScript script) {
        return script.isActive() ? disable(script) : enable(script);
    }

    public boolean enable(LoadedScript script) {
        if (script.isActive()) return true;
        script.setActive(true);
        active++;
        boolean ok = run(script, script.getScript()::activate);
        if (script.getModule() != null) script.getModule().mirror(script.isActive());
        if (!unloading) ScriptSettingsStore.saveEnabled(script.getScript(), script.isActive());
        return ok;
    }

    public boolean disable(LoadedScript script) {
        if (!script.isActive()) return true;
        script.setActive(false);
        active--;
        boolean ok = run(script, script.getScript()::deactivate);
        Script owner = script.getScript();
        host.unsubscribeAll(owner);
        ScriptTasks.cancelAll(owner);
        ScriptCommands.remove(owner);
        host.release(owner);
        ScriptSettingsStore.save(owner);
        if (script.getModule() != null) script.getModule().mirror(false);
        if (!unloading) ScriptSettingsStore.saveEnabled(owner, false);
        return ok;
    }

    public boolean set(LoadedScript script, String setting, String value) {
        hex.script.api.Setting<?> found = ScriptSettingsStore.find(script.getScript(), setting);
        if (found == null) return false;
        boolean changed = ScriptSettingsStore.apply(found, value);
        ScriptSettingsStore.save(script.getScript());
        return changed;
    }

    void crash(Object owner, Throwable error) {
        for (LoadedScript script : scripts) {
            if (script.getScript() == owner) {
                fail(script, error);
                return;
            }
        }
    }

    private boolean run(LoadedScript script, Runnable body) {
        ScriptJar previous = ScriptContext.enter(script.getScript());
        try {
            body.run();
            return true;
        } catch (Throwable e) {
            fail(script, e);
            return false;
        } finally {
            ScriptContext.leave(previous);
        }
    }

    private void fail(LoadedScript script, Throwable error) {
        if (script.isActive()) active--;
        script.fail();
        if (script.getModule() != null) script.getModule().mirror(false);
        host.unsubscribeAll(script.getScript());
        host.release(script.getScript());
        ScriptTasks.cancelAll(script.getScript());
        String message = error.getClass().getSimpleName() + (error.getMessage() == null ? "" : ": " + error.getMessage());
        ScriptLog.INSTANCE.client(ScriptLog.ERROR, "[script] " + script.getName() + " отключён — " + message);
    }

    private boolean fire(String name, EventCancellable source, Object payload, boolean cancellable) {
        if (active == 0 || !events.listening(name)) return false;
        return events.fire(name, source, payload, cancellable);
    }

    private Object entity(Object value) {
        return value instanceof Entity entity ? host.entities().of(entity) : null;
    }

    @EventHandler
    public void onTick(ru.recoin.implement.events.player.TickEvent event) {
        ScriptItems.tick();
        host.invalidateModules();
        for (LoadedScript script : scripts) {
            if (script.getModule() != null) script.getModule().sync();
        }
        host.tickServices();
        if (active == 0) return;
        ScriptTasks.run();
        for (LoadedScript script : scripts) {
            if (script.isActive()) run(script, script.getScript()::onTick);
        }
        fire("tick", null, null, false);
        if (events.listening(TickEvent.class)) events.fire(tickEvent, false);
        trackSlot();
        trackModules();
    }

    private void trackSlot() {
        if (mc.player == null) return;
        int slot = mc.player.getInventory().getSelectedSlot();
        if (slot != lastSlot) {
            boolean first = lastSlot < 0;
            lastSlot = slot;
            if (!first) fire("hotbarSelect", null, slot, false);
        }
    }

    private void trackModules() {
        if (!events.listening("toggleModule") || Main.getInstance() == null) return;
        for (Module module : Main.getInstance().getModuleProvider().getModules()) {
            Boolean previous = moduleStates.put(module, module.isState());
            if (previous != null && previous != module.isState()) fire("toggleModule", null, new Object[]{module.getName(), module.isState()}, false);
        }
    }

    @EventHandler
    public void onGlobalTick(GlobalTickEvent event) {
        autosave();
        if (loader.changed()) ScriptLog.INSTANCE.client(ScriptLog.INFO, "[script] джарники изменились, перезагружено скриптов: " + reload());
        fire("gameTick", null, null, false);
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (active == 0) return;
        fire("update", event, null, false);
        if (events.listening("input")) fire("input", event, input(event.getInput()), false);
    }

    @EventHandler
    public void onPostTick(PostTickEvent event) {
        if (active == 0 || mc.player == null || mc.player.input == null || !events.listening("postUpdate")) return;
        fire("postUpdate", null, input(mc.player.input.playerInput), false);
    }

    private Object[] input(PlayerInput input) {
        int forward = input.forward() ? 1 : input.backward() ? -1 : 0;
        int strafe = input.left() ? 1 : input.right() ? -1 : 0;
        return new Object[]{(float) forward, (float) strafe, input.jump(), input.sneak(), input.sprint()};
    }

    @EventHandler
    public void onMotion(MotionEvent event) {
        fire("motion", event, null, false);
    }

    @EventHandler
    public void onJump(JumpEvent event) {
        if (events.listening("jump")) fire("jump", event, entity(event.getPlayer()), false);
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.isPre() && events.listening("attack")) fire("attack", event, entity(event.getEntity()), true);
    }

    @EventHandler
    public void onMove(MoveEvent event) {
        fire("move", null, event.getMovement(), false);
    }

    @EventHandler
    public void onKey(ru.recoin.implement.events.keyboard.KeyEvent event) {
        if (event.type() != InputUtil.Type.KEYSYM) return;
        if (event.action() == 1 && event.screen() == null) {
            for (LoadedScript script : scripts) {
                if (script.isActive()) run(script, () -> ScriptSettingsStore.pressHotkeys(script.getScript(), event.key()));
            }
        }
        if (event.action() == 0) fire("keyRelease", null, event.key(), false);
        else if (event.action() == 1 && event.screen() == null) fire("key", null, event.key(), false);
    }

    @EventHandler
    public void onClickSlot(ClickSlotEvent event) {
        fire("clickSlot", event, new Object[]{event.getSlotId(), event.getButton(), event.getWindowId()}, true);
    }

    @EventHandler
    public void onUsingItem(UsingItemEvent event) {
        if (active == 0 || mc.player == null) return;
        if (event.getType() == EventType.PRE) fire("interactItem", event, null, true);
        else if (event.getType() == EventType.START && events.listening("useItem")) {
            fire("useItem", null, new Object[]{entity(mc.player), ScriptItems.of(mc.player.getActiveItem())}, false);
        }
    }

    @EventHandler
    public void onBlockBreaking(BlockBreakingEvent event) {
        fire("destroyBlock", null, new Object[]{event.blockPos(), event.direction()}, false);
    }

    @EventHandler
    public void onPlace(PlaceBlockEvent event) {
        fire("placeBlock", null, event.pos(), false);
    }

    @EventHandler
    public void onBlockUpdate(BlockUpdateEvent event) {
        if (active == 0 || !events.listening("newBlock")) return;
        fire("newBlock", null, new Object[]{event.pos(), event.state()}, false);
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        lastSlot = -1;
        fire("joinWorld", null, null, false);
    }

    @EventHandler
    public void onChatSend(ru.recoin.implement.events.chat.ChatEvent event) {
        fire("sendMessage", event, event.getMessage(), true);
    }

    @EventHandler
    public void onScreen(SetScreenEvent event) {
        if (active == 0 || !events.listening(ScreenEvent.class)) return;
        screenEvent.set(event.getScreen() != null);
        ScriptClient.screen(screenEvent.screen());
        events.fire(screenEvent, false);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (active == 0) return;
        boolean send = event.isSend();
        Object packet = event.getPacket();
        if (!send) incoming(event, packet);
        String name = send ? "packetSend" : "packetReceive";
        if (events.listening(name)) fire(name, event, ScriptPackets.info(packet, !send), true);
    }

    private void incoming(PacketEvent event, Object packet) {
        if (packet instanceof UpdateSelectedSlotS2CPacket slot) {
            fire("slotChange", event, slot.slot(), true);
        } else if (packet instanceof EntityStatusS2CPacket status && mc.world != null) {
            if (status.getStatus() == 3 && events.listening("death")) {
                fire("death", null, entity(status.getEntity(mc.world)), false);
            } else if (status.getStatus() == 35 && events.listening("useTotem")) {
                fire("useTotem", null, new Object[]{entity(status.getEntity(mc.world)), ScriptItems.of(new ItemStack(Items.TOTEM_OF_UNDYING))}, false);
            }
        } else if (packet instanceof EntityVelocityUpdateS2CPacket velocity && mc.world != null && events.listening("entityVelocity")) {
            Vec3d motion = velocity.getVelocity();
            fire("entityVelocity", null, new Object[]{entity(mc.world.getEntityById(velocity.getEntityId())), new Point(motion.x, motion.y, motion.z)}, false);
        }
    }

    @EventHandler
    public void onDraw(DrawEvent event) {
        if (active == 0 || event.getDrawContext() == null) return;
        host.invalidateModules();
        host.render2D().begin(event.getDrawContext());
        try {
            for (LoadedScript script : scripts) {
                if (script.isActive()) run(script, () -> script.getScript().onRender2D(host.render2D().render()));
            }
        } finally {
            host.render2D().end();
        }
    }

    @EventHandler(Priority.HIGHEST)
    public void onWorldRender(WorldRenderEvent event) {
        if (active == 0) return;
        host.render3D().begin(event.getPartialTicks());
        try {
            for (LoadedScript script : scripts) {
                if (script.isActive()) run(script, () -> script.getScript().onRender3D(host.render3D().render()));
            }
            if (events.listening("render3d")) {
                fire("render3d", null, new Object[]{event.getStack(), null, mc.gameRenderer.getCamera(), null}, false);
            }
        } finally {
            host.render3D().end();
        }
    }

    public boolean onMouse(int button, boolean pressed, double x, double y) {
        if (active == 0) return false;
        boolean cancelled = false;
        if (events.listening(MouseEvent.class)) {
            mouseEvent.set(button, pressed, x, y);
            ScriptClient.screen(mouseEvent.screen());
            cancelled = events.fire(mouseEvent, true);
        }
        return fire("mouse", null, new Object[]{button, pressed ? "press" : "release", x, y}, true) || cancelled;
    }

    public boolean onScroll(double horizontal, double vertical) {
        if (active == 0 || !events.listening(ScrollEvent.class)) return false;
        scrollEvent.set(vertical, horizontal);
        ScriptClient.screen(scrollEvent.screen());
        return events.fire(scrollEvent, true);
    }

    public boolean onKeyInput(int key, int scancode, int modifiers, boolean pressed) {
        if (active == 0 || !events.listening(KeyEvent.class)) return false;
        keyEvent.set(key, scancode, modifiers, pressed);
        ScriptClient.screen(keyEvent.screen());
        return events.fire(keyEvent, true);
    }

    public boolean onChatReceive(Text text, int source) {
        if (active == 0 || inChat || !mc.isOnThread()) return false;
        inChat = true;
        try {
            boolean cancelled = false;
            if (events.listening(ChatEvent.class)) {
                chatText = text;
                chatEvent.set(text == null ? "" : text.getString(), source, this::chatText);
                cancelled = events.fire(chatEvent, true);
                chatText = null;
            }
            if (events.listening("chatReceive")) cancelled = fire("chatReceive", null, text == null ? "" : text.getString(), true) || cancelled;
            return cancelled;
        } finally {
            inChat = false;
        }
    }

    private hex.script.api.Text chatText() {
        return ScriptTexts.toScript(chatText);
    }
}
