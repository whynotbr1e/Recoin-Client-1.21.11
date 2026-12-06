package ru.recoin.implement.features.modules.misc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.features.draggables.Notifications;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.misc.unhook.UnhookSession;

public final class Unhook extends Module {
    private static final UnhookSession<Module> SESSION = new UnhookSession<>(Module::isState,
            module -> module.setState(false), module -> module.setState(true));
    private static Unhook instance;
    private final TextSetting restoreWord = new TextSetting("Слово восстановления",
            "Введи это слово в чат, чтобы вернуть Recoin. По умолчанию: recoin")
            .setText("recoin").setMin(1).setMax(64);
    private final BindSetting restoreKey = new BindSetting("Клавиша восстановления",
            "Возвращает Recoin даже в главном меню. По умолчанию: Home")
            .setKey(GLFW.GLFW_KEY_HOME);
    private String activeWord = "recoin";
    private int activeKey = GLFW.GLFW_KEY_HOME;

    public Unhook() {
        super("Unhook", "Unhook", ModuleCategory.MISC);
        setup(restoreWord, restoreKey);
        instance = this;
    }

    public static boolean isHidden() {
        return SESSION.isHidden();
    }

    public static boolean blocksModuleEnable() {
        return SESSION.isPaused();
    }

    public static boolean persistedState(Module module) {
        return SESSION.persistedState(module);
    }

    public static boolean isClientScreen(Screen screen) {
        return screen instanceof ru.recoin.implement.screens.RecoinScreen;
    }

    @Override
    public void setState(boolean enabled) {
        if (enabled) {
            if (mc.isOnThread()) hide();
            else mc.execute(this::hide);
        }
    }

    private void hide() {
        if (SelfDestruct.isLocked() || Main.getInstance() == null) return;
        String word = restoreWord.getText();
        activeWord = word == null || word.isBlank() ? "recoin" : word.strip();
        activeKey = restoreKey.getKey() > 0 ? restoreKey.getKey() : GLFW.GLFW_KEY_HOME;
        try {
            SESSION.pause(Main.getInstance().getModuleRepository().modules());
            clearEffects();
            Screen screen = mc.currentScreen;
            if (isClientScreen(screen)) mc.setScreen(mc.world == null ? new TitleScreen() : null);
            if (Main.getInstance().getDiscordManager() != null) {
                Main.getInstance().getDiscordManager().setPaused(true);
            }
        } catch (RuntimeException error) {
            restore();
            LoggerUtil.error("Unable to pause Recoin", error);
        }
    }

    public static boolean handleRestoreMessage(String message) {
        if (!SESSION.isPaused() || instance == null || message == null
                || !message.strip().equalsIgnoreCase(instance.activeWord)) return false;
        restore();
        return true;
    }

    public static boolean handleRestoreKey(int key, int action) {
        if (!SESSION.isPaused() || instance == null || key != instance.activeKey) return false;
        if (action == GLFW.GLFW_PRESS) restore();
        return true;
    }

    public static void tick(MinecraftClient client) {
        if (SESSION.isPaused() && isClientScreen(client.currentScreen)) {
            client.setScreen(client.world == null ? new TitleScreen() : null);
        }
    }

    public static void restore() {
        if (!SESSION.isPaused()) return;
        try {
            SESSION.restore();
        } catch (RuntimeException error) {
            LoggerUtil.error("Unable to restore every Recoin module", error);
        } finally {
            Notifications.getInstance().clear();
            Main main = Main.getInstance();
            if (main != null && main.getDiscordManager() != null) main.getDiscordManager().setPaused(false);
            if (mc.currentScreen instanceof TitleScreen) mc.setScreen(new TitleScreen());
        }
    }

    private void clearEffects() {
        RotationController.INSTANCE.clear();
        if (mc.player != null) RotationController.INSTANCE.setRotation(null);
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
}
