package ru.recoin.implement.features.modules.combat;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.event.GameEvent;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.AttackEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class CrystalOptimizer extends Module {
    private final Map<Integer, Pending> pending = new ConcurrentHashMap<>();
    private int lastAge = -1;

    public CrystalOptimizer() {
        super("CrystalOptimizer", "Crystal Optimizer", ModuleCategory.COMBAT);
    }

    @Override
    public void deactivate() {
        pending.clear();
        lastAge = -1;
        super.deactivate();
    }

    @EventHandler
    public void onPacket(PacketEvent e) {
        if (!e.isReceive() || !(e.getPacket() instanceof EntitiesDestroyS2CPacket packet)) return;
        IntList ids = packet.getEntityIds();
        for (int i = 0; i < ids.size(); i++) {
            Pending entry = pending.get(ids.getInt(i));
            if (entry != null) entry.confirmed = true;
        }
    }

    @EventHandler
    public void onAttack(AttackEvent e) {
        if (e.isPre() || mc.player == null || mc.world == null) return;
        if (!(e.getEntity() instanceof EndCrystalEntity crystal) || crystal.isRemoved() || !canDamage(mc.player)) return;
        crystal.remove(Entity.RemovalReason.KILLED);
        crystal.emitGameEvent(GameEvent.ENTITY_DIE);
        clearCrosshair(crystal);
        int delay = MathHelper.clamp(pingTicks() + 4, 6, 30);
        pending.put(crystal.getId(), new Pending(crystal, mc.player.age + delay));
    }

    @EventHandler
    public void onTick(TickEvent e) {
        if (mc.player == null || mc.world == null) {
            pending.clear();
            return;
        }
        int age = mc.player.age;
        if (age < lastAge) pending.clear();
        lastAge = age;
        Iterator<Pending> iterator = pending.values().iterator();
        while (iterator.hasNext()) {
            Pending entry = iterator.next();
            if (entry.confirmed) {
                iterator.remove();
            } else if (age >= entry.restoreAt) {
                restore(entry.crystal);
                iterator.remove();
            }
        }
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        pending.clear();
        lastAge = -1;
    }

    private void clearCrosshair(EndCrystalEntity crystal) {
        if (mc.player != null && mc.crosshairTarget != null && mc.targetedEntity == crystal) {
            mc.crosshairTarget = mc.player.raycast(mc.player.getBlockInteractionRange(), 1.0F, false);
            mc.targetedEntity = null;
        }
    }

    private void restore(EndCrystalEntity crystal) {
        if (mc.world != null && mc.world.getEntityById(crystal.getId()) == null) {
            crystal.unsetRemoved();
            mc.world.addEntity(crystal);
        }
    }

    private boolean canDamage(ClientPlayerEntity player) {
        double damage = player.getAttributeBaseValue(EntityAttributes.ATTACK_DAMAGE) + weaponDamage(player.getMainHandStack());
        StatusEffectInstance strength = player.getStatusEffect(StatusEffects.STRENGTH);
        if (strength != null) damage += 3.0 * (strength.getAmplifier() + 1);
        StatusEffectInstance weakness = player.getStatusEffect(StatusEffects.WEAKNESS);
        if (weakness != null) damage -= 4.0 * (weakness.getAmplifier() + 1);
        return damage > 0.0;
    }

    private double weaponDamage(ItemStack stack) {
        AttributeModifiersComponent modifiers = stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
        if (modifiers == null) return 0.0;
        double damage = 0.0;
        for (AttributeModifiersComponent.Entry entry : modifiers.modifiers()) {
            if (entry.attribute().value() == EntityAttributes.ATTACK_DAMAGE.value()) damage += entry.modifier().value();
        }
        return damage;
    }

    private int pingTicks() {
        if (mc.isInSingleplayer() || mc.getNetworkHandler() == null || mc.player == null) return 0;
        PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return entry == null ? 0 : entry.getLatency() / 50;
    }

    private static final class Pending {
        private final EndCrystalEntity crystal;
        private final int restoreAt;
        private volatile boolean confirmed;

        private Pending(EndCrystalEntity crystal, int restoreAt) {
            this.crystal = crystal;
            this.restoreAt = restoreAt;
        }
    }
}
