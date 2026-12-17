package ru.recoin.common.util.render.effects;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class BloodMesh implements AutoCloseable {
    private static final VertexFormat FORMAT = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL;
    private static final int VERTEX_SIZE = FORMAT.getVertexSize();
    private static final int UV_OFFSET = FORMAT.getOffset(VertexFormatElement.UV0);
    private static final int COLOR_OFFSET = FORMAT.getOffset(VertexFormatElement.COLOR);
    private static final int NORMAL_OFFSET = FORMAT.getOffset(VertexFormatElement.NORMAL);
    private static final int STAIN_VERTICES = 1 + BloodSimulation.STAIN_SEGMENTS * 2;
    private static final int STAIN_INDICES = BloodSimulation.STAIN_SEGMENTS * 9;
    private static final int DRIP_VERTICES = 8 * 6 + 12 * 3;
    private static final Sphere CLOSE_SPHERE = sphere(20, 8);
    private static final Sphere SMALL_SPHERE = sphere(12, 5);
    private static final Sphere MEDIUM_SPHERE = sphere(8, 3);
    private static final Sphere FAR_SPHERE = sphere(6, 3);
    private static final double[] COS = new double[BloodSimulation.STAIN_SEGMENTS];
    private static final double[] SIN = new double[BloodSimulation.STAIN_SEGMENTS];
    private static final double[] DRIP_PROGRESS = new double[9];
    private static final double[] DRIP_CURVE = new double[9];
    private static final double[] DRIP_THICKNESS = new double[9];
    private static final double[] TIP_COS = new double[13];
    private static final double[] TIP_SIN = new double[13];

    static {
        for (int i = 0; i < BloodSimulation.STAIN_SEGMENTS; i++) {
            double angle = i * Math.PI * 2.0 / BloodSimulation.STAIN_SEGMENTS;
            COS[i] = Math.cos(angle);
            SIN[i] = Math.sin(angle);
        }
        for (int i = 0; i < DRIP_PROGRESS.length; i++) {
            double progress = i / 8.0;
            DRIP_PROGRESS[i] = progress;
            DRIP_CURVE[i] = Math.sin(progress * Math.PI);
            DRIP_THICKNESS[i] = 0.80 - progress * 0.42 + Math.sin(progress * Math.PI * 3.0) * 0.08;
        }
        for (int i = 0; i < TIP_COS.length; i++) {
            double angle = i * Math.PI * 2.0 / 12;
            TIP_COS[i] = Math.cos(angle);
            TIP_SIN[i] = Math.sin(angle);
        }
    }

    private final List<BloodSimulation.Drop> sortedDrops = new ArrayList<>();
    private final FrustumIntersection frustum = new FrustumIntersection();
    private final int[] ringNormal = new int[BloodSimulation.STAIN_SEGMENTS];
    private final double[] dripLeft = new double[39];
    private final double[] dripRight = new double[27];
    private ByteBuffer buffer = MemoryUtil.memAlloc(1024 * 1024);
    private long address = MemoryUtil.memAddress(buffer);
    private ByteBuffer indexBuffer = MemoryUtil.memAlloc(256 * 1024);
    private long indexAddress = MemoryUtil.memAddress(indexBuffer);
    private int vertices;
    private int indices;
    // Each stain emits the same triangles. Drips may shift both offsets independently.
    private final long[] stainOffsets = new long[BloodSimulation.MAX_STAINS];
    private int previousStains;
    private int drawnStains;
    private double cameraX;
    private double cameraY;
    private double cameraZ;

    int build(BloodSimulation simulation, Vec3d camera, float partialTicks, boolean drips, Matrix4f viewProjection) {
        cameraX = camera.x;
        cameraY = camera.y;
        cameraZ = camera.z;
        vertices = 0;
        previousStains = Math.min(drawnStains, stainOffsets.length);
        drawnStains = 0;
        indices = 0;
        frustum.set(viewProjection);
        float partial = MathHelper.clamp(partialTicks, 0.0F, 1.0F);
        for (int i = 0, size = simulation.stains.size(); i < size; i++) {
            BloodSimulation.Stain stain = simulation.stains.get(i);
            double x = stain.position.x - cameraX;
            double y = stain.position.y - cameraY;
            double z = stain.position.z - cameraZ;
            if (x * x + y * y + z * z > 4096.0) continue;
            float bound = (float) (stain.radius * 1.7 + stain.dripLength + 0.05);
            if (frustum.testSphere((float) x, (float) y, (float) z, bound)) appendStain(stain, partial, drips);
        }
        sortedDrops.clear();
        for (int i = 0, size = simulation.drops.size(); i < size; i++) {
            BloodSimulation.Drop drop = simulation.drops.get(i);
            double x = drop.position.x - cameraX;
            double y = drop.position.y - cameraY;
            double z = drop.position.z - cameraZ;
            double distance = x * x + y * y + z * z;
            if (distance > 4096.0) continue;
            drop.prepareBasis();
            float bound = (float) (Math.max(drop.radius, drop.length) + drop.position.distanceTo(drop.previous) + 0.02);
            if (!frustum.testSphere((float) x, (float) y, (float) z, bound)) continue;
            drop.sortKey = distance;
            sortedDrops.add(drop);
        }
        sortedDrops.sort((first, second) -> Double.compare(second.sortKey, first.sortKey));
        for (int i = 0, size = sortedDrops.size(); i < size; i++) appendDrop(sortedDrops.get(i), partial);
        return indices;
    }

    ByteBuffer geometry() {
        return buffer.position(0).limit(vertices * VERTEX_SIZE);
    }

    ByteBuffer indexData() {
        return indexBuffer.position(0).limit(indices * Integer.BYTES);
    }

    private void reserve(int vertexCount, int indexCount) {
        int required = (vertices + vertexCount) * VERTEX_SIZE;
        if (required > buffer.capacity()) {
            buffer = MemoryUtil.memRealloc(buffer.clear(), Math.max(required, buffer.capacity() * 2));
            address = MemoryUtil.memAddress(buffer);
        }
        int requiredIndices = (indices + indexCount) * Integer.BYTES;
        if (requiredIndices > indexBuffer.capacity()) {
            indexBuffer = MemoryUtil.memRealloc(indexBuffer.clear(), Math.max(requiredIndices, indexBuffer.capacity() * 2));
            indexAddress = MemoryUtil.memAddress(indexBuffer);
        }
    }

    private void index(int value) {
        MemoryUtil.memPutInt(indexAddress + (long) indices++ * Integer.BYTES, value);
    }

    private void put(float x, float y, float z, float u, float v, int color, int normal) {
        long at = address + (long) vertices++ * VERTEX_SIZE;
        MemoryUtil.memPutFloat(at, x);
        MemoryUtil.memPutFloat(at + 4L, y);
        MemoryUtil.memPutFloat(at + 8L, z);
        MemoryUtil.memPutFloat(at + UV_OFFSET, u);
        MemoryUtil.memPutFloat(at + UV_OFFSET + 4L, v);
        MemoryUtil.memPutInt(at + COLOR_OFFSET, color);
        MemoryUtil.memPutInt(at + NORMAL_OFFSET, normal);
    }

    private void appendDrop(BloodSimulation.Drop drop, float partial) {
        drop.prepareBasis();
        double centerX = drop.previous.x + (drop.position.x - drop.previous.x) * partial - cameraX;
        double centerY = drop.previous.y + (drop.position.y - drop.previous.y) * partial - cameraY;
        double centerZ = drop.previous.z + (drop.position.z - drop.previous.z) * partial - cameraZ;
        double distance = centerX * centerX + centerY * centerY + centerZ * centerZ;
        double footprint = drop.radius * drop.radius * 250000.0 / Math.max(0.04, distance);
        Sphere sphere = footprint > 25.0 ? CLOSE_SPHERE : footprint > 4.0 ? SMALL_SPHERE
                : footprint > 1.0 ? MEDIUM_SPHERE : FAR_SPHERE;
        float fade = Math.min(1.0F, (drop.age + partial) * 0.7F)
                * (1.0F - BloodSimulation.smooth((drop.age + partial - 100.0F) / 20.0F));
        int color = abgr(drop.color, fade * 0.96F);
        float radius = (float) drop.radius;
        float length = (float) drop.length;
        float ux = (float) drop.ux, uy = (float) drop.uy, uz = (float) drop.uz;
        float vx = (float) drop.vx, vy = (float) drop.vy, vz = (float) drop.vz;
        float ax = (float) drop.ax, ay = (float) drop.ay, az = (float) drop.az;
        float cx = (float) centerX, cy = (float) centerY, cz = (float) centerZ;
        float light = drop.light;
        float[] template = sphere.vertices();
        int[] order = sphere.indices();
        int base = vertices;
        reserve(template.length / 3, order.length);
        for (int i = 0; i < template.length; i += 3) {
            float x = template[i], y = template[i + 1], z = template[i + 2];
            float sideX = ux * x + vx * y, sideY = uy * x + vy * y, sideZ = uz * x + vz * y;
            float nx = sideX / radius + ax * z / length;
            float ny = sideY / radius + ay * z / length;
            float nz = sideZ / radius + az * z / length;
            float scale = 1.0F / (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            put(cx + sideX * radius + ax * z * length, cy + sideY * radius + ay * z * length,
                    cz + sideZ * radius + az * z * length, 1.0F, light, color,
                    packNormal(nx * scale, ny * scale, nz * scale));
        }
        for (int value : order) index(base + value);
    }

    private static Sphere sphere(int segments, int rings) {
        float[] unique = new float[(segments + 1) * (rings + 1) * 3];
        int[] order = new int[segments * rings * 6];
        int uniqueCount = 0;
        int cursor = 0;
        for (int ring = 0; ring < rings; ring++) {
            for (int segment = 0; segment < segments; segment++) {
                int[] latitudes = {ring, ring + 1, ring + 1, ring, ring + 1, ring};
                int[] longitudes = {segment, segment, segment + 1, segment, segment + 1, segment + 1};
                for (int triangle = 0; triangle < 2; triangle++) {
                    float[] corners = new float[9];
                    for (int i = 0; i < 3; i++) {
                        int index = triangle * 3 + i;
                        double latitude = latitudes[index] * Math.PI / rings;
                        double angle = longitudes[index] * Math.PI * 2.0 / segments;
                        corners[i * 3] = (float) (Math.sin(latitude) * Math.cos(angle));
                        corners[i * 3 + 1] = (float) (Math.sin(latitude) * Math.sin(angle));
                        corners[i * 3 + 2] = (float) Math.cos(latitude);
                    }
                    if (degenerate(corners)) continue;
                    for (int i = 0; i < 3; i++) {
                        int found = -1;
                        for (int k = 0; k < uniqueCount && found < 0; k++) {
                            if (Math.abs(unique[k * 3] - corners[i * 3]) < 1.0E-5F && Math.abs(unique[k * 3 + 1] - corners[i * 3 + 1]) < 1.0E-5F
                                    && Math.abs(unique[k * 3 + 2] - corners[i * 3 + 2]) < 1.0E-5F) {
                                found = k;
                            }
                        }
                        if (found < 0) {
                            found = uniqueCount++;
                            System.arraycopy(corners, i * 3, unique, found * 3, 3);
                        }
                        order[cursor++] = found;
                    }
                }
            }
        }
        return new Sphere(Arrays.copyOf(unique, uniqueCount * 3), Arrays.copyOf(order, cursor));
    }

    private record Sphere(float[] vertices, int[] indices) {
    }

    private static boolean degenerate(float[] c) {
        return same(c, 0, 3) || same(c, 3, 6) || same(c, 0, 6);
    }

    private static boolean same(float[] c, int a, int b) {
        return Math.abs(c[a] - c[b]) < 1.0E-5F && Math.abs(c[a + 1] - c[b + 1]) < 1.0E-5F && Math.abs(c[a + 2] - c[b + 2]) < 1.0E-5F;
    }

    private void appendStain(BloodSimulation.Stain stain, float partial, boolean drips) {
        float age = stain.age + partial;
        float life = age / stain.lifetime;
        float fade = 1.0F - BloodSimulation.smooth((life - 0.72F) / 0.28F);
        float grow = 0.35F + 0.65F * BloodSimulation.smooth(age / 6.0F);
        float wet = 1.0F - BloodSimulation.smooth(age / (stain.lifetime * 0.65F));
        Vec3d normal = stain.surface.normal();
        double offsetX = normal.x * 0.0018, offsetY = normal.y * 0.0018, offsetZ = normal.z * 0.0018;
        double lift = Math.min(0.0014, stain.radius * 0.012) * wet;
        float dry = 1.0F - wet;
        int core = abgr(darken(stain.color, 1.0F - dry * 0.45F), fade * 0.96F);
        int edge = abgr(darken(stain.color, 0.62F - dry * 0.2F), fade * 0.92F);
        int transparent = abgr(stain.color, 0.0F);
        int flatNormal = packNormal((float) normal.x, (float) normal.y, (float) normal.z);
        if (grow < 1.0F || !stain.ringValid) {
            double radius = stain.radius * grow;
            buildRing(stain, radius * 0.89, offsetX, offsetY, offsetZ, stain.innerRing);
            buildRing(stain, radius, offsetX, offsetY, offsetZ, stain.outerRing);
            stain.ringValid = grow >= 1.0F;
        }
        double tilt = Math.min(0.10, 0.0014 / stain.radius) * wet;
        if (tilt == 0.0) {
            Arrays.fill(ringNormal, flatNormal);
        } else for (int i = 0; i < BloodSimulation.STAIN_SEGMENTS; i++) {
            double nx = normal.x + (stain.u.x * COS[i] + stain.v.x * SIN[i]) * tilt;
            double ny = normal.y + (stain.u.y * COS[i] + stain.v.y * SIN[i]) * tilt;
            double nz = normal.z + (stain.u.z * COS[i] + stain.v.z * SIN[i]) * tilt;
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            ringNormal[i] = length < 1.0E-5F ? 0 : packNormal((float) (nx / length), (float) (ny / length), (float) (nz / length));
        }
        float light = stain.light;
        float centerX = (float) (stain.position.x + offsetX + normal.x * lift - cameraX);
        float centerY = (float) (stain.position.y + offsetY + normal.y * lift - cameraY);
        float centerZ = (float) (stain.position.z + offsetZ + normal.z * lift - cameraZ);
        double[] inner = stain.innerRing, outer = stain.outerRing;
        reserve(STAIN_VERTICES + DRIP_VERTICES, STAIN_INDICES + DRIP_VERTICES);
        int base = vertices;
        put(centerX, centerY, centerZ, wet, light, core, flatNormal);
        for (int i = 0; i < BloodSimulation.STAIN_SEGMENTS; i++) ring(inner, i, edge, wet, light);
        for (int i = 0; i < BloodSimulation.STAIN_SEGMENTS; i++) ring(outer, i, transparent, wet, light);
        int slot = drawnStains++;
        long offsets = ((long) base << 32) | (indices & 0xffffffffL);
        if (slot < previousStains && stainOffsets[slot] == offsets) {
            indices += STAIN_INDICES;
        } else {
            if (slot < stainOffsets.length) stainOffsets[slot] = offsets;
            int innerBase = base + 1;
            int outerBase = innerBase + BloodSimulation.STAIN_SEGMENTS;
            for (int i = 0; i < BloodSimulation.STAIN_SEGMENTS; i++) {
                int next = (i + 1) % BloodSimulation.STAIN_SEGMENTS;
                index(base);
                index(innerBase + i);
                index(innerBase + next);
                index(innerBase + i);
                index(outerBase + i);
                index(outerBase + next);
                index(innerBase + i);
                index(outerBase + next);
                index(innerBase + next);
            }
        }
        if (drips && stain.dripLength > 0.008) {
            int dripBase = vertices;
            appendDrip(stain, normal, offsetX, offsetY, offsetZ, core, edge, wet, light, flatNormal);
            for (int i = dripBase; i < vertices; i++) index(i);
        }
    }

    private void appendDrip(BloodSimulation.Stain stain, Vec3d normal, double offsetX, double offsetY, double offsetZ,
                            int core, int edge, float wet, float light, int flatNormal) {
        Box bounds = stain.surface.bounds();
        Vec3d position = stain.position;
        double width = Math.min(0.013, stain.radius * 0.20);
        double horizontal = Math.sqrt(normal.x * normal.x + normal.z * normal.z);
        double acrossX = horizontal < 1.0E-9 ? 0.0 : normal.z / horizontal;
        double acrossZ = horizontal < 1.0E-9 ? 0.0 : -normal.x / horizontal;
        double curveScale = (stain.edge[7] - 0.90) * 0.025;
        for (int i = 0; i < DRIP_PROGRESS.length; i++) {
            double shift = DRIP_CURVE[i] * curveScale;
            double thickness = width * DRIP_THICKNESS[i];
            double y = position.y - stain.dripLength * DRIP_PROGRESS[i];
            dripPoint(dripLeft, i, position.x + acrossX * (shift - thickness), y, position.z + acrossZ * (shift - thickness),
                    bounds, offsetX, offsetY, offsetZ);
            dripPoint(dripRight, i, position.x + acrossX * (shift + thickness), y, position.z + acrossZ * (shift + thickness),
                    bounds, offsetX, offsetY, offsetZ);
        }
        for (int i = 0; i < 8; i++) {
            int j = i + 1;
            point(dripLeft, i, edge, wet, light, flatNormal);
            point(dripRight, i, edge, wet, light, flatNormal);
            point(dripRight, j, core, wet, light, flatNormal);
            point(dripLeft, i, edge, wet, light, flatNormal);
            point(dripRight, j, core, wet, light, flatNormal);
            point(dripLeft, j, core, wet, light, flatNormal);
        }
        double endX = MathHelper.clamp(position.x, bounds.minX, bounds.maxX);
        double endY = MathHelper.clamp(position.y - stain.dripLength, bounds.minY, bounds.maxY);
        double endZ = MathHelper.clamp(position.z, bounds.minZ, bounds.maxZ);
        float tipX = (float) (endX + offsetX + normal.x * 0.0008 * wet - cameraX);
        float tipY = (float) (endY + offsetY + normal.y * 0.0008 * wet - cameraY);
        float tipZ = (float) (endZ + offsetZ + normal.z * 0.0008 * wet - cameraZ);
        for (int i = 0; i < 13; i++) {
            dripPoint(dripLeft, i, endX + acrossX * TIP_COS[i] * width * 0.75, endY + TIP_SIN[i] * width * 1.25,
                    endZ + acrossZ * TIP_COS[i] * width * 0.75, bounds, offsetX, offsetY, offsetZ);
        }
        for (int i = 0; i < 12; i++) {
            put(tipX, tipY, tipZ, wet, light, core, flatNormal);
            point(dripLeft, i, edge, wet, light, flatNormal);
            point(dripLeft, i + 1, edge, wet, light, flatNormal);
        }
    }

    private static void dripPoint(double[] target, int index, double x, double y, double z, Box bounds,
                                  double offsetX, double offsetY, double offsetZ) {
        target[index * 3] = MathHelper.clamp(x, bounds.minX, bounds.maxX) + offsetX;
        target[index * 3 + 1] = MathHelper.clamp(y, bounds.minY, bounds.maxY) + offsetY;
        target[index * 3 + 2] = MathHelper.clamp(z, bounds.minZ, bounds.maxZ) + offsetZ;
    }

    private void point(double[] source, int index, int color, float wet, float light, int normal) {
        int i = index * 3;
        put((float) (source[i] - cameraX), (float) (source[i + 1] - cameraY), (float) (source[i + 2] - cameraZ),
                wet, light, color, normal);
    }

    private void ring(double[] source, int index, int color, float wet, float light) {
        point(source, index, color, wet, light, ringNormal[index]);
    }

    private static void buildRing(BloodSimulation.Stain stain, double radius, double offsetX, double offsetY, double offsetZ, double[] ring) {
        double stretch = Math.sqrt(stain.stretch);
        Vec3d position = stain.position;
        Box bounds = stain.surface.bounds();
        for (int i = 0; i < BloodSimulation.STAIN_SEGMENTS; i++) {
            double r = radius * stain.edge[i];
            double alongU = COS[i] * r * stretch;
            double alongV = SIN[i] * r / stretch;
            ring[i * 3] = MathHelper.clamp(position.x + stain.u.x * alongU + stain.v.x * alongV, bounds.minX, bounds.maxX) + offsetX;
            ring[i * 3 + 1] = MathHelper.clamp(position.y + stain.u.y * alongU + stain.v.y * alongV, bounds.minY, bounds.maxY) + offsetY;
            ring[i * 3 + 2] = MathHelper.clamp(position.z + stain.u.z * alongU + stain.v.z * alongV, bounds.minZ, bounds.maxZ) + offsetZ;
        }
    }

    private static int packNormal(float x, float y, float z) {
        return ((int) (MathHelper.clamp(x, -1.0F, 1.0F) * 127.0F) & 255)
                | ((int) (MathHelper.clamp(y, -1.0F, 1.0F) * 127.0F) & 255) << 8
                | ((int) (MathHelper.clamp(z, -1.0F, 1.0F) * 127.0F) & 255) << 16;
    }

    private static int darken(int color, float factor) {
        int r = Math.round((color >> 16 & 0xFF) * factor);
        int g = Math.round((color >> 8 & 0xFF) * factor * 0.92F);
        int b = Math.round((color & 0xFF) * factor * 0.85F);
        return color & 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int abgr(int color, float alpha) {
        int a = MathHelper.clamp(Math.round(alpha * 255.0F), 0, 255);
        return a << 24 | (color & 0xFF) << 16 | color & 0xFF00 | color >> 16 & 0xFF;
    }

    @Override
    public void close() {
        sortedDrops.clear();
        if (buffer != null) MemoryUtil.memFree(buffer);
        if (indexBuffer != null) MemoryUtil.memFree(indexBuffer);
        buffer = null;
        indexBuffer = null;
        address = 0L;
        indexAddress = 0L;
    }
}
