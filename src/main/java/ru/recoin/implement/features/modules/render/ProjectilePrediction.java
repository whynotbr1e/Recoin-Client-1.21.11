package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.block.Blocks;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ChargedProjectilesComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.*;
import net.minecraft.entity.projectile.thrown.*;
import net.minecraft.item.*;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.*;
import net.minecraft.util.Identifier;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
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
    private Vec3d[] glowPoints = new Vec3d[0], glowSides = new Vec3d[0];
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
        DrawContext context = e.getDrawContext();

        EntityESP.getInstance().beginTagBatch(context);
        try {
            drawPointTags(context);
        } finally {
            EntityESP.getInstance().endTagBatch();
        }
    }

    private void drawPointTags(DrawContext context) {
        Locale locale = Locale.getDefault(Locale.Category.FORMAT);
        if (!locale.equals(durationLocale)) {
            java.util.Arrays.fill(durationLabels, null);
            durationLocale = locale;
        }
        FontRenderer font = Fonts.getSize(13, Fonts.Type.INTER_SEMI);
        FontRenderer ownerFont = Fonts.getSize(11, Fonts.Type.INTER_SEMI);
        for (Point point : points) {
            Vec3d vec3d = ProjectionUtil.worldSpaceToScreenSpace(point.pos);
            int ticks = point.ticks;
            if (vec3d.z <= 0.0D || vec3d.z >= 1.0D || !ProjectionUtil.canSee(point.pos)) continue;
            String text = durationLabels[ticks];
            if (text == null) text = durationLabels[ticks] = String.format(locale, "%.1f", ticks * 50 / 1000.0) + " сек";
            String owner = point.owner == null ? "" : point.owner.getName().getString();
            float padding = 3.0F;
            float mainWidth = 8.0F + padding + font.getStringWidth(text) + padding * 2.0F;
            float ownerWidth = owner.isEmpty() ? 0.0F
                    : 8.0F + padding + ownerFont.getStringWidth(owner) + padding * 2.0F;
            float posX = (float) vec3d.getX();
            float posY = (float) (vec3d.getY() + 4);
            float mainX = posX - mainWidth / 2.0F;

            EntityESP.getInstance().drawTagBackground(
                    ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices()),
                    mainX, posY - padding, mainWidth, 10.0F);
            font.drawString(ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices()), text,
                    mainX + 8.0F + padding * 2.0F, posY + 0.5F, -1);
            Render2DUtil.defaultDrawStack(context, point.stack, mainX + 2.0F, posY - padding, true, false, 0.5F);

            if (!owner.isEmpty()) {
                float ownerX = posX - ownerWidth / 2.0F;
                float ownerY = posY + 8.0F;
                float ownerTextY = ownerY + 4.0F;
                EntityESP.getInstance().drawTagBackground(
                        ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices()),
                        ownerX, ownerY, ownerWidth, 10.0F);
                drawOwnerHead(context, point.owner, ownerX + 2.0F, ownerY + 1.0F);
                ownerFont.drawString(ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices()), owner,
                        ownerX + 8.0F + padding * 2.0F, ownerTextY, 0xFFFFFFFF);
            }
        }
    }

    private void drawOwnerHead(DrawContext context, Entity owner, float x, float y) {
        if (!(owner instanceof LivingEntity living)) return;
        EntityRenderer<? super LivingEntity, ?> baseRenderer = mc.getEntityRenderDispatcher().getRenderer(living);
        if (!(baseRenderer instanceof LivingEntityRenderer<?, ?, ?>)) return;
        @SuppressWarnings("unchecked")
        LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?> renderer =
                (LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>) baseRenderer;
        LivingEntityRenderState state = renderer.getAndUpdateRenderState(living, tickCounter.getTickProgress(false));
        Identifier texture = renderer.getTexture(state);
        Render2DUtil.drawRoundedTexture(context, texture, x, y, 8.0F, 1.5F,
                8, 8, 8, 8, 64, 64, 0xFFFFFFFF);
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
        for (Entity entity : RenderEntityIndex.WORLD.forWorld(mc.world).trajectories) {
            if (visible(entity)) continue;
            Vec3d motion = entity.getVelocity();
            Vec3d pos = MathUtil.interpolate(entity);
            Vec3d prevPos;
            List<Vec3d> path = worldPath;
            path.clear();
            path.add(pos);
            for (int i = 0; i < 300; i++) {
                prevPos = pos;
                pos = pos.add(motion);
                motion = calculateMotion(entity, prevPos, motion);
                HitResult result = RaytracingUtil.raycast(prevPos, pos, RaycastContext.ShapeType.COLLIDER, entity);
                if (entity instanceof ProjectileEntity) {
                    result = closestHit(prevPos, raycastLivingEntities(prevPos, pos, entity), result);
                }

                if (!result.getType().equals(HitResult.Type.MISS)) {
                    pos = result.getPos();
                }
                path.add(pos);

                if (!result.getType().equals(HitResult.Type.MISS) || pos.y < -128 || i == 299) {
                    drawTrajectory(path);
                    if (result.getType().equals(HitResult.Type.MISS) && pos.y >= -128) break;
                    if (entity instanceof PotionEntity && result.getType() != HitResult.Type.MISS) {
                        splashRings.add(new SplashRing(pos, false));
                    }
                    BreakingBad(entity, pos, i);
                    break;
                }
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
                case ExperienceBottleItem item -> new ArrayList<>(Collections.singleton(renderAndCheckTrajectory(
                        throwVector(angle, -20.0F), new ExperienceBottleEntity(mc.world, mc.player, stack), 0.7)));
                case SplashPotionItem item -> new ArrayList<>(Collections.singleton(renderAndCheckTrajectory(
                        throwVector(angle, -20.0F), new SplashPotionEntity(mc.world, mc.player, stack), 0.5)));
                case TridentItem item when item.equals(activeItem) && mc.player.getItemUseTime() >= 10 -> renderAndCheckTrajectory(new TridentEntity(mc.world, mc.player, stack), 2.5, angle);
                case SnowballItem item -> renderAndCheckTrajectory(new SnowballEntity(mc.world, mc.player, stack), 1.5, angle);
                case EggItem item -> renderAndCheckTrajectory(new EggEntity(mc.world, mc.player, stack), 1.5, angle);
                case EnderPearlItem item -> renderAndCheckTrajectory(new EnderPearlEntity(mc.world, mc.player, stack), 1.5, angle);
                case BowItem item when item.equals(activeItem) && mc.player.isUsingItem() -> renderAndCheckTrajectory(new ArrowEntity(mc.world, mc.player, stack, stack), 3 * bowPull(mc.player.getItemUseTime() + tickCounter.getTickProgress(false)), angle);
                case CrossbowItem item when CrossbowItem.isCharged(stack) -> {
                    ChargedProjectilesComponent component = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
                    List<HitResult> list = new ArrayList<>();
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
                    yield list;
                }
                default -> PotionTrackerUtil.isSplashLikePotion(stack)
                        ? new ArrayList<>(Collections.singleton(renderAndCheckTrajectory(
                                throwVector(angle, -20.0F), new SplashPotionEntity(mc.world, mc.player, stack), 0.5)))
                        : null;
            };
            if (results != null) {
                results = results.stream().filter(Objects::nonNull).toList();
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

    private List<HitResult> renderAndCheckTrajectory(ProjectileEntity entity, double velocity, Angle angle) {
        return new ArrayList<>(Collections.singleton(renderAndCheckTrajectory(angle.toVector(), entity, velocity)));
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
        List<Vec3d> path = handPath;
        path.clear();
        path.add(pos);

        for (int i = 0; i < 300; i++) {
            prevPos = pos;
            pos = pos.add(motion);
            motion = calculateMotion(entity, prevPos, motion);

            HitResult entityResult = raycastLivingEntities(prevPos, pos, entity);
            HitResult blockResult = RaytracingUtil.raycast(prevPos, pos, RaycastContext.ShapeType.COLLIDER, entity);
            HitResult result = closestHit(prevPos, entityResult, blockResult);
            path.add(result.getType().equals(HitResult.Type.MISS) ? pos : result.getPos());

            if (!result.getType().equals(HitResult.Type.MISS)) {
                renderSmoothedHandPath(path);
                return result;
            }

            if (pos.y < -128) break;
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
            List<Vec3d> points = new ArrayList<>(path.size() * 2);
            IntArrayList colors = new IntArrayList(path.size() * 2);
            for (int i = 0; i < path.size(); i++) {
                Vec3d point = path.get(i);
                if (i > 0) {
                    Vec3d previous = path.get(i - 1);
                    boolean near = Math.min(previous.distanceTo(camera), point.distanceTo(camera)) < GLOW_FADE_END + 1.0D;
                    int steps = near ? MathHelper.clamp((int) Math.ceil(previous.distanceTo(point) / 0.25D), 1, 32) : 1;
                    for (int step = 1; step < steps; step++) {
                        Vec3d inner = previous.lerp(point, step / (double) steps);
                        points.add(inner);
                        colors.add(glowTrajectoryColor(i - 1, inner, camera));
                    }
                }
                points.add(point);
                colors.add(glowTrajectoryColor(i, point, camera));
            }
            glowLines.add(new GlowLine(points, colors.elements(), false, 1.0F, null));
            return;
        }
        for (int i = 1; i < path.size(); i++) {
            Render3DUtil.drawLine(path.get(i - 1), path.get(i), trajectoryColor(i - 1), 2.0F, false);
        }
    }

    private static int glowTrajectoryColor(int index, Vec3d point, Vec3d camera) {
        float t = MathHelper.clamp((float) ((point.distanceTo(camera) - GLOW_FADE_START) / (GLOW_FADE_END - GLOW_FADE_START)), 0.0F, 1.0F);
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
                hazeColors = new int[capacity];
                glowColors = new int[capacity];
            }
            for (int i = 0; i < size; i++) {
                glowPoints[i] = line.points().get(i).subtract(camera);
                int color = line.colors()[i];
                hazeColors[i] = ColorUtil.multAlpha(color, 0.38F);
                glowColors[i] = ColorUtil.multAlpha(color, 1.0F);
            }
            glowStrip(buffer, position, glowPoints, glowSides, size, hazeColors, GLOW_HAZE_WIDTH * line.widthScale(), line.closed(), line.planeNormal());
            glowStrip(buffer, position, glowPoints, glowSides, size, glowColors, GLOW_WIDTH * line.widthScale(), line.closed(), line.planeNormal());
            Arrays.fill(glowPoints, 0, size, null);
            Arrays.fill(glowSides, 0, size, null);
        }
        BufferRenderer.drawWithGlobalProgram(buffer.end());
        LegacyRenderSystem.enableCull();
        LegacyRenderSystem.depthMask(true);
        LegacyRenderSystem.enableDepthTest();
        LegacyRenderSystem.defaultBlendFunc();
        LegacyRenderSystem.disableBlend();
        glowLines.clear();
    }

    private static void glowStrip(BufferBuilder buffer, Matrix4f matrix, Vec3d[] points, Vec3d[] sides,
                                  int size, int[] colors, float halfWidth, boolean closed, Vec3d planeNormal) {
        if (size < 2) return;
        Vec3d fallback = new Vec3d(0, halfWidth, 0);
        for (int i = 0; i < size; i++) {
            Vec3d next = points[closed ? (i + 1) % size : Math.min(i + 1, size - 1)];
            Vec3d prev = points[closed ? (i - 1 + size) % size : Math.max(i - 1, 0)];
            Vec3d tangent = next.subtract(prev);
            if (planeNormal != null) {
                Vec3d flat = tangent.crossProduct(planeNormal);
                sides[i] = flat.lengthSquared() < 1.0E-12D ? (i > 0 ? sides[i - 1] : fallback) : flat.normalize().multiply(halfWidth);
                continue;
            }
            Vec3d view = points[i].multiply(-1.0D);
            Vec3d side = tangent.crossProduct(view);
            double sideLength = side.length();
            double tangentView = tangent.length() * view.length();
            float edgeOn = tangentView < 1.0E-9D ? 0.0F : (float) MathHelper.clamp((sideLength / tangentView - 0.015D) / 0.045D, 0.0D, 1.0D);
            colors[i] = ColorUtil.multAlpha(colors[i], edgeOn * edgeOn * (3.0F - 2.0F * edgeOn));
            if (sideLength < 1.0E-9D) {
                sides[i] = i > 0 ? sides[i - 1] : fallback;
                continue;
            }
            side = side.multiply(halfWidth / sideLength);
            if (i > 0 && side.dotProduct(sides[i - 1]) < 0.0D) side = side.multiply(-1.0D);
            sides[i] = side;
        }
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

            HitResult result = RaytracingUtil.raycast(prevPos, pos, RaycastContext.ShapeType.COLLIDER, entity);
            if (!result.getType().equals(HitResult.Type.MISS)) {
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
        if (entity instanceof FireworkRocketEntity firework && firework.wasShotAtAngle()) {
            return motion;
        }
        boolean isInWater = !(entity instanceof TridentEntity)
                && mc.world.getFluidState(BlockPos.ofFloored(prevPos)).isIn(FluidTags.WATER);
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

    private HitResult closestHit(Vec3d from, HitResult first, HitResult second) {
        if (first == null || first.getType().equals(HitResult.Type.MISS)) {
            return second;
        }
        if (second.getType().equals(HitResult.Type.MISS)) {
            return first;
        }
        return from.squaredDistanceTo(first.getPos()) <= from.squaredDistanceTo(second.getPos()) ? first : second;
    }

    private record Point(UUID id, ItemStack stack, Vec3d pos, int ticks, Entity owner) {}
    private record SplashRing(Vec3d pos, boolean inHand) {}
    private record GlowLine(List<Vec3d> points, int[] colors, boolean closed, float widthScale, Vec3d planeNormal) {}
}
