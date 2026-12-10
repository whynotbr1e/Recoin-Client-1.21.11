package ru.recoin.common.util.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.OpenScreenS2CPacket;
import net.minecraft.network.packet.s2c.play.SetPlayerInventoryS2CPacket;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Class_a5ca283a {
   public static Logger 字慍 = LoggerFactory.getLogger("recoin/auto-warden");
   public Class_214346eb 字慎 = new Class_214346eb();
   public Class_214346eb 字慏 = new Class_214346eb();
   public Class_214346eb 字慐 = new Class_214346eb();
   public Class_214346eb 字慑 = new Class_214346eb();
   public Class_214346eb 字慒 = new Class_214346eb();
   public Class_214346eb 字戨 = new Class_214346eb();
   public volatile boolean 字慓;
   public volatile int 字慔 = -1;
   public int 字慕;
   public long[] 字慖;
   public int 字戭 = -1;
   public int 字慗;
   public boolean 字慘;
   public boolean 字慙;
   public boolean 字慚;
   public boolean 字慛;
   public Vec3d 字慜;
   public int 字慝;
   public int 字慞;
   public int 字慟;
   public String 字慠 = "";

   public void 方岿(Vec3d var1, int var2, int var3) {

      this.字慜 = var1;
      this.字慝 = var2;
      this.字慞 = var3;
      this.字慔 = -1;
      this.字慕 = 0;
      this.字戭 = -1;
      this.字慘 = false;
      this.字慙 = false;
      this.字慚 = false;
      this.字慛 = false;
      this.字慟 = 0;
      this.字慠 = "";
      this.字慎.方怈();
      this.字慑.方怈();
      this.字戨.方怉(60L);
      this.字慓 = true;
   }

   public boolean 方岽() {

         return this.字慓;

   }

   public boolean 方峐() {

         return this.字慓 && this.字慔 < 0;

   }

   public boolean 方峆() {

         return this.字慓;

   }

   public boolean 方峂(int var1) {

         return this.字慓 && this.字慟 > 0 && var1 > 0;

   }

   public boolean 方峎() {

         return this.方峐() && !this.字慎.方怄(2000L) && this.字慑.方怃(300L);

   }

   public boolean 方峍() {

         return this.字慙;

   }

   public boolean 方峌() {

         return this.字慘;

   }

   public String 方峃() {

         return this.字慠;

   }

   public void 方峋(boolean var1) {

      if (var1) {
         this.字慟++;
         this.字慑.方怈();
      }
   }

   public boolean 方峄() {

         return this.字慚;

   }

   public Vec3d 方峅() {

         return this.字慜;

   }

   public int 方岾() {

         return this.字慝;

   }

   public int 方峁() {

         return this.字慞;

   }

   public void 方峊(MinecraftClient var1, Packet<?> var2) {

      if (this.字慓 && var1.player != null) {
         if (!(var2 instanceof OpenScreenS2CPacket)) {
            if (var2 instanceof InventoryS2CPacket) {
               InventoryS2CPacket var6 = (InventoryS2CPacket)var2;
               if (var6.syncId() == this.字慔) {
                  if (var6.contents().size() >= this.字慕) {
                     if (!this.字慘) {
                        this.字慐.方怈();
                        this.字慒.方怈();
                     }

                     this.字慘 = true;
                     this.字慏.方怈();
                     this.方峇(var1);
                     return;
                  }

                  return;
               }
            }

            if (var2 instanceof ScreenHandlerSlotUpdateS2CPacket) {
               ScreenHandlerSlotUpdateS2CPacket var7 = (ScreenHandlerSlotUpdateS2CPacket)var2;
               if (var7.getSyncId() != this.字慔) {
                  if (var7.getSyncId() == 0) {
                     this.方峇(var1);
                  }
               } else {
                  if (var7.getSlot() >= 0 && var7.getSlot() < this.字慕) {
                     if (!this.字慘) {
                        this.字慘 = true;
                        this.字慐.方怈();
                        this.字慒.方怈();
                     }

                     if (this.字慖 != null && var7.getSlot() < this.字慖.length) {
                        this.字慖[var7.getSlot()] = 0L;
                     }
                  }

                  this.字慏.方怈();
                  this.方峇(var1);
               }
            }

            if (var2 instanceof SetPlayerInventoryS2CPacket) {
               this.方峇(var1);
            }
         } else {
            OpenScreenS2CPacket var3 = (OpenScreenS2CPacket)var2;
            ScreenHandler var4 = var1.player.currentScreenHandler;
            int var5 = var4 == var1.player.playerScreenHandler ? 0 : var4.slots.size() - 36;
            if (var3.getSyncId() != this.字慔 && var5 > 0) {
               if (this.字戭 < 0) {
                  this.字戭 = 方峉(var1);
                  this.字慗 = this.字戭;
               }

               this.字慕 = var5;
               this.字慖 = new long[this.字慕];
               this.字慘 = false;
               this.字慛 = false;
               this.字慒.方怈();
               this.字慏.方怈();
               this.字慐.方怈();
               this.字慔 = var3.getSyncId();
            }
         }
      }
   }

   public boolean 方峏(MinecraftClient var1) {

      if (!this.字慓) {
         return false;
      }

      if ((!this.方峐() || !this.字慎.方怄(2000L)) && (this.字慔 < 0 || this.字慘 || !this.字慒.方怄(1500L))) {
         if (this.字慔 >= 0 && var1.player.currentScreenHandler.syncId != this.字慔) {
            this.方峇(var1);
            return this.方峈(var1);
         }

         ScreenHandler var2 = var1.player.currentScreenHandler;
         if (this.字慘 && var2 != var1.player.playerScreenHandler && var2.slots.size() >= this.字慕 + 36) {
            this.方峇(var1);
            boolean var3 = false;
            boolean var4 = false;
            long var5 = System.currentTimeMillis();

            for (int var7 = 0; var7 < this.字慕; var7++) {
               ItemStack var8 = var2.getSlot(var7).getStack();
               if (!var8.isEmpty() && !Class_086b2692.方岼(var8)) {
                  var3 = true;
                  if (方崊(var2, this.字慕, var8)) {
                     var4 = true;
                     if (var5 >= this.字慖[var7] && this.字戨.方怄(45L)) {
                        this.字慖[var7] = var5 + 250L;
                        this.字戨.方怈();
                        this.字慏.方怈();
                        this.字慛 = true;
                        if (var1.interactionManager != null) {
                           var1.interactionManager.clickSlot(this.字慔, var7, 0, SlotActionType.QUICK_MOVE, var1.player);
                        }
                        break;
                     }
                  }
               }
            }

            if (!var3) {
               return this.字慒.方怄(200L) && this.字慏.方怄(150L) ? this.方峈(var1) : true;
            }

            if (!var4) {
               this.字慚 = true;
               return this.方峈(var1);
            }

            if (!this.字慐.方怄(5000L)) {
               return true;
            }

            this.字慠 = WardenFlyText.tr(
               "Сервер не подтвердил перенос предметов из сундука",
               "Server did not confirm item transfer from chest");
            return this.方峈(var1);
         } else {
            return true;
         }
      } else {
         return this.方峈(var1);
      }
   }

   public void 方峀(MinecraftClient var1) {

      if (this.字慓) {
         this.方峈(var1);
      }

      this.字慜 = null;
      this.字慖 = null;
   }

   public static boolean 方崊(ScreenHandler var0, int var1, ItemStack var2) {

      if (var2.isEmpty()) {
         return false;
      }

      for (int var3 = var1; var3 < var0.slots.size(); var3++) {
         Slot var4 = var0.getSlot(var3);
         ItemStack var5 = var4.getStack();
         if (var5.isEmpty() || ItemStack.areItemsAndComponentsEqual(var5, var2) && var5.getCount() < var4.getMaxItemCount(var2)) {
            return true;
         }
      }

      return false;
   }

   public void 方峇(MinecraftClient var1) {

      if (this.字慘 && var1.player != null) {
         int var2 = 方峉(var1);
         if (this.字戭 >= 0 && var2 > this.字戭 || var2 > this.字慗) {
            this.字慙 = true;
            this.字慐.方怈();
         }

         this.字慗 = var2;
      }
   }

   public static int 方峉(MinecraftClient var0) {

      int var1 = 0;

      for (int var2 = 9; var2 < 45; var2++) {
         var1 += var0.player.playerScreenHandler.getSlot(var2).getStack().getCount();
      }

      return var1;
   }

   public boolean 方峈(MinecraftClient var1) {

      if (this.字戭 >= 0 && var1.player != null) {
         this.字慙 = 方峉(var1) > this.字戭;
      } else {
         this.方峇(var1);
      }

      this.字慓 = false;
      if (!this.字慘) {
         字慍.info("Сундук {} на анархии {}: отправлено попыток открытия {}, содержимое от сервера не получено", new Object[]{this.字慜, this.字慝, this.字慟});
      }

      if (var1.player != null && this.字慔 >= 0 && var1.player.currentScreenHandler.syncId == this.字慔) {
         var1.player.closeHandledScreen();
      }

      return false;
   }
}
