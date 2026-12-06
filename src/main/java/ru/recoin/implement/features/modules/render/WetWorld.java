package ru.recoin.implement.features.modules.render;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.pipeline.WetWorldPipeline;

public final class WetWorld extends Module {
    private static final Matrix4f curProj = new Matrix4f();
    private static final Matrix4f invProj = new Matrix4f();
    private static final Matrix4f viewRot = new Matrix4f();
    private static final Vector3f curCam = new Vector3f();
    private static float curFov = 70.0F;
    private static boolean hasCurrent;
    private static final WetWorldPipeline pipeline = new WetWorldPipeline();
    private static final long startTime = System.currentTimeMillis();

    public WetWorld() {
        super("WetWorld", "WetWorld", ModuleCategory.RENDER);
    }

    public static WetWorld getInstance() {
        return Instance.get(WetWorld.class);
    }

    @Override
    public void activate() {
        hasCurrent = false;
    }

    @Override
    public void deactivate() {
        hasCurrent = false;
        super.deactivate();
    }

    @Override
    public void clearWorldState() {
        pipeline.close();
        hasCurrent = false;
    }

    public static void updateMatrices(Matrix4f positionMatrix, Matrix4f projectionMatrix, Camera camera, float fov) {
        if (!active() || camera == null || positionMatrix == null || projectionMatrix == null) {
            hasCurrent = false;
            return;
        }
        if (mc.gameRenderer.isRenderingPanorama()) {
            hasCurrent = false;
            return;
        }

        if (!hasCurrent || !curProj.equals(projectionMatrix)) {
            curProj.set(projectionMatrix);
            invProj.set(projectionMatrix).invert();
        }

        Vec3d p = camera.getCameraPos();
        curCam.set((float) p.x, (float) p.y, (float) p.z);
        curFov = fov;
        hasCurrent = true;
    }

    private static boolean active() {
        WetWorld mod = getInstance();
        return mod != null && mod.isState();
    }

    public static void render() {
        if (!active() || mc.world == null || mc.gameRenderer == null) return;

        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null || !hasCurrent) return;

        viewRot.rotation(camera.getRotation());
        float time = (float) ((System.currentTimeMillis() - startTime) / 1000.0);

        pipeline.draw(curProj, invProj, viewRot, curCam, curFov, time);
    }
}
