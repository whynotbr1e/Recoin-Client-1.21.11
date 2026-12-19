package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.SourceFactor;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.util.math.MatrixStack;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import ru.recoin.compat.render.GlStateManager;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.render.effects.BloodKillEffect;
import ru.recoin.common.util.render.effects.KillEffectRenderer;
import ru.recoin.common.util.render.effects.KillEffectStyle;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.ShaderProgramKeys;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.EntityRemovalEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.Aura;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class KillEffect extends Module {
    private static final Identifier BLOOM_TEXTURE = Identifier.of("recoin", "textures/bloom.png");
    private static final long RECENT_ATTACK_MS = 4000L;
    private static final float STRIKE_TIME = 0.16F;
    private static final float[] GLOW_WIDTHS = {30.0F, 20.0F, 13.0F, 8.0F};
    private static final float[] GLOW_ALPHAS = {0.035F, 0.06F, 0.1F, 0.18F};
    private static final RenderLayer BOLT_LINES = RenderLayer.of("kill_lightning", RenderSetup.builder(
            RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
                    .withLocation(Identifier.of("recoin", "pipeline/kill_lightning"))
                    .withBlend(new BlendFunction(SourceFactor.SRC_ALPHA, DestFactor.ONE))
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()).translucent().expectedBufferSize(65536).build());

    public static KillEffect getInstance() {
        return Instance.get(KillEffect.class);
    }

    public boolean replacesModel(LivingEntity entity) {
        return isState() && effectWorld == entity.getEntityWorld() && effectRenderer.replacesModel(entity, System.currentTimeMillis());
    }

    final SelectSetting mode = new SelectSetting("Mode", "Style of kill effect")
            .value(KillEffectStyle.choices("Blood", "Black Flash", "Lightning"))
            .selected("Blood");

    final ValueSetting duration = new ValueSetting("Duration", "Kill effect duration in seconds")
            .setValue(0.5F).range(0.2F, 3.0F).step(0.1F)
            .visible(() -> mode.isSelected("Black Flash"));

    final ValueSetting lightningDuration = new ValueSetting("Lightning Duration", "Как долго держится молния, в секундах")
            .setValue(1.4F).range(0.6F, 3.0F).step(0.1F)
            .visible(() -> mode.isSelected("Lightning"));

    final ValueSetting strikes = new ValueSetting("Strikes", "Сколько раз молния бьёт подряд")
            .setValue(1.0F).range(1.0F, 4.0F).step(1.0F)
            .visible(() -> mode.isSelected("Lightning"));

    final BooleanSetting thunder = new BooleanSetting("Thunder", "Звук грома при ударе")
            .setValue(true).visible(() -> mode.isSelected("Lightning"));

    final SelectSetting colorMode = new SelectSetting("Color Mode", "Lightning color source")
            .value("Theme", "Custom")
            .selected("Theme")
            .visible(() -> mode.isSelected("Lightning"));

    final ColorSetting customColor = new ColorSetting("Custom Color", "Custom lightning color")
            .setColor(0xFF55FFFF)
            .visible(() -> mode.isSelected("Lightning") && colorMode.isSelected("Custom"));

    final ColorSetting bloodColor = new ColorSetting("Blood Color", "Color of the liquid")
            .setColor(0xFF8A0303).visible(() -> mode.isSelected("Blood"));
    final ValueSetting bloodAmount = new ValueSetting("Blood Amount", "Number of primary droplets")
            .setValue(110.0F).range(10, 250).step(5.0F).visible(() -> mode.isSelected("Blood"));
    final ValueSetting bloodPower = new ValueSetting("Blood Spread", "Initial spray strength")
            .setValue(1.0F).range(0.3F, 2.5F).step(0.1F).visible(() -> mode.isSelected("Blood"));
    final ValueSetting bloodSize = new ValueSetting("Droplet Size", "Scale of droplets and their deposited liquid")
            .setValue(1.0F).range(0.3F, 3.0F).step(0.1F).visible(() -> mode.isSelected("Blood"));
    final ValueSetting bloodTime = new ValueSetting("Stain Lifetime", "Seconds before surface stains dry and fade")
            .setValue(12.0F).range(1.0F, 30.0F).step(0.5F).visible(() -> mode.isSelected("Blood"));

    final BooleanSetting effectCustomColor = new BooleanSetting("Custom Effect Color", "Override the effect preset color")
            .setValue(false).visible(this::supportsEffectColor);
    final ColorSetting effectColor = new ColorSetting("Effect Color", "Color of the selected effect")
            .setColor(0xFFD49CFF).visible(() -> supportsEffectColor() && effectCustomColor.isValue());
    final BooleanSetting effectSound = new BooleanSetting("Effect Sound", "Play the selected effect sound")
            .setValue(true).visible(this::supportsEffectSound);

    final BloodKillEffect blood = new BloodKillEffect();
    final KillEffectRenderer effectRenderer = new KillEffectRenderer();
    final ArrayBlockingQueue<DeathNotification> pendingDeaths = new ArrayBlockingQueue<>(64);
    final Map<Integer, ProcessedKill> processedKills = new HashMap<>();
    final Map<Integer, RecentTarget> recentTargets = new HashMap<>();
    ClientWorld effectWorld;

    final List<ActiveKillEffect> activeEffects = new ArrayList<>();
    long lastSparkTime;

    public KillEffect() {
        super("KillEffect", "Kill Effect", ModuleCategory.RENDER);
        setup(mode, duration, lightningDuration, strikes, thunder, colorMode, customColor, bloodColor, bloodAmount, bloodPower,
                bloodSize, bloodTime, effectCustomColor, effectColor, effectSound);
    }

    private boolean supportsEffectColor() {
        KillEffectStyle style = KillEffectStyle.fromLabel(mode.getSelected());
        return style != null && style != KillEffectStyle.PRISON && style != KillEffectStyle.SHAHED;
    }

    private boolean supportsEffectSound() {
        KillEffectStyle style = KillEffectStyle.fromLabel(mode.getSelected());
        return style == KillEffectStyle.PRISON || style == KillEffectStyle.SHAHED || style == KillEffectStyle.SEVER;
    }

    @Override
    public void deactivate() {
        resetEffects();
        blood.close();
        effectRenderer.close();
        effectWorld = null;
        super.deactivate();
    }

    @Override
    public void activate() {
        resetEffects();
        effectWorld = mc.world;
    }

    private void resetEffects() {
        blood.clear();
        effectRenderer.clear();
        pendingDeaths.clear();
        processedKills.clear();
        recentTargets.clear();
        activeEffects.clear();
        lastSparkTime = 0L;
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.isPre()) return;
        Entity target = event.getTarget();
        if (target instanceof LivingEntity living && acceptsTarget(living)) {
            recentTargets.put(living.getId(), new RecentTarget(living, System.currentTimeMillis()));
        }
    }

    @EventHandler
    public void onEntityRemoval(EntityRemovalEvent event) {
        if (event.entity() instanceof LivingEntity living && living.getEntityWorld() == effectWorld
                && (living.deathTime > 0 || living.getHealth() <= 0.0F)) {
            trySpawnEffect(living, System.currentTimeMillis());
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (event.isReceive() && event.getPacket() instanceof EntityStatusS2CPacket status
                && status.getStatus() == 3 && mc.world != null) {
            DeathNotification notification = new DeathNotification(status, mc.world);
            if (!pendingDeaths.offer(notification)) {
                pendingDeaths.poll();
                pendingDeaths.offer(notification);
            }
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.world == null || mc.player == null) {
            resetEffects();
            effectWorld = null;
            return;
        }
        if (effectWorld != mc.world) {
            resetEffects();
            effectWorld = mc.world;
        }

        long now = System.currentTimeMillis();
        blood.tick(true);
        effectRenderer.tick(now);
        processedKills.entrySet().removeIf(entry -> {
            Entity entity = mc.world.getEntityById(entry.getKey());
            return entity == null ? now - entry.getValue().time > RECENT_ATTACK_MS
                    : !entity.getUuid().equals(entry.getValue().uuid)
                    || entity instanceof LivingEntity living && living.getHealth() > 0.0F
                    && now - entry.getValue().time > 250L;
        });

        Aura aura = Aura.getInstance();
        var auraTarget = (aura != null && aura.isState()) ? aura.getTarget() : null;
        if (auraTarget instanceof LivingEntity living && acceptsTarget(living)) {
            recentTargets.put(living.getId(), new RecentTarget(living, now));
        }

        for (int i = 0; i < 64; i++) {
            DeathNotification notification = pendingDeaths.poll();
            if (notification == null) break;
            if (notification.world != mc.world) continue;
            Entity entity = notification.packet.getEntity(mc.world);
            if (entity instanceof LivingEntity living) trySpawnEffect(living, now);
        }

        recentTargets.values().removeIf(tracked -> {
            LivingEntity target = tracked.entity;
            if (target.getEntityWorld() != mc.world || now - tracked.time > RECENT_ATTACK_MS) return true;
            boolean dead = isConfirmedDead(target);
            if (dead) trySpawnEffect(target, now);
            return dead || target.isRemoved();
        });

        activeEffects.removeIf(effect -> now - effect.startTime > effect.duration);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.gameRenderer == null) return;
        blood.render(event, true);
        long now = System.currentTimeMillis();
        effectRenderer.render(event, now);
        if (activeEffects.isEmpty()) return;
        List<ActiveKillEffect> lightningEffects = null;

        for (ActiveKillEffect effect : activeEffects) {
            float progress = (float) (now - effect.startTime) / effect.duration;
            if (progress >= 1.0F) continue;

            if ("Black Flash".equalsIgnoreCase(effect.effectMode)) {
                float fade = (float) Math.pow(Math.max(0.0F, 1.0F - progress), 1.4F);
                Render3DUtil.drawBlackFlashAt(event.getStack(), effect.pos, progress, fade, effect.seed);
            } else if ("Lightning".equalsIgnoreCase(effect.effectMode)) {
                if (lightningEffects == null) {
                    lightningEffects = new ArrayList<>();
                }
                lightningEffects.add(effect);
            }
        }

        if (lightningEffects != null && !lightningEffects.isEmpty()) {
            renderLightningEffects(event, lightningEffects, now);
        }
    }

    private final List<BoltDraw> bolts = new ArrayList<>();

    private void renderLightningEffects(WorldRenderEvent event, List<ActiveKillEffect> effects, long now) {
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        Quaternionf rot = camera.getRotation();
        Vector3f rightVec = rot.transform(new Vector3f(1.0F, 0.0F, 0.0F));
        Vector3f upVec = rot.transform(new Vector3f(0.0F, 1.0F, 0.0F));
        Matrix4f matrix = event.getStack().peek().getPositionMatrix();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.setShaderTexture(0, BLOOM_TEXTURE);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);

        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        bolts.clear();

        for (ActiveKillEffect effect : effects) {
            float progress = (float) (now - effect.startTime) / effect.duration;
            if (progress >= 1.0F) continue;
            float t = (now - effect.startTime) / 1000.0F;
            float fade = 1.0F - progress;
            int color = effect.color;
            int bright = ColorUtil.overCol(color, 0xFFFFFFFF, 0.45F);
            Vec3d ground = effect.pos;

            for (int s = 0; s < effect.strikes.size(); s++) {
                Strike strike = effect.strikes.get(s);
                float local = t - strike.offset;
                if (local < 0.0F) continue;
                float intensity = local < STRIKE_TIME ? (float) Math.exp(-local * 13.0F) : 0.0F;
                if (intensity > 0.0F && rnd.nextFloat() < 0.2F) intensity *= 0.35F;
                if (s == 0) {
                    float residual = 0.22F * fade * fade;
                    intensity = Math.max(intensity, residual);
                }
                if (intensity <= 0.01F) continue;

                for (BoltLine line : strike.lines) {
                    if (s == 0 && local >= STRIKE_TIME && !line.main) continue;
                    bolts.add(new BoltDraw(line.points, line.width, color, clamp01(intensity)));
                }

                if (local < STRIKE_TIME) {
                    float flash = intensity;
                    Vec3d impact = ground.add(0.0D, 0.7D, 0.0D).subtract(cameraPos);
                    emitBillboard(buffer, matrix, impact, rightVec, upVec, 2.0F + 5.0F * flash,
                            ColorUtil.replAlpha(color, clamp01(flash * 0.55F)));
                    emitBillboard(buffer, matrix, impact, rightVec, upVec, 0.8F + 1.6F * flash,
                            ColorUtil.replAlpha(0xFFFFFFFF, clamp01(flash)));
                    emitBillboard(buffer, matrix, strike.top.subtract(cameraPos), rightVec, upVec, 16.0F,
                            ColorUtil.replAlpha(bright, clamp01(flash * 0.3F)));
                }

            }
        }

        BuiltBuffer bloom = buffer.endNullable();
        if (bloom != null) BufferRenderer.drawWithGlobalProgram(bloom);

        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();

        drawBoltLines(event.getStack().peek(), cameraPos, bolts);
        bolts.clear();
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static void drawBoltLines(MatrixStack.Entry entry, Vec3d cameraPos, List<BoltDraw> bolts) {
        if (bolts.isEmpty()) return;
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.LINES, VertexFormats.POSITION_COLOR_NORMAL_LINE_WIDTH);
        for (BoltDraw bolt : bolts) {
            int glow = ColorUtil.overCol(bolt.color, 0xFFFFFFFF, 0.15F);
            int body = ColorUtil.overCol(bolt.color, 0xFFFFFFFF, 0.35F);
            int core = ColorUtil.overCol(bolt.color, 0xFFFFFFFF, 0.85F);
            for (int i = 0; i < GLOW_WIDTHS.length; i++) {
                emitBoltLine(buffer, entry, cameraPos, bolt.points, glow, GLOW_WIDTHS[i] * bolt.width, GLOW_ALPHAS[i] * bolt.alpha);
            }
            emitBoltLine(buffer, entry, cameraPos, bolt.points, body, 4.0F * bolt.width, 0.75F * bolt.alpha);
            emitBoltLine(buffer, entry, cameraPos, bolt.points, core, 1.6F * bolt.width, bolt.alpha);
        }
        BuiltBuffer built = buffer.endNullable();
        if (built != null) BOLT_LINES.draw(built);
    }

    private static void emitBoltLine(BufferBuilder buffer, MatrixStack.Entry entry, Vec3d cameraPos, List<Vec3d> points,
                                     int color, float lineWidth, float alpha) {
        int col = ColorUtil.replAlpha(color, clamp01(alpha));
        Matrix4f posMat = entry.getPositionMatrix();
        for (int i = 0; i < points.size() - 1; i++) {
            Vec3d p1 = points.get(i).subtract(cameraPos);
            Vec3d p2 = points.get(i + 1).subtract(cameraPos);
            Vec3d dir = p2.subtract(p1);
            double length = dir.length();
            if (length < 1.0E-5D) continue;
            float nx = (float) (dir.x / length), ny = (float) (dir.y / length), nz = (float) (dir.z / length);
            buffer.vertex(posMat, (float) p1.x, (float) p1.y, (float) p1.z).color(col).normal(entry, nx, ny, nz).lineWidth(lineWidth);
            buffer.vertex(posMat, (float) p2.x, (float) p2.y, (float) p2.z).color(col).normal(entry, nx, ny, nz).lineWidth(lineWidth);
        }
    }

    private static void emitBillboard(BufferBuilder buffer, Matrix4f matrix, Vec3d rel, Vector3f rightVec, Vector3f upVec, float size, int color) {
        float half = size * 0.5F;
        float rx = rightVec.x * half;
        float ry = rightVec.y * half;
        float rz = rightVec.z * half;
        float ux = upVec.x * half;
        float uy = upVec.y * half;
        float uz = upVec.z * half;

        float cx = (float) rel.x;
        float cy = (float) rel.y;
        float cz = (float) rel.z;

        buffer.vertex(matrix, cx - rx - ux, cy - ry - uy, cz - rz - uz).texture(0.0F, 1.0F).color(color);
        buffer.vertex(matrix, cx + rx - ux, cy + ry - uy, cz + rz - uz).texture(1.0F, 1.0F).color(color);
        buffer.vertex(matrix, cx + rx + ux, cy + ry + uy, cz + rz + uz).texture(1.0F, 0.0F).color(color);
        buffer.vertex(matrix, cx - rx + ux, cy - ry + uy, cz - rz + uz).texture(0.0F, 0.0F).color(color);
    }

    private static Strike generateStrike(Vec3d ground, float offset, ThreadLocalRandom rnd) {
        Vec3d top = ground.add((rnd.nextDouble() - 0.5D) * 6.0D, 26.0D + rnd.nextDouble() * 6.0D, (rnd.nextDouble() - 0.5D) * 6.0D);
        Strike strike = new Strike(offset, top);
        List<Vec3d> main = jaggedPath(top, ground, 36, 1.5D, rnd);
        strike.lines.add(new BoltLine(main, 1.0F, true));
        int branches = 4 + rnd.nextInt(4);
        for (int i = 0; i < branches; i++) {
            int index = 3 + rnd.nextInt(main.size() - 8);
            Vec3d from = main.get(index);
            addBranch(strike, from, main.get(index + 1).subtract(from).normalize(), 0.55F, 0, rnd);
        }
        return strike;
    }

    private static void addBranch(Strike strike, Vec3d start, Vec3d direction, float width, int level, ThreadLocalRandom rnd) {
        Vec3d side = new Vec3d(rnd.nextDouble() - 0.5D, 0.0D, rnd.nextDouble() - 0.5D).normalize();
        double length = level == 0 ? 3.5D + rnd.nextDouble() * 4.5D : 1.6D + rnd.nextDouble() * 2.2D;
        Vec3d end = start.add(direction.multiply(length * 0.6D)).add(side.multiply(length * 0.8D)).add(0.0D, -length * 0.35D, 0.0D);
        List<Vec3d> path = jaggedPath(start, end, level == 0 ? 12 : 7, length * 0.16D, rnd);
        strike.lines.add(new BoltLine(path, width, false));
        if (level >= 2) return;
        int children = rnd.nextInt(3);
        for (int i = 0; i < children; i++) {
            int index = 1 + rnd.nextInt(path.size() - 2);
            Vec3d from = path.get(index);
            addBranch(strike, from, path.get(index + 1).subtract(from).normalize(), width * 0.6F, level + 1, rnd);
        }
    }

    private static List<Vec3d> jaggedPath(Vec3d from, Vec3d to, int count, double spread, ThreadLocalRandom rnd) {
        List<Vec3d> points = new ArrayList<>(count + 1);
        points.add(from);
        for (int i = 1; i < count; i++) {
            double frac = i / (double) count;
            double taper = Math.sin(frac * Math.PI) * spread + spread * 0.25D * (1.0D - frac);
            points.add(from.lerp(to, frac).add((rnd.nextDouble() - 0.5D) * 2.0D * taper,
                    (rnd.nextDouble() - 0.5D) * 0.6D * taper, (rnd.nextDouble() - 0.5D) * 2.0D * taper));
        }
        points.add(to);
        return points;
    }

    private boolean isConfirmedDead(LivingEntity entity) {
        if (entity.getRemovalReason() == Entity.RemovalReason.KILLED) {
            return true;
        }
        if (!entity.isRemoved()) {
            return entity.getHealth() <= 0.0F && entity.deathTime > 0;
        }
        return false;
    }

    private boolean acceptsTarget(LivingEntity entity) {
        return entity != mc.player && !entity.isSpectator() && !(entity instanceof ArmorStandEntity);
    }

    private void trySpawnEffect(LivingEntity entity, long now) {
        if (mc.player == null || !acceptsTarget(entity) || entity.squaredDistanceTo(mc.player) > 4096.0) return;
        RecentTarget tracked = recentTargets.get(entity.getId());
        if (tracked == null || tracked.entity != entity || now - tracked.time > RECENT_ATTACK_MS) return;
        ProcessedKill previous = processedKills.get(entity.getId());
        if (previous != null && previous.uuid.equals(entity.getUuid())) return;
        processedKills.put(entity.getId(), new ProcessedKill(entity.getUuid(), now));
        KillEffectStyle effectStyle = KillEffectStyle.fromLabel(mode.getSelected());
        if (effectStyle != null) {
            effectRenderer.spawn(effectStyle, entity, now, effectCustomColor.isValue() ? effectColor.getColor() : null, effectSound.isValue());
        } else if (mode.isSelected("Blood")) {
            float width = MathHelper.clamp(entity.getWidth(), 0.3F, 1.6F);
            float height = MathHelper.clamp(entity.getHeight(), 0.3F, 2.6F);
            Vec3d center = entity.getEntityPos().add(0, height * 0.60, 0);
            Vec3d away = entity.getEntityPos().subtract(mc.player.getEntityPos()).multiply(1, 0, 1).normalize();
            Vec3d impulse = away.multiply(0.065 * bloodPower.getValue()).add(entity.getVelocity().multiply(0.25));
            blood.burst(center, width, height, bloodAmount.getInt(), bloodPower.getValue(), bloodSize.getValue(),
                    bloodColor.getColor(), bloodTime.getValue(), impulse);
        } else {
            spawnEffect(entity.getEntityPos());
        }
    }

    private void spawnEffect(Vec3d pos) {
        long now = System.currentTimeMillis();
        long seed = ThreadLocalRandom.current().nextLong();
        String selectedMode = mode.getSelected();
        boolean lightning = "Lightning".equalsIgnoreCase(selectedMode);
        float seconds = lightning ? lightningDuration.getValue() : duration.getValue();
        long durationMs = Math.max(100L, (long) (seconds * 1000.0F));
        int effColor = colorMode.isSelected("Custom") ? customColor.getColor() : ColorUtil.getClientColor();

        ActiveKillEffect effect = new ActiveKillEffect(pos, now, durationMs, seed, selectedMode, effColor);

        if (lightning) {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            float offset = 0.0F;
            for (int i = 0; i < strikes.getInt(); i++) {
                effect.strikes.add(generateStrike(pos, offset, rnd));
                offset += 0.09F + rnd.nextFloat() * 0.12F;
            }
            if (thunder.isValue() && mc.world != null) {
                mc.world.playSoundClient(pos.x, pos.y, pos.z, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER,
                        0.7F, 0.85F + rnd.nextFloat() * 0.3F, false);
                mc.world.playSoundClient(pos.x, pos.y, pos.z, SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.WEATHER,
                        0.9F, 0.8F + rnd.nextFloat() * 0.3F, false);
            }
        }

        activeEffects.add(effect);
        if (activeEffects.size() > 32) activeEffects.removeFirst();
    }

    private record DeathNotification(EntityStatusS2CPacket packet, ClientWorld world) {
    }

    private record ProcessedKill(UUID uuid, long time) {
    }

    private record RecentTarget(LivingEntity entity, long time) {
    }

    private record BoltLine(List<Vec3d> points, float width, boolean main) {
    }

    private record BoltDraw(List<Vec3d> points, float width, int color, float alpha) {
    }

    private static class Strike {
        final float offset;
        final Vec3d top;
        final List<BoltLine> lines = new ArrayList<>();

        Strike(float offset, Vec3d top) {
            this.offset = offset;
            this.top = top;
        }
    }

    private static class ActiveKillEffect {
        final Vec3d pos;
        final long startTime;
        final long duration;
        final long seed;
        final String effectMode;
        final int color;
        final List<Strike> strikes = new ArrayList<>();

        ActiveKillEffect(Vec3d pos, long startTime, long duration, long seed, String effectMode, int color) {
            this.pos = pos;
            this.startTime = startTime;
            this.duration = duration;
            this.seed = seed;
            this.effectMode = effectMode;
            this.color = color;
        }
    }
}
