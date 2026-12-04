package ru.recoin.mixins;

import net.minecraft.client.gui.widget.PlayerSkinWidget;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerSkinWidget.class)
public interface PlayerSkinWidgetAccessor {
    @Accessor("wideModel")
    PlayerEntityModel recoin$getWideModel();

    @Accessor("slimModel")
    PlayerEntityModel recoin$getSlimModel();

    @Accessor("yRotation")
    float recoin$getYRotation();

    @Accessor("yRotation")
    void recoin$setYRotation(float rotation);
}
