package ru.recoin.implement.features.modules.player;

import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.implement.events.player.TickEvent;

import java.util.Comparator;

public class AutoFish extends Module {
    private int delay;

    public AutoFish() {
        super("AutoFish", "Auto Fish", ModuleCategory.PLAYER);
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null) return;
        if (delay > 0) {
            delay--;
            return;
        }

        Hand rodHand = mc.player.getMainHandStack().isOf(Items.FISHING_ROD) ? Hand.MAIN_HAND
                : mc.player.getOffHandStack().isOf(Items.FISHING_ROD) ? Hand.OFF_HAND : null;
        if (rodHand == null) return;

        FishingBobberEntity bobber = mc.world.getEntitiesByClass(FishingBobberEntity.class,
                        mc.player.getBoundingBox().expand(64.0D), entity -> entity.getOwner() == mc.player)
                .stream().min(Comparator.comparingDouble(mc.player::squaredDistanceTo)).orElse(null);

        if (bobber == null) {
            use(rodHand);
            delay = 12;
            return;
        }

        if (bobber.getVelocity().y < -0.075D && bobber.getVelocity().horizontalLengthSquared() < 0.12D) {
            use(rodHand);
            delay = 16;
        }
    }

    private void use(Hand hand) {
        mc.interactionManager.interactItem(mc.player, hand);
        mc.player.swingHand(hand);
    }
}
