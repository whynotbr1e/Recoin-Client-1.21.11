package ru.recoin.common.util.math;

import lombok.experimental.UtilityClass;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.NotNull;
import org.joml.*;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;

import java.lang.Math;

@UtilityClass
public class ProjectionUtil implements QuickImports {
    private final ThreadLocal<Quaternionf> ROTATION_CACHE = ThreadLocal.withInitial(Quaternionf::new);
    private final ThreadLocal<Vector4f> CLIP_CACHE = ThreadLocal.withInitial(Vector4f::new);
    private final ThreadLocal<Vector3f> VIEW_CACHE = ThreadLocal.withInitial(Vector3f::new);

    public @NotNull Vec3d worldSpaceToScreenSpace(Vec3d pos) {
        return pos == null ? new Vec3d(-1.0, -1.0, 2.0) : worldSpaceToScreenSpace(pos.x, pos.y, pos.z);
    }

    public @NotNull Vec3d worldSpaceToScreenSpace(double posX, double posY, double posZ) {
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        float vx = (float) (posX - camPos.x);
        float vy = (float) (posY - camPos.y);
        float vz = (float) (posZ - camPos.z);

        Vector3f view = VIEW_CACHE.get().set(vx, vy, vz);
        Quaternionf rot = ROTATION_CACHE.get().set(camera.getRotation()).conjugate();
        view.rotate(rot);

        Vector4f clip = CLIP_CACHE.get().set(view.x, view.y, view.z, 1.0F);
        Render3DUtil.lastProjMat.transform(clip);

        if (clip.w <= 0.0F) {
            return new Vec3d(-1.0, -1.0, 2.0);
        }

        float invW = 1.0F / clip.w;
        float ndcX = clip.x * invW;
        float ndcY = clip.y * invW;
        float ndcZ = clip.z * invW;
        double screenX = (ndcX * 0.5F + 0.5F) * mc.getWindow().getScaledWidth();
        double screenY = (0.5F - ndcY * 0.5F) * mc.getWindow().getScaledHeight();

        return new Vec3d(screenX, screenY, ndcZ);
    }

    public Vector4d getVector4D(Entity ent) {
        if (ent == null) return null;
        EntityProjection projection = ENTITY_PROJECTION_CACHE.get();
        Vector4d bounds = PROJECTION_BOUNDS_CACHE.get();
        projection.begin(tickCounter.getTickProgress(false));
        return projection.project(ent, bounds) ? new Vector4d(bounds) : null;
    }

    private final ThreadLocal<EntityProjection> ENTITY_PROJECTION_CACHE = ThreadLocal.withInitial(EntityProjection::new);
    private final ThreadLocal<Vector4d> PROJECTION_BOUNDS_CACHE = ThreadLocal.withInitial(Vector4d::new);

    public static final class EntityProjection {
        private final Quaternionf rotation = new Quaternionf();
        private final Matrix4f viewProj = new Matrix4f();
        private double camX;
        private double camY;
        private double camZ;
        private float m00, m01, m02, m03;
        private float m10, m11, m12, m13;
        private float m20, m21, m22, m23;
        private float m30, m31, m32, m33;
        private int scaledWidth;
        private int scaledHeight;
        private float tickProgress;
        private final Matrix4f cachedView = new Matrix4f();
        private long epoch;
        private boolean stable;
        private Memo[] slots;

        private static final class Memo {
            long epoch;
            float x0, y0, z0, x1, y1, z1;
            final Vector4d bounds = new Vector4d();
            boolean visible;
        }

        public void begin(float tickProgress) {
            Camera camera = mc.gameRenderer.getCamera();
            Vec3d cameraPos = camera.getCameraPos();
            camX = cameraPos.x;
            camY = cameraPos.y;
            camZ = cameraPos.z;
            rotation.set(camera.getRotation()).conjugate();
            viewProj.set(Render3DUtil.lastProjMat).rotate(rotation);
            m00 = viewProj.m00(); m01 = viewProj.m01(); m02 = viewProj.m02(); m03 = viewProj.m03();
            m10 = viewProj.m10(); m11 = viewProj.m11(); m12 = viewProj.m12(); m13 = viewProj.m13();
            m20 = viewProj.m20(); m21 = viewProj.m21(); m22 = viewProj.m22(); m23 = viewProj.m23();
            m30 = viewProj.m30(); m31 = viewProj.m31(); m32 = viewProj.m32(); m33 = viewProj.m33();
            int width = mc.getWindow().getScaledWidth(), height = mc.getWindow().getScaledHeight();
            stable = scaledWidth == width && scaledHeight == height && cachedView.equals(viewProj);
            if (!stable) {
                epoch++;
                cachedView.set(viewProj);
            }
            scaledWidth = width;
            scaledHeight = height;
            this.tickProgress = tickProgress;
        }

        public boolean project(Entity entity, Vector4d bounds) {
            return project(entity, bounds, false);
        }

        public boolean project(Entity entity, Vector4d bounds, boolean rejectLeft) {
            Box box = entity.getBoundingBox();
            double x = entity.getX(), y = entity.getY(), z = entity.getZ();
            double lerpedX = MathHelper.lerp(tickProgress, entity.lastX, x);
            double lerpedY = MathHelper.lerp(tickProgress, entity.lastY, y);
            double lerpedZ = MathHelper.lerp(tickProgress, entity.lastZ, z);
            float minX = (float) (box.minX - x + lerpedX - 0.1F - camX);
            float maxX = (float) (box.maxX - x + lerpedX + 0.1F - camX);
            float minY = (float) (box.minY - y + lerpedY - 0.1F - camY);
            float maxY = (float) (box.maxY - y + lerpedY + 0.1F - camY);
            float minZ = (float) (box.minZ - z + lerpedZ - 0.1F - camZ);
            float maxZ = (float) (box.maxZ - z + lerpedZ + 0.1F - camZ);

            // The six camera-relative, interpolated floats are the complete inputs
            // to projectBox for this matrix and viewport. IDs only select a slot.
            if (stable && rejectLeft) {
                if (slots == null) slots = new Memo[1024];
                int index = entity.getId() & (slots.length - 1);
                Memo memo = slots[index];
                if (memo == null) slots[index] = memo = new Memo();
                else if (memo.epoch == epoch && memo.x0 == minX && memo.y0 == minY && memo.z0 == minZ
                        && memo.x1 == maxX && memo.y1 == maxY && memo.z1 == maxZ) {
                    if (memo.visible) bounds.set(memo.bounds);
                    return memo.visible;
                }
                memo.epoch = epoch;
                memo.x0 = minX; memo.y0 = minY; memo.z0 = minZ;
                memo.x1 = maxX; memo.y1 = maxY; memo.z1 = maxZ;
                memo.visible = projectBox(bounds, true, minX, minY, minZ, maxX, maxY, maxZ);
                if (memo.visible) memo.bounds.set(bounds);
                return memo.visible;
            }
            return projectBox(bounds, rejectLeft, minX, minY, minZ, maxX, maxY, maxZ);
        }

        private boolean projectBox(Vector4d bounds, boolean rejectLeft, float minX, float minY, float minZ,
                                   float maxX, float maxY, float maxZ) {
            // The corner maximizing clip W bounds all eight corners. Keep the same
            // float operation order as the loop, including for boxes crossing the camera.
            float maxW = m03 * (m03 < 0 ? minX : maxX)
                    + m13 * (m13 < 0 ? minY : maxY)
                    + m23 * (m23 < 0 ? minZ : maxZ) + m33;
            if (maxW <= 0.0F) return false;
            // Only ESP rejects bounds entirely left of or above the viewport. Keep near-plane cases exact.
            if (rejectLeft && maxW > 0.001F && scaledWidth > 0) {
                float maxClipX = m00 * (m00 < 0 ? minX : maxX)
                        + m10 * (m10 < 0 ? minY : maxY)
                        + m20 * (m20 < 0 ? minZ : maxZ) + m30;
                if (maxClipX < -maxW * 1.0001F) return false;
                float minClipY = m01 * (m01 < 0 ? maxX : minX)
                        + m11 * (m11 < 0 ? maxY : minY)
                        + m21 * (m21 < 0 ? maxZ : minZ) + m31;
                if (scaledHeight > 0 && minClipY > maxW * 1.0001F) return false;
            }

            boolean projected = false;
            float halfW = scaledWidth * 0.5F;
            float halfH = scaledHeight * 0.5F;
            for (int i = 0; i < 8; i++) {
                float vx = (i & 2) != 0 ? maxX : minX;
                float vy = (i & 1) != 0 ? maxY : minY;
                float vz = (i & 4) != 0 ? maxZ : minZ;
                float clipW = m03 * vx + m13 * vy + m23 * vz + m33;
                if (clipW <= 0.0F) continue;

                float invW = 1.0F / clipW;
                float clipZ = m02 * vx + m12 * vy + m22 * vz + m32;
                double screenZ = clipZ * invW;
                if (!(screenZ > 0.0D && screenZ < 1.0D)) continue;

                float clipX = m00 * vx + m10 * vy + m20 * vz + m30;
                float clipY = m01 * vx + m11 * vy + m21 * vz + m31;
                double screenX = (clipX * invW + 1.0F) * halfW;
                double screenY = (1.0F - clipY * invW) * halfH;
                if (!projected) {
                    bounds.set(screenX, screenY, screenZ, 0.0D);
                    projected = true;
                }
                if (screenX < bounds.x) bounds.x = screenX;
                if (screenY < bounds.y) bounds.y = screenY;
                if (screenX > bounds.z) bounds.z = screenX;
                if (screenY > bounds.w) bounds.w = screenY;
            }
            return projected;
        }
    }

    public @NotNull Vec3d[] getVec3ds(Entity ent, Vec3d pos) {
        Box axisAlignedBB2 = ent.getBoundingBox();
        Box axisAlignedBB = new Box(axisAlignedBB2.minX - ent.getX() + pos.x - 0.1F, axisAlignedBB2.minY - ent.getY() + pos.y - 0.1F, axisAlignedBB2.minZ - ent.getZ() + pos.z - 0.1F, axisAlignedBB2.maxX - ent.getX() + pos.x + 0.1F, axisAlignedBB2.maxY - ent.getY() + pos.y + 0.1F, axisAlignedBB2.maxZ - ent.getZ() + pos.z + 0.1F);
        return new Vec3d[]{new Vec3d(axisAlignedBB.minX, axisAlignedBB.minY, axisAlignedBB.minZ), new Vec3d(axisAlignedBB.minX, axisAlignedBB.maxY, axisAlignedBB.minZ), new Vec3d(axisAlignedBB.maxX, axisAlignedBB.minY, axisAlignedBB.minZ), new Vec3d(axisAlignedBB.maxX, axisAlignedBB.maxY, axisAlignedBB.minZ), new Vec3d(axisAlignedBB.minX, axisAlignedBB.minY, axisAlignedBB.maxZ), new Vec3d(axisAlignedBB.minX, axisAlignedBB.maxY, axisAlignedBB.maxZ), new Vec3d(axisAlignedBB.maxX, axisAlignedBB.minY, axisAlignedBB.maxZ), new Vec3d(axisAlignedBB.maxX, axisAlignedBB.maxY, axisAlignedBB.maxZ)};
    }

    public boolean canSee(Vec3d vec3d) {
        Camera camera = mc.getEntityRenderDispatcher().camera;
        Angle angle = AngleUtil.fromVec3d(vec3d.subtract(camera.getCameraPos()));
        return (Math.abs(MathHelper.wrapDegrees(angle.getYaw() - camera.getYaw())) < 90 && Math.abs(MathHelper.wrapDegrees(angle.getPitch() - camera.getPitch())) < 60) || canSee(new Box(BlockPos.ofFloored(vec3d)));
    }

    public boolean canSee(Box box) {
        Frustum frustum = mc.worldRenderer.getCapturedFrustum();
        return box != null && frustum != null && frustum.isVisible(box);
    }

    public boolean cantSee(Vector4d vec) {
       return vec == null || (vec.x < 0 && vec.z < 1) || (vec.y < 0 && vec.w < 1);
    }

    public double centerX(Vector4d vec) {
        return vec.x + (vec.z - vec.x) / 2;
    }
}
