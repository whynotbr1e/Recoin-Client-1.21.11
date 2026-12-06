package ru.recoin.common.util.wardentest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.HandSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;


public final class Class_f2de759c {
   public static void 方御(MinecraftClient var0, Hand var1, BlockHitResult var2) {
      if (var0.player != null && var0.world != null && var0.interactionManager != null && var2 != null) {
         net.minecraft.client.network.ClientPlayerInteractionManager var3 = var0.interactionManager;
         var3.sendSequencedPacket(var0.world, seq -> new net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket(var1, var2, seq));
      }
   }

   public static void 方徣(MinecraftClient var0, Hand var1) {
      if (var0.player != null && var1 == Hand.MAIN_HAND) {
         var0.player.networkHandler.sendPacket(new HandSwingC2SPacket(Hand.MAIN_HAND));
      }
   }

   public static void 方徢(MinecraftClient var0) {
      if (var0.player != null) {
         var0.player.networkHandler.sendPacket(new PlayerActionC2SPacket(Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
      }
   }

   public static boolean 方從(MinecraftClient var0, BlockPos var1, double var2, Class_4e44cff2 var4) {
      if (var0.player != null && var0.world != null && var0.interactionManager != null) {
         Vec3d var5 = var0.player.getEyePos();
         VoxelShape var6 = var0.world.getBlockState(var1).getOutlineShape(var0.world, var1);
         if (!var6.isEmpty()) {
            BlockHitResult var7 = var6.raycast(var5, var5.add(var4.direction(0.0).multiply(var2)), var1);
            if (var7 != null) {
               方御(var0, Hand.MAIN_HAND, var7);
               return true;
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

   public static boolean 方徟(MinecraftClient var0, BlockPos var1, double var2, Class_4e44cff2 var4) {
      if (var0.player != null && var0.world != null && var0.interactionManager != null) {
         Vec3d var5 = var0.player.getEyePos();
         Box var6 = new Box(var1);
         Vec3d var7 = (Vec3d)var6.raycast(var5, var5.add(var4.direction(0.0).multiply(var2))).orElse(null);
         if (var7 != null) {
            Direction var8 = 方徠(var6, var7);
            方御(var0, Hand.MAIN_HAND, new BlockHitResult(var7, var8, var1, false));
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static Direction 方徠(Box var0, Vec3d var1) {
      double var2 = Math.abs(var1.x - var0.minX);
      double var4 = Math.abs(var1.x - var0.maxX);
      double var6 = Math.abs(var1.y - var0.minY);
      double var8 = Math.abs(var1.y - var0.maxY);
      double var10 = Math.abs(var1.z - var0.minZ);
      double var12 = Math.abs(var1.z - var0.maxZ);
      double var14 = Math.min(Math.min(Math.min(var2, var4), Math.min(var6, var8)), Math.min(var10, var12));
      if (var14 != var2) {
         if (var14 != var4) {
            if (var14 != var6) {
               if (var14 != var8) {
                  return var14 != var10 ? Direction.SOUTH : Direction.NORTH;
               } else {
                  return Direction.UP;
               }
            } else {
               return Direction.DOWN;
            }
         } else {
            return Direction.EAST;
         }
      } else {
         return Direction.WEST;
      }
   }

   public static void 方徤(MinecraftClient var0, Class_4e44cff2 var1) {
      if (var0.interactionManager != null && var0.world != null) {
         net.minecraft.client.network.ClientPlayerInteractionManager var2 = var0.interactionManager;
         var2.sendSequencedPacket(var0.world, var1x -> new PlayerInteractItemC2SPacket(Hand.MAIN_HAND, var1x, var1.yaw(), var1.pitch()));
      }
   }
}
