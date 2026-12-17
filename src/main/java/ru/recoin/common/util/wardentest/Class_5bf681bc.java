package ru.recoin.common.util.wardentest;
import ru.recoin.implement.features.modules.player.KTLeave;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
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

public final class Class_5bf681bc {
   private boolean keepFeather = true;
   public static Logger 字慺 = LoggerFactory.getLogger("recoin/auto-warden");
   public Class_b744de92 字慻 = new Class_b744de92();
   public Map<String, LootableContainerBlockEntity> 字慼 = new HashMap<>();
   public Class_214346eb 字慽 = new Class_214346eb();
   public Class_214346eb 字慾 = new Class_214346eb();
   public Class_214346eb 字慿 = new Class_214346eb();
   public Class_214346eb 字扗 = new Class_214346eb();
   public int 字托;
   public int 字扙 = -1;
   public boolean 字扚;
   public Consumer<String> 字憀;
   public Object 字憁;
   public Class_99a94486 字憂;
   public WardenStoragePurpose 字扞 = WardenStoragePurpose.deposit;
   public Class_4d1fce97 字憃 = Class_4d1fce97.deposit;
   public volatile boolean 字憄;
   public boolean 字扡;
   public boolean 字扢;
   public boolean 字憅;
   public int 字憆;
   public Vec3d 字憇;
   public BlockPos 字憈;
   public BlockPos 字憉;
   public String 字憊 = "Разгрузка на складе";

   public Class_5bf681bc(Object var1, Class_99a94486 var2, Consumer<String> var3) {
      this.字憁 = var1;
      this.字憂 = var2;
      this.字憀 = var3;
   }

   public void 方峯(WardenStoragePurpose var1) {

      this.字扞 = var1;
      this.字憃 = var1 != WardenStoragePurpose.deposit ? Class_4d1fce97.supplies : Class_4d1fce97.deposit;
      this.字慼.clear();
      this.字扡 = false;
      this.字扢 = false;
      this.字托 = 0;
      this.字扚 = false;
      this.字扙 = -1;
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
      this.字扢 = false;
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

   public boolean 方崻() {

         return this.字扡;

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

         return WardenFlyText.status(this.字憊);

   }

   public boolean 方崸(MinecraftClient var1) {

         return var1.player != null && 方崁(var1);

   }

   public boolean 方崹(MinecraftClient var1) {

         return var1.player != null && !方峿(var1);

   }

   public boolean 方崷(MinecraftClient var1) {

         return var1.player != null && 方崃(var1, Class_5bf681bc::方峺) >= 0;

   }

   public void 方崄(MinecraftClient var1, Packet<?> var2) {

      this.字慻.方忁(var1, var2);
   }

   public void 方崈(MinecraftClient var1, Class_78640d19 var2, WardenStoragePurpose var3, boolean var4) {

      if (!this.字憄 || this.字扞 != var3) {
         this.方峯(var3);
      }

      boolean var5 = var2.supply_anarchy() == var2.anarchy();
      this.字憇 = null;
      this.字憈 = null;
      this.字憉 = null;
      this.字慻.方忆(var1);
      String var6 = this.字慻.方徿();
      if (!var6.isEmpty()) {
         this.字憀.accept(var6);
      } else if (this.字憃 != Class_4d1fce97.deposit && this.字憃 != Class_4d1fce97.supplies) {
         if (this.字憃 == Class_4d1fce97.equip) {
            if (var3 == WardenStoragePurpose.deposit && !var5 && 方峿(var1)) {
               this.字扡 = true;
               this.方峮(Class_4d1fce97.complete);
            } else {
               this.方峴(var1);
            }
         } else if (var3 == WardenStoragePurpose.supply && !var5) {
            if (this.字憃 != Class_4d1fce97.activate) {
               this.字憊 = "Подтверждаю активацию модификатора";
               if (!this.方嵆(var1)) {
                  if (!this.字憂.方峒(Items.FEATHER) && (!this.字扢 || 方崃(var1, Class_5bf681bc::方峺) >= 0 || !this.字慽.方怄(350L))) {
                     if (this.字慽.方怄(8000L)) {
                        this.字憀.accept("Сервер не подтвердил активацию модификатора полёта");
                     }
                  } else {
                     this.方峮(Class_4d1fce97.complete);
                  }
               }
            } else if (!this.字憂.方峒(Items.FEATHER)) {
               int var16 = 方崃(var1, Class_5bf681bc::方峺);
               if (var16 < 0) {
                  this.字憀.accept("В инвентаре нет модификатора полёта");
               } else if (this.方嵁(var1, var16)) {
                  this.字扢 = true;
                  this.方峮(Class_4d1fce97.flight);
               }
            } else {
               this.方峮(Class_4d1fce97.complete);
            }
         } else if (var4) {
            this.方峮(Class_4d1fce97.complete);
         } else if (this.字憃 != Class_4d1fce97.activate) {
            this.字憊 = "Включаю полёт";
            if (!this.方嵆(var1)) {
               if (this.字慿.方怃(1200L)) {
                  Class_21abd31a.方屦(var1, "fly");
               }

               if (this.字慽.方怄(var3 == WardenStoragePurpose.deposit && !var5 ? 3200L : 5000L)) {
                  if (var3 == WardenStoragePurpose.deposit && !var5) {
                     this.字扡 = true;
                     this.方峮(Class_4d1fce97.complete);
                     return;
                  }

                  this.字憀.accept("Сервер не подтвердил полёт после снабжения");
               }
            }
         } else if (!this.字憂.方峒(Items.FEATHER)) {
            int var15 = 方崃(var1, Class_5bf681bc::方峺);
            if (var15 >= 0) {
               if (this.方嵁(var1, var15)) {
                  this.字扢 = true;
                  this.方峮(Class_4d1fce97.flight);
               }
            } else if (var3 == WardenStoragePurpose.deposit && !var5) {
               this.方峮(Class_4d1fce97.flight);
            } else {
               this.字憀.accept("В инвентаре нет модификатора полёта");
            }
         } else {
            this.方峮(Class_4d1fce97.flight);
         }
      } else if (this.字憃 == Class_4d1fce97.deposit && !this.字慻.方徻() && !方崁(var1)) {
         this.方峮(!var5 ? Class_4d1fce97.equip : Class_4d1fce97.supplies);
      } else if (this.字憃 == Class_4d1fce97.supplies && !this.字慻.方徻() && !this.字慽.方怄(150L)) {
         this.字憊 = "Перехожу к снабжению";
      } else {
         if (this.字慾.方怃(200L)) {
            this.字慼.clear();
            Class_d214f2c6.方徶(var1.world, Class_3a810343.方德(var1.world), var1.player.getEntityPos(), (var2x, var3x) -> {
               if (var1.world.getBlockEntity(var2x.getPos()) == var2x) {
                  this.字慼.put(var3x.strip(), var2x);
               }
            });
         }

         boolean var7 = var5 && var4;
         keepFeather = !var7 && !this.字憂.方峒(Items.FEATHER);
         if (this.字憃 == Class_4d1fce97.supplies && !方峿(var1) && !this.方峾(var1, var7) && 方峽(var1, var1.player.playerScreenHandler, 9, 45) < 0
               && (!keepFeather || feathers(var1.player.playerScreenHandler, 9) <= 1)) {
            this.字慻.方徽(var1);
            this.方峮(Class_4d1fce97.equip);
         } else {
            String var8 = this.字憃 != Class_4d1fce97.deposit ? var2.supply_container() : var2.loot_container();
            LootableContainerBlockEntity var9 = this.字慼.get(var8);
            if (var9 != null && var1.world.getBlockEntity(var9.getPos()) == var9) {
               this.字憈 = Class_d214f2c6.方徳(var1.world, var9, var1.player.getEyePos());
               double var10 = Class_b8cd39f2.方徙(var1);
               VoxelShape var12 = var1.world.getBlockState(this.字憈).getOutlineShape(var1.world, this.字憈);
               Box var13 = !var12.isEmpty() ? var12.getBoundingBox().offset(this.字憈) : new Box(this.字憈);
               Vec3d var14 = Class_29e291c2.方徫(var13.contract(0.05), var1.player.getEyePos());
               if (!this.字慻.方徻()) {
                  this.字憇 = Class_b8cd39f2.方徚(var1, this.字憈, var1.player.getEntityPos(), var10);
                  this.字憊 = "Подлетаю к сундуку «".concat(String.valueOf(var8)).concat("»");
                  if (var1.player.getEyePos().squaredDistanceTo(var14) > var10 * var10) {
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
                     this.方峲(var1, var5);
                  }
               } else {
                  this.字憊 = "Жду ответ сундука «".concat(String.valueOf(var8)).concat("»");
               }
            } else {
               this.字憊 = "Ищу сундук с табличкой «".concat(String.valueOf(var8)).concat("»");
               if (this.字慽.方怄(5000L)) {
                  this.字憀.accept("Не найден сундук с табличкой «".concat(String.valueOf(var8)).concat("»"));
               }
            }
         }
      }
   }

   public static int 方嵄(MinecraftClient var0) {

      int var1 = 0;

      for (int var2 = 9; var2 < 45; var2++) {
         ItemStack var3 = var0.player.playerScreenHandler.getSlot(var2).getStack();
         if (方峺(var3)) {
            var1 += var3.getCount();
         }
      }

      return var1;
   }

   public boolean 方嵆(MinecraftClient var1) {

      if (this.字扢 && !this.字憂.方峒(Items.FEATHER)) {
         int var2 = 方嵄(var1);
         boolean var3 = this.字扙 >= 0 && var2 < this.字扙;
         if (this.字扚 || !var3 && var2 != 0 && this.字托 < 4 && this.字扗.方怄(900L)) {
            int var4 = 方崃(var1, Class_5bf681bc::方峺);
            if (var4 >= 0) {
               this.字扚 = true;
               this.字憊 = "Повторно активирую модификатор полёта";
               if (this.方嵁(var1, var4)) {
                  this.字扚 = false;
                  return true;
               } else {
                  return true;
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean 方嵁(MinecraftClient var1, int var2) {

      if (var1.player.currentScreenHandler == var1.player.playerScreenHandler) {
         if (var1.player.playerScreenHandler.getCursorStack().isEmpty()) {
            if (方峺(var1.player.playerScreenHandler.getSlot(44).getStack())) {
               if (var1.player.getInventory().getSelectedSlot() == 8) {
                  if (this.字扗.方怄(100L)) {
                     this.字扙 = 方嵄(var1);
                     this.字托++;
                     this.字扗.方怈();
                     float var3 = !Class_182ebe02.方彸(var1.player) ? var1.player.getYaw() : Class_182ebe02.方徊();
                     Class_4e44cff2 var4 = new Class_4e44cff2(90.0F, var3);
                     Class_182ebe02.方彺(this.字憁, var1.player, var3, 90.0F, 2);
                     var1.player.networkHandler.sendPacket(new PlayerInputC2SPacket(new PlayerInput(false, false, false, false, false, true, false)));
                     this.字憂.方峑(Items.FEATHER);
                     Class_f2de759c.方徤(var1, var4);
                     var1.player.networkHandler.sendPacket(new PlayerInputC2SPacket(var1.player.input.playerInput));
                     return true;
                  } else {
                     return false;
                  }
               } else {
                  var1.player.getInventory().setSelectedSlot(8);
                  Class_1e0f2f65.方忤(var1, 8);
                  this.字扗.方怈();
                  return false;
               }
            } else {
               var1.interactionManager.clickSlot(0, var2, 8, SlotActionType.SWAP, var1.player);
               var1.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(0));
               this.字扗.方怈();
               return false;
            }
         } else {
            return false;
         }
      } else {
         var1.player.closeHandledScreen();
         this.字扗.方怈();
         return false;
      }
   }

   public void 方峲(MinecraftClient var1, boolean var2) {

      ScreenHandler var3 = var1.player.currentScreenHandler;
      int var4 = this.字慻.方徾();
      this.字憊 = "Складываю добычу в сундук";

      for (int var5 = var4; var5 < var3.slots.size(); var5++) {
         ItemStack var6 = var3.getSlot(var5).getStack();
         if (!var6.isEmpty() && !方崂(var6) && !方峺(var6) && !方峹(var6) && !KTLeave.isDamagePotion(var6)) {
            if (方峻(var3, var4, var6)) {
               this.字慻.方忂(var1, var5);
               return;
            }

            this.字憀.accept("Сундук для добычи заполнен; предметы оставлены в инвентаре");
            return;
         }
      }

      this.字慻.方徽(var1);
      this.方峮(!var2 ? Class_4d1fce97.equip : Class_4d1fce97.supplies);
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

   private static int feathers(ScreenHandler handler, int start) {
      int total = 0;
      for (int i = start; i < handler.slots.size() && i < start + 36; i++) {
         ItemStack item = handler.getSlot(i).getStack();
         if (方峺(item)) total += item.getCount();
      }
      return total;
   }

   private boolean returnExtraFeathers(MinecraftClient mc, ScreenHandler handler, int slots) {
      if (!keepFeather || !this.字慻.方心()) return false;
      if (!handler.getCursorStack().isEmpty()) return true;
      int count = feathers(handler, slots);
      if (count <= 1) return false;
      int from = 方峼(handler, slots, handler.slots.size(), Class_5bf681bc::方峺);
      if (from < 0) return false;
      ItemStack stack = handler.getSlot(from).getStack();
      this.字憊 = "Складываю лишние модификаторы полёта в снабжение";
      if (stack.getCount() < count && 方峻(handler, slots, stack)) {
         this.字慻.方忂(mc, from);
         return true;
      }
      if (stack.getCount() == count) {
         for (int i = 0; i < slots; i++) {
            var slot = handler.getSlot(i);
            ItemStack dest = slot.getStack();
            if (!dest.isEmpty() && (!ItemStack.areItemsAndComponentsEqual(stack, dest)
                  || dest.getCount() + count - 1 > slot.getMaxItemCount(stack))) continue;
            mc.interactionManager.clickSlot(handler.syncId, from, 0, SlotActionType.PICKUP, mc.player);
            mc.interactionManager.clickSlot(handler.syncId, from, 1, SlotActionType.PICKUP, mc.player);
            mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.PICKUP, mc.player);
            return true;
         }
      }
      this.字憀.accept("Сундук снабжения заполнен; лишние модификаторы оставлены в инвентаре");
      return true;
   }

   public boolean 方崀(MinecraftClient var1) {

      ScreenHandler var2 = var1.player.currentScreenHandler;
      int var3 = this.字慻.方徾();
      if (returnExtraFeathers(var1, var2, var3)) return true;
      int var4 = 方峽(var1, var2, var3, var2.slots.size());
      if (var4 >= 0) {
         this.字憊 = "Складываю элитры и модификаторы в снабжение";
         if (方峻(var2, var3, var2.getSlot(var4).getStack())) {
            this.字慻.方忂(var1, var4);
            return true;
         } else {
            this.字憀.accept("Сундук снабжения заполнен; лишние элитры и модификаторы оставлены в инвентаре");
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
      this.字憊 = !var2 ? "Беру модификатор полёта" : "Беру элитры из снабжения";
      if (var4 >= 0) {
         this.字慻.方忂(var1, var4);
      } else {
         this.字憀.accept(!var2 ? "В сундуке снабжения нет модификатора полёта" : "В сундуке снабжения нет исправных элитр");
      }
   }

   public void 方峴(MinecraftClient var1) {

      this.字憊 = "Надеваю элитры";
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
                  this.字憀.accept("В инвентаре нет исправных элитр для экипировки");
               }
            }
         } else {
            if (this.字慽.方怄(1500L)) {
               this.方峸(var1, "элитры не появились в слоте нагрудника");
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
         this.字憅 = (boolean)false;
         this.字慽.方怈();
      } else {
         this.字憀.accept("Сервер не подтвердил надевание элитр (".concat(String.valueOf(var2)).concat(")"));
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

   public int 方峽(MinecraftClient var0, ScreenHandler var1, int var2, int var3) {

      boolean var4 = 方峷(var0);
      boolean var5 = keepFeather;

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
