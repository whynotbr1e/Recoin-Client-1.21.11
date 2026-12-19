package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.joml.Vector4i;
import org.joml.Matrix4f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.render.pipeline.JumpGlassPipeline;
import ru.recoin.core.Main;
import ru.recoin.implement.events.player.JumpEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;

import java.util.ArrayList;
import java.util.List;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class JumpCircle extends Module {
    public static JumpCircle getInstance() {
        return Instance.get(JumpCircle.class);
    }

    private static final Identifier TEXTURE = Identifier.of("recoin", "textures/circle_bold.png");
    private static final Identifier RUNES_TEXTURE = Identifier.of("recoin", "textures/circle_runes.png");
    private static final Identifier SIGIL_TEXTURE = Identifier.of("recoin", "textures/circle_sigil.png");
    SelectSetting style = new SelectSetting("Style", "Jump circle appearance")
            .value("Liquid Glass", "Classic", "Runes", "Sigil").selected("Liquid Glass");
    ValueSetting sizeSetting = new ValueSetting("Size", "Maximum jump circle size")
            .setValue(2.8F).range(1.0F, 6.0F);

    ValueSetting durationSetting = new ValueSetting("Время жизни", "Время жизни круга в миллисекундах")
            .setValue(900.0F).range(250.0F, 5000.0F).step(50.0F);
    ValueSetting distortion = new ValueSetting("Искажение", "Сила преломления внутри стеклянного круга")
            .setValue(1.0F).range(0.1F, 3.0F).step(0.05F).visible(() -> style.isSelected("Liquid Glass"));

    static float MAX_RISE = 1.1F;
    static float MAX_DROP = 1.6F;
    static double[] SAMPLE_COS = new double[JumpGlassPipeline.HEIGHT_SAMPLES];
    static double[] SAMPLE_SIN = new double[JumpGlassPipeline.HEIGHT_SAMPLES];

    static {
        for (int i = 0; i < JumpGlassPipeline.HEIGHT_SAMPLES; i++) {
            double angle = i * Math.PI * 2.0 / JumpGlassPipeline.HEIGHT_SAMPLES;
            SAMPLE_COS[i] = Math.cos(angle);
            SAMPLE_SIN[i] = Math.sin(angle);
        }
    }

    BlockPos.Mutable probe = new BlockPos.Mutable();
    List<CircleParticle> circles = new ArrayList<>();
    JumpCircleFadeRenderer fadeRenderer = new JumpCircleFadeRenderer();
    JumpGlassPipeline glassPipeline = new JumpGlassPipeline();
    MatrixStack pendingMatrices = new MatrixStack();
    @NonFinal
    WorldRenderEvent pendingRender;
    @NonFinal
    GpuBufferSlice pendingProjection;
    @NonFinal
    ProjectionType pendingProjectionType;
    Matrix4f pendingModelView = new Matrix4f();
    @NonFinal
    ClientWorld effectWorld;

    public JumpCircle() {
        super("JumpCircle", "Jump Circle", ModuleCategory.RENDER);
        setup(style, sizeSetting, durationSetting, distortion);
        Main.getInstance().getEventManager().register(fadeRenderer);
    }

    @Override
    public void deactivate() {
        super.deactivate();
    }

    @EventHandler
    public void onJump(JumpEvent e) {
        if (mc.player == null || mc.world == null || e.isCancelled()) {
            return;
        }

        PlayerEntity player = e.getPlayer();
        if (player != mc.player) {
            return;
        }

        synchronizeWorld();
        if (circles.size() >= 24) circles.removeFirst();
        circles.add(new CircleParticle(player.getEntityPos(), System.nanoTime(),
                durationSetting.getValue() * 1_000_000.0D, sizeSetting.getValue(), ColorUtil.getClientColor()));
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent e) {
        queueRender(e);
    }

    private void queueRender(WorldRenderEvent event) {
        synchronizeWorld();
        if (circles.isEmpty()) return;
        pendingMatrices.peek().copy(event.getStack().peek());
        pendingRender = new WorldRenderEvent(pendingMatrices, event.getPartialTicks());
        pendingProjection = RenderSystem.getProjectionMatrixBuffer();
        pendingProjectionType = RenderSystem.getProjectionType();
        pendingModelView.set(RenderSystem.getModelViewMatrix());
    }

    public static void renderAfterWorldEffects() {
        JumpCircle module = getInstance();
        if (module == null) return;
        module.synchronizeWorld();
        WorldRenderEvent event = module.pendingRender;
        GpuBufferSlice projection = module.pendingProjection;
        ProjectionType projectionType = module.pendingProjectionType;
        module.pendingRender = null;
        module.pendingProjection = null;
        if (event == null || projection == null || mc.world == null) return;
        GpuBufferSlice previousProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType previousType = RenderSystem.getProjectionType();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix();
        try {
            modelView.set(module.pendingModelView);
            RenderSystem.setProjectionMatrix(projection, projectionType);
            module.renderCircles(event);
            Render3DUtil.onWorldRender(event);
        } finally {
            RenderSystem.setProjectionMatrix(previousProjection, previousType);
            modelView.popMatrix();
        }
    }

    private void renderCircles(WorldRenderEvent e) {
        synchronizeWorld();
        if (mc.player == null || mc.world == null || circles.isEmpty()) {
            return;
        }

        long now = System.nanoTime();
        circles.removeIf(circle -> now - circle.startTime >= circle.lifetime);
        if (circles.isEmpty()) {
            glassPipeline.close();
            return;
        }
        if (style.isSelected("Liquid Glass")) {
            renderGlassCircles(e, now);
            return;
        }
        Identifier texture = getTexture();
        MatrixStack matrices = e.getStack();

        for (CircleParticle circle : circles) {
            float progress = (float) ((now - circle.startTime) / circle.lifetime);

            float eased = easeOutCubic(progress);
            float fadeIn = MathHelper.clamp(progress / 0.18F, 0.0F, 1.0F);
            float alpha = (1.0F - eased) * easeOutCubic(fadeIn);
            float appear = easeOutCubic(fadeIn);
            float size = MathHelper.lerp(eased, 0.2F + appear * 0.15F, circle.size);

            matrices.push();
            Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
            Vec3d renderPos = circle.pos.add(0.0, 0.003, 0.0);
            matrices.translate(renderPos.x - cameraPos.x, renderPos.y - cameraPos.y, renderPos.z - cameraPos.z);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0F));

            Vector4i baseColor = ColorUtil.multDark(ColorUtil.multRedAndAlpha(
                    new Vector4i(
                            ColorUtil.fade(270),
                            ColorUtil.fade(0),
                            ColorUtil.fade(180),
                            ColorUtil.fade(90)
                    ),
                    1.0F,
                    alpha
            ), alpha);
            Vector4i glowColor = ColorUtil.multDark(ColorUtil.multRedAndAlpha(
                    new Vector4i(
                            ColorUtil.fade(270),
                            ColorUtil.fade(0),
                            ColorUtil.fade(180),
                            ColorUtil.fade(90)
                    ),
                    1.0F,
                    1.0F * alpha
            ), alpha);
            MatrixStack.Entry entry = matrices.peek().copy();
            Render3DUtil.drawTexture(entry, texture, -size / 2.0F, -size / 2.0F, size, size, baseColor, true);
            Render3DUtil.drawTextureAdditive(entry, texture, -size / 2.0F, -size / 2.0F, size, size, glowColor, true);
            matrices.pop();
        }
    }

    private final List<JumpGlassPipeline.Ring> rings = new ArrayList<>();
    private final Matrix4f glassView = new Matrix4f();

    private void renderGlassCircles(WorldRenderEvent event, long now) {
        Vec3d cameraPos = mc.gameRenderer.getCamera().getCameraPos();
        rings.clear();
        for (CircleParticle circle : circles) {
            float progress = (float) ((now - circle.startTime) / circle.lifetime);
            float eased = easeOutCubic(progress);
            float appear = easeOutCubic(MathHelper.clamp(progress / 0.16F, 0.0F, 1.0F));
            float scale = MathHelper.clamp(circle.size / 2.8F, 0.55F, 1.5F);
            float radius = 0.1F + circle.size * 0.42F * eased;
            float vanish = 1.0F - 0.5F * MathHelper.clamp((progress - 0.65F) / 0.35F, 0.0F, 1.0F);
            float tubeWidth = scale * (0.05F + 0.11F * appear) * (1.0F - 0.45F * eased) * vanish;
            float tubeHeight = tubeWidth * MathHelper.lerp(eased, 0.9F, 0.5F);
            if (!ru.recoin.common.util.render.Render3DUtil.visibleEffect(
                    circle.pos.x, circle.pos.y, circle.pos.z, radius + tubeWidth + MAX_DROP + 1.0)) continue;
            sampleGround(circle, radius);
            rings.add(new JumpGlassPipeline.Ring(
                    (float) (circle.pos.x - cameraPos.x),
                    (float) (circle.pos.y - cameraPos.y),
                    (float) (circle.pos.z - cameraPos.z),
                    radius, tubeWidth, tubeHeight, tubeHeight + 0.006F, progress, circle.color, circle.ground));
        }
        if (!rings.isEmpty()) glassPipeline.draw(glassView.set(event.getStack().peek().getPositionMatrix()), rings, distortion.getValue());
        rings.clear();
    }

    private void synchronizeWorld() {
        if (effectWorld == mc.world) return;
        pendingRender = null;
        pendingProjection = null;
        circles.clear();
        glassPipeline.close();
        effectWorld = mc.world;
    }

    private class JumpCircleFadeRenderer {
        @EventHandler
        public void onTick(TickEvent event) {
            synchronizeWorld();
        }

        @EventHandler
        public void onWorldRender(WorldRenderEvent e) {
            if (isState() || circles.isEmpty()) {
                return;
            }

            queueRender(e);
        }
    }

    private Identifier getTexture() {
        if (style.isSelected("Runes")) return RUNES_TEXTURE;
        if (style.isSelected("Sigil")) return SIGIL_TEXTURE;
        return TEXTURE;
    }

    private float easeOutCubic(float value) {
        float clamped = MathHelper.clamp(value, 0.0F, 1.0F);
        return 1.0F - (float) Math.pow(1.0F - clamped, 3.0F);
    }

    private void sampleGround(CircleParticle circle, float radius) {
        float[] ground = circle.ground;
        int count = ground.length;
        int lastX = Integer.MIN_VALUE;
        int lastZ = Integer.MIN_VALUE;
        float lastHeight = Float.NaN;
        for (int i = 0; i < count; i++) {
            int blockX = MathHelper.floor(circle.pos.x + SAMPLE_COS[i] * radius);
            int blockZ = MathHelper.floor(circle.pos.z + SAMPLE_SIN[i] * radius);
            if (blockX != lastX || blockZ != lastZ) {
                lastX = blockX;
                lastZ = blockZ;
                lastHeight = groundHeight(blockX, circle.pos.y, blockZ);
            }
            ground[i] = lastHeight;
        }
        for (int i = 0; i < count; i++) {
            if (!Float.isNaN(ground[i])) continue;
            float height = 0.0F;
            for (int step = 1; step <= count / 2; step++) {
                float next = ground[(i + step) % count];
                float prev = ground[(i - step + count) % count];
                if (next < JumpGlassPipeline.NO_GROUND * 0.5F) {
                    height = next;
                    break;
                }
                if (prev < JumpGlassPipeline.NO_GROUND * 0.5F) {
                    height = prev;
                    break;
                }
            }
            ground[i] = height + JumpGlassPipeline.NO_GROUND;
        }
    }

    private float groundHeight(int blockX, double baseY, int blockZ) {
        for (int y = MathHelper.floor(baseY + MAX_RISE); y >= MathHelper.floor(baseY - MAX_DROP); y--) {
            probe.set(blockX, y, blockZ);
            VoxelShape shape = mc.world.getBlockState(probe).getCollisionShape(mc.world, probe);
            if (shape.isEmpty()) continue;
            double top = y + shape.getMax(Direction.Axis.Y) - baseY;
            if (top < -MAX_DROP) break;
            return (float) Math.min(top, MAX_RISE);
        }
        return Float.NaN;
    }

    private record CircleParticle(Vec3d pos, long startTime, double lifetime, float size, int color, float[] ground) {
        CircleParticle(Vec3d pos, long startTime, double lifetime, float size, int color) {
            this(pos, startTime, lifetime, size, color, new float[JumpGlassPipeline.HEIGHT_SAMPLES]);
        }
    }
}
