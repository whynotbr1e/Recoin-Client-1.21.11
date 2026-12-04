package ru.recoin.common;

import com.google.gson.Gson;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.util.Window;
import ru.recoin.api.system.draw.DrawEngine;
import ru.recoin.api.system.draw.DrawEngineImpl;
import ru.recoin.api.system.shape.implement.*;
import ru.recoin.implement.screens.menu.components.implement.window.WindowManager;

import java.util.function.Supplier;

public interface QuickImports extends QuickLogger {
    MinecraftClient mc = MinecraftClient.getInstance();
    DynamicTickCounter tickCounter = new DynamicTickCounter();
    DynamicWindow window = new DynamicWindow();

    Supplier<Tessellator> tessellator = Tessellator::getInstance;
    DrawEngine drawEngine = new DrawEngineImpl();

    Rectangle rectangle = new Rectangle();
    Blur blur = new Blur();
    Arc arc = new Arc();
    Image image = new Image();

    Gson gson = new Gson();

    WindowManager windowManager = new WindowManager();

    final class DynamicTickCounter {
        public float getTickProgress(boolean ignoreFreeze) {
            RenderTickCounter counter = MinecraftClient.getInstance().getRenderTickCounter();
            return counter == null ? 0.0F : counter.getTickProgress(ignoreFreeze);
        }

        public float getDynamicDeltaTicks() {
            RenderTickCounter counter = MinecraftClient.getInstance().getRenderTickCounter();
            return counter == null ? 0.0F : counter.getDynamicDeltaTicks();
        }
    }

    final class DynamicWindow {
        private Window current() {
            return MinecraftClient.getInstance().getWindow();
        }

        public boolean isAvailable() {
            return current() != null;
        }

        public int getScaledWidth() {
            Window current = current();
            return current == null ? 0 : current.getScaledWidth();
        }

        public int getScaledHeight() {
            Window current = current();
            return current == null ? 0 : current.getScaledHeight();
        }

        public int getWidth() {
            Window current = current();
            return current == null ? 0 : current.getWidth();
        }

        public int getHeight() {
            Window current = current();
            return current == null ? 0 : current.getHeight();
        }

        public double getScaleFactor() {
            Window current = current();
            return current == null ? 1.0D : current.getScaleFactor();
        }

        public long getHandle() {
            Window current = current();
            return current == null ? 0L : current.getHandle();
        }
    }
}
