package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.gui.screen.Screen;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.events.chat.ChatEvent;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.ArrayList;
import java.util.List;

public class SelfDestruct extends Module {
    private static boolean locked;
    private final TextSetting restorePhrase = new TextSetting("Restore Word", "Word used to restore the client")
            .setText("rake").setMin(1).setMax(32);
    private final List<Module> cachedModules = new ArrayList<>();
    private boolean hudWasEnabled;
    private boolean selfDestructActive;

    public SelfDestruct() {
        super("SelfDestruct", "Self Destruct", ModuleCategory.MISC);
        setup(restorePhrase);
    }

    public static boolean isLocked() {
        return locked || Unhook.isHidden();
    }

    @Override
    public void activate() {
        if (selfDestructActive) {
            return;
        }

        cachedModules.clear();
        selfDestructActive = true;
        locked = true;

        Screen current = mc.currentScreen;
        if (current != null) {
            mc.setScreen(null);
        }

        RotationController.INSTANCE.clear();
        RotationController.INSTANCE.setRotation(null);

        Hud hud = Main.getInstance().getModuleProvider().get(Hud.class);
        hudWasEnabled = hud != null && hud.isState();
        if (hud != null && hudWasEnabled) {
            hud.setState(false);
        }

        List<Module> modules = new ArrayList<>(Main.getInstance().getModuleRepository().modules());
        for (Module module : modules) {
            if (module != this && module.isState()) {
                cachedModules.add(module);
                module.setState(false);
            }
        }

        Notifications.getInstance().clear();

        Render3DUtil.TEXTURE.clear();
        Render3DUtil.TEXTURE_DEPTH.clear();
        Render3DUtil.LINE.clear();
        Render3DUtil.LINE_DEPTH.clear();
        Render3DUtil.QUAD.clear();
        Render3DUtil.QUAD_DEPTH.clear();
        Main.getInstance().getBoxESPRepository().entities.clear();
        Main.getInstance().getBoxESPRepository().blocks.clear();
    }

    @EventHandler
    public void onChat(ChatEvent e) {
        if (!selfDestructActive) {
            return;
        }

        if (!e.getMessage().trim().equalsIgnoreCase(restorePhrase.getText().trim())) {
            return;
        }

        e.cancel();
        restoreState();
    }

    private void restoreState() {
        RotationController.INSTANCE.clear();
        RotationController.INSTANCE.setRotation(null);

        for (Module module : new ArrayList<>(cachedModules)) {
            if (!module.isState()) {
                module.setState(true);
            }
        }
        cachedModules.clear();

        Hud hud = Main.getInstance().getModuleProvider().get(Hud.class);
        if (hud != null && hudWasEnabled && !hud.isState()) {
            hud.setState(true);
        }

        selfDestructActive = false;
        hudWasEnabled = false;
        locked = false;
        setState(false);
    }
}
