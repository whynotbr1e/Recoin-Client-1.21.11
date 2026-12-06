package celestial;

import celestial.core.ConfigManager;
import celestial.core.FriendManager;
import celestial.core.Module;
import celestial.core.ModuleManager;
import celestial.core.StaffManager;
import celestial.core.ThemeManager;
import celestial.event.EventBus;
import celestial.event.Events;
import celestial.modules.render.ArrayListHud;
import celestial.modules.render.Hud;
import celestial.modules.render.Notifications;
import celestial.render.ClickGuiScreen;
import celestial.render.HudManager;
import celestial.render.ShaderManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public final class CelestialClient implements ClientModInitializer {
    public static CelestialClient INSTANCE;

    public EventBus eventBus;
    public ThemeManager themeManager;
    public ShaderManager shaderManager;
    public celestial.render.BlurShader blurShader;
    public celestial.core.CommandManager commandManager;
    public FriendManager friendManager;
    public StaffManager staffManager;
    public celestial.core.TpsTracker tpsTracker;
    public HudManager hudManager;
    public ModuleManager moduleManager;
    public ConfigManager configManager;
    public ClickGuiScreen clickGui;

    @Override
    public void onInitializeClient() {
        INSTANCE = this;
        eventBus = new EventBus();
        themeManager = new ThemeManager();
        shaderManager = new ShaderManager();
        blurShader = new celestial.render.BlurShader();
        commandManager = new celestial.core.CommandManager();
        friendManager = new FriendManager();
        staffManager = new StaffManager();
        tpsTracker = new celestial.core.TpsTracker();
        eventBus.register(tpsTracker);
        hudManager = new HudManager();
        moduleManager = new ModuleManager();
        configManager = new ConfigManager();
        clickGui = new ClickGuiScreen();

        Hud hud = moduleManager.get(Hud.class);
        if (hud != null) {
            hud.registerWidgets();
        }

        if (!configManager.load("default")) {
            if (hud != null) hud.setEnabled(true, false);
            ArrayListHud al = moduleManager.get(ArrayListHud.class);
            if (al != null) al.setEnabled(true, false);
            Notifications notif = moduleManager.get(Notifications.class);
            if (notif != null) notif.setEnabled(true, false);
            configManager.save("default");
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> eventBus.post(new Events.Tick()));

        WorldRenderEvents.LAST.register(context -> eventBus.post(new Events.Render3D(context)));

        HudRenderCallback.EVENT.register((matrices, tickDelta) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.world == null || mc.options.hudHidden) return;
            int w = mc.getWindow().getScaledWidth();
            int h = mc.getWindow().getScaledHeight();
            hudManager.renderAll(matrices, tickDelta);
            eventBus.post(new Events.Render2D(matrices, tickDelta, w, h));
        });
    }

    public boolean handleKey(int key, int action, boolean mouse) {
        MinecraftClient mc = MinecraftClient.getInstance();
        eventBus.post(new Events.Key(key, action, mouse));
        if (action != GLFW.GLFW_PRESS || mc.currentScreen != null) return false;

        if (!mouse && key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            mc.openScreen(clickGui);
            return true;
        }

        int code = mouse ? -(key + 1) : key;
        if (code == GLFW.GLFW_KEY_UNKNOWN || code == 0) return false;
        for (Module m : moduleManager.getAll()) {
            if (m.getKey() == code) {
                m.toggle();
            }
        }
        return false;
    }
}
