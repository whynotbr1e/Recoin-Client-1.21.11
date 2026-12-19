package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.WeatherVertices;
import ru.recoin.common.util.render.pipeline.WinterPipeline;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.FogEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static ru.recoin.common.util.render.WeatherVertices.withAlpha;

public final class Winter extends Module {
    private static final Matrix4f curProj = new Matrix4f();
    private static final Matrix4f curView = new Matrix4f();
    private static final Vector3f curCam = new Vector3f();
    private static float curFov = 70.0F;
    private static boolean hasCurrent;
    private static final Matrix4f inverseProjection = new Matrix4f();
    private static final Matrix4f cameraRotation = new Matrix4f();
    private static final Vector3f cameraPosition = new Vector3f();
    private static final WinterPipeline pipeline = new WinterPipeline();
    private static final long startTime = System.currentTimeMillis();

    private static final int BASE_SNOW_COUNT = 3000;
    private static final float SNOW_RADIUS = 38.0F;
    private static final float SNOW_DENSITY = 1.0F;
    private static final float WIND = 1.0F;
    private static final float FALL_SPEED = 1.0F;
    private static final float SNOW_COVERAGE = 1.0F;
    private static final float FOG_DISTANCE = 54.0F;
    private static final boolean FALLING_SNOW = true;
    private static final boolean COLD_GRADING = true;
    private static final boolean WORLD_SNOW = true;
    private static final boolean SPARKLES = true;
    private static final boolean WINTER_FOG = true;
    private static final float[] ARM_COS = new float[6];
    private static final float[] ARM_SIN = new float[6];
    private static final float[] BRANCH1_COS = new float[6];
    private static final float[] BRANCH1_SIN = new float[6];
    private static final float[] BRANCH1_NEG_SIN = new float[6];
    private static final float[] BRANCH2_COS = new float[6];
    private static final float[] BRANCH2_SIN = new float[6];
    private static final float[] BRANCH2_NEG_SIN = new float[6];
    private static final float[] STAR_COS = new float[2];
    private static final float[] STAR_SIN = new float[2];

    static {
        for (int i = 0; i < 6; i++) {
            double angle = i * (Math.PI / 3.0);
            ARM_COS[i] = (float) Math.cos(angle);
            ARM_SIN[i] = (float) Math.sin(angle);
            double bAngle1 = angle + Math.PI / 3.0;
            BRANCH1_COS[i] = (float) Math.cos(bAngle1);
            BRANCH1_SIN[i] = (float) Math.sin(bAngle1);
            BRANCH1_NEG_SIN[i] = (float) -Math.sin(bAngle1);
            double bAngle2 = angle - Math.PI / 3.0;
            BRANCH2_COS[i] = (float) Math.cos(bAngle2);
            BRANCH2_SIN[i] = (float) Math.sin(bAngle2);
            BRANCH2_NEG_SIN[i] = (float) -Math.sin(bAngle2);
        }
        for (int i = 0; i < 2; i++) {
            float angle = (float) (Math.PI / 4.0 + i * Math.PI / 2.0);
            STAR_COS[i] = (float) Math.cos(angle);
            STAR_SIN[i] = (float) Math.sin(angle);
        }
    }

    private static final int SNOW = WeatherVertices.rgb(0.96F, 0.98F, 1.0F);
    private static final int TIP = WeatherVertices.rgb(0.92F, 0.96F, 1.0F);
    private static final int EDGE = WeatherVertices.rgb(0.90F, 0.95F, 1.0F);
    private final transient WeatherVertices vertices = new WeatherVertices();
    private final Matrix4f flakeMatrix = new Matrix4f();
    private final Quaternionf flakeRotation = new Quaternionf();

    private final java.util.ArrayDeque<Snowflake> recycled = new java.util.ArrayDeque<>();
    private final List<Snowflake> snowflakes = new ArrayList<>();
    private final Random random = new Random();
    private long lastFrameNanos;
    private float clock;
    private ClientWorld snowWorld;

    public Winter() {
        super("Winter", "Winter", ModuleCategory.RENDER);
    }

    public static Winter getInstance() {
        return Instance.get(Winter.class);
    }

    private int getTargetSnowCount() {
        return (int) MathHelper.clamp(BASE_SNOW_COUNT * SNOW_DENSITY, 500, 4500);
    }

    @Override
    public void activate() {
        super.activate();
        hasCurrent = false;
        lastFrameNanos = 0L;
        clock = 0.0f;
        snowWorld = mc.world;
        synchronized (snowflakes) {
            snowflakes.clear();
            recycled.clear();
            if (FALLING_SNOW && mc.player != null) {
                Vec3d p = mc.player.getEyePos();
                int target = getTargetSnowCount();
                for (int i = 0; i < target; i++) {
                    spawnSnowflake(p, SNOW_RADIUS, false);
                }
            }
        }
    }

    @Override
    public void clearWorldState() {
        pipeline.close();
        hasCurrent = false;
        snowWorld = null;
        synchronized (snowflakes) {
            snowflakes.clear();
            recycled.clear();
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world != snowWorld) {
            synchronized (snowflakes) {
                snowflakes.clear();
                recycled.clear();
            }
            snowWorld = mc.world;
            lastFrameNanos = 0L;
        }
    }

    @EventHandler
    public void onFog(FogEvent event) {
        Atmosphere atmosphere = Atmosphere.getInstance();
        if (atmosphere != null && atmosphere.isState()) return;
        if (!isState() || !WINTER_FOG) return;
        WorldTweaks wt = WorldTweaks.getInstance();
        if (wt != null && wt.customFogEnabled()) return;

        event.setDistance(FOG_DISTANCE);
        event.setColor(0xFFD5E2F0);
        event.cancel();
    }

    public static void updateMatrices(Matrix4f positionMatrix, Matrix4f projectionMatrix, Camera camera, float fov) {
        Winter mod = getInstance();
        if (mod == null || !mod.isState() || camera == null || positionMatrix == null || projectionMatrix == null) {
            hasCurrent = false;
            return;
        }
        if (mc.gameRenderer.isRenderingPanorama()) {
            hasCurrent = false;
            return;
        }

        curProj.set(projectionMatrix);
        curView.set(positionMatrix);

        Vec3d p = camera.getCameraPos();
        curCam.set((float) p.x, (float) p.y, (float) p.z);
        curFov = fov;
        hasCurrent = true;
    }

    public static void render() {
        Winter mod = getInstance();
        if (mod == null || !mod.isState() || mc.world == null || mc.gameRenderer == null) {
            return;
        }

        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;

        float cachedFov = LegacyRenderSystem.getLastFov();
        float fov = cachedFov > 0.0F ? cachedFov : (mc.options != null ? mc.options.getFov().getValue().floatValue() : 70.0F);

        Matrix4f proj = mc.gameRenderer.getBasicProjectionMatrix(fov);
        if (proj == null) return;

        Matrix4f invProj = inverseProjection.set(proj).invert();
        Matrix4f viewRot = cameraRotation.rotation(camera.getRotation());

        Vec3d p = camera.getCameraPos();
        Vector3f camPos = cameraPosition.set((float) p.x, (float) p.y, (float) p.z);
        float time = (float) ((System.currentTimeMillis() - startTime) / 1000.0);

        float snowAmt = WORLD_SNOW ? SNOW_COVERAGE : 0.0f;
        float sparkleInt = (WORLD_SNOW && SPARKLES) ? 0.85f : 0.0f;
        float cold = COLD_GRADING ? 0.85f : 0.0f;

        float fogActive = WINTER_FOG ? 1.0f : 0.0f;
        float fogStart = 9.0f;
        float fogEnd = FOG_DISTANCE;
        float fogR = 0.78f, fogG = 0.85f, fogB = 0.94f, fogA = 0.54f;

        pipeline.draw(proj, invProj, viewRot, camPos, fov, time,
                snowAmt, sparkleInt, 0.0f, 0.0f, 0.45f, cold,
                fogStart, fogEnd, fogActive, fogR, fogG, fogB, fogA,
                null, 0);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        Atmosphere atmosphere = Atmosphere.getInstance();
        if (atmosphere != null && atmosphere.isState()) return;
        if (!isState() || !FALLING_SNOW || mc.player == null || mc.world == null || mc.gameRenderer == null || event.getStack() == null) {
            return;
        }

        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;

        long now = System.nanoTime();
        if (lastFrameNanos == 0L) lastFrameNanos = now;
        float dt = (float) ((now - lastFrameNanos) / 1_000_000_000.0);
        lastFrameNanos = now;
        dt = MathHelper.clamp(dt, 0.0f, 0.05f);
        clock += dt;

        Vec3d cam = camera.getCameraPos();
        updateSnowflakes(cam, dt);

        if (snowflakes.isEmpty()) return;

        MatrixStack matrices = event.getStack();
        matrices.push();

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        renderSnowflakes(matrices, camera, cam);

        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();

        matrices.pop();
    }

    private void updateSnowflakes(Vec3d center, float dt) {
        float speedMul = FALL_SPEED;
        float windMul = WIND;
        int target = getTargetSnowCount();

        synchronized (snowflakes) {
            int live = 0, count = snowflakes.size();
            for (int i = 0; i < count; i++) {
                Snowflake s = snowflakes.get(i);
                double dx = s.x - center.x, dz = s.z - center.z;
                if (dx * dx + dz * dz > (SNOW_RADIUS + 8.0F) * (SNOW_RADIUS + 8.0F)
                        || s.y < center.y - 14.0 || s.y > center.y + 28.0) {
                    if (recycled.size() < target) recycled.addLast(s);
                    continue;
                }
                if (live != i) snowflakes.set(live, s);
                live++;
            }
            if (live != count) snowflakes.subList(live, count).clear();

            boolean fill = snowflakes.size() < target / 2;
            int spawnBudget = fill ? Math.min(target - snowflakes.size(), 400) : Math.min(target - snowflakes.size(), 120);
            for (int i = 0; i < spawnBudget; i++) {
                spawnSnowflake(center, SNOW_RADIUS, !fill && random.nextFloat() > 0.25F);
            }

            double gust = Math.sin(clock * 0.45) * 0.45 + Math.sin(clock * 1.25) * 0.20;
            double windX = windMul * (0.80 + gust * 0.5);
            double windZ = windMul * (0.40 + Math.cos(clock * 0.38) * 0.35);

            for (int i = 0, size = snowflakes.size(); i < size; i++) {
                Snowflake s = snowflakes.get(i);
                double swayX = Math.sin(clock * s.swayFreq + s.phase) * s.swayAmp;
                double swayZ = Math.cos(clock * s.swayFreq * 0.78 + s.phase * 0.65) * s.swayAmp;

                double vx = (windX + swayX) * s.weight;
                double vz = (windZ + swayZ) * s.weight;
                double vy = -speedMul * 0.95 * (1.3 + 0.8 * s.weight);


                s.x += vx * dt;
                s.y += vy * dt;
                s.z += vz * dt;
                s.rotation += s.rotSpeed * dt;
            }
        }
    }

    private void spawnSnowflake(Vec3d center, float radius, boolean fromTop) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double dist = Math.sqrt(random.nextDouble()) * radius;
        double x = center.x + Math.cos(angle) * dist;
        double z = center.z + Math.sin(angle) * dist;
        double y = fromTop
                ? center.y + 16.0 + random.nextFloat() * 8.0
                : center.y + random.nextFloat() * 26.0 - 8.0;

        Snowflake s = recycled.pollLast();
        if (s == null) s = new Snowflake();
        s.x = x;
        s.y = y;
        s.z = z;
        s.weight = 0.55f + random.nextFloat() * 0.85f;
        s.baseSize = 0.08f + random.nextFloat() * 0.18f;
        s.phase = random.nextFloat() * 62.8f;
        s.swayAmp = 0.55f + random.nextFloat() * 0.65f;
        s.swayFreq = 1.3f + random.nextFloat() * 1.5f;
        s.rotSpeed = (random.nextFloat() - 0.5f) * 90.0f;
        s.rotation = random.nextFloat() * 360.0f;
        s.alpha = 0.75f + random.nextFloat() * 0.25f;
        s.type = random.nextInt(3);

        snowflakes.add(s);
    }

    private void renderSnowflakes(MatrixStack ms, Camera camera, Vec3d cam) {
        var buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        Matrix4f base = ms.peek().getPositionMatrix();
        Quaternionf cameraRotation = camera.getRotation();

        synchronized (snowflakes) {
            for (int i = 0, size = snowflakes.size(); i < size; i++) {
                Snowflake s = snowflakes.get(i);
                double dx = s.x - cam.x;
                double dy = s.y - cam.y;
                double dz = s.z - cam.z;
                double distSq = dx * dx + dy * dy + dz * dz;
                if (distSq > (SNOW_RADIUS + 4.0) * (SNOW_RADIUS + 4.0) || distSq < 0.20) continue;

                if (!ru.recoin.common.util.render.Render3DUtil.visibleEffect(
                        s.x, s.y, s.z, 2.0 * s.baseSize + 0.1)) continue;
                double dist = Math.sqrt(distSq);
                float distFade = dist < 0.85 ? (float) (dist / 0.85) : (dist > SNOW_RADIUS * 0.75f ? 1.0f - (float) ((dist - SNOW_RADIUS * 0.75f) / (SNOW_RADIUS * 0.25f)) : 1.0f);
                float a = s.alpha * distFade;
                if (a <= 0.01f) continue;

                Matrix4f m = flakeMatrix.set(base).translate((float) dx, (float) dy, (float) dz)
                        .rotate(cameraRotation).rotate(flakeRotation.rotationZ(s.rotation * 0.017453292F));

                if (s.type == 0) {
                    drawCrystalFlake(buffer, m, s, a);
                } else if (s.type == 1) {
                    drawStarFlake(buffer, m, s.baseSize, a);
                } else {
                    drawFluffyFlake(buffer, m, s.baseSize, a);
                }
            }
        }

        var built = buffer.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
    }

    // Only the detailed crystal has enough fixed geometry to justify a cache.
    // Build it on first visibility, and reuse its array across snowflake respawns.
    private static void buildCrystal(float[] xy, float size) {
        int cursor = 0;
        float armLen = size * 0.55f;
        float armWidth = size * 0.06f;
        float branchLen = size * 0.22f;
        float branchWidth = size * 0.045f;

        float cr = size * 0.12f;
        xy[cursor++] = -cr; xy[cursor++] = -cr;
        xy[cursor++] = cr; xy[cursor++] = -cr;
        xy[cursor++] = cr; xy[cursor++] = cr;
        xy[cursor++] = -cr; xy[cursor++] = cr;

        for (int i = 0; i < 6; i++) {
            float cos = ARM_COS[i];
            float sin = ARM_SIN[i];
            float px = -sin * armWidth * 0.5f;
            float py = cos * armWidth * 0.5f;

            float tipX = cos * armLen;
            float tipY = sin * armLen;

            xy[cursor++] = -px; xy[cursor++] = -py;
            xy[cursor++] = px; xy[cursor++] = py;
            xy[cursor++] = tipX + px * 0.5f; xy[cursor++] = tipY + py * 0.5f;
            xy[cursor++] = tipX - px * 0.5f; xy[cursor++] = tipY - py * 0.5f;

            float nodeDist = armLen * 0.55f;
            float nodeX = cos * nodeDist;
            float nodeY = sin * nodeDist;

            float bx1 = BRANCH1_COS[i] * branchLen;
            float by1 = BRANCH1_SIN[i] * branchLen;
            float bpx1 = BRANCH1_NEG_SIN[i] * branchWidth * 0.5f;
            float bpy1 = BRANCH1_COS[i] * branchWidth * 0.5f;

            xy[cursor++] = nodeX - bpx1; xy[cursor++] = nodeY - bpy1;
            xy[cursor++] = nodeX + bpx1; xy[cursor++] = nodeY + bpy1;
            xy[cursor++] = nodeX + bx1 + bpx1 * 0.4f; xy[cursor++] = nodeY + by1 + bpy1 * 0.4f;
            xy[cursor++] = nodeX + bx1 - bpx1 * 0.4f; xy[cursor++] = nodeY + by1 - bpy1 * 0.4f;

            float bx2 = BRANCH2_COS[i] * branchLen;
            float by2 = BRANCH2_SIN[i] * branchLen;
            float bpx2 = BRANCH2_NEG_SIN[i] * branchWidth * 0.5f;
            float bpy2 = BRANCH2_COS[i] * branchWidth * 0.5f;

            xy[cursor++] = nodeX - bpx2; xy[cursor++] = nodeY - bpy2;
            xy[cursor++] = nodeX + bpx2; xy[cursor++] = nodeY + bpy2;
            xy[cursor++] = nodeX + bx2 + bpx2 * 0.4f; xy[cursor++] = nodeY + by2 + bpy2 * 0.4f;
            xy[cursor++] = nodeX + bx2 - bpx2 * 0.4f; xy[cursor++] = nodeY + by2 - bpy2 * 0.4f;
        }
    }

    private void drawCrystalFlake(BufferBuilder b, Matrix4f m, Snowflake flake, float a) {
        if (flake.crystal == null || flake.crystalSize != flake.baseSize) {
            if (flake.crystal == null) flake.crystal = new float[(4 + 6 * 12) * 2];
            buildCrystal(flake.crystal, flake.baseSize);
            flake.crystalSize = flake.baseSize;
        }
        float[] xy = flake.crystal;
        int core = withAlpha(SNOW, a);
        int tip = withAlpha(TIP, a * 0.85F);
        int node = withAlpha(SNOW, a * 0.9F);
        int edge = withAlpha(EDGE, a * 0.65F);
        crystalQuad(b, m, xy, 0, core, core);
        for (int i = 8; i < xy.length; i += 24) {
            crystalQuad(b, m, xy, i, core, tip);
            crystalQuad(b, m, xy, i + 8, node, edge);
            crystalQuad(b, m, xy, i + 16, node, edge);
        }
    }

    private void crystalQuad(BufferBuilder b, Matrix4f m, float[] xy, int i, int start, int end) {
        vertices.put(b, m, xy[i], xy[i + 1], start);
        vertices.put(b, m, xy[i + 2], xy[i + 3], start);
        vertices.put(b, m, xy[i + 4], xy[i + 5], end);
        vertices.put(b, m, xy[i + 6], xy[i + 7], end);
    }

    private void drawStarFlake(BufferBuilder b, Matrix4f m, float size, float a) {
        int core = withAlpha(SNOW, a);
        int side = withAlpha(SNOW, a * 0.8F);
        float h = size * 0.55f;
        float w = size * 0.08f;
        vertices.put(b, m, -w, 0.0f, core);
        vertices.put(b, m, w, 0.0f, core);
        vertices.put(b, m, 0.0f, h, EDGE);
        vertices.put(b, m, 0.0f, -h, EDGE);

        vertices.put(b, m, 0.0f, -w, core);
        vertices.put(b, m, 0.0f, w, core);
        vertices.put(b, m, h, 0.0f, EDGE);
        vertices.put(b, m, -h, 0.0f, EDGE);

        float hd = h * 0.65f;
        float wd = w * 0.7f;
        for (int i = 0; i < 2; i++) {
            float cos = STAR_COS[i];
            float sin = STAR_SIN[i];
            float px = -sin * wd;
            float py = cos * wd;
            vertices.put(b, m, -px, -py, side);
            vertices.put(b, m, px, py, side);
            vertices.put(b, m, cos * hd, sin * hd, EDGE);
            vertices.put(b, m, -cos * hd, -sin * hd, EDGE);
        }
    }

    private void drawFluffyFlake(BufferBuilder b, Matrix4f m, float size, float a) {
        int core = withAlpha(SNOW, a);
        int side = withAlpha(SNOW, a * 0.7F);
        float hs = size * 0.5f;
        float qs = size * 0.22f;
        vertices.put(b, m, -qs, -qs, core);
        vertices.put(b, m, qs, -qs, core);
        vertices.put(b, m, qs, qs, core);
        vertices.put(b, m, -qs, qs, core);

        float hw = size * 0.08f;
        vertices.put(b, m, -hw, 0.0f, side);
        vertices.put(b, m, hw, 0.0f, side);
        vertices.put(b, m, 0.0f, hs, EDGE);
        vertices.put(b, m, 0.0f, -hs, EDGE);

        vertices.put(b, m, 0.0f, -hw, side);
        vertices.put(b, m, 0.0f, hw, side);
        vertices.put(b, m, hs, 0.0f, EDGE);
        vertices.put(b, m, -hs, 0.0f, EDGE);
    }

    private static final class Snowflake {
        double x, y, z;
        float baseSize;
        float crystalSize;
        float[] crystal;
        float phase;
        float rotation;
        float rotSpeed;
        float alpha;
        float swayAmp;
        float swayFreq;
        float weight;
        int type;
    }
}
