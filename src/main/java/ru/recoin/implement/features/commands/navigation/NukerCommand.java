package ru.recoin.implement.features.commands.navigation;

import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.tasks.NukerTargets;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.tasks.NukerTask;
import ru.recoin.common.navigation.tasks.NukerTask.NukerMode;
import java.util.List;
import java.util.Locale;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.Registries;

public class NukerCommand extends NavChatCommand {
   private static final String PREFIX = "§b§lBaritone Nuker §7» ";

   public NukerCommand() {
      super(
         "nuker",
         "Разрушение блоков и тушение огня через Baritone",
         "#nuker add|remove <блок> | list | clear | fire [радиус] [дист] | all [радиус] [дист] | <блок> [радиус] [дист] | stop | on"
      );
   }

   @Override
   public void run(String[] args) {
      if (args.length < 1) {
         this.printUsage();
      } else {
         String sub = args[0].toLowerCase(Locale.ROOT);
         if (sub.equals("help")) {
            this.printUsage();
         } else if (sub.equals("add") || sub.equals("+")) {
            if (args.length < 2) {
               this.print("§cУкажите блок: §f#nuker add <блок>");
            } else {
               Block block = NukerTargets.findBlock(args[1]);
               if (block == null) {
                  this.print("§cБлок §f" + args[1] + " §cне найден!");
               } else {
                  boolean added = NukerTargets.addBlock(block);

                  if (added) {
                     this.print("§aБлок §f" + block.getName().getString() + " §aдобавлен в список Nuker");
                  } else {
                     this.print("§eБлок §f" + block.getName().getString() + " §eуже находится в списке");
                  }
               }
            }
         } else if (sub.equals("remove") || sub.equals("del") || sub.equals("delete") || sub.equals("-")) {
            if (args.length < 2) {
               this.print("§cУкажите блок: §f#nuker remove <блок>");
            } else {
               Block block = NukerTargets.findBlock(args[1]);
               if (block == null) {
                  this.print("§cБлок §f" + args[1] + " §cне найден!");
               } else {
                  if (NukerTargets.removeBlock(block)) {
                     this.print("§aБлок §f" + block.getName().getString() + " §aудален из списка Nuker");
                  } else {
                     this.print("§cБлок §f" + block.getName().getString() + " §cне найден в списке Nuker");
                  }
               }
            }
         } else if (sub.equals("list")) {
            List<String> list = NukerTargets.getAddedBlockNames();
            if (list.isEmpty()) {
               this.print("§7Список блоков Nuker пуст");
            } else {
               this.print("§fСписок целевых блоков (" + list.size() + "): §a" + String.join(", ", list));
            }
         } else if (sub.equals("clear") || sub.equals("reset")) {
            NukerTargets.clearBlocks();
            this.print("§aСписок блоков Nuker очищен");
         } else if (!sub.equals("on") && !sub.equals("start")) {
            if (!sub.equals("stop") && !sub.equals("off") && !sub.equals("cancel")) {
               double radius = 16.0;
               double reach = this.getDefaultReach();
               if (args.length >= 2) {
                  try {
                     radius = Math.max(2.0, Math.min(64.0, Double.parseDouble(args[1])));
                  } catch (NumberFormatException var8) {
                  }
               }

               if (args.length >= 3) {
                  reach = this.parseReach(args[2]);
               }

               if (sub.equals("fire") || sub.equals("огонь")) {
                  NukerTargets.addBlock(Blocks.FIRE);
                  this.start("Fire", NukerMode.FIRE, null, reach, radius);
                  this.print("§aТушение огня запущено §7(радиус: §b" + (int)radius + "§7, дистанция: §b" + reach + "§7)");
               } else if (!sub.equals("all") && !sub.equals("все") && !sub.equals("*")) {
                  Block block = NukerTargets.findBlock(args[0]);
                  if (block == null) {
                     this.print("§cБлок §f" + args[0] + " §cне найден!");
                  } else {
                     NukerTargets.addBlock(block);
                     this.start("List", NukerMode.CUSTOM, block, reach, radius);
                     this.print(
                        "§aРазрушение блока §f" + block.getName().getString() + " §aзапущено §7(радиус: §b" + (int)radius + "§7, дистанция: §b" + reach + "§7)"
                     );
                  }
               } else {
                  this.start("All", NukerMode.ALL, null, reach, radius);
                  this.print("§aРазрушение всех блоков запущено §7(радиус: §b" + (int)radius + "§7, дистанция: §b" + reach + "§7)");
               }
            } else {
               NavigationManager.getInstance().stopTask();

               this.print("§cNuker остановлен");
            }
         } else {
            this.start("List", NukerMode.LIST, null, this.getDefaultReach(), 16.0);
            this.printEnabled();
         }
      }
   }

   private void start(String mode, NukerMode taskMode, Block block, double reach, double radius) {
      if (block != null) {
         NavigationManager.getInstance().startTask(new NukerTask(taskMode, Registries.BLOCK.getId(block).getPath(), reach, radius, true, false, 0));
      } else {
         NavigationManager.getInstance().startTask(new NukerTask(taskMode, reach, radius, true, false, 0));
      }
   }

   private void printEnabled() {
      this.print("§aNuker включен §7(режим: §f" + "List" + "§7, целей: §b" + NukerTargets.getTargetBlocks().size() + "§7)");
   }

   private void printUsage() {
      this.print("§fИспользование:");
      this.sendChat(" §b#nuker add <блок> §7— §fдобавить блок в список (например: #nuker add fire)");
      this.sendChat(" §b#nuker remove <блок> §7— §fудалить блок из списка");
      this.sendChat(" §b#nuker list §7— §fпоказать список блоков");
      this.sendChat(" §b#nuker clear §7— §fочистить список блоков");
      this.sendChat(" §b#nuker fire [радиус] [дист] §7— §fтушить огонь вокруг");
      this.sendChat(" §b#nuker all [радиус] [дист] §7— §fломать все блоки вокруг");
      this.sendChat(" §b#nuker <блок> [радиус] [дист] §7— §fломать указанный блок");
      this.sendChat(" §b#nuker on §7/ §b#nuker stop §7— §fвключить / остановить Nuker");
   }

   private void print(String message) {
      this.sendChat("§b§lBaritone Nuker §7» " + message);
   }

   private double getDefaultReach() {
      return Baritone.INSTANCE != null ? Baritone.INSTANCE.blockReach.getValue() : 4.2;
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

   @Override
   public List<String> complete(String[] args) {
      if (args.length == 1) {
         return List.of("add", "remove", "list", "clear", "fire", "all", "stop", "on");
      }

      if (args.length == 2) {
         String sub = args[0].toLowerCase(Locale.ROOT);
         if (sub.equals("add")) {
            return NukerTargets.getAvailableBlockNames();
         }

         if (sub.equals("remove") || sub.equals("del") || sub.equals("delete")) {
            return NukerTargets.getAddedBlockNames();
         }

         if (sub.equals("fire") || sub.equals("all")) {
            return List.of("8", "16", "32");
         }
      }

      return List.of();
   }
}
