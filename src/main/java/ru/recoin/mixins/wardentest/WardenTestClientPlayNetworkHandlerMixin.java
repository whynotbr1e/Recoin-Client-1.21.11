package ru.recoin.mixins.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.CommandSuggestionsS2CPacket;
import net.minecraft.network.packet.s2c.play.DeathMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.HealthUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.OpenScreenS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerAbilitiesS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.SetPlayerInventoryS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.AutoWardenTest;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class WardenTestClientPlayNetworkHandlerMixin {
   @Inject(method = "onOpenScreen", at = @At("RETURN"))
   private void recoin$wtOpenScreen(OpenScreenS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onInventory", at = @At("RETURN"))
   private void recoin$wtInventory(InventoryS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onScreenHandlerSlotUpdate", at = @At("RETURN"))
   private void recoin$wtSlotUpdate(ScreenHandlerSlotUpdateS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onSetPlayerInventory", at = @At("RETURN"))
   private void recoin$wtSetPlayerInventory(SetPlayerInventoryS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onPlayerPositionLook", at = @At("RETURN"))
   private void recoin$wtPositionLook(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onEntityTrackerUpdate", at = @At("RETURN"))
   private void recoin$wtTrackerUpdate(EntityTrackerUpdateS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onPlayerAbilities", at = @At("RETURN"))
   private void recoin$wtAbilities(PlayerAbilitiesS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onPlayerRespawn", at = @At("RETURN"))
   private void recoin$wtRespawn(PlayerRespawnS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onHealthUpdate", at = @At("RETURN"))
   private void recoin$wtHealth(HealthUpdateS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onDeathMessage", at = @At("RETURN"))
   private void recoin$wtDeath(DeathMessageS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onItemPickupAnimation", at = @At("RETURN"))
   private void recoin$wtPickup(ItemPickupAnimationS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Inject(method = "onCommandSuggestions", at = @At("RETURN"))
   private void recoin$wtSuggestions(CommandSuggestionsS2CPacket packet, CallbackInfo ci) {
      this.recoin$wtObserve(packet);
   }

   @Unique
   private void recoin$wtObserve(Packet<?> packet) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.getNetworkHandler() == (Object) this) {
         AutoWardenTest mod = AutoWardenTest.getInstance();
         if (mod != null && mod.isState()) {
            mod.packetApplied(mc, packet);
         }
      }
   }
}
