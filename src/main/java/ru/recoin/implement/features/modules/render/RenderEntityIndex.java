package ru.recoin.implement.features.modules.render;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;

import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.world.entity.EntityLike;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

/** Ordered membership only. Positions, equipment and visibility always come from live entities.
 * Populate only requested groups. A mutation invalidates only snapshots it actually changes. */
public final class RenderEntityIndex {
    public interface Source {
        RenderEntityIndex recoin$snapshot();
    }

    private final Iterable<? extends EntityLike> entities;
    private final List<Group<?>> active = new ArrayList<>(10);

    final Iterable<Entity> targets = new Group<>(Entity.class, e -> e instanceof LivingEntity || e instanceof ItemEntity);
    final Iterable<Entity> hudTargets = new Group<>(Entity.class,
            e -> e instanceof LivingEntity || e instanceof ItemEntity || e instanceof TntEntity);
    private final Iterable<Entity> itemsAndTnt = new Group<>(Entity.class, e -> e instanceof ItemEntity || e instanceof TntEntity);
    private final Iterable<Entity> livingAndTnt = new Group<>(Entity.class, e -> e instanceof LivingEntity || e instanceof TntEntity);
    private final Iterable<TntEntity> tnt = new Group<>(TntEntity.class, e -> true);
    final Iterable<Entity> trajectories = new Group<>(Entity.class, e -> e instanceof ItemEntity || projectile(e));
    final Iterable<ItemEntity> items = new Group<>(ItemEntity.class, e -> true);
    final Iterable<LivingEntity> living = new Group<>(LivingEntity.class, e -> true);
    final Iterable<Entity> projectiles = new Group<>(Entity.class, RenderEntityIndex::projectile);
    final Iterable<Entity> labels = new Group<>(Entity.class, e -> e instanceof ArmorStandEntity || e instanceof TextDisplayEntity);

    private static boolean projectile(Entity e) {
        return e instanceof PersistentProjectileEntity || e instanceof ThrownItemEntity;
    }

    Iterable<? extends Entity> select(boolean includeItems, boolean includeLiving) {
        if (!includeItems) return living;
        return includeLiving ? targets : items;
    }

    // Keep vanilla encounter order on equal distances. Concatenating groups would
    // draw TNT after items even when it appeared first in the world.
    Iterable<? extends Entity> tagTargets(boolean includeItems, boolean includeLiving, boolean includeTnt) {
        if (!includeTnt) return includeItems || includeLiving ? select(includeItems, includeLiving) : List.of();
        if (!includeLiving) return includeItems ? itemsAndTnt : tnt;
        return includeItems ? hudTargets : livingAndTnt;
    }

    static RenderEntityIndex of(ClientWorld world) {
        return ((Source) world).recoin$snapshot();
    }

    public RenderEntityIndex(Iterable<? extends EntityLike> entities) {
        this.entities = entities;
    }

    public void added(EntityLike entity) {
        for (int i = 0; i < active.size(); i++) active.get(i).add(entity);
    }

    public void removed(int id) {
        for (int i = 0; i < active.size(); i++) active.get(i).remove(id);
    }

    private final class Group<T extends Entity> implements Iterable<T> {
        private final Class<T> type;
        private final Predicate<T> filter;
        private Int2ObjectLinkedOpenHashMap<T> members;
        private List<T> snapshot;

        Group(Class<T> type, Predicate<T> filter) {
            this.type = type;
            this.filter = filter;
        }

        void add(EntityLike candidate) {
            if (!type.isInstance(candidate)) return;
            T entity = type.cast(candidate);
            if (!filter.test(entity)) return;
            members.put(entity.getId(), entity);
            snapshot = null;
        }

        void remove(int id) {
            if (members.remove(id) != null) snapshot = null;
        }

        @Override public Iterator<T> iterator() {
            if (members == null) {
                members = new Int2ObjectLinkedOpenHashMap<>();
                for (EntityLike entity : entities) add(entity);
                active.add(this);
            }
            // A nested event may change the world while a consumer is still iterating.
            if (snapshot == null) {
                List<T> copy = new ArrayList<>(members.size());
                for (T member : members.values()) copy.add(member);
                snapshot = copy;
            }
            return snapshot.iterator();
        }
    }
}
