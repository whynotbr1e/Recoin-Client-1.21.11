package ru.recoin.mixins;

import net.minecraft.world.entity.EntityIndex;
import net.minecraft.world.entity.SimpleEntityLookup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SimpleEntityLookup.class)
public interface SimpleEntityLookupAccessor {
    @Accessor("index")
    EntityIndex<?> recoin$getIndex();
}
