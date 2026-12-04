package ru.recoin.implement.features.modules.render.cosmetics.custom;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;

public enum UserBone {
    HEAD("Голова", 0.0F, 0.0F, 0.0F),
    BODY("Тело", 0.0F, 0.0F, 0.0F),
    RIGHT_ARM("Правая рука", -5.0F, 2.0F, 0.0F),
    LEFT_ARM("Левая рука", 5.0F, 2.0F, 0.0F),
    RIGHT_LEG("Правая нога", -1.9F, 12.0F, 0.0F),
    LEFT_LEG("Левая нога", 1.9F, 12.0F, 0.0F);

    public final String title;
    public final float pivotX;
    public final float pivotY;
    public final float pivotZ;

    UserBone(String title, float pivotX, float pivotY, float pivotZ) {
        this.title = title;
        this.pivotX = pivotX;
        this.pivotY = pivotY;
        this.pivotZ = pivotZ;
    }

    public ModelPart part(PlayerEntityModel model) {
        return switch (this) {
            case HEAD -> model.head;
            case BODY -> model.body;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
        };
    }

    public UserBone next() {
        UserBone[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
