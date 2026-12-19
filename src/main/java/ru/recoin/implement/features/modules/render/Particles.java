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
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.SpectralArrowEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Fx3D;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class Particles extends Module {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
            .withLocation(Identifier.of("recoin", "particles/ambient"))
            .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
            .withFragmentShader(Identifier.of("recoin", "core/ambient_particles"))
            .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE))
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build();
    private final Map<Identifier, RenderLayer> layers = new HashMap<>();
    private static final Map<String, Identifier> SPRITES = Map.of(
            "Сердца", sprite("heart"), "Снежинки", sprite("snowflake"),
            "Доллары", sprite("dollar"), "Звёзды", sprite("star"), "Свечение", sprite("glow"));
    private final SelectSetting mode = new SelectSetting("Форма", "Вид частиц")
            .value("Сердца", "Снежинки", "Доллары", "Звёзды", "Свечение");
    private final MultiSelectSetting sources = new MultiSelectSetting("Источники", "Когда появляются частицы")
            .value("Вокруг", "Бег", "Жемчуг", "Трезубцы", "Стрелы", "Тотем", "Криты").selected("Вокруг");
    private final ValueSetting amount = new ValueSetting("Количество", "Сколько фоновых частиц появляется за раз")
            .setValue(15).range(1, 50).step(1).visible(() -> sources.isSelected("Вокруг"));
    private final ValueSetting brightness = new ValueSetting("Яркость", "Интенсивность свечения")
            .setValue(1).range(0.1f, 3).step(0.1f);
    private final ArrayDeque<Mote> motes = new ArrayDeque<>();
    private final ArrayDeque<Mote> spareMotes = new ArrayDeque<>();
    private final Map<Entity, Integer> pops = new HashMap<>();
    private Entity target;
    private boolean critical;

    public Particles() {
        super("Particles", ModuleCategory.RENDER);
        setup(mode, sources, amount, brightness);
    }

    private static Identifier sprite(String name) {
        return Identifier.of("recoin", "textures/particles/ambient/" + name + ".png");
    }

    public boolean replacesTotem(Entity entity) {
        return isState() && entity != mc.player && sources.isSelected("Тотем");
    }

    @Override
    public void clearWorldState() {
        motes.clear();
        spareMotes.clear();
        pops.clear();
        target = null;
        critical = false;
    }

    @Override
    public void deactivate() {
        clearWorldState();
        super.deactivate();
    }

    @EventHandler
    public void attack(AttackEvent event) {
        if (!event.isPre() && sources.isSelected("Криты")) target = event.getEntity();
    }

    @EventHandler
    public void packet(PacketEvent event) {
        var world = mc.world;
        if (world == null || !event.isReceive()) return;
        if (event.getPacket() instanceof EntityStatusS2CPacket status && status.getStatus() == 35) {
            mc.execute(() -> {
                if (!isState() || mc.world != world || !sources.isSelected("Тотем")) return;
                Entity entity = status.getEntity(world);
                if (entity != null && entity != mc.player) pops.put(entity, 30);
            });
        } else if (event.getPacket() instanceof EntityAnimationS2CPacket animation && animation.getAnimationId() == 4) {
            mc.execute(() -> {
                if (isState() && mc.world == world && target != null && target.getId() == animation.getEntityId()
                        && sources.isSelected("Криты")) critical = true;
            });
        }
    }

    @EventHandler
    public void tick(TickEvent event) {
        if (mc.world == null || mc.player == null) {
            clearWorldState();
            return;
        }
        long now = System.nanoTime();
        var random = ThreadLocalRandom.current();
        var camera = mc.gameRenderer.getCamera();
        if (sources.isSelected("Вокруг") && mc.player.age % 4 == 0) {
            for (int i = 0, count = amount.getInt(); i < count; i++) {
                double a = Math.toRadians(camera.getYaw() + random.nextDouble(-80, 80));
                Vec3d pos = camera.getCameraPos().add(-Math.sin(a) * random.nextDouble(3, 30),
                        random.nextDouble(-4, 13), Math.cos(a) * random.nextDouble(3, 30));
                spawn(pos, new Vec3d(random.nextDouble(-.225, .225), random.nextDouble(.0025),
                        random.nextDouble(-.225, .225)), ColorUtil.fade(0), now, 3000, .999, false, false);
            }
        }
        if (sources.isSelected("Бег") && mc.player.isSprinting()) {
            Vec3d v = mc.player.getVelocity();
            Vec3d pos = mc.player.getEntityPos().add(random.nextDouble(-.3, .3) - v.x,
                    random.nextDouble() * mc.player.getHeight(), random.nextDouble(-.3, .3) - v.z);
            spawn(pos, v.multiply(-.5, .2, -.5), ColorUtil.fade(mc.player.age), now, 3000, .9, false, true);
        }
        boolean pearls = sources.isSelected("Жемчуг"), arrows = sources.isSelected("Стрелы");
        boolean tridents = sources.isSelected("Трезубцы");
        if (pearls || arrows || tridents) {
            for (Entity e : RenderEntityIndex.of(mc.world).projectiles) {
                boolean pearl = pearls && e instanceof EnderPearlEntity;
                if (!pearl && !((tridents && e instanceof TridentEntity)
                        || (arrows && (e instanceof ArrowEntity || e instanceof SpectralArrowEntity)))) continue;
                if (!pearl && (e.age <= 0 || (e.getX() == e.lastX && e.getY() == e.lastY && e.getZ() == e.lastZ))) continue;
                for (int i = 0; i < 5; i++) {
                    Vec3d v = new Vec3d(random.nextDouble(-.15, .15), (random.nextDouble() - .5) * (pearl ? .2 : .5),
                            random.nextDouble(-.15, .15));
                    spawn(e.getEntityPos(), v, ColorUtil.fade(i * 10), now, 3000, .92, false, false);
                }
            }
        }
        if (!sources.isSelected("Тотем")) pops.clear();
        pops.entrySet().removeIf(entry -> {
            Entity entity = entry.getKey();
            if (entity.isRemoved()) return true;
            Vec3d origin = entity.getEntityPos().add(0, entity.getHeight() / 2, 0);
            for (int i = 0; i < 16; i++) {
                Vec3d v = new Vec3d(random.nextDouble(-1, 1), random.nextDouble(-1, 1), random.nextDouble(-1, 1));
                if (v.lengthSquared() > 1) continue;
                boolean gold = random.nextInt(4) == 0;
                int red = (int) (255 * ((gold ? .6 : .1) + random.nextDouble(.2)));
                int green = (int) (255 * ((gold ? .6 : .4) + random.nextDouble(.3)));
                int color = red << 16 | green << 8 | (int) (random.nextDouble() * 51);
                spawn(origin, v.add(0, .2, 0),
                        color, now, 3000 + random.nextDouble(600), .75, true, true);
            }
            entry.setValue(entry.getValue() - 1);
            return entry.getValue() == 0;
        });
        if (critical && sources.isSelected("Криты") && target != null && !target.isRemoved()) {
            for (int i = 0; i < 30; i++) {
                Vec3d pos = target.getEntityPos().add(0, random.nextDouble() * target.getHeight(), 0);
                Vec3d v = new Vec3d(random.nextDouble(-.3, .3), random.nextDouble(-.15, .35), random.nextDouble(-.3, .3));
                spawn(pos, v, ColorUtil.fade(i * 30), now, 500 + random.nextDouble(1000), .999, true, true);
            }
        }
        critical = false;
        if (target != null && (target.isRemoved() || !sources.isSelected("Криты"))) target = null;
        motes.removeIf(p -> {
            if (now - p.birth < p.life) return false;
            if (spareMotes.size() < 512) {
                p.previous = p.position = p.velocity = null;
                spareMotes.addLast(p);
            }
            return true;
        });
        for (Mote p : motes) p.step();
    }

    private void spawn(Vec3d pos, Vec3d velocity, int color, long now, double ms, double drag, boolean gravity, boolean bounce) {
        Mote mote = motes.size() >= 8192 ? motes.removeFirst() : spareMotes.pollLast();
        if (mote == null) mote = new Mote();
        mote.reset(pos, velocity, color, now, (long) (ms * 1_000_000), drag, gravity, bounce);
        motes.addLast(mote);
    }

    @EventHandler
    public void render(WorldRenderEvent event) {
        if (motes.isEmpty() || mc.world == null) return;
        Identifier texture = SPRITES.getOrDefault(mode.getSelected(), SPRITES.get("Сердца"));
        RenderLayer layer = layers.computeIfAbsent(texture, id -> RenderLayer.of("recoin_ambient_particles",
                RenderSetup.builder(PIPELINE).texture("Sampler0", id).translucent().expectedBufferSize(32768).build()));
        if (!Fx3D.begin(event.getStack(), texture, true, true)) return;
        try {
            long now = System.nanoTime();
            float gain = brightness.getValue() / 3f;
            double delta = event.getPartialTicks();
            var frustum = Render3DUtil.getWorldFrustum();
            for (Mote p : motes) {
                float fade = 1 - (float) (now - p.birth) / p.life;
                if (fade <= 0.004F) continue;
                Vec3d a = p.previous, b = p.position;
                double x = MathHelper.lerp(delta, a.x, b.x);
                double y = MathHelper.lerp(delta, a.y, b.y) + .1;
                double z = MathHelper.lerp(delta, a.z, b.z);
                // Enclose the entire rotated 0.2-block sprite, including its corners.
                if (frustum != null && !frustum.isVisible(new net.minecraft.util.math.Box(
                        x - .16, y - .16, z - .16, x + .16, y + .16, z + .16))) continue;
                if (p.lastGain != gain) {
                    p.lastGain = gain;
                    p.tint = Math.round((p.color >> 16 & 255) * gain) << 16
                            | Math.round((p.color >> 8 & 255) * gain) << 8 | Math.round((p.color & 255) * gain);
                }
                Fx3D.billboard(x, y, z, .2f, p.tint, fade);
            }
        } finally {
            Fx3D.end(layer);
        }
    }

    private final class Mote {
        private Vec3d previous, position, velocity;
        private int color, tint;
        private float lastGain;
        private long birth, life;
        private double drag;
        private boolean gravity, bounce;

        void reset(Vec3d pos, Vec3d velocity, int color, long birth, long life, double drag, boolean gravity, boolean bounce) {
            lastGain = Float.NaN;
            previous = position = pos;
            this.velocity = velocity;
            this.color = color;
            this.birth = birth;
            this.life = life;
            this.drag = drag;
            this.gravity = gravity;
            this.bounce = bounce;
        }

        void step() {
            previous = position;
            if (velocity.lengthSquared() < 1e-6) return;
            if (bounce) {
                var hit = mc.world.raycast(new RaycastContext(position, position.add(velocity),
                        RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
                if (hit.getType() == HitResult.Type.BLOCK) {
                    Vec3d normal = Vec3d.of(hit.getSide().getVector());
                    velocity = velocity.subtract(normal.multiply(2 * velocity.dotProduct(normal)));
                }
            }
            double x = velocity.x * drag, y = velocity.y * drag, z = velocity.z * drag;
            position = position.add(x, y, z);
            double resistance = gravity ? .9998 : .901;
            velocity = new Vec3d(x * resistance, y + (gravity ? -.02 : -.00005), z * resistance);
        }
    }
}
