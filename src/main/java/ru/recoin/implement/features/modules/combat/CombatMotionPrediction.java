package ru.recoin.implement.features.modules.combat;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.QuickImports;

final class CombatMotionPrediction implements QuickImports {
    private CombatMotionPrediction() { }

    static Vec3d[] path(LivingEntity entity, int ticks) {
        Vec3d[] positions = new Vec3d[ticks + 1];
        positions[0] = entity.getEntityPos();
        Vec3d velocity = entity.getVelocity();
        Vec3d observed = positions[0].subtract(entity.getLerpedPos(0.0F));
        if (entity != mc.player && observed.lengthSquared() > 0.0001D && observed.lengthSquared() < 4.0D) {
            velocity = entity.hurtTime > 0 && velocity.lengthSquared() > observed.lengthSquared() * 1.5D
                    ? velocity : observed;
        }
        if (velocity.lengthSquared() > 4.0D) velocity = velocity.normalize().multiply(2.0D);
        Box box = entity.getBoundingBox();
        for (int i = 1; i <= ticks; i++) {
            double dy = clip(entity, box, new Vec3d(0, velocity.y, 0)).y;
            box = box.offset(0, dy, 0);
            double dx = clip(entity, box, new Vec3d(velocity.x, 0, 0)).x;
            box = box.offset(dx, 0, 0);
            double dz = clip(entity, box, new Vec3d(0, 0, velocity.z)).z;
            box = box.offset(0, 0, dz);
            positions[i] = positions[i - 1].add(dx, dy, dz);
            boolean grounded = !mc.world.isSpaceEmpty(entity, box.offset(0, -0.04D, 0));
            boolean floating = entity.isGliding() || entity.hasNoGravity();
            double drag = entity.isTouchingWater() ? 0.8D
                    : (grounded && entity.hurtTime == 0 || floating) ? 1.0D : grounded ? 0.6D : 0.91D;
            double gravity = floating ? 0 : entity.isTouchingWater() ? 0.02D : 0.08D;
            velocity = new Vec3d(dx * drag,
                    grounded && dy <= 0 ? 0 : (dy - gravity) * (floating ? 1.0D : 0.98D), dz * drag);
        }
        return positions;
    }

    static Vec3d at(Vec3d[] path, double tick) {
        double time = MathHelper.clamp(tick, 0, path.length - 1);
        int index = (int) time;
        return path[index].lerp(path[Math.min(index + 1, path.length - 1)], time - index);
    }

    private static Vec3d clip(LivingEntity entity, Box box, Vec3d movement) {
        if (movement.lengthSquared() < 1.0E-10D || mc.world.isSpaceEmpty(entity, box.stretch(movement))) return movement;
        double low = 0;
        double high = 1;
        for (int i = 0; i < 8; i++) {
            double middle = (low + high) * 0.5D;
            if (mc.world.isSpaceEmpty(entity, box.stretch(movement.multiply(middle)))) low = middle;
            else high = middle;
        }
        return movement.multiply(low);
    }
}
