package ru.recoin.implement.features.modules.combat;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.player.AttackEvent;

public final class PacketCriticals extends Module {
    private transient int lastAttackAge = -1;
    private final ru.recoin.api.feature.module.setting.implement.SelectSetting mode =
            new ru.recoin.api.feature.module.setting.implement.SelectSetting("Mode", "Critical hit mode")
                    .value("Reallyworld", "Grim old", "Post").selected("Reallyworld");

    public static PacketCriticals getInstance() {
        return ru.recoin.common.util.other.Instance.get(PacketCriticals.class);
    }

    public static boolean isPostMode() {
        PacketCriticals criticals = getInstance();
        if (criticals == null || !criticals.isState() || !criticals.mode.isSelected("Post")) return false;
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        return player != null && !player.getMainHandStack().isOf(net.minecraft.item.Items.MACE)
                && !player.getOffHandStack().isOf(net.minecraft.item.Items.MACE);
    }

    public PacketCriticals() {
        super("PacketCriticals", "Packet Criticals", ModuleCategory.COMBAT);
        setup(mode);
    }

    @EventHandler
    public void onAttack(AttackEvent event) {
        if (mode.isSelected("Post")) return;
        if (mode.isSelected("Grim old")) {
            if (!event.isPre() || event.isCancelled() || mc.player == null || mc.world == null) return;
            var aura = Aura.getInstance();
            boolean mineblaze = mc.getCurrentServerEntry() != null
                    && mc.getCurrentServerEntry().address.contains("mineblaze");
            if (aura.getTarget() == null || event.getEntity() != aura.getTarget()
                    || mc.player.isTouchingWater() || (!mineblaze && (mc.player.isOnGround() || mc.player.isGliding()))) return;
            mc.player.fallDistance = 0.01F;
            var accessor = (ru.recoin.mixins.ClientPlayerEntityRotationAccessor) mc.player;
            mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.Full(mc.player.getX(),
                    mc.player.getY() - 1.0E-6D, mc.player.getZ(), accessor.recoin$getLastYaw(),
                    accessor.recoin$getLastPitch(), false, false));
            return;
        }
        if (!event.isPre() || mc.player == null || mc.world == null
                || !(event.getEntity() instanceof LivingEntity target) || !target.isAlive()
                || lastAttackAge == mc.player.age
                || mc.player.getAttackCooldownProgress(0.5F) < 0.9F
                || mc.player.isSprinting() || mc.player.isTouchingWater() || mc.player.isInLava()
                || mc.player.isClimbing() || mc.player.isGliding() || mc.player.hasVehicle()
                || mc.player.getAbilities().flying) return;

        boolean web = mc.world.getBlockState(mc.player.getBlockPos()).isOf(Blocks.COBWEB)
                || mc.world.getBlockState(mc.player.getBlockPos().up()).isOf(Blocks.COBWEB);
        boolean slowFalling = mc.player.hasStatusEffect(StatusEffects.SLOW_FALLING);
        if ((!web && !slowFalling) || (!mc.player.isOnGround() && mc.player.fallDistance > 0.0F)
                || !mc.player.canInteractWithEntity(target, 0.0D)) return;

        double offset = web ? 0.003D : 0.001D;
        Vec3d pos = mc.player.getEntityPos();
        if (!mc.world.isSpaceEmpty(mc.player, mc.player.getBoundingBox().offset(0.0D, offset, 0.0D))) return;
        lastAttackAge = mc.player.age;
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                pos.x, pos.y + offset, pos.z, false, mc.player.horizontalCollision));
        mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
                pos.x, pos.y, pos.z, false, mc.player.horizontalCollision));
    }
}
