package ru.recoin.implement.events.player;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.events.callables.EventCancellable;

public class AttackEvent extends EventCancellable {
    private final Entity entity;
    private final boolean pre;
    private final Vec3d hitPos;

    public AttackEvent(Entity entity) {
        this(entity, true, resolveHitPos(entity));
    }

    public AttackEvent(Entity entity, boolean pre) {
        this(entity, pre, resolveHitPos(entity));
    }

    public AttackEvent(Entity entity, boolean pre, Vec3d hitPos) {
        this.entity = entity;
        this.pre = pre;
        this.hitPos = hitPos;
    }

    public Entity getEntity() {
        return entity;
    }

    public Entity getTarget() {
        return entity;
    }

    public boolean isPre() {
        return pre;
    }

    public Vec3d getHitPos() {
        return hitPos;
    }

    private static Vec3d resolveHitPos(Entity entity) {
        if (entity == null) {
            return null;
        }

        HitResult hitResult = MinecraftClient.getInstance().crosshairTarget;
        if (hitResult instanceof EntityHitResult entityHit && entityHit.getEntity() == entity) {
            return entityHit.getPos();
        }

        return entity.getEntityPos().add(0, entity.getHeight() / 2.0, 0);
    }
}
