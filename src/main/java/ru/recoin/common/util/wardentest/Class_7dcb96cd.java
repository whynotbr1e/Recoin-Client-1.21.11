package ru.recoin.common.util.wardentest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.entity.ItemEntity;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class Class_7dcb96cd {
   public Class_214346eb 字愝 = new Class_214346eb();
   public Class_214346eb 字愞 = new Class_214346eb();
   public Class_214346eb 字感 = new Class_214346eb();
   public Class_214346eb 字愠 = new Class_214346eb();
   public volatile Class_7dcb96cdSupport_5ed1c651 字愡 = Class_7dcb96cdSupport_5ed1c651.idle;
   public ClientPlayerEntity 字愢;
   public ClientWorld 字愣;
   public Vec3d 字愤;
   public Vec3d 字愥;
   public int 字愦;
   public String 字愧 = "";
   public volatile boolean 字愨;
   public List<ItemStack> 字愩 = new ArrayList<>();

   public boolean 方岞() {
      return this.字愡 == Class_7dcb96cdSupport_5ed1c651.leaving;
   }

   public boolean 方岙() {
      return this.字愡 == Class_7dcb96cdSupport_5ed1c651.collecting;
   }

   public boolean 方岤() {
      return this.字愡 != Class_7dcb96cdSupport_5ed1c651.idle;
   }

   public Vec3d 方岛() {
      return this.字愥;
   }

   public String 方岜() {
      return this.字愧;
   }

   public void 方岦() {
      this.字愡 = Class_7dcb96cdSupport_5ed1c651.idle;
      this.字愢 = null;
      this.字愣 = null;
      this.字愤 = null;
      this.字愥 = null;
      this.字愧 = "";
      this.字愩.clear();
   }

   public void 方岥(int var1, Vec3d var2) {
      this.字愦 = var1;
      this.字愤 = var2;
      this.字愡 = Class_7dcb96cdSupport_5ed1c651.waiting;
      this.字愧 = "";
   }

   public void 方岝(MinecraftClient var1) {
      if (var1.player.currentScreenHandler == var1.player.playerScreenHandler) {
         this.字愢 = var1.player;
         this.字愣 = var1.world;
         this.字愡 = Class_7dcb96cdSupport_5ed1c651.leaving;
         this.字愝.方怈();
         this.字愧 = "";
         this.字愩.clear();

         for (int var2 = 0; var2 < this.字愢.playerScreenHandler.slots.size(); var2++) {
            ItemStack var3 = this.字愢.playerScreenHandler.getSlot(var2).getStack();
            if (!var3.isEmpty()) {
               this.字愩.add(var3.copy());
               Class_5fc91bae.方忋(this.字愢, 0, this.字愢.playerScreenHandler.getRevision(), var2, 1, SlotActionType.THROW);
            }
         }

         this.方岠(var1);
      } else {
         this.字愧 = WardenFlyText.tr(
            "Инвентарь занят другим окном; выход через /hub отменён",
            "Inventory busy with another screen; /hub leave cancelled");
      }
   }

   public boolean 方岟(MinecraftClient var1, int var2) {
      if (this.方岞()) {
         if (this.字愢 != var1.player || this.字愣 != var1.world || var2 != this.字愦 || var1.player.getEntityPos().squaredDistanceTo(this.字愤) > 256.0) {
            this.字愡 = Class_7dcb96cdSupport_5ed1c651.waiting;
            this.字愢 = null;
            this.字愣 = null;
            return true;
         }

         if (!this.字愝.方怄(15000L)) {
            if (this.字愞.方怄(1200L)) {
               this.方岠(var1);
            }

            return false;
         } else {
            this.字愧 = WardenFlyText.tr(
               "Сервер не подтвердил выход через /hub",
               "Server did not confirm /hub leave");
            return false;
         }
      } else {
         return true;
      }
   }

   public void 方岘() {
      if (this.方岤()) {
         this.字愡 = Class_7dcb96cdSupport_5ed1c651.collecting;
         this.字愥 = null;
         this.字愨 = false;
         this.字愝.方怈();
         this.字感.方怈();
         this.字愠.方怈();
      }
   }

   public void 方岣() {
      if (this.方岙()) {
         this.字愡 = Class_7dcb96cdSupport_5ed1c651.waiting;
      }

      this.字愥 = null;
   }

   public void 方岢(MinecraftClient var1, Packet<?> var2) {
      if (this.方岙() && var2 instanceof ItemPickupAnimationS2CPacket var3 && var3.getCollectorEntityId() == var1.player.getId()) {
         this.字愠.方怈();
         this.字感.方怈();
         this.字愨 = true;
      }
   }

   public Class_0013925c 方岧(MinecraftClient var1) {
      this.字愥 = null;
      if (this.方岙()) {
         if (this.字愨 && this.方岡(var1)) {
            return this.方岚();
         }

         if (var1.world.isChunkLoaded(BlockPos.ofFloored(this.字愤))) {
            Box var2 = new Box(this.字愤, this.字愤).expand(8.0);
            List<ItemEntity> var3 = var1.world
               .getEntitiesByClass(
                  ItemEntity.class,
                  var2,
                  var1x -> !var1x.isRemoved()
                     && !var1x.getStack().isEmpty()
                     && this.字愩.stream().anyMatch(var1xx -> ItemStack.areItemsAndComponentsEqual(var1xx, var1x.getStack()))
               );
            if (!var3.isEmpty()) {
               this.字感.方怈();
               ItemEntity var4 = null;
               double var5 = Double.POSITIVE_INFINITY;

               for (ItemEntity var8 : var3) {
                  if (Class_02d04b98.方忒(var1.player, var8.getStack())) {
                     double var9 = var8.squaredDistanceTo(var1.player.getEntityPos());
                     if (var9 < var5) {
                        var4 = var8;
                        var5 = var9;
                     }
                  }
               }

               if (var4 != null) {
                  this.字愥 = var4.getEntityPos();
                  if (!this.字愠.方怄(15000L)) {
                     return Class_0013925c.waiting;
                  }

                  this.字愧 = WardenFlyText.tr(
                     "Не удалось подобрать оставшиеся ресурсы на точке дома",
                     "Failed to pick up remaining items at home point");
                  return Class_0013925c.failed;
               } else {
                  this.方岣();
                  return Class_0013925c.full;
               }
            } else {
               return (!this.字愨 ? this.字愝.方怄(1200L) : this.字感.方怄(250L)) ? this.方岚() : Class_0013925c.waiting;
            }
         } else {
            return Class_0013925c.waiting;
         }
      } else {
         return Class_0013925c.waiting;
      }
   }

   public boolean 方岡(MinecraftClient var1) {
      for (ItemStack var3 : this.字愩) {
         int var4 = 0;
         int var5 = 0;

         for (ItemStack var7 : this.字愩) {
            if (ItemStack.areItemsAndComponentsEqual(var7, var3)) {
               var4 += var7.getCount();
            }
         }

         for (int var8 = 0; var8 < var1.player.playerScreenHandler.slots.size(); var8++) {
            ItemStack var9 = var1.player.playerScreenHandler.getSlot(var8).getStack();
            if (!var9.isEmpty() && ItemStack.areItemsAndComponentsEqual(var9, var3)) {
               var5 += var9.getCount();
            }
         }

         if (var5 < var4) {
            return false;
         }
      }

      return true;
   }

   public Class_0013925c 方岚() {
      this.字愡 = Class_7dcb96cdSupport_5ed1c651.idle;
      this.字愤 = null;
      this.字愩.clear();
      return Class_0013925c.complete;
   }

   public void 方岠(MinecraftClient var1) {
      Class_21abd31a.方屦(var1, "hub");
      Class_5fc91bae.方忍(var1.player, 0);
      this.字愞.方怈();
   }
}
