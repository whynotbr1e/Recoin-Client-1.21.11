package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.session.Session;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MinecraftClient.class)
public interface MinecraftClientSessionAccessor {
    @Mutable
    @Accessor("session")
    void recoin$setSession(Session session);

    @Mutable
    @Accessor("itemUseCooldown")
    void recoin$setItemUseCooldown(int itemUseCooldown);

    @Mutable
    @Accessor("framebuffer")
    void recoin$setFramebuffer(Framebuffer framebuffer);

    @Invoker("doAttack")
    boolean recoin$doAttack();

    @Invoker("doItemUse")
    void recoin$doItemUse();

    @Accessor("attackCooldown")
    int recoin$getAttackCooldown();

    @Accessor("attackCooldown")
    void recoin$setAttackCooldown(int attackCooldown);
}
