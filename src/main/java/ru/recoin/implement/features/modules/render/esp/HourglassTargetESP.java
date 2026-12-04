package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Fx3D;
import ru.recoin.implement.features.modules.render.TargetESP;

public final class HourglassTargetESP extends TargetFx {
    private static final int SEGMENTS = 32;
    private static final float NECK_Y = 0.015F;
    private static final float CAP_Y = 0.37F;
    private static final float INSET = 0.013F;
    private static final float FLIP_DURATION = 0.65F;
    private static final float DRAIN_DURATION = 7.0F;
    private static final float[] AREA = new float[129];

    static {
        for (int i = 1; i < AREA.length; i++) {
            float y = MathHelper.lerp((i - 0.5F) / (AREA.length - 1), NECK_Y, CAP_Y - INSET);
            AREA[i] = AREA[i - 1] + innerWidth(y);
        }
        float total = AREA[AREA.length - 1];
        for (int i = 1; i < AREA.length; i++) AREA[i] /= total;
    }

    private final Matrix4f rotation = new Matrix4f();
    private final Vector3f point = new Vector3f();
    private Vec3d position = Vec3d.ZERO;
    private float size = 1.0F;
    private float roll;
    private float flipStart;
    private float flipElapsed;
    private float sand = 0.82F;
    private float fade;
    private float lastHealth;
    private int lastHurt;
    private boolean inverted;
    private boolean flipping;
    private boolean flipQueued;
    private boolean positioned;

    @Override
    protected void onAttach(LivingEntity target) {
        sand = 0.82F;
        roll = 0.0F;
        flipStart = 0.0F;
        flipElapsed = 0.0F;
        inverted = false;
        flipping = false;
        flipQueued = false;
        positioned = false;
        lastHealth = target.getHealth();
        lastHurt = target.hurtTime;
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        position = center.add(0.0D, height * 0.5D, 0.0D);
        size = MathHelper.clamp(height * 0.62F, 0.65F, 1.15F);
        positioned = true;
        TargetESP esp = TargetESP.getInstance();
        boolean hit = (esp == null || esp.isHitEffectEnabled())
                && (attached.hurtTime > lastHurt || attached.getHealth() < lastHealth - 0.001F);
        if (hit) {
            if (flipping) flipQueued = true;
            else startFlip();
        }
        lastHurt = attached.hurtTime;
        lastHealth = attached.getHealth();
        advance(dt, true);
        fade = appear;
    }

    private void startFlip() {
        flipping = true;
        flipElapsed = 0.0F;
        flipStart = roll;
    }

    private void advance(float dt, boolean flow) {
        if (flipping) {
            flipElapsed = Math.min(FLIP_DURATION, flipElapsed + dt);
            float progress = flipElapsed / FLIP_DURATION;
            float eased = progress * progress * (3.0F - 2.0F * progress);
            roll = flipStart + MathHelper.PI * eased;
            if (progress >= 1.0F) {
                roll %= MathHelper.TAU;
                inverted = !inverted;
                flipping = false;
                if (flipQueued) {
                    flipQueued = false;
                    startFlip();
                }
            }
        } else if (flow) {
            sand = MathHelper.clamp(sand + dt / DRAIN_DURATION * (inverted ? 1.0F : -1.0F), 0.0F, 1.0F);
            if ((!inverted && sand <= 0.0F) || (inverted && sand >= 1.0F)) startFlip();
        }
    }

    @Override
    protected void onRelease() {
        fade = appear;
        flipQueued = false;
    }

    @Override
    protected boolean tickReleased(float dt) {
        fade = Math.max(0.0F, fade - dt * 1.5F);
        advance(dt, false);
        return fade > 0.0F;
    }

    @Override
    protected void render(MatrixStack matrices) {
        if (!positioned || fade <= 0.004F || mc.gameRenderer == null) return;
        float alpha = fade * fade * (3.0F - 2.0F * fade);
        float scale = size * (0.9F + alpha * 0.1F);
        rotation.rotation(mc.gameRenderer.getCamera().getRotation()).rotateZ(roll);
        int theme = ColorUtil.getClientColor();
        int outline = Fx3D.mix(theme, ColorUtil.getText(), 0.65F);
        if (!Fx3D.begin(matrices, Fx3D.GLOW, false, false)) return;
        try {
            renderBulb(1, scale, ColorUtil.getMainGuiColor(), alpha * 0.3F);
            renderBulb(-1, scale, ColorUtil.getMainGuiColor(), alpha * 0.3F);
            renderSand(1, sand, scale, theme, alpha);
            renderSand(-1, 1.0F - sand, scale, theme, alpha);
            renderStream(scale, theme, alpha);
            renderOutline(1, scale, outline, alpha);
            renderOutline(-1, scale, outline, alpha);
        } finally {
            Fx3D.end();
        }
    }

    private void renderBulb(int chamber, float scale, int color, float alpha) {
        for (int i = 0; i < SEGMENTS; i++) {
            float y0 = MathHelper.lerp(i / (float) SEGMENTS, NECK_Y, CAP_Y);
            float y1 = MathHelper.lerp((i + 1.0F) / SEGMENTS, NECK_Y, CAP_Y);
            strip(chamber, y0, y1, halfWidth(y0), halfWidth(y1), scale, color, alpha);
        }
    }

    private void renderSand(int chamber, float amount, float scale, int theme, float alpha) {
        if (amount <= 0.001F) return;
        float upper = (1.0F + chamber * MathHelper.cos(roll)) * 0.5F;
        upper = upper * upper * (3.0F - 2.0F * upper);
        float sourceLevel = fillLevel(amount);
        float receiverLevel = fillLevel(1.0F - amount);
        float start = MathHelper.lerp(upper, receiverLevel, NECK_Y);
        float end = MathHelper.lerp(upper, CAP_Y - INSET, sourceLevel);
        for (int i = 0; i < SEGMENTS; i++) {
            float t = i / (float) SEGMENTS;
            float y0 = MathHelper.lerp(t, start, end);
            float y1 = MathHelper.lerp((i + 1.0F) / SEGMENTS, start, end);
            int color = Fx3D.mix(theme, ColorUtil.getText(), 0.12F + t * 0.22F);
            strip(chamber, y0, y1, innerWidth(y0), innerWidth(y1), scale, color, alpha * 0.8F);
        }
        float level = MathHelper.lerp(upper, receiverLevel, sourceLevel);
        float mound = (1.0F - upper) * Math.min(0.02F, (CAP_Y - INSET - receiverLevel) * 0.3F);
        if (mound > 0.001F) {
            int color = Fx3D.mix(theme, ColorUtil.getText(), 0.26F);
            emit(-innerWidth(level), chamber * level, scale, color, alpha * 0.8F);
            emit(innerWidth(level), chamber * level, scale, color, alpha * 0.8F);
            emit(0.0F, chamber * (level - mound), scale, color, alpha * 0.8F);
            emit(0.0F, chamber * (level - mound), scale, color, alpha * 0.8F);
        }
    }

    private void renderStream(float scale, int theme, float alpha) {
        float gravity = MathHelper.cos(roll);
        float remaining = gravity >= 0.0F ? sand : 1.0F - sand;
        float visibility = MathHelper.clamp((Math.abs(gravity) - 0.65F) / 0.35F, 0.0F, 1.0F)
                * MathHelper.clamp(remaining * 24.0F, 0.0F, 1.0F);
        if (visibility <= 0.004F) return;
        int destination = gravity >= 0.0F ? -1 : 1;
        float length = Math.max(NECK_Y, fillLevel(remaining) - 0.022F);
        stroke(0.0F, -NECK_Y, 0.0F, destination * length, 0.004F, scale, theme, alpha * visibility * 0.5F);
        for (int i = 0; i < 5; i++) {
            float progress = (time * 1.8F + i * 0.2F) % 1.0F;
            float y = destination * progress * progress * length;
            float x = MathHelper.sin(i * 2.4F + time) * 0.003F;
            stroke(x, y - 0.004F, x, y + 0.004F, 0.006F, scale,
                    Fx3D.mix(theme, ColorUtil.getText(), 0.4F), alpha * visibility * 0.85F);
        }
    }

    private void renderOutline(int chamber, float scale, int color, float alpha) {
        for (int i = 0; i < SEGMENTS; i++) {
            float y0 = MathHelper.lerp(i / (float) SEGMENTS, NECK_Y, CAP_Y);
            float y1 = MathHelper.lerp((i + 1.0F) / SEGMENTS, NECK_Y, CAP_Y);
            outline(-halfWidth(y0), chamber * y0, -halfWidth(y1), chamber * y1, scale, color, alpha);
            outline(halfWidth(y0), chamber * y0, halfWidth(y1), chamber * y1, scale, color, alpha);
        }
        outline(-halfWidth(CAP_Y), chamber * CAP_Y, halfWidth(CAP_Y), chamber * CAP_Y, scale, color, alpha);
        outline(-halfWidth(NECK_Y), chamber * NECK_Y, halfWidth(NECK_Y), chamber * NECK_Y, scale, color, alpha * 0.45F);
    }

    private void outline(float x0, float y0, float x1, float y1, float scale, int color, float alpha) {
        stroke(x0, y0, x1, y1, 0.012F, scale, color, alpha * 0.12F);
        stroke(x0, y0, x1, y1, 0.005F, scale, color, alpha * 0.88F);
    }

    private void stroke(float x0, float y0, float x1, float y1, float width, float scale, int color, float alpha) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length < 0.00001F) return;
        float nx = -dy / length * width * 0.5F;
        float ny = dx / length * width * 0.5F;
        emit(x0 + nx, y0 + ny, scale, color, alpha);
        emit(x0 - nx, y0 - ny, scale, color, alpha);
        emit(x1 - nx, y1 - ny, scale, color, alpha);
        emit(x1 + nx, y1 + ny, scale, color, alpha);
    }

    private void strip(int chamber, float y0, float y1, float r0, float r1, float scale, int color, float alpha) {
        emit(-r0, chamber * y0, scale, color, alpha);
        emit(r0, chamber * y0, scale, color, alpha);
        emit(r1, chamber * y1, scale, color, alpha);
        emit(-r1, chamber * y1, scale, color, alpha);
    }

    private void emit(float x, float y, float scale, int color, float alpha) {
        rotation.transformDirection(point.set(x * scale, y * scale, 0.0F));
        Fx3D.vertex(position.x + point.x, position.y + point.y, position.z + point.z,
                0.5F, 0.5F, color, alpha);
    }

    private static float halfWidth(float y) {
        float t = MathHelper.clamp((Math.abs(y) - NECK_Y) / (CAP_Y - NECK_Y), 0.0F, 1.0F);
        return 0.018F + MathHelper.sin(t * MathHelper.PI * 0.76F) * 0.172F;
    }

    private static float innerWidth(float y) {
        return Math.max(0.004F, halfWidth(y) - INSET);
    }

    private static float fillLevel(float amount) {
        amount = MathHelper.clamp(amount, 0.0F, 1.0F);
        for (int i = 1; i < AREA.length; i++) {
            if (amount <= AREA[i]) {
                float t = (amount - AREA[i - 1]) / (AREA[i] - AREA[i - 1]);
                return MathHelper.lerp((i - 1.0F + t) / (AREA.length - 1), NECK_Y, CAP_Y - INSET);
            }
        }
        return CAP_Y - INSET;
    }

    @Override
    protected void clear() {
        positioned = false;
        flipping = false;
        flipQueued = false;
        inverted = false;
        fade = 0.0F;
        flipElapsed = 0.0F;
        flipStart = 0.0F;
        sand = 0.82F;
        roll = 0.0F;
        position = Vec3d.ZERO;
    }
}
