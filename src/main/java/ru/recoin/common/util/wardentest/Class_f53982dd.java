package ru.recoin.common.util.wardentest;
import ru.recoin.implement.features.modules.player.KTLeave;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.MinecraftClient;
import ru.recoin.common.util.bot.BotSessions;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Position;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.util.Hand;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerAbilities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

public final class Class_f53982dd {
   public final WardenRoute route = new WardenRoute();
   public Class_b0f82e7a 字惙 = new Class_b0f82e7a();
   public Class_99a94486 字惚 = new Class_99a94486();
   public Class_25ae7459 字惛 = new Class_25ae7459();
   public Class_3474ac09 字惜;
   public Class_a5ca283a 字惝 = new Class_a5ca283a();
   public Class_7dcb96cd 字惞 = new Class_7dcb96cd();
   public Class_5afa6c64 字惟 = new Class_5afa6c64();
   public Class_5bf681bc 字惠;
   public Class_214346eb 字惡 = new Class_214346eb();
   public boolean 字惢;
   public Class_b29ca868 字惣 = new Class_b29ca868();
   public Class_214346eb 字惤 = new Class_214346eb();
   public Class_214346eb 字惥 = new Class_214346eb();
   public Class_214346eb 字惦 = new Class_214346eb();
   public Class_214346eb 字惧 = new Class_214346eb();
   public Class_214346eb 字惨 = new Class_214346eb();
   public Class_214346eb 字惩 = new Class_214346eb();
   public Class_214346eb 字惪 = new Class_214346eb();
   public Class_214346eb 字惫 = new Class_214346eb();
   public Class_214346eb 字惬 = new Class_214346eb();
   public Class_214346eb 字惭 = new Class_214346eb();
   public Class_214346eb 字惮 = new Class_214346eb();
   public Class_214346eb 字惯 = new Class_214346eb();
   public Class_214346eb 字惰 = new Class_214346eb();
   public Consumer<String> 字惱;
   public WardenChestRotation chestRotation = new WardenChestRotation();
   public Class_ebf41e8d 字想 = new Class_ebf41e8d();
   public List<Vec3d> 字惴 = new ArrayList<>();
   public boolean 字惵;
   public int 字惶;
   public boolean 字惷;
   public long 字惸;
   public boolean 字惹;
   public long 字惺;
   public long 字惻;
   public Class_cfa6608b 字惼;
   public Vec3d 字惽;
   public Vec3d 字惾;
   public boolean 字惿;
   public boolean 字愀;
   public Vec3d 字愁;
   public Vec3d 字愂;
   public boolean 字愃;
   public WardenStorageVisit 字懒 = WardenStorageVisit.none;
   public boolean 字愅;
   public boolean 字愆;
   public volatile boolean 字愇;
   public volatile boolean 字愈;
   public Vec3d 字愉;
   public Vec3d 字愊;
   public boolean 字愋;
   public boolean 字愌;
   public boolean 字愍;
   public boolean 字愎;
   public boolean 字意;
   public boolean 字愐;
   public boolean 字愑;
   public volatile boolean 字愒;
   public volatile boolean 字愓;
   public boolean 字愔;
   public ClientPlayerEntity 字愕;
   public int 字愖 = -1;
   public boolean 字愗;
   public ClientPlayerEntity 字愘;
   public int 字愙 = -1;
   public double 字愚 = 4.3;
   public Vec3d 字愛;
   public String 字愜 = "Ожидание";

   public Class_f53982dd(Consumer<String> var1) {
      this.字惱 = var1;
      this.字惜 = new Class_3474ac09(this.字惙, this.字惛, var1);
      this.字惠 = new Class_5bf681bc(this, this.字惚, var1);
   }

   public void 方屭(MinecraftClient var1) {

      this.方岑();
      this.字惛.方忯();
      this.字惜.方岨(var1);
      this.字惙.方崏();
      this.字惞.方岦();
      this.字愃 = (boolean)false;
      this.字懒 = WardenStorageVisit.none;
      this.字愅 = (boolean)false;
      this.方岄();
      this.字愋 = (boolean)false;
      this.方屾();
      this.字愔 = (boolean)false;
      this.字愘 = null;
      this.字愙 = -1;
      this.字愍 = (boolean)false;
      this.字惶 = 0;
      this.字惷 = (boolean)false;
      this.字惸 = 0L;
      this.字惹 = (boolean)false;
      this.字惻 = 0L;
      this.字惧.方怉(60000L);
      this.字惟.方峣();
      this.字惢 = (((var1.player != null && var1.player.getAbilities().allowFlying ? 1 : 0)) != 0);
      this.字意 = (boolean)true;
      this.字愐 = (boolean)false;
      this.字愑 = (boolean)false;
      this.方屶();
      this.字愜 = "Телепорт на точку дома";
   }

   public void 方屬() {

      this.字惛.方忯();
      this.字惜.方岪();
      this.字惙.方崏();
      this.方岑();
      this.字惞.方岦();
      this.字愃 = (boolean)false;
      this.字懒 = WardenStorageVisit.none;
      this.字愅 = (boolean)false;
      this.方岄();
      this.字愋 = (boolean)false;
      this.方屾();
      this.字愙 = -1;
      this.字愔 = (boolean)false;
      this.字愘 = null;
      this.字惢 = (boolean)false;
      this.字愜 = "Выключен";
   }

   public void 方岑() {

      this.字惝.方峀(MinecraftClient.getInstance());
      Class_1d497ace.current().方忶();
      if (this.字愖 >= 0) {
         this.字愗 = true;
         this.方山(MinecraftClient.getInstance());
      }

      this.字惟.方峟();
      this.字惠.方峰(MinecraftClient.getInstance());
      this.字惣.方怏();
      this.字想.方峩();
      this.字惴.clear();
      this.字惵 = false;
      this.字惽 = null;
      this.字惾 = null;
      this.字愁 = null;
      this.字愂 = null;
      this.字惼 = null;
      this.chestRotation.reset();
      Class_182ebe02.方徇(this);
   }

   public void 方屫(MinecraftClient var1) {

      if (!this.字愔 && (BotSessions.isBackground() || !KTLeave.isActive())) {
         this.字愔 = true;
         this.字愘 = var1.player;
         int var2 = Class_1f7ad3e8.方帢();
         Vec3d var3 = var1.player.getEntityPos();
         if (var2 == this.字愙 && this.字惙.方崒(var2).stream().anyMatch(var1x -> var1x.position().squaredDistanceTo(var3) <= 256.0)) {
            this.字惷 = true;
         }

         this.方岑();
         this.字惛.方忯();
         this.字惜.方岪();
         this.字惞.方岣();
         this.字愃 = false;
         this.字愋 = false;
         this.方屾();
         this.方岲();
         this.字惢 = false;
         this.字愜 = "Восстановление после смерти";
         var1.player.requestRespawn();
      }
   }

   public void 方岒(MinecraftClient var1) {

      this.方岑();
      this.字愔 = false;
      this.字愘 = null;
      this.字惢 = var1.player.getAbilities().allowFlying;
      if (this.字愅) {
         this.字愅 = false;
         this.方岄();
      }
   }

   public String 方岔() {

         return WardenFlyText.status(this.字愜);

   }

   public void 方屯(String var1) {

      this.字惽 = null;
      this.字惾 = null;
      this.字愁 = null;
      this.字愂 = null;
      this.字愜 = var1;
   }

   public void 方岐(String var1) {

      String var2 = var1.toLowerCase(Locale.ROOT);
      if (this.字愋 && this.字愌) {
         if (!var1.contains("Телепортирование к")) {
            if (!var2.contains("отменен")) {
               if (var1.contains("Телепортация!")) {
                  this.字惩.方怈();
                  this.字愒 = true;
               }
            } else {
               this.字愒 = false;
               this.字愓 = false;
            }
         } else {
            this.字惪.方怈();
            this.字惩.方怈();
            this.字愓 = true;
            this.字愒 = true;
         }
      } else {
         if (this.字懒 != WardenStorageVisit.none && !this.字愅 && this.字愆) {
            if (var2.contains("телепортирование") || var2.contains("телепортирован")) {
               this.字惮.方怈();
               this.字惭.方怈();
               this.字愈 = true;
               this.字愇 = true;
            } else if (!var2.contains("отменен")) {
               if (var2.contains("телепортация")) {
                  this.字惭.方怈();
                  this.字愇 = true;
               }
            } else {
               this.字愇 = false;
               this.字愈 = false;
            }
         }
      }
   }

   public Vec3d 方岕() {

         return this.字愁;

   }

   public void 方峑(MinecraftClient var1) {

      boolean var2 = var1.player != null && this.字惽 != null && var1.player.getEntityPos().squaredDistanceTo(this.字惾 != null ? this.字惾 : this.字惽) < 4.0;
      boolean var3 = this.字愁 != null && this.字愂 == null && this.字惟.方峞(this.字愁);
      if (this.字愁 != null && var1.player != null && (var3 || this.字愂 != null && var2) && !this.字惝.方岽() && this.字惣.方怍() && !this.字惠.方峵()) {
         this.chestRotation.aim(var1, this.字愂 != null ? this.字愂 : this.字愁);
      } else {
         this.chestRotation.release();
      }
   }

   public void 方岧(MinecraftClient var1) {

      this.chestRotation.render(var1);
   }

   public Vec3d 方屰(ClientPlayerEntity var1, Vec3d var2, double var3) {

      if (this.字惽 != null) {
         Vec3d var5 = var1.getEntityPos();
         if (!this.方屲(var1, this.字惾 != null ? this.字惾 : this.字惽)) {
            return Class_e3998c54.方峛(var5, this.字想.方峫(var1, this.字惽, this.字惾 != null ? this.字惾 : this.字惽, this.字惿, this.字愀), this.字想.方峪(var3));
         }

         this.字想.方峨();
         if (!this.字惠.方峭() && !this.字惞.方岙()) {
            return var2;
         }

         Vec3d var6 = new Vec3d(this.字惽.x, var5.y, this.字惽.z);
         Vec3d var7 = Class_e3998c54.方峛(var5, var6, Math.min(var3, 0.2));
         return new Vec3d(var7.x, var2.y, var7.z);
      } else {
         this.字想.方峨();
         return var2;
      }
   }

   public void 方屩(MinecraftClient var1, Class_78640d19 var2, double var3) {

      ClientPlayerEntity var5 = var1.player;
      this.字愚 = Math.max(0.1, var3);
      if (var5 != null && var1.world != null) {
         if (!var5.isAlive()) {
            this.方屫(var1);
         } else {
            if (this.字愔) {
               if (var5 == this.字愘 && var1.currentScreen instanceof DeathScreen) {
                  return;
               }

               this.字愔 = false;
               this.字愘 = null;
            }

            this.字惽 = null;
            this.字惾 = null;
            this.字惿 = false;
            this.字愀 = false;
            this.字愁 = null;
            this.字愂 = null;
            this.字愙 = var2.anarchy();
            if (this.字愗 && !this.方山(var1)) {
               this.字愜 = "Надеваю элитры после сундука";
            } else {
               if (this.字惷) {
                  this.字惷 = false;
                  if (++this.字惶 >= 2) {
                     this.字惶 = 0;
                     this.字惸 = System.currentTimeMillis() + 120000L;
                  }
               }

               if (System.currentTimeMillis() < this.字惸) {
                  this.字愜 = "Пауза после смертей у точки дома: " + (this.字惸 - System.currentTimeMillis() + 999L) / 1000L + " с";
               } else {
                  long var6 = System.currentTimeMillis();
                  if ((BotSessions.isBackground() || !KTLeave.isActive())) {
                     if (this.字惹) {
                        this.字惹 = false;
                        this.字惻 = var6 + 20000L;
                        this.字愜 = "KTLeave завершён";
                     }

                     if (!BotSessions.isBackground() && var6 >= this.字惻
                        && (var5.hurtTime > 0 || !this.字惧.方怄(3000L))
                        && Class_1f7ad3e8.方帢() == var2.anarchy()
                        && 方岀(var5)
                        && var1.inGameHud.getBossBarHud()
                           .bossBars
                           .values()
                           .stream()
                           .anyMatch(var0 -> var0.getName().getString().contains("PvP"))) {
                        KTLeave var13 = ru.recoin.implement.features.modules.player.KTLeave.getInstance();
                        if (var13 != null) {
                           this.方岑();
                           this.字惛.方忯();
                           this.字惞.方岦();
                           this.字愃 = false;
                           this.字懒 = WardenStorageVisit.none;
                           this.字愅 = false;
                           this.方岄();
                           this.字愋 = false;
                           this.方屾();
                           this.字惹 = true;
                           this.字惺 = var6;
                           var13.setState(true);
                           this.字愜 = "KTLeave: выход из боя";
                           return;
                        }
                     }

                     if (var5.hurtTime > 0) {
                        this.字惧.方怈();
                     }

                     this.字愎 = !this.字惢 && !Class_1d497ace.current().方忹();
                     this.字愍 = this.字愎;
                     if (!this.字惞.方岜().isEmpty()) {
                        this.字惱.accept(this.字惞.方岜());
                     } else {
                        if (this.字惝.方岽()) {
                           this.字愁 = this.字惝.方峅();
                           BlockPos var14 = BlockPos.ofFloored(this.字惝.方峅()).down();
                           double var9 = 方岍(var1);
                           Vec3d var11 = 方屿(var1, var14);
                           this.字愜 = !this.字惝.方峐() ? "Забираю предметы" : "Жду открытия сундука";
                           if (var11 != null && var5.getEyePos().squaredDistanceTo(var11) > var9 * var9) {
                              Vec3d var12 = 方岊(var1, var14, var9, var5.getEntityPos());
                              this.字惽 = var12 == null ? Class_b8cd39f2.方徚(var1, var14, var5.getEntityPos(), Math.min(var9 - 0.2, 3.75)) : var12;
                              this.字惾 = this.字惽;
                              this.字惿 = true;
                           } else {
                              this.字惽 = var5.getEntityPos();
                              this.字惾 = this.字惽;
                           }

                           if (this.字惝.方峎() && var11 != null && var5.getEyePos().squaredDistanceTo(var11) <= var9 * var9) {
                              this.方岅(var1, var14, var9, var11);
                           }

                           if (this.字惝.方峏(var1)) {
                              return;
                           }

                           this.字惼 = null;
                           if (this.字愖 >= 0 && !this.方山(var1)) {
                              this.字愗 = true;
                           }

                           this.字惙.方崑(this.字惝.方岾(), this.字惝.方峅(), this.字惝.方峁(), this.字惝.方峍(), this.字惝.方峌());
                           方屴(var5);
                           if (!this.字惝.方峃().isEmpty()) {
                              this.字惱.accept(this.字惝.方峃());
                              return;
                           }

                           this.字愃 = this.字惝.方峍() || this.字惝.方峄() || !this.字惢 && Class_1d497ace.current().方忹();
                           if (!this.字愃) {
                              Class_1d497ace.current().方忶();
                           }

                           this.字惤.方怈();
                           this.字愜 = !this.字惝.方峄()
                              ? (
                                 !this.字惝.方峍()
                                    ? (!this.字愃 ? "Сундук пропущен, продолжаю обход" : "Восстановление полёта через точку дома")
                                    : "Лут получен, возврат на точку"
                              )
                              : "Инвентарь заполнен, возврат на склад";
                           if (this.字愗) {
                              return;
                           }
                        }

                        if (Class_1f7ad3e8.方帣() && this.字惣.方怍()) {
                           var var15 = var1.inGameHud.getBossBarHud();
                           if (!BotSessions.isBackground() && var15.bossBars.values().stream().anyMatch(var0 -> var0.getName().getString().contains("осталось времени"))) {
                              this.字惱.accept("На анархии осталось времени до перезапуска");
                           } else {
                              int var16 = Class_1f7ad3e8.方帢();
                              if (this.字惞.方岞()) {
                                 this.字惛.方忯();
                                 this.字愜 = !this.字惞.方峤() ? "Выход через /hub" : "Выбрасываю ресурсы под себя";
                                 if (this.字惞.方峤()) {
                                    this.字惽 = var5.getEntityPos();
                                    this.方岎(var1, new Class_4e44cff2(90.0F, 方屹(var5).yaw()), 2);
                                 }

                                 if (this.字惞.方岟(var1, var16)) {
                                    this.方屶();
                                 }
                              } else if (this.字愋) {
                                 this.方屷(var1, var2, var16);
                              } else if (this.字懒 != WardenStorageVisit.deposit) {
                                 if (this.字懒 == WardenStorageVisit.supply) {
                                    if (var16 == var2.supply_anarchy()) {
                                       if (var2.supply_anarchy() != var2.storage_anarchy()) {
                                          if (!this.字愑) {
                                             this.字愑 = true;
                                             Class_21abd31a.方屦(var1, "modifiers");
                                          }

                                          if (!this.字惛.字撅.方怄(300L)) {
                                             this.字愜 = "Ожидание прогрузки анархии снабжения ".concat(String.valueOf(var2.supply_anarchy()));
                                             return;
                                          }
                                       } else if (!this.字愅) {
                                          this.方岏(var1, var2);
                                          return;
                                       }

                                       this.方屸(var1, var2, WardenStoragePurpose.supply);
                                    } else {
                                       this.字愅 = false;
                                       this.方岄();
                                       this.字惠.方峰(var1);
                                       this.字惛.方忳(var2.supply_anarchy());
                                       this.字愜 = "Переход за ресурсами на анархию ".concat(String.valueOf(var2.supply_anarchy()));
                                    }
                                 } else if (!this.字惞.方岙()) {
                                    if (this.字愃) {
                                       if (var16 == var2.anarchy()) {
                                          Class_8de6077a var19 = this.字惙
                                             .方崒(var16)
                                             .stream()
                                             .filter(var1x -> var1x.name().equalsIgnoreCase(var2.warden_home()))
                                             .findFirst()
                                             .orElse(null);
                                          if (var19 != null) {
                                             if (this.字惤.方怇()) {
                                                this.方岓(var1, var16, var19);
                                             }
                                          } else {
                                             this.方屶();
                                             this.字愜 = "Загрузка точки ".concat(String.valueOf(var2.warden_home()));
                                          }
                                       } else {
                                          this.方屶();
                                       }
                                    } else if (!this.方岁(var1)) {
                                       this.字惰.方怈();
                                       if (var16 == var2.anarchy() && !this.字惙.字憓.intersects(var5.getBoundingBox())) {
                                          Class_8de6077a var18 = this.字惙
                                             .方崒(var16)
                                             .stream()
                                             .filter(var1x -> var1x.name().equalsIgnoreCase(var2.warden_home()))
                                             .findFirst()
                                             .orElse(null);
                                          if (var18 == null || this.字惙.字憓.contains(var18.position())) {
                                             this.方屶();
                                             this.字愜 = "Вне региона Warden, телепорт на точку дома";
                                             return;
                                          }
                                       }

                                       this.方屵(var1, var2.anarchy(), var16);
                                    } else {
                                       ItemStack var17 = var5.getEquippedStack(EquipmentSlot.CHEST);
                                       if (var16 == var2.anarchy()
                                          && var17.isOf(Items.ELYTRA)
                                          && !var17.willBreakNextUse()
                                          && !this.字惠.方崷(var1)
                                          && !this.字惰.方怄(2200L)) {
                                          if (this.字惯.方怃(1000L)) {
                                             Class_21abd31a.方屦(var1, "fly");
                                          }

                                          this.字惽 = var5.getEntityPos();
                                          this.字愜 = "Включаю /fly";
                                       } else {
                                          if (!this.字惠.方崸(var1) && (!this.字惠.方崹(var1) || !this.字惚.方峒(Items.FEATHER) && !this.字惠.方崷(var1))) {
                                             this.方岲();
                                             this.字愜 = "Возврат за ресурсами на анархию ".concat(String.valueOf(var2.supply_anarchy()));
                                          } else {
                                             this.方岈();
                                             this.字愜 = "Телепорт на склад";
                                          }
                                       }
                                    }
                                 } else if (var16 == var2.anarchy()) {
                                    Class_0013925c var10 = this.字惞.方岧(var1);
                                    Vec3d var20 = this.字惞.方岛();
                                    this.字惽 = var20 != null ? var20 : var5.getEntityPos();
                                    this.字愜 = "Подбираю ресурсы на точке дома";
                                    if (var10 == Class_0013925c.failed) {
                                       this.字惱.accept(this.字惞.方岜());
                                    } else {
                                       if (var10 == Class_0013925c.complete || var10 == Class_0013925c.full) {
                                          方屴(var5);
                                          Class_1d497ace.current().方忶();
                                          if (!this.字惠.方崸(var1) && this.字惠.方崹(var1)) {
                                             this.字惞.方岣();
                                             this.方屶();
                                             this.字愜 = "Добычи нет, только элитры — возвращаюсь на варден";
                                          } else if (!this.字惠.方崸(var1)) {
                                             this.方岲();
                                             this.字愜 = "Элитры закончились, переход на анархию снабжения";
                                          } else {
                                             this.方岈();
                                             this.字愜 = "Ресурсы подобраны, телепорт на склад";
                                          }
                                       }
                                    }
                                 } else {
                                    this.字惞.方岣();
                                    this.方屶();
                                 }
                              } else if (var16 != var2.storage_anarchy()) {
                                 this.字愅 = false;
                                 this.方岄();
                                 this.字惠.方峰(var1);
                                 this.字惛.方忳(var2.storage_anarchy());
                                 this.字愜 = "Переход на склад, анархия ".concat(String.valueOf(var2.storage_anarchy()));
                              } else if (this.字愅) {
                                 this.方屸(var1, var2, WardenStoragePurpose.deposit);
                              } else {
                                 this.方岏(var1, var2);
                              }
                           }
                        }
                     }
                  } else {
                     this.字愜 = "KTLeave: выход из боя";
                     if (this.字惹 && var6 - this.字惺 > 30000L) {
                        KTLeave var8 = ru.recoin.implement.features.modules.player.KTLeave.getInstance();
                        if (var8 != null) {
                           var8.setState(false);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public void 方屨(MinecraftClient var1) {

      this.字惣.方怐();
      ClientPlayerEntity var2 = var1.player;
      if (var2 != null && var2.isAlive()) {
         if (this.字惢) {
            this.字惰.方怈();
         }

         if (this.字惢 && this.字愖 < 0 && !this.字愗 && var2.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
            boolean var3 = this.字惽 != null && !this.字愍 && var2.getEntityPos().squaredDistanceTo(this.字惽) > 0.04;
            if (var3 || !var2.isOnGround() || var2.fallDistance > 0.0) {
               方岋(var2, var3);
               if (!var3) {
                  var2.setVelocity(Vec3d.ZERO);
               }
            }
         } else if (Class_1d497ace.current().方忹() && !this.字愍) {
            var2.onLanding();
         }
      }
   }

   public static void 方岋(ClientPlayerEntity var0, boolean var1) {

      PlayerAbilities var2 = var0.getAbilities();
      if (!var2.allowFlying) {
         var2.allowFlying = true;
      }

      if (!var2.flying) {
         if (var1 && var0.isOnGround()) {
            var0.jump();
         }

         var2.flying = true;
         var0.sendAbilitiesUpdate();
      }

      var0.onLanding();
   }

   public static void 方屴(ClientPlayerEntity var0) {

      if (var0.currentScreenHandler == var0.playerScreenHandler) {
         for (int var1 = 36; var1 < 45; var1++) {
            ItemStack var2 = var0.playerScreenHandler.getSlot(var1).getStack();
            if (!var2.isEmpty() && !var2.contains(DataComponentTypes.EQUIPPABLE)) {
               Class_5fc91bae.方忋(var0, 0, var0.playerScreenHandler.getRevision(), var1, 0, SlotActionType.QUICK_MOVE);
            }
         }
      }
   }

   public boolean 方屲(ClientPlayerEntity var1, Vec3d var2) {

         return this.字愍 && var2 != null;

   }

   public static boolean 方岀(ClientPlayerEntity var0) {

      boolean var1 = false;
      boolean var2 = false;

      for (int var3 = 0; var3 < 36; var3++) {
         ItemStack var4 = var0.getInventory().getStack(var3);
         if (KTLeave.isDamagePotion(var4)) {
            return true;
         }

         var1 |= var3 < 9 && var4.isOf(Items.BOW);
         var2 |= var4.isOf(Items.ARROW) || var4.isOf(Items.SPECTRAL_ARROW) || var4.isOf(Items.TIPPED_ARROW);
      }

      return var1 && var2;
   }

   public boolean 方岖(Vec3d var1, int var2) {
      if (this.字愙 <= 0 || var2 >= 0 && var2 != this.字愙 || var1.equals(new Vec3d(0.5, 90.0, 0.5))) {
         return false;
      } else if (this.字愋 && this.字愌) {
         this.字愛 = var1;
         this.字惦.方怈();
         return true;
      } else if (this.字懒 != WardenStorageVisit.none && !this.字愅 && this.字愆) {
         this.字愊 = var1;
         this.字惦.方怈();
         return true;
      } else {
         return false;
      }
   }

   public Stream<Entry<Vec3d, Class_356c1bf9>> 方屪(int var1) {

         return var1 >= 0 ? this.字惙.方崐(var1).entrySet().stream().filter(var0 -> Class_af401e0f.方峥(var0.getKey()) != null) : Stream.empty();

   }

   private boolean switchFarm(int current, double seconds) {
      if (!route.switchIfEarlier(current, seconds, System.currentTimeMillis(), this.字惙::方崓)) return false;
      this.字惼 = null;
      this.字想.方峩();
      this.字惟.方峟();
      this.方岂(route.target());
      this.字愜 = "Сундук раньше откроется на анархии " + route.target();
      return true;
   }

   public void 方屵(MinecraftClient var1, int var2, int var3) {

      if (var3 == var2) {
         Entry var4 = this.字惼 != null
            ? this.方屪(var3).filter(var2x -> this.字惼.方层(var2x.getKey(), var3) && var2x.getValue().方届()).findFirst().orElse(null)
            : null;
         Entry var5 = null;
         if (var4 != null) {
            float var6 = ((Class_356c1bf9)var4.getValue()).方屚();
            boolean var7 = this.方屪(var3).anyMatch(var2x -> var2x != var4 && var2x.getValue().方屉() && var2x.getValue().方屚() < var6);
            if (var6 < 8.0F || var6 < 45.0F && !var7) {
               var5 = var4;
            }
         }

         if (var5 == null) {
            this.字惼 = null;
            var5 = this.方屪(var3).filter(var0 -> var0.getValue().方屉()).min(Comparator.comparingDouble(var0 -> var0.getValue().方屚())).orElse(null);
         }

         if (this.字愖 >= 0 && (var5 == null || this.字惼 == null || !this.字惼.方层((Vec3d)var5.getKey(), var3)) && !this.方山(var1)) {
            this.字愗 = true;
            this.字愜 = "Надеваю элитры после осмотра сундука";
         } else if (var5 == null) {
            if (this.字惙.字憓.intersects(var1.player.getBoundingBox())) {
               if (this.字惟.方峝(var3) > 0) {
                  double soonest = this.字惙.方崓(var3);
                  if (switchFarm(var3, Double.isNaN(soonest) ? Float.MAX_VALUE : soonest)) return;
               }
               Class_2aa199ad var10 = this.字惟.方峠(this.字惙, var3, var1.player.getEntityPos());
               if (var10 == null) {
                  Entry var11 = this.方屪(var3)
                     .filter(var0 -> var0.getValue().方屇() && var0.getValue().方屚() >= 4.0F)
                     .min(Comparator.comparingDouble(var0 -> var0.getValue().方屚()))
                     .orElse(null);
                  if (switchFarm(var3, var11 == null ? Float.MAX_VALUE : ((Class_356c1bf9)var11.getValue()).方屚())) return;
                  if (var11 == null) {
                     if (var1.player.getY() < -26.0) {
                        this.方屽(var1, new Vec3d(var1.player.getX(), -25.0, var1.player.getZ()));
                     }

                     this.字愜 = "Круг завершён, обновляю таймеры";
                  } else {
                     this.字愁 = (Vec3d)var11.getKey();
                     Class_2aa199ad var8 = Class_af401e0f.方峥((Vec3d)var11.getKey());
                     Vec3d var9 = var8 == null ? new Vec3d(var1.player.getX(), -25.0, var1.player.getZ()) : new Vec3d(var8.approach().x, -25.0, var8.approach().z);
                     if (!(var1.player.getEntityPos().squaredDistanceTo(var9) > 1.0)) {
                        this.字惽 = var1.player.getEntityPos();
                     } else {
                        this.方屽(var1, var9);
                     }

                     this.字愜 = "До открытия сундука: ".concat(String.valueOf((int)Math.ceil(((Class_356c1bf9)var11.getValue()).方屚()))).concat(" с");
                  }
               } else {
                  this.字愁 = var10.chest();
                  this.方屽(var1, this.字惟.方峢());
                  this.字愜 = "Обход Warden: " + this.字惟.方峝(var3) + "/" + Class_af401e0f.字慰.size();
               }
            } else {
               this.字愜 = "Подойди к региону Warden";
            }
         } else {
            this.字惟.方峟();
            this.方岇(var1, var5);
         }
      } else {
         this.方岂(var2);
      }
   }

   public boolean 方屼(MinecraftClient var1, Vec3d var2) {

      for (PlayerEntity var4 : var1.world.getPlayers()) {
         if (var4 != var1.player
            && var4.isAlive()
            && !var4.isSpectator()
            && !Class_a61ad381.字奱.方嘁(var4.getName().getString())
            && var4.getEntityPos().squaredDistanceTo(var2) <= 100.0) {
            return true;
         }
      }

      return false;
   }

   public void 方岇(MinecraftClient var1, Entry<Vec3d, Class_356c1bf9> var2) {

      ClientPlayerEntity var3 = var1.player;
      if (this.字惙.字憓.intersects(var3.getBoundingBox())) {
         if (this.字惼 != null && this.字惼.方居()) {
            this.字想.resetPathTimeout();
         }

         if (this.字惼 != null && this.字想.方峦()) {
            ((Class_356c1bf9)var2.getValue()).方屍();
            this.字惼 = null;
            this.字想.方峩();
            this.字愜 = "Нет пути к сундуку, пропускаю";
         } else {
            Class_2aa199ad var4 = Class_af401e0f.方峥((Vec3d)var2.getKey());
            this.字愁 = (Vec3d)var2.getKey();
            double var5 = ((Class_356c1bf9)var2.getValue()).方屚();
            BlockPos var7 = BlockPos.ofFloored((Position)var2.getKey()).down();
            double var8 = 方岍(var1);
            if (this.字惼 != null) {
               if (var1.world.isChunkLoaded(var7) && !方岉(var1, var7, this.字惼.方屁(), var8 - 0.05)) {
                  Vec3d var10 = 方岊(var1, var7, var8, var4.approach());
                  if (var10 != null) {
                     this.字惼.方屄(方岆(var3, var4, var10), var10);
                  }
               }
            } else {
               Vec3d var21 = 方屺(var1, var7, var4, var8);
               this.字惼 = new Class_cfa6608b(var4, Class_1f7ad3e8.方帢(), 方岆(var3, var4, var21), var21);
            }

            if (var1.world.isChunkLoaded(var7)) this.字惼.plan(var3);
            boolean var22 = this.方屼(var1, (Vec3d)var2.getKey());
            double var11 = this.字惼.方屃().distanceTo(this.字惼.方屁());
            double var13 = var11 / (this.字愚 * 20.0);
            double var15 = !var22 ? Math.max(1.6, var13 + 0.5) : Math.min(1.8, Math.max(1.15, var13 + 0.35));
            Vec3d var17 = this.字惼.方尿(var3.getEntityPos(), var5, var15);
            this.字惽 = this.字惼.方尾() ? this.字惼.next(var3.getEntityPos()) : !this.字惼.方居() ? Class_e3998c54.方峚(var3.getEntityPos(), var17) : var17;
            this.字惾 = var17;
            this.字惿 = this.字惼.方尾();
            this.字愀 = this.字惼.方居();
            if (!this.字惼.方尾()) {
               this.字惵 = false;
               Vec3d var18 = this.方屳(var3);
               if (var18 != null) {
                  this.字惽 = var18;
                  this.字惾 = var18;
                  this.字愀 = false;
               }
            } else {
               if (!this.字惵) {
                  this.字惴.clear();
                  if (this.字惼.path() != null) this.字惴.addAll(this.字惼.path());
                  this.字惵 = true;
               }

               if (this.字惼.path() == null && (this.字惴.isEmpty() || this.字惴.getLast().squaredDistanceTo(var3.getEntityPos()) >= 1.0)) {
                  this.字惴.add(var3.getEntityPos());
               }
            }

            Vec3d var23 = 方屿(var1, var7);
            if (var23 != null) {
               this.字愂 = var23;
               this.字愜 = !this.字惼.方居()
                  ? (!this.字惼.方尾() ? "Лечу над сундуком" : "Спуск к сундуку")
                  : "Жду над сундуком: ".concat(String.valueOf(Math.max(0, (int)Math.ceil(var5)))).concat(" с");
               Vec3d var19 = var3.getEyePos();
               boolean reachable = var19.squaredDistanceTo(var23) <= var8 * var8;
               int retry = this.字惼.stalled(var3.getEntityPos(), reachable, System.currentTimeMillis());
               if (retry > 0) {
                  this.字想.方峩();
                  if (retry > 3) {
                     var2.getValue().方屍();
                     this.字惼 = null;
                     this.字愜 = "Не могу подлететь к сундуку, пропускаю";
                     return;
                  }
                  Vec3d alternate = 方岊(var1, var7, var8, var4.approach());
                  if (alternate != null) this.字惼.方屄(this.字惼.方屃(), alternate);
                  this.字惵 = false;
                  this.字愜 = "Перестраиваю путь к сундуку";
               }
               if (var2.getValue().方屋() && reachable) {
                  this.字愜 = "Открытие сундука";
                  this.字惽 = var3.getEntityPos();
                  this.字惾 = this.字惽;
                  if (this.字愖 >= 0 || !var3.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA) || this.方岌(var1)) {
                     var var20 = ru.recoin.implement.features.modules.movement.ScreenWalk.getInstance();
                     if (var20 != null && var20.isInventorySyncBusy()) {
                        this.字愜 = "Жду снятия элитр на сервере";
                     } else {
                        Class_5fc91bae.方忍(var3, 0);
                        this.字惝.方岿((Vec3d)var2.getKey(), Class_1f7ad3e8.方帢(), ((Class_356c1bf9)var2.getValue()).方屈());
                        Class_1d497ace.current().方态(500);
                        this.方岅(var1, var7, var8, var23);
                     }
                  }
               }
            } else {
               if (var3.getEntityPos().squaredDistanceTo(Vec3d.ofCenter(var7)) < 36.0) {
                  ((Class_356c1bf9)var2.getValue()).方屍();
                  this.字惼 = null;
                  this.字愜 = "Сундука нет на месте, пропускаю";
               }
            }
         }
      } else {
         this.字愜 = "Подойди к региону Warden";
      }
   }

   public void 方岅(MinecraftClient var1, BlockPos var2, double var3, Vec3d var5) {

      Class_4e44cff2 var6 = Class_4e44cff2.between(var1.player.getEyePos(), var5);
      this.方岎(var1, var6, 2);
      this.字惣.方怌(() -> {
         if (this.字惝.方峐() && this.字惝.方峆() && var1.player != null && var1.world != null) {
            Vec3d var6x = 方屿(var1, var2);
            Vec3d var7 = var6x != null ? var6x : var5;
            Class_4e44cff2 var8 = Class_4e44cff2.between(var1.player.getEyePos(), var7);
            this.方岎(var1, var8, 2);
            this.字惝.方峋(方岃(var1, var2, var3, var8));
         }
      }, 0);
   }

   public void 方岓(MinecraftClient var1, int var2, Class_8de6077a var3) {

      Vec3d var4 = var3.position();
      if (!(var1.player.squaredDistanceTo(var4) > (!this.方屲(var1.player, var4) ? 1.0 : 4.0))) {
         this.字惜.方岪();
         this.字惛.方忯();
         this.字惞.方岥(var2, var4);
         this.字惽 = var1.player.getEntityPos();
         ClientPlayerEntity var5 = var1.player;
         Class_4e44cff2 var6 = new Class_4e44cff2(90.0F, 方屹(var5).yaw());
         this.方岎(var1, var6, 2);
         this.字惣.方怌(() -> {
            if (var1.player == var5 && var5.isAlive()) {
               this.字惞.方岝(var1);
               this.字愃 = false;
               Class_1d497ace.current().方忶();
            }
         }, 0);
         this.字愜 = "Оставляю ресурсы на точке и выхожу через /hub";
      } else {
         this.方屽(var1, var4);
         this.字愜 = "Возврат с добычей на точку";
      }
   }

   public void 方屷(MinecraftClient var1, Class_78640d19 var2, int var3) {

      if (var3 != var2.anarchy()) {
         this.方屾();
         this.字惛.方忳(var2.anarchy());
         this.字愜 = "Возвращаюсь на анархию ".concat(String.valueOf(var2.anarchy()));
      } else if (!this.字愌
         || this.字愛 == null
         || !this.字惦.方怄(50L)
         || (!this.字愓 || Math.abs(this.字惦.方怆() - this.字惪.方怆()) > 1500L) && !this.字惙.字憓.contains(this.字愛)) {
         if (!this.字意
            && !this.字愐
            && !this.字愌
            && !this.字惞.方岤()
            && this.字惛.字撅.方怄(100L)
            && this.字惙.字憓.intersects(var1.player.getBoundingBox())
            && this.字惙.方崒(var3).stream().anyMatch(var1x -> var1x.name().equalsIgnoreCase(var2.warden_home()))) {
            this.字愋 = false;
            this.方屾();
            this.字惡.方怈();
            this.字惟.方峟();
            this.字愜 = "Уже в регионе Warden, /home не нужен";
         } else {
            if (this.字愌 && this.字愒 && this.字惩.方怄(12000L)) {
               this.字愒 = false;
               this.字愓 = false;
            }

            if (this.字惛.字撅.方怄(100L) && (!this.字愌 || !this.字愒 && this.字惨.方怄(900L))) {
               if (!this.字愌) {
                  this.字惥.方怈();
               }

               Class_21abd31a.方屦(var1, "home ".concat(String.valueOf(var2.warden_home())));
               this.字愌 = true;
               this.字愛 = null;
               this.字惨.方怈();
            }

            if (this.字愌 && this.字惥.方怄(45000L)) {
               this.字惱.accept("Сервер не подтвердил /home ".concat(String.valueOf(var2.warden_home())));
            } else {
               this.字愜 = "Возвращаюсь через /home ".concat(String.valueOf(var2.warden_home()));
            }
         }
      } else {
         this.字惙.方崙(new Class_8de6077a(var2.warden_home(), this.字愛, var3, new Class_214346eb()));
         this.字愋 = false;
         this.字意 = false;
         this.字愐 = false;
         this.方屾();
         this.字惡.方怈();
         this.字惟.方峟();
         if (!this.字愑) {
            this.字愑 = true;
            Class_21abd31a.方屦(var1, "modifiers");
         }

         if (this.字惞.方岤()) {
            this.字惞.方岘();
         }

         this.字愜 = "Возврат на точку подтверждён";
      }
   }

   public void 方岏(MinecraftClient var1, Class_78640d19 var2) {

      if (!this.字愆
         || this.字愊 == null
         || !this.字惦.方怄(50L)
         || (!this.字愈 || Math.abs(this.字惦.方怆() - this.字惮.方怆()) > 1500L)
            && (this.字愉 == null || !(this.字愊.squaredDistanceTo(this.字愉) > 16.0))
            && (this.字惙.字憓.intersects(var1.player.getBoundingBox()) || !方屻(var1, var2))) {
         if (this.字愆 && this.字愇 && this.字惭.方怄(12000L)) {
            this.字愇 = false;
            this.字愈 = false;
         }

         if (this.字惛.字撅.方怄(100L) && (!this.字愆 && this.字惬.方怄(100L) || this.字愆 && !this.字愇 && this.字惬.方怄(5500L))) {
            if (!this.字愆) {
               this.字惫.方怈();
               this.字愉 = var1.player.getEntityPos();
            }

            Class_21abd31a.方屦(var1, "clan home ".concat(String.valueOf(var2.storage_clan_home())));
            this.字愆 = true;
            this.字愊 = null;
            this.字惬.方怈();
         }

         if (this.字愆 && this.字惫.方怄(45000L)) {
            this.字惱.accept("Сервер не подтвердил /clan home ".concat(String.valueOf(var2.storage_clan_home())));
         } else {
            this.字愜 = "Телепорт на склад /clan home ".concat(String.valueOf(var2.storage_clan_home()));
         }
      } else {
         this.字愅 = true;
         this.方岄();
         this.字惡.方怈();
         if (!this.字愑) {
            this.字愑 = true;
            Class_21abd31a.方屦(var1, "modifiers");
         }

         this.字愜 = "Прибыл на клан хом склада";
      }
   }

   public static boolean 方屻(MinecraftClient var0, Class_78640d19 var1) {

      boolean[] var2 = new boolean[]{false};
      Class_d214f2c6.方徶(var0.world, Class_3a810343.方德(var0.world), var0.player.getEntityPos(), (var2x, var3) -> {
         String var4 = var3.strip();
         if (var4.equals(var1.loot_container()) || var4.equals(var1.supply_container())) {
            var2[0] = true;
         }
      });
      return var2[0];
   }

   public void 方岈() {

      this.字懒 = WardenStorageVisit.deposit;
      this.字愅 = false;
      this.方岄();
      this.字惬.方怈();
      this.字惜.方岪();
   }

   public void 方岲() {

      this.字懒 = WardenStorageVisit.supply;
      this.字愅 = false;
      this.方岄();
      this.字惬.方怈();
      this.字惜.方岪();
   }

   public void 方岄() {

      this.字愆 = false;
      this.字愇 = false;
      this.字愈 = false;
      this.字愉 = null;
      this.字愊 = null;
   }

   public void 方屶() {

      this.字愋 = true;
      this.方屾();
      this.字惜.方岪();
   }

   public void 方屾() {

      this.字愌 = false;
      this.字愒 = false;
      this.字愓 = false;
      this.字愛 = null;
   }

   public boolean 方岁(MinecraftClient var1) {
      if (this.字愖 < 0 && !this.字愗) {
         ItemStack var2 = var1.player.getEquippedStack(EquipmentSlot.CHEST);
         return !var2.isOf(Items.ELYTRA) || var2.willBreakNextUse() || !this.字惢 && !Class_1d497ace.current().方忹() && this.字惛.字撅.方怄(800L);
      } else {
         return false;
      }
   }

   public void 方岂(int var1) {

      this.字愐 = true;
      this.方屶();
      this.字愜 = "Переход на анархию ".concat(String.valueOf(var1));
   }

   public void 方屸(MinecraftClient var1, Class_78640d19 var2, WardenStoragePurpose var3) {

      this.字惠.方崈(var1, var2, var3, this.字惢);
      this.字惽 = this.字惠.方峳();
      this.字愜 = this.字惠.方崆();
      BlockPos var4 = this.字惠.方崇();
      if (var4 != null) {
         this.字愁 = Vec3d.ofCenter(var4.up());
         this.字愂 = 方屿(var1, var4);
      }

      BlockPos var5 = this.字惠.方崅();
      if (var5 != null) {
         Vec3d var6 = 方屿(var1, var5);
         if (var6 != null) {
            Class_4e44cff2 var7 = Class_4e44cff2.between(var1.player.getEyePos(), var6);
            double var8 = 方岍(var1);
            this.方岎(var1, var7, 2);
            this.字惣.方怌(() -> {
               if (this.字惠.方峬()) {
                  this.方岎(var1, var7, 2);
                  方岃(var1, var5, var8, var7);
               }
            }, 0);
         }
      }

      if (this.字惠.方峱()) {
         boolean var10 = var3 == WardenStoragePurpose.deposit && this.字惠.方崻();
         this.字惠.方峰(var1);
         if (!var10) {
            this.字懒 = WardenStorageVisit.none;
            this.字愅 = false;
            this.方岄();
            this.字愐 = true;
            this.方屶();
            this.字愜 = var3 != WardenStoragePurpose.supply
               ? "Добыча сложена, возврат на варден"
               : "Снабжение получено, возврат на анархию ".concat(String.valueOf(var2.anarchy()));
         } else {
            this.方岲();
            this.字愜 = "Ресурсы закончились, переход на анархию снабжения ".concat(String.valueOf(var2.supply_anarchy()));
         }
      }
   }

   public void 方屽(MinecraftClient var1, Vec3d var2) {

      this.字惵 = false;
      Vec3d var3 = this.方屳(var1.player);
      if (var3 == null) {
         this.字惽 = Class_e3998c54.方峚(var1.player.getEntityPos(), var2);
         this.字惾 = var2;
      } else {
         this.字惽 = var3;
         this.字惾 = var3;
      }
   }

   public Vec3d 方屳(ClientPlayerEntity var1) {

      Vec3d var2 = var1.getEntityPos();

      while (!this.字惴.isEmpty()) {
         double var3 = var2.distanceTo(this.字惴.getLast());
         if (var3 > 8.0) {
            this.字惴.clear();
            return null;
         }

         if (var3 >= 1.0) {
            break;
         }

         this.字惴.removeLast();
      }

      if (this.字惴.isEmpty()) {
         return null;
      }

      for (byte var5 = 0; var5 < this.字惴.size() - 1; var5 += 3) {
         if (Class_e162cc5c.方巟(var1, var2, this.字惴.get(var5))) {
            this.字惴.subList(var5 + 1, this.字惴.size()).clear();
            break;
         }
      }

      return this.字惴.getLast();
   }

   public static Vec3d 方岆(ClientPlayerEntity var0, Class_2aa199ad var1, Vec3d var2) {

      Vec3d var3 = new Vec3d(var2.x, -25.0, var2.z);
      if (var0.getEntityWorld().isChunkLoaded(BlockPos.ofFloored(var2))) {
         if (!Class_e162cc5c.方巟(var0, var3, var2)) {
            if (!Class_e162cc5c.方巟(var0, var1.safe(), var2)) {
               Vec3d var4 = new Vec3d(var1.safe().x, -25.0, var1.safe().z);
               return !var0.getEntityWorld().isSpaceEmpty(var0, var0.getDimensions(EntityPose.STANDING).getBoxAt(var4).contract(0.02)) ? var1.safe() : var4;
            } else {
               return var1.safe();
            }
         } else {
            return var3;
         }
      } else {
         return var3;
      }
   }

   public static Vec3d 方屺(MinecraftClient var0, BlockPos var1, Class_2aa199ad var2, double var3) {

      if (var0.world.isChunkLoaded(var1)) {
         if (!方岉(var0, var1, var2.approach(), var3 - 0.05)) {
            Vec3d var5 = Class_b8cd39f2.方徚(var0, var1, var2.approach(), Math.min(var3 - 0.15, 3.75));
            if (!方岉(var0, var1, var5, var3 - 0.05)) {
               Vec3d var6 = 方岊(var0, var1, var3, var2.approach());
               return var6 == null ? var5 : var6;
            } else {
               return var5;
            }
         } else {
            return var2.approach();
         }
      } else {
         return var2.approach();
      }
   }

   public static boolean 方岉(MinecraftClient var0, BlockPos var1, Vec3d var2, double var3) {

      VoxelShape var5 = var0.world.getBlockState(var1).getOutlineShape(var0.world, var1);
      if (var5.isEmpty()) {
         return true;
      }

      Vec3d var6 = var2.add(0.0, var0.player.getStandingEyeHeight(), 0.0);
      Box var7 = var5.getBoundingBox().offset(var1);
      Vec3d var8 = Class_29e291c2.方徫(var7.contract(0.1), var6);
      return var6.squaredDistanceTo(var8) <= var3 * var3
         && var0.world.isSpaceEmpty(var0.player, var0.player.getDimensions(EntityPose.STANDING).getBoxAt(var2).contract(0.02));
   }

   public static double 方岍(MinecraftClient var0) {

         return Math.min(4.5, var0.player.getBlockInteractionRange());

   }

   public static Vec3d 方岊(MinecraftClient var0, BlockPos var1, double var2, Vec3d var4) {

      VoxelShape var5 = var0.world.getBlockState(var1).getOutlineShape(var0.world, var1);
      if (var5.isEmpty()) {
         return null;
      }

      Box var6 = var5.getBoundingBox().offset(var1);
      Box var7 = var6.contract(0.1);
      Vec3d var8 = var6.getCenter();
      double var9 = var0.player.getStandingEyeHeight();
      double var11 = var2 - 0.2;
      Vec3d var13 = null;
      double var14 = Double.POSITIVE_INFINITY;
      double var16 = var8.y - var9;

      for (double var21 : new double[]{
         var16,
         var16 - 0.5,
         var16 + 0.5,
         var16 - 1.0,
         var16 + 1.0,
         var1.getY(),
         var1.getY() + 0.5,
         var1.getY() + 1.0,
         var1.getY() + 1.5,
         var1.getY() + 2.0,
         var1.getY() + 2.5,
         var1.getY() - 1.0,
         var1.getY() - 2.0
      }) {
         for (double var26 : new double[]{0.0, 1.0, 1.5, 2.0, 2.5, 3.0}) {
            for (int var28 = 0; var28 < 16; var28++) {
               double var29 = var28 * Math.PI / 8.0;
               Vec3d var31 = new Vec3d(var8.x + Math.cos(var29) * var26, var21, var8.z + Math.sin(var29) * var26);
               Vec3d var32 = var31.add(0.0, var9, 0.0);
               Vec3d var33 = Class_29e291c2.方徫(var7, var32);
               if (!(var32.squaredDistanceTo(var33) > var11 * var11)
                  && var0.world.isSpaceEmpty(var0.player, var0.player.getDimensions(EntityPose.STANDING).getBoxAt(var31).contract(0.001))) {
                  boolean var34 = !var0.world
                     .getBlockState(BlockPos.ofFloored(var31).down())
                     .getCollisionShape(var0.world, BlockPos.ofFloored(var31).down())
                     .isEmpty();
                  double var35 = (!Class_29e291c2.方徬(var0.world, var32, var33, var6) ? 1000.0 : 0.0)
                     + Math.abs(var21 - var16) * 6.0
                     + var31.distanceTo(var4) * 1.5
                     - (!var34 ? 0.0 : 4.0);
                  if (var35 < var14) {
                     var13 = var31;
                     var14 = var35;
                  }
               }
            }
         }
      }

      return var13;
   }

   public static Vec3d 方屿(MinecraftClient var0, BlockPos var1) {

      VoxelShape var2 = var0.world.getBlockState(var1).getOutlineShape(var0.world, var1);
      return !var2.isEmpty() ? Class_29e291c2.方徫(var2.getBoundingBox().offset(var1).contract(0.1), var0.player.getEyePos()) : null;
   }

   public static boolean 方岃(MinecraftClient var0, BlockPos var1, double var2, Class_4e44cff2 var4) {

      boolean var5 = Class_f2de759c.方從(var0, var1, var2 + 0.5, var4) || Class_f2de759c.方徟(var0, var1, var2 + 0.5, var4);
      if (var5) {
         Class_f2de759c.方徣(var0, Hand.MAIN_HAND);
      }

      return var5;
   }

   public static Class_4e44cff2 方屹(ClientPlayerEntity var0) {

      boolean var1 = Class_182ebe02.方彸(var0);
      return new Class_4e44cff2(!var1 ? var0.getPitch() : Class_182ebe02.方徃(), !var1 ? var0.getYaw() : Class_182ebe02.方徊());
   }

   public boolean 方岌(MinecraftClient var1) {

      ClientPlayerEntity var2 = var1.player;
      int var3 = var2.getInventory().getEmptySlot();
      if (var3 >= 0) {
         int var4 = Class_78df06d8.方庰(var3);
         if (Class_78df06d8.方廌(var1, () -> {
            Class_78df06d8.方庯(var1, 6, 0, SlotActionType.PICKUP);
            Class_78df06d8.方庯(var1, var4, 0, SlotActionType.PICKUP);
         })) {
            this.字愕 = var2;
            this.字愖 = var4;
            return true;
         } else {
            this.字愜 = "Жду инвентарь, чтобы снять элитры";
            return false;
         }
      } else {
         this.字惱.accept("Нет свободного слота, чтобы снять элитры перед лутанием");
         return false;
      }
   }

   public boolean 方山(MinecraftClient var1) {

      ClientPlayerEntity var2 = var1.player;
      if (this.字愖 < 0 || var2 == null || var2 != this.字愕 || !var2.isAlive()) {
         this.字愖 = -1;
         this.字愕 = null;
         this.字愗 = false;
         return false;
      }

      if (var2.getEquippedStack(EquipmentSlot.CHEST).isEmpty()) {
         int var3 = this.字愖;
         if (!var2.playerScreenHandler.getSlot(var3).getStack().isOf(Items.ELYTRA)) {
            return false;
         } else if (Class_78df06d8.方廌(var1, () -> {
            Class_78df06d8.方庯(var1, var3, 0, SlotActionType.PICKUP);
            Class_78df06d8.方庯(var1, 6, 0, SlotActionType.PICKUP);
         })) {
            this.字愖 = -1;
            this.字愕 = null;
            this.字愗 = false;
            return true;
         } else {
            return false;
         }
      } else {
         if (!var2.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
            return false;
         }

         this.字愖 = -1;
         this.字愕 = null;
         this.字愗 = false;
         return true;
      }
   }

   public void 方岎(MinecraftClient var1, Class_4e44cff2 var2, int var3) {

      Class_4e44cff2 var4 = var2.quantized(方屹(var1.player), var1.options.getMouseSensitivity().getValue());
      Class_182ebe02.方彺(this, var1.player, var4.yaw(), var4.pitch(), var3);
   }
}
