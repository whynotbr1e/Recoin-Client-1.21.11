package ru.recoin.implement.features.modules.render;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.pipeline.MotionBlurPipeline;

public final class MotionBlur extends Module {
    private final ValueSetting strength = new ValueSetting("Strength", "Blur trail length per frame")
            .setValue(1.0F).range(0.1F, 3.0F).step(0.05F);
    private final ValueSetting samples = new ValueSetting("Samples", "Per-pixel sample limit")
            .setValue(32.0F).range(4.0F, 128.0F).step(1.0F);
    private final BooleanSetting useDepth = new BooleanSetting("Use Depth", "Depth-aware reprojection")
            .setValue(true);
    private final BooleanSetting centered = new BooleanSetting("Centered", "Bi-directional trail")
            .setValue(false);
    private final BooleanSetting thirdPerson = new BooleanSetting("Third Person", "Apply in third-person view")
            .setValue(false);
    private final BooleanSetting hzCompensation = new BooleanSetting("Hz Compensation", "Scale with monitor refresh rate")
            .setValue(true);

    private static final Matrix4f curView = new Matrix4f();
    private static final Matrix4f curProj = new Matrix4f();
    private static final Vector3f curCam = new Vector3f();
    private static final Matrix4f prvView = new Matrix4f();
    private static final Matrix4f prvProj = new Matrix4f();
    private static final Matrix4f invView = new Matrix4f();
    private static final Matrix4f invProjection = new Matrix4f();
    private static final Vector3f prvCam = new Vector3f();
    private static boolean hasCurrent;
    private static boolean hasPrev;
    private static long monitorNs = 16_666_666L;
    private static long lastNs;
    private static float hzMul = 1.0F;
    private static final MotionBlurPipeline pipeline = new MotionBlurPipeline();

    public MotionBlur() {
        super("MotionBlur", "Motion Blur", ModuleCategory.RENDER);
        setup(strength, samples, useDepth, centered, thirdPerson, hzCompensation);
    }

    public static MotionBlur getInstance() {
        return Instance.get(MotionBlur.class);
    }

    @Override
    public void activate() {
        hasCurrent = false;
        hasPrev = false;
        lastNs = 0;
        hzMul = 1.0F;
        try {
            long mon = org.lwjgl.glfw.GLFW.glfwGetPrimaryMonitor();
            if (mon != 0) {
                org.lwjgl.glfw.GLFWVidMode m = org.lwjgl.glfw.GLFW.glfwGetVideoMode(mon);
                if (m != null && m.refreshRate() > 0) monitorNs = 1_000_000_000L / m.refreshRate();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void clearWorldState() {
        pipeline.close();
        hasCurrent = false;
        hasPrev = false;
    }

    public static void updateMatrices(Matrix4f positionMatrix, Matrix4f projectionMatrix, Camera camera) {
        MotionBlur mod = getInstance();
        if (mod == null || !mod.isState() || camera == null || positionMatrix == null || projectionMatrix == null) {
            hasCurrent = false;
            hasPrev = false;
            return;
        }
        if (mc.gameRenderer.isRenderingPanorama()) {
            hasCurrent = false;
            hasPrev = false;
            return;
        }

        long now = System.nanoTime();
        long dt = now - lastNs;
        lastNs = now;
        if (mod.hzCompensation.isValue() && dt > 0 && dt < monitorNs) {
            hzMul = Math.min((float) monitorNs / dt, 8.0F);
        } else {
            hzMul = 1.0F;
        }

        if (hasCurrent) {
            prvView.set(curView);
            prvProj.set(curProj);
            prvCam.set(curCam);
            hasPrev = true;
        }

        curView.set(positionMatrix);
        curProj.set(projectionMatrix);

        Vec3d p = camera.getCameraPos();
        curCam.set((float) (p.x % 30000.0), (float) (p.y % 30000.0), (float) (p.z % 30000.0));
        hasCurrent = true;

        if (hasPrev && curCam.distanceSquared(prvCam) > 16.0F) {
            hasPrev = false;
        }
    }

    public static void render() {
        MotionBlur mod = getInstance();
        if (mod == null || !mod.isState() || !hasPrev) {
            return;
        }
        if (!mod.thirdPerson.isValue() && !mc.options.getPerspective().isFirstPerson()) {
            return;
        }

        float str = mod.strength.getValue();
        if (mod.hzCompensation.isValue()) str *= hzMul;
        if (str <= 0.0F) return;

        invView.set(curView).invert();
        invProjection.set(curProj).invert();

        pipeline.draw(invView, invProjection, prvView, prvProj, curCam, prvCam,
                str, mod.samples.getInt(), mod.centered.isValue(), mod.useDepth.isValue());
    }
}
