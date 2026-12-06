package celestial.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.List;

public final class HudManager {
    private final List<HudWidget> widgets = new ArrayList<>();

    public void register(HudWidget widget) {
        widgets.add(widget);
    }

    public List<HudWidget> getWidgets() {
        return widgets;
    }

    public void renderAll(MatrixStack matrices, float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden) return;
        for (HudWidget w : widgets) {
            if (w.isVisible()) {
                w.render(matrices, tickDelta);
            }
        }
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        for (int i = widgets.size() - 1; i >= 0; i--) {
            HudWidget w = widgets.get(i);
            if (w.isVisible() && w.isHovered(mx, my)) {
                w.dragging = true;
                w.dragOffsetX = (float) mx - w.x;
                w.dragOffsetY = (float) my - w.y;
                return true;
            }
        }
        return false;
    }

    public void mouseDragged(double mx, double my) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        for (HudWidget w : widgets) {
            if (w.dragging) {
                w.x = Math.max(2, Math.min(sw - w.width - 2, (float) mx - w.dragOffsetX));
                w.y = Math.max(2, Math.min(sh - w.height - 2, (float) my - w.dragOffsetY));
            }
        }
    }

    public void mouseReleased() {
        for (HudWidget w : widgets) {
            w.dragging = false;
        }
    }
}
