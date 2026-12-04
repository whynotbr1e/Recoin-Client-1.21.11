package ru.recoin.implement.events.keyboard;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import ru.recoin.api.event.events.Event;
import ru.recoin.common.QuickImports;

public record KeyEvent(Screen screen, InputUtil.Type type, int key, int action) implements Event, QuickImports {
    public boolean isKeyDown(int key) {
        return isKeyDown(key, mc.currentScreen == null);
    }

    public boolean isKeyDown(int key, boolean screen) {
        return matches(key) && action == 1 && screen;
    }

    public boolean isKeyReleased(int key) {
        return isKeyReleased(key, true);
    }

    public boolean isKeyReleased(int key, boolean screen) {
        return matches(key) && action == 0 && screen;
    }

    private boolean matches(int key) {
        InputUtil.Type expectedType = key >= 0 && key < 8
                ? InputUtil.Type.MOUSE
                : InputUtil.Type.KEYSYM;
        return type == expectedType && this.key == key;
    }
}
