package ru.recoin.implement.features.modules.render.esp;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Fx3D;

public final class CardsTargetESP extends TargetFx {
    private static final Identifier FRONT = Identifier.of("minecraft", "textures/fx/fx_card_front.png");
    private static final Identifier BACK = Identifier.of("minecraft", "textures/fx/fx_card_back.png");
    private static final int COUNT = 8;
    private static final float CARD_W = 0.28F;
    private static final float CARD_H = 0.4F;
    private final Card[] cards = new Card[COUNT];

    @Override
    protected void onAttach(LivingEntity target) {
        for (int i = 0; i < COUNT; i++) {
            Card c = new Card();
            c.slot = i * MathHelper.TAU / COUNT;
            c.flipSpeed = rand(1.2F, 2.2F) * (random.nextBoolean() ? 1.0F : -1.0F);
            c.flip = rand(0.0F, MathHelper.TAU);
            c.alpha = 1.0F;
            cards[i] = c;
        }
    }

    @Override
    protected void tickAttached(Vec3d center, float height, float width, float dt) {
        float tilt = 0.32F + MathHelper.sin(time * 0.5F) * 0.1F;
        for (Card c : cards) {
            if (c == null) continue;
            float angle = c.slot + time * 0.9F;
            double radius = (width * 0.5 + 0.42) * (0.4F + 0.6F * appear);
            double ox = Math.cos(angle) * radius;
            double oz = Math.sin(angle) * radius;
            c.x = center.x + ox;
            c.y = center.y + height * 0.58 + oz * Math.sin(tilt) + MathHelper.sin(time * 2.0F + c.slot * 3.0F) * 0.05;
            c.z = center.z + oz * Math.cos(tilt);
            c.yaw = -angle + MathHelper.HALF_PI;
            c.flip += c.flipSpeed * dt;
            c.vx = -Math.sin(angle);
            c.vz = Math.cos(angle);
        }
    }

    @Override
    protected void onRelease() {
        for (Card c : cards) {
            if (c == null) continue;
            c.vx = c.vx * 2.4 + Math.cos(c.slot + time * 0.9F) * 2.0;
            c.vz = c.vz * 2.4 + Math.sin(c.slot + time * 0.9F) * 2.0;
            c.vy = rand(1.0F, 2.2F);
            c.flipSpeed *= 4.0F;
        }
    }

    @Override
    protected boolean tickReleased(float dt) {
        boolean alive = false;
        for (Card c : cards) {
            if (c == null) continue;
            c.vy -= 3.5F * dt;
            c.x += c.vx * dt;
            c.y += c.vy * dt;
            c.z += c.vz * dt;
            c.flip += c.flipSpeed * dt;
            c.alpha = Math.max(0.0F, c.alpha - dt * 0.85F);
            alive |= c.alpha > 0.0F;
        }
        return alive;
    }

    private Matrix4f cardMatrix(Card c) {
        return Fx3D.at(c.x, c.y, c.z).rotateY(c.yaw + c.flip).rotateZ(MathHelper.sin(c.flip * 0.5F) * 0.25F);
    }

    @Override
    protected void render(MatrixStack matrices) {
        int theme = ColorUtil.getClientColor();
        if (Fx3D.begin(matrices, Fx3D.GLOW, true, true)) {
            for (Card c : cards) {
                if (c == null) continue;
                Fx3D.billboard(c.x, c.y, c.z, CARD_W * 2.2F, CARD_H * 2.0F, 0.0F, theme, 0.18F * c.alpha);
            }
            Fx3D.end();
        }
        if (Fx3D.begin(matrices, FRONT, false, true)) {
            Fx3D.cull(true);
            for (Card c : cards) {
                if (c != null) Fx3D.quad(cardMatrix(c), CARD_W, CARD_H, 0.0F, 0.0F, 1.0F, 1.0F, 0xFFFFFFFF, c.alpha);
            }
            Fx3D.end();
        }
        if (Fx3D.begin(matrices, BACK, false, true)) {
            Fx3D.cull(true);
            for (Card c : cards) {
                if (c != null) Fx3D.quadBack(cardMatrix(c), CARD_W, CARD_H, 0.0F, 0.0F, 1.0F, 1.0F, 0xFFFFFFFF, c.alpha);
            }
            Fx3D.end();
        }
    }

    @Override
    protected void clear() {
        for (int i = 0; i < COUNT; i++) cards[i] = null;
    }

    private static final class Card {
        double x, y, z, vx, vy, vz;
        float slot, yaw, flip, flipSpeed, alpha;
    }
}
