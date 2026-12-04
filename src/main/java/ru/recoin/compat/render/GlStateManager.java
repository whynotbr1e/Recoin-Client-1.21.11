package ru.recoin.compat.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

public final class GlStateManager {
    private GlStateManager() {
    }

    public static void _activeTexture(int texture) {
        GL13.glActiveTexture(texture);
    }

    public enum SrcFactor {
        ZERO(GL11.GL_ZERO),
        ONE(GL11.GL_ONE),
        SRC_ALPHA(GL11.GL_SRC_ALPHA),
        ONE_MINUS_SRC_ALPHA(GL11.GL_ONE_MINUS_SRC_ALPHA);

        public final int value;

        SrcFactor(int value) {
            this.value = value;
        }
    }

    public enum DstFactor {
        ZERO(GL11.GL_ZERO),
        ONE(GL11.GL_ONE),
        ONE_MINUS_SRC_ALPHA(GL11.GL_ONE_MINUS_SRC_ALPHA),
        ONE_MINUS_CONSTANT_ALPHA(GL14.GL_ONE_MINUS_CONSTANT_ALPHA),
        ONE_MINUS_SRC_COLOR(GL11.GL_ONE_MINUS_SRC_COLOR);

        public final int value;

        DstFactor(int value) {
            this.value = value;
        }
    }
}
