package ru.recoin.common.util.wardentest;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.PlayerInput;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.recoin.implement.features.modules.player.KTLeave;

public final class Class_5bf681bc {
   public static Logger 字慺 = LoggerFactory.getLogger("recoin/auto-warden");
   public Class_b744de92 字慻 = new Class_b744de92();
   public Map<String, LootableContainerBlockEntity> 字慼 = new HashMap<>();
   public Class_214346eb 字慽 = new Class_214346eb();
   public Class_214346eb 字慾 = new Class_214346eb();
   public Class_214346eb 字慿 = new Class_214346eb();
   public Consumer<String> 字憀;
   public Object 字憁;
   public Class_99a94486 字憂;
   public Class_4d1fce97 字憃 = Class_4d1fce97.deposit;
   public volatile boolean 字憄;
   public boolean 字憅;
   public int 字憆;
   public Vec3d 字憇;
   public BlockPos 字憈;
   public BlockPos 字憉;
   public String 字憊 = "Разгрузка на складе";
   public String statusEn = "Unloading at storage";

   public Class_5bf681bc(Object var1, Class_99a94486 var2, Consumer<String> var3) {
      this.字憁 = var1;
      this.字憂 = var2;
      this.字憀 = var3;
   }

   public void 方峯() {
      this.字憃 = Class_4d1fce97.deposit;
      this.字慼.clear();
      this.字憅 = false;
      this.字憆 = 0;
      this.字慽.方怈();
      this.字慾.方怉(200L);
      this.字憄 = true;
   }

   public void 方峰(MinecraftClient var1) {
      this.字慻.方忄(var1);
      if (this.字憄 && this.字憃 == Class_4d1fce97.equip && this.字憅 && var1.player != null && var1.player.currentScreenHandler == var1.player.playerScreenHandler) {
         var1.player.closeHandledScreen();
      }

      this.字憂.方峑(null);
      this.字憄 = false;
      this.字憇 = null;
      this.字憈 = null;
      this.字憉 = null;
   }

   public boolean 方峬() {
      return this.字憄 && this.字慻.方徻();
   }

   public boolean 方峭() {
      return this.字憄;
   }

   public boolean 方峱() {
      return this.字憄 && this.字憃 == Class_4d1fce97.complete;
   }

   public boolean 方峵() {
      return this.字憄 && (this.字憃 == Class_4d1fce97.activate || this.字憃 == Class_4d1fce97.flight);
   }

   public Vec3d 方峳() {
      return this.字憇;
   }

   public BlockPos 方崇() {
      return this.字憈;
   }

   public BlockPos 方崅() {
      return this.字憉;
   }

   public String 方崆() {
      return WardenFlyText.tr(this.字憊, this.statusEn);
   }

   public String statusRu() {
      return this.字憊;
   }

   public String statusEn() {
      return this.statusEn;
   }

   private void setStatus(String ru, String en) {
      this.字憊 = ru;
      this.statusEn = en;
   }

   public void 方崄(MinecraftClient var1, Packet<?> var2) {
      this.字慻.方忁(var1, var2);
   }

   public void 方崈(MinecraftClient var1, Class_78640d19 var2, boolean var3) {
      if (!this.字憄) {
         this.方峯();
      }

      this.字憇 = null;
      this.字憈 = null;
      this.字憉 = null;
      this.字慻.方忆(var1);
      String var4 = this.字慻.方徿();
      if (var4.isEmpty()) {
         if (this.字憃 != Class_4d1fce97.deposit && this.字憃 != Class_4d1fce97.supplies) {
            if (this.字憃 == Class_4d1fce97.equip) {
               this.方峴(var1);
            } else if (var3) {
               this.方峮(Class_4d1fce97.complete);
            } else if (this.字憃 != Class_4d1fce97.activate) {
               this.setStatus("Включаю полёт", "Enabling flight");
               if (this.字慿.方怃(1200L)) {
                  Class_21abd31a.方屦(var1, "fly");
               }

               if (this.字慽.方怄(5000L)) {
                  this.字憀.accept(WardenFlyText.tr(
                     "Сервер не подтвердил полёт после снабжения",
                     "Server did not confirm flight after resupply"));
               }
            } else if (!this.字憂.方峒(Items.FEATHER)) {
               int var12 = 方崃(var1, Class_5bf681bc::方峺);
               if (var12 >= 0) {
                  if (var12 != 44) {
                     var1.interactionManager.clickSlot(0, var12, 8, SlotActionType.SWAP, var1.player);
                  }

                  var1.player.getInventory().setSelectedSlot(8);
                  Class_1e0f2f65.方忤(var1, 8);
                  float var13 = !Class_182ebe02.方彸(var1.player) ? var1.player.getYaw() : Class_182ebe02.方徊();
                  Class_4e44cff2 var14 = new Class_4e44cff2(90.0F, var13);
                  Class_182ebe02.方彺(this.字憁, var1.player, var13, 90.0F, 2);
                  var1.player.networkHandler.sendPacket(new PlayerInputC2SPacket(new PlayerInput(false, false, false, false, false, true, false)));
                  this.字憂.方峑(Items.FEATHER);
                  Class_f2de759c.方徤(var1, var14);
                  var1.player.networkHandler.sendPacket(new PlayerInputC2SPacket(var1.player.input.playerInput));
                  this.方峮(Class_4d1fce97.flight);
               } else {
                  this.字憀.accept(WardenFlyText.tr(
                     "В инвентаре нет модификатора полёта",
                     "No flight modifier in inventory"));
               }
            } else {
               this.方峮(Class_4d1fce97.flight);
            }
         } else if (this.字憃 == Class_4d1fce97.deposit && !this.字慻.方徻() && !方崁(var1)) {
            this.方峮(Class_4d1fce97.supplies);
         } else if (this.字憃 == Class_4d1fce97.supplies && !this.字慻.方徻() && !this.字慽.方怄(150L)) {
            this.setStatus("Перехожу к снабжению", "Moving to resupply");
         } else {
            if (this.字慾.方怃(200L)) {
               this.字慼.clear();
               Class_d214f2c6.方徶(var1.world, Class_3a810343.方德(var1.world), var1.player.getEntityPos(), (var2x, var3x) -> {
                  if (var1.world.getBlockEntity(var2x.getPos()) == var2x) {
                     this.字慼.put(var3x.strip(), var2x);
                  }
               });
            }

            if (this.字憃 == Class_4d1fce97.supplies && !方峿(var1) && !this.方峾(var1, var3) && 方峽(var1, var1.player.playerScreenHandler, 9, 45) < 0) {
               this.字慻.方徽(var1);
               this.方峮(Class_4d1fce97.equip);
            } else {
               String var5 = this.字憃 != Class_4d1fce97.deposit ? var2.supply_container() : var2.loot_container();
               LootableContainerBlockEntity var6 = this.字慼.get(var5);
               if (var6 != null && var1.world.getBlockEntity(var6.getPos()) == var6) {
                  this.字憈 = Class_d214f2c6.方徳(var1.world, var6, var1.player.getEyePos());
                  double var7 = Class_b8cd39f2.方徙(var1);
                  VoxelShape var9 = var1.world.getBlockState(this.字憈).getOutlineShape(var1.world, this.字憈);
                  Box var10 = !var9.isEmpty() ? var9.getBoundingBox().offset(this.字憈) : new Box(this.字憈);
                  Vec3d var11 = Class_29e291c2.方徫(var10.contract(0.05), var1.player.getEyePos());
                  if (!this.字慻.方徻()) {
                     this.字憇 = Class_b8cd39f2.方徚(var1, this.字憈, var1.player.getEntityPos(), var7);
                     this.setStatus(
                        "Подлетаю к сундуку «" + var5 + "»",
                        "Flying to chest \"" + var5 + "\"");
                     if (var1.player.getEyePos().squaredDistanceTo(var11) > var7 * var7) {
                        return;
                     }

                     this.字慻.方徼();
                  }

                  this.字憇 = var1.player.getEntityPos();
                  if (this.字慻.方必()) {
                     this.字憉 = this.字憈;
                  }

                  if (this.字慻.方心()) {
                     if (this.字憃 != Class_4d1fce97.deposit) {
                        if (!this.方崀(var1)) {
                           this.方島(var1);
                        }
                     } else {
                        this.方峲(var1);
                     }
                  } else {
                     this.setStatus(
                        "Жду ответ сундука «" + var5 + "»",
                        "Waiting for chest \"" + var5 + "\" response");
                  }
               } else {
                  this.setStatus(
                     "Ищу сундук с табличкой «" + var5 + "»",
                     "Searching for chest with sign \"" + var5 + "\"");
                  if (this.字慽.方怄(5000L)) {
                     this.字憀.accept(WardenFlyText.tr(
                        "Не найден сундук с табличкой «" + var5 + "»",
                        "Chest with sign \"" + var5 + "\" not found"));
                  }
               }
            }
         }
      } else {
         this.字憀.accept(var4);
      }
   }

   public void 方峲(MinecraftClient var1) {
      ScreenHandler var2 = var1.player.currentScreenHandler;
      int var3 = this.字慻.方徾();
      this.setStatus("Складываю добычу в сундук", "Depositing loot into chest");

      for (int var4 = var3; var4 < var2.slots.size(); var4++) {
         ItemStack var5 = var2.getSlot(var4).getStack();
         if (!var5.isEmpty() && !方崂(var5) && !方峺(var5) && !方峹(var5) && !KTLeave.isDamagePotion(var5)) {
            if (方峻(var2, var3, var5)) {
               this.字慻.方忂(var1, var4);
               return;
            }

            this.字憀.accept(WardenFlyText.tr(
               "Сундук для добычи заполнен; предметы оставлены в инвентаре",
               "Loot chest is full; items left in inventory"));
            return;
         }
      }

      this.字慻.方徽(var1);
      this.方峮(Class_4d1fce97.supplies);
   }

   public static boolean 方崁(MinecraftClient var0) {
      PlayerScreenHandler var1 = var0.player.playerScreenHandler;

      for (int var2 = 9; var2 < 45; var2++) {
         ItemStack var3 = var1.getSlot(var2).getStack();
         if (!var3.isEmpty() && !方崂(var3) && !方峺(var3) && !方峹(var3) && !KTLeave.isDamagePotion(var3)) {
            return true;
         }
      }

      return false;
   }

   public boolean 方崀(MinecraftClient var1) {
      ScreenHandler var2 = var1.player.currentScreenHandler;
      int var3 = this.字慻.方徾();
      int var4 = 方峽(var1, var2, var3, var2.slots.size());
      if (var4 >= 0) {
         this.setStatus("Складываю элитры и модификаторы в снабжение", "Storing elytra and modifiers in supply");
         if (方峻(var2, var3, var2.getSlot(var4).getStack())) {
            this.字慻.方忂(var1, var4);
            return true;
         } else {
            this.字憀.accept(WardenFlyText.tr(
               "Сундук снабжения заполнен; лишние элитры и модификаторы оставлены в инвентаре",
               "Supply chest is full; extra elytra and modifiers left in inventory"));
            return true;
         }
      } else {
         return false;
      }
   }

   public void 方島(MinecraftClient var1) {
      boolean var2 = 方峿(var1);
      Predicate<ItemStack> var3 = !var2 ? Class_5bf681bc::方峺 : Class_5bf681bc::方崂;
      int var4 = 方峼(var1.player.currentScreenHandler, 0, this.字慻.方徾(), var3);
      this.setStatus(
         !var2 ? "Беру модификатор полёта" : "Беру элитры из снабжения",
         !var2 ? "Taking flight modifier" : "Taking elytra from supply");
      if (var4 >= 0) {
         this.字慻.方忂(var1, var4);
      } else {
         this.字憀.accept(!var2
            ? WardenFlyText.tr("В сундуке снабжения нет модификатора полёта", "No flight modifier in supply chest")
            : WardenFlyText.tr("В сундуке снабжения нет исправных элитр", "No usable elytra in supply chest"));
      }
   }

   public void 方峴(MinecraftClient var1) {
      this.setStatus("Надеваю элитры", "Equipping elytra");
      if (方峷(var1)) {
         if (!this.字憅) {
            if (this.字慽.方怄(this.字憆 != 0 ? 400L : 0L)) {
               int var2 = 方崃(var1, Class_5bf681bc::方崂);
               if (var2 >= 0) {
                  if (var1.player.currentScreenHandler != var1.player.playerScreenHandler) {
                     var1.player.closeHandledScreen();
                  }

                  boolean var3 = Class_78df06d8.方廌(var1, () -> {
                     PlayerScreenHandler var2x = var1.player.playerScreenHandler;
                     if (!var2x.getCursorStack().isEmpty()) {
                        Class_78df06d8.方庯(var1, var2, 0, SlotActionType.PICKUP);
                     }

                     Class_78df06d8.方庯(var1, var2, 0, SlotActionType.PICKUP);
                     Class_78df06d8.方庯(var1, 6, 0, SlotActionType.PICKUP);
                     if (!var2x.getCursorStack().isEmpty()) {
                        Class_78df06d8.方庯(var1, var2, 0, SlotActionType.PICKUP);
                     }
                  });
                  if (var3) {
                     this.字憅 = true;
                     this.字慽.方怈();
                  }
               } else {
                  this.字憀.accept(WardenFlyText.tr(
                     "В инвентаре нет исправных элитр для экипировки",
                     "No usable elytra in inventory to equip"));
               }
            }
         } else {
            if (this.字慽.方怄(1500L)) {
               this.方峸(var1, WardenFlyText.tr("элитры не появились в слоте нагрудника", "elytra did not appear in chestplate slot"));
            }
         }
      } else {
         this.方峮(Class_4d1fce97.activate);
      }
   }

   public void 方峸(MinecraftClient var1, String var2) {
      if (++this.字憆 < 5) {
         字慺.info("Надевание элитр: повтор {} ({})", this.字憆, var2);
         Class_5fc91bae.方忍(var1.player, 0);
         var1.player.playerScreenHandler.setCursorStack(ItemStack.EMPTY);
         this.字憅 = false;
         this.字慽.方怈();
      } else {
         this.字憀.accept(WardenFlyText.tr(
            "Сервер не подтвердил надевание элитр (" + var2 + ")",
            "Server did not confirm equipping elytra (" + var2 + ")"));
      }
   }

   public void 方峮(Class_4d1fce97 var1) {
      this.字憃 = var1;
      this.字慽.方怈();
      this.字慿.方怉(1200L);
   }

   public boolean 方峾(MinecraftClient var1, boolean var2) {
      return !var2 && !this.字憂.方峒(Items.FEATHER) && 方崃(var1, Class_5bf681bc::方峺) < 0;
   }

   public static boolean 方峿(MinecraftClient var0) {
      return 方峷(var0) && 方崃(var0, Class_5bf681bc::方崂) < 0;
   }

   public static boolean 方峷(MinecraftClient var0) {
      return !方崂(var0.player.getEquippedStack(EquipmentSlot.CHEST));
   }

   public static int 方崃(MinecraftClient var0, Predicate<ItemStack> var1) {
      return 方峼(var0.player.playerScreenHandler, 9, 45, var1);
   }

   public static int 方峽(MinecraftClient var0, ScreenHandler var1, int var2, int var3) {
      boolean var4 = 方峷(var0);
      boolean var5 = true;

      for (int var6 = var2; var6 < var3; var6++) {
         ItemStack var7 = var1.getSlot(var6).getStack();
         if (!方崂(var7)) {
            if (!方峺(var7)) {
               if (方峹(var7)) {
                  return var6;
               }
            } else {
               if (!var5) {
                  return var6;
               }

               var5 = false;
            }
         } else {
            if (!var4) {
               return var6;
            }

            var4 = false;
         }
      }

      return -1;
   }

   public static boolean 方峻(ScreenHandler var0, int var1, ItemStack var2) {

      for (int var3 = 0; var3 < var1; var3++) {
         ItemStack var4 = var0.getSlot(var3).getStack();
         if (var4.isEmpty() || ItemStack.areItemsAndComponentsEqual(var4, var2) && var4.getCount() < var0.getSlot(var3).getMaxItemCount(var2)) {
            return true;
         }
      }

      return false;
   }

   public static int 方峼(ScreenHandler var0, int var1, int var2, Predicate<ItemStack> var3) {

      for (int var4 = var1; var4 < var2; var4++) {
         if (var3.test(var0.getSlot(var4).getStack())) {
            return var4;
         }
      }

      return -1;
   }

   public static boolean 方崂(ItemStack var0) {
      return var0.isOf(Items.ELYTRA) && !var0.willBreakNextUse();
   }

   public static boolean 方峺(ItemStack var0) {
      return var0.isOf(Items.FEATHER) && (Class_99a94486.方峓(var0) || var0.contains(DataComponentTypes.LORE));
   }

   public static boolean 方峹(ItemStack var0) {
      return var0.isOf(Items.ENDER_PEARL) && (Class_99a94486.方峓(var0) || var0.contains(DataComponentTypes.LORE));
   }
}
