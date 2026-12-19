package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.Blocks;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.projectile.*;
import net.minecraft.entity.projectile.thrown.*;
import net.minecraft.item.*;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.implement.features.draggables.HudKit;
import ru.recoin.implement.features.draggables.HudStyle;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.item.PotionTrackerUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.math.ProjectionUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render2DUtil;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.compat.render.BufferRenderer;
import ru.recoin.compat.render.GlStateManager;
import ru.recoin.compat.render.ShaderProgramKeys;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RaytracingUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.awt.*;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Arrays;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Objects;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class ProjectilePrediction extends Module {
    public static final double SPLASH_RADIUS = 4.0D;
    private static final int SPLASH_SEGMENTS = 96;
    private static final Vec3d[] SPLASH_OFFSETS = new Vec3d[SPLASH_SEGMENTS + 1];
    static {
        for (int i = 0; i <= SPLASH_SEGMENTS; i++) {
            double angle = Math.toRadians((360.0D / SPLASH_SEGMENTS) * i);
            SPLASH_OFFSETS[i] = new Vec3d(Math.cos(angle) * SPLASH_RADIUS, 0.0D, Math.sin(angle) * SPLASH_RADIUS);
        }
    }

    public static ProjectilePrediction getInstance() {
        return Instance.get(ProjectilePrediction.class);
    }

    private final List<Point> points = new ArrayList<>();
    private final Map<UUID, Vec3d> tagPositions = new HashMap<>();
    private final ObjectOpenHashSet<UUID> activeTags = new ObjectOpenHashSet<>();
    private final List<Vec3d> worldPath = new ArrayList<>(128);
    private final List<Vec3d> handPath = new ArrayList<>(128);
    private Vec3d[] glowPoints = new Vec3d[0], glowSides = new Vec3d[0], hazeSides = new Vec3d[0];
    private int[] hazeColors = new int[0], glowColors = new int[0];
    private Object tagWorld;
    private double tagSmoothing = 1.0D;
    private final ProjectileEntityIndex collisionIndex = new ProjectileEntityIndex();
    private final String[] durationLabels = new String[300];
    private Locale durationLocale;
    private final List<SplashRing> splashRings = new ArrayList<>();
    private final List<List<Vec3d>> smoothedHandPaths = new ArrayList<>();
    private Item predictedHandItem;
    private int handPathIndex;
    private long lastHandFrameNanos;
    private double handSmoothing;
    private boolean currentHandCrossbow;
    private boolean lastPredictionWasCrossbow;

    private static final float GLOW_HAZE_WIDTH = 0.16F;
    private static final float GLOW_WIDTH = 0.065F;
    private static final float MARKER_GLOW_SCALE = 0.6F;
    private static final double GLOW_FADE_START = 1.5D;
    private static final double GLOW_FADE_END = 3.5D;
    private static final int MARKER_SEGMENTS = 90;
    private static final double[] MARKER_COS = new double[MARKER_SEGMENTS + 2];
    private static final double[] MARKER_SIN = new double[MARKER_SEGMENTS + 2];

    static {
        for (int i = 0; i <= MARKER_SEGMENTS + 1; i++) {
            double angle = i * Math.PI * 2.0D / MARKER_SEGMENTS;
            MARKER_COS[i] = Math.cos(angle);
            MARKER_SIN[i] = Math.sin(angle);
        }
    }

    private final BooleanSetting glow = new BooleanSetting("Свечение", "Светящаяся траектория и маркер").setValue(false);
    private final BooleanSetting splashRadius = new BooleanSetting("Радиус зелий",
            "Показывает круг зоны действия донки в месте её приземления").setValue(true);
    private static final class PathBuffer {
        final List<Vec3d> vertices = new ArrayList<>();
        final IntArrayList colors = new IntArrayList();
    }

    private final List<PathBuffer> pathBuffers = new ArrayList<>();
    private int usedPaths;
    private final BlockPos.Mutable fluidPos = new BlockPos.Mutable();
    private boolean fluidKnown, cachedWater;
    private final List<GlowLine> glowLines = new ArrayList<>();

    public ProjectilePrediction() {
        super("ProjectilePrediction", "Projectile Prediction", ModuleCategory.RENDER);
        setup(glow, splashRadius);
    }

    private boolean isLight() {
        return glow.isValue();
    }

    @EventHandler
    public void onDraw(DrawEvent e) {
        if (points.isEmpty()) return;
        drawPointTags(e.getDrawContext());
    }

    private void drawPointTags(DrawContext context) {
        Locale locale = Locale.getDefault(Locale.Category.FORMAT);
        if (!locale.equals(durationLocale)) {
            java.util.Arrays.fill(durationLabels, null);
            durationLocale = locale;
        }
        MatrixStack matrix = MatrixStackCompat.from(context.getMatrices());
        FontRenderer font = HudKit.font(12);
        final float height = 15, padding = 6, icon = 8, gap = 3, space = 4;
        for (Point point : points) {
            Vec3d screen = ProjectionUtil.worldSpaceToScreenSpace(point.pos);
            if (screen.z <= 0 || screen.z >= 1 || !ProjectionUtil.canSee(point.pos)) continue;
            int ticks = point.ticks;
            // Remote players' item cooldowns are not synchronized to this client.
            if (mc.player != null && point.owner == mc.player) {
                var manager = mc.player.getItemCooldownManager();
                var entry = manager.entries.get(manager.getGroup(point.stack));
                if (entry != null && entry.endTick() > manager.tick) ticks = entry.endTick() - manager.tick;
            }
            String time = ticks < durationLabels.length ? durationLabels[ticks] : null;
            if (time == null) {
                time = String.format(locale, "%.1f с", ticks / 20.0);
                if (ticks < durationLabels.length) durationLabels[ticks] = time;
            }
            String owner = point.owner == null ? "" : point.owner.getName().getString();
            float timeWidth = HudKit.width(font, time);
            float width = 2 * padding + icon + gap + timeWidth
                    + (owner.isBlank() ? 0 : space + HudKit.width(font, owner));
            float left = (float) screen.x - width * 0.5F;
            float top = (float) screen.y - height - 4;
            HudKit.panel(matrix, left, top, width, height, HudKit.RADIUS, 0, 0.5F);
            HudKit.rect(matrix, left, top, width, height, Hud.getInstance().resolveHudRadius(HudKit.RADIUS, width, height), 0x55000000);
            // defaultDrawStack adds a one-unit inset.
            Render2DUtil.defaultDrawStack(context, point.stack, left + padding - 1,
                    top + (height - icon) * 0.5F - 1, false, false, icon / 16);
            float cursor = left + padding + icon + gap;
            HudStyle.text(matrix, font, time, cursor, top, height, HudKit.accent());
            if (!owner.isBlank()) HudStyle.text(matrix, font, owner, cursor + timeWidth + space, top, height, HudKit.TEXT);
        }
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        if (tagWorld != mc.world) {
            tagWorld = mc.world;
            points.clear();
            tagPositions.clear();
            lastHandFrameNanos = 0L;
        }
        if (mc.player == null || mc.world == null) return;
        fluidKnown = false;
        points.clear();
        splashRings.clear();
        handPathIndex = 0;
        long frameNanos = System.nanoTime();
        tagSmoothing = lastHandFrameNanos == 0L ? 1.0D
                : 1.0D - Math.exp(-Math.min(frameNanos - lastHandFrameNanos, 250_000_000L) / 75_000_000.0D);
        handSmoothing = lastHandFrameNanos == 0L ? 1.0D
                : 1.0D - Math.exp(-Math.min(frameNanos - lastHandFrameNanos, 250_000_000L) / 20_000_000.0D);
        lastHandFrameNanos = frameNanos;
        RotationController rotations = RotationController.INSTANCE;
        Angle angle = rotations.getRotation();
        if (rotations.hasActiveRotation()) {
            Angle previous = rotations.getPreviousRotation();
            float delta = e.getPartialTicks();
            angle = new Angle(MathHelper.lerpAngleDegrees(delta, previous.getYaw(), angle.getYaw()),
                    MathHelper.lerp(delta, previous.getPitch(), angle.getPitch()));
        } else {
            float delta = e.getPartialTicks();
            angle = new Angle(MathHelper.lerpAngleDegrees(delta, mc.player.lastYaw, mc.player.getYaw()),
                    MathHelper.lerp(delta, mc.player.lastPitch, mc.player.getPitch()));
        }
        drawPredictionInHand(
                e.getStack(),
                ru.recoin.common.util.entity.EntityCompat.getHandItems(mc.player),
                angle
        );
        for (Entity entity : RenderEntityIndex.of(mc.world).trajectories) {
            if (visible(entity)) continue;
            Vec3d motion = entity.getVelocity();
            Vec3d pos = MathUtil.interpolate(entity);
            Vec3d prevPos;
            List<Vec3d> path = worldPath;
            path.clear();
            path.add(pos);
            Entity owner = entity instanceof ProjectileEntity projectile ? projectile.getOwner() : null;
            float tickProgress = tickCounter.getTickProgress(false);
            for (int i = 0; i < 300; i++) {
                prevPos = pos;
                pos = pos.add(motion);
                HitResult result = blockHit(prevPos, pos, entity);
                if (entity instanceof ProjectileEntity) {
                    result = closestHit(prevPos, collisionIndex.raycast(mc.world, tickProgress, prevPos, pos, owner), result);
                }

                if (result != null && result.getType() != HitResult.Type.MISS) {
                    pos = result.getPos();
                }
                path.add(pos);

                if (result != null && result.getType() != HitResult.Type.MISS || pos.y < -128 || i == 299) {
                    drawTrajectory(path);
                    if ((result == null || result.getType() == HitResult.Type.MISS) && pos.y >= -128) break;
                    if (entity instanceof PotionEntity && result != null && result.getType() != HitResult.Type.MISS) {
                        splashRings.add(new SplashRing(pos, false));
                    }
                    BreakingBad(entity, pos, i);
                    break;
                }
                motion = renderMotion(entity, prevPos, motion);
            }
        }
        worldPath.clear();
        if (!tagPositions.isEmpty()) {
            for (Point point : points) activeTags.add(point.id());
            tagPositions.keySet().retainAll(activeTags);
            activeTags.clear();
        }
        splashRings.forEach(this::renderSplashRadius);
        renderGlow(e.getStack());
    }

    public void drawPredictionInHand(MatrixStack matrix, Iterable<ItemStack> stacks, Angle angle) {
        fluidKnown = false;
        int firstRing = splashRings.size();
        predictInHand(matrix, stacks, angle);
        for (int i = firstRing; i < splashRings.size(); i++) renderSplashRadius(splashRings.get(i));
        splashRings.subList(firstRing, splashRings.size()).clear();
        renderGlow(matrix);
    }

    private void predictInHand(MatrixStack matrix, Iterable<ItemStack> stacks, Angle angle) {
        Item activeItem = mc.player.getActiveItem().getItem();
        for (ItemStack stack : stacks) {
            boolean predicts = switch (stack.getItem()) {
                case TridentItem item -> item.equals(activeItem) && mc.player.getItemUseTime() >= 10;
                case BowItem item -> item.equals(activeItem) && mc.player.isUsingItem();
                case CrossbowItem item -> CrossbowItem.isCharged(stack);
                case ExperienceBottleItem ignored -> true;
                case SplashPotionItem ignored -> true;
                case SnowballItem ignored -> true;
                case EggItem ignored -> true;
                case EnderPearlItem ignored -> true;
                default -> PotionTrackerUtil.isSplashLikePotion(stack);
            };
            if (!predicts) continue;
            if (predictedHandItem != stack.getItem()) {
                predictedHandItem = stack.getItem();
                smoothedHandPaths.clear();
            }
            boolean crossbowPrediction = stack.getItem() instanceof CrossbowItem;
            currentHandCrossbow = crossbowPrediction;
            List<HitResult> results = switch (stack.getItem()) {
                case ExperienceBottleItem item -> singleResult(renderAndCheckTrajectory(
                        throwVector(angle, -20.0F), new ExperienceBottleEntity(mc.world, mc.player, stack), 0.7));
                case SplashPotionItem item -> singleResult(renderAndCheckTrajectory(
                        throwVector(angle, -20.0F), new SplashPotionEntity(mc.world, mc.player, stack), 0.5));
                case TridentItem item when item.equals(activeItem) && mc.player.getItemUseTime() >= 10 -> renderAndCheckTrajectory(new TridentEntity(mc.world, mc.player, stack), 2.5, angle);
                case SnowballItem item -> renderAndCheckTrajectory(new SnowballEntity(mc.world, mc.player, stack), 1.5, angle);
                case EggItem item -> renderAndCheckTrajectory(new EggEntity(mc.world, mc.player, stack), 1.5, angle);
                case EnderPearlItem item -> renderAndCheckTrajectory(new EnderPearlEntity(mc.world, mc.player, stack), 1.5, angle);
                case BowItem item when item.equals(activeItem) && mc.player.isUsingItem() -> renderAndCheckTrajectory(new ArrowEntity(mc.world, mc.player, stack, stack), 3 * bowPull(mc.player.getItemUseTime() + tickCounter.getTickProgress(false)), angle);
                case CrossbowItem item when CrossbowItem.isCharged(stack) -> {
                    ChargedProjectilesComponent component = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
                    List<HitResult> list = new ArrayList<>(3);
                    if (component != null && !component.isEmpty()) {
                        List<ItemStack> projectiles = component.getProjectiles();
                        ItemStack first = projectiles.get(0);
                        float velocity = first.isOf(Items.FIREWORK_ROCKET) ? 1.6F : 3.15F;
                        list.add(renderAndCheckTrajectory(angle.toVector(),
                                crossbowEntity(stack, first), velocity, false));

                        if (projectiles.size() > 1) {
                            list.add(renderAndCheckTrajectory(crossbowSpreadVector(angle, -10.0F),
                                    crossbowEntity(stack, projectiles.get(1)), velocity, false));

                            ItemStack third = projectiles.size() > 2 ? projectiles.get(2) : first;
                            list.add(renderAndCheckTrajectory(crossbowSpreadVector(angle, 10.0F),
                                    crossbowEntity(stack, third), velocity, false));
                        }
                    }
                    list.removeIf(Objects::isNull);
                    yield list;
                }
                default -> PotionTrackerUtil.isSplashLikePotion(stack)
                        ? singleResult(renderAndCheckTrajectory(
                                throwVector(angle, -20.0F), new SplashPotionEntity(mc.world, mc.player, stack), 0.5))
                        : null;
            };
            if (results != null) {
                if (!results.isEmpty()) {
                    renderProjectileResults(matrix, results, crossbowPrediction);
                    if (PotionTrackerUtil.isSplashLikePotion(stack)) {
                        for (int i = 0; i < results.size(); i++) {
                            if (results.get(i).getType() == HitResult.Type.MISS) continue;
                            Vec3d landing = i < smoothedHandPaths.size() && !smoothedHandPaths.get(i).isEmpty()
                                    ? smoothedHandPaths.get(i).getLast() : results.get(i).getPos();
                            splashRings.add(new SplashRing(landing, true));
                        }
                    }
                    return;
                }
            }
        }
        smoothedHandPaths.clear();
        predictedHandItem = null;
    }

    private static List<HitResult> singleResult(HitResult result) {
        return result == null ? List.of() : List.of(result);
    }

    private List<HitResult> renderAndCheckTrajectory(ProjectileEntity entity, double velocity, Angle angle) {
        return singleResult(renderAndCheckTrajectory(angle.toVector(), entity, velocity));
    }

    private HitResult renderAndCheckTrajectory(Vec3d lookVec, ProjectileEntity entity, double velocity) {
        return renderAndCheckTrajectory(lookVec, entity, velocity, true);
    }

    private HitResult renderAndCheckTrajectory(Vec3d lookVec, ProjectileEntity entity, double velocity,
                                               boolean inheritPlayerMotion) {
        float sqrt = MathHelper.sqrt(lookVec.toVector3f().lengthSquared());
        Vec3d carryMotion = inheritPlayerMotion ? playerCarryMotion() : Vec3d.ZERO;
        Vec3d pos = playerSpawnPos(entity);
        Vec3d motion = lookVec.multiply(velocity / sqrt).add(carryMotion);
        Vec3d prevPos;
        Entity owner = entity.getOwner();
        float tickProgress = tickCounter.getTickProgress(false);
        List<Vec3d> path = handPath;
        path.clear();
        path.add(pos);

        for (int i = 0; i < 300; i++) {
            prevPos = pos;
            pos = pos.add(motion);
            HitResult entityResult = collisionIndex.raycast(mc.world, tickProgress, prevPos, pos, owner);
            HitResult blockResult = blockHit(prevPos, pos, entity);
            HitResult result = closestHit(prevPos, entityResult, blockResult);
            path.add((result == null || result.getType() == HitResult.Type.MISS) ? pos : result.getPos());

            if (result != null && result.getType() != HitResult.Type.MISS) {
                renderSmoothedHandPath(path);
                return result;
            }

            if (pos.y < -128) break;
            motion = renderMotion(entity, prevPos, motion);
        }

        Vec3d landingPos = pos;
        renderSmoothedHandPath(path);
        return new HitResult(landingPos) {
            @Override
            public Type getType() {
                return Type.BLOCK;
            }
        };
    }

    private void renderSmoothedHandPath(List<Vec3d> path) {
        int index = handPathIndex++;
        if (index == smoothedHandPaths.size()) smoothedHandPaths.add(new ArrayList<>(path.size()));
        List<Vec3d> smoothed = smoothedHandPaths.get(index);
        int previousSize = smoothed.size();
        // Keep the old endpoint for extrapolated samples when the new path grows.
        Vec3d endpoint = previousSize == 0 ? null : smoothed.getLast();
        for (int i = 0; i < path.size(); i++) {
            Vec3d point = path.get(i);
            if (!currentHandCrossbow && endpoint != null) {
                Vec3d previous = i < previousSize ? smoothed.get(i) : endpoint;
                point = previous.lerp(point, handSmoothing);
            }
            if (i < previousSize) smoothed.set(i, point);
            else smoothed.add(point);
        }
        while (smoothed.size() > path.size()) smoothed.removeLast();
        drawTrajectory(smoothed);
    }

    private void drawTrajectory(List<Vec3d> path) {
        if (path.size() < 2) return;
        if (isLight()) {
            Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
            // Glow lines retain both arrays until the deferred glow pass finishes.
            if (usedPaths == pathBuffers.size()) pathBuffers.add(new PathBuffer());
            PathBuffer buffer = pathBuffers.get(usedPaths++);
            List<Vec3d> points = buffer.vertices;
            IntArrayList colors = buffer.colors;
            colors.clear();
            double previousDistance = 0.0;
            for (int i = 0; i < path.size(); i++) {
                Vec3d point = path.get(i);
                double distance = point.distanceTo(camera);
                if (i > 0) {
                    Vec3d previous = path.get(i - 1);
                    boolean near = Math.min(previousDistance, distance) < GLOW_FADE_END + 1.0D;
                    int steps = near ? MathHelper.clamp((int) Math.ceil(previous.distanceTo(point) / 0.25D), 1, 32) : 1;
                    for (int step = 1; step < steps; step++) {
                        Vec3d inner = previous.lerp(point, step / (double) steps);
                        points.add(inner);
                        colors.add(glowTrajectoryColor(i - 1, inner.distanceTo(camera)));
                    }
                }
                points.add(point);
                colors.add(glowTrajectoryColor(i, distance));
                previousDistance = distance;
            }
            glowLines.add(new GlowLine(points, colors.elements(), false, 1.0F, null));
            return;
        }
        for (int i = 1; i < path.size(); i++) {
            Render3DUtil.drawLine(path.get(i - 1), path.get(i), trajectoryColor(i - 1), 2.0F, false);
        }
    }

    private static int glowTrajectoryColor(int index, double distance) {
        float t = MathHelper.clamp((float) ((distance - GLOW_FADE_START) / (GLOW_FADE_END - GLOW_FADE_START)), 0.0F, 1.0F);
        return ColorUtil.replAlpha(ColorUtil.fade(index), t * t * (3.0F - 2.0F * t));
    }

    private static int trajectoryColor(int index) {
        return ColorUtil.multAlpha(ColorUtil.fade(index), MathHelper.clamp(index / 25.0F, 0, 1));
    }

    private void renderGlow(MatrixStack matrix) {
        if (glowLines.isEmpty()) return;
        Vec3d camera = mc.gameRenderer.getCamera().getCameraPos();
        Matrix4f position = matrix.peek().getPositionMatrix();
        LegacyRenderSystem.enableBlend();
        LegacyRenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        LegacyRenderSystem.disableDepthTest();
        LegacyRenderSystem.depthMask(false);
        LegacyRenderSystem.disableCull();
        LegacyRenderSystem.setShaderTexture(0, BlockOverlay.NEON_GLOW);
        LegacyRenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        for (GlowLine line : glowLines) {
            int size = line.points().size();
            if (size > glowPoints.length) {
                int capacity = Math.max(size, Math.max(128, glowPoints.length * 2));
                glowPoints = new Vec3d[capacity];
                glowSides = new Vec3d[capacity];
                hazeSides = new Vec3d[capacity];
                hazeColors = new int[capacity];
                glowColors = new int[capacity];
            }
            for (int i = 0; i < size; i++) {
                glowPoints[i] = line.points().get(i).subtract(camera);
                int color = line.colors()[i];
                hazeColors[i] = ColorUtil.multAlpha(color, 0.38F);
                glowColors[i] = ColorUtil.multAlpha(color, 1.0F);
            }
            float hazeWidth = GLOW_HAZE_WIDTH * line.widthScale(), glowWidth = GLOW_WIDTH * line.widthScale();
            prepareStrips(size, hazeWidth, glowWidth, line.closed(), line.planeNormal());
            glowStrip(buffer, position, glowPoints, hazeSides, size, hazeColors, hazeWidth, line.closed());
            glowStrip(buffer, position, glowPoints, glowSides, size, glowColors, glowWidth, line.closed());
            Arrays.fill(glowPoints, 0, size, null);
            Arrays.fill(glowSides, 0, size, null);
            Arrays.fill(hazeSides, 0, size, null);
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
        glowLines.clear();
        for (int i = 0; i < usedPaths; i++) pathBuffers.get(i).vertices.clear();
        usedPaths = 0;
    }

    private void prepareStrips(int size, float hazeWidth, float glowWidth, boolean closed, Vec3d planeNormal) {
        for (int i = 0; i < size; i++) {
            Vec3d next = glowPoints[closed ? (i + 1) % size : Math.min(i + 1, size - 1)];
            Vec3d prev = glowPoints[closed ? (i - 1 + size) % size : Math.max(i - 1, 0)];
            Vec3d tangent = next.subtract(prev);
            if (planeNormal != null) {
                Vec3d flat = tangent.crossProduct(planeNormal);
                if (flat.lengthSquared() >= 1.0E-12D) {
                    Vec3d unit = flat.normalize();
                    hazeSides[i] = unit.multiply(hazeWidth);
                    glowSides[i] = unit.multiply(glowWidth);
                    continue;
                }
            } else {
                Vec3d view = glowPoints[i].multiply(-1.0D);
                Vec3d side = tangent.crossProduct(view);
                double sideLength = side.length();
                double tangentView = tangent.length() * view.length();
                float edgeOn = tangentView < 1.0E-9D ? 0.0F : (float) MathHelper.clamp((sideLength / tangentView - 0.015D) / 0.045D, 0.0D, 1.0D);
                float alpha = edgeOn * edgeOn * (3.0F - 2.0F * edgeOn);
                hazeColors[i] = ColorUtil.multAlpha(hazeColors[i], alpha);
                glowColors[i] = ColorUtil.multAlpha(glowColors[i], alpha);
                if (sideLength >= 1.0E-9D) {
                    // Preserve both rounding and the sign test for each width.
                    hazeSides[i] = orient(side.multiply(hazeWidth / sideLength), hazeSides, i);
                    glowSides[i] = orient(side.multiply(glowWidth / sideLength), glowSides, i);
                    continue;
                }
            }
            hazeSides[i] = i > 0 ? hazeSides[i - 1] : new Vec3d(0, hazeWidth, 0);
            glowSides[i] = i > 0 ? glowSides[i - 1] : new Vec3d(0, glowWidth, 0);
        }
    }

    private static Vec3d orient(Vec3d side, Vec3d[] sides, int i) {
        return i > 0 && side.dotProduct(sides[i - 1]) < 0.0D ? side.multiply(-1.0D) : side;
    }

    private static void glowStrip(BufferBuilder buffer, Matrix4f matrix, Vec3d[] points, Vec3d[] sides,
                                  int size, int[] colors, float halfWidth, boolean closed) {
        if (size < 2) return;
        int segments = closed ? size : size - 1;
        for (int i = 0; i < segments; i++) {
            int j = (i + 1) % size;
            quad(buffer, matrix, points[i], sides[i], 0.5F, colors[i], points[j], sides[j], 0.5F, colors[j]);
        }
        if (closed) return;
        Vec3d startAxis = points[1].subtract(points[0]);
        Vec3d endAxis = points[size - 1].subtract(points[size - 2]);
        if (startAxis.lengthSquared() > 1.0E-12D) {
            Vec3d cap = points[0].subtract(startAxis.normalize().multiply(halfWidth));
            quad(buffer, matrix, cap, sides[0], 0.0F, colors[0], points[0], sides[0], 0.5F, colors[0]);
        }
        if (endAxis.lengthSquared() > 1.0E-12D) {
            Vec3d cap = points[size - 1].add(endAxis.normalize().multiply(halfWidth));
            quad(buffer, matrix, points[size - 1], sides[size - 1], 0.5F, colors[size - 1], cap, sides[size - 1], 1.0F, colors[size - 1]);
        }
    }

    private static void quad(BufferBuilder buffer, Matrix4f matrix, Vec3d a, Vec3d sideA, float uA, int colorA,
                             Vec3d b, Vec3d sideB, float uB, int colorB) {
        buffer.vertex(matrix, (float) (a.x - sideA.x), (float) (a.y - sideA.y), (float) (a.z - sideA.z)).texture(uA, 0.0F).color(colorA);
        buffer.vertex(matrix, (float) (a.x + sideA.x), (float) (a.y + sideA.y), (float) (a.z + sideA.z)).texture(uA, 1.0F).color(colorA);
        buffer.vertex(matrix, (float) (b.x + sideB.x), (float) (b.y + sideB.y), (float) (b.z + sideB.z)).texture(uB, 1.0F).color(colorB);
        buffer.vertex(matrix, (float) (b.x - sideB.x), (float) (b.y - sideB.y), (float) (b.z - sideB.z)).texture(uB, 0.0F).color(colorB);
    }

    public void renderProjectileResults(MatrixStack matrix, List<HitResult> results, boolean crossbowPrediction) {
        lastPredictionWasCrossbow = crossbowPrediction;
        for (int index = 0; index < results.size(); index++) {
            HitResult result = results.get(index);
            int pathSize = index < smoothedHandPaths.size() ? smoothedHandPaths.get(index).size() : 1;
            int color = ColorUtil.fade(Math.max(0, pathSize - 1));
            double width = 0.3;
            Direction markerDirection = getDirection(result);
            Vec3d endpoint = index < smoothedHandPaths.size() && !smoothedHandPaths.get(index).isEmpty()
                    ? smoothedHandPaths.get(index).getLast() : result.getPos();
            Vec3d markerPos = endpoint
                    .add(Vec3d.of(markerDirection.getVector()).multiply(0.012D));

            if (isLight()) {
                Vec3d markerNormal = Vec3d.of(markerDirection.getVector());
                int segments = MARKER_SEGMENTS;
                List<Vec3d> ring = new ArrayList<>(segments);
                for (int i = 0; i < segments; i++) {
                    ring.add(markerPos.add(orientMarkerPoint(new Vec3d(MARKER_COS[i] * width, 0.0D, MARKER_SIN[i] * width), markerDirection)));
                }
                glowLines.add(new GlowLine(ring, filled(segments, color), true, MARKER_GLOW_SCALE, markerNormal));
                glowLines.add(new GlowLine(List.of(markerPos.add(orientMarkerPoint(new Vec3d(0, 0, -width), markerDirection)),
                        markerPos.add(orientMarkerPoint(new Vec3d(0, 0, width), markerDirection))), filled(2, color), false, MARKER_GLOW_SCALE, markerNormal));
                glowLines.add(new GlowLine(List.of(markerPos.add(orientMarkerPoint(new Vec3d(-width, 0, 0), markerDirection)),
                        markerPos.add(orientMarkerPoint(new Vec3d(width, 0, 0), markerDirection))), filled(2, color), false, MARKER_GLOW_SCALE, markerNormal));
                continue;
            }

            matrix.push();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Vec3d renderPos = markerPos.subtract(cameraPos);
            matrix.translate(renderPos);
            MatrixStack.Entry entry = matrix.peek().copy();
            for (int i = 0; i <= MARKER_SEGMENTS; i++) {
                Render3DUtil.drawLine(entry, orientMarkerPoint(new Vec3d(MARKER_COS[i] * width, 0.0D, MARKER_SIN[i] * width), markerDirection),
                        orientMarkerPoint(new Vec3d(MARKER_COS[i + 1] * width, 0.0D, MARKER_SIN[i + 1] * width), markerDirection), color, color, 2, false);
            }
            Render3DUtil.drawLine(entry, orientMarkerPoint(new Vec3d(0, 0, -width), markerDirection),
                    orientMarkerPoint(new Vec3d(0, 0, width), markerDirection), color, color, 2, false);
            Render3DUtil.drawLine(entry, orientMarkerPoint(new Vec3d(-width, 0, 0), markerDirection),
                    orientMarkerPoint(new Vec3d(width, 0, 0), markerDirection), color, color, 2, false);
            matrix.pop();
        }
    }

    private static int[] filled(int size, int color) {
        int[] colors = new int[size];
        java.util.Arrays.fill(colors, color);
        return colors;
    }

    public List<Entity> getProjectiles() {
        return PlayerIntersectionUtil.streamEntities().filter(e -> (e instanceof PersistentProjectileEntity || e instanceof ThrownItemEntity || e instanceof ItemEntity) && !visible(e)).toList();
    }

    public List<HitResult> checkTrajectory(ProjectileEntity entity, double velocity, Angle angle) {
       return new ArrayList<>(Collections.singleton(checkTrajectory(angle.toVector(), entity, velocity)));
    }

    public HitResult checkTrajectory(Vec3d lookVec, ProjectileEntity entity, double velocity) {
        float sqrt = MathHelper.sqrt(lookVec.toVector3f().lengthSquared());
        Vec3d motion = switch (entity) {
            case ArrowEntity arrow when arrow.getItemStack().getItem().equals(Items.CROSSBOW) -> Vec3d.ZERO;
            default -> playerCarryMotion();
        };
        return traceTrajectory(playerSpawnPos(entity), lookVec.multiply(velocity / sqrt).add(motion), entity);
    }

    public HitResult calcTrajectory(ProjectileEntity e) {
        return traceTrajectory(e.getEntityPos(), e.getVelocity(), e);
    }

    public HitResult traceTrajectory(Vec3d pos, Vec3d motion, ProjectileEntity entity) {
        Vec3d prevPos;
        for (int i = 0; i < 300; i++) {
            prevPos = pos;
            pos = pos.add(motion);
            motion = calculateMotion(entity, prevPos, motion);

            HitResult result = blockHit(prevPos, pos, entity);
            if (result != null && result.getType() != HitResult.Type.MISS) {
                return result;
            }

            HitResult entityResult = raycastLivingEntities(prevPos, pos, entity);
            if (entityResult != null) {
                return entityResult;
            }

            if (pos.y < -128) break;
        }
        return null;
    }

    public Vec3d calculateMotion(Entity entity, Vec3d prevPos, Vec3d motion) {
        return updateMotion(entity, BlockPos.ofFloored(prevPos), motion);
    }

    private Vec3d renderMotion(Entity entity, Vec3d prevPos, Vec3d motion) {
        int x = MathHelper.floor(prevPos.x), y = MathHelper.floor(prevPos.y), z = MathHelper.floor(prevPos.z);
        if (entity instanceof TridentEntity) return applyDrag(entity, motion, false);
        if (entity instanceof FireworkRocketEntity rocket && rocket.wasShotAtAngle()) return motion;
        if (!fluidKnown || fluidPos.getX() != x || fluidPos.getY() != y || fluidPos.getZ() != z) {
            cachedWater = mc.world.getFluidState(fluidPos.set(x, y, z)).isIn(FluidTags.WATER);
            fluidKnown = true;
        }
        return applyDrag(entity, motion, cachedWater);
    }

    private Vec3d updateMotion(Entity entity, BlockPos position, Vec3d motion) {
        if (entity instanceof FireworkRocketEntity firework && firework.wasShotAtAngle()) {
            return motion;
        }
        boolean isInWater = !(entity instanceof TridentEntity)
                && mc.world.getFluidState(position).isIn(FluidTags.WATER);
        return applyDrag(entity, motion, isInWater);
    }

    private static Vec3d applyDrag(Entity entity, Vec3d motion, boolean isInWater) {
        double multiply = switch (entity) {
            case PersistentProjectileEntity persistent when isInWater -> 0.6;
            default -> isInWater ? 0.8 : 0.99;
        };
        return new Vec3d(motion.x * multiply, motion.y * multiply - entity.getFinalGravity(), motion.z * multiply);
    }

    private void BreakingBad(Entity entity, Vec3d pos, int ticks) {
        UUID id = entity.getUuid();
        Vec3d previous = tagPositions.get(id);
        if (previous != null && previous.squaredDistanceTo(pos) < 64.0D) {
            pos = previous.lerp(pos, tagSmoothing);
        }
        tagPositions.put(id, pos);
        switch (entity) {
            case ItemEntity item -> points.add(new Point(id, item.getStack(), pos, ticks, null));
            case ThrownItemEntity thrown -> points.add(new Point(id, thrown.getStack(), pos, ticks, ownerEntity(thrown)));
            case PersistentProjectileEntity persistent -> points.add(new Point(id, persistent.getItemStack(), pos, ticks, ownerEntity(persistent)));
            default -> {}
        }
    }

    private Entity ownerEntity(Entity entity) {
        return entity instanceof ProjectileEntity projectile && projectile.getOwner() != null
                ? projectile.getOwner() : null;
    }

    private Direction getDirection(HitResult result) {
        if (result instanceof BlockHitResult blockHitResult) {
            return blockHitResult.getSide();
        }

        if (result instanceof EntityHitResult) {
            Vec3d toPlayer = mc.player.getEyePos().subtract(result.getPos()).normalize();
            return Direction.getFacing(toPlayer);
        }

        return Direction.getFacing(result.getPos().subtract(mc.player.getEyePos()).normalize());
    }

    private Vec3d orientMarkerPoint(Vec3d point, Direction direction) {
        return switch (direction) {
            case DOWN -> new Vec3d(point.x, 0.0D, -point.z);
            case NORTH -> new Vec3d(point.x, point.z, 0.0D);
            case SOUTH -> new Vec3d(point.x, -point.z, 0.0D);
            case EAST -> new Vec3d(0.0D, -point.z, point.x);
            case WEST -> new Vec3d(0.0D, -point.z, -point.x);
            default -> point;
        };
    }

    private boolean visible(Entity entity) {
        boolean posChange = entity.getX() == entity.lastX && entity.getY() == entity.lastY && entity.getZ() == entity.lastZ;
        if (posChange) return true;
        return entity instanceof ItemEntity && (entity.isOnGround() || PlayerIntersectionUtil.isBoxInBlock(entity.getBoundingBox().expand(2), Blocks.WATER));
    }

    private void renderSplashRadius(SplashRing ring) {
        if (!splashRadius.isValue()) return;
        double extent = SPLASH_RADIUS + 0.1D;
        Vec3d center = ring.pos.add(0.0D, 0.08D, 0.0D);
        var frustum = Render3DUtil.getWorldFrustum();
        if (frustum != null && !frustum.isVisible(new Box(center.x - extent, center.y - 0.1D, center.z - extent,
                center.x + extent, center.y + 0.1D, center.z + extent))) return;
        int theme = ColorUtil.getClientColor();
        int baseColor = ColorUtil.multAlpha(theme, ring.inHand() ? 0.85F : 0.7F);
        int fillColor = ColorUtil.multAlpha(theme, 0.1F);
        int edgeFillColor = ColorUtil.multAlpha(theme, 0.03F);
        int shadowColor = ColorUtil.multAlpha(theme, 0.16F);
        boolean light = isLight();
        List<Vec3d> circle = light ? new ArrayList<>(SPLASH_SEGMENTS) : null;
        Vec3d start = center.add(SPLASH_OFFSETS[0]);
        for (int i = 0; i < SPLASH_SEGMENTS; i++) {
            Vec3d end = center.add(SPLASH_OFFSETS[i + 1]);
            Render3DUtil.drawGradientQuad(center, start, end, center,
                    fillColor, edgeFillColor, edgeFillColor, fillColor, false);
            if (light) {
                circle.add(start);
            } else {
                Render3DUtil.drawLine(start, end, shadowColor, 5.0F, false);
                Render3DUtil.drawLine(start, end, baseColor, 2.0F, false);
            }
            start = end;
        }
        if (light) glowLines.add(new GlowLine(circle, filled(SPLASH_SEGMENTS, baseColor), true, 1.0F, new Vec3d(0, 1, 0)));
    }

    @Override
    public void clearWorldState() {
        collisionIndex.clear();
        handPath.clear();
        worldPath.clear();
        activeTags.clear();
        points.clear();
        tagPositions.clear();
        tagWorld = null;
        lastHandFrameNanos = 0L;
        splashRings.clear();
        glowLines.clear();
        pathBuffers.clear();
        usedPaths = 0;
        smoothedHandPaths.clear();
        predictedHandItem = null;
        lastHandFrameNanos = 0L;
    }

    private static float bowPull(float useTicks) {
        float progress = useTicks / 20.0F;
        progress = (progress * progress + progress * 2.0F) / 3.0F;
        return Math.min(progress, 1.0F);
    }

    private ProjectileEntity crossbowEntity(ItemStack weapon, ItemStack projectile) {
        if (projectile.isOf(Items.FIREWORK_ROCKET)) {
            return new FireworkRocketEntity(mc.world, projectile, mc.player,
                    mc.player.getX(), mc.player.getEyeY() - 0.15D, mc.player.getZ(), true);
        }
        return new ArrowEntity(mc.world, mc.player, projectile, weapon);
    }

    private Vec3d playerSpawnPos(Entity entity) {
        double yOffset = entity instanceof FireworkRocketEntity ? -0.15D : -0.1D;
        return mc.player.getEyePos()
                .add(MathUtil.interpolate(mc.player).subtract(mc.player.getEntityPos()))
                .add(0.0D, yOffset, 0.0D);
    }

    private Vec3d playerCarryMotion() {
        Vec3d velocity = mc.player.getVelocity();
        return new Vec3d(velocity.x, mc.player.isOnGround() ? 0.0D : velocity.y, velocity.z);
    }

    private static Vec3d crossbowSpreadVector(Angle angle, float spreadDegrees) {
        if (spreadDegrees == 0.0F) return angle.toVector();
        Vec3d up = Vec3d.fromPolar(angle.getPitch() - 90.0F, angle.getYaw());
        Quaternionf rotation = new Quaternionf().setAngleAxis(
                spreadDegrees * MathHelper.RADIANS_PER_DEGREE,
                (float) up.x, (float) up.y, (float) up.z);
        Vector3f dir = angle.toVector().toVector3f().rotate(rotation);
        return new Vec3d(dir.x, dir.y, dir.z);
    }

    private static Vec3d throwVector(Angle angle, float roll) {
        float yaw = angle.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        float pitch = angle.getPitch() * MathHelper.RADIANS_PER_DEGREE;
        float rolled = (angle.getPitch() + roll) * MathHelper.RADIANS_PER_DEGREE;
        return new Vec3d(-MathHelper.sin(yaw) * MathHelper.cos(pitch), -MathHelper.sin(rolled),
                MathHelper.cos(yaw) * MathHelper.cos(pitch)).normalize();
    }

    private HitResult raycastLivingEntities(Vec3d from, Vec3d to, Entity projectile) {
        Entity owner = projectile instanceof ProjectileEntity projectileEntity ? projectileEntity.getOwner() : null;
        return collisionIndex.raycast(mc.world, tickCounter.getTickProgress(false), from, to, owner);
    }

    // Vanilla extends the segment by 1e-7 of its length. Both ends must be
    // strictly inside the same empty 16-cube, including that extension.
    private HitResult blockHit(Vec3d from, Vec3d to, Entity entity) {
        int x = MathHelper.floor(from.x) >> 4;
        int y = MathHelper.floor(from.y) >> 4;
        int z = MathHelper.floor(from.z) >> 4;
        if (interior(from.x, to.x, x) && interior(from.y, to.y, y) && interior(from.z, to.z, z)) {
            var chunk = mc.world.getChunkManager().getWorldChunk(x, z);
            if (chunk != null) {
                int index = y - (mc.world.getBottomY() >> 4);
                var sections = chunk.getSectionArray();
                if (index >= 0 && index < sections.length && sections[index].isEmpty()) return null;
            }
        }
        return RaytracingUtil.raycast(from, to, RaycastContext.ShapeType.COLLIDER, entity);
    }

    private static boolean interior(double from, double to, int section) {
        double base = section * 16.0;
        return Math.min(from, to) > base + 0.00001 && Math.max(from, to) < base + 15.99999;
    }

    private HitResult closestHit(Vec3d from, HitResult first, HitResult second) {
        if (first == null || first.getType().equals(HitResult.Type.MISS)) {
            return second;
        }
        if (second == null || second.getType().equals(HitResult.Type.MISS)) {
            return first;
        }
        return from.squaredDistanceTo(first.getPos()) <= from.squaredDistanceTo(second.getPos()) ? first : second;
    }

    private record Point(UUID id, ItemStack stack, Vec3d pos, int ticks, Entity owner) {}
    private record SplashRing(Vec3d pos, boolean inHand) {}
    private record GlowLine(List<Vec3d> points, int[] colors, boolean closed, float widthScale, Vec3d planeNormal) {}
}
