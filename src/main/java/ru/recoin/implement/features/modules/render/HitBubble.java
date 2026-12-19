package ru.recoin.implement.features.modules.render;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.pipeline.HitBubblePipeline;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

import java.util.ArrayList;
import java.util.List;

public final class HitBubble extends Module {
    private static final int MAX_BUBBLES = 24;
    private final ValueSetting size = new ValueSetting("Размер", "Максимальный радиус стеклянного кольца")
            .setValue(0.85F).range(0.25F, 2.5F).step(0.05F);
    private final ValueSetting duration = new ValueSetting("Время жизни", "Время жизни стеклянного круга в миллисекундах")
            .setValue(700.0F).range(250.0F, 5000.0F).step(50.0F);
    private final ValueSetting distortion = new ValueSetting("Искажение", "Сила преломления фона жидким стеклом")
            .setValue(1.0F).range(0.1F, 3.0F).step(0.05F);
    private final List<Bubble> bubbles = new ArrayList<>();
    private final HitBubblePipeline pipeline = new HitBubblePipeline();
    private ClientWorld effectWorld;

    public HitBubble() {
        super("HitBubble", "Hit Bubble", ModuleCategory.RENDER);
        setup(size, duration, distortion);
    }

    @Override
    public void clearWorldState() {
        bubbles.clear();
        effectWorld = null;
        pipeline.close();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        synchronizeWorld();
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (event.isPre() || mc.player == null || mc.world == null
                || !(event.getEntity() instanceof LivingEntity target) || target.isRemoved()) return;
        synchronizeWorld();
        Vec3d position = hitPosition(event, target);
        if (bubbles.size() >= MAX_BUBBLES) bubbles.removeFirst();
        bubbles.add(new Bubble(position, System.nanoTime(), duration.getValue() * 1_000_000.0D,
                size.getValue(), ColorUtil.getClientColor()));
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        synchronizeWorld();
        if (mc.player == null || mc.world == null || mc.gameRenderer == null || bubbles.isEmpty()) return;
        long now = System.nanoTime();
        bubbles.removeIf(bubble -> now - bubble.started >= bubble.lifetime);
        if (bubbles.isEmpty()) return;

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPosition = camera.getCameraPos();
        MatrixStack matrices = event.getStack();
        BufferBuilder buffer = null;
        for (Bubble bubble : bubbles) {
            float age = (float) ((now - bubble.started) / bubble.lifetime);
            float expansion = 1.0F - (float) Math.pow(1.0F - age, 3.0F);
            float radius = 0.045F + bubble.radius * expansion;
            if (!ru.recoin.common.util.render.Render3DUtil.visibleEffect(
                    bubble.position.x, bubble.position.y, bubble.position.z, radius * 1.5 + 0.1)) continue;
            Vec3d position = bubble.position.subtract(cameraPosition);
            if (position.lengthSquared() < 0.01D) continue;
            if (buffer == null) buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
            position = position.subtract(position.normalize().multiply(0.04D));
            int color = (bubble.color & 0x00FFFFFF) | (Math.round((1.0F - age) * 255.0F) << 24);
            matrices.push();
            try {
                matrices.translate(position.x, position.y, position.z);
                matrices.multiply(camera.getRotation());
                Matrix4f matrix = matrices.peek().getPositionMatrix();
                buffer.vertex(matrix, -radius, -radius, 0.0F).texture(-1.0F, -1.0F).color(color);
                buffer.vertex(matrix, radius, -radius, 0.0F).texture(1.0F, -1.0F).color(color);
                buffer.vertex(matrix, radius, radius, 0.0F).texture(1.0F, 1.0F).color(color);
                buffer.vertex(matrix, -radius, radius, 0.0F).texture(-1.0F, 1.0F).color(color);
            } finally {
                matrices.pop();
            }
        }
        if (buffer == null) return;
        BuiltBuffer built = buffer.endNullable();
        if (built != null) pipeline.draw(built, distortion.getValue());
    }

    private Vec3d hitPosition(AttackEvent event, LivingEntity target) {
        if (mc.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == target && event.getHitPos() != null) {
            return event.getHitPos();
        }
        Vec3d eye = mc.player.getEyePos();
        double reach = eye.distanceTo(target.getBoundingBox().getCenter()) + target.getWidth() + target.getHeight();
        Vec3d direction = RotationController.INSTANCE.getRotation().toVector();
        return target.getBoundingBox().raycast(eye, eye.add(direction.multiply(reach)))
                .orElseGet(() -> target.getBoundingBox().raycast(eye, target.getBoundingBox().getCenter())
                        .orElse(target.getBoundingBox().getCenter()));
    }

    private void synchronizeWorld() {
        if (effectWorld == mc.world) return;
        clearWorldState();
        effectWorld = mc.world;
    }

    private record Bubble(Vec3d position, long started, double lifetime, float radius, int color) {}
}
