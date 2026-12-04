package ru.recoin.common.navigation.pathfinding.goals;

import ru.recoin.common.navigation.pathfinding.NavGoal;
import net.minecraft.util.math.BlockPos;

public class GoalBlock implements NavGoal {
   private final BlockPos target;

   public GoalBlock(BlockPos target) {
      this.target = target;
   }

   public BlockPos getTarget() {
      return this.target;
   }

   @Override
   public boolean isInGoal(BlockPos pos) {
      if (pos.equals(this.target)) {
         return true;
      } else {
         return pos.getX() == this.target.getX() && pos.getZ() == this.target.getZ() ? Math.abs(pos.getY() - this.target.getY()) <= 1 : false;
      }
   }

   @Override
   public double heuristic(BlockPos pos) {
      double dx = pos.getX() - this.target.getX();
      double dz = pos.getZ() - this.target.getZ();
      double dy;
      if (Math.abs(pos.getY() - this.target.getY()) <= 1) {
         dy = 0.0;
      } else if (pos.getY() > this.target.getY()) {
         dy = pos.getY() - (this.target.getY() + 1);
      } else {
         dy = this.target.getY() - pos.getY();
      }

      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   @Override
   public boolean hasTargetXZ() {
      return true;
   }

   @Override
   public double getTargetX() {
      return this.target.getX() + 0.5;
   }

   @Override
   public double getTargetZ() {
      return this.target.getZ() + 0.5;
   }
}
