package ru.recoin.implement.features.modules.render.viewmodel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import ru.recoin.common.QuickImports;

public final class HandDragGeometry implements QuickImports {
    private final Matrix4f projection = new Matrix4f();
    private final Matrix4f[] translationBases = {new Matrix4f(), new Matrix4f()};
    private final Region[] regions = new Region[2];
    private boolean valid;

    public void reset() {
        regions[0] = regions[1] = null;
        valid = false;
    }

    public void beginFrame(Matrix4f projection) {
        this.projection.set(projection);
        regions[0] = regions[1] = null;
        valid = true;
    }

    public void captureTranslation(Hand hand, MatrixStack matrices) {
        translationBases[hand.ordinal()].set(RenderSystem.getModelViewMatrix()).mul(matrices.peek().getPositionMatrix());
    }

    public void capture(Hand hand, MatrixStack matrices, Box bounds) {
        capture(hand, matrices.peek().getPositionMatrix(), bounds);
    }

    public void capture(Hand hand, Matrix4f position, Box bounds) {
        if (!valid || mc.player == null || !(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen)) return;
        Matrix4f clipMatrix = new Matrix4f(projection).mul(RenderSystem.getModelViewMatrix()).mul(position);
        double width = mc.getWindow().getScaledWidth(), height = mc.getWindow().getScaledHeight();
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
        for (int corner = 0; corner < 8; corner++) {
            Vector4f clip = clipMatrix.transform(new Vector4f((float) ((corner & 1) == 0 ? bounds.minX : bounds.maxX),
                    (float) ((corner & 2) == 0 ? bounds.minY : bounds.maxY),
                    (float) ((corner & 4) == 0 ? bounds.minZ : bounds.maxZ), 1F));
            if (clip.w <= 0.001F) continue;
            double screenX = (clip.x / clip.w + 1D) * width * 0.5D;
            double screenY = (1D - clip.y / clip.w) * height * 0.5D;
            minX = Math.min(minX, screenX); maxX = Math.max(maxX, screenX);
            minY = Math.min(minY, screenY); maxY = Math.max(maxY, screenY);
        }
        if (!Double.isFinite(minX)) return;
        Vector4f center = clipMatrix.transform(new Vector4f((float) bounds.getCenter().x,
                (float) bounds.getCenter().y, (float) bounds.getCenter().z, 1F));
        if (center.w <= 0.001F) return;
        Matrix4f translation = new Matrix4f(projection).mul(translationBases[hand.ordinal()]);
        Vector4f horizontal = translation.transform(new Vector4f(1, 0, 0, 0));
        Vector4f vertical = translation.transform(new Vector4f(0, 1, 0, 0));
        double divisor = center.w * center.w;
        double xx = (horizontal.x * center.w - center.x * horizontal.w) / divisor * width * 0.5D;
        double xy = (vertical.x * center.w - center.x * vertical.w) / divisor * width * 0.5D;
        double yx = -(horizontal.y * center.w - center.y * horizontal.w) / divisor * height * 0.5D;
        double yy = -(vertical.y * center.w - center.y * vertical.w) / divisor * height * 0.5D;
        Region region = new Region(Math.max(0, minX - 5), Math.max(0, minY - 5),
                Math.min(width, maxX + 5), Math.min(height, maxY + 5), xx, xy, yx, yy);
        Region previous = regions[hand.ordinal()];
        if (previous != null) region = new Region(Math.min(previous.minX, region.minX), Math.min(previous.minY, region.minY),
                Math.max(previous.maxX, region.maxX), Math.max(previous.maxY, region.maxY), xx, xy, yx, yy);
        regions[hand.ordinal()] = region;
    }

    public Region region(boolean main) {
        return regions[main ? 0 : 1];
    }

    public record Region(double minX, double minY, double maxX, double maxY, double xx, double xy, double yx, double yy) {
        public boolean contains(double x, double y) { return x >= minX && x <= maxX && y >= minY && y <= maxY; }
        public double localX(double x, double y) { return (x * yy - y * xy) / (xx * yy - xy * yx); }
        public double localY(double x, double y) { return (y * xx - x * yx) / (xx * yy - xy * yx); }
        public boolean draggable() { return Math.abs(xx * yy - xy * yx) > 1.0E-6; }
    }
}
