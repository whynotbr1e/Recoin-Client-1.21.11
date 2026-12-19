package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.WeatherVertices;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.ArrayDeque;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.List;
import java.util.Random;

import static ru.recoin.common.util.render.WeatherVertices.withAlpha;

public class Rain extends Module {
    public static Rain getInstance() {
        return Instance.get(Rain.class);
    }

    private final SelectSetting preset = new SelectSetting("Preset", "Тип осадков")
            .value("Drizzle", "Rain", "Downpour", "Storm")
            .selected("Rain");

    private final ValueSetting density = new ValueSetting("Density", "Плотность дождя")
            .range(0.1f, 3.0f)
            .setValue(1.0f);

    private final ValueSetting radius = new ValueSetting("Radius", "Радиус зоны дождя (блоки)")
            .range(8, 64)
            .setValue(26.0f);

    private final ValueSetting altitude = new ValueSetting("Altitude", "Высота спавна капель")
            .range(6, 40)
            .setValue(16.0f);

    private final ValueSetting dropSize = new ValueSetting("Drop Size", "Масштаб капли")
            .range(0.3f, 2.5f)
            .setValue(1.0f);

    private final ValueSetting fallSpeed = new ValueSetting("Fall Speed", "Скорость падения")
            .range(0.3f, 2.5f)
            .setValue(1.0f);

    private final ValueSetting wind = new ValueSetting("Wind", "Сила ветра")
            .range(0.0f, 3.0f)
            .setValue(1.0f);

    private final ValueSetting opacity = new ValueSetting("Opacity", "Видимость капель")
            .range(0.1f, 2.0f)
            .setValue(1.0f);

    private final BooleanSetting splashes = new BooleanSetting("Splashes", "Всплески и рябь на месте удара")
            .setValue(true);

    private final BooleanSetting droplets = new BooleanSetting("Splash Droplets", "Разлетающиеся брызги")
            .setValue(true)
            .visible(splashes::isValue);

    private final BooleanSetting groundMist = new BooleanSetting("Ground Mist", "Приземная дымка")
            .setValue(true);

    private final BooleanSetting lightning = new BooleanSetting("Lightning", "Вспышки грозы")
            .setValue(false);

    private final BooleanSetting skyCheck = new BooleanSetting("Sky Check", "Дождь не идёт под крышей")
            .setValue(true);

    private final BooleanSetting onlyWhenRaining = new BooleanSetting("Only When Raining", "Только при дожде в мире")
            .setValue(false);

    private final SelectSetting colorMode = new SelectSetting("Color Mode", "Режим цвета")
            .value("Realistic", "Client", "Custom")
            .selected("Realistic");

    private final ColorSetting customColor = new ColorSetting("Color", "Цвет капель")
            .value(0xFFBFD8E6)
            .visible(() -> colorMode.isSelected("Custom"));

    private static final double GRAVITY = 22.0;
    private static final double TERMINAL_VELOCITY = 34.0;
    private static final int RIPPLE_SEGMENTS = 14;
    private static final float[] RIPPLE_COS = new float[RIPPLE_SEGMENTS + 1];
    private static final float[] RIPPLE_SIN = new float[RIPPLE_SEGMENTS + 1];
    private static final int MAX_DROPS = 4200;
    private static final int MAX_MIST = 90;
    private final List<Drop> visibleDrops = new ArrayList<>();
    private final List<Drop> drops = new ArrayList<>();
    private final List<Splash> splashList = new ArrayList<>();
    private final List<Droplet> dropletList = new ArrayList<>();
    private final List<Mist> mistList = new ArrayList<>();
    private final ArrayDeque<Drop> dropPool = new ArrayDeque<>();
    private final ArrayDeque<Splash> splashPool = new ArrayDeque<>();
    private final ArrayDeque<Droplet> dropletPool = new ArrayDeque<>();
    private final ArrayDeque<Mist> mistPool = new ArrayDeque<>();
    private final Long2IntOpenHashMap groundCache = new Long2IntOpenHashMap();
    private final BlockPos.Mutable scratchPos = new BlockPos.Mutable();
    private final Random random = new Random();
    private final transient Matrix4f particleMatrix = new Matrix4f();
    private final transient WeatherVertices vertices = new WeatherVertices();
    private final transient Vector3f rippleInner = new Vector3f();
    private final transient Vector3f rippleOuter = new Vector3f();
    private final transient Quaternionf yawRotation = new Quaternionf();
    private final transient Quaternionf tiltRotation = new Quaternionf();
    private transient double rightX, rightZ;

    private long lastFrameNanos;
    private float clock;
    private float flash;
    private float nextFlashIn = 9.0f;
    private int cacheTicks;

    static {
        for (int i = 0; i <= RIPPLE_SEGMENTS; i++) {
            double angle = Math.PI * 2.0 * i / RIPPLE_SEGMENTS;
            RIPPLE_COS[i] = (float) Math.cos(angle);
            RIPPLE_SIN[i] = (float) Math.sin(angle);
        }
    }

    public Rain() {
        super("Rain", "Rain", ModuleCategory.RENDER);
        setup(preset, density, radius, altitude, dropSize, fallSpeed, wind, opacity,
                splashes, droplets, groundMist, lightning, skyCheck, onlyWhenRaining, colorMode, customColor);
    }

    @Override
    public void activate() {
        super.activate();
        lastFrameNanos = 0L;
        clearAll();
    }

    @Override
    public void deactivate() {
        super.deactivate();
        clearAll();
    }

    private void clearAll() {
        synchronized (drops) {
            visibleDrops.clear();
            drops.clear();
        }
        splashList.clear();
        dropletList.clear();
        mistList.clear();
        groundCache.clear();
        flash = 0.0f;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) {
            clearAll();
            return;
        }
        if (++cacheTicks > 30) {
            cacheTicks = 0;
            groundCache.clear();
        }
    }

    private float presetDensity() {
        if (preset.isSelected("Drizzle")) return 0.45f;
        if (preset.isSelected("Downpour")) return 1.9f;
        if (preset.isSelected("Storm")) return 2.8f;
        return 1.0f;
    }

    private float presetWind() {
        if (preset.isSelected("Drizzle")) return 0.5f;
        if (preset.isSelected("Downpour")) return 1.35f;
        if (preset.isSelected("Storm")) return 2.4f;
        return 1.0f;
    }

    private float presetMass() {
        if (preset.isSelected("Drizzle")) return 0.55f;
        if (preset.isSelected("Downpour")) return 1.25f;
        if (preset.isSelected("Storm")) return 1.5f;
        return 1.0f;
    }

    private int targetDropCount() {
        float r = radius.getValue();
        float area = r * r * 0.0155f;
        int count = (int) (area * density.getValue() * presetDensity() * 26.0f);
        return MathHelper.clamp(count, 40, MAX_DROPS);
    }

    private int resolveColor() {
        int color;
        if (colorMode.isSelected("Custom")) {
            color = customColor.getColor();
        } else if (colorMode.isSelected("Client")) {
            color = ColorUtil.getClientColor();
        } else {
            color = 0xFFC8DCE8;
        }
        return color & 0x00FFFFFF;
    }

    private float random(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    private int surfaceY(int x, int z) {
        long key = (((long) x) << 32) ^ (z & 0xFFFFFFFFL);
        int cached = groundCache.getOrDefault(key, Integer.MIN_VALUE);
        if (cached != Integer.MIN_VALUE) return cached;

        int top;
        try {
            top = mc.world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);
        } catch (Throwable ignored) {
            top = mc.world.getBottomY();
        }
        if (groundCache.size() < 20000) groundCache.put(key, top);
        return top;
    }

    private boolean isBlocking(double x, double y, double z) {
        if (mc.world == null) return false;
        scratchPos.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
        if (!mc.world.getChunkManager().isChunkLoaded(scratchPos.getX() >> 4, scratchPos.getZ() >> 4)) return false;

        BlockState state = mc.world.getBlockState(scratchPos);
        if (!state.getFluidState().isEmpty()) return true;
        if (state.isAir()) return false;
        try {
            return !state.getCollisionShape(mc.world, scratchPos).isEmpty();
        } catch (Throwable ignored) {
            return true;
        }
    }

    private boolean isWater(double x, double y, double z) {
        if (mc.world == null) return false;
        scratchPos.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
        try {
            return !mc.world.getBlockState(scratchPos).getFluidState().isEmpty();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean skyVisible(double x, double y, double z) {
        if (!skyCheck.isValue() || mc.world == null) return true;
        scratchPos.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
        try {
            return mc.world.isSkyVisible(scratchPos);
        } catch (Throwable ignored) {
            return true;
        }
    }

    private void spawnDrop(Vec3d center, boolean fromTop) {
        float r = radius.getValue();
        double angle = random.nextDouble() * Math.PI * 2.0;
        double dist = Math.sqrt(random.nextDouble()) * r;

        double x = center.x + Math.cos(angle) * dist;
        double z = center.z + Math.sin(angle) * dist;
        double y = fromTop
                ? center.y + altitude.getValue() * random(0.75f, 1.0f)
                : center.y + random(-4.0f, altitude.getValue());

        if (!skyVisible(x, y, z)) return;

        Drop drop = dropPool.pollFirst();
        if (drop == null) drop = new Drop();
        drop.x = x;
        drop.y = y;
        drop.z = z;
        drop.vx = 0.0D;
        drop.vz = 0.0D;
        drop.mass = random(0.6f, 1.4f) * presetMass();
        drop.vy = -random(6.0f, 11.0f) * drop.mass;
        drop.phase = random(0.0f, 62.8f);
        drop.terminal = TERMINAL_VELOCITY * drop.mass;
        drop.acceleration = GRAVITY * drop.mass;
        drop.brightness = random(0.55f, 1.0f);
        drop.ground = surfaceY(MathHelper.floor(x), MathHelper.floor(z));
        drop.dead = false;
        drops.add(drop);
    }

    private void updateDrops(Vec3d center, float dt) {
        int target = targetDropCount();

        float r = radius.getValue() + 6.0f;
        float cutoffSquared = r * r;
        double ceiling = center.y + altitude.getValue() + 20.0;
        int kept = 0, countBeforeSpawn = drops.size();
        for (int i = 0; i < countBeforeSpawn; i++) {
            Drop d = drops.get(i);
            double dx = d.x - center.x;
            double dz = d.z - center.z;
            if (d.dead || dx * dx + dz * dz > cutoffSquared || d.y < d.ground - 1.0
                    || d.y > ceiling) {
                if (dropPool.size() < MAX_DROPS) dropPool.offerFirst(d);
                continue;
            }
            if (kept != i) drops.set(kept, d);
            kept++;
        }
        if (kept != countBeforeSpawn) drops.subList(kept, countBeforeSpawn).clear();

        boolean fill = drops.size() < target / 2;
        int spawnBudget = fill ? Math.min(target - drops.size(), 900) : Math.min(target - drops.size(), 260);
        for (int i = 0; i < spawnBudget; i++) {
            spawnDrop(center, !fill);
        }

        float speedMul = fallSpeed.getValue();
        float windMul = wind.getValue() * presetWind();
        double relaxation = Math.min(1.0, dt * 3.2);
        double slowPhase = clock * 0.55, fastPhase = clock * 1.7, sidePhase = clock * 0.31;

        for (int i = 0, size = drops.size(); i < size; i++) {
            Drop d = drops.get(i);

            double windX = 0.0, windZ = 0.0;
            if (windMul != 0.0F) {
                double gust = 0.65 + 0.35 * Math.sin(slowPhase + d.phase * 0.15)
                        + 0.18 * Math.sin(fastPhase + d.phase);
                windX = windMul * 3.1 * gust;
                windZ = windMul * 1.7 * Math.sin(sidePhase + d.phase * 0.05) * gust;
            }

            double drag = 1.0 - Math.min(0.92, Math.abs(d.vy) / (d.terminal));
            d.vy -= d.acceleration * drag * dt;
            if (d.vy < -d.terminal) d.vy = -d.terminal;

            d.vx += (windX - d.vx) * relaxation;
            d.vz += (windZ - d.vz) * relaxation;

            double nx = d.x + d.vx * dt * speedMul;
            double ny = d.y + d.vy * dt * speedMul;
            double nz = d.z + d.vz * dt * speedMul;


            boolean hit = false;
            if (ny <= d.ground + 2.5) {
                if (isBlocking(nx, ny, nz)) {
                    hit = true;
                } else if (ny <= d.ground - 3.0) {
                    d.dead = true;
                }
            }

            if (hit) {
                if (splashes.isValue()) addSplash(nx, ny, nz, d);
                d.dead = true;
                continue;
            }

            d.x = nx;
            d.y = ny;
            d.z = nz;
        }
    }

    private void addSplash(double x, double y, double z, Drop d) {
        if (splashList.size() > 700) return;

        double impactY = Math.floor(y) + 1.0005;
        Splash splash = splashPool.pollFirst();
        if (splash == null) splash = new Splash();
        splash.x = x;
        splash.y = impactY;
        splash.z = z;
        splash.life = 0.0f;
        splash.maxLife = random(0.30f, 0.52f);
        splash.scale = (float) (0.32 + 0.22 * d.mass);
        splash.water = isWater(x, y - 0.15, z);
        splashList.add(splash);

        if (!droplets.isValue() || dropletList.size() > 1400) return;

        int shards = splash.water ? 4 : 3;
        for (int i = 0; i < shards; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double sp = random(1.1f, 2.6f) * d.mass;
            Droplet drop = dropletPool.pollFirst();
            if (drop == null) drop = new Droplet();
            drop.x = x;
            drop.y = impactY + 0.02;
            drop.z = z;
            drop.vx = Math.cos(a) * sp * 0.45 + d.vx * 0.08;
            drop.vz = Math.sin(a) * sp * 0.45 + d.vz * 0.08;
            drop.vy = random(1.9f, 4.1f);
            drop.life = 0.0F;
            drop.maxLife = random(0.28f, 0.5f);
            dropletList.add(drop);
        }
    }

    private void updateDroplets(float dt) {
        int kept = 0;
        for (int i = 0, count = dropletList.size(); i < count; i++) {
            Droplet dr = dropletList.get(i);
            dr.life += dt;
            if (dr.life >= dr.maxLife) {
                if (dropletPool.size() < 1400) dropletPool.offerFirst(dr);
                continue;
            }
            if (kept != i) dropletList.set(kept, dr);
            kept++;
            dr.vy -= GRAVITY * 0.55 * dt;
            dr.x += dr.vx * dt;
            dr.y += dr.vy * dt;
            dr.z += dr.vz * dt;
        }
        if (kept < dropletList.size()) dropletList.subList(kept, dropletList.size()).clear();
    }

    private void updateSplashes(float dt) {
        int kept = 0;
        for (int i = 0, count = splashList.size(); i < count; i++) {
            Splash s = splashList.get(i);
            s.life += dt;
            if (s.life >= s.maxLife) {
                if (splashPool.size() < 700) splashPool.offerFirst(s);
            } else {
                if (kept != i) splashList.set(kept, s);
                kept++;
            }
        }
        if (kept < splashList.size()) splashList.subList(kept, splashList.size()).clear();
    }

    private void updateMist(Vec3d center, float dt) {
        if (!groundMist.isValue()) {
            mistList.clear();
            return;
        }

        int target = (int) MathHelper.clamp(22 * density.getValue() * presetDensity(), 6, MAX_MIST);

        for (int i = mistList.size() - 1; i >= 0; i--) {
            Mist m = mistList.get(i);
            m.life += dt;
            double dx = m.x - center.x;
            double dz = m.z - center.z;
            float r = radius.getValue();
            m.x += m.vx * dt;
            m.z += m.vz * dt;
            if (m.life > m.maxLife || dx * dx + dz * dz > r * r) {
                mistList.remove(i);
                if (mistPool.size() < MAX_MIST) mistPool.offerFirst(m);
            }
        }

        while (mistList.size() < target) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double dist = Math.sqrt(random.nextDouble()) * radius.getValue() * 0.85;
            double x = center.x + Math.cos(angle) * dist;
            double z = center.z + Math.sin(angle) * dist;
            int ground = surfaceY(MathHelper.floor(x), MathHelper.floor(z));

            Mist m = mistPool.pollFirst();
            if (m == null) m = new Mist();
            m.x = x;
            m.z = z;
            m.y = ground + random(0.05f, 0.9f);
            m.size = random(2.2f, 5.6f);
            m.maxLife = random(2.4f, 5.5f);
            m.life = random(0.0f, 1.0f);
            m.vx = random(-0.35f, 0.35f) * wind.getValue();
            m.vz = random(-0.35f, 0.35f) * wind.getValue();
            mistList.add(m);
        }
    }

    private void updateLightning(float dt) {
        if (!lightning.isValue()) {
            flash = 0.0f;
            return;
        }
        flash = Math.max(0.0f, flash - dt * 3.4f);
        nextFlashIn -= dt;
        if (nextFlashIn <= 0.0f) {
            flash = random(0.55f, 1.0f);
            nextFlashIn = random(6.0f, 16.0f);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || mc.gameRenderer == null || event.getStack() == null) return;
        if (onlyWhenRaining.isValue() && !mc.world.isRaining()) {
            clearAll();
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

        updateDrops(cam, dt);
        updateSplashes(dt);
        updateDroplets(dt);
        updateMist(cam, dt);
        updateLightning(dt);
        if (drops.isEmpty() && splashList.isEmpty() && dropletList.isEmpty() && mistList.isEmpty()) return;

        int rgb = resolveColor();
        float ambient = ambientLight(camera);
        float brightnessMul = MathHelper.clamp(ambient + flash * 0.9f, 0.0f, 1.65f);
        float alphaMul = opacity.getValue() * brightnessMul;

        MatrixStack matrices = event.getStack();
        matrices.push();

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        float cameraYaw = camera.getYaw();
        float yawRad = (float) Math.toRadians(cameraYaw);
        rightX = Math.cos(yawRad);
        rightZ = Math.sin(yawRad);
        yawRotation.rotationY(-cameraYaw * 0.017453292F);
        prepareStreaks(matrices, cam, alphaMul);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        BufferBuilder translucent = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        if (groundMist.isValue()) drawMist(translucent, matrices, cam, rgb, alphaMul);
        drawStreaks(translucent, rgb, false);
        if (splashes.isValue()) drawRipples(translucent, matrices, cam, rgb, alphaMul);
        drawBatch(translucent);

        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        BufferBuilder additive = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        drawStreaks(additive, rgb, true);
        if (splashes.isValue()) {
            drawCrowns(additive, matrices, cam, rgb, alphaMul);
            if (droplets.isValue()) drawDroplets(additive, matrices, cam, rgb, alphaMul);
        }
        drawBatch(additive);

        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();

        matrices.pop();
    }

    private static void drawBatch(BufferBuilder buffer) {
        BuiltBuffer built = buffer.endNullable();
        if (built != null) BufferRenderer.drawWithGlobalProgram(built);
    }

    private void prepareStreaks(MatrixStack ms, Vec3d cam, float alphaMul) {
        visibleDrops.clear();
        if (drops.isEmpty()) return;

        float sizeMul = dropSize.getValue();
        float r = radius.getValue();
        float fadeStart = r * 0.62f;

        for (int i = 0, size = drops.size(); i < size; i++) {
            Drop d = drops.get(i);

            double dx = d.x - cam.x;
            double dy = d.y - cam.y;
            double dz = d.z - cam.z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq > (r + 4.0) * (r + 4.0)) continue;
            double dist = Math.sqrt(distSq);

            float distanceFade = dist <= fadeStart ? 1.0f
                    : 1.0f - MathHelper.clamp((float) ((dist - fadeStart) / (r - fadeStart + 1.0f)), 0.0f, 1.0f);
            if (distanceFade <= 0.02f) continue;

            float nearFade = dist < 0.7 ? (float) (dist / 0.7) : 1.0f;

            double speed = Math.sqrt(d.vx * d.vx + d.vy * d.vy + d.vz * d.vz);
            if (speed < 0.0001) continue;

            float length = (float) MathHelper.clamp(speed * 0.055 * sizeMul, 0.16, 2.6);
            float width = (float) (0.014 + 0.019 * d.mass) * sizeMul;

            float alpha = alphaMul * d.brightness * distanceFade * nearFade;
            if (alpha * 0.42f <= 0.006f) continue;

            if (!ru.recoin.common.util.render.Render3DUtil.visibleEffect(
                    d.x, d.y, d.z, length + width + 0.1)) continue;
            visibleDrops.add(d);
            double horizontal = d.vx * rightX + d.vz * rightZ;
            float tilt = (float) Math.toDegrees(Math.atan2(horizontal, Math.abs(d.vy) + 0.0001));
            tilt = MathHelper.clamp(tilt, -55.0f, 55.0f);

            d.renderMatrix.set(ms.peek().getPositionMatrix())
                    .translate((float) dx, (float) dy, (float) dz)
                    .rotate(yawRotation)
                    .rotate(tiltRotation.rotationZ((float) Math.toRadians(-tilt)));
            d.renderAlpha = alpha;
            d.renderLength = length;
            d.renderWidth = width;
        }
    }

    private void drawStreaks(BufferBuilder buffer, int rgb, boolean highlight) {
        for (int i = 0, size = visibleDrops.size(); i < size; i++) {
            Drop d = visibleDrops.get(i);
            float alpha = d.renderAlpha * (highlight ? 0.30f : 0.42f);
            if (alpha <= 0.006f) continue;
            alpha = Math.min(alpha, 0.95f);
            float length = d.renderLength;
            float width = d.renderWidth * (highlight ? 0.45f : 1.0f);
            Matrix4f m = d.renderMatrix;

            float half = width * 0.5f;
            float top = length * 0.5f;
            float bottom = -length * 0.5f;

            int head = withAlpha(rgb, alpha);
            float headWidth = half;
            float tailWidth = half * 0.35f;

            vertices.put(buffer, m, -tailWidth, top, rgb);
            vertices.put(buffer, m, tailWidth, top, rgb);
            vertices.put(buffer, m, headWidth, bottom, head);
            vertices.put(buffer, m, -headWidth, bottom, head);

            if (!highlight) {
                float halo = half * 2.6f;
                int glow = withAlpha(rgb, alpha * 0.22f);
                vertices.put(buffer, m, -halo * 0.5f, top, rgb);
                vertices.put(buffer, m, halo * 0.5f, top, rgb);
                vertices.put(buffer, m, halo, bottom, glow);
                vertices.put(buffer, m, -halo, bottom, glow);
            } else {
                float lensTop = bottom + length * 0.34f;
                float lensWidth = half * 1.25f;
                int shine = withAlpha(0xFFFFFF, alpha * 0.85f);
                vertices.put(buffer, m, -lensWidth, lensTop, 0xFFFFFF);
                vertices.put(buffer, m, lensWidth, lensTop, 0xFFFFFF);
                vertices.put(buffer, m, lensWidth, bottom, shine);
                vertices.put(buffer, m, -lensWidth, bottom, shine);
            }

        }
    }

    private void drawRipples(BufferBuilder buffer, MatrixStack ms, Vec3d cam, int rgb, float alphaMul) {
        if (splashList.isEmpty()) return;

        for (int i = 0, size = splashList.size(); i < size; i++) {
            Splash s = splashList.get(i);
            float progress = MathHelper.clamp(s.life / s.maxLife, 0.0f, 1.0f);
            float eased = 1.0f - (1.0f - progress) * (1.0f - progress);

            float outer = s.scale * (0.18f + eased * (s.water ? 1.35f : 0.85f));
            float inner = outer * (0.55f + 0.35f * eased);
            float alpha = alphaMul * (1.0f - progress) * (s.water ? 0.5f : 0.38f);
            if (alpha <= 0.01f) continue;

            if (!ru.recoin.common.util.render.Render3DUtil.visibleEffect(s.x, s.y, s.z, outer + 0.1)) continue;
            double dx = s.x - cam.x;
            double dy = s.y - cam.y;
            double dz = s.z - cam.z;

            Matrix4f m = particleMatrix.set(ms.peek().getPositionMatrix())
                    .translate((float) dx, (float) dy, (float) dz);

            // Adjacent segments share both transformed endpoints. Preserve the final
            // sin(2*pi) sample as well as the original order of all transparent quads.
            int rim = withAlpha(rgb, alpha);
            m.transformPosition(RIPPLE_COS[0] * inner, 0, RIPPLE_SIN[0] * inner, rippleInner);
            m.transformPosition(RIPPLE_COS[0] * outer, 0, RIPPLE_SIN[0] * outer, rippleOuter);
            for (int seg = 1; seg <= RIPPLE_SEGMENTS; seg++) {
                buffer.vertex(rippleInner.x, rippleInner.y, rippleInner.z).color(rim);
                float ox = rippleOuter.x, oy = rippleOuter.y, oz = rippleOuter.z;
                float cos = RIPPLE_COS[seg], sin = RIPPLE_SIN[seg];
                m.transformPosition(cos * inner, 0, sin * inner, rippleInner);
                m.transformPosition(cos * outer, 0, sin * outer, rippleOuter);
                buffer.vertex(rippleInner.x, rippleInner.y, rippleInner.z).color(rim);
                buffer.vertex(rippleOuter.x, rippleOuter.y, rippleOuter.z).color(rgb);
                buffer.vertex(ox, oy, oz).color(rgb);
            }

        }
    }

    private void drawCrowns(BufferBuilder buffer, MatrixStack ms, Vec3d cam, int rgb, float alphaMul) {
        if (splashList.isEmpty()) return;

        for (int i = 0, size = splashList.size(); i < size; i++) {
            Splash s = splashList.get(i);
            float progress = MathHelper.clamp(s.life / s.maxLife, 0.0f, 1.0f);
            if (progress > 0.55f) continue;

            float local = progress / 0.55f;
            float height = s.scale * (0.55f * (float) Math.sin(local * Math.PI));
            float alpha = alphaMul * (1.0f - local) * 0.32f;
            if (alpha <= 0.01f || height <= 0.005f) continue;
            if (!ru.recoin.common.util.render.Render3DUtil.visibleEffect(s.x, s.y, s.z, s.scale + 0.1)) continue;

            Matrix4f m = particleMatrix.set(ms.peek().getPositionMatrix())
                    .translate((float) (s.x - cam.x), (float) (s.y - cam.y), (float) (s.z - cam.z))
                    .rotate(yawRotation);

            float base = s.scale * 0.16f;
            int tint = withAlpha(rgb, alpha);
            vertices.put(buffer, m, -base * 0.25f, height, rgb);
            vertices.put(buffer, m, base * 0.25f, height, rgb);
            vertices.put(buffer, m, base, 0.0f, tint);
            vertices.put(buffer, m, -base, 0.0f, tint);

        }
    }

    private void drawDroplets(BufferBuilder buffer, MatrixStack ms, Vec3d cam, int rgb, float alphaMul) {
        if (dropletList.isEmpty()) return;

        float sizeMul = dropSize.getValue();

        for (int i = 0, size = dropletList.size(); i < size; i++) {
            Droplet d = dropletList.get(i);
            float progress = MathHelper.clamp(d.life / d.maxLife, 0.0f, 1.0f);
            float alpha = alphaMul * (1.0f - progress) * 0.5f;
            if (alpha <= 0.01f) continue;

            double speed = Math.sqrt(d.vx * d.vx + d.vy * d.vy + d.vz * d.vz);
            float length = (float) MathHelper.clamp(speed * 0.03 * sizeMul, 0.04, 0.4);
            float width = 0.016f * sizeMul;
            if (!ru.recoin.common.util.render.Render3DUtil.visibleEffect(d.x, d.y, d.z, length + width + 0.1)) continue;

            double horizontal = d.vx * rightX + d.vz * rightZ;
            float tilt = (float) Math.toDegrees(Math.atan2(horizontal, -d.vy + 0.0001));

            Matrix4f m = particleMatrix.set(ms.peek().getPositionMatrix())
                    .translate((float) (d.x - cam.x), (float) (d.y - cam.y), (float) (d.z - cam.z))
                    .rotate(yawRotation)
                    .rotate(tiltRotation.rotationZ((float) Math.toRadians(-tilt)));

            int tint = withAlpha(rgb, alpha);
            vertices.put(buffer, m, -width * 0.4f, length * 0.5f, rgb);
            vertices.put(buffer, m, width * 0.4f, length * 0.5f, rgb);
            vertices.put(buffer, m, width, -length * 0.5f, tint);
            vertices.put(buffer, m, -width, -length * 0.5f, tint);

        }
    }

    private void drawMist(BufferBuilder buffer, MatrixStack ms, Vec3d cam, int rgb, float alphaMul) {
        if (mistList.isEmpty()) return;

        for (int i = 0, size = mistList.size(); i < size; i++) {
            Mist mist = mistList.get(i);
            float progress = MathHelper.clamp(mist.life / mist.maxLife, 0.0f, 1.0f);
            float fade = (float) Math.sin(progress * Math.PI);
            float alpha = alphaMul * fade * 0.05f;
            if (alpha <= 0.004f) continue;

            Matrix4f m = particleMatrix.set(ms.peek().getPositionMatrix())
                    .translate((float) (mist.x - cam.x), (float) (mist.y - cam.y), (float) (mist.z - cam.z))
                    .rotate(yawRotation);

            float half = mist.size * 0.5f;
            float top = mist.size * 0.42f;

            int tint = withAlpha(rgb, alpha);
            vertices.put(buffer, m, -half, top, rgb);
            vertices.put(buffer, m, half, top, rgb);
            vertices.put(buffer, m, half, 0.0f, tint);
            vertices.put(buffer, m, -half, 0.0f, tint);

        }
    }

    private float ambientLight(Camera camera) {
        try {
            int light = mc.world.getLightLevel(camera.getBlockPos());
            return MathHelper.clamp(light / 15.0f, 0.3f, 1.0f);
        } catch (Throwable ignored) {
            return 1.0f;
        }
    }

    private static final class Drop {
        final Matrix4f renderMatrix = new Matrix4f();
        float renderAlpha, renderLength, renderWidth;
        double x, y, z;
        double vx, vy, vz;
        double mass = 1.0, terminal, acceleration;
        double ground;
        float phase;
        float brightness = 1.0f;
        boolean dead;
    }

    private static final class Droplet {
        double x, y, z;
        double vx, vy, vz;
        float life;
        float maxLife = 0.4f;
    }

    private static final class Splash {
        double x, y, z;
        float life;
        float maxLife = 0.4f;
        float scale = 0.4f;
        boolean water;
    }

    private static final class Mist {
        double x, y, z;
        double vx, vz;
        float size = 3.0f;
        float life;
        float maxLife = 4.0f;
    }
}
