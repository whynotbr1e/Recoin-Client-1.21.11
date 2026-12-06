package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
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
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.particle.ParticleUpdateExecutor;
import ru.recoin.common.util.render.TrailRenderer;
import ru.recoin.common.util.spatial.BlockCollisionGrid;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.player.EntityRemovalEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.particles.types.WorldParticle;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Getter
@FieldDefaults(level = AccessLevel.PUBLIC, makeFinal = true)
public class Trails extends Module implements IParticleModule {
    public static final float FIXED_OUTLINE_WIDTH = 1.27F;
    public static final float FIXED_OUTLINE_ALPHA = 255.54F;
    public static final float FIXED_DOWN = 0.0F;
    public static final float FIXED_HEIGHT = 100.0F;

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

    static long TRAIL_SAMPLE_MS = 12L;
    List<WorldParticle> particles = new ArrayList<>();
    Map<Integer, Long> particleSpawnTimes = new HashMap<>();
    BlockCollisionGrid particleCollisionGrid = new BlockCollisionGrid(0.25F, 0.006F);

    @NonFinal
    long lastTrailUpdateTime;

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
        particleSpawnTimes.clear();
        particleCollisionGrid.clear();
        lastTrailUpdateTime = 0L;
    }

    @EventHandler
    public void onEntityRemoved(EntityRemovalEvent event) {
        if (event.entity() instanceof PlayerEntity player && player.getEntityWorld() == mc.world) {
            particleSpawnTimes.remove(player.getId());
        }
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

        if (players.isSelected("Particles")) {
            spawnParticles();
            renderParticles(event);
            return;
        }
        particles.clear();
        particleSpawnTimes.clear();
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastTrailUpdateTime >= TRAIL_SAMPLE_MS) {
            lastTrailUpdateTime = currentTime;
            updateTrails();
        }
        try {
            queuePlayerTrails(event.getStack());
            TrailRenderer.renderBatches();
        } finally {
            TrailRenderer.clearFrameBatches();
        }
    }

    private void spawnParticles() {
        long now = System.currentTimeMillis();
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (!shouldRenderFor(player) || !isMoving(player)) continue;
            long lastSpawn = particleSpawnTimes.getOrDefault(player.getId(), 0L);
            if (now - lastSpawn < 45L) continue;
            particleSpawnTimes.put(player.getId(), now);

            ThreadLocalRandom random = ThreadLocalRandom.current();
            Vec3d center = MathUtil.interpolate(player).add(
                    random.nextDouble(-0.22D, 0.22D),
                    player.getHeight() * 0.54D + random.nextDouble(-0.12D, 0.12D),
                    random.nextDouble(-0.22D, 0.22D));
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

        List<WorldParticle> expired = ParticleUpdateExecutor.updateParticles(
                particles, now, particle -> true, collisionGrid);
        if (!expired.isEmpty()) {
            Set<WorldParticle> expiredSet = Collections.newSetFromMap(new IdentityHashMap<>(expired.size() * 2));
            expiredSet.addAll(expired);
            particles.removeIf(expiredSet::contains);
        }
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

    private void queuePlayerTrails(net.minecraft.client.util.math.MatrixStack stack) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        double maxRenderDistSq = 64 * 64;

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) {
                if (mc.options.getPerspective().isFirstPerson()) continue;
            } else if (!friends.isValue() || !FriendUtils.isFriend(player)) {
                continue;
            }
            if (!(player.squaredDistanceTo(cameraPos) <= maxRenderDistSq)) continue;
            List<Trail> list = ((IEntityTrails) player).getTrails();
            if (list.isEmpty()) continue;
            if (players.isSelected("Нити")) {
                TrailRenderer.queueThreads(stack, list, this);
                continue;
            }
            TrailRenderer.queueTrails(stack, list, this);
            if (outline.isValue()) {
                TrailRenderer.queueDebugLines(stack, list, this);
            }
        }
    }

    private void queuePlayerTails(net.minecraft.client.util.math.MatrixStack stack) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        double maxRenderDistSq = 64 * 64;

        mc.world.getPlayers().stream()
                .filter(player -> {
                    if (player == mc.player) {
                        return !mc.options.getPerspective().isFirstPerson();
                    }
                    return friends.isValue() && FriendUtils.isFriend(player);
                })
                .filter(player -> player.squaredDistanceTo(cameraPos) <= maxRenderDistSq)
                .map(player -> ((IEntityTrails) player).getTrails())
                .filter(list -> !list.isEmpty())
                .forEach(list -> TrailRenderer.queueTails(stack, list, this));
    }

    private void updateTrails() {
        Color baseColor = new Color(ColorUtil.getClientColor(), true);

        for (PlayerEntity player : mc.world.getPlayers()) {
            List<Trail> trails = ((IEntityTrails) player).getTrails();
            boolean shouldCreateTrail = false;

            if (player != mc.player && (player.getZ() != player.lastZ || player.getX() != player.lastX)) {
                if (friends.isValue() && FriendUtils.isFriend(player)) {
                    shouldCreateTrail = true;
                }
            }

            if (player == mc.player && (mc.player.getVelocity().x != 0 || mc.player.getVelocity().z != 0)
                    && !mc.options.getPerspective().isFirstPerson()) {
                shouldCreateTrail = true;
            }

            if (!shouldCreateTrail) {
                continue;
            }

            Vec3d interpolatedPos = MathUtil.interpolate(player);
            Vec3d lastPos = trails.isEmpty() ? new Vec3d(player.lastX, player.lastY, player.lastZ) : trails.getLast().currentPos;
            long lifetime = (long) (trailDuration.getValue() * 1000.0F);
            double distance = lastPos.distanceTo(interpolatedPos);

            if (players.isSelected("Нити")) {
                if (distance > 8.0D) {
                    trails.clear();
                    continue;
                }
                if (distance < 0.002D) continue;
            }

            int subdivisions = Math.max(1, (int) Math.ceil(distance * 3.0));
            subdivisions = Math.min(subdivisions, 10);

            for (int sub = 0; sub < subdivisions; sub++) {
                float t = (float) sub / subdivisions;
                float nextT = (float) (sub + 1) / subdivisions;

                Vec3d subFrom = new Vec3d(
                        lastPos.x + (interpolatedPos.x - lastPos.x) * t,
                        lastPos.y + (interpolatedPos.y - lastPos.y) * t,
                        lastPos.z + (interpolatedPos.z - lastPos.z) * t
                );

                Vec3d subTo = new Vec3d(
                        lastPos.x + (interpolatedPos.x - lastPos.x) * nextT,
                        lastPos.y + (interpolatedPos.y - lastPos.y) * nextT,
                        lastPos.z + (interpolatedPos.z - lastPos.z) * nextT
                );

                trails.add(new Trail(subFrom, subTo, baseColor, player.getHeight(), lifetime));
            }
        }
    }

    private void cleanupExpiredTrails() {
        for (PlayerEntity player : mc.world.getPlayers()) {
            ((IEntityTrails) player).getTrails().removeIf(Trail::shouldRemove);
        }
    }

    public static class Trail implements QuickImports {
        private final Vec3d prevPos;
        public Vec3d currentPos;
        private final Color color;
        public final float entityHeight;
        private final long creationTime;
        private final long maxLifetime;

        private long lastCacheTime = -1L;
        private float cachedProgress;
        private float cachedAlpha = 1.0F;

        public Trail(Vec3d from, Vec3d to, Color color, float entityHeight, long maxLifetimeMs) {
            this.prevPos = from;
            this.currentPos = to;
            this.color = color;
            this.entityHeight = entityHeight;
            this.creationTime = System.currentTimeMillis();
            this.maxLifetime = maxLifetimeMs;
        }

        public Vec3d interpolate(float pt) {
            double x = prevPos.x + ((currentPos.x - prevPos.x) * pt);
            double y = prevPos.y + ((currentPos.y - prevPos.y) * pt);
            double z = prevPos.z + ((currentPos.z - prevPos.z) * pt);
            return new Vec3d(x, y, z);
        }

        public Color color() {
            return color;
        }

        public long getCreationTime() {
            return creationTime;
        }

        private void updateCache() {
            long currentTime = System.currentTimeMillis();
            if (currentTime != lastCacheTime) {
                lastCacheTime = currentTime;
                long age = currentTime - creationTime;
                cachedProgress = Math.min(1.0F, (float) age / (float) maxLifetime);
                cachedAlpha = 1.0F - cachedProgress;
            }
        }

        public float getProgress() {
            updateCache();
            return cachedProgress;
        }

        public float getAlpha() {
            updateCache();
            return cachedAlpha;
        }

        public boolean shouldRemove() {
            return System.currentTimeMillis() - creationTime >= maxLifetime;
        }
    }

}
