package ru.recoin.common.util.render;

import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.Pointer;

import java.lang.reflect.Method;

public final class WindowsTitleBar {
    private static boolean applied = false;
    private static long attemptedHandle = 0L;

    private WindowsTitleBar() {}

    public static void applyDarkTitleBar(long windowHandle) {
        if (windowHandle == 0L || attemptedHandle == windowHandle) return;
        attemptedHandle = windowHandle;
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) return;

        try {
            long hwnd = 0L;
            try {
                Class<?> nativeWin32 = Class.forName("org.lwjgl.glfw.GLFWNativeWin32");
                Method method = nativeWin32.getMethod("glfwGetWin32Window", long.class);
                Object result = method.invoke(null, windowHandle);
                if (result instanceof Long l) {
                    hwnd = l;
                }
            } catch (Throwable ignored) {
            }

            if (hwnd == 0L) {
                try {
                    Class<?> user32 = Class.forName("com.sun.jna.platform.win32.User32");
                    Object instance = user32.getField("INSTANCE").get(null);
                    Method getForeground = user32.getMethod("GetForegroundWindow");
                    Object fg = getForeground.invoke(instance);
                    if (fg != null) {
                        Method getPointer = fg.getClass().getMethod("getPointer");
                        Object ptr = getPointer.invoke(fg);
                        if (ptr instanceof Pointer p) {
                            hwnd = Pointer.nativeValue(p);
                        }
                    }
                } catch (Throwable ignored) {
                }
            }

            if (hwnd == 0L) return;

            Function dwmSetWindowAttribute = Function.getFunction("dwmapi", "DwmSetWindowAttribute");
            if (dwmSetWindowAttribute != null) {
                Pointer hwndPtr = new Pointer(hwnd);
                Memory pv = new Memory(4);

                pv.setInt(0, 1);
                dwmSetWindowAttribute.invokeInt(new Object[]{hwndPtr, 20, pv, 4});
                dwmSetWindowAttribute.invokeInt(new Object[]{hwndPtr, 19, pv, 4});

                pv.setInt(0, 0x00000000);
                dwmSetWindowAttribute.invokeInt(new Object[]{hwndPtr, 35, pv, 4});

                pv.setInt(0, 0x00FFFFFF);
                dwmSetWindowAttribute.invokeInt(new Object[]{hwndPtr, 36, pv, 4});
                applied = true;
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isApplied() {
        return applied;
    }
}
