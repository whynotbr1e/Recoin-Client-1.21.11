package ru.recoin.common.navigation.pathfinding.goals;

import ru.recoin.common.navigation.pathfinding.NavGoal;
import net.minecraft.util.math.BlockPos;

public class GoalNear implements NavGoal {
   private final BlockPos target;
   private final double radius;

   public GoalNear(BlockPos target, double radius) {
      this.target = target;
      this.radius = radius;
   }

   public BlockPos getTarget() {
      return this.target;
   }

   public double getRadius() {
      return this.radius;
   }

   @Override
   public boolean isInGoal(BlockPos pos) {
      double dx = pos.getX() + 0.5 - (this.target.getX() + 0.5);
      double dy = pos.getY() - this.target.getY();
      double dz = pos.getZ() + 0.5 - (this.target.getZ() + 0.5);
      return dx * dx + dy * dy + dz * dz <= this.radius * this.radius;
   }

   @Override
   public double heuristic(BlockPos pos) {
      double dx = pos.getX() - this.target.getX();
      double dy = pos.getY() - this.target.getY();
      double dz = pos.getZ() - this.target.getZ();
      double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
      return Math.max(0.0, dist - this.radius);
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
