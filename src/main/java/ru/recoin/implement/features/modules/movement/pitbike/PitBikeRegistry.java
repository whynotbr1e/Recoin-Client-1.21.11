package ru.recoin.implement.features.modules.movement.pitbike;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

public final class PitBikeRegistry {
    public static final Identifier ID = Identifier.of("insidethesystem", "pitbike");
    public static final RegistryKey<EntityType<?>> KEY = RegistryKey.of(RegistryKeys.ENTITY_TYPE, ID);
    public static final EntityType<PitBikeEntity> TYPE = Registry.register(
            Registries.ENTITY_TYPE,
            ID,
            EntityType.Builder.create(PitBikeEntity::new, SpawnGroup.MISC)
                    .dimensions(0.85F, 1.2F)
                    .maxTrackingRange(10)
                    .trackingTickInterval(1)
                    .build(KEY)
    );

    private PitBikeRegistry() {}

    public static void initialize() {
    }
}
