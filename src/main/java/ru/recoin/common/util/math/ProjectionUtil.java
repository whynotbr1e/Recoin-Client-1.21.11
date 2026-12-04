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
        private final Vector3f view = new Vector3f();
        private final Vector4f clip = new Vector4f();
        private final Matrix4f projection = new Matrix4f();
        private Vec3d cameraPos;
        private int scaledWidth;
        private int scaledHeight;
        private float tickProgress;

        public void begin(float tickProgress) {
            Camera camera = mc.gameRenderer.getCamera();
            cameraPos = camera.getCameraPos();
            rotation.set(camera.getRotation()).conjugate();
            projection.set(Render3DUtil.lastProjMat);
            scaledWidth = mc.getWindow().getScaledWidth();
            scaledHeight = mc.getWindow().getScaledHeight();
            this.tickProgress = tickProgress;
        }

        public boolean project(Entity entity, Vector4d bounds) {
            Box box = entity.getBoundingBox();
            double x = entity.getX(), y = entity.getY(), z = entity.getZ();
            double lerpedX = MathHelper.lerp(tickProgress, entity.lastX, x);
            double lerpedY = MathHelper.lerp(tickProgress, entity.lastY, y);
            double lerpedZ = MathHelper.lerp(tickProgress, entity.lastZ, z);
            double minX = box.minX - x + lerpedX - 0.1F, maxX = box.maxX - x + lerpedX + 0.1F;
            double minY = box.minY - y + lerpedY - 0.1F, maxY = box.maxY - y + lerpedY + 0.1F;
            double minZ = box.minZ - z + lerpedZ - 0.1F, maxZ = box.maxZ - z + lerpedZ + 0.1F;

            boolean projected = false;
            for (int i = 0; i < 8; i++) {
                double cornerX = (i & 2) != 0 ? maxX : minX;
                double cornerY = (i & 1) != 0 ? maxY : minY;
                double cornerZ = (i & 4) != 0 ? maxZ : minZ;
                view.set((float) (cornerX - cameraPos.x), (float) (cornerY - cameraPos.y), (float) (cornerZ - cameraPos.z)).rotate(rotation);
                projection.transform(clip.set(view.x, view.y, view.z, 1.0F));
                if (clip.w <= 0.0F) continue;

                float invW = 1.0F / clip.w;
                double screenZ = clip.z * invW;
                if (!(screenZ > 0 && screenZ < 1)) continue;
                double screenX = (clip.x * invW * 0.5F + 0.5F) * scaledWidth;
                double screenY = (0.5F - clip.y * invW * 0.5F) * scaledHeight;
                if (!projected) {
                    bounds.set(screenX, screenY, screenZ, 0.0D);
                    projected = true;
                }
                bounds.x = Math.min(screenX, bounds.x);
                bounds.y = Math.min(screenY, bounds.y);
                bounds.z = Math.max(screenX, bounds.z);
                bounds.w = Math.max(screenY, bounds.w);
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
