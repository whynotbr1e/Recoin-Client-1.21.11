package ru.recoin.implement.features.modules.render;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class LineGlyphs extends Module {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final float FADE_OUT = 0.55F;

    private final ValueSetting count = new ValueSetting("Количество линий", "Максимум видимых глифов")
            .range(10, 200).step(5).setValue(70);
    private final ValueSetting distance = new ValueSetting("Дальность линий", "Радиус появления глифов в блоках")
            .range(8, 32).step(1).setValue(24);
    private final ValueSetting length = new ValueSetting("Длина линий", "Максимальное число звеньев у глифа")
            .range(4, 17).step(1).setValue(12);
    private final BooleanSetting slow = new BooleanSetting("Медленные линии", "Замедляет рост глифов");
    private final BooleanSetting useTheme = new BooleanSetting("Цвет темы", "Использовать цвета текущей темы Recoin").setValue(true);
    private final ColorSetting color = new ColorSetting("Цвет линий", "Собственный цвет глифов").setColor(0xFF769CFF);

    private final List<Glyph> glyphs = new ArrayList<>();
    private ClientWorld world;
    private long lastFrame;
    private float spawnBudget;

    public LineGlyphs() {
        super("LineGlyphs", "Line Glyphs", ModuleCategory.RENDER);
        color.visible(() -> !useTheme.isValue());
        setup(count, distance, length, slow, useTheme, color);
    }

    @Override
    public void deactivate() {
        glyphs.clear();
        world = null;
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) return;
        long now = System.nanoTime();
        if (world != mc.world) {
            world = mc.world;
            glyphs.clear();
            lastFrame = now;
            spawnBudget = 1.0F;
        }
        float elapsed = Math.min(0.05F, (now - lastFrame) * 1e-9F);
        lastFrame = now;
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        float range = distance.getValue();
        float speed = slow.isValue() ? 8.0F : 16.0F;
        int maxGlyphs = count.getInt();
        glyphs.removeIf(glyph -> {
            glyph.age += elapsed;
            return glyph.age > glyph.pathLength / speed + FADE_OUT || glyph.points[0].squaredDistanceTo(camera) > (range + 6.0) * (range + 6.0);
        });
        if (glyphs.size() > maxGlyphs) glyphs.subList(maxGlyphs, glyphs.size()).clear();

        spawnBudget = Math.min(4.0F, spawnBudget + elapsed * 80.0F);
        while (glyphs.size() < maxGlyphs && spawnBudget >= 1.0F) {
            spawnBudget -= 1.0F;
            Glyph glyph = spawn(camera, range);
            if (glyph != null) glyphs.add(glyph);
        }

        int tint = useTheme.isValue() ? ColorUtil.fade(0) : color.getColor();
        int core = ColorUtil.overCol(tint, 0xFFFFFFFF, 0.45F);
        for (Glyph glyph : glyphs) drawGlyph(glyph, camera, range, speed, tint, core);
    }

    private Glyph spawn(Vec3d camera, float range) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double angle = random.nextDouble(Math.TAU);
        double radius = random.nextDouble(5.0D, range);
        int x = MathHelper.floor(camera.x + Math.cos(angle) * radius);
        int z = MathHelper.floor(camera.z + Math.sin(angle) * radius);
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return null;
        int surface = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        int y = (Math.abs(surface - camera.y) < 10.0D ? surface : MathHelper.floor(camera.y) - 3) + random.nextInt(1, 7);
        Vec3d origin = Vec3d.ofCenter(new BlockPos(x, y, z));
        if (!clear(origin)) return null;

        int segments = random.nextInt(Math.max(2, length.getInt() / 2), length.getInt() + 1);
        List<Vec3d> points = new ArrayList<>(segments + 1);
        points.add(origin);
        Direction previous = null;
        float pathLength = 0.0F;
        for (int step = 0; step < segments; step++) {
            Vec3d start = points.getLast();
            int first = random.nextInt(DIRECTIONS.length);
            boolean found = false;
            for (int turn = 0; turn < DIRECTIONS.length; turn++) {
                Direction direction = DIRECTIONS[(first + turn) % DIRECTIONS.length];
                if (previous != null && previous.getAxis() == direction.getAxis()) continue;
                double size = random.nextBoolean() ? 0.85D : 1.55D;
                Vec3d end = start.add(direction.getOffsetX() * size, direction.getOffsetY() * size, direction.getOffsetZ() * size);
                if (!clear(end) || !clear(start.lerp(end, 0.5D))) continue;
                points.add(end);
                pathLength += (float) size;
                previous = direction;
                found = true;
                break;
            }
            if (!found) break;
        }
        return points.size() < 3 ? null : new Glyph(points.toArray(Vec3d[]::new), pathLength);
    }

    private boolean clear(Vec3d point) {
        BlockPos pos = BlockPos.ofFloored(point);
        return world.isChunkLoaded(pos) && world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
    }

    private static void drawGlyph(Glyph glyph, Vec3d camera, float range, float speed, int tint, int core) {
        float visibleLength = Math.min(glyph.pathLength, glyph.age * speed);
        float fade = Math.min(1.0F, glyph.age / 0.3F)
                * Math.clamp(1.0F - (glyph.age - glyph.pathLength / speed) / FADE_OUT, 0.0F, 1.0F);
        fade *= Math.clamp((range + 4.0F - (float) glyph.points[0].distanceTo(camera)) / 8.0F, 0.0F, 1.0F);
        if (fade < 0.005F) return;

        float travelled = 0.0F;
        float from = fade * 0.22F;
        for (int index = 1; index < glyph.points.length && travelled < visibleLength; index++) {
            Vec3d start = glyph.points[index - 1];
            Vec3d end = glyph.points[index];
            float size = glyph.lengths[index];
            float shown = Math.min(size, visibleLength - travelled);
            float to = fade * (0.22F + 0.78F * (travelled + shown) / visibleLength);
            Vec3d tip = shown == size ? glyph.tips[index] : start.lerp(end, shown / size);
            Render3DUtil.drawLineGradient(start, tip, ColorUtil.multAlpha(tint, from * 0.24F), ColorUtil.multAlpha(tint, to * 0.24F), 3.2F, true);
            Render3DUtil.drawLineGradient(start, tip, ColorUtil.multAlpha(core, from * 0.92F), ColorUtil.multAlpha(core, to * 0.92F), 1.2F, true);
            from = to;
            travelled += size;
        }
    }

    private static final class Glyph {
        private final Vec3d[] points;
        private final float pathLength;
        private final float[] lengths;
        private final Vec3d[] tips;
        private float age;

        private Glyph(Vec3d[] points, float pathLength) {
            this.points = points;
            lengths = new float[points.length];
            tips = new Vec3d[points.length];
            for (int i = 1; i < points.length; i++) {
                lengths[i] = (float) points[i - 1].distanceTo(points[i]);
                tips[i] = points[i - 1].lerp(points[i], 1.0);
            }
            this.pathLength = pathLength;
        }
    }
}
