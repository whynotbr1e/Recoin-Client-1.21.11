package ru.recoin.api.feature.module;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventManager;
import ru.recoin.api.feature.module.setting.SettingRepository;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.sound.SoundManager;
import ru.recoin.common.QuickImports;
import ru.recoin.core.Main;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.misc.Sounds;
import ru.recoin.implement.features.modules.misc.Unhook;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Module extends SettingRepository implements QuickImports {
    String name;
    String visibleName;
    ModuleCategory category;
    Animation animation = new DecelerateAnimation().setMs(150).setValue(1);

    @NonFinal
    int key = GLFW.GLFW_KEY_UNKNOWN, type = 1;
    @NonFinal
    public boolean state;

    public Module(String name, ModuleCategory category) {
        this(name, name, category);
    }

    public Module(String name, String visibleName, ModuleCategory category) {
        this.name = name;
        this.visibleName = visibleName;
        this.category = category;
        initializeAnimationState();
    }

    private void initializeAnimationState() {
        animation.setDirection(Direction.BACKWARDS);
        animation.complete();
    }

    public void switchState() {
        setState(!state);
    }

    public void setState(boolean state) {
        if (state && Unhook.blocksModuleEnable()) return;
        animation.setDirection(state ? Direction.FORWARDS : Direction.BACKWARDS);
        if (state != this.state) {
            this.state = state;
            handleStateChange();
        }
    }

    private void handleStateChange() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && client.world != null) {
            if (!Unhook.isHidden()) {
                Notifications.getInstance().queueModuleSwitch(
                        visibleName,
                        ru.recoin.implement.features.draggables.HudStyle.categoryIcon(category),
                        state,
                        (this instanceof Sounds || SoundManager.moduleSoundsEnabled())
                                ? SoundManager.moduleToggle(state) : null
                );
                if (this instanceof Sounds || SoundManager.moduleSoundsEnabled()) {
                    SoundManager.playModuleToggleWave(state);
                }
            }
            if (state) {
                activate();
            } else {
                deactivate();
            }
        }
        toggleSilent(state);
    }

    private void toggleSilent(boolean activate) {
        EventManager eventManager = Main.getInstance().getEventManager();
        if (activate) eventManager.register(this);
        else eventManager.unregister(this);
    }

    public void activate() {
    }

    public void deactivate() {
        clearWorldState();
    }

    /** Drop transient state when the client replaces or unloads its world. */
    public void clearWorldState() {
    }
}
