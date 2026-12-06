package celestial.render;

import celestial.core.ColorHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;

import java.util.List;

public final class Render3D {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private Render3D() {}

    public static void drawBoxFilledAndOutline(MatrixStack matrices, Box box, int fillArgb, int outlineArgb, float lineWidth) {
        drawBoxFilled(matrices, box, fillArgb);
        drawBoxOutline(matrices, box, outlineArgb, lineWidth);
    }

    public static void drawBoxFilled(MatrixStack matrices, Box box, int argb) {
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d pos = cam.getPos();
        Box b = box.offset(-pos.x, -pos.y, -pos.z);
        float[] c = ColorHelper.toRgbaFloats(argb);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();

        Matrix4f m = matrices.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);

        // Bottom & Top
        quad(buf, m, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, c);
        quad(buf, m, b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.maxY, b.minZ, c);
        // Sides
        quad(buf, m, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.minY, b.minZ, c);
        quad(buf, m, b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, c);
        quad(buf, m, b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, c);
        quad(buf, m, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, b.maxX, b.minY, b.maxZ, c);

        tess.draw();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    public static void drawBoxOutline(MatrixStack matrices, Box box, int argb, float lineWidth) {
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d pos = cam.getPos();
        Box b = box.offset(-pos.x, -pos.y, -pos.z);
        float[] c = ColorHelper.toRgbaFloats(argb);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.disableDepthTest();
        RenderSystem.lineWidth(lineWidth);

        Matrix4f m = matrices.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);

        line(buf, m, b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ, c);
        line(buf, m, b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ, c);
        line(buf, m, b.maxX, b.minY, b.maxZ, b.minX, b.minY, b.maxZ, c);
        line(buf, m, b.minX, b.minY, b.maxZ, b.minX, b.minY, b.minZ, c);

        line(buf, m, b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ, c);
        line(buf, m, b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ, c);
        line(buf, m, b.maxX, b.maxY, b.maxZ, b.minX, b.maxY, b.maxZ, c);
        line(buf, m, b.minX, b.maxY, b.maxZ, b.minX, b.maxY, b.minZ, c);

        line(buf, m, b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ, c);
        line(buf, m, b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ, c);
        line(buf, m, b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ, c);
        line(buf, m, b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ, c);

        tess.draw();
        RenderSystem.enableDepthTest();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    public static void drawConeFilled(MatrixStack matrices, Vec3d baseCenter, float radius, float height, int segments, int c1, int c2) {
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d pos = cam.getPos();
        double cx = baseCenter.x - pos.x;
        double cy = baseCenter.y - pos.y;
        double cz = baseCenter.z - pos.z;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.disableCull();
        RenderSystem.shadeModel(GL11.GL_SMOOTH);

        Matrix4f m = matrices.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        float[] tip = ColorHelper.toRgbaFloats(ColorHelper.withAlpha(c1, 185));

        buf.begin(GL11.GL_TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
        buf.vertex(m, (float) cx, (float) (cy + height), (float) cz).color(tip[0], tip[1], tip[2], tip[3]).next();
        for (int i = 0; i <= segments; i++) {
            float t = i / (float) segments;
            double angle = Math.PI * 2.0 * t;
            int col = ColorHelper.withAlpha(ColorHelper.interpolate(c1, c2, (float) (0.5 + 0.5 * Math.sin(angle))), 120);
            float[] bc = ColorHelper.toRgbaFloats(col);
            buf.vertex(m, (float) (cx + Math.cos(angle) * radius), (float) cy, (float) (cz + Math.sin(angle) * radius))
                    .color(bc[0], bc[1], bc[2], bc[3]).next();
        }
        tess.draw();

        RenderSystem.shadeModel(GL11.GL_FLAT);
        RenderSystem.enableCull();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    public static void drawRingFilled(MatrixStack matrices, Vec3d center, float innerR, float outerR, int segments, int c1, int c2, float alpha) {
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d pos = cam.getPos();
        double cx = center.x - pos.x;
        double cy = center.y - pos.y;
        double cz = center.z - pos.z;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.disableCull();
        RenderSystem.shadeModel(GL11.GL_SMOOTH);

        Matrix4f m = matrices.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_QUAD_STRIP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i <= segments; i++) {
            float t = i / (float) segments;
            double angle = Math.PI * 2.0 * t;
            int col = ColorHelper.interpolate(c1, c2, (float) (0.5 + 0.5 * Math.sin(angle)));
            float[] inC = ColorHelper.toRgbaFloats(ColorHelper.withAlpha(col, alpha * 0.08f));
            float[] outC = ColorHelper.toRgbaFloats(ColorHelper.withAlpha(col, alpha * 0.85f));
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            buf.vertex(m, (float) (cx + cos * innerR), (float) cy, (float) (cz + sin * innerR)).color(inC[0], inC[1], inC[2], inC[3]).next();
            buf.vertex(m, (float) (cx + cos * outerR), (float) cy, (float) (cz + sin * outerR)).color(outC[0], outC[1], outC[2], outC[3]).next();
        }
        tess.draw();

        RenderSystem.shadeModel(GL11.GL_FLAT);
        RenderSystem.enableCull();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    public static void drawRibbon(MatrixStack matrices, List<Vec3d> points, float height, int c1, int c2) {
        if (points.size() < 2) return;
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d camPos = cam.getPos();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.disableCull();
        RenderSystem.shadeModel(GL11.GL_SMOOTH);

        Matrix4f m = matrices.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_QUAD_STRIP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i < points.size(); i++) {
            float t = i / (float) (points.size() - 1);
            Vec3d p = points.get(i);
            int col = ColorHelper.interpolate(c2, c1, t);
            float[] bot = ColorHelper.toRgbaFloats(ColorHelper.withAlpha(col, t * 0.7f));
            float[] top = ColorHelper.toRgbaFloats(ColorHelper.withAlpha(col, t * 0.05f));
            float x = (float) (p.x - camPos.x);
            float y = (float) (p.y - camPos.y);
            float z = (float) (p.z - camPos.z);
            buf.vertex(m, x, y, z).color(bot[0], bot[1], bot[2], bot[3]).next();
            buf.vertex(m, x, y + height, z).color(top[0], top[1], top[2], top[3]).next();
        }
        tess.draw();

        RenderSystem.shadeModel(GL11.GL_FLAT);
        RenderSystem.enableCull();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    public static void drawCircle3D(MatrixStack matrices, Vec3d center, float radius, int segments, int argb, float lineWidth) {
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d pos = cam.getPos();
        double cx = center.x - pos.x;
        double cy = center.y - pos.y;
        double cz = center.z - pos.z;
        float[] c = ColorHelper.toRgbaFloats(argb);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.disableDepthTest();
        RenderSystem.lineWidth(lineWidth);

        Matrix4f m = matrices.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_LINE_LOOP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i < segments; i++) {
            double angle = (Math.PI * 2.0 * i) / segments;
            buf.vertex(m, (float) (cx + Math.cos(angle) * radius), (float) cy, (float) (cz + Math.sin(angle) * radius))
                    .color(c[0], c[1], c[2], c[3]).next();
        }
        tess.draw();

        RenderSystem.enableDepthTest();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    public static void drawLine(MatrixStack matrices, Vec3d a, Vec3d b, int argb, float lineWidth) {
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d pos = cam.getPos();
        float[] c = ColorHelper.toRgbaFloats(argb);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableTexture();
        RenderSystem.disableDepthTest();
        RenderSystem.lineWidth(lineWidth);

        Matrix4f m = matrices.peek().getModel();
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(GL11.GL_LINES, VertexFormats.POSITION_COLOR);
        line(buf, m, a.x - pos.x, a.y - pos.y, a.z - pos.z, b.x - pos.x, b.y - pos.y, b.z - pos.z, c);
        tess.draw();

        RenderSystem.enableDepthTest();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }

    private static void line(BufferBuilder buf, Matrix4f m, double x1, double y1, double z1,
                             double x2, double y2, double z2, float[] c) {
        buf.vertex(m, (float) x1, (float) y1, (float) z1).color(c[0], c[1], c[2], c[3]).next();
        buf.vertex(m, (float) x2, (float) y2, (float) z2).color(c[0], c[1], c[2], c[3]).next();
    }

    private static void quad(BufferBuilder buf, Matrix4f m,
                             double x1, double y1, double z1, double x2, double y2, double z2,
                             double x3, double y3, double z3, double x4, double y4, double z4, float[] c) {
        buf.vertex(m, (float) x1, (float) y1, (float) z1).color(c[0], c[1], c[2], c[3]).next();
        buf.vertex(m, (float) x2, (float) y2, (float) z2).color(c[0], c[1], c[2], c[3]).next();
        buf.vertex(m, (float) x3, (float) y3, (float) z3).color(c[0], c[1], c[2], c[3]).next();
        buf.vertex(m, (float) x4, (float) y4, (float) z4).color(c[0], c[1], c[2], c[3]).next();
    }
}
