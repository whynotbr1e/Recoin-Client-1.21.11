package ru.recoin.common.util.wardentest;

import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.network.ClientPlayerEntity;

public final class Class_25ae7459 {
   public Class_214346eb 字撅 = new Class_214346eb();
   public Class_214346eb 字撆 = new Class_214346eb();
   public ClientPlayerEntity 字撇;
   public ClientWorld 字撈;
   public int 字撉;
   public long 字撊;
   public boolean 字撋;
   public long 字撌 = 150L;
   public long 字撍 = 900L;

   public void 方忲(MinecraftClient var1) {

      if (this.字撇 != var1.player || this.字撈 != var1.world) {
         this.字撇 = var1.player;
         this.字撈 = var1.world;
         this.字撋 = false;
         this.字撅.方怈();
      }
   }

   public void 方忳(int var1) {

      if (this.字撉 != var1) {
         this.字撉 = var1;
         this.字撊++;
         this.字撋 = false;
         this.字撆.方怉(this.字撍);
      }
   }

   public void 方忴(int var1) {

      this.方忳(var1);
      this.字撆.方怉(this.字撍);
   }

   public void 方忯() {

      this.字撉 = 0;
      this.字撊++;
      this.字撋 = false;
   }

   public boolean 方忱() {

         return this.字撉 != 0;

   }

   public void 方念(MinecraftClient var1) {

      if (var1.player != null && Class_1f7ad3e8.方帣()) {
         int var2 = Class_1f7ad3e8.方帢();
         if (this.字撉 != 0) {
            if (var2 == this.字撉) {
               this.方忯();
            } else if (this.字撅.方怄(this.字撌)) {
               if (this.字撆.方怃(this.字撍) || var2 == -1 && this.字撆.方怃(this.字撍 / 2L)) {
                  int var3 = this.字撉;
                  long var4 = this.字撊;
                  ClientWorld var6 = var1.world;
                  Class_21abd31a.方屧(var1, "an".concat(String.valueOf(var3)), () -> this.字撊 == var4 && this.字撉 == var3 && var1.world == var6, () -> this.字撋 = true);
                  Class_5fc91bae.方忍(var1.player, 0);
               }
            }
         }
      }
   }

   public int 方忰(String var1) {

         String var2 = var1.strip().toLowerCase(Locale.ROOT);
         if (this.字撉 != 0
            && this.字撋
            && (
               var2.contains("[⚠] данной команды не существует!")
                  || var2.equals("данной анархии не существует")
                  || var2.equals("данной анархии не существует!")
            )) {
            int var3 = this.字撉;
            this.方忯();
            return var3;
         } else {
            return 0;
         }

   }
}
