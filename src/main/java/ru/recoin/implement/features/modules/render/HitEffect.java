package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Vector4i;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.render.pipeline.HitBubblePipeline;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;

public final class HitEffect extends Module {
    private static final Identifier GLOW = Identifier.of("recoin", "textures/glow.png");
    private final SelectSetting mode = new SelectSetting("Mode", "Hit effect")
            .value("Ring", "Ripple", "Slash", "Sparks").selected("Ring");
    private final ValueSetting duration = new ValueSetting("Duration", "Effect lifetime in seconds")
            .setValue(0.6F).range(0.2F, 1.5F).step(0.1F);
    private final ColorSetting color = new ColorSetting("Color", "Hit effect color").setColor(0xFF9DABFF);
    private final ArrayDeque<Hit> hits = new ArrayDeque<>();
    private final ArrayDeque<Spark> sparks = new ArrayDeque<>();
    private final HitBubblePipeline ripple = new HitBubblePipeline();
    private ClientWorld world;
    private long lastFrame;

    public HitEffect() {
        super("HitEffect", "Hit Effect", ModuleCategory.RENDER);
        setup(mode, duration, color);
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.isPre() || mc.player == null || mc.world == null || event.getTarget() == null) return;
        syncWorld();
        Vec3d eye = mc.player.getEyePos();
        var box = event.getTarget().getBoundingBox();
        Vec3d point = box.raycast(eye, eye.add(mc.player.getRotationVec(1.0F).multiply(8)))
                .orElseGet(() -> box.raycast(eye, box.getCenter()).orElse(box.getCenter()));
        Vec3d direction = eye.subtract(point).normalize();
        point = point.add(direction.multiply(Math.min(0.4, eye.distanceTo(point) * 0.5)));
        Vec3d right = direction.crossProduct(new Vec3d(0, 1, 0)).normalize();
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        Vec3d up = right.crossProduct(direction).normalize();
        if (up.lengthSquared() < 0.001) up = new Vec3d(0, 1, 0);
        String style = mode.getSelected();
        long now = System.nanoTime();
        Hit previous = hits.peekLast();
        boolean ring = style.equals("Ring") || style.equals("Ripple");
        int combo = previous != null && previous.mode().equals(style) && now - previous.start() < (ring ? 280 : 600) * 1_000_000L
                && previous.point().squaredDistanceTo(point) < (ring ? 1.44 : 2.56) ? Math.min(6, previous.combo() + 1) : 0;
        var random = ThreadLocalRandom.current();
        double angle = combo > 0 ? previous.angle() + Math.PI / 2 + random.nextDouble(-0.3, 0.3)
                : random.nextDouble(-0.61, 0.61) + (random.nextBoolean() ? 0 : Math.PI);
        boolean critical = mc.player.fallDistance > 0 && !mc.player.isOnGround()
                && !mc.player.isClimbing() && !mc.player.isTouchingWater() && !mc.player.hasVehicle();
        float lifetime = duration.getValue();
        if (ring && combo > 0) {
            hits.removeLast();
            point = previous.point().lerp(point, 0.35);
            right = previous.right();
            up = previous.up();
            now -= (long) (lifetime * 100_000_000L);
        }
        Hit hit = new Hit(point, right, up, style, now, lifetime, combo, angle, critical, color.getColor());
        hits.addLast(hit);
        while (hits.size() > 12) hits.removeFirst();
        if (style.equals("Slash") || style.equals("Sparks")) emitSparks(hit, direction);
    }

    private void emitSparks(Hit hit, Vec3d direction) {
        boolean slash = hit.mode().equals("Slash");
        var random = ThreadLocalRandom.current();
        int count = slash ? (hit.critical() ? 7 : 4) : (hit.critical() ? 22 : 14);
        Vec3d origin = slash ? hit.point().add(axis(hit, hit.angle()).multiply(0.7)) : hit.point();
        for (int i = 0; i < count; i++) {
            Vec3d velocity = new Vec3d(random.nextGaussian(), random.nextGaussian() * 0.6 + 0.6, random.nextGaussian())
                    .normalize().add(direction.multiply(0.7)).normalize().multiply(random.nextDouble(3.5, 8.0) * (slash ? 0.6 : 1));
            float lifetime = hit.lifetime() * random.nextFloat(0.8F, 1.5F) * (slash ? 0.8F : 1.0F);
            long start = hit.start() + (slash ? (long) (hit.lifetime() * 250_000_000L) : 0L);
            sparks.addLast(new Spark(origin, velocity, start, lifetime, hit.tint()));
        }
        while (sparks.size() > 160) sparks.removeFirst();
    }

    @EventHandler
    public void onRender(WorldRenderEvent event) {
        syncWorld();
        if (world == null || mc.player == null) return;
        long now = System.nanoTime();
        hits.removeIf(hit -> seconds(now - hit.start()) >= hit.lifetime() + (hit.critical() && hit.mode().equals("Slash") ? 0.04F : 0));
        sparks.removeIf(spark -> seconds(now - spark.start) >= spark.lifetime);
        float delta = lastFrame == 0 ? 0.016F : Math.min(0.05F, seconds(now - lastFrame));
        lastFrame = now;
        if (hits.stream().anyMatch(hit -> hit.mode().equals("Ripple"))) drawRipples(event, now);
        for (Hit hit : hits) {
            float elapsed = seconds(now - hit.start());
            float progress = Math.clamp(elapsed / hit.lifetime(), 0.0F, 1.0F);
            switch (hit.mode()) {
                case "Ring" -> drawRing(hit, progress);
                case "Slash" -> {
                    drawSlash(hit, progress, false);
                    if (hit.critical()) drawSlash(hit, (elapsed - 0.04F) / hit.lifetime(), true);
                    flash(event, hit, elapsed, 0.12F, 0.32F);
                    if (hit.combo() >= 2) flash(event, hit, elapsed, 0.25F, 0.55F);
                }
                case "Sparks" -> flash(event, hit, elapsed, 0.2F, hit.critical() ? 0.50F : 0.38F);
            }
        }
        for (Spark spark : sparks) drawSpark(spark, now, delta);
    }

    private static final double[] RING_X = new double[49], RING_Y = new double[49];
    static {
        for (int i = 1; i <= 48; i++) {
            RING_X[i] = Math.cos(i * Math.TAU / 48);
            RING_Y[i] = Math.sin(i * Math.TAU / 48);
        }
    }

    private static void drawRing(Hit hit, float progress) {
        double radius = radius(hit, progress);
        float fade = (float) Math.pow(1 - progress, 1.6) * Math.min(1, progress / 0.06F);
        int tint = ColorUtil.overCol(hit.tint(), 0xFFFFFFFF, 0.2F);
        Vec3d previous = hit.point().add(hit.right().multiply(radius));
        for (int i = 1; i <= 48; i++) {
            double x = RING_X[i], y = RING_Y[i];
            Vec3d right = hit.right(), up = hit.up();
            Vec3d point = hit.point().add((right.x * x + up.x * y) * radius,
                    (right.y * x + up.y * y) * radius, (right.z * x + up.z * y) * radius);
            line(previous, point, tint, fade, 1.15F, 3.5F);
            previous = point;
        }
    }

    private void drawRipples(WorldRenderEvent event, long now) {
        var camera = mc.gameRenderer.getCamera().getCameraPos();
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        var matrix = event.getStack().peek().getPositionMatrix();
        for (Hit hit : hits) {
            if (!hit.mode().equals("Ripple")) continue;
            float age = Math.clamp(seconds(now - hit.start()) / hit.lifetime(), 0.0F, 1.0F);
            double radius = radius(hit, age) * 1.2;
            if (!ru.recoin.common.util.render.Render3DUtil.visibleEffect(hit.point().x, hit.point().y, hit.point().z, radius * 2 + 0.1)) continue;
            Vec3d center = hit.point().subtract(camera);
            int tint = ColorUtil.replAlpha(hit.tint(), 1 - age);
            for (int corner = 0; corner < 4; corner++) {
                int x = corner == 0 || corner == 3 ? -1 : 1;
                int y = corner < 2 ? -1 : 1;
                double dx = radius * x, dy = radius * y;
                buffer.vertex(matrix,
                        (float) (center.x + hit.right().x * dx + hit.up().x * dy),
                        (float) (center.y + hit.right().y * dx + hit.up().y * dy),
                        (float) (center.z + hit.right().z * dx + hit.up().z * dy)).texture(x, y).color(tint);
            }
        }
        var built = buffer.endNullable();
        if (built != null) ripple.draw(built, 1.6F);
    }

    private static void drawSlash(Hit hit, float age, boolean second) {
        if (age <= 0 || age >= 1) return;
        double end = 1 - Math.pow(1 - Math.min(1, age / 0.3), 3);
        double start = Math.pow(Math.clamp((age - 0.12) / 0.55, 0.0, 1.0), 2);
        if (end <= start) return;
        float fade = 1 - smooth((age - 0.55F) / 0.45F);
        var axis = axis(hit, hit.angle());
        var normal = axis(hit, hit.angle() + Math.PI / 2);
        Vec3d previous = null;
        double length = 1.45 * (1 + 0.08 * hit.combo()) * (second ? 0.85 : 1);
        for (int segment = 0; segment <= 15; segment++) {
            double progress = start + (end - start) * segment / 15;
            double x = progress * 2 - 1;
            double a = x * length * 0.5;
            double b = 0.16 * (1 - x * x) + (second ? 0.13 : 0);
            Vec3d origin = hit.point();
            Vec3d point = new Vec3d(origin.x + axis.x * a + normal.x * b,
                    origin.y + axis.y * a + normal.y * b, origin.z + axis.z * a + normal.z * b);
            if (previous != null) {
                float taper = (float) Math.pow(Math.sin(Math.PI * progress), 0.7) * smooth(segment / 4.5F);
                line(previous, point, hit.tint(), fade * taper, 1.3F + taper, 6.0F * taper);
            }
            previous = point;
        }
    }

    private void drawSpark(Spark spark, long now, float delta) {
        float age = seconds(now - spark.start);
        if (age < 0) return;
        float step = Math.min(delta, age);
        spark.velocity = spark.velocity.multiply(Math.exp(-2.2F * step)).add(0, -14.0 * step, 0);
        Vec3d next = spark.point.add(spark.velocity.multiply(step));
        var collision = world.raycast(new RaycastContext(spark.point, next, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, mc.player));
        if (collision.getType() == HitResult.Type.BLOCK) {
            Vec3d normal = Vec3d.of(collision.getSide().getVector());
            next = collision.getPos().add(normal.multiply(0.002));
            spark.velocity = spark.velocity.subtract(normal.multiply(1.5 * spark.velocity.dotProduct(normal))).multiply(0.6);
        }
        spark.point = next;
        float progress = age / spark.lifetime;
        float fade = 1 - progress * progress;
        int tint = ColorUtil.overCol(0xFFFFFFFF, spark.tint, smooth(progress * 1.6F));
        Vec3d tail = next.subtract(spark.velocity.normalize().multiply(Math.clamp(spark.velocity.length() * 0.03, 0.04, 0.35)));
        line(tail, next, tint, fade, 1.0F, 3.2F);
    }

    private void flash(WorldRenderEvent event, Hit hit, float time, float lifetime, float size) {
        if (time >= lifetime) return;
        float alpha = 1 - time / lifetime;
        var camera = mc.gameRenderer.getCamera();
        Vec3d point = hit.point().subtract(camera.getCameraPos());
        var entry = event.getStack().peek().copy();
        entry.translate((float) point.x, (float) point.y, (float) point.z);
        entry.rotate(camera.getRotation());
        int tint = ColorUtil.overCol(hit.tint(), 0xFFFFFFFF, 0.6F);
        Render3DUtil.drawTextureAdditive(entry, GLOW, -size, -size, size * 2, size * 2,
                new Vector4i(ColorUtil.replAlpha(tint, alpha * alpha * 0.75F)), true);
    }

    private static void line(Vec3d from, Vec3d to, int tint, float fade, float width, float glow) {
        if (fade <= 0.01F) return;
        Render3DUtil.drawAdditiveLineGradient(from, to, ColorUtil.replAlpha(tint, fade * 0.12F),
                ColorUtil.replAlpha(tint, fade * 0.36F), glow, true);
        int core = ColorUtil.overCol(tint, 0xFFFFFFFF, 0.55F);
        Render3DUtil.drawAdditiveLineGradient(from, to, ColorUtil.replAlpha(core, fade * 0.55F),
                ColorUtil.replAlpha(core, fade), width, true);
    }

    private static Vec3d axis(Hit hit, double angle) {
        return hit.right().multiply(Math.cos(angle)).add(hit.up().multiply(Math.sin(angle)));
    }

    private static double radius(Hit hit, float age) {
        return (0.35 + 0.65 * (1 - Math.pow(1 - age, 3))) * (1 + 0.1 * hit.combo()) * 0.62;
    }

    private static float seconds(long nanos) {
        return nanos / 1_000_000_000.0F;
    }

    private static float smooth(float t) {
        t = Math.clamp(t, 0.0F, 1.0F);
        return t * t * (3 - 2 * t);
    }

    private void syncWorld() {
        if (world == mc.world) return;
        reset();
        world = mc.world;
    }

    private void reset() {
        hits.clear();
        sparks.clear();
        lastFrame = 0;
        ripple.close();
    }

    @Override
    public void deactivate() {
        reset();
        world = null;
        super.deactivate();
    }

    private record Hit(Vec3d point, Vec3d right, Vec3d up, String mode, long start, float lifetime,
                       int combo, double angle, boolean critical, int tint) {}

    private static final class Spark {
        private Vec3d point;
        private Vec3d velocity;
        private final long start;
        private final float lifetime;
        private final int tint;

        private Spark(Vec3d point, Vec3d velocity, long start, float lifetime, int tint) {
            this.point = point;
            this.velocity = velocity;
            this.start = start;
            this.lifetime = lifetime;
            this.tint = tint;
        }
    }
}
