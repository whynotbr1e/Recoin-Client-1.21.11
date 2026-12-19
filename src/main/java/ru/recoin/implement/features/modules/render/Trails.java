package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.api.accessor.IEntityTrails;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.IParticleModule;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.TrailRenderer;
import ru.recoin.common.util.spatial.BlockCollisionGrid;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.player.EntityRemovalEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.particles.types.WorldParticle;
import ru.recoin.implement.screens.menu.MenuPlayerPreview;

import java.awt.Color;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ThreadLocalRandom;

@Getter
@FieldDefaults(level = AccessLevel.PUBLIC, makeFinal = true)
public class Trails extends Module implements IParticleModule {
    public static final float FIXED_OUTLINE_WIDTH = 1.27F;
    public static final float FIXED_OUTLINE_ALPHA = 255.54F;

    public static Trails getInstance() {
        return Instance.get(Trails.class);
    }

    SelectSetting players = new SelectSetting("Players", "What kind of trail to render")
            .value("Trail", "Нити", "Particles").selected("Trail");
    BooleanSetting friends = new BooleanSetting("Friends", "Render trails for friends")
            .setValue(false);

    SelectSetting style = new SelectSetting("Style", "Trail vertical fade style")
            .value("Solid", "Faded", "Invert").selected("Solid")
            .visible(() -> players.isSelected("Trail"));
    ValueSetting alphaFactor = new ValueSetting("Alpha Factor", "Invert alpha center factor")
            .setValue(50F).range(0F, 100F).visible(() -> players.isSelected("Trail") && style.isSelected("Invert"));
    ValueSetting trailAlpha = new ValueSetting("Alpha", "Trail alpha")
            .setValue(100F).range(0F, 100F).visible(() -> !players.isSelected("Particles"));
    BooleanSetting outline = new BooleanSetting("Outline", "Draw trail outline")
            .setValue(true).visible(() -> players.isSelected("Trail"));

    ValueSetting trailDuration = new ValueSetting("Duration", "Trail duration in seconds")
            .setValue(1.5F).range(0.1F, 4.0F).step(0.05F).visible(() -> !players.isSelected("Particles"));

    ValueSetting threadCount = new ValueSetting("Количество нитей", "Количество светящихся нитей в следе")
            .setValue(12).range(1, 24).visible(() -> players.isSelected("Нити"));
    BooleanSetting threadGlow = new BooleanSetting("Свечение", "Мягкое свечение вокруг нитей")
            .setValue(true).visible(() -> players.isSelected("Нити"));
    ValueSetting threadGlowStrength = new ValueSetting("Яркость свечения", "Интенсивность свечения нитей")
            .setValue(100F).range(0F, 200F).step(5F)
            .visible(() -> players.isSelected("Нити") && threadGlow.isValue());

    SelectSetting particlePhysics = new SelectSetting("Particle Physics", "Particle movement behavior")
            .value("On", "Off")
            .selected("On")
            .visible(() -> players.isSelected("Particles"));

    SelectSetting particleType = new SelectSetting("Particle Type", "Shared particle appearance")
            .value("Stars", "Hearts", "Bloom", "Blink", "Coron", "Dollar", "Flame", "Snowflake", "Virus")
            .selected("Bloom")
            .visible(() -> players.isSelected("Particles"));

    SelectSetting particleColorMode = new SelectSetting("Particle Color Mode", "Trail particle color mode")
            .value("Sync").selected("Sync");
    SelectSetting particleColorAnimation = new SelectSetting("Particle Color Animation", "Trail particle color animation")
            .value("Wave").selected("Wave");

    private static final long TRAIL_SAMPLE_MS = 12L;
    List<WorldParticle> particles = new ArrayList<>();
    private final Map<Integer, ParticleEmission> particleEmissions = new HashMap<>();
    BlockCollisionGrid particleCollisionGrid = new BlockCollisionGrid(0.25F, 0.006F);

    private final Map<PlayerEntity, Anchor> renderedAnchors = new IdentityHashMap<>();

    public Trails() {
        super("Trails", ModuleCategory.RENDER);
        setup(players, friends, style, alphaFactor, trailAlpha, outline, trailDuration,
                threadCount, threadGlow, threadGlowStrength, particleType, particlePhysics);
    }

    @Override
    public SelectSetting getColorMode() {
        return particleColorMode;
    }

    @Override
    public SelectSetting getColorAnimation() {
        return particleColorAnimation;
    }

    @Override
    public int[] getCustomColors() {
        return null;
    }

    @Override
    public void deactivate() {
        if (mc.world != null) {
            mc.world.getPlayers().forEach(player -> ((IEntityTrails) player).getTrails().clear());
        }
        super.deactivate();
    }

    @Override
    public void clearWorldState() {
        TrailRenderer.clearFrameBatches();
        particles.clear();
        particleEmissions.clear();
        particleCollisionGrid.clear();
        renderedAnchors.clear();
    }

    @EventHandler
    public void onEntityRemoved(EntityRemovalEvent event) {
        if (event.entity() instanceof PlayerEntity player && player.getEntityWorld() == mc.world) {
            particleEmissions.remove(player.getId());
            renderedAnchors.remove(player);
        }
    }

    public void captureAnchor(PlayerEntityRenderState state, PlayerEntityModel model, MatrixStack matrices,
                              CameraRenderState camera) {
        if (mc.player == null || mc.world == null || state.spectator || state.invisible
                || state.getData(MenuPlayerPreview.AVATAR) != null || camera.pos == null
                || !camera.pos.equals(mc.gameRenderer.getCamera().getCameraPos())) return;
        if (!(mc.world.getEntityById(state.id) instanceof PlayerEntity player) || !shouldRenderFor(player)) return;

        matrices.push();
        try {
            model.getRootPart().applyTransform(matrices);
            BodyPart torso = capturePart(model.body, matrices, camera.pos, 0.5F, 11.5F, 3.6F);
            BodyPart leftArm = capturePart(model.leftArm, matrices, camera.pos, -1.5F, 9.5F, 1.0F);
            BodyPart rightArm = capturePart(model.rightArm, matrices, camera.pos, -1.5F, 9.5F, 1.0F);
            BodyPart leftLeg = capturePart(model.leftLeg, matrices, camera.pos, 0.5F, 11.5F, 1.6F);
            BodyPart rightLeg = capturePart(model.rightLeg, matrices, camera.pos, 0.5F, 11.5F, 1.6F);
            Vec3d lower = leftLeg.lower().lerp(rightLeg.lower(), 0.5);
            renderedAnchors.put(player, new Anchor(lower, torso.upper(), torso.side(),
                    List.of(torso, leftArm, rightArm, leftLeg, rightLeg)));
        } finally {
            matrices.pop();
        }
    }

    private final transient Vector3f partScratch = new Vector3f();

    private BodyPart capturePart(ModelPart part, MatrixStack matrices, Vec3d camera,
                                        float top, float bottom, float halfWidth) {
        matrices.push();
        try {
            part.applyTransform(matrices);
            Matrix4f pose = matrices.peek().getPositionMatrix();
            Vector3f side = pose.transformDirection(1.0F, 0.0F, 0.0F, partScratch);
            Vec3d direction = new Vec3d(side.x, side.y, side.z);
            return new BodyPart(worldPoint(pose, camera, bottom, side), worldPoint(pose, camera, top, side),
                    direction, halfWidth / 16.0);
        } finally {
            matrices.pop();
        }
    }

    private static Vec3d worldPoint(Matrix4f pose, Vec3d camera, float modelY, Vector3f scratch) {
        // Player model coordinates are in sixteenths of a block, with +Z at the back.
        Vector3f point = pose.transformPosition(0.0F, modelY / 16.0F, 2.0F / 16.0F, scratch);
        return camera.add(point.x, point.y, point.z);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) {
            return;
        }

        cleanupExpiredTrails();
        updateParticles();
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) {
            return;
        }

        try {
            long now = System.currentTimeMillis();
            if (players.isSelected("Particles")) {
                spawnParticles(now);
                renderParticles(event);
                return;
            }
            particles.clear();
            particleEmissions.clear();
            updateTrails(now);
            queuePlayerTrails(event.getStack());
            TrailRenderer.renderBatches();
        } finally {
            renderedAnchors.clear();
            TrailRenderer.clearFrameBatches();
        }
    }

    private void spawnParticles(long now) {
        for (var entry : renderedAnchors.entrySet()) {
            PlayerEntity player = entry.getKey();
            if (!isMoving(player)) continue;
            Anchor anchor = entry.getValue();
            ParticleEmission emission = particleEmissions.get(player.getId());
            if (emission != null && now - emission.time() < 45L) continue;
            int partIndex = emission == null ? 0 : emission.nextPart();
            BodyPart source = anchor.parts().get(partIndex);
            particleEmissions.put(player.getId(), new ParticleEmission(now, (partIndex + 1) % anchor.parts().size()));

            ThreadLocalRandom random = ThreadLocalRandom.current();
            Vec3d center = source.point(random.nextDouble(), random.nextDouble(-1.0, 1.0));
            boolean physics = particlePhysics.isSelected("On");
            particles.add(new WorldParticle(
                    center.x,
                    center.y,
                    center.z,
                    new Color(ColorUtil.getClientColor(), true),
                    random.nextFloat() * 360.0F,
                    random.nextFloat(4.0F, 14.0F),
                    0.0F,
                    particleType.getSelected(),
                    physics ? "Fall" : "Emerge",
                    null,
                    random.nextFloat(1.1F, 1.75F),
                    random.nextFloat(1.15F, 1.85F),
                    1.0F,
                    this));
        }
        if (particles.size() > 450) {
            particles.subList(0, particles.size() - 450).clear();
        }
    }

    private void updateParticles() {
        if (mc.world == null || !players.isSelected("Particles")) {
            particles.clear();
            return;
        }

        long now = System.currentTimeMillis();
        BlockCollisionGrid collisionGrid = null;
        if (particlePhysics.isSelected("On")) {
            particleCollisionGrid.updateBlocks(mc.world, mc.player.getX(), mc.player.getY(), mc.player.getZ(), 28);
            collisionGrid = particleCollisionGrid;
        }

        // Trails are capped at 450 particles. Compact in update order without a removal list or set.
        int kept = 0;
        int count = particles.size();
        for (int i = 0; i < count; i++) {
            WorldParticle particle = particles.get(i);
            if (particle.update(now, true, collisionGrid)) continue;
            if (kept != i) particles.set(kept, particle);
            kept++;
        }
        if (kept < count) particles.subList(kept, count).clear();
    }

    private void renderParticles(WorldRenderEvent event) {
        long now = System.currentTimeMillis();
        for (WorldParticle particle : particles) {
            particle.render(event.getStack(), now);
        }
    }

    private boolean shouldRenderFor(PlayerEntity player) {
        if (player == mc.player) return !mc.options.getPerspective().isFirstPerson();
        return friends.isValue() && FriendUtils.isFriend(player);
    }

    private boolean isMoving(PlayerEntity player) {
        return Math.abs(player.getX() - player.lastX) > 0.001D
                || Math.abs(player.getZ() - player.lastZ) > 0.001D;
    }

    private void queuePlayerTrails(MatrixStack stack) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        double maxRenderDistSq = 64 * 64;

        boolean threads = players.isSelected("Нити");
        boolean drawOutline = outline.isValue();
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!shouldRenderFor(player) || player.squaredDistanceTo(cameraPos) > maxRenderDistSq) continue;
            List<Trail> list = ((IEntityTrails) player).getTrails();
            if (list.isEmpty()) continue;
            if (threads) {
                TrailRenderer.queueThreads(stack, list, this);
                continue;
            }
            TrailRenderer.queueTrails(stack, list, this);
            if (drawOutline) {
                TrailRenderer.queueOutline(list);
            }
        }
    }

    private void updateTrails(long now) {
        long lifetime = (long) (trailDuration.getValue() * 1000.0F);
        for (var entry : renderedAnchors.entrySet()) {
            PlayerEntity player = entry.getKey();
            Anchor anchor = entry.getValue();
            List<Trail> trails = ((IEntityTrails) player).getTrails();
            Trail last = trails.isEmpty() ? null : trails.getLast();
            double distanceSq = last == null ? 0.0 : last.anchor.lower().squaredDistanceTo(anchor.lower());
            if (distanceSq > 64.0) {
                trails.clear();
                last = null;
            }
            if (isMoving(player) && (last == null || now - last.creationTime >= TRAIL_SAMPLE_MS && distanceSq > 0.000004)) {
                trails.add(new Trail(anchor, now, lifetime));
            } else if (last != null) {
                // Keep the tip attached between samples without extending the lifetime of a stopped trail.
                last.anchor = anchor;
            }
        }
    }

    private void cleanupExpiredTrails() {
        long now = System.currentTimeMillis();
        for (PlayerEntity player : mc.world.getPlayers()) {
            List<Trail> trails = ((IEntityTrails) player).getTrails();
            if (trails instanceof ru.recoin.common.util.render.TimedHistory<?> ring) ring.expire(now);
            else if (!trails.isEmpty()) trails.removeIf(trail -> now >= trail.expiresAt());
        }
    }

    private record ParticleEmission(long time, int nextPart) {}

    public record BodyPart(Vec3d lower, Vec3d upper, Vec3d side, double halfWidth) {
        public Vec3d point(double height, double across) {
            return lower.lerp(upper, height).add(side.multiply(across * halfWidth));
        }
    }

    public record Anchor(Vec3d lower, Vec3d upper, Vec3d side, List<BodyPart> parts) {
        public Vec3d point(double height) {
            return lower.lerp(upper, height);
        }
    }

    public static final class Trail {
        private Anchor anchor;
        private final long creationTime;
        private final long maxLifetime;

        private Trail(Anchor anchor, long creationTime, long maxLifetime) {
            this.anchor = anchor;
            this.creationTime = creationTime;
            this.maxLifetime = maxLifetime;
        }

        public Anchor anchor() { return anchor; }

        public long creationTime() { return creationTime; }

        public long expiresAt() { return creationTime + maxLifetime; }

        public float progress(long now) {
            return Math.clamp((float) (now - creationTime) / maxLifetime, 0.0F, 1.0F);
        }
    }
}
