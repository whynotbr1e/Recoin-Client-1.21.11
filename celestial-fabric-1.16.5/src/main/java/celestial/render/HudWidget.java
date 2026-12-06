package celestial.render;

import net.minecraft.client.util.math.MatrixStack;

public abstract class HudWidget {
    public final String id;
    public final String title;
    public float x;
    public float y;
    public float width;
    public float height;
    public boolean dragging;
    public float dragOffsetX;
    public float dragOffsetY;

    protected HudWidget(String id, String title, float x, float y, float width, float height) {
        this.id = id;
        this.title = title;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public abstract boolean isVisible();
    public abstract void render(MatrixStack matrices, float tickDelta);

    public boolean isHovered(double mx, double my) {
        return Render2D.hovered(mx, my, x, y, width, height);
    }
}
