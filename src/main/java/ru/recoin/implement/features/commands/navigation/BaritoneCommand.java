package ru.recoin.implement.features.commands.navigation;

import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.selection.SelectionManager;
import ru.recoin.common.navigation.tasks.MineSelectionTask;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;

public class BaritoneCommand extends NavChatCommand {
   public BaritoneCommand() {
      super(
         "baritone", "Управление Baritone и селекцией", "#baritone sel 1|2|clear|mine | #baritone goto ... | #baritone mine ... | #baritone stop", List.of("b")
      );
   }

   @Override
   public void run(String[] args) {
      if (args.length < 1) {
         this.sendChat(
            "§9[Baritone] §cИспользование: §f#baritone sel 1|2|clear|mine §7| §f#baritone goto ... §7| §f#baritone mine ... §7| §f#baritone stop"
         );
      } else {
         String sub = args[0].toLowerCase();
         MinecraftClient mc = MinecraftClient.getInstance();
         switch (sub) {
            case "stop":
            case "cancel":
               NavigationManager.getInstance().stopTask();
               break;
            case "goto":
               String[] shiftedxx = new String[args.length - 1];
               System.arraycopy(args, 1, shiftedxx, 0, shiftedxx.length);
               NavChatCommand cmdxx = NavChatCommand.byName("goto");
               if (cmdxx != null) {
                  cmdxx.run(shiftedxx);
               }
               break;
            case "mine":
               String[] shiftedx = new String[args.length - 1];
               System.arraycopy(args, 1, shiftedx, 0, shiftedx.length);
               NavChatCommand cmdx = NavChatCommand.byName("mine");
               if (cmdx != null) {
                  cmdx.run(shiftedx);
               }
               break;
            case "nuker":
               String[] shifted = new String[args.length - 1];
               System.arraycopy(args, 1, shifted, 0, shifted.length);
               NavChatCommand cmd = NavChatCommand.byName("nuker");
               if (cmd != null) {
                  cmd.run(shifted);
               }
               break;
            case "reach":
               if (args.length >= 2) {
                  try {
                     double reach = Double.parseDouble(args[1]);
                     if (Baritone.INSTANCE != null) {
                        Baritone.INSTANCE.blockReach.setValue((float) reach);
                     }

                     this.sendChat("§9[Baritone] §aДистанция копания установлена: §f" + reach);
                  } catch (NumberFormatException e) {
                     this.sendChat("§9[Baritone] §cНеверное значение дистанции: " + args[1]);
                  }
               } else {
                  double reach = Baritone.INSTANCE != null ? Baritone.INSTANCE.blockReach.getValue() : 3.6;
                  this.sendChat("§9[Baritone] §fТекущая дистанция копания: §b" + reach);
               }
               break;
            case "sel":
               if (args.length < 2) {
                  this.sendChat("§9[Baritone] §cИспользование: §f#baritone sel 1 | 2 | clear | mine [дист]");
                  return;
               }

               String selSub = args[1].toLowerCase();
               SelectionManager sel = SelectionManager.getInstance();
               BlockPos targetPos = this.getTargetOrPlayerPos(mc);
               switch (selSub) {
                  case "1":
                     sel.setPos1(targetPos);
                     this.sendChat("§9[Baritone] §aТочка 1 установлена: §f" + targetPos.getX() + " " + targetPos.getY() + " " + targetPos.getZ());
                     return;
                  case "2":
                     sel.setPos2(targetPos);
                     this.sendChat("§9[Baritone] §aТочка 2 установлена: §f" + targetPos.getX() + " " + targetPos.getY() + " " + targetPos.getZ());
                     return;
                  case "clear":
                  case "reset":
                     sel.clear();
                     this.sendChat("§9[Baritone] §7Селекция очищена.");
                     return;
                  case "mine":
                     if (!sel.hasSelection()) {
                        this.sendChat("§9[Baritone] §cСначала установите обе точки (#baritone sel 1 и #baritone sel 2)");
                        return;
                     }

                     double reach = Baritone.INSTANCE != null ? Baritone.INSTANCE.blockReach.getValue() : 3.6;
                     if (args.length >= 3) {
                        try {
                           reach = Double.parseDouble(args[2]);
                        } catch (NumberFormatException var14) {
                        }
                     }

                     if (Baritone.INSTANCE != null && !Baritone.INSTANCE.isState()) {
                        Baritone.INSTANCE.setState(true);
                     }

                     NavigationManager.getInstance().startTask(new MineSelectionTask(sel.getPos1(), sel.getPos2(), reach));
                     return;
                  default:
                     this.sendChat("§9[Baritone] §cНеизвестное действие sel: §f" + selSub);
                     return;
               }
            default:
               this.sendChat("§9[Baritone] §cНеизвестная подкоманда: §f" + sub);
         }
      }
   }

   private BlockPos getTargetOrPlayerPos(MinecraftClient mc) {
      if (mc.crosshairTarget instanceof BlockHitResult bhr && bhr.getType() == Type.BLOCK) {
         return bhr.getBlockPos();
      } else {
         return mc.player != null ? mc.player.getBlockPos() : BlockPos.ORIGIN;
      }
   }

   @Override
   public List<String> complete(String[] args) {
      if (args.length == 1) {
         return List.of("sel", "goto", "mine", "nuker", "stop", "reach");
      }

      String sub = args[0].toLowerCase();
      if (sub.equals("sel")) {
         if (args.length == 2) {
            return List.of("1", "2", "clear", "mine");
         }

         if (args.length == 3 && args[1].equalsIgnoreCase("mine")) {
            return List.of("3.6", "4.5", "5.0");
         }
      } else if (sub.equals("reach")) {
         if (args.length == 2) {
            return List.of("3.6", "4.5", "5.0");
         }
      } else if (sub.equals("goto")) {
         NavChatCommand cmd = NavChatCommand.byName("goto");
         if (cmd != null && args.length > 1) {
            String[] shifted = new String[args.length - 1];
            System.arraycopy(args, 1, shifted, 0, shifted.length);
            return cmd.complete(shifted);
         }
      } else if (sub.equals("nuker")) {
         NavChatCommand cmd = NavChatCommand.byName("nuker");
         if (cmd != null && args.length > 1) {
            String[] shifted = new String[args.length - 1];
            System.arraycopy(args, 1, shifted, 0, shifted.length);
            return cmd.complete(shifted);
         }
      } else if (sub.equals("mine")) {
         NavChatCommand cmd = NavChatCommand.byName("mine");
         if (cmd != null && args.length > 1) {
            String[] shifted = new String[args.length - 1];
            System.arraycopy(args, 1, shifted, 0, shifted.length);
            return cmd.complete(shifted);
         }
      }

      return List.of();
   }
}
