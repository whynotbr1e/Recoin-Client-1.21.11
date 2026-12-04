package ru.recoin.implement.features.modules.render.tv;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

@Getter
@Setter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class TVScreen {
    int id;
    double x, y, z;
    float yaw, pitch;
    float width, height;
    String url;
    String server;
    String dimension;

    transient TVBrowser browser;
    transient TVTexture texture;
    transient Identifier textureId;

    public TVScreen(int id, Vec3d center, float yaw, float pitch, float width, float height, String url, String server, String dimension) {
        this.id = id;
        this.yaw = yaw;
        this.pitch = pitch;
        this.width = width;
        this.height = height;
        this.url = url;
        this.server = server;
        this.dimension = dimension;
        setCenter(center);
    }

    public Vec3d center() {
        return new Vec3d(x, y, z);
    }

    public void setCenter(Vec3d center) {
        x = center.x;
        y = center.y;
        z = center.z;
    }

    public Vec3d normal() {
        float yawRad = yaw * MathHelper.RADIANS_PER_DEGREE;
        float pitchRad = pitch * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(-MathHelper.sin(yawRad) * MathHelper.cos(pitchRad), -MathHelper.sin(pitchRad), MathHelper.cos(yawRad) * MathHelper.cos(pitchRad));
    }

    public Vec3d right() {
        float yawRad = yaw * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(MathHelper.cos(yawRad), 0.0D, MathHelper.sin(yawRad));
    }

    public Vec3d up() {
        return normal().crossProduct(right()).normalize();
    }

    public int pixelHeight(int resolution) {
        return Math.max(64, resolution);
    }

    public int pixelWidth(int resolution) {
        return Math.max(64, Math.round(pixelHeight(resolution) * width / Math.max(0.01F, height)));
    }

    public double[] raycast(Vec3d origin, Vec3d direction, double maxDistance) {
        Vec3d normal = normal();
        double denominator = direction.dotProduct(normal);
        if (denominator >= -1.0E-6D) return null;
        double distance = center().subtract(origin).dotProduct(normal) / denominator;
        if (distance < 0.0D || distance > maxDistance) return null;
        Vec3d local = origin.add(direction.multiply(distance)).subtract(center());
        double u = local.dotProduct(right()) / width + 0.5D;
        double v = 0.5D - local.dotProduct(up()) / height;
        if (u < 0.0D || u > 1.0D || v < 0.0D || v > 1.0D) return null;
        return new double[]{u, v, distance};
    }
}
