package ru.recoin.common.script.adapter;

import hex.script.api.Render3D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import ru.recoin.common.util.render.Render3DUtil;

public final class ScriptRender3D {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private final ScriptGpu gpu;
    private final Render3D render = new Render3D(this::line, this::box, this::entity, this::tracer, this::polygon, this::mesh,
            this::delta, this::camera, value -> additive = value);
    private boolean active;
    private boolean additive;
    private float tickDelta;

    public ScriptRender3D(ScriptGpu gpu) {
        this.gpu = gpu;
    }

    public Render3D render() {
        return render;
    }

    public void begin(float delta) {
        active = true;
        additive = false;
        tickDelta = delta;
    }

    public void end() {
        active = false;
        additive = false;
    }

    private Camera cameraObject() {
        return mc.gameRenderer == null ? null : mc.gameRenderer.getCamera();
    }

    private void line(double x1, double y1, double z1, double x2, double y2, double z2, int color, boolean walls) {
        if (!active) return;
        Vec3d start = new Vec3d(x1, y1, z1);
        Vec3d end = new Vec3d(x2, y2, z2);
        if (additive) Render3DUtil.drawAdditiveLineGradient(start, end, color, color, 1.0F, !walls);
        else Render3DUtil.drawLine(start, end, color, 1.0F, !walls);
    }

    private void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int color, boolean walls, boolean filled) {
        if (!active) return;
        Render3DUtil.drawBox(new Box(minX, minY, minZ, maxX, maxY, maxZ), color, 1.0F, !filled, filled, !walls);
    }

    private void entity(Object target, int color, boolean walls, boolean filled) {
        Entity entity = ScriptEntities.resolve(target);
        if (!active || entity == null) return;
        double x = MathHelper.lerp(tickDelta, entity.lastX, entity.getX());
        double y = MathHelper.lerp(tickDelta, entity.lastY, entity.getY());
        double z = MathHelper.lerp(tickDelta, entity.lastZ, entity.getZ());
        Box bounds = entity.getBoundingBox();
        double half = (bounds.maxX - bounds.minX) / 2.0;
        double height = bounds.maxY - bounds.minY;
        box(x - half, y, z - half, x + half, y + height, z + half, color, walls, filled);
    }

    private void tracer(double x, double y, double z, int color, boolean walls) {
        Camera camera = cameraObject();
        if (!active || camera == null) return;
        Vec3d look = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
        Vec3d start = camera.getCameraPos().add(look);
        line(start.x, start.y, start.z, x, y, z, color, walls);
    }

    private void polygon(double[] points, int color, boolean walls) {
        if (!active || points == null || points.length < 9) return;
        Vec3d first = new Vec3d(points[0], points[1], points[2]);
        int count = points.length / 3;
        for (int i = 1; i + 1 < count; i++) {
            Vec3d b = new Vec3d(points[i * 3], points[i * 3 + 1], points[i * 3 + 2]);
            Vec3d c = new Vec3d(points[(i + 1) * 3], points[(i + 1) * 3 + 1], points[(i + 1) * 3 + 2]);
            Render3DUtil.drawQuad(first, b, c, c, color, !walls);
        }
    }

    private void mesh(String name, String shader, String texture, double x, double y, double z, float scale, float yaw, float pitch,
                      int tint, int blend, int depth, boolean cull, boolean billboard) {
        float[] data = gpu.mesh(name);
        Camera camera = cameraObject();
        if (!active || data == null || data.length < ScriptGpu.STRIDE * 3) return;
        float rotationYaw = billboard && camera != null ? -camera.getYaw() + 180.0F : -yaw;
        float rotationPitch = billboard && camera != null ? camera.getPitch() : pitch;
        float yawRadians = (float) Math.toRadians(rotationYaw);
        float pitchRadians = (float) Math.toRadians(rotationPitch);
        boolean depthTest = depth != 0;
        Vector3f[] corners = new Vector3f[3];
        int[] colors = new int[3];
        int vertices = data.length / ScriptGpu.STRIDE;
        for (int i = 0; i + 2 < vertices; i += 3) {
            for (int k = 0; k < 3; k++) {
                int offset = (i + k) * ScriptGpu.STRIDE;
                Vector3f point = new Vector3f(data[offset], data[offset + 1], data[offset + 2]).mul(scale);
                point.rotateX(pitchRadians).rotateY(yawRadians);
                corners[k] = point;
                colors[k] = multiply(Float.floatToRawIntBits(data[offset + 3]), tint);
            }
            Vec3d a = new Vec3d(x + corners[0].x, y + corners[0].y, z + corners[0].z);
            Vec3d b = new Vec3d(x + corners[1].x, y + corners[1].y, z + corners[1].z);
            Vec3d c = new Vec3d(x + corners[2].x, y + corners[2].y, z + corners[2].z);
            Render3DUtil.drawGradientQuad(a, b, c, c, colors[0], colors[1], colors[2], colors[2], depthTest);
        }
    }

    private int multiply(int color, int tint) {
        if (tint == -1) return color;
        int a = ((color >>> 24) & 0xFF) * ((tint >>> 24) & 0xFF) / 255;
        int r = ((color >> 16) & 0xFF) * ((tint >> 16) & 0xFF) / 255;
        int g = ((color >> 8) & 0xFF) * ((tint >> 8) & 0xFF) / 255;
        int b = (color & 0xFF) * (tint & 0xFF) / 255;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private float delta() {
        return tickDelta;
    }

    private double camera(int query) {
        Camera camera = cameraObject();
        if (camera == null) return 0.0;
        if (query == 3) return camera.getYaw();
        if (query == 4) return camera.getPitch();
        Vec3d position = camera.getCameraPos();
        return query == 0 ? position.x : query == 1 ? position.y : position.z;
    }
}
