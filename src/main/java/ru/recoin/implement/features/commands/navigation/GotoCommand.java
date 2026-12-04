package ru.recoin.implement.features.commands.navigation;

import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.tasks.ElytraGotoTask;
import ru.recoin.common.navigation.tasks.GotoTask;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

public class GotoCommand extends NavChatCommand {
   public GotoCommand() {
      super("goto", "Перемещение к координатам через Baritone", "#goto <x> <y> <z> | #goto <x> <z> | #goto elytra <x> <y> <z> | #goto stop");
   }

   @Override
   public void run(String[] args) {
      if (args.length < 1) {
         this.sendChat("§9[Baritone] §cИспользование: §f#goto <x> <y> <z> §7| §f#goto <x> <z> §7| §f#goto elytra <x> <y> <z> §7| §f#goto stop");
      } else if (args[0].equalsIgnoreCase("stop") || args[0].equalsIgnoreCase("cancel")) {
         NavigationManager.getInstance().stopTask();
      } else if (args[0].equalsIgnoreCase("elytra")) {
         this.handleElytraGoto(args);
      } else {
         if (args.length >= 3) {
            try {
               int x = Integer.parseInt(args[0]);
               int y = Integer.parseInt(args[1]);
               int z = Integer.parseInt(args[2]);
               this.ensureBaritoneEnabled();
               NavigationManager.getInstance().startTask(new GotoTask(new BlockPos(x, y, z)));
               return;
            } catch (NumberFormatException var6) {
            }
         } else if (args.length == 2) {
            try {
               int x = Integer.parseInt(args[0]);
               int z = Integer.parseInt(args[1]);
               this.ensureBaritoneEnabled();
               NavigationManager.getInstance().startTask(new GotoTask(x, z));
               return;
            } catch (NumberFormatException var5) {
            }
         }

         this.sendChat("§9[Baritone] §cНеверные координаты. Пример: §f#goto 100 64 -200 §7или §f#goto 100 -200");
      }
   }

   private void handleElytraGoto(String[] args) {
      if (args.length < 2) {
         this.sendChat("§9[Baritone] §cИспользование: §f#goto elytra <x> <y> <z> §7| §f#goto elytra <x> <z> §7| §f#goto stop");
      } else if (args[1].equalsIgnoreCase("stop") || args[1].equalsIgnoreCase("cancel")) {
         NavigationManager.getInstance().stopTask();
      } else {
         if (args.length >= 4) {
            try {
               int x = Integer.parseInt(args[1]);
               int y = Integer.parseInt(args[2]);
               int z = Integer.parseInt(args[3]);
               this.ensureBaritoneEnabled();
               NavigationManager.getInstance().startTask(new ElytraGotoTask(new BlockPos(x, y, z)));
               return;
            } catch (NumberFormatException var6) {
            }
         } else if (args.length == 3) {
            try {
               int x = Integer.parseInt(args[1]);
               int z = Integer.parseInt(args[2]);
               this.ensureBaritoneEnabled();
               NavigationManager.getInstance().startTask(new ElytraGotoTask(x, z));
               return;
            } catch (NumberFormatException var5) {
            }
         }

         this.sendChat("§9[Baritone] §cНеверные координаты. Пример: §f#goto elytra 100 64 -200 §7или §f#goto elytra 100 -200");
      }
   }

   private void ensureBaritoneEnabled() {
      if (Baritone.INSTANCE != null && !Baritone.INSTANCE.isState()) {
         Baritone.INSTANCE.setState(true);
      }
   }

   @Override
   public List<String> complete(String[] args) {
      MinecraftClient mc = MinecraftClient.getInstance();
      BlockPos pos = mc.player != null ? mc.player.getBlockPos() : null;
      if (args.length == 1) {
         List<String> list = new ArrayList<>();
         list.add("stop");
         list.add("elytra");
         if (pos != null) {
            list.add(String.valueOf(pos.getX()));
         }

         return list;
      } else {
         if (args[0].equalsIgnoreCase("elytra")) {
            if (args.length == 2) {
               List<String> list = new ArrayList<>();
               list.add("stop");
               if (pos != null) {
                  list.add(String.valueOf(pos.getX()));
               }

               return list;
            }

            if (args.length == 3 && pos != null) {
               return List.of(String.valueOf(pos.getY()));
            }

            if (args.length == 4 && pos != null) {
               return List.of(String.valueOf(pos.getZ()));
            }
         } else if (!args[0].equalsIgnoreCase("stop")) {
            if (args.length == 2 && pos != null) {
               return List.of(String.valueOf(pos.getY()), String.valueOf(pos.getZ()));
            }

            if (args.length == 3 && pos != null) {
               return List.of(String.valueOf(pos.getZ()));
            }
         }

         return List.of();
      }
   }
}
