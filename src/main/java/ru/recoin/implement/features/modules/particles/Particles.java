package ru.recoin.implement.features.modules.particles;

import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.SpectralArrowEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.GroupSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Fx3D;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;

public final class Particles extends Module {
    private static final int MAX_PARTICLES = 512;
    private static final int WORLD_PARTICLE_COUNT = 96;
    private static final double WORLD_RADIUS = 18.0;
    private static final double WORLD_KEEP_DISTANCE_SQUARED = 24.0 * 24.0;
    private static final String IDLE = "Бездействие";
    private static final String RUN = "Бег";
    private static final String PEARL = "Падение перла";
    private static final String TRIDENT = "Падение трезубца";
    private static final String ARROW = "Падение стрелы";
    private static final String TOTEM = "Снесение тотема";
    private static final String CRIT = "Крит";

    private final SelectSetting mode = new SelectSetting("Режим", "Форма частицы")
            .value("Сердечки", "Снежинки", "Доллары", "Звёздочки").selected("Сердечки");
    private final MultiSelectSetting sources = new MultiSelectSetting("Добавлять при", "События появления частиц")
            .value(IDLE, RUN, PEARL, TRIDENT, ARROW, TOTEM, CRIT).selected(IDLE, RUN, TOTEM, CRIT);
    private final ValueSetting amount = new ValueSetting("Количество", "Количество частиц за одно событие")
            .setValue(6.0F).range(1, 20);
    private final ValueSetting brightness = new ValueSetting("Яркость", "Яркость свечения частиц")
            .setValue(0.8F).range(0.0F, 1.0F).step(0.01F);
    private final ArrayDeque<Particle> particles = new ArrayDeque<>();
    private final ArrayDeque<Particle> worldParticles = new ArrayDeque<>();

    public Particles() {
        super("Particles", "Particles", ModuleCategory.RENDER);
        setup(new GroupSetting("Sprites", "Настройки частиц", false).settings(mode, sources, amount, brightness));
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) {
            clearParticles();
            return;
        }

        particles.removeIf(Particle::tick);
        Vec3d position = mc.player.getEntityPos();
        if (sources.isSelected(IDLE)) updateWorldParticles(position);
        else worldParticles.clear();
        boolean moving = mc.player.getVelocity().horizontalLengthSquared() > 0.0025;
        if (moving && sources.isSelected(RUN) && mc.player.age % 3 == 0) {
            spawn(position.add(0.0, 0.18, 0.0), amount.getInt());
        }

        if (sources.isSelected(PEARL) || sources.isSelected(TRIDENT) || sources.isSelected(ARROW)) {
            for (Entity entity : mc.world.getOtherEntities(mc.player, mc.player.getBoundingBox().expand(32.0),
                    this::isFallingSource)) {
                spawn(entity.getEntityPos(), amount.getInt());
            }
        }
    }

    private void updateWorldParticles(Vec3d center) {
        worldParticles.removeIf(particle ->
                particle.position.squaredDistanceTo(center) > WORLD_KEEP_DISTANCE_SQUARED || particle.tick());

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 24 && worldParticles.size() < WORLD_PARTICLE_COUNT; attempt++) {
            double angle = random.nextDouble(MathHelper.TAU);
            double radius = Math.sqrt(random.nextDouble(4.0, WORLD_RADIUS * WORLD_RADIUS));
            Vec3d point = center.add(Math.cos(angle) * radius, random.nextDouble(-3.0, 8.0),
                    Math.sin(angle) * radius);
            BlockPos block = BlockPos.ofFloored(point);
            if (!mc.world.isChunkLoaded(block) || !mc.world.getBlockState(block).isAir()) continue;

            Vec3d velocity = new Vec3d(random.nextDouble(-0.012, 0.012), random.nextDouble(-0.006, 0.012),
                    random.nextDouble(-0.012, 0.012));
            worldParticles.addLast(new Particle(point, velocity, random.nextInt(65, 121),
                    (float) random.nextDouble(0.12, 0.26), random.nextFloat() * MathHelper.TAU,
                    (float) random.nextDouble(-0.035, 0.035), true));
        }
    }

    private boolean isFallingSource(Entity entity) {
        if (entity.getVelocity().y >= -0.01) return false;
        if (entity instanceof EnderPearlEntity) return sources.isSelected(PEARL);
        if (entity instanceof TridentEntity) return sources.isSelected(TRIDENT);
        return (entity instanceof ArrowEntity || entity instanceof SpectralArrowEntity) && sources.isSelected(ARROW);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isReceive() || mc.world == null) return;
        var world = mc.world;
        if (event.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 35) {
            mc.execute(() -> {
                if (isState() && mc.world == world && sources.isSelected(TOTEM)) {
                    burst(status.getEntity(world));
                }
            });
        } else if (event.getPacket() instanceof EntityAnimationS2CPacket animation && animation.getAnimationId() == 4) {
            mc.execute(() -> {
                if (isState() && mc.world == world && sources.isSelected(CRIT)) {
                    burst(world.getEntityById(animation.getEntityId()));
                }
            });
        }
    }

    private void burst(Entity entity) {
        if (entity != null) {
            spawn(entity.getBoundingBox().getCenter(), amount.getInt());
        }
    }

    private void spawn(Vec3d center, int count) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            if (particles.size() >= MAX_PARTICLES) particles.removeFirst();
            Vec3d position = center.add(random.nextDouble(-0.2, 0.2), random.nextDouble(-0.15, 0.15),
                    random.nextDouble(-0.2, 0.2));
            Vec3d velocity = new Vec3d(random.nextDouble(-0.09, 0.09), random.nextDouble(0.015, 0.12),
                    random.nextDouble(-0.09, 0.09));
            particles.addLast(new Particle(position, velocity, random.nextInt(15, 29),
                    (float) random.nextDouble(0.11, 0.23), random.nextFloat() * MathHelper.TAU,
                    (float) random.nextDouble(-0.09, 0.09), false));
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        float light = brightness.getValue();
        if ((particles.isEmpty() && worldParticles.isEmpty()) || light <= 0.0F
                || !Fx3D.begin(event.getStack(), texture(), false, true)) return;
        try {
            float partial = event.getPartialTicks();
            int color = ColorUtil.multDark(ColorUtil.getClientColor(), light);
            drawParticles(worldParticles, partial, color);
            drawParticles(particles, partial, color);
        } finally {
            Fx3D.end();
        }
    }

    private static void drawParticles(ArrayDeque<Particle> particles, float partial, int color) {
        for (Particle particle : particles) {
            Vec3d previous = particle.previous;
            Vec3d position = particle.position;
            float age = Math.max(0.0F, particle.age - 1 + partial);
            float alpha = 1.0F - age / particle.life;
            if (particle.worldParticle) alpha *= Math.min(1.0F, age / 8.0F);
            Fx3D.billboard(MathHelper.lerp(partial, previous.x, position.x),
                    MathHelper.lerp(partial, previous.y, position.y), MathHelper.lerp(partial, previous.z, position.z),
                    particle.size, particle.size,
                    particle.angle + age * particle.spin, color, alpha);
        }
    }

    private Identifier texture() {
        String sprite = switch (mode.getSelected()) {
            case "Снежинки" -> "snowflake";
            case "Доллары" -> "dollar";
            case "Звёздочки" -> "star";
            default -> "heart";
        };
        return Identifier.of("recoin", "textures/particles/sprites/" + sprite + ".png");
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        clearParticles();
    }

    @Override
    public void deactivate() {
        clearParticles();
        super.deactivate();
    }

    private void clearParticles() {
        particles.clear();
        worldParticles.clear();
    }

    private static final class Particle {
        private Vec3d previous;
        private Vec3d position;
        private Vec3d velocity;
        private int age;
        private final int life;
        private final float size;
        private final float angle;
        private final float spin;
        private final boolean worldParticle;

        private Particle(Vec3d position, Vec3d velocity, int life, float size, float angle, float spin,
                         boolean worldParticle) {
            this.previous = position;
            this.position = position;
            this.velocity = velocity;
            this.life = life;
            this.size = size;
            this.angle = angle;
            this.spin = spin;
            this.worldParticle = worldParticle;
        }

        private boolean tick() {
            previous = position;
            position = position.add(velocity);
            if (!worldParticle) velocity = velocity.multiply(0.92).add(0.0, -0.006, 0.0);
            return ++age >= life;
        }
    }
}
