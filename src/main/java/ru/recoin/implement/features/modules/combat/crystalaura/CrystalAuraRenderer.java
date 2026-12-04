package ru.recoin.implement.features.modules.combat.crystalaura;

import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.render.Render3DUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class CrystalAuraRenderer {
    private final AnimatedBox placeBox = new AnimatedBox();
    private final AnimatedBox targetBox = new AnimatedBox();
    private final Tween pulse = new Tween();
    private final List<Spark> sparks = new ArrayList<>();

    public void onAnchorHit(BlockHitResult hit) {
        targetBox.update(hit.getPos(), true);
        pulse.animate(1.0D, 0.055D, () -> pulse.animate(0.0D, 0.28D, null));
        long now = System.nanoTime();
        sparks.removeIf(spark -> spark.age(now) >= spark.lifetime());
        int overflow = sparks.size() + 12 - 144;
        if (overflow > 0) sparks.subList(0, overflow).clear();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        Vec3d normal = hit.getSide().getDoubleVector();
        Vec3d origin = hit.getPos().add(normal.multiply(0.025D));
        for (int i = 0; i < 12; i++) {
            Vec3d noise = new Vec3d(random.nextDouble(-1.0D, 1.0D), random.nextDouble(-1.0D, 1.0D), random.nextDouble(-1.0D, 1.0D));
            Vec3d direction = noise.subtract(normal.multiply(noise.dotProduct(normal))).add(normal.multiply(random.nextDouble(0.35D, 1.0D))).normalize();
            sparks.add(new Spark(origin, direction.multiply(random.nextDouble(0.9D, 2.4D)), now, random.nextDouble(0.35D, 0.6D)));
        }
    }

    public void reset() {
        placeBox.clear();
        targetBox.clear();
        resetEffects();
    }

    private void resetEffects() {
        pulse.force(0.0D);
        sparks.clear();
    }

    public void render(BlockPos place, Vec3d hit, boolean animate) {
        placeBox.update(place == null ? null : Vec3d.ofCenter(place), animate);
        targetBox.update(hit, animate);
        pulse.update();
        if (!animate) resetEffects();
        long now = System.nanoTime();
        sparks.removeIf(spark -> spark.age(now) >= spark.lifetime());
        if (placeBox.current == null && targetBox.current == null && sparks.isEmpty()) return;

        int color = ColorUtil.getClientColor();
        float pulseValue = (float) pulse.value();
        placeBox.render(0.502D, color, 0.18F);
        targetBox.render(0.1D + pulseValue * 0.09D, ColorUtil.multAlpha(color, 0.24F + pulseValue * 0.3F), 0.35F);
        targetBox.render(0.055D * (1.0D + pulseValue * 0.85D), ColorUtil.multAlpha(0xFFFFFFFF, 0.5F + pulseValue * 0.3F), 0.65F + pulseValue * 0.2F);

        for (Spark spark : sparks) {
            double age = spark.age(now);
            Vec3d head = spark.position(age + 0.012D);
            if (!ProjectionUtil.canSee(head)) continue;
            Vec3d tail = spark.position(Math.max(0.0D, age - 0.035D));
            float fade = (float) Math.pow(1.0D - age / spark.lifetime(), 2.0D);
            Render3DUtil.drawLine(tail, head, ColorUtil.multAlpha(color, fade * 0.5F), 4.0F, false);
            Render3DUtil.drawLine(tail, head, ColorUtil.multAlpha(0xFFFFFFFF, fade * 0.75F), 1.5F, false);
        }
    }

    private static final class AnimatedBox {
        private final Tween move = new Tween();
        private final Tween alpha = new Tween();
        private long lastSeen;
        private Vec3d from;
        private Vec3d to;
        private Vec3d current;

        void update(Vec3d target, boolean animate) {
            move.update();
            alpha.update();
            if (current != null) current = from.lerp(to, move.value());
            if (target != null) {
                lastSeen = System.currentTimeMillis();
                if (current == null || !animate) {
                    from = to = current = target;
                    move.force(1.0D);
                } else if (!target.equals(to)) {
                    from = current;
                    to = target;
                    move.force(0.0D);
                    move.animate(1.0D, 0.18D, null);
                }
            }
            boolean visible = target != null || animate && current != null && System.currentTimeMillis() - lastSeen < 100L;
            double wanted = visible ? 1.0D : 0.0D;
            if (!animate) alpha.force(wanted);
            else if (alpha.target() != wanted) alpha.animate(wanted, visible ? 0.16D : 0.28D, null);
            if (!visible && alpha.value() <= 0.001D) clear();
        }

        void render(double size, int color, float fillAlpha) {
            if (current == null || alpha.value() <= 0.001D) return;
            Box box = new Box(current, current).expand(size);
            if (!ProjectionUtil.canSee(box)) return;
            int faded = ColorUtil.multAlpha(color, (float) alpha.value());
            Render3DUtil.drawBox(box, ColorUtil.multAlpha(faded, fillAlpha), 1.0F, false, true, false);
            Render3DUtil.drawBox(box, faded, 1.0F, true, false, false);
        }

        void clear() {
            from = to = current = null;
            move.force(1.0D);
            alpha.force(0.0D);
        }
    }

    private static final class Tween {
        private double start;
        private double end;
        private double value;
        private long startedAt;
        private double duration;
        private Runnable onFinish;

        void animate(double target, double seconds, Runnable finish) {
            start = value;
            end = target;
            duration = seconds;
            startedAt = System.nanoTime();
            onFinish = finish;
        }

        void force(double target) {
            start = target;
            end = target;
            value = target;
            duration = 0.0D;
            onFinish = null;
        }

        void update() {
            if (duration <= 0.0D) {
                value = end;
                return;
            }
            double progress = Math.min((System.nanoTime() - startedAt) / 1.0E9D / duration, 1.0D);
            double eased = 1.0D - Math.pow(1.0D - progress, 3.0D);
            value = start + (end - start) * eased;
            if (progress >= 1.0D) {
                duration = 0.0D;
                Runnable finish = onFinish;
                onFinish = null;
                if (finish != null) finish.run();
            }
        }

        double value() {
            return value;
        }

        double target() {
            return end;
        }
    }

    private record Spark(Vec3d origin, Vec3d velocity, long createdNanos, double lifetime) {
        double age(long now) {
            return (now - createdNanos) / 1.0E9D;
        }

        Vec3d position(double age) {
            double travel = (1.0D - Math.exp(-3.5D * age)) / 3.5D;
            return origin.add(velocity.multiply(travel)).add(0.0D, -1.4D * age * age, 0.0D);
        }
    }
}
