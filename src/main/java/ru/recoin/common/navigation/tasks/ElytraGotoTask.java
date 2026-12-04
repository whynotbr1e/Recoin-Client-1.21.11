package ru.recoin.common.navigation.tasks;

import ru.recoin.common.navigation.NavMoveInput;
import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.NavRotationController;
import ru.recoin.common.navigation.pathfinding.MovementType;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.pathfinding.goals.GoalBlock;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.pathfinding.goals.GoalXZ;
import ru.recoin.common.navigation.control.NavInventory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.Hand;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.BlockState;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.util.math.Vec3d;

public class ElytraGotoTask implements NavTask {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final NavGoal goal;
   private final String name;
   private double targetX;
   private double targetY;
   private double targetZ;
   private BlockPos targetPos;
   private ElytraGotoTask.FlightState flightState = ElytraGotoTask.FlightState.EQUIP_CHECK;
   private boolean finished;
   private int takeoffTicks;
   private int equipWaitTicks;
   private int takeoffAttempts;
   private long lastFireworkTime;
   private boolean jumpRequested;
   private double minRecordedHDist = Double.MAX_VALUE;
   private List<PathNode> cachedPath = Collections.emptyList();
   private int pathUpdateCooldown;
   private int borderStuckTicks;
   private double lastTrackedX;
   private double lastTrackedZ;
   private int positionStuckTicks;
   private int waterStuckTicks;
   private int obstacleAvoidanceTicks;

   public ElytraGotoTask(BlockPos target) {
      this.goal = new GoalBlock(target);
      this.targetPos = target;
      this.targetX = target.getX() + 0.5;
      this.targetY = target.getY();
      this.targetZ = target.getZ() + 0.5;
      this.name = "ElytraGoto " + target.getX() + ", " + target.getY() + ", " + target.getZ();
   }

   public ElytraGotoTask(int x, int z) {
      this.goal = new GoalXZ(x, z);
      this.targetX = x + 0.5;
      this.targetY = 64.0;
      this.targetZ = z + 0.5;
      this.targetPos = new BlockPos(x, 64, z);
      this.name = "ElytraGoto " + x + ", " + z;
   }

   public ElytraGotoTask(NavGoal goal, String name) {
      this.goal = goal;
      this.name = name;
      this.resolveGoalCoordinates();
   }

   private void resolveGoalCoordinates() {
      if (this.goal instanceof GoalBlock gb) {
         this.targetPos = gb.getTarget();
         this.targetX = this.targetPos.getX() + 0.5;
         this.targetY = this.targetPos.getY();
         this.targetZ = this.targetPos.getZ() + 0.5;
      } else if (this.goal instanceof GoalXZ gxz) {
         int px = gxz.getX();
         int pz = gxz.getZ();
         int py = this.mc.player != null ? (int)this.mc.player.getY() : 64;
         this.targetPos = new BlockPos(px, py, pz);
         this.targetX = px + 0.5;
         this.targetY = py;
         this.targetZ = pz + 0.5;
      } else if (this.goal instanceof GoalNear gn) {
         this.targetPos = gn.getTarget();
         this.targetX = this.targetPos.getX() + 0.5;
         this.targetY = this.targetPos.getY();
         this.targetZ = this.targetPos.getZ() + 0.5;
      } else if (this.mc.player != null) {
         this.targetPos = this.mc.player.getBlockPos();
         this.targetX = this.targetPos.getX() + 0.5;
         this.targetY = this.targetPos.getY();
         this.targetZ = this.targetPos.getZ() + 0.5;
      }
   }

   @Override
   public void onStart() {
      this.finished = false;
      this.takeoffTicks = 0;
      this.equipWaitTicks = 0;
      this.takeoffAttempts = 0;
      this.lastFireworkTime = 0L;
      this.jumpRequested = false;
      this.borderStuckTicks = 0;
      this.positionStuckTicks = 0;
      this.waterStuckTicks = 0;
      this.obstacleAvoidanceTicks = 0;
      if (this.mc.player != null) {
         this.lastTrackedX = this.mc.player.getX();
         this.lastTrackedZ = this.mc.player.getZ();
      }

      this.minRecordedHDist = Double.MAX_VALUE;
      this.resolveGoalCoordinates();
      if (this.mc.player != null && this.mc.player.isGliding()) {
         this.flightState = ElytraGotoTask.FlightState.CRUISING;
      } else {
         this.flightState = ElytraGotoTask.FlightState.EQUIP_CHECK;
      }

      this.rebuildVisualPath();
   }

   @Override
   public void onTick() {
      if (this.mc.player != null && this.mc.world != null && !this.finished) {
         BlockPos playerPos = this.mc.player.getBlockPos();
         Vec3d pPos = this.mc.player.getEntityPos();
         BlockPos pPosFloored = BlockPos.ofFloored(pPos.x, pPos.y, pPos.z);
         double dx = this.targetX - pPos.x;
         double dz = this.targetZ - pPos.z;
         double hDist = Math.hypot(dx, dz);
         if (hDist < this.minRecordedHDist) {
            this.minRecordedHDist = hDist;
         }

         if (Math.abs(pPos.x - this.lastTrackedX) < 0.25 && Math.abs(pPos.z - this.lastTrackedZ) < 0.25) {
            this.positionStuckTicks++;
            if (this.positionStuckTicks > 80) {
               if (this.mc.world != null) {
                  WorldBorder border = this.mc.world.getWorldBorder();
                  if (border != null && border.getDistanceInsideBorder(this.mc.player) <= 5.0) {
                     this.finish();
                     return;
                  }
               }

               if (!this.mc.player.isGliding() && this.mc.player.isOnGround()) {
                  this.flightState = ElytraGotoTask.FlightState.TAKEOFF_PREPARE;
                  this.takeoffAttempts = 0;
                  this.positionStuckTicks = 0;
               } else if (this.positionStuckTicks > 160) {
                  this.finish();
                  return;
               }
            }
         } else {
            this.positionStuckTicks = 0;
            this.lastTrackedX = pPos.x;
            this.lastTrackedZ = pPos.z;
         }

         if (!(hDist <= 5.5)
            && (!(this.minRecordedHDist <= 15.0) || !(hDist > this.minRecordedHDist + 3.0))
            && !this.goal.isInGoal(playerPos)
            && !this.goal.isInGoal(pPosFloored)
            && !this.goal.isInGoal(playerPos.down())
            && !this.goal.isInGoal(playerPos.up())) {
            if (this.pathUpdateCooldown <= 0) {
               this.rebuildVisualPath();
               this.pathUpdateCooldown = 20;
            } else {
               this.pathUpdateCooldown--;
            }

            switch (this.flightState) {
               case EQUIP_CHECK:
                  this.handleEquipCheck();
                  break;
               case TAKEOFF_PREPARE:
                  this.handleTakeoffPrepare();
                  break;
               case TAKEOFF_JUMP:
                  this.handleTakeoffJump();
                  break;
               case CRUISING:
                  this.handleCruising(hDist, dx, dz);
                  break;
               case DESCENDING:
                  this.handleDescending(hDist, dx, dz);
                  break;
               case LANDING:
                  this.handleLanding(hDist);
                  break;
               case FINISHED:
                  this.finish();
            }
         } else {
            this.finish();
         }
      }
   }

   private void handleEquipCheck() {
      if (this.mc.player != null) {
         ItemStack chest = this.mc.player.getEquippedStack(EquipmentSlot.CHEST);
         if (chest.isOf(Items.ELYTRA)) {
            this.flightState = ElytraGotoTask.FlightState.TAKEOFF_PREPARE;
         } else {
            boolean autoEquip = Baritone.INSTANCE == null || Baritone.INSTANCE.elytraAutoEquip.isValue();
            if (!autoEquip) {
               NavigationManager.getInstance().failTask("Элитры не надеты");
            } else {
               int slot = NavInventory.findItem(Items.ELYTRA);
               if (slot != -1) {
                  NavInventory.quickMove(slot < 9 ? slot + 36 : slot);
                  this.equipWaitTicks = 5;
                  this.flightState = ElytraGotoTask.FlightState.TAKEOFF_PREPARE;
               } else {
                  NavigationManager.getInstance().failTask("Элитры не найдены в инвентаре");
               }
            }
         }
      }
   }

   private void handleTakeoffPrepare() {
      if (this.equipWaitTicks > 0) {
         this.equipWaitTicks--;
      } else if (this.mc.player.isGliding()) {
         this.flightState = ElytraGotoTask.FlightState.CRUISING;
      } else {
         int fwSlot = NavInventory.findItem(Items.FIREWORK_ROCKET);
         boolean hasOffhand = this.mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET);
         if (fwSlot == -1 && !hasOffhand) {
            this.finish();
         } else {
            double dx = this.targetX - this.mc.player.getX();
            double dz = this.targetZ - this.mc.player.getZ();
            float targetYaw = (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            NavRotationController rot = NavigationManager.getInstance().getRotationController();
            rot.setTarget(targetYaw, -45.0F);
            rot.update();
            this.jumpRequested = true;
            this.takeoffTicks = 0;
            this.flightState = ElytraGotoTask.FlightState.TAKEOFF_JUMP;
         }
      }
   }

   private void handleTakeoffJump() {
      this.takeoffTicks++;
      double dx = this.targetX - this.mc.player.getX();
      double dz = this.targetZ - this.mc.player.getZ();
      float targetYaw = (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      NavRotationController rot = NavigationManager.getInstance().getRotationController();
      rot.setTarget(targetYaw, -45.0F);
      rot.update();
      if (!this.mc.player.isOnGround()) {
         if (this.mc.player.networkHandler != null) {
            this.mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(this.mc.player, Mode.START_FALL_FLYING));
         }

         this.mc.player.startGliding();
      }

      if (!this.mc.player.isGliding() && this.takeoffTicks < 3) {
         if (this.takeoffTicks > 25) {
            this.takeoffAttempts++;
            this.jumpRequested = false;
            if (this.takeoffAttempts > 3) {
               this.finish();
            } else {
               this.flightState = ElytraGotoTask.FlightState.TAKEOFF_PREPARE;
               this.equipWaitTicks = 10;
            }
         }
      } else {
         this.fireFirework();
         this.lastFireworkTime = System.currentTimeMillis();
         this.jumpRequested = false;
         this.flightState = ElytraGotoTask.FlightState.CRUISING;
      }
   }

   private void handleCruising(double hDist, double dx, double dz) {
      if (!this.mc.player.isTouchingWater() && !this.mc.player.isSubmergedInWater()) {
         this.waterStuckTicks = 0;
      } else {
         this.waterStuckTicks++;
         if (this.waterStuckTicks > 15) {
            this.finish();
            return;
         }
      }

      if (!this.mc.player.isGliding()) {
         if (this.mc.player.isOnGround()) {
            if (hDist <= 8.0) {
               this.finish();
            } else {
               this.flightState = ElytraGotoTask.FlightState.TAKEOFF_PREPARE;
            }

            return;
         }

         if (this.mc.player.isTouchingWater() || this.mc.player.isSubmergedInWater()) {
            this.jumpRequested = true;
            this.flightState = ElytraGotoTask.FlightState.TAKEOFF_PREPARE;
            return;
         }

         if (this.mc.player.networkHandler != null) {
            this.mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(this.mc.player, Mode.START_FALL_FLYING));
         }

         this.mc.player.startGliding();
      }

      if (hDist <= 65.0) {
         this.flightState = ElytraGotoTask.FlightState.DESCENDING;
      } else {
         boolean autoFw = Baritone.INSTANCE == null || Baritone.INSTANCE.autoFireworks.isValue();
         long interval = Baritone.INSTANCE != null ? Baritone.INSTANCE.fireworkInterval.getInt() : 2000L;
         Vec3d vel = this.mc.player.getVelocity();
         double speed = vel.length();
         double hSpeed = Math.hypot(vel.x, vel.z);
         long now = System.currentTimeMillis();
         if (this.obstacleAvoidanceTicks > 0) {
            this.obstacleAvoidanceTicks--;
            NavRotationController rot = NavigationManager.getInstance().getRotationController();
            rot.setTarget(rot.getTargetYaw(), -65.0F);
            rot.update();
            if (this.obstacleAvoidanceTicks == 12 && now - this.lastFireworkTime >= 700L) {
               this.fireFirework();
               this.lastFireworkTime = now;
            }
         } else if (this.isObstacleAhead(16.0)) {
            this.obstacleAvoidanceTicks = 18;
            NavRotationController rot = NavigationManager.getInstance().getRotationController();
            rot.setTarget(rot.getTargetYaw(), -65.0F);
            rot.update();
            if (now - this.lastFireworkTime >= 700L) {
               this.fireFirework();
               this.lastFireworkTime = now;
            }
         } else {
            float configAlt = Baritone.INSTANCE != null ? Baritone.INSTANCE.flightAltitude.getValue() : 130.0F;
            double desiredY = Math.min(195.0, Math.max(configAlt, this.targetY + 15.0));
            float targetYaw = (float)MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            double aheadObstacleY = this.getTerrainHeightAhead(this.mc.player.getEntityPos(), targetYaw, 35.0);
            if (aheadObstacleY + 12.0 > desiredY) {
               desiredY = Math.min(195.0, aheadObstacleY + 12.0);
            }

            double curY = this.mc.player.getY();
            if (curY >= 195.0) {
               desiredY = Math.min(desiredY, 185.0);
            }

            double lookDist = Math.min(45.0, Math.max(15.0, hDist));
            double dirX = dx / hDist;
            double dirZ = dz / hDist;
            Vec3d lookPoint = new Vec3d(this.mc.player.getX() + dirX * lookDist, desiredY, this.mc.player.getZ() + dirZ * lookDist);
            NavRotationController rot = NavigationManager.getInstance().getRotationController();
            rot.lookAt(lookPoint);
            float clampedPitch = MathHelper.clamp(rot.getTargetPitch(), -25.0F, 12.0F);
            rot.setTarget(rot.getTargetYaw(), clampedPitch);
            rot.update();
            if (this.mc.world != null) {
               WorldBorder border = this.mc.world.getWorldBorder();
               if (border != null) {
                  double distToBorder = border.getDistanceInsideBorder(this.mc.player);
                  if (distToBorder <= 4.0) {
                     this.finish();
                     return;
                  }
               }
            }

            if (this.mc.player.horizontalCollision || speed < 0.15 && this.takeoffTicks > 20) {
               this.borderStuckTicks++;
               if (this.mc.world != null) {
                  WorldBorder border = this.mc.world.getWorldBorder();
                  if (border != null && border.getDistanceInsideBorder(this.mc.player) <= 5.0) {
                     this.finish();
                     return;
                  }
               }

               if (this.borderStuckTicks > 4) {
                  rot.setTarget(rot.getTargetYaw(), -40.0F);
                  rot.update();
                  if (now - this.lastFireworkTime >= 1000L) {
                     this.fireFirework();
                     this.lastFireworkTime = now;
                  }

                  if (this.borderStuckTicks > 35 && this.mc.player.isOnGround()) {
                     this.flightState = ElytraGotoTask.FlightState.TAKEOFF_PREPARE;
                     this.borderStuckTicks = 0;
                     this.takeoffAttempts = 0;
                  }
               }
            } else {
               this.borderStuckTicks = 0;
            }

            if (autoFw && curY < 195.0 && now - this.lastFireworkTime >= Math.max(1600L, interval) && (hSpeed < 0.85 || curY < desiredY - 12.0 && speed < 0.95)
               )
             {
               this.fireFirework();
               this.lastFireworkTime = now;
            }
         }
      }
   }

   private void handleDescending(double hDist, double dx, double dz) {
      if (!(hDist <= 7.0) && !this.mc.player.isOnGround()) {
         if (this.mc.world != null) {
            WorldBorder border = this.mc.world.getWorldBorder();
            if (border != null) {
               double distToBorder = border.getDistanceInsideBorder(this.mc.player);
               if (distToBorder <= 4.0) {
                  this.finish();
                  return;
               }
            }
         }

         Vec3d targetPoint = new Vec3d(this.targetX, this.targetY + 1.0, this.targetZ);
         NavRotationController rot = NavigationManager.getInstance().getRotationController();
         rot.lookAt(targetPoint);
         float clampedPitch = MathHelper.clamp(rot.getTargetPitch(), -5.0F, 25.0F);
         rot.setTarget(rot.getTargetYaw(), clampedPitch);
         rot.update();
      } else {
         this.flightState = ElytraGotoTask.FlightState.LANDING;
      }
   }

   private void handleLanding(double hDist) {
      boolean autoLandSetting = Baritone.INSTANCE == null || Baritone.INSTANCE.autoLand.isValue();
      if (autoLandSetting && this.mc.player.isGliding()) {
         NavRotationController rot = NavigationManager.getInstance().getRotationController();
         rot.setTarget(this.mc.player.getYaw(), -10.0F);
         rot.update();
      }

      if (this.mc.player.isOnGround() || !this.mc.player.isGliding() || hDist <= 3.5) {
         this.finish();
      }
   }

   private void fireFirework() {
      if (this.mc.player != null) {
         if (this.mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET)) {
            if (this.mc.interactionManager != null) {
               this.mc.interactionManager.interactItem(this.mc.player, Hand.OFF_HAND);
            }
         } else {
            int slot = NavInventory.findItem(Items.FIREWORK_ROCKET);
            if (slot != -1) {
               NavInventory.useItem(Items.FIREWORK_ROCKET);
            }
         }
      }
   }

   private boolean isObstacleAhead(double maxDist) {
      if (this.mc.player != null && this.mc.world != null) {
         if (this.mc.player.horizontalCollision) {
            return true;
         }

         Vec3d eyePos = this.mc.player.getEyePos();
         Vec3d lookDir = this.mc.player.getRotationVec(1.0F);
         Vec3d vel = this.mc.player.getVelocity();
         double speed = vel.length();
         Vec3d moveDir = speed > 0.1 ? vel.normalize() : lookDir;
         double d = 0.8;

         while (d <= maxDist) {
            Vec3d pLook = eyePos.add(lookDir.multiply(d));
            Vec3d pMove = eyePos.add(moveDir.multiply(d));
            if (!this.isSolidAt(pLook) && !this.isSolidAt(pLook.add(0.0, -0.6, 0.0)) && !this.isSolidAt(pLook.add(0.0, 0.6, 0.0))) {
               if (!this.isSolidAt(pMove) && !this.isSolidAt(pMove.add(0.0, -0.6, 0.0)) && !this.isSolidAt(pMove.add(0.0, 0.6, 0.0))) {
                  if (!this.isSolidAt(pLook.add(0.5, 0.0, 0.0))
                     && !this.isSolidAt(pLook.add(-0.5, 0.0, 0.0))
                     && !this.isSolidAt(pLook.add(0.0, 0.0, 0.5))
                     && !this.isSolidAt(pLook.add(0.0, 0.0, -0.5))) {
                     if (!this.isSolidAt(pMove.add(0.5, 0.0, 0.0))
                        && !this.isSolidAt(pMove.add(-0.5, 0.0, 0.0))
                        && !this.isSolidAt(pMove.add(0.0, 0.0, 0.5))
                        && !this.isSolidAt(pMove.add(0.0, 0.0, -0.5))) {
                        d += 0.8;
                        continue;
                     }

                     return true;
                  }

                  return true;
               }

               return true;
            }

            return true;
         }

         return false;
      } else {
         return false;
      }
   }

   private boolean isSolidAt(Vec3d pos) {
      if (this.mc.world == null) {
         return false;
      }

      BlockPos bp = BlockPos.ofFloored(pos);
      BlockState state = this.mc.world.getBlockState(bp);
      return !state.isAir() && !state.getCollisionShape(this.mc.world, bp).isEmpty();
   }

   private double getTerrainHeightAhead(Vec3d startPos, float yaw, double maxDist) {
      if (this.mc.world == null) {
         return startPos.y;
      }

      double rad = Math.toRadians(yaw);
      double fwdX = -Math.sin(rad);
      double fwdZ = Math.cos(rad);
      double maxHeight = startPos.y;

      for (double d = 5.0; d <= maxDist; d += 5.0) {
         double cx = startPos.x + fwdX * d;
         double cz = startPos.z + fwdZ * d;
         int cy = (int)Math.min(199.0, startPos.y + 25.0);

         for (int y = cy; y >= Math.max(-60.0, startPos.y - 20.0); y--) {
            BlockPos bp = BlockPos.ofFloored(cx, y, cz);
            if (!this.mc.world.getBlockState(bp).isAir()) {
               if (y > maxHeight) {
                  maxHeight = y;
               }
               break;
            }
         }
      }

      return maxHeight;
   }

   private void rebuildVisualPath() {
      if (this.mc.player != null) {
         List<PathNode> nodes = new ArrayList<>();
         BlockPos current = this.mc.player.getBlockPos();
         nodes.add(new PathNode(current, null, 0.0, 0.0, MovementType.ELYTRA_FLY));
         float configAlt = Baritone.INSTANCE != null ? Baritone.INSTANCE.flightAltitude.getValue() : 130.0F;
         double cruiseY = Math.min(200.0, Math.max(configAlt, this.targetY + 15.0));
         Vec3d p = this.mc.player.getEntityPos();
         double totalDist = Math.hypot(this.targetX - p.x, this.targetZ - p.z);
         if (totalDist > 20.0) {
            int segments = Math.min(16, Math.max(4, (int)(totalDist / 25.0)));

            for (int i = 1; i < segments; i++) {
               double t = (double)i / segments;
               double x = p.x + (this.targetX - p.x) * t;
               double z = p.z + (this.targetZ - p.z) * t;
               double y;
               if (t < 0.25) {
                  y = p.y + (cruiseY - p.y) * (t / 0.25);
               } else if (t > 0.75) {
                  y = cruiseY + (this.targetY - cruiseY) * ((t - 0.75) / 0.25);
               } else {
                  y = cruiseY;
               }

               nodes.add(new PathNode(BlockPos.ofFloored(x, y, z), null, 0.0, 0.0, MovementType.ELYTRA_FLY));
            }
         }

         nodes.add(new PathNode(this.targetPos, null, 0.0, 0.0, MovementType.ELYTRA_FLY));
         this.cachedPath = nodes;
      }
   }

   private void finish() {
      this.finished = true;
      this.flightState = ElytraGotoTask.FlightState.FINISHED;
      NavigationManager.getInstance().getRotationController().reset();
   }

   @Override
   public void onMoveInput(NavMoveInput event) {
      if (this.jumpRequested) {
         event.setJump(true);
      }
   }

   @Override
   public boolean isFinished() {
      return this.finished;
   }

   @Override
   public void onStop() {
      NavigationManager.getInstance().getRotationController().reset();
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public String getStatus() {
      if (this.finished) {
         return "Завершено";
      }

      return switch (this.flightState) {
         case EQUIP_CHECK -> "Проверка элитр";
         case TAKEOFF_PREPARE, TAKEOFF_JUMP -> "Взлёт на фейерверках";
         case CRUISING -> "Полёт на элитрах (Y=" + (this.mc.player != null ? (int)this.mc.player.getY() : 0) + ")";
         case DESCENDING -> "Снижение к цели";
         case LANDING -> "Посадка";
         case FINISHED -> "Завершено";
      };
   }

   @Override
   public NavGoal getGoal() {
      return this.goal;
   }

   @Override
   public List<PathNode> getPath() {
      return this.cachedPath;
   }

   public double getTargetX() {
      return this.targetX;
   }

   public double getTargetY() {
      return this.targetY;
   }

   public double getTargetZ() {
      return this.targetZ;
   }

   public BlockPos getTargetPos() {
      return this.targetPos;
   }

   private enum FlightState {
      EQUIP_CHECK,
      TAKEOFF_PREPARE,
      TAKEOFF_JUMP,
      CRUISING,
      DESCENDING,
      LANDING,
      FINISHED;
   }
}
