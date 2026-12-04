package ru.recoin.common.navigation.pathfinding;

import net.minecraft.util.math.BlockPos;

public interface NavGoal {
   boolean isInGoal(BlockPos var1);

   double heuristic(BlockPos var1);

   default boolean hasTargetXZ() {
      return false;
   }

   default double getTargetX() {
      return 0.0;
   }

   default double getTargetZ() {
      return 0.0;
   }
}
