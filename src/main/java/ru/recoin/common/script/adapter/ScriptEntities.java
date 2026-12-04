package ru.recoin.common.script.adapter;

import hex.script.api.Entities;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.implement.features.modules.combat.Aura;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ScriptEntities {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final Int2ObjectLinkedOpenHashMap<Cached> names = new Int2ObjectLinkedOpenHashMap<>();
    private final Entities entities = new Entities(this::number, this::flag, this::text, this::styled, this::item, this::list, this::interpolate);

    public Entities entities() {
        return entities;
    }

    public hex.script.api.Entity of(Entity entity) {
        return entity == null ? null : entities.of(entity.getId());
    }

    public static Entity resolve(Object value) {
        if (value instanceof Entity entity) return entity;
        if (value instanceof hex.script.api.Entity entity && mc.world != null) return mc.world.getEntityById(entity.id());
        return null;
    }

    public static Entity target() {
        try {
            return Aura.getInstance() == null ? null : Aura.getInstance().getTarget();
        } catch (Throwable e) {
            return null;
        }
    }

    private Entity get(int id) {
        return mc.world == null ? null : mc.world.getEntityById(id);
    }

    private boolean flag(int id, int query) {
        Entity entity = get(id);
        if (entity == null) return false;
        return switch (query) {
            case 1 -> entity.isAlive();
            case 2 -> entity instanceof PlayerEntity;
            case 3 -> entity instanceof LivingEntity;
            case 4 -> entity == mc.player;
            case 5 -> entity.isSneaking();
            case 6 -> entity.isSprinting();
            case 7 -> entity.isOnGround();
            case 8 -> entity.isInvisible();
            case 9 -> entity instanceof PlayerEntity && FriendUtils.isFriend(entity);
            case 10 -> entity.isTouchingWater();
            case 11 -> entity instanceof LivingEntity living && living.isGliding();
            default -> true;
        };
    }

    private double number(int id, int query) {
        Entity entity = get(id);
        if (entity == null) return 0.0;
        return switch (query) {
            case 1 -> entity.getY();
            case 2 -> entity.getZ();
            case 3 -> entity.getYaw();
            case 4 -> entity.getPitch();
            case 5 -> entity instanceof LivingEntity living ? living.getHealth() : 0.0;
            case 6 -> entity instanceof LivingEntity living ? living.getMaxHealth() : 0.0;
            case 7 -> entity instanceof LivingEntity living ? living.getAbsorptionAmount() : 0.0;
            case 8 -> entity.getWidth();
            case 9 -> entity.getHeight();
            case 10 -> mc.player == null ? 0.0 : mc.player.distanceTo(entity);
            case 11 -> entity.getVelocity().x;
            case 12 -> entity.getVelocity().y;
            case 13 -> entity.getVelocity().z;
            case 14 -> entity instanceof LivingEntity living ? living.hurtTime : 0.0;
            default -> entity.getX();
        };
    }

    private double[] interpolate(int id, float delta) {
        Entity entity = get(id);
        if (entity == null) return null;
        return new double[]{
                entity.lastX + (entity.getX() - entity.lastX) * delta,
                entity.lastY + (entity.getY() - entity.lastY) * delta,
                entity.lastZ + (entity.getZ() - entity.lastZ) * delta
        };
    }

    private hex.script.api.Item item(int id, int slot) {
        if (!(get(id) instanceof LivingEntity living)) return new hex.script.api.Item();
        ItemStack stack = switch (slot) {
            case -2 -> living.getOffHandStack();
            case -1 -> living.getMainHandStack();
            default -> slot >= 0 && slot < ARMOR.length ? living.getEquippedStack(ARMOR[slot]) : ItemStack.EMPTY;
        };
        return ScriptItems.of(stack);
    }

    private String text(int id, int query) {
        Entity entity = get(id);
        if (entity == null) return "";
        return switch (query) {
            case 1 -> String.valueOf(Registries.ENTITY_TYPE.getId(entity.getType()));
            case 2 -> entity instanceof AbstractClientPlayerEntity player ? String.valueOf(player.getSkin().body().texturePath()) : "";
            case 3 -> entity.getUuidAsString();
            default -> entity.getName().getString();
        };
    }

    private hex.script.api.Text styled(int id, int query) {
        Entity entity = get(id);
        if (entity == null) return hex.script.api.Text.empty();
        long tick = entity.getEntityWorld().getTime();
        Cached cached = names.getAndMoveToFirst(id);
        if (cached != null && cached.tick == tick) return cached.text;
        Text display = entity.getDisplayName();
        if (cached == null) {
            cached = new Cached();
            names.putAndMoveToFirst(id, cached);
            if (names.size() > 64) names.removeLast();
        }
        if (cached.text == null || cached.source != display) {
            cached.text = ScriptTexts.toScript(display);
            cached.source = display;
        }
        cached.tick = tick;
        return cached.text;
    }

    private int[] list(int kind, double radius) {
        if (mc.world == null || mc.player == null) return new int[0];
        if (kind == 3) return single(target());
        if (kind == 4) return mc.crosshairTarget instanceof EntityHitResult hit ? single(hit.getEntity()) : new int[0];
        double squared = radius * radius;
        List<Entity> found = new ArrayList<>();
        for (Entity entity : mc.world.getEntities()) {
            if (entity == mc.player || mc.player.squaredDistanceTo(entity) > squared) continue;
            if (kind == 1 && !(entity instanceof PlayerEntity)) continue;
            if (kind == 2 && !(entity instanceof LivingEntity)) continue;
            found.add(entity);
        }
        found.sort(Comparator.comparingDouble(mc.player::squaredDistanceTo));
        int[] ids = new int[found.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = found.get(i).getId();
        return ids;
    }

    private int[] single(Entity entity) {
        return entity == null ? new int[0] : new int[]{entity.getId()};
    }

    private static final class Cached {
        hex.script.api.Text text;
        Text source;
        long tick = Long.MIN_VALUE;
    }
}
