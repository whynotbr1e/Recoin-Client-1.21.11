package ru.recoin.mixins.wardentest;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayerInteractionManager.class)
public interface WardenTestClientPlayerInteractionManagerAccessor {
   @Accessor("lastSelectedSlot")
   int get_carried_slot();

   @Accessor("lastSelectedSlot")
   void set_carried_slot(int slot);
}
