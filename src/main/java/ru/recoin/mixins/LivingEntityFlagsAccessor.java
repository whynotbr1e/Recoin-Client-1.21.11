package ru.recoin.mixins;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.TrackedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityFlagsAccessor {
    @Accessor("LIVING_FLAGS")
    static TrackedData<Byte> recoin$livingFlags() {
        throw new UnsupportedOperationException();
    }
}
