package ru.recoin.implement.features.modules.render;

import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.pipeline.SkyLightningPipeline;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class WorldLightning extends Module {
    private static final int MAX_BOLTS = SkyLightningPipeline.MAX_BOLTS;

    private final BooleanSetting advanced = new BooleanSetting("Расширенные", "Открывает ручные параметры шторма");
    private final SelectSetting source = new SelectSetting("Источник шторма", "Ручной шторм или настоящая гроза")
            .value("Manual", "Weather").selected("Manual");
    private final ValueSetting stormPower = new ValueSetting("Сила шторма", "Интенсивность и скорость разрядов")
            .setValue(0.5F).range(0.0F, 1.0F).visible(() -> advanced.isValue() && source.isSelected("Manual"));
    private final ValueSetting strikeRate = new ValueSetting("Частота ударов", "Множитель частоты молний")
            .setValue(1.0F).range(0.25F, 4.0F).visible(advanced::isValue);
    private final ColorSetting boltColor = new ColorSetting("Цвет молнии", "Цвет свечения молнии и облаков")
            .setColor(0xFFB9C8FF).visible(advanced::isValue);
    private final ValueSetting boltWidth = new ValueSetting("Толщина молнии", "Ширина светящегося ядра")
            .setValue(1.6F).range(0.5F, 5.0F).visible(advanced::isValue);
    private final ValueSetting boltBranches = new ValueSetting("Ветви молнии", "Количество боковых разрядов")
            .setValue(4.0F).range(0.0F, 7.0F).step(1.0F).visible(advanced::isValue);
    private final List<Bolt> bolts = new ArrayList<>();
    private final float[] boltA = new float[MAX_BOLTS * 4];
    private final float[] boltB = new float[MAX_BOLTS * 4];
    private final Random random = new Random();
    private long nextStrikeAt;
    private Object strikeWorld;

    public WorldLightning() {
        super("WorldLightning", "World Lightning", ModuleCategory.RENDER);
        setup(advanced, source, stormPower, strikeRate, boltColor, boltWidth, boltBranches);
    }

    public static WorldLightning getInstance() {
        return Instance.get(WorldLightning.class);
    }

    @Override
    public void activate() {
        bolts.clear();
        nextStrikeAt = 0L;
        strikeWorld = mc.world;
    }

    @Override
    public void clearWorldState() {
        SkyLightningPipeline.getInstance().close();
        bolts.clear();
        nextStrikeAt = 0L;
        strikeWorld = null;
    }

    public void renderSky(Framebuffer target, Camera camera) {
        if (mc.world == null || camera == null) return;
        if (strikeWorld != mc.world) {
            bolts.clear();
            strikeWorld = mc.world;
            nextStrikeAt = 0L;
        }

        long now = System.currentTimeMillis();
        float power = source.isSelected("Weather")
                ? (mc.world.isThundering() && mc.world.isRaining() ? 1.0F : 0.0F)
                : (advanced.isValue() ? stormPower.getValue() : 0.5F);
        if (power > 0.0F && now >= nextStrikeAt) {
            spawnBolt(camera, now, power);
            float rate = Math.max(0.25F, strikeRate.getValue());
            long interval = (long) (2600.0F / (rate * (0.25F + power * 0.75F)));
            nextStrikeAt = now + Math.max(500L, interval / 2 + (long) (random.nextDouble() * interval));
        }

        bolts.removeIf(bolt -> now - bolt.bornAt >= bolt.lifetime);
        if (bolts.isEmpty()) return;

        int count = 0;
        for (Bolt bolt : bolts) {
            int i = count * 4;
            boltA[i] = bolt.azimuth;
            boltA[i + 1] = bolt.top;
            boltA[i + 2] = bolt.bottom;
            boltA[i + 3] = bolt.seed;
            bolt.evaluate(now - bolt.bornAt, boltB, i);
            boltB[i + 3] = bolt.lean;
            count++;
        }
        float fov = LegacyRenderSystem.getLastFov();
        if (fov <= 0.0F) fov = mc.options.getFov().getValue().floatValue();
        SkyLightningPipeline.getInstance().draw(target, camera.getYaw(), camera.getPitch(), fov,
                boltColor.getColor(), boltWidth.getValue() / 1.6F, Math.round(boltBranches.getValue()),
                count, boltA, boltB);
    }

    private void spawnBolt(Camera camera, long now, float power) {
        float fovRad = (float) Math.toRadians(mc.options.getFov().getValue());
        float azimuth = (float) (-Math.toRadians(camera.getYaw())
                + (random.nextDouble() * 2.0 - 1.0) * fovRad * 0.75);
        float top = 0.32F + random.nextFloat() * 0.38F;
        float bottom = -0.04F;
        boolean cloudOnly = random.nextFloat() < 0.28F;
        int strokes = 1 + random.nextInt(cloudOnly ? 3 : 4);
        long leader = cloudOnly ? 0L : 70L + random.nextInt(90);
        long[] strokeAt = new long[strokes];
        long cursor = leader;
        for (int i = 0; i < strokes; i++) {
            strokeAt[i] = cursor;
            cursor += 45L + random.nextInt(110);
        }
        float span = top - bottom;
        float lean = (random.nextFloat() - 0.5F) * span * 0.45F;
        float strength = 0.7F + power * 0.3F + random.nextFloat() * 0.15F;
        if (bolts.size() >= MAX_BOLTS) bolts.remove(0);
        bolts.add(new Bolt(now, cursor + 650L, azimuth, top, bottom, random.nextFloat() * 1000.0F,
                lean, leader, strokeAt, cloudOnly, strength));
    }

    private record Bolt(long bornAt, long lifetime, float azimuth, float top, float bottom, float seed,
                        float lean, long leader, long[] strokes, boolean cloudOnly, float strength) {
        void evaluate(long age, float[] out, int offset) {
            float channel = 0.0F;
            float flash = 0.0F;
            float leaderProgress = 1.0F;
            if (age < leader) {
                leaderProgress = age / (float) leader;
                leaderProgress = leaderProgress * leaderProgress * (3.0F - 2.0F * leaderProgress);
                channel = 0.22F;
                flash = 0.08F * leaderProgress;
            } else {
                for (int i = 0; i < strokes.length; i++) {
                    long dt = age - strokes[i];
                    if (dt < 0) continue;
                    float weight = i == 0 ? 1.0F : 0.75F;
                    channel += weight * (float) Math.exp(-dt / 55.0);
                    flash += weight * (float) Math.exp(-dt / 150.0);
                }
                channel += 0.12F * (float) Math.exp(-(age - leader) / 320.0);
            }
            out[offset] = cloudOnly ? 0.0F : channel * strength;
            out[offset + 1] = leaderProgress;
            out[offset + 2] = Math.min(1.6F, flash * strength * (cloudOnly ? 1.25F : 1.0F));
        }
    }
}
