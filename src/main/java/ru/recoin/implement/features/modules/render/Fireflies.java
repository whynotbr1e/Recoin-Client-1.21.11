package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.render.Fx3D;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class Fireflies extends Module {
    private static final int TRAIL_SAMPLES = 24;
    private static final int SPARK_SLOTS = 6;
    private static final float TRAIL_LIFETIME = .55f;
    private static final long TRAIL_INTERVAL = 24_000_000L;
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("recoin", "fireflies"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
            .withFragmentShader(Identifier.of("recoin", "core/fireflies"))
            .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE))
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build();
    private static final RenderLayer LAYER = RenderLayer.of("recoin_fireflies", RenderSetup.builder(PIPELINE)
            .texture("Sampler0", Fx3D.GLOW).translucent().expectedBufferSize(1 << 18).build());

    private final ValueSetting count = new ValueSetting("Количество", "Число светлячков вокруг игрока")
            .setValue(30).range(5, 120).step(5);
    private final ValueSetting speed = new ValueSetting("Скорость", "Скорость полёта светлячков")
            .setValue(12).range(2, 40).step(1);
    private final ValueSetting distance = new ValueSetting("Дальность", "Радиус появления в блоках")
            .setValue(7).range(3, 25).step(1);
    private final BooleanSetting groundLight = new BooleanSetting("Свет на земле", "Рисовать свечение под светлячками").setValue(true);
    private final BooleanSetting sparks = new BooleanSetting("Искры", "Рисовать короткие искры во время полёта").setValue(true);
    private final ColorSetting primary = new ColorSetting("Первый цвет", "Первый цвет градиента светлячков")
            .value(Color.HSBtoRGB(210f / 360, .65f, 1f));
    private final ColorSetting secondary = new ColorSetting("Второй цвет", "Второй цвет градиента светлячков")
            .value(Color.HSBtoRGB(260f / 360, .65f, 1f));

    private final List<Firefly> fireflies = new ArrayList<>();
    private final BlockPos.Mutable block = new BlockPos.Mutable();
    private final double[] trailOffsets = new double[TRAIL_SAMPLES * 3];
    private final Vec3d[] trailPoints = new Vec3d[TRAIL_SAMPLES];
    private ClientWorld world;
    private long lastFrame;
    private float visibility;

    public Fireflies() {
        super("Fireflies", ModuleCategory.RENDER);
        setup(count, speed, distance, groundLight, sparks, primary, secondary);
    }

    @Override
    public void clearWorldState() {
        fireflies.clear();
        world = null;
        lastFrame = 0;
        visibility = 0;
    }

    @EventHandler
    public void render(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) {
            clearWorldState();
            return;
        }
        if (world != mc.world) {
            clearWorldState();
            world = mc.world;
        }
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1f / 60f : Math.min(.05f, seconds(now - lastFrame));
        lastFrame = now;
        visibility += (1 - visibility) * (1 - (float) Math.exp(-dt * 3));
        int limit = Math.round(count.getValue());
        while (fireflies.size() < limit) fireflies.add(new Firefly());
        while (fireflies.size() > limit) fireflies.removeLast();
        Vec3d center = mc.player.getEntityPos();
        double radius = distance.getValue();
        double despawnRadius = radius + 5;
        if (!Fx3D.begin(event.getStack(), Fx3D.GLOW, true, true)) return;
        try {
            Vec3d camera = Fx3D.camera();
            int first = primary.getColor(), second = secondary.getColor();
            float flightSpeed = speed.getValue() / 10;
            boolean showSparks = sparks.isValue(), showGround = groundLight.isValue();
            for (Firefly fly : fireflies) {
                float age = seconds(now - fly.birth);
                boolean initial = fly.position == null;
                if (initial || age >= fly.life || horizontalDistanceSquared(fly.position, center) > despawnRadius * despawnRadius) {
                    if (!spawn(fly, center, radius, now, initial)) continue;
                    age = seconds(now - fly.birth);
                }
                if (age < 0) continue;
                updateFlight(fly, center, radius, age, dt, flightSpeed, now);
                float fade = MathHelper.clamp(age / .9f, 0, 1)
                        * MathHelper.clamp((fly.life - age) / 1.3f, 0, 1) * visibility;
                if (fade < .004f) continue;
                float pulse = .5f + .5f * MathHelper.sin(age * fly.pulseRate + fly.phase);
                pulse = .4f + .6f * pulse * pulse;
                float light = fade * pulse;
                int tint = Fx3D.mix(first, second, fly.tint);
                drawTrail(fly, camera, now, light, tint, second);
                if (showSparks) drawSparks(fly, now, fade, tint);
                if (showGround) drawGroundLight(fly, light, tint);
                Vec3d p = fly.orb;
                Fx3D.billboard(p.x, p.y, p.z, fly.size * 13 * (.8f + .2f * pulse), tint, fade * (.45f + .55f * pulse));
            }
        } finally {
            Fx3D.end(LAYER);
        }
    }

    private boolean spawn(Firefly fly, Vec3d center, double radius, long now, boolean initial) {
        Vec3d point = airPoint(center, radius);
        if (point == null) return false;
        var random = ThreadLocalRandom.current();
        fly.position = fly.orb = fly.target = point;
        fly.velocity = Vec3d.ZERO;
        fly.birth = now + (initial ? (long) (random.nextFloat() * 3e9) : 0);
        fly.life = 4.5f + random.nextFloat() * 4;
        fly.size = .06f + random.nextFloat() * .05f;
        fly.tint = random.nextFloat();
        fly.phase = random.nextFloat() * (float) (Math.PI * 2);
        fly.pulseRate = 2 + random.nextFloat() * 2.5f;
        fly.orbitRadius = .1f + random.nextFloat() * .16f;
        fly.orbitSpeed = (3 + random.nextFloat() * 2.5f) * (random.nextBoolean() ? 1 : -1);
        fly.trailCount = 0;
        fly.nextSpark = 0;
        fly.groundBlock = null;
        Arrays.fill(fly.sparkLife, 0);
        retarget(fly, center, radius, 0);
        return true;
    }

    private void updateFlight(Firefly fly, Vec3d center, double radius, float age, float dt, float speed, long now) {
        Vec3d delta = fly.target.subtract(fly.position);
        if (delta.lengthSquared() >= .36 && age < fly.retargetAge) {
            Vec3d heading = delta.normalize();
            double curve = Math.sin(age * 2.3 + fly.phase) * .45;
            double pace = speed * (.4 + .6 * (.5 + .5 * Math.sin(age * .8 + fly.phase * 1.7)));
            Vec3d desired = new Vec3d(heading.x - heading.z * curve,
                    (heading.y + Math.cos(age * 1.7 + fly.phase) * .25) * .6,
                    heading.z + heading.x * curve).multiply(pace);
            fly.velocity = fly.velocity.lerp(desired, Math.min(1, dt * 1.6));
        } else {
            retarget(fly, center, radius, age);
        }
        Vec3d next = fly.position.add(fly.velocity.multiply(dt));
        if (isOpen(BlockPos.ofFloored(next))) fly.position = next;
        else {
            fly.velocity = fly.velocity.multiply(-.5);
            retarget(fly, center, radius, age);
        }
        if (fly.velocity.lengthSquared() > .0025) {
            fly.direction = fly.direction.lerp(fly.velocity.normalize(), Math.min(1, dt * 3));
        }
        if (fly.direction.lengthSquared() < 1e-6) fly.direction = new Vec3d(1, 0, 0);
        Vec3d heading = fly.direction.normalize();
        Vec3d side = new Vec3d(-heading.z, 0, heading.x).normalize();
        if (side.lengthSquared() == 0) side = new Vec3d(1, 0, 0);
        double orbit = age * fly.orbitSpeed + fly.phase;
        double amplitude = fly.orbitRadius * Math.min(1, age / .8);
        fly.orb = fly.position.add(side.multiply(Math.cos(orbit) * amplitude))
                .add(side.crossProduct(heading).multiply(Math.sin(orbit) * amplitude));
        if (fly.trailCount == 0 || now - fly.lastTrailSample >= TRAIL_INTERVAL) {
            fly.trailHead = fly.trailCount == 0 ? 0 : (fly.trailHead + 1) % TRAIL_SAMPLES;
            fly.trailCount = Math.min(TRAIL_SAMPLES, fly.trailCount + 1);
            fly.lastTrailSample = now;
        }
        fly.trail[fly.trailHead] = fly.orb;
        fly.trailTime[fly.trailHead] = now;
    }

    private void retarget(Firefly fly, Vec3d center, double radius, float age) {
        Vec3d point = airPoint(center, radius);
        if (point != null) fly.target = point;
        fly.retargetAge = age + 1.5f + ThreadLocalRandom.current().nextFloat() * 2;
    }

    private Vec3d airPoint(Vec3d center, double radius) {
        var random = ThreadLocalRandom.current();
        for (int i = 0; i < 6; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double range = 1.5 + random.nextDouble() * (radius - 1.5);
            double x = center.x + Math.cos(angle) * range;
            double z = center.z + Math.sin(angle) * range;
            int bx = MathHelper.floor(x), bz = MathHelper.floor(z), top = MathHelper.floor(center.y) + 4;
            double surface = center.y;
            boolean aboveOpen = isOpen(block.set(bx, top + 1, bz));
            for (int y = top; y >= top - 36; y--) {
                boolean open = isOpen(block.set(bx, y, bz));
                if (!open && aboveOpen) {
                    surface = y + 1;
                    break;
                }
                aboveOpen = open;
            }
            double y = surface + .3 + random.nextDouble() * 2.9;
            if (isOpen(block.set(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z)))) return new Vec3d(x, y, z);
        }
        return null;
    }

    private boolean isOpen(BlockPos pos) {
        return world.getBlockState(pos).getCollisionShape(world, pos).isEmpty();
    }

    private final float[] trailFade = new float[TRAIL_SAMPLES];
    private final int[] trailCore = new int[TRAIL_SAMPLES];

    private void drawTrail(Firefly fly, Vec3d camera, long now, float light, int tint, int tailColor) {
        int size = 0;
        while (size < fly.trailCount && trailAge(fly, now, size) < 1) size++;
        if (size < 2) return;
        for (int i = 0; i < size; i++) {
            Vec3d point = fly.trail[trailIndex(fly, i)];
            trailPoints[i] = point;
            Vec3d next = fly.trail[trailIndex(fly, Math.min(size - 1, i + 1))];
            Vec3d prev = fly.trail[trailIndex(fly, Math.max(0, i - 1))];
            double dx = next.x - prev.x, dy = next.y - prev.y, dz = next.z - prev.z;
            double vx = point.x - camera.x, vy = point.y - camera.y, vz = point.z - camera.z;
            double x = dy * vz - dz * vy, y = dz * vx - dx * vz, z = dx * vy - dy * vx;
            double length = Math.sqrt(x * x + y * y + z * z);
            // Match Vec3d.normalize's float epsilon and division order.
            int k = i * 3;
            trailOffsets[k] = length < 1E-5F ? 0 : x / length;
            trailOffsets[k + 1] = length < 1E-5F ? 0 : y / length;
            trailOffsets[k + 2] = length < 1E-5F ? 0 : z / length;
            float age = trailAge(fly, now, i);
            float fraction = 1 - age;
            trailFade[i] = fraction * fraction * (3 - 2 * fraction);
            trailCore[i] = age < .15f ? Fx3D.mix(0xffffff, tint, age / .15f * .7f + .3f)
                    : Fx3D.mix(tint, tailColor, (age - .15f) / .85f * .5f);
        }
        for (int i = 0; i < size - 1; i++) {
            trailVertex(fly, light, tint, i, -1, false);
            trailVertex(fly, light, tint, i, 1, false);
            trailVertex(fly, light, tint, i + 1, 1, false);
            trailVertex(fly, light, tint, i + 1, -1, false);
            trailVertex(fly, light, tint, i, -1, true);
            trailVertex(fly, light, tint, i, 1, true);
            trailVertex(fly, light, tint, i + 1, 1, true);
            trailVertex(fly, light, tint, i + 1, -1, true);
        }
    }

    private void trailVertex(Firefly fly, float light, int tint, int sample, int side, boolean core) {
        float fade = trailFade[sample];
        float width = fly.size * (core ? .22f * (.3f + .7f * fade) : 1.3f * (.35f + .65f * fade));
        Vec3d p = trailPoints[sample];
        int k = sample * 3;
        float scale = width * side;
        int color = core ? trailCore[sample] : tint;
        Fx3D.vertex(p.x + trailOffsets[k] * scale, p.y + trailOffsets[k + 1] * scale, p.z + trailOffsets[k + 2] * scale, 0, (core ? 4 : 2) + (side > 0 ? 1 : 0),
                color, light * fade * (core ? fade * .85f : .4f));
    }

    private void drawSparks(Firefly fly, long now, float fade, int tint) {
        if (now >= fly.nextSpark) {
            var random = ThreadLocalRandom.current();
            int slot = fly.sparkHead;
            fly.sparkHead = (slot + 1) % SPARK_SLOTS;
            fly.sparkOrigin[slot] = fly.orb;
            fly.sparkVelocity[slot] = fly.velocity.multiply(.25).add(
                    (random.nextDouble() - .5) * .7, random.nextDouble() * .45 - .1, (random.nextDouble() - .5) * .7);
            fly.sparkBirth[slot] = now;
            fly.sparkLife[slot] = .6f + random.nextFloat() * .5f;
            fly.nextSpark = now + 110_000_000L + (long) (random.nextFloat() * 160_000_000);
        }
        for (int i = 0; i < SPARK_SLOTS; i++) {
            float age = seconds(now - fly.sparkBirth[i]);
            if (fly.sparkLife[i] == 0 || age >= fly.sparkLife[i]) continue;
            float progress = age / fly.sparkLife[i];
            float remaining = 1 - progress;
            double travel = (1 - Math.exp(-age * 2.2)) / 2.2;
            Vec3d origin = fly.sparkOrigin[i], velocity = fly.sparkVelocity[i];
            double x = origin.x + velocity.x * travel, y = origin.y + velocity.y * travel - .45 * age * age;
            double z = origin.z + velocity.z * travel;
            float size = fly.size * (1.9f - .9f * progress);
            float flicker = .65f + .35f * MathHelper.sin(age * 23 + i * 2.4f + fly.phase);
            var matrix = Fx3D.at(x, y, z).rotate(mc.gameRenderer.getCamera().getRotation());
            Fx3D.quad(matrix, size, size, 0, 6, 1, 7, Fx3D.mix(tint, 0xffffff, .35f * remaining),
                    fade * remaining * remaining * flicker);
        }
    }

    private void drawGroundLight(Firefly fly, float light, int tint) {
        block.set(fly.orb.x, fly.orb.y, fly.orb.z);
        if (!block.equals(fly.groundBlock)) {
            BlockPos position = block.toImmutable();
            fly.groundBlock = position;
            fly.groundHeight = Double.NaN;
            for (int y = position.getY(); y >= position.getY() - 6; y--) {
                block.set(position.getX(), y, position.getZ());
                var shape = world.getBlockState(block).getCollisionShape(world, block);
                if (shape.isEmpty()) continue;
                double height = y + shape.getBoundingBox().maxY;
                if (height > position.getY() + 1) continue;
                fly.groundHeight = height;
                break;
            }
        }
        if (Double.isNaN(fly.groundHeight)) return;
        float height = (float) Math.max(0, fly.orb.y - fly.groundHeight);
        float alpha = light * .8f / (1 + .7f * height * height);
        if (alpha < .01f) return;
        float r = .5f + .45f * height;
        double x = fly.orb.x, y = fly.groundHeight + .02, z = fly.orb.z;
        Fx3D.vertex(x - r, y, z - r, 0, 6, tint, alpha);
        Fx3D.vertex(x + r, y, z - r, 1, 6, tint, alpha);
        Fx3D.vertex(x + r, y, z + r, 1, 7, tint, alpha);
        Fx3D.vertex(x - r, y, z + r, 0, 7, tint, alpha);
    }

    private static int trailIndex(Firefly fly, int sample) {
        return Math.floorMod(fly.trailHead - sample, TRAIL_SAMPLES);
    }

    private static float trailAge(Firefly fly, long now, int sample) {
        return seconds(now - fly.trailTime[trailIndex(fly, sample)]) / TRAIL_LIFETIME;
    }

    private static float seconds(long nanos) {
        return nanos * 1e-9f;
    }

    private static double horizontalDistanceSquared(Vec3d a, Vec3d b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return dx * dx + dz * dz;
    }

    private static final class Firefly {
        Vec3d position, orb, target, velocity;
        Vec3d direction = new Vec3d(1, 0, 0);
        long birth, lastTrailSample, nextSpark;
        float life, size, tint, phase, pulseRate, orbitRadius, orbitSpeed, retargetAge;
        int trailHead, trailCount, sparkHead;
        final Vec3d[] trail = new Vec3d[TRAIL_SAMPLES];
        final long[] trailTime = new long[TRAIL_SAMPLES];
        final Vec3d[] sparkOrigin = new Vec3d[SPARK_SLOTS];
        final Vec3d[] sparkVelocity = new Vec3d[SPARK_SLOTS];
        final long[] sparkBirth = new long[SPARK_SLOTS];
        final float[] sparkLife = new float[SPARK_SLOTS];
        BlockPos groundBlock;
        double groundHeight;
    }
}
