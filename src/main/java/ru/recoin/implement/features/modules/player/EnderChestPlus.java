package ru.recoin.implement.features.modules.player;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.text.TranslatableTextContent;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.container.CloseScreenEvent;
import ru.recoin.implement.events.container.SetScreenEvent;

import java.util.Locale;

public final class EnderChestPlus extends Module {
    private transient HandledScreen<?> retainedScreen;
    private transient ScreenHandler retainedHandler;

    public EnderChestPlus() {
        super("EnderChestPlus", "Ender-Chest Plus", ModuleCategory.PLAYER);
    }

    @Override
    public void activate() {
        clearRetainedScreen();
        if (mc.player != null) logDirect("Закройте эндер-сундук, затем нажмите E, чтобы открыть его снова");
    }

    @Override
    public void deactivate() {
        ScreenHandler handler = retainedHandler;
        clearRetainedScreen();
        if (mc.player != null && handler != null && mc.player.currentScreenHandler == handler) {
            mc.player.closeHandledScreen();
        }
    }

    @EventHandler
    public void onCloseScreen(CloseScreenEvent event) {
        if (AutoEC.isManagingInventory()) { clearRetainedScreen(); return; }
        if (!(event.getScreen() instanceof HandledScreen<?> screen) || !isEnderChest(screen)) return;
        retainedScreen = screen;
        retainedHandler = screen.getScreenHandler();
        mc.setScreen(null);
        event.cancel();
    }

    @EventHandler
    public void onSetScreen(SetScreenEvent event) {
        if (!(event.getScreen() instanceof InventoryScreen) || retainedScreen == null || retainedHandler == null) return;
        if (mc.player != null && mc.player.currentScreenHandler == retainedHandler) {
            event.setScreen(retainedScreen);
        } else {
            clearRetainedScreen();
        }
    }

    private boolean isEnderChest(HandledScreen<?> screen) {
        if (!(screen.getScreenHandler() instanceof GenericContainerScreenHandler handler) || handler.getRows() != 3) return false;
        if (screen.getTitle().getContent() instanceof TranslatableTextContent title
                && title.getKey().equals("container.enderchest")) return true;
        String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
        return title.contains("ender") || title.contains("эндер");
    }

    private void clearRetainedScreen() {
        retainedScreen = null;
        retainedHandler = null;
    }
}

