package ru.recoin.implement.screens.menu;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.core.Main;

/** Alpha masks from the 2x design artwork. Coordinates are texels in the shared atlas. */
public enum MenuIcon {
    COMBAT(0), MOVEMENT(24), VISUALS(48), PLAYER(72), MISC(96),
    COSMETICS(120), CONFIGS(144), AUTO_BUY(168), SCRIPTS(192), FRIENDS(216),
    LOGO(0, 24, 64, 36), STAR(72, 24, 24, 24), SEARCH(104, 24, 22, 22),
    CARET(136, 24, 12, 12), BIND("\uE10A", 10), TEXT("\uE10B", 10),
    BOTS("\uE0BE"), CASINO("\uE00A");

    private static final Identifier ATLAS = Identifier.of("recoin", "textures/gui/clickgui_icons.png");
    private final int x, y, width, height;
    private final String glyph;

    public static MenuIcon forCategory(ModuleCategory category) {
        return switch (category) {
            case COMBAT -> COMBAT;
            case MOVEMENT -> MOVEMENT;
            case PLAYER -> PLAYER;
            case RENDER -> VISUALS;
            case MISC -> MISC;
            case SCRIPTS -> SCRIPTS;
        };
    }

    MenuIcon(String glyph) {
        this(glyph, 8);
    }

    MenuIcon(String glyph, int size) {
        this.x = this.y = 0;
        this.width = this.height = size;
        this.glyph = glyph;
    }

    MenuIcon(int x) {
        this(x, 0, 20, 20);
    }

    MenuIcon(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.glyph = null;
    }

    public void draw(MatrixStack matrix, float cx, float cy, int color) {
        draw(matrix, cx, cy, 1.0F, color);
    }

    public void draw(MatrixStack matrix, float cx, float cy, float scale, int color) {
        if (glyph != null) {
            MenuKit.icon(matrix, glyph, cx, cy, width * scale, color);
            return;
        }
        float drawW = width * 0.5F * scale;
        float drawH = height * 0.5F * scale;
        float drawX = cx - drawW * 0.5F;
        float drawY = cy - drawH * 0.5F;
        float u0 = x / 256.0F;
        float v0 = y / 64.0F;
        float u1 = (x + width) / 256.0F;
        float v1 = (y + height) / 64.0F;
        if (ShapeShaderRenderer.renderTexturedRect(matrix, ATLAS, drawX, drawY, drawW, drawH, u0, v0, u1, v1, color)) {
            return;
        }
        DrawContext context = Render2DUtil.getActiveContext();
        var transform = matrix.peek().getPositionMatrix();
        var pose = context.getMatrices();
        var clip = Main.getInstance().getScissorManager().currentScreenRect();
        pose.pushMatrix();
        try {
            if (clip != null) {
                pose.identity();
                context.enableScissor(clip.getLeft(), clip.getTop(), clip.getRight(), clip.getBottom());
            }
            pose.set(transform.m00(), transform.m01(), transform.m10(), transform.m11(), transform.m30(), transform.m31());
            pose.translate(drawX, drawY);
            pose.scale(0.5F * scale, 0.5F * scale);
            context.drawTexture(RenderPipelines.GUI_TEXTURED, ATLAS, 0, 0, x, y, width, height,
                    256, 64, Render2DUtil.applyRenderAlpha(color));
        } finally {
            if (clip != null) context.disableScissor();
            pose.popMatrix();
        }
    }
}
