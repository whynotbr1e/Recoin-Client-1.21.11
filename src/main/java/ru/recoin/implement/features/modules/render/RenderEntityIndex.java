package ru.recoin.implement.features.modules.render;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;

import ru.recoin.api.event.EventManager;
import ru.recoin.api.event.events.Event;

import java.util.ArrayList;
import java.util.List;

/** Render-thread lists in world iteration order. Never reuse a snapshot across event dispatches. */
public final class RenderEntityIndex {
    public static final RenderEntityIndex HUD = new RenderEntityIndex(false);
    public static final RenderEntityIndex WORLD = new RenderEntityIndex(true);

    private final boolean worldPass;
    private ClientWorld source;
    private boolean dispatching;
    final List<Entity> targets = new ArrayList<>();
    final List<Entity> trajectories = new ArrayList<>();
    final List<ItemEntity> items = new ArrayList<>();

    private RenderEntityIndex(boolean worldPass) {
        this.worldPass = worldPass;
    }

    public void dispatch(Event event) {
        boolean previous = dispatching;
        dispatching = true;
        try {
            EventManager.callEvent(event);
        } finally {
            dispatching = previous;
            if (!previous) clear();
        }
    }

    Iterable<Entity> collisionTargets(ClientWorld world) {
        return dispatching ? forWorld(world).targets : world.getEntities();
    }

    RenderEntityIndex forWorld(ClientWorld world) {
        if (source == world) return this;
        clear();
        for (Entity entity : world.getEntities()) {
            if (entity instanceof ItemEntity item) {
                targets.add(item);
                if (worldPass) trajectories.add(item);
                else items.add(item);
            } else if (entity instanceof LivingEntity) {
                targets.add(entity);
            } else if (worldPass) {
                if (entity instanceof PersistentProjectileEntity || entity instanceof ThrownItemEntity) {
                    trajectories.add(entity);
                }
            } else if (entity instanceof TntEntity) {
                targets.add(entity);
            }
        }
        source = world;
        return this;
    }

    private void clear() {
        source = null;
        targets.clear();
        trajectories.clear();
        items.clear();
    }
}
