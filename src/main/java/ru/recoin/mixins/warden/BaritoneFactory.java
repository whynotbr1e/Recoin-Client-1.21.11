package ru.recoin.mixins.warden;

import baritone.Baritone;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = Baritone.class, remap = false)
public interface BaritoneFactory {
    @Invoker("<init>")
    static Baritone recoin$create(MinecraftClient client) {
        throw new AssertionError();
    }
}
