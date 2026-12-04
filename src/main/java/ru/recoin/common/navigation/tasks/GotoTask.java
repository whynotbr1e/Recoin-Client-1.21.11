package ru.recoin.common.navigation.tasks;

import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.NavMovementController;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.pathfinding.goals.GoalBlock;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.pathfinding.goals.GoalXZ;
import ru.recoin.common.navigation.control.NavInventory;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;

public class GotoTask implements NavTask {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final NavGoal goal;
   private final String name;
   private List<PathNode> path = Collections.emptyList();
   private boolean finished;
   private int recalculateCooldown;
   private int failedAttempts;
   private BlockPos originStart;
   private boolean safe;
   private boolean walkingOnly;
   private boolean sprinting;
   private BlockPos recoveryAnchor;
   private BlockPos avoidObstacle;

   public GotoTask(BlockPos target) {
      this.goal = new GoalBlock(target);
      this.name = "Goto " + target.getX() + ", " + target.getY() + ", " + target.getZ();
   }

   public GotoTask(int x, int z) {
      this.goal = new GoalXZ(x, z);
      this.name = "Goto " + x + ", " + z;
   }

   public GotoTask(NavGoal goal, String name) {
      this.goal = goal;
      this.name = name;
   }

   public GotoTask safe() {
      this.safe = true;
      return this;
   }

   public GotoTask walkingOnly() {
      this.walkingOnly = true;
      return this;
   }

   public boolean isSafe() {
      return this.safe;
   }

   public GotoTask sprinting() {
      this.sprinting = true;
      return this;
   }

   public boolean isSprintForced() {
      return this.sprinting;
   }

   @Override
   public void onStart() {
      this.finished = false;
      this.failedAttempts = 0;
      this.recalculateCooldown = 0;
      if (this.mc.player != null) {
         this.originStart = this.mc.player.getBlockPos();
         this.recoveryAnchor = this.originStart;
         this.avoidObstacle = null;
         boolean elytraEnabled = !this.walkingOnly && Baritone.INSTANCE != null && Baritone.INSTANCE.elytra.isValue();
         if (elytraEnabled) {
            double dist = this.getDistanceToGoal();
            float minDist = Baritone.INSTANCE.elytraMinDist.getValue();
            if (dist >= minDist) {
               boolean hasChestElytra = this.mc.player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA);
               boolean hasInvElytra = Baritone.INSTANCE.elytraAutoEquip.isValue() && NavInventory.findItem(Items.ELYTRA) != -1;
               boolean hasFireworks = NavInventory.findItem(Items.FIREWORK_ROCKET) != -1 || this.mc.player.getOffHandStack().isOf(Items.FIREWORK_ROCKET);
               if ((hasChestElytra || hasInvElytra) && hasFireworks) {
                  NavigationManager.getInstance().startTask(new ElytraGotoTask(this.goal, this.name));
                  return;
               }
            }
         }
      }

      this.recalculatePath();
   }

   private double getDistanceToGoal() {
      if (this.mc.player == null) {
         return 0.0;
      } else if (this.goal instanceof GoalBlock gb) {
         return Math.sqrt(this.mc.player.getBlockPos().getSquaredDistance(gb.getTarget()));
      } else if (this.goal instanceof GoalXZ gxz) {
         double dx = gxz.getX() + 0.5 - this.mc.player.getX();
         double dz = gxz.getZ() + 0.5 - this.mc.player.getZ();
         return Math.hypot(dx, dz);
      } else {
         return this.goal instanceof GoalNear gn ? Math.sqrt(this.mc.player.getBlockPos().getSquaredDistance(gn.getTarget())) : 0.0;
      }
   }

   @Override
   public void onTick() {
      if (this.mc.player != null && this.mc.world != null && !this.finished) {
         BlockPos playerPos = this.mc.player.getBlockPos();
         if (this.recoveryAnchor == null || playerPos.getSquaredDistance(this.recoveryAnchor) >= 4.0) {
            this.recoveryAnchor = playerPos;
            this.failedAttempts = 0;
            this.avoidObstacle = null;
         }
         boolean reached = this.goal.isInGoal(playerPos);
         if (this.goal instanceof GoalBlock gb) {
            BlockPos target = gb.getTarget();
            reached &= Math.hypot(this.mc.player.getX() - target.getX() - 0.5,
               this.mc.player.getZ() - target.getZ() - 0.5) < 0.35;
         }
         if (!reached) {
            NavMovementController movement = NavigationManager.getInstance().getMovementController();
            if ((movement.isStuck() || movement.isOffTrack()) && this.recalculateCooldown <= 0) {
               this.avoidObstacle = movement.getStuckObstaclePos();
               this.failedAttempts++;
               if (this.failedAttempts > 5) {
                  NavigationManager.getInstance().failTask("Не удалось найти путь");
                  return;
               }

               this.recalculatePath();
               this.recalculateCooldown = 10;
            }

            if (this.recalculateCooldown > 0) {
               this.recalculateCooldown--;
            }

            if (!movement.isActive() && !this.finished && this.recalculateCooldown <= 0) {
               this.recalculatePath();
               this.recalculateCooldown = 10;
            }
         } else {
            this.finished = true;
         }
      }
   }

   private void recalculatePath() {
      if (this.mc.player != null && this.mc.world != null) {
         BlockPos start = this.mc.player.getBlockPos();
         PathFinder.safeMode = this.safe;

         List<PathNode> newPath;
         try {
            newPath = PathFinder.findPath(this.mc.world, start, this.goal, this.originStart, this.avoidObstacle);
         } finally {
            PathFinder.safeMode = false;
         }

         if (newPath != null && !newPath.isEmpty()) {
            this.path = newPath;
            NavigationManager.getInstance().getMovementController().setPath(newPath);
         } else {
            this.failedAttempts++;
            if (this.failedAttempts > 5) {
               NavigationManager.getInstance().failTask("Путь не найден");
            }
         }
      }
   }

   @Override
   public boolean isFinished() {
      return this.finished;
   }

   @Override
   public void onStop() {
      NavigationManager.getInstance().getMovementController().reset();
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public String getStatus() {
      if (this.finished) {
         return "Достигнуто";
      }

      NavMovementController movement = NavigationManager.getInstance().getMovementController();
      if (this.path.isEmpty()) {
         return "Поиск пути...";
      }

      int left = Math.max(0, this.path.size() - movement.getCurrentIndex());
      return "Осталось точек: " + left;
   }

   @Override
   public NavGoal getGoal() {
      return this.goal;
   }

   @Override
   public List<PathNode> getPath() {
      return this.path;
   }
}
