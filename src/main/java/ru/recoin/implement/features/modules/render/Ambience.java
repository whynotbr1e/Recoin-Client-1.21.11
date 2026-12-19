package ru.recoin.implement.features.modules.render;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Fx3D;
import ru.recoin.common.util.render.pipeline.AmbiencePipeline;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class Ambience extends Module {
    private static final Identifier FOOTPRINT = Identifier.of("recoin", "textures/fx/fx_footprint.png");
    private static final Identifier MOON_BLUE = Identifier.of("recoin", "textures/fx/fx_moon_blue.png");
    private static final Identifier MOON_RED = Identifier.of("recoin", "textures/fx/fx_moon_red.png");
    private static final Identifier CLOUD = Identifier.of("recoin", "textures/fx/fx_cloud.png");

    public final BooleanSetting fireflies = new BooleanSetting("Светлячки", "Ночью над травой роятся мерцающие огоньки").setValue(true);
    public final BooleanSetting splashes = new BooleanSetting("Брызги при ходьбе", "Брызги из-под ног в воде и под дождём").setValue(true);
    public final BooleanSetting footprints = new BooleanSetting("Следы на снегу и песке", "Отпечатки шагов, которые медленно исчезают").setValue(true);
    public final BooleanSetting twoMoons = new BooleanSetting("Две луны", "Ночью на небе две фэнтези-луны").setValue(true);
    public final BooleanSetting clouds = new BooleanSetting("Живые облака", "Мягкие облака плывут и окрашиваются по времени суток").setValue(true);
    public final BooleanSetting shootingStars = new BooleanSetting("Падающие звёзды", "Ночью иногда пролетают метеоры").setValue(true);
    public final BooleanSetting godRays = new BooleanSetting("Божьи лучи", "Лучи солнца пробиваются сквозь листву и облака").setValue(true);
    public final ValueSetting raysStrength = new ValueSetting("Сила лучей", "Яркость солнечных лучей")
            .setValue(1.0F).range(0.2F, 2.0F).step(0.05F).visible(godRays::isValue);
    public final BooleanSetting valleyFog = new BooleanSetting("Туман в низинах", "Стелющийся туман в оврагах и у воды").setValue(true);
    public final ValueSetting fogDensity = new ValueSetting("Плотность тумана", "Насколько густой туман в низинах")
            .setValue(1.0F).range(0.2F, 2.5F).step(0.05F).visible(valleyFog::isValue);
    public final BooleanSetting killSlowMo = new BooleanSetting("Слоу-мо при убийстве", "Кинематографичное замедление картинки при убийстве").setValue(true);

    private static final AmbiencePipeline PIPELINE = new AmbiencePipeline();
    private final Random random = new Random();
    private final List<Firefly> fireflyList = new ArrayList<>();
    private final ArrayDeque<Footprint> footprintList = new ArrayDeque<>();
    private final Map<UUID, StepState> steps = new HashMap<>();
    private final List<Cloud> cloudList = new ArrayList<>();
    private ShootingStar star;
    private float starTimer = 4.0F;
    private long lastFrame;
    private float time;
    private LivingEntity lastAttacked;
    private long lastAttackAt;
    private float slowMo;

    public Ambience() {
        super("Ambience", "Ambience", ModuleCategory.RENDER);
        setup(fireflies, splashes, footprints, twoMoons, clouds, shootingStars, godRays, raysStrength, valleyFog, fogDensity, killSlowMo);
    }

    public static Ambience getInstance() {
        return Instance.get(Ambience.class);
    }

    @Override
    public void clearWorldState() {
        fireflyList.clear();
        footprintList.clear();
        steps.clear();
        cloudList.clear();
        star = null;
        slowMo = 0.0F;
        PIPELINE.close();
    }

    public float nightFactor() {
        if (mc.world == null) return 0.0F;
        float t = mc.world.getTimeOfDay() % 24000L;
        return smooth(12300.0F, 13600.0F, t) * (1.0F - smooth(22400.0F, 23600.0F, t));
    }

    public float skyAngle() {
        if (mc.world == null) return 0.0F;
        double d = MathHelper.fractionalPart(mc.world.getTimeOfDay() / 24000.0 - 0.25);
        double e = 0.5 - Math.cos(d * Math.PI) / 2.0;
        return (float) ((d * 2.0 + e) / 3.0);
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = MathHelper.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    public float slowMo() {
        return killSlowMo.isValue() ? slowMo : 0.0F;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.getEntity() instanceof LivingEntity living) {
            lastAttacked = living;
            lastAttackAt = System.currentTimeMillis();
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        if (lastAttacked != null) {
            boolean recent = System.currentTimeMillis() - lastAttackAt < 2500L;
            if (recent && (lastAttacked.isDead() || lastAttacked.getHealth() <= 0.0F)) {
                slowMo = 1.0F;
                lastAttacked = null;
            } else if (!recent) {
                lastAttacked = null;
            }
        }
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player.squaredDistanceTo(mc.player) > 32 * 32) continue;
            StepState state = steps.computeIfAbsent(player.getUuid(), id -> new StepState(player.getX(), player.getZ()));
            double dx = player.getX() - state.x;
            double dz = player.getZ() - state.z;
            double moved = Math.sqrt(dx * dx + dz * dz);
            if (moved < 0.55 || !player.isOnGround() && !player.isTouchingWater()) {
                if (moved > 3.0) {
                    state.x = player.getX();
                    state.z = player.getZ();
                }
                continue;
            }
            state.x = player.getX();
            state.z = player.getZ();
            state.left = !state.left;
            float yaw = (float) Math.toRadians(player.getYaw());
            double side = state.left ? -0.13 : 0.13;
            double fx = player.getX() + Math.cos(yaw) * side;
            double fz = player.getZ() + Math.sin(yaw) * side;
            if (footprints.isValue()) addFootprint(fx, player.getY(), fz, yaw);
            if (splashes.isValue()) splash(player, fx, fz);
        }
        if (steps.size() > 64) steps.clear();
    }

    private void addFootprint(double x, double y, double z, float yaw) {
        BlockPos feet = BlockPos.ofFloored(x, y + 0.01, z);
        BlockState atFeet = mc.world.getBlockState(feet);
        double top;
        if (atFeet.isOf(Blocks.SNOW)) {
            top = feet.getY() + atFeet.get(SnowBlock.LAYERS) / 8.0;
        } else {
            BlockState below = mc.world.getBlockState(feet.down());
            boolean soft = below.isOf(Blocks.SNOW_BLOCK) || below.isOf(Blocks.POWDER_SNOW) || below.isIn(BlockTags.SAND);
            if (!soft) return;
            top = feet.getY();
        }
        footprintList.addLast(new Footprint(x, top + 0.012, z, yaw, time));
        while (footprintList.size() > 400) footprintList.removeFirst();
    }

    private void splash(PlayerEntity player, double x, double z) {
        boolean water = player.isTouchingWater() && !player.isSubmergedInWater();
        boolean rain = mc.world.hasRain(player.getBlockPos().up());
        if (!water && !rain) return;
        double y = water ? Math.floor(player.getY()) + 0.9 : player.getY() + 0.05;
        int count = water ? 7 : 4;
        for (int i = 0; i < count; i++) {
            mc.world.addParticleClient(ParticleTypes.SPLASH, x + (random.nextDouble() - 0.5) * 0.3, y,
                    z + (random.nextDouble() - 0.5) * 0.3, (random.nextDouble() - 0.5) * 0.1, 0.2, (random.nextDouble() - 0.5) * 0.1);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.player == null || mc.world == null || event.getStack() == null) return;
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;
        long now = System.nanoTime();
        float dt = lastFrame == 0L ? 0.016F : MathHelper.clamp((now - lastFrame) / 1.0E9F, 0.001F, 0.05F);
        lastFrame = now;
        time += dt;
        slowMo = Math.max(0.0F, slowMo - dt / 1.4F);
        Vec3d cam = camera.getCameraPos();
        float night = nightFactor();

        if (clouds.isValue()) renderClouds(event, cam, dt, night);
        if (night > 0.01F && twoMoons.isValue()) renderMoons(event, cam, night);
        if (shootingStars.isValue()) renderShootingStar(event, cam, dt, night);
        if (footprints.isValue()) renderFootprints(event);
        if (fireflies.isValue()) renderFireflies(event, cam, dt, night);
        else fireflyList.clear();
    }

    private void renderFootprints(WorldRenderEvent event) {
        while (!footprintList.isEmpty() && time - footprintList.peekFirst().born > 25.0F) footprintList.removeFirst();
        if (footprintList.isEmpty() || !Fx3D.begin(event.getStack(), FOOTPRINT, false, true)) return;
        for (Footprint f : footprintList) {
            float age = time - f.born;
            float alpha = 1.0F - MathHelper.clamp((age - 18.0F) / 7.0F, 0.0F, 1.0F);
            Matrix4f m = Fx3D.at(f.x, f.y, f.z).rotateY(-f.yaw);
            Fx3D.quadXZ(m, -0.085F, 0.085F, -0.16F, 0.16F, 0.0F, 1.0F, 0xFFFFFFFF, alpha * 0.8F);
        }
        Fx3D.end();
    }

    private void renderFireflies(WorldRenderEvent event, Vec3d cam, float dt, float night) {
        int target = Math.round(70 * night);
        int attempts = 6;
        while (fireflyList.size() < target && attempts-- > 0) {
            double x = cam.x + (random.nextDouble() - 0.5) * 40.0;
            double z = cam.z + (random.nextDouble() - 0.5) * 40.0;
            int ground = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MathHelper.floor(x), MathHelper.floor(z));
            if (Math.abs(ground - cam.y) > 14) continue;
            BlockState below = mc.world.getBlockState(BlockPos.ofFloored(x, ground - 1, z));
            if (!below.isOf(Blocks.GRASS_BLOCK) && !below.isIn(BlockTags.LEAVES) && !below.isIn(BlockTags.DIRT)) continue;
            Firefly f = new Firefly();
            f.x = x;
            f.y = ground + 0.5 + random.nextDouble() * 2.2;
            f.z = z;
            f.life = 8.0F + random.nextFloat() * 10.0F;
            f.phase = random.nextFloat() * MathHelper.TAU;
            f.blink = 1.5F + random.nextFloat() * 2.5F;
            fireflyList.add(f);
        }
        if (fireflyList.isEmpty()) return;
        if (!Fx3D.begin(event.getStack(), Fx3D.GLOW, true, true)) return;
        for (int i = fireflyList.size() - 1; i >= 0; i--) {
            Firefly f = fireflyList.get(i);
            f.age += dt;
            if (f.age > f.life || f.x - cam.x > 26 || cam.x - f.x > 26 || f.z - cam.z > 26 || cam.z - f.z > 26) {
                fireflyList.remove(i);
                continue;
            }
            f.x += MathHelper.sin(time * 0.7F + f.phase) * 0.35 * dt;
            f.y += MathHelper.sin(time * 0.9F + f.phase * 2.0F) * 0.18 * dt;
            f.z += MathHelper.cos(time * 0.6F + f.phase) * 0.35 * dt;
            float life = Math.min(1.0F, Math.min(f.age / 1.5F, (f.life - f.age) / 1.5F));
            float pulse = (float) Math.pow(0.5 + 0.5 * MathHelper.sin(time * f.blink + f.phase), 2.5);
            float glow = life * pulse * night;
            Fx3D.billboard(f.x, f.y, f.z, 0.55F, 0xFFC8FF5A, glow * 0.2F);
            Fx3D.billboard(f.x, f.y, f.z, 0.16F, 0xFFFFF27A, glow * 0.8F);
            Fx3D.billboard(f.x, f.y, f.z, 0.06F, 0xFFFFFFFF, glow);
        }
        Fx3D.end();
    }

    private final double[] skyA = new double[3], skyB = new double[3];

    private static double[] skyPoint(double[] result, Vec3d cam, double azimuthDeg, double elevationDeg, double distance) {
        double az = Math.toRadians(azimuthDeg);
        double el = Math.toRadians(elevationDeg);
        double cosEl = Math.cos(el);
        result[0] = cam.x + cosEl * Math.cos(az) * distance;
        result[1] = cam.y + Math.sin(el) * distance;
        result[2] = cam.z + cosEl * Math.sin(az) * distance;
        return result;
    }

    private void renderMoons(WorldRenderEvent event, Vec3d cam, float night) {
        float drift = time * 0.4F;
        double[] blue = skyPoint(skyA, cam, 38 + drift, 36, 100);
        double[] red = skyPoint(skyB, cam, 212 + drift * 1.4, 22 + MathHelper.sin(time * 0.02F) * 3, 100);
        if (Fx3D.begin(event.getStack(), Fx3D.GLOW, true, true)) {
            Fx3D.billboard(blue[0], blue[1], blue[2], 46.0F, 0xFF7EA6FF, 0.35F * night);
            Fx3D.billboard(red[0], red[1], red[2], 26.0F, 0xFFFF6A6A, 0.32F * night);
            Fx3D.end();
        }
        if (Fx3D.begin(event.getStack(), MOON_BLUE, false, true)) {
            Fx3D.billboard(blue[0], blue[1], blue[2], 20.0F, 0xFFFFFFFF, night);
            Fx3D.end();
        }
        if (Fx3D.begin(event.getStack(), MOON_RED, false, true)) {
            Fx3D.billboard(red[0], red[1], red[2], 11.0F, 0xFFFFFFFF, night);
            Fx3D.end();
        }
    }

    private void renderShootingStar(WorldRenderEvent event, Vec3d cam, float dt, float night) {
        if (star == null) {
            starTimer -= dt;
            if (starTimer <= 0.0F && night > 0.5F) {
                starTimer = 2.5F + random.nextFloat() * 6.0F;
                ShootingStar s = new ShootingStar();
                s.az = random.nextFloat() * 360.0F;
                s.el = 35.0F + random.nextFloat() * 35.0F;
                double heading = random.nextFloat() * MathHelper.TAU;
                s.dAz = (float) Math.cos(heading) * (25.0F + random.nextFloat() * 20.0F);
                s.dEl = (float) -Math.abs(Math.sin(heading)) * (12.0F + random.nextFloat() * 12.0F);
                s.life = 0.8F + random.nextFloat() * 0.7F;
                star = s;
            }
            return;
        }
        star.age += dt;
        if (star.age >= star.life) {
            star = null;
            return;
        }
        if (!Fx3D.begin(event.getStack(), Fx3D.GLOW, true, true)) return;
        float t = star.age / star.life;
        float brightness = (float) Math.sin(t * Math.PI) * night;
        for (int i = 0; i < 26; i++) {
            float k = i / 26.0F;
            float at = Math.max(0.0F, t - k * 0.35F);
            double[] p = skyPoint(skyA, cam, star.az + star.dAz * at, star.el + star.dEl * at, 100);
            Fx3D.billboard(p[0], p[1], p[2], 1.4F * (1.0F - k * 0.7F), Fx3D.mix(0xFFFFFFFF, 0xFF8EB8FF, k), brightness * (1.0F - k));
        }
        double[] head = skyPoint(skyA, cam, star.az + star.dAz * t, star.el + star.dEl * t, 100);
        Fx3D.billboard(head[0], head[1], head[2], 5.0F, 0xFFBFD8FF, brightness * 0.5F);
        Fx3D.end();
    }

    private void renderClouds(WorldRenderEvent event, Vec3d cam, float dt, float night) {
        double cloudY = Math.max(cam.y + 60.0, 196.0);
        while (cloudList.size() < 26) {
            Cloud c = new Cloud();
            c.x = cam.x + (random.nextDouble() - 0.5) * 400.0;
            c.z = cam.z + (random.nextDouble() - 0.5) * 400.0;
            c.dy = random.nextDouble() * 18.0;
            c.size = 40.0F + random.nextFloat() * 45.0F;
            c.morph = random.nextFloat() * MathHelper.TAU;
            cloudList.add(c);
        }
        float sunset = sunsetFactor();
        int day = Fx3D.mix(0xFFFFFFFF, 0xFFFFB38A, sunset);
        int color = Fx3D.mix(day, 0xFF323D5E, night);
        float alpha = 0.78F - night * 0.38F;
        if (!Fx3D.begin(event.getStack(), CLOUD, false, true)) return;
        for (Cloud c : cloudList) {
            c.x += 1.6 * dt;
            c.z += 0.4 * dt;
            if (c.x - cam.x > 220) c.x -= 440;
            if (cam.x - c.x > 220) c.x += 440;
            if (c.z - cam.z > 220) c.z -= 440;
            if (cam.z - c.z > 220) c.z += 440;
            float breathe = 1.0F + 0.08F * MathHelper.sin(time * 0.15F + c.morph);
            double dx = c.x - cam.x, dz = c.z - cam.z;
            float distanceFade = (float) MathHelper.clamp(1.0 - (Math.sqrt(dx * dx + dz * dz) - 160.0) / 60.0, 0.0, 1.0);
            Fx3D.billboard(c.x, cloudY + c.dy, c.z, c.size * breathe, c.size * 0.5F / breathe, 0.0F, color, alpha * distanceFade);
        }
        Fx3D.end();
    }

    private float sunsetFactor() {
        float angle = skyAngle();
        float distance = Math.min(Math.abs(angle - 0.25F), Math.abs(angle - 0.75F));
        return MathHelper.clamp(1.0F - distance / 0.06F, 0.0F, 1.0F);
    }

    public static void renderPost(Matrix4f projection) {
        Ambience module = getInstance();
        if (module == null || !module.isState() || projection == null || mc.world == null
                || mc.gameRenderer.isRenderingPanorama()) return;
        boolean rays = module.godRays.isValue();
        boolean fog = module.valleyFog.isValue();
        float slow = module.slowMo();
        if (!rays && !fog && slow <= 0.001F) return;
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;
        float angle = module.skyAngle() * MathHelper.TAU;
        float sunX = -MathHelper.sin(angle);
        float sunY = MathHelper.cos(angle);
        float day = MathHelper.clamp(sunY * 4.0F + 0.2F, 0.0F, 1.0F) * (1.0F - mc.world.getRainGradient(1.0F) * 0.7F);
        PIPELINE.draw(projection, camera, module.time, sunX, sunY, 0.0F, day,
                rays ? module.raysStrength.getValue() : 0.0F, fog ? module.fogDensity.getValue() : 0.0F,
                module.nightFactor(), slow);
    }

    private static final class Firefly {
        double x, y, z;
        float age, life, phase, blink;
    }

    private record Footprint(double x, double y, double z, float yaw, float born) {
    }

    private static final class StepState {
        double x, z;
        boolean left;

        StepState(double x, double z) {
            this.x = x;
            this.z = z;
        }
    }

    private static final class Cloud {
        double x, z, dy;
        float size, morph;
    }

    private static final class ShootingStar {
        float az, el, dAz, dEl, age, life;
    }
}
