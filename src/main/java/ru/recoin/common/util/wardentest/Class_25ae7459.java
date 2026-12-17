package ru.recoin.common.util.wardentest;

import java.util.Locale;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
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

   public List<Integer> farmServers = List.of();
   private final Set<Integer> attempted = new HashSet<>();
   private long firstKick, resumeAt;
   private int via;
   private boolean returningToHub;

   private void resetRetry() {
      firstKick = resumeAt = 0;
      via = 0;
      attempted.clear();
      returningToHub = false;
   }

   private void detour(long now) {
      var available = Class_ee6601c2.字慦.stream()
         .filter(id -> id != 字撉 && !farmServers.contains(id) && !attempted.contains(id)).toList();
      if (available.isEmpty()) {
         attempted.clear();
         available = Class_ee6601c2.字慦.stream().filter(id -> id != 字撉).toList();
      }
      via = available.get(ThreadLocalRandom.current().nextInt(available.size()));
      attempted.add(via);
      resumeAt = now + ThreadLocalRandom.current().nextLong(1000, 2001);
   }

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
         resetRetry();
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

      resetRetry();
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
               long now = System.currentTimeMillis();
               if (now < resumeAt) return;
               if (via != 0 && var2 == via) {
                  returningToHub = true;
                  via = 0;
                  resumeAt = now + ThreadLocalRandom.current().nextLong(1000, 2001);
                  this.字撆.方怉(2000L);
                  return;
               }
               if (returningToHub) {
                  if (var2 != -1) {
                     if (this.字撆.方怃(2000L)) {
                        Class_21abd31a.方屦(var1, "hub");
                        Class_5fc91bae.方忍(var1.player, 0);
                     }
                     return;
                  }
                  returningToHub = false;
                  attempted.clear();
                  this.字撆.方怉(this.字撍);
               }
               if (this.字撆.方怃(this.字撍) || var2 == -1 && this.字撆.方怃(this.字撍 / 2L)) {
                  int var3 = via == 0 ? this.字撉 : via;
                  long var4 = this.字撊;
                  ClientWorld var6 = var1.world;
                  Class_21abd31a.方屧(var1, "an".concat(String.valueOf(var3)), () -> this.字撊 == var4 && (via == 0 ? this.字撉 : via) == var3 && var1.world == var6, () -> this.字撋 = true);
                  Class_5fc91bae.方忍(var1.player, 0);
               }
            }
         }
      }
   }

   public int 方忰(String var1) {

         String var2 = var1.strip().toLowerCase(Locale.ROOT);
         if (this.字撉 != 0 && var2.contains("кикнут")
               && (var2.contains("при подключении") || var2.contains("привяжите"))) {
            long now = System.currentTimeMillis();
            if (via != 0 || !returningToHub && firstKick != 0 && now - firstKick < 60_000L) {
               firstKick = 0;
               detour(now);
            } else if (!returningToHub) {
               firstKick = now;
               resumeAt = now + 5000L;
            }
            this.字撋 = false;
            this.字撆.方怉(this.字撍);
            return 0;
         }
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
