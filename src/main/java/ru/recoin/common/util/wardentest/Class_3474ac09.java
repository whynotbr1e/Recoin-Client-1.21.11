package ru.recoin.common.util.wardentest;

import com.mojang.brigadier.suggestion.Suggestion;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.s2c.play.CommandSuggestionsS2CPacket;
import net.minecraft.util.math.Vec3d;

public final class Class_3474ac09 {
   public Class_b0f82e7a 字愪;
   public Class_25ae7459 字愫;
   public Consumer<String> 字愬;
   public Class_e4c5a9b5 字愭 = new Class_e4c5a9b5();
   public Set<Integer> 字愮 = new HashSet<>();
   public ArrayDeque<String> 字愯 = new ArrayDeque<>();
   public Class_214346eb 字愰 = new Class_214346eb();
   public Class_214346eb 字愱 = new Class_214346eb();
   public int 字愲 = -1;
   public int 字愳 = -1;
   public boolean 字愴;
   public boolean 字愵;
   public String 字愶;
   public Vec3d 字愷;
   public String 字愸;
   public String 字愹 = "Чтение точек дома";
   public String statusEn = "Reading home points";

   public Class_3474ac09(Class_b0f82e7a var1, Class_25ae7459 var2, Consumer<String> var3) {
      this.字愪 = var1;
      this.字愫 = var2;
      this.字愬 = var3;
   }

   public void 方岨(MinecraftClient var1) {

      this.方岪();
      this.字愮.clear();
      this.字愭.方岱(var1, this.字愪);
   }

   public void 方岪() {

      this.字愲 = -1;
      this.字愳 = -1;
      this.字愴 = false;
      this.字愵 = false;
      this.字愶 = null;
      this.字愷 = null;
      this.字愯.clear();
   }

   public String 方岭() {
      return WardenFlyText.tr(this.字愹, this.statusEn);
   }

   private void setStatus(String ru, String en) {
      this.字愹 = ru;
      this.statusEn = en;
   }

   public boolean 方岬(MinecraftClient var1, List<Integer> var2) {

      if (this.字愭.方岱(var1, this.字愪)) {
         this.方岪();
         this.字愮.clear();
      }

      this.字愮.removeIf(__nx_lf$0(this));

      for (int var4 : var2) {
         if (var4 != this.字愳 && !this.字愪.方崒(var4).isEmpty()) {
            this.字愮.add(var4);
         }
      }

      Integer var5 = (Integer)var2.stream().filter(__nx_lf$1(this)).findFirst().orElse(null);
      if (var5 != null) {
         if (this.字愳 != var5) {
            this.方岪();
            this.字愳 = var5;
         }

         if (Class_1f7ad3e8.方帢() == this.字愳) {
            if (!this.字愫.字撅.方怄(500L)) {
               return false;
            }

            if (this.字愲 < 0) {
               if (this.字愶 == null) {
                  if (this.字愯.isEmpty()) {
                     if (this.字愴) {
                        if (!this.字愪.方崒(this.字愳).isEmpty()) {
                           this.字愮.add(this.字愳);
                           return false;
                        } else {
                           this.方岰(WardenFlyText.tr(
                              "Сервер не вернул точки warden* для анархии " + this.字愳,
                              "Server did not return warden* points for anarchy " + this.字愳));
                           return false;
                        }
                     } else {
                        this.方岫(var1, "home warden");
                        return false;
                     }
                  } else {
                     this.字愶 = this.字愯.removeFirst();
                     this.字愷 = null;
                     this.字愰.方怈();
                     String var6 = "home ".concat(String.valueOf(this.字愶));
                     Class_21abd31a.方屦(var1, var6);
                     this.setStatus(
                        "Загрузка координат: " + this.字愶,
                        "Loading coordinates: " + this.字愶);
                     return false;
                  }
               } else {
                  if (this.字愷 != null && this.字愱.方怄(150L)) {
                     this.字愪.方崙(new Class_8de6077a(this.字愶, this.字愷, this.字愳, new Class_214346eb()));
                     this.字愶 = null;
                     this.字愷 = null;
                  } else if (this.字愰.方怄(15000L)) {
                     this.方岰(WardenFlyText.tr(
                        "Не получены координаты дома " + this.字愶,
                        "Failed to get coordinates for home " + this.字愶));
                  }

                  return false;
               }
            } else {
               if (this.字愰.方怄(3000L)) {
                  if (this.字愵) {
                     this.方岰(WardenFlyText.tr(
                        "Сервер не ответил на запрос точек warden*",
                        "Server did not respond to warden* points request"));
                  } else {
                     this.字愵 = (boolean)true;
                     this.方岫(var1, "home ");
                  }
               }

               return false;
            }
         } else {
            this.字愫.方忳(this.字愳);
            this.setStatus(
               "Загрузка домов: переход на анархию " + this.字愳,
               "Loading homes: switching to anarchy " + this.字愳);
            return false;
         }
      } else {
         return true;
      }
   }

   public void 方岮(MinecraftClient var1, CommandSuggestionsS2CPacket var2) {

      if (this.字愲 >= 0 && var2.id() == this.字愲 && Class_1f7ad3e8.方帢() == this.字愳) {
         this.字愲 = -1;
         LinkedHashSet var3 = new LinkedHashSet();

         for (Suggestion var5 : var2.getSuggestions().getList()) {
            String var6 = var5.apply("/".concat(String.valueOf(this.字愸)));
            if (var6.startsWith("/home ")) {
               String var7 = var6.substring("/home ".length()).trim();
               if (var7.toLowerCase(Locale.ROOT).startsWith("warden") && var7.chars().noneMatch(Character::isWhitespace)) {
                  var3.add(var7);
               }
            }
         }

         if (var3.isEmpty() && !this.字愵) {
            this.字愵 = true;
            this.方岫(var1, "home ");
         } else {
            this.字愴 = true;

            for (String var9 : ((java.lang.Iterable<java.lang.String>)(java.lang.Iterable<?>)(var3))) {
               if (this.字愪.方崒(this.字愳).stream().noneMatch(var1x -> var1x.name().equals(var9))) {
                  this.字愯.addLast(var9);
               }
            }
         }
      }
   }

   public boolean 方岩(int var1) {

         return var1 == this.字愳 && this.字愲 >= 0 && this.字愶 == null && this.字愯.isEmpty();

   }

   public boolean 方岯(MinecraftClient var1) {

      int var2 = Class_1f7ad3e8.方帢();
      if (this.字愶 != null && (var2 < 0 || var2 == this.字愳)) {
         Vec3d var3 = var1.player.getEntityPos();
         if (!var3.equals(new Vec3d(0.5, 90.0, 0.5))) {
            this.字愷 = var3;
            this.字愱.方怈();
         }

         return true;
      } else {
         return false;
      }
   }

   public void 方岫(MinecraftClient var1, String var2) {

      this.字愸 = var2;

      for (int var3 = 1; var3 <= var2.length(); var3++) {
         this.字愲 = Class_2d5260f7.方忥(var1.player.networkHandler, var2.substring(0, var3));
      }

      this.字愰.方怈();
      this.setStatus(
         "Чтение точек warden*: анархия " + this.字愳,
         "Reading warden* points: anarchy " + this.字愳);
   }

   public void 方岰(String var1) {

      if (this.字愪.方崒(this.字愳).isEmpty()) {
         this.方岪();
         this.字愬.accept(var1);
      } else {
         this.字愮.add(this.字愳);
         this.方岪();
      }
   }

   // $VF: synthetic method
   public static Predicate __nx_lf$0(Class_3474ac09 var0) {
      return var1 -> var0.字愪.方崒(((Integer)(var1))).isEmpty();
   }

   // $VF: synthetic method
   public static Predicate __nx_lf$1(Class_3474ac09 var0) {
      return var1 -> !var0.字愮.contains(var1);
   }
}
