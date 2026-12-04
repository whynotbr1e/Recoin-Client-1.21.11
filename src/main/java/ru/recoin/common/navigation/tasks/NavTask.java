package ru.recoin.common.navigation.tasks;

import ru.recoin.common.navigation.NavMoveInput;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathNode;
import java.util.List;

public interface NavTask {
   void onStart();

   void onTick();

   boolean isFinished();

   void onStop();

   String getName();

   String getStatus();

   NavGoal getGoal();

   List<PathNode> getPath();

   default void onMoveInput(NavMoveInput event) {
   }

   default void afterMoveInput(NavMoveInput event) {
   }
}
