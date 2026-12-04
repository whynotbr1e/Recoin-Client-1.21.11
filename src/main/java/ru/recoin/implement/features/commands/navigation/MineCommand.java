package ru.recoin.implement.features.commands.navigation;

import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.selection.SelectionManager;
import ru.recoin.common.navigation.tasks.MineBlockTask;
import ru.recoin.common.navigation.tasks.MineSelectionTask;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.block.BlockState;

public class MineCommand extends NavChatCommand {
   private static final List<String> COMMON_BLOCKS = List.of(
      "ancient_debris",
      "diamond_ore",
      "deepslate_diamond_ore",
      "iron_ore",
      "deepslate_iron_ore",
      "gold_ore",
      "deepslate_gold_ore",
      "coal_ore",
      "deepslate_coal_ore",
      "copper_ore",
      "deepslate_copper_ore",
      "emerald_ore",
      "deepslate_emerald_ore",
      "nether_quartz_ore",
      "nether_gold_ore",
      "obsidian",
      "oak_log",
      "stone",
      "cobblestone"
   );

   public MineCommand() {
      super("mine", "Добыча блоков или выделенной области через Baritone", "#mine <x> <y> <z> [дист] | #mine <блок> [дист] | #mine sel [дист] | #mine stop");
   }

   @Override
   public void run(String[] args) {
      if (args.length < 1) {
         this.sendChat(
            "§9[Baritone] §cИспользование: §f#mine <x> <y> <z> [дист] §7| §f#mine <блок> [дист] §7| §f#mine sel [дист] §7| §f#mine stop"
         );
      } else if (args[0].equalsIgnoreCase("stop") || args[0].equalsIgnoreCase("cancel")) {
         NavigationManager.getInstance().stopTask();
      } else if (args[0].equalsIgnoreCase("sel")) {
         double reach = args.length >= 2 ? this.parseReach(args[1]) : this.getDefaultReach();
         this.handleSelMine(reach);
      } else {
         if (args.length >= 3) {
            try {
               int x = Integer.parseInt(args[0]);
               int y = Integer.parseInt(args[1]);
               int z = Integer.parseInt(args[2]);
               double reach = args.length >= 4 ? this.parseReach(args[3]) : this.getDefaultReach();
               this.ensureBaritoneEnabled();
               NavigationManager.getInstance().startTask(new MineBlockTask(new BlockPos(x, y, z), reach));
               return;
            } catch (NumberFormatException var20) {
            }
         }

         try {
            double reach = Double.parseDouble(args[0]);
            SelectionManager sel = SelectionManager.getInstance();
            if (sel.hasSelection()) {
               this.handleSelMine(reach);
            } else {
               if (Baritone.INSTANCE != null) {
                  Baritone.INSTANCE.blockReach.setValue((float) reach);
               }

               this.sendChat("§9[Baritone] §aДистанция копания установлена: §f" + reach);
            }
         } catch (NumberFormatException var19) {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player != null && mc.world != null) {
               String targetQuery = args[0].toLowerCase(Locale.ROOT);
               double reach = args.length >= 2 ? this.parseReach(args[1]) : this.getDefaultReach();
               BlockPos playerPos = mc.player.getBlockPos();
               BlockPos closest = null;
               double closestDist = Double.MAX_VALUE;
               int radius = 32;

               for (int dx = -radius; dx <= radius; dx++) {
                  for (int dy = -16; dy <= 16; dy++) {
                     for (int dz = -radius; dz <= radius; dz++) {
                        BlockPos pos = playerPos.add(dx, dy, dz);
                        BlockState state = mc.world.getBlockState(pos);
                        if (!state.isAir()) {
                           String id = Registries.BLOCK.getId(state.getBlock()).getPath().toLowerCase(Locale.ROOT);
                           if (id.contains(targetQuery)) {
                              double dist = playerPos.getSquaredDistance(pos);
                              if (dist < closestDist) {
                                 closestDist = dist;
                                 closest = pos;
                              }
                           }
                        }
                     }
                  }
               }

               if (closest != null) {
                  this.sendChat(
                     "§9[Baritone] §aНайден блок §f"
                        + targetQuery
                        + " §aна §f"
                        + closest.getX()
                        + " "
                        + closest.getY()
                        + " "
                        + closest.getZ()
                        + " §7(дистанция: §b"
                        + reach
                        + "§7)"
                  );
                  this.ensureBaritoneEnabled();
                  NavigationManager.getInstance().startTask(new MineBlockTask(closest, reach));
               } else {
                  this.sendChat("§9[Baritone] §cБлок §f" + targetQuery + " §cне найден поблизости (радиус " + radius + ")");
               }
            }
         }
      }
   }

   private void handleSelMine(double reach) {
      SelectionManager sel = SelectionManager.getInstance();
      if (!sel.hasSelection()) {
         this.sendChat("§9[Baritone] §cСначала установите обе точки (#baritone sel 1 и #baritone sel 2)");
      } else {
         this.ensureBaritoneEnabled();
         NavigationManager.getInstance().startTask(new MineSelectionTask(sel.getPos1(), sel.getPos2(), reach));
      }
   }

   private double getDefaultReach() {
      return Baritone.INSTANCE != null ? Baritone.INSTANCE.blockReach.getValue() : 3.6;
   }

   private double parseReach(String str) {
      try {
         double val = Double.parseDouble(str);
         if (val > 0.5) {
            return val;
         }
      } catch (NumberFormatException var4) {
      }

      return this.getDefaultReach();
   }

   private void ensureBaritoneEnabled() {
      if (Baritone.INSTANCE != null && !Baritone.INSTANCE.isState()) {
         Baritone.INSTANCE.setState(true);
      }
   }

   @Override
   public List<String> complete(String[] args) {
      if (args.length != 1) {
         return args.length == 2 && args[0].equalsIgnoreCase("sel") ? List.of("3.6", "4.5", "5.0") : List.of();
      }

      String prefix = args[0].toLowerCase(Locale.ROOT);
      List<String> list = new ArrayList<>();
      list.add("stop");
      list.add("sel");
      if (prefix.isEmpty()) {
         list.addAll(COMMON_BLOCKS);
      } else {
         for (Identifier key : Registries.BLOCK.getIds()) {
            String path = key.getPath();
            if (path.startsWith(prefix) && !list.contains(path)) {
               list.add(path);
               if (list.size() >= 30) {
                  break;
               }
            }
         }
      }

      return list;
   }
}
