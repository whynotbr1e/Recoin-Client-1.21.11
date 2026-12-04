package ru.recoin.common.util.render.effects;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

public final class BloodSimulation {
    public static final int MAX_DROPS = 900;
    public static final int MAX_STAINS = 480;
    public static final int STAIN_SEGMENTS = 24;
    private static final double GRAVITY = 0.038;
    private static final double FILM_THICKNESS = 0.005;
    private final RandomGenerator random;
    final List<Drop> drops = new ArrayList<>();
    final List<Stain> stains = new ArrayList<>();
    private final List<Drop> children = new ArrayList<>();

    public BloodSimulation() {
        this(new SplittableRandom());
    }

    public BloodSimulation(RandomGenerator random) {
        this.random = random;
    }

    public interface Environment {
        Surface trace(Vec3d from, Vec3d to);
        float light(Vec3d position);
        boolean contains(Vec3d position);
        default boolean supports(Surface surface) {
            return true;
        }
    }

    public record Surface(Vec3d position, Vec3d normal, Box bounds, long key, boolean liquid) {
        public Vec3d clip(Vec3d point) {
            return new Vec3d(MathHelper.clamp(point.x, bounds.minX, bounds.maxX),
                    MathHelper.clamp(point.y, bounds.minY, bounds.maxY),
                    MathHelper.clamp(point.z, bounds.minZ, bounds.maxZ));
        }
    }

    public void burst(Vec3d center, float width, float height, int count, float power, float size,
                      int color, int lifetime, Vec3d impulse, Environment environment) {
        int amount = MathHelper.clamp(count, 1, 250);
        float force = MathHelper.clamp(power, 0.3F, 2.5F);
        float scale = MathHelper.clamp(size, 0.3F, 3.0F);
        for (int i = 0; i < amount; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = (0.008 + Math.pow(random.nextDouble(), 2.6) * 0.038) * scale;
            double massDrag = MathHelper.clamp(0.014 / radius, 0.35, 1.8);
            double speed = (0.09 + random.nextDouble() * 0.23) * force / Math.sqrt(massDrag);
            Vec3d origin = center.add((random.nextDouble() - 0.5) * width * 0.55,
                    (random.nextDouble() - 0.5) * height * 0.42,
                    (random.nextDouble() - 0.5) * width * 0.55);
            Vec3d velocity = new Vec3d(Math.cos(angle) * speed,
                    (0.07 + random.nextDouble() * 0.30) * force, Math.sin(angle) * speed)
                    .add(impulse.multiply(0.65 + random.nextDouble() * 0.35));
            int variation = shade(color, 0.80F + random.nextFloat() * 0.32F);
            addDrop(new Drop(origin, velocity, radius, variation, lifetime, false, environment.light(origin)));
        }
    }

    public void tick(Environment environment, boolean wallDrips) {
        children.clear();
        int keptStains = 0;
        for (int index = 0, size = stains.size(); index < size; index++) {
            Stain stain = stains.get(index);
            if (++stain.age >= stain.lifetime || !environment.contains(stain.position)) continue;
            if ((stain.age & 15) == 0) {
                if (!environment.supports(stain.surface)) continue;
                stain.light = environment.light(stain.position.add(stain.surface.normal.multiply(0.02)));
            }
            if (wallDrips && Math.abs(stain.surface.normal.y) < 0.1 && stain.radius > 0.025) {
                double bottom = stain.position.y - stain.surface.bounds.minY;
                stain.dripLength = Math.min(bottom, stain.dripLength + 0.005 * stain.wetness());
                if (!stain.dripped && bottom > 0.04 && stain.dripLength >= bottom - 0.003) {
                    stain.dripped = true;
                    double volume = stain.volume * 0.16;
                    stain.volume -= volume;
                    stain.updateRadius();
                    Vec3d origin = stain.position.add(0, -bottom - 0.015, 0).add(stain.surface.normal.multiply(0.012));
                    children.add(new Drop(origin, new Vec3d(0, -0.035, 0), radiusForVolume(volume),
                            stain.color, stain.lifetime, true, stain.light));
                }
            }
            stains.set(keptStains++, stain);
        }
        truncate(stains, keptStains);

        int keptDrops = 0;
        for (int index = 0, size = drops.size(); index < size; index++) {
            Drop drop = drops.get(index);
            drop.previous = drop.position;
            if (++drop.age > 120 || !environment.contains(drop.position)) continue;
            double drag = Math.exp(-0.008 * MathHelper.clamp(0.018 / drop.radius, 0.3, 2.0));
            boolean impacted = false;
            for (int step = 0; step < 2; step++) {
                drop.velocity = drop.velocity.multiply(drag).add(0, -GRAVITY * 0.5, 0);
                Vec3d next = drop.position.add(drop.velocity.multiply(0.5));
                Surface surface = environment.trace(drop.position, next);
                if (surface != null) {
                    if (!surface.liquid) impact(drop, surface, children, environment);
                    impacted = true;
                    break;
                }
                drop.position = next;
            }
            if (impacted) continue;
            if ((drop.age & 3) == 0) drop.light = environment.light(drop.position);
            drops.set(keptDrops++, drop);
        }
        truncate(drops, keptDrops);
        for (int index = 0, size = children.size(); index < size; index++) addDrop(children.get(index));
    }

    private static <T> void truncate(List<T> list, int size) {
        if (size < list.size()) list.subList(size, list.size()).clear();
    }

    private void impact(Drop drop, Surface surface, List<Drop> children, Environment environment) {
        double speed = Math.max(0.0, -drop.velocity.dotProduct(surface.normal));
        double splashFraction = !drop.secondary && speed > 0.20 && drop.radius > 0.016
                ? MathHelper.clamp(speed * 0.30, 0.06, 0.24) : 0.0;
        double volume = volumeForRadius(drop.radius);
        addStain(surface, drop.velocity, volume * (1.0 - splashFraction), drop.color, drop.lifetime,
                environment.light(surface.position.add(surface.normal.multiply(0.025))));
        if (splashFraction <= 0.0) return;
        Vec3d u = tangent(surface.normal);
        Vec3d v = surface.normal.crossProduct(u).normalize();
        int count = 2 + random.nextInt(3);
        double childRadius = radiusForVolume(volume * splashFraction / count);
        Vec3d slide = drop.velocity.subtract(surface.normal.multiply(drop.velocity.dotProduct(surface.normal)));
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double scatter = 0.025 + random.nextDouble() * Math.min(0.10, speed * 0.18);
            Vec3d velocity = u.multiply(Math.cos(angle) * scatter).add(v.multiply(Math.sin(angle) * scatter))
                    .add(surface.normal.multiply(0.035 + random.nextDouble() * 0.065)).add(slide.multiply(0.15));
            Vec3d origin = surface.position.add(surface.normal.multiply(childRadius + 0.003));
            children.add(new Drop(origin, velocity, childRadius, drop.color, drop.lifetime, true, drop.light));
        }
    }

    private void addStain(Surface surface, Vec3d velocity, double volume, int color, int lifetime, float light) {
        if (volume <= 0.0) return;
        double radius = radiusForFilm(volume);
        for (int i = stains.size() - 1; i >= Math.max(0, stains.size() - 80); i--) {
            Stain existing = stains.get(i);
            if (existing.surface.key != surface.key) continue;
            double reach = (existing.radius + radius) * 0.55;
            if (!existing.surface.bounds.equals(surface.bounds)
                    || existing.surface.normal.dotProduct(surface.normal) < 0.99
                    || Math.abs(existing.position.subtract(surface.position).dotProduct(surface.normal)) > 0.008
                    || existing.position.squaredDistanceTo(surface.position) > reach * reach) {
                continue;
            }
            double combined = existing.volume + volume;
            double fraction = volume / combined;
            existing.position = surface.clip(existing.position.lerp(surface.position, fraction));
            existing.color = mix(existing.color, color, (float) fraction);
            existing.age = (int) (existing.age * (1.0 - fraction));
            existing.lifetime = Math.max(existing.lifetime, lifetime);
            existing.volume = combined;
            existing.light = Math.max(existing.light, light);
            existing.updateRadius();
            return;
        }
        Vec3d planar = velocity.subtract(surface.normal.multiply(velocity.dotProduct(surface.normal)));
        Vec3d u = planar.lengthSquared() > 0.0004 ? planar.normalize() : tangent(surface.normal);
        Vec3d v = surface.normal.crossProduct(u).normalize();
        double stretch = 1.0 + Math.min(0.85, planar.length() * 1.7);
        stains.add(new Stain(surface, u, v, volume, stretch, color, lifetime, light, random.nextLong()));
        if (stains.size() > MAX_STAINS) stains.removeFirst();
    }

    private void addDrop(Drop drop) {
        drops.add(drop);
        if (drops.size() > MAX_DROPS) drops.removeFirst();
    }

    public void clear() {
        drops.clear();
        stains.clear();
    }

    public boolean isEmpty() {
        return drops.isEmpty() && stains.isEmpty();
    }

    public int dropCount() {
        return drops.size();
    }

    public int stainCount() {
        return stains.size();
    }

    public double totalVolume() {
        double volume = 0.0;
        for (Drop drop : drops) volume += volumeForRadius(drop.radius);
        for (Stain stain : stains) volume += stain.volume;
        return volume;
    }

    static Vec3d tangent(Vec3d normal) {
        Vec3d reference = Math.abs(normal.y) > 0.9 ? new Vec3d(0, 0, 1) : new Vec3d(0, 1, 0);
        return normal.crossProduct(reference).normalize();
    }

    static double volumeForRadius(double radius) {
        return Math.PI * 4.0 / 3.0 * radius * radius * radius;
    }

    static double radiusForVolume(double volume) {
        return Math.cbrt(volume * 3.0 / (Math.PI * 4.0));
    }

    static double radiusForFilm(double volume) {
        return MathHelper.clamp(Math.sqrt(volume / (Math.PI * FILM_THICKNESS)), 0.008, 0.48);
    }

    static float smooth(float value) {
        float t = MathHelper.clamp(value, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    static float noise(long seed, int salt) {
        long value = seed + 0x9E3779B97F4A7C15L * (salt + 1L);
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return ((value ^ value >>> 31) >>> 40) / 16777215.0F;
    }

    static int shade(int color, float factor) {
        int r = MathHelper.clamp(Math.round((color >>> 16 & 255) * factor), 0, 255);
        int g = MathHelper.clamp(Math.round((color >>> 8 & 255) * factor), 0, 255);
        int b = MathHelper.clamp(Math.round((color & 255) * factor), 0, 255);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    static int mix(int first, int second, float fraction) {
        int r = Math.round(MathHelper.lerp(fraction, first >>> 16 & 255, second >>> 16 & 255));
        int g = Math.round(MathHelper.lerp(fraction, first >>> 8 & 255, second >>> 8 & 255));
        int b = Math.round(MathHelper.lerp(fraction, first & 255, second & 255));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    static final class Drop {
        Vec3d position;
        Vec3d previous;
        Vec3d velocity;
        final double radius;
        final int color;
        final int lifetime;
        final boolean secondary;
        float light;
        int age;
        double sortKey;
        double length;
        double ux, uy, uz, vx, vy, vz, ax, ay, az;
        private int basisAge = -1;

        void prepareBasis() {
            if (basisAge == age) return;
            basisAge = age;
            double speed = velocity.length();
            Vec3d axis = speed < 0.00001 ? new Vec3d(0, -1, 0) : velocity.multiply(1.0 / speed);
            Vec3d u = tangent(axis);
            Vec3d v = axis.crossProduct(u).normalize();
            ax = axis.x;
            ay = axis.y;
            az = axis.z;
            ux = u.x;
            uy = u.y;
            uz = u.z;
            vx = v.x;
            vy = v.y;
            vz = v.z;
            length = radius * (1.0 + Math.min(1.1, speed * 2.0));
        }

        Drop(Vec3d position, Vec3d velocity, double radius, int color, int lifetime, boolean secondary, float light) {
            this.position = position;
            this.previous = position;
            this.velocity = velocity;
            this.radius = radius;
            this.color = color;
            this.lifetime = Math.max(20, lifetime);
            this.secondary = secondary;
            this.light = light;
        }
    }

    static final class Stain {
        final Surface surface;
        final Vec3d u;
        final Vec3d v;
        final double stretch;
        final float[] edge = new float[STAIN_SEGMENTS];
        final double[] innerRing = new double[STAIN_SEGMENTS * 3];
        final double[] outerRing = new double[STAIN_SEGMENTS * 3];
        boolean ringValid;
        Vec3d position;
        double volume;
        double radius;
        double dripLength;
        int color;
        int age;
        int lifetime;
        float light;
        boolean dripped;

        Stain(Surface surface, Vec3d u, Vec3d v, double volume, double stretch,
              int color, int lifetime, float light, long seed) {
            this.surface = surface;
            this.position = surface.position;
            this.u = u;
            this.v = v;
            this.volume = volume;
            this.stretch = stretch;
            this.color = color;
            this.lifetime = Math.max(20, lifetime);
            this.light = light;
            updateRadius();
            double phase = noise(seed, 40) * Math.PI * 2.0;
            for (int i = 0; i < edge.length; i++) {
                double angle = i * Math.PI * 2.0 / edge.length;
                edge[i] = (float) (0.87 + 0.12 * Math.sin(angle * 3.0 + phase)
                        + 0.08 * Math.sin(angle * 5.0 - phase) + noise(seed, i) * 0.16);
            }
        }

        void updateRadius() {
            radius = radiusForFilm(volume);
            ringValid = false;
        }

        float wetness() {
            return 1.0F - smooth(age / (lifetime * 0.65F));
        }
    }
}
