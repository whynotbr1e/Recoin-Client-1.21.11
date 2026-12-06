package ru.recoin.mixins.wardentest;

import net.minecraft.client.network.ClientCommandSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientCommandSource.class)
public interface WardenTestClientCommandSourceAccessor {
   @Accessor("completionId")
   int sequence();

   @Accessor("completionId")
   void sequence(int value);
}
