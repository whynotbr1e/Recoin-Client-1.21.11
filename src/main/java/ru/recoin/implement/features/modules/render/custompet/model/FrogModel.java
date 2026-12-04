package ru.recoin.implement.features.modules.render.custompet.model;
import net.minecraft.util.Identifier;
import ru.recoin.api.mods.geckolib.model.GeoModel;
import ru.recoin.api.mods.geckolib.renderer.base.GeoRenderState;
import ru.recoin.implement.features.modules.render.custompet.entity.CustomPetEntity;

public final class FrogModel
extends GeoModel<CustomPetEntity> {
    private static final Identifier MODEL = Identifier.of((String)"minecraft", (String)"frog/custom_pet");
    private static final Identifier ANIMATIONS = Identifier.of((String)"minecraft", (String)"frog/custom_pet");
    private static final Identifier TEXTURE = Identifier.of((String)"minecraft", (String)"textures/entity/frog/custom_pet.png");

    @Override
    public Identifier getTextureResource(GeoRenderState geoRenderState) {
        return TEXTURE;
    }

    @Override
    public Identifier getModelResource(GeoRenderState geoRenderState) {
        return MODEL;
    }

    public Identifier getAnimationResource(CustomPetEntity customPetEntity) {
        return ANIMATIONS;
    }
}

