package ru.recoin.mixins;

import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import ru.recoin.common.util.render.itemphysics.ItemPhysicsRenderer;
import ru.recoin.common.util.render.itemphysics.ItemPhysicsState;
import ru.recoin.implement.features.modules.render.ItemPhysics;

@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements ItemPhysicsState {
    @Unique
    private float recoin$pitch;
    @Unique
    private float recoin$yaw;
    @Unique
    private boolean recoin$skip = true;
    @Unique
    private boolean recoin$additionalOffset;
    @Unique
    private boolean recoin$block;

    @Override
    public float recoin$getPitch() {
        return recoin$pitch;
    }

    @Override
    public float recoin$getYaw() {
        return recoin$yaw;
    }

    @Override
    public boolean recoin$skipRendering() {
        return recoin$skip;
    }

    @Override
    public boolean recoin$hasAdditionalOffset() {
        return recoin$additionalOffset;
    }

    @Override
    public boolean recoin$isBlock() {
        return recoin$block;
    }

    @Override
    public void recoin$extractPhysics(ItemEntity entity) {
        if (!ItemPhysics.active()) {
            recoin$skip = true;
            return;
        }
        ItemEntityRenderState state = (ItemEntityRenderState) (Object) this;
        recoin$block = state.itemRenderState.isSideLit();
        ItemPhysicsRenderer.update(entity, state);
        recoin$skip = false;
        recoin$additionalOffset = ItemPhysicsRenderer.slowsDown(entity);
        recoin$pitch = entity.getPitch();
        recoin$yaw = entity.getYaw();
    }
}
