package ru.recoin.implement.features.modules.render.cosmetics.custom;

import lombok.Getter;

@Getter
public enum UserCosmeticType {
    SWORD("Меч", 25.0F, 18.0F),
    MACE("Булава", 25.0F, 18.0F),
    TOTEM("Тотем", 20.0F, 12.0F),
    PLAYER("Модель", 205.0F, 14.0F);

    private final String title;
    private final float previewYaw;
    private final float previewPitch;

    UserCosmeticType(String title, float previewYaw, float previewPitch) {
        this.title = title;
        this.previewYaw = previewYaw;
        this.previewPitch = previewPitch;
    }

    public boolean isWeapon() {
        return this == SWORD || this == MACE;
    }

    public boolean isPlayer() {
        return this == PLAYER;
    }
}
