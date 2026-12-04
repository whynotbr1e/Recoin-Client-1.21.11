package ru.recoin.implement.features.modules.render.tv;

import net.minecraft.client.input.KeyInput;
import org.cef.browser.CefBrowser;
import org.lwjgl.glfw.GLFW;
import sun.misc.Unsafe;

import java.awt.Canvas;
import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class TVKeyEvents {
    private static final Component SOURCE = new Canvas();
    private static final Unsafe UNSAFE = unsafe();
    private static final long SCANCODE_OFFSET = scancodeOffset();
    private static final Method SEND_KEY_EVENT = sendKeyEventMethod();

    private TVKeyEvents() {
    }

    static boolean send(CefBrowser browser, KeyInput input, boolean pressed) {
        if (UNSAFE == null || SCANCODE_OFFSET < 0L || SEND_KEY_EVENT == null) return false;
        long scancode = input.scancode() & 0xFFL;
        if (scancode == 0L) return false;
        KeyEvent event = new KeyEvent(SOURCE, pressed ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), modifiers(input.modifiers()), KeyEvent.VK_UNDEFINED, KeyEvent.CHAR_UNDEFINED);
        UNSAFE.putLong(event, SCANCODE_OFFSET, scancode);
        try {
            SEND_KEY_EVENT.invoke(browser, event);
            return true;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    private static int modifiers(int glfw) {
        int result = 0;
        if ((glfw & GLFW.GLFW_MOD_SHIFT) != 0) result |= InputEvent.SHIFT_DOWN_MASK;
        if ((glfw & GLFW.GLFW_MOD_CONTROL) != 0) result |= InputEvent.CTRL_DOWN_MASK;
        if ((glfw & GLFW.GLFW_MOD_ALT) != 0) result |= InputEvent.ALT_DOWN_MASK;
        if ((glfw & GLFW.GLFW_MOD_SUPER) != 0) result |= InputEvent.META_DOWN_MASK;
        return result;
    }

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    @SuppressWarnings("deprecation")
    private static long scancodeOffset() {
        if (UNSAFE == null) return -1L;
        try {
            return UNSAFE.objectFieldOffset(KeyEvent.class.getDeclaredField("scancode"));
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return -1L;
        }
    }

    private static Method sendKeyEventMethod() {
        for (Class<?> type = CefBrowser.class; type != null; type = type.getSuperclass()) {
            try {
                Method method = type.getDeclaredMethod("sendKeyEvent", KeyEvent.class);
                method.setAccessible(true);
                return method;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        try {
            Method method = Class.forName("org.cef.browser.CefBrowser_N").getDeclaredMethod("sendKeyEvent", KeyEvent.class);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
