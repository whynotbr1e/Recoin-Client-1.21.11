package ru.recoin.common.util.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.OpenScreenS2CPacket;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.ItemStack;

public final class Class_b744de92 {
   public Class_214346eb 字摯 = new Class_214346eb();
   public Class_214346eb 字摰 = new Class_214346eb();
   public Class_214346eb 字摱 = new Class_214346eb();
   public volatile boolean 字摲;
   public int 字摳 = -1;
   public int 字摴;
   public int 字摵 = -1;
   public ItemStack 字摶 = ItemStack.EMPTY;
   public boolean 字摷;
   public String 字摸 = "";

   public void 方徼() {
      this.字摳 = -1;
      this.字摵 = -1;
      this.字摷 = false;
      this.字摶 = ItemStack.EMPTY;
      this.字摸 = "";
      this.字摯.方怈();
      this.字摰.方怉(250L);
      this.字摲 = true;
   }

   public boolean 方徻() {
      return this.字摲;
   }

   public boolean 方心() {
      if (!this.字摲) {
         return false;
      } else {
         return !this.字摷 ? false : this.字摵 < 0;
      }
   }

   public int 方徾() {
      return this.字摴;
   }

   public String 方徿() {
      return this.字摸;
   }

   public boolean 方必() {
      if (!this.字摲) {
         return false;
      } else {
         return this.字摳 >= 0 ? false : this.字摰.方怃(250L);
      }
   }

   public void 方忁(MinecraftClient var1, Packet<?> var2) {
      if (this.字摲) {
         if (!(var2 instanceof OpenScreenS2CPacket var3)) {
            if (var2 instanceof InventoryS2CPacket var8) {
               if (var8.syncId() == this.字摳) {
                  if (var8.contents().size() < this.字摴 + 36) {
                     this.字摷 = false;
                     this.字摯.方怈();
                  } else {
                     this.字摷 = true;
                     this.字摯.方怈();
                  }
               }
            }
         } else if (!(var1.player.currentScreenHandler instanceof GenericContainerScreenHandler var4)) {
            if (var2 instanceof InventoryS2CPacket var7 && var7.syncId() == this.字摳) {
               if (var7.contents().size() < this.字摴 + 36) {
                  this.字摷 = false;
                  this.字摯.方怈();
               } else {
                  this.字摷 = true;
                  this.字摯.方怈();
               }
            }
         } else {
            this.字摳 = var3.getSyncId();
            this.字摴 = var4.getRows() * 9;
            this.字摷 = false;
            this.字摵 = -1;
            this.字摯.方怈();
            if (var2 instanceof InventoryS2CPacket var6 && var6.syncId() == this.字摳) {
               if (var6.contents().size() < this.字摴 + 36) {
                  this.字摷 = false;
                  this.字摯.方怈();
               } else {
                  this.字摷 = true;
                  this.字摯.方怈();
               }
            }
         }
      }
   }

   public void 方忆(MinecraftClient var1) {
      if (this.字摲) {
         if (this.字摳 < 0) {
            if (!this.字摷 && this.字摯.方怄(2500L)) {
               this.方忀(var1, WardenFlyText.tr("Сервер не прислал содержимое сундука", "Server did not send chest contents"));
            } else if (this.字摵 >= 0) {
               if (ItemStack.areEqual(var1.player.currentScreenHandler.getSlot(this.字摵).getStack(), this.字摶)) {
                  if (this.字摱.方怄(1500L)) {
                     this.方忀(var1, WardenFlyText.tr("Сервер не подтвердил перенос предмета", "Server did not confirm item transfer"));
                  }
               } else {
                  this.字摵 = -1;
                  this.字摶 = ItemStack.EMPTY;
               }
            }
         } else if (var1.player.currentScreenHandler.syncId == this.字摳) {
            if (!this.字摷 && this.字摯.方怄(2500L)) {
               this.方忀(var1, WardenFlyText.tr("Сервер не прислал содержимое сундука", "Server did not send chest contents"));
            } else if (this.字摵 >= 0) {
               if (ItemStack.areEqual(var1.player.currentScreenHandler.getSlot(this.字摵).getStack(), this.字摶)) {
                  if (this.字摱.方怄(1500L)) {
                     this.方忀(var1, WardenFlyText.tr("Сервер не подтвердил перенос предмета", "Server did not confirm item transfer"));
                  }
               } else {
                  this.字摵 = -1;
                  this.字摶 = ItemStack.EMPTY;
               }
            }
         } else {
            this.方忀(var1, WardenFlyText.tr("Сундук был закрыт до завершения переноса", "Chest was closed before transfer finished"));
         }
      }
   }

   public void 方忂(MinecraftClient var1, int var2) {
      if (this.方心()) {
         this.字摵 = var2;
         this.字摶 = var1.player.currentScreenHandler.getSlot(var2).getStack().copy();
         this.字摱.方怈();
         Class_5fc91bae.方忋(var1.player, this.字摳, var1.player.currentScreenHandler.getRevision(), var2, 0, SlotActionType.QUICK_MOVE);
      }
   }

   public void 方徽(MinecraftClient var1) {
      this.字摲 = false;
      if (var1.player != null) {
         if (this.字摳 >= 0) {
            if (var1.player.currentScreenHandler.syncId == this.字摳) {
               var1.player.closeHandledScreen();
            }
         }
      }
   }

   public void 方忄(MinecraftClient var1) {
      this.方徽(var1);
      this.字摸 = "";
   }

   public void 方忀(MinecraftClient var1, String var2) {
      this.字摸 = var2;
      this.方徽(var1);
   }
}
