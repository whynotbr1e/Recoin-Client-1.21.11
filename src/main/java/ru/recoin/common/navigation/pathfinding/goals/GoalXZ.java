package ru.recoin.common.navigation.pathfinding.goals;

import ru.recoin.common.navigation.pathfinding.NavGoal;
import net.minecraft.util.math.BlockPos;

public class GoalXZ implements NavGoal {
   private final int x;
   private final int z;

   public GoalXZ(int x, int z) {
      this.x = x;
      this.z = z;
   }

   public int getX() {
      return this.x;
   }

   public int getZ() {
      return this.z;
   }

   @Override
   public boolean isInGoal(BlockPos pos) {
      return pos.getX() == this.x && pos.getZ() == this.z;
   }

   @Override
   public double heuristic(BlockPos pos) {
      double dx = pos.getX() - this.x;
      double dz = pos.getZ() - this.z;
      return Math.sqrt(dx * dx + dz * dz);
   }

   @Override
   public boolean hasTargetXZ() {
      return true;
   }

   @Override
   public double getTargetX() {
      return this.x + 0.5;
   }

   @Override
   public double getTargetZ() {
      return this.z + 0.5;
   }
}
