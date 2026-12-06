package celestial.core;

import celestial.CelestialClient;
import celestial.modules.render.Notifications;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    public final String name;
    public final String description;
    public final Category category;
    private boolean enabled;
    private int key = GLFW.GLFW_KEY_UNKNOWN;
    private final List<Setting<?>> settings = new ArrayList<>();
    public final AnimValue toggleAnim = new AnimValue(0f);
    public boolean expanded;

    protected Module(String name, String description, Category category) {
        this(name, description, category, GLFW.GLFW_KEY_UNKNOWN);
    }

    protected Module(String name, String description, Category category, int defaultKey) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.key = defaultKey;
    }

    protected <T extends Setting<?>> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    public List<Setting<?>> getSettings() {
        return settings;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        setEnabled(enabled, true);
    }

    public void setEnabled(boolean enabled, boolean notify) {
        if (this.enabled == enabled) return;
        this.enabled = enabled;
        this.toggleAnim.setTarget(enabled ? 1f : 0f);
        if (enabled) {
            CelestialClient.INSTANCE.eventBus.register(this);
            onEnable();
            if (notify) Notifications.push(name, "Модуль включён", Notifications.Type.SUCCESS);
        } else {
            CelestialClient.INSTANCE.eventBus.unregister(this);
            onDisable();
            if (notify) Notifications.push(name, "Модуль выключён", Notifications.Type.INFO);
        }
    }

    public void toggle() {
        setEnabled(!enabled, true);
    }

    public int getKey() {
        return key;
    }

    public void setKey(int key) {
        this.key = key;
    }

    public String getSuffix() {
        return "";
    }

    protected void onEnable() {}
    protected void onDisable() {}

    protected boolean nullCheck() {
        return mc.player == null || mc.world == null;
    }
}
