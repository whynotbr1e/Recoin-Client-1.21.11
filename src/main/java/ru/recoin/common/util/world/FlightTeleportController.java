package ru.recoin.common.util.world;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket.PositionAndOnGround;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class FlightTeleportController implements ru.recoin.common.QuickImports {
   private static void message(String value) { if (mc.player != null) mc.player.sendMessage(net.minecraft.text.Text.literal(value), false); }
   private static boolean active;
   private static boolean underground;
   private static boolean finishing;
   private static int targetX;
   private static int targetZ;
   private static int waitTicks;
   private static Vec3d pendingPosition;
   private static ClientWorld teleportWorld;
   private static boolean silent;

   private static int findSurfaceY() {
      for (int index = mc.world.getHeight() - 1; index >= 0; index--) {
         if (hasCollision(new BlockPos(targetX, index, targetZ))) {
            return index;
         }
      }

      return (Integer.MIN_VALUE);
   }

   public static void tick() {
      if (active) {
         if (mc.player == null || mc.world == null || mc.world != teleportWorld) {
            reset();
         } else if (!mc.player.getAbilities().flying) {
            reset();
         } else if (waitTicks > 0) {
            waitTicks--;
         } else {
            if (pendingPosition != null) {
               if (!mc.player.getBlockPos().equals(BlockPos.ofFloored(pendingPosition))) {
                  mc.player.setPosition(pendingPosition.x, pendingPosition.y, pendingPosition.z);
                  ru.recoin.common.util.entity.PlayerIntersectionUtil.sendPacketWithOutEvent(new PositionAndOnGround(pendingPosition.x, pendingPosition.y, pendingPosition.z, false, mc.player.horizontalCollision));
                  waitTicks = 2;
                  return;
               }

               pendingPosition = null;
               if (finishing) {
                  if (!silent) {
                     message("Телепортация завершена: " + targetX + " " + targetZ);
                  }

                  reset();
                  return;
               }

               underground = true;
            }

            if (isChunkLoaded(targetX + 0.5, targetZ + 0.5)) {
               int count = findSurfaceY();
               if (count == (Integer.MIN_VALUE)) {
                  message("Не найден блок на координатах " + targetX + " " + targetZ);
                  reset();
               } else {
                  finishing = true;
                  moveTo(targetX + 0.5, count, targetZ + 0.5);
               }
            } else if (!underground) {
               moveTo(mc.player.getX(), 1.0, mc.player.getZ());
            } else {
               double distance = mc.player.getX();
               double distance2 = mc.player.getY();
               double distance3 = mc.player.getZ();
               double distance4 = targetX + 0.5 - distance;
               double distance5 = targetZ + 0.5 - distance3;
               double distance6 = Math.hypot(distance4, distance5);
               if (!(distance6 < 1.0)) {
                  double distance7 = getLoadedTravelDistance(distance, distance3, distance4, distance5, distance6);
                  if (!(distance7 <= 1.0)) {
                     moveTo(distance + distance4 / distance6 * distance7, distance2, distance3 + distance5 / distance6 * distance7);
                  }
               }
            }
         }
      }
   }

   private static boolean hasCollision(BlockPos position) {
      return mc.world == null ? false : !mc.world.getBlockState(position).getCollisionShape(mc.world, position).isEmpty();
   }

   private static void moveTo(double distance, double distance2, double distance3) {
      pendingPosition = new Vec3d(distance, distance2, distance3);
      mc.player.setPosition(distance, distance2, distance3);
      ru.recoin.common.util.entity.PlayerIntersectionUtil.sendPacketWithOutEvent(new PositionAndOnGround(distance, distance2, distance3, false, mc.player.horizontalCollision));
      waitTicks = 2;
   }

   public static void reset() {
      active = false;
      underground = false;
      finishing = false;
      pendingPosition = null;
      teleportWorld = null;
      silent = false;
      waitTicks = 0;
   }

   private static boolean isChunkLoaded(double distance, double distance2) {
      int count = MathHelper.floor(distance) >> 4;
      int count2 = MathHelper.floor(distance2) >> 4;
      return mc.world.getChunkManager().getChunk(count, count2) != null;
   }

   public static void teleportTo(int count, int count2, boolean flag) {
      if (mc.player != null && mc.world != null) {
         reset();
         if (!mc.player.getAbilities().flying) {
            message("Вы не в режиме полета, телепорт невозможен");
         } else if (!World.isValid(new BlockPos(count, 1, count2))) {
            message("Координаты находятся за границей мира");
         } else {
            targetX = count;
            targetZ = count2;
            waitTicks = 0;
            pendingPosition = null;
            underground = false;
            finishing = false;
            teleportWorld = mc.world;
            silent = flag;
            active = true;
            if (!flag) {
               message("Телепортация на " + count + " " + count2);
            }
         }
      }
   }

   public static void teleport(int count, int count2) {
      teleportTo(count, count2, false);
   }

   private static double getLoadedTravelDistance(double distance, double distance2, double distance3, double distance4, double distance5) {
      double distance6 = distance3 / distance5;
      double distance7 = distance4 / distance5;
      double distance8 = 0.0;
      double distance9 = 0.0;

      while (distance9 <= distance5 && isChunkLoaded(distance + distance6 * distance9, distance2 + distance7 * distance9)) {
         distance8 = distance9++;
      }

      return distance8;
   }

   public static boolean isActive() {
      return active;
   }

   public static void teleportToPlayer(String text) {
      if (mc.player != null && mc.world != null) {
         reset();
         if (!mc.player.getAbilities().flying) {
            message("Вы не в режиме полета, телепорт невозможен");
         } else {
            PlayerEntity player2 = mc.world.getPlayers().stream().filter(target -> target.getName().getString().equals(text)).findFirst().orElse(null);
            if (player2 == null) {
               message("Игрок не найден");
            } else {
               Vec3d position = player2.getEntityPos();
               int count = (int)Math.floor(position.x);
               int count2 = (int)Math.floor(position.z);
               int count3 = (int)Math.floor(position.y);
               if (hasCollision(player2.getBlockPos().up())) {
                  ru.recoin.common.util.entity.PlayerIntersectionUtil.sendPacketWithOutEvent(new PositionAndOnGround(position.x, position.y, position.z, false, mc.player.horizontalCollision));
                  message("Попытка телепортации к " + text);
               } else {
                  for (int index = count3; index > 0; index--) {
                     BlockPos position2 = new BlockPos(count, index, count2);
                     if (hasCollision(position2)) {
                        ru.recoin.common.util.entity.PlayerIntersectionUtil.sendPacketWithOutEvent(new PositionAndOnGround(count + 0.5, index, count2 + 0.5, false, mc.player.horizontalCollision));
                        message("Попытка телепортации к " + text);
                        return;
                     }
                  }

                  message("Не найден блок под игроком " + text);
               }
            }
         }
      }
   }
}
