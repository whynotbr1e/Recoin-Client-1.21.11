package ru.recoin.implement.features.modules.combat;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.EntitySpawnEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.HashMap;
import java.util.Map;

public class AutoExplosion extends Module {
    private final BooleanSetting saveSelf = new BooleanSetting("Save Self", "Do not explode a crystal below your feet").setValue(false);
    private final BooleanSetting saveFriend = new BooleanSetting("Save Friend", "Do not explode a crystal below a friend").setValue(false);
    private final BooleanSetting saveResources = new BooleanSetting("Save Resources", "Do not explode close to dropped items").setValue(false);
    private final Map<BlockPos, Integer> pendingObsidian = new HashMap<>();
    private final Map<BlockPos, Integer> ownCrystals = new HashMap<>();
    private EndCrystalEntity pendingAttack;

    public AutoExplosion() {
        super("AutoExplosion", "Auto Explosion", ModuleCategory.COMBAT);
        setup(saveSelf, saveFriend, saveResources);
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!event.isSend() || mc.player == null || mc.world == null
                || !(event.getPacket() instanceof PlayerInteractBlockC2SPacket packet)) return;
        Hand hand = packet.getHand();
        if (mc.player.getStackInHand(hand).isOf(Items.OBSIDIAN)) {
            BlockHitResult hit = packet.getBlockHitResult();
            pendingObsidian.put(hit.getBlockPos().offset(hit.getSide()), mc.player.age);
        } else if (mc.player.getStackInHand(hand).isOf(Items.END_CRYSTAL)) {
            ownCrystals.put(packet.getBlockHitResult().getBlockPos().up(), mc.player.age);
        }
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            reset();
            return;
        }
        int age = mc.player.age;
        pendingObsidian.entrySet().removeIf(entry -> age - entry.getValue() > 12);
        ownCrystals.entrySet().removeIf(entry -> age - entry.getValue() > 25);
        if (pendingAttack != null) {
            EndCrystalEntity crystal = pendingAttack;
            pendingAttack = null;
            if (crystal.isAlive() && mc.player.getEyePos().squaredDistanceTo(crystal.getBoundingBox().getCenter()) < 9
                    && safe(crystal.getBlockPos())) {
                mc.interactionManager.attackEntity(mc.player, crystal);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        }
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (mc.player.getInventory().getStack(i).isOf(Items.END_CRYSTAL)) { slot = i; break; }
        }
        if (slot < 0) return;
        for (BlockPos pos : pendingObsidian.keySet().toArray(BlockPos[]::new)) {
            if (!mc.world.getBlockState(pos).isOf(Blocks.OBSIDIAN)) continue;
            pendingObsidian.remove(pos);
            if (!safe(pos) || mc.player.squaredDistanceTo(Vec3d.ofCenter(pos)) > 20.25
                    || !mc.world.getBlockState(pos.up()).isAir()) continue;
            int previous = mc.player.getInventory().getSelectedSlot();
            try {
                mc.player.getInventory().setSelectedSlot(slot);
                Vec3d hit = Vec3d.ofCenter(pos).add(0, 0.5, 0);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                        new BlockHitResult(hit, Direction.UP, pos, false));
                mc.player.swingHand(Hand.MAIN_HAND);
                ownCrystals.put(pos.up(), age);
            } finally {
                mc.player.getInventory().setSelectedSlot(previous);
            }
            break;
        }
    }

    @EventHandler
    public void onSpawn(EntitySpawnEvent event) {
        if (mc.player == null || !(event.getEntity() instanceof EndCrystalEntity crystal)) return;
        if (ownCrystals.remove(crystal.getBlockPos()) != null) pendingAttack = crystal;
    }

    private boolean safe(BlockPos pos) {
        if (saveSelf.isValue() && mc.player.getY() > pos.getY()) return false;
        for (Entity entity : mc.world.getEntities()) {
            if (saveResources.isValue() && entity instanceof ItemEntity
                    && Math.abs(entity.getX() - pos.getX()) < 4
                    && Math.abs(entity.getY() - pos.getY()) < 2
                    && Math.abs(entity.getZ() - pos.getZ()) < 4) return false;
            if (saveFriend.isValue() && entity instanceof PlayerEntity player && FriendUtils.isFriend(player)
                    && player.getY() > pos.getY()) return false;
        }
        return true;
    }

    private void reset() {
        pendingObsidian.clear();
        ownCrystals.clear();
        pendingAttack = null;
    }

    @Override
    public void deactivate() {
        reset();
        super.deactivate();
    }
}
