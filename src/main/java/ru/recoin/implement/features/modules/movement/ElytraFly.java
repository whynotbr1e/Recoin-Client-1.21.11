package ru.recoin.implement.features.modules.movement;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.player.TickEvent;

public class ElytraFly extends Module {
    private transient boolean disableNextTick;

    public ElytraFly() {
        super("ElytraFly", ModuleCategory.MOVEMENT);
    }

    @Override
    public void activate() {
        disableNextTick = false;
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("ElytraFly работает только с протоколом 1.17.1 через ViaFabric"), false);
            if (!mc.player.isOnGround()) {
                mc.player.sendMessage(Text.literal("ElytraFly работает только при включении на земле"), false);
                disableNextTick = true;
            }
        }
        super.activate();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (disableNextTick) {
            disableNextTick = false;
            setState(false);
            return;
        }
        if (mc.player == null || mc.world == null || mc.getNetworkHandler() == null
                || !mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) return;
        mc.player.setPitch(MathHelper.clamp(mc.player.getPitch(), -30.0F, 30.0F));
        if (mc.player.isOnGround()) {
            mc.player.jump();
        } else {
            if (!mc.player.isGliding()) {
                mc.player.startGliding();
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
            }
            if (mc.player.isGliding()) {
                double yaw = Math.toRadians(mc.player.getYaw());
                mc.player.setVelocity(-Math.sin(yaw) * 0.08, mc.player.age % 2 == 0 ? 0.29 : 0.301, Math.cos(yaw) * 0.08);
            }
        }
    }
}
