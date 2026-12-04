package ru.recoin.common.util.render.itemphysics;

import net.minecraft.entity.ItemEntity;

public interface ItemPhysicsState {
    float recoin$getPitch();

    float recoin$getYaw();

    boolean recoin$skipRendering();

    boolean recoin$hasAdditionalOffset();

    boolean recoin$isBlock();

    void recoin$extractPhysics(ItemEntity entity);
}
