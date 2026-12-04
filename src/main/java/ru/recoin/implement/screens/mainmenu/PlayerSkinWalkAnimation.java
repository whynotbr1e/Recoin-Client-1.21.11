package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.render.entity.model.PlayerEntityModel;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public final class PlayerSkinWalkAnimation {
    private static final Set<PlayerEntityModel> MODELS =
            Collections.newSetFromMap(new WeakHashMap<>());

    private PlayerSkinWalkAnimation() {
    }

    public static void register(PlayerEntityModel model) {
        MODELS.add(model);
    }

    public static void applyIfRegistered(PlayerEntityModel model) {
        if (!MODELS.contains(model)) return;

        float phase = System.currentTimeMillis() / 155.0F;
        float swing = (float) Math.sin(phase) * 1.08F;
        model.rightArm.pitch = swing;
        model.leftArm.pitch = -swing;
        model.rightLeg.pitch = -swing;
        model.leftLeg.pitch = swing;
        model.rightArm.roll = 0.035F;
        model.leftArm.roll = -0.035F;
        model.body.roll = swing * 0.025F;
        model.head.yaw = swing * 0.055F;
        model.hat.yaw = model.head.yaw;

        model.rightSleeve.pitch = model.rightArm.pitch;
        model.rightSleeve.roll = model.rightArm.roll;
        model.leftSleeve.pitch = model.leftArm.pitch;
        model.leftSleeve.roll = model.leftArm.roll;
        model.rightPants.pitch = model.rightLeg.pitch;
        model.leftPants.pitch = model.leftLeg.pitch;
        model.jacket.roll = model.body.roll;
    }
}
