package ru.recoin.common.util.render;

import ru.recoin.common.util.render.LegacyRenderSystem;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.gui.ScreenRect;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.other.Pool;

import java.util.ArrayDeque;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ScissorManager implements QuickImports {
    Pool<Scissor> scissorPool = new Pool<>(Scissor::new);
    ArrayDeque<Scissor> scissorStack = new ArrayDeque<>();
    Vector3f pos = new Vector3f();
    Vector3f size = new Vector3f();

    public void push(Matrix4f matrix4f, float x, float y, float width, float height) {
        matrix4f.transformPosition(x, y, 0, pos);
        matrix4f.getScale(size).mul(width, height, 0);

        Scissor currentScissor = scissorPool.get();
        currentScissor.set(pos.x, pos.y, size.x, size.y);

        if (!scissorStack.isEmpty()) {
            currentScissor.intersect(scissorStack.peek());
        }

        scissorStack.push(currentScissor);
        setScissor(currentScissor);
    }

    public void pop() {
        if (!scissorStack.isEmpty()) {
            scissorPool.free(scissorStack.pop());
            if (scissorStack.isEmpty()) {
                LegacyRenderSystem.disableScissor();
            } else {
                setScissor(scissorStack.peek());
            }
        }
    }

    public ScreenRect currentScreenRect() {
        if (scissorStack.isEmpty()) {
            return null;
        }
        Scissor scissor = scissorStack.peek();
        if (scissor.rect == null) scissor.rect = new ScreenRect(scissor.x, scissor.y, scissor.width, scissor.height);
        return scissor.rect;
    }

    public boolean copyCurrentBounds(int[] bounds) {
        if (scissorStack.isEmpty()) {
            return false;
        }
        Scissor scissor = scissorStack.peek();
        bounds[0] = scissor.x;
        bounds[1] = scissor.y;
        bounds[2] = scissor.width;
        bounds[3] = scissor.height;
        return true;
    }

    private void setScissor(Scissor scissor) {
        int scaleFactor = (int) window.getScaleFactor();
        int x = scissor.x * scaleFactor;
        int y = window.getHeight() - (scissor.y * scaleFactor + scissor.height * scaleFactor);
        int width = scissor.width * scaleFactor;
        int height = scissor.height * scaleFactor;

        LegacyRenderSystem.enableScissor(x, y, width, height);
    }

    private static class Scissor {
        public int x, y;
        public int width, height;
        ScreenRect rect;

        public void set(double x, double y, double width, double height) {
            double right = x + width;
            double bottom = y + height;
            int leftPixel = Math.max(0, (int) Math.floor(Math.min(x, right)));
            int topPixel = Math.max(0, (int) Math.floor(Math.min(y, bottom)));
            int rightPixel = Math.max(0, (int) Math.ceil(Math.max(x, right)));
            int bottomPixel = Math.max(0, (int) Math.ceil(Math.max(y, bottom)));

            this.rect = null;
            this.x = leftPixel;
            this.y = topPixel;
            this.width = Math.max(0, rightPixel - leftPixel);
            this.height = Math.max(0, bottomPixel - topPixel);
        }

        Scissor copy() {
            Scissor newScissor = new Scissor();
            newScissor.set(this.x, this.y, this.width, this.height);
            return newScissor;
        }

        void intersect(Scissor other) {
            int newX = Math.max(this.x, other.x);
            int newY = Math.max(this.y, other.y);
            int newRight = Math.min(this.x + this.width, other.x + other.width);
            int newBottom = Math.min(this.y + this.height, other.y + other.height);

            this.rect = null;
            this.x = newX;
            this.y = newY;
            this.width = Math.max(0, newRight - newX);
            this.height = Math.max(0, newBottom - newY);
        }
    }
}
