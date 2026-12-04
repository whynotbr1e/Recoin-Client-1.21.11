package ru.recoin.common.navigation.pathfinding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.world.World;
import net.minecraft.block.AbstractPressurePlateBlock;
import net.minecraft.block.Block;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.FireBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.MagmaBlock;
import net.minecraft.block.PowderSnowBlock;
import net.minecraft.block.ScaffoldingBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.SweetBerryBushBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.TripwireBlock;
import net.minecraft.block.TripwireHookBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.block.CobwebBlock;
import net.minecraft.block.WitherRoseBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.common.navigation.control.NavPathSafety;

public class PathFinder {
   private static final int MAX_ITERATIONS = 8000;
   private static final long MAX_TIME_NANOS = 20000000L;
   public static boolean safeMode;
   private static final int[][] CARDINALS = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
   private static final int[][] DIAGONALS = new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

   public static List<PathNode> findPath(World world, BlockPos start, NavGoal goal) {
      return findPath(world, start, goal, null, null);
   }

   public static List<PathNode> findPath(World world, BlockPos start, NavGoal goal, BlockPos originStart) {
      return findPath(world, start, goal, originStart, null);
   }

   public static List<PathNode> findPath(World world, BlockPos start, NavGoal goal, BlockPos originStart, BlockPos avoidPos) {
      if (world != null && start != null && goal != null) {
         BlockPos actualStart = start;
         if (!isPassable(world, actualStart) && isStandable(world, actualStart)) {
            actualStart = actualStart.up();
         } else if (!isWater(world, actualStart) && isWater(world, actualStart.down())) {
            actualStart = actualStart.down();
         } else if (!isStandable(world, actualStart.down()) && !isWater(world, actualStart) && !isWater(world, actualStart.down())) {
            for (int d = 1; d <= 3; d++) {
               if (isStandable(world, actualStart.down(d + 1))) {
                  actualStart = actualStart.down(d);
                  break;
               }
            }
         }

         PathCurve curve = null;
         if (goal.hasTargetXZ()) {
            BlockPos refStart = originStart != null ? originStart : actualStart;
            curve = new PathCurve(refStart.getX() + 0.5, refStart.getZ() + 0.5, goal.getTargetX(), goal.getTargetZ());
         }

         List<Vec3d> hostilePositions = Collections.emptyList();
         if (safeMode || Boolean.TRUE.equals(BaritoneCompat.getBooleanSetting("avoidance"))) {
            Box searchBox = new Box(actualStart).expand(24.0);
            List<LivingEntity> hostiles = world.getEntitiesByClass(
               LivingEntity.class, searchBox, e -> e != null && e.isAlive() && (e instanceof HostileEntity || e instanceof SlimeEntity)
            );
            if (!hostiles.isEmpty()) {
               hostilePositions = new ArrayList<>(hostiles.size());

               for (LivingEntity h : hostiles) {
                  hostilePositions.add(h.getEntityPos());
               }
            }
         }

         PriorityQueue<PathNode> openQueue = new PriorityQueue<>();
         Map<BlockPos, Double> costSoFar = new HashMap<>();
         PathNode startNode = new PathNode(actualStart, null, 0.0, goal.heuristic(actualStart), MovementType.WALK);
         openQueue.add(startNode);
         costSoFar.put(actualStart, 0.0);
         PathNode bestNode = startNode;
         double bestHeuristic = startNode.getHCost();
         PathNode closestNode = null;
         double minHeuristic = Double.MAX_VALUE;
         int iterations = 0;
         long deadline = System.nanoTime() + MAX_TIME_NANOS;

         while (!openQueue.isEmpty() && iterations++ < MAX_ITERATIONS && ((iterations & 127) != 0 || System.nanoTime() <= deadline)) {
            PathNode current = openQueue.poll();
            Double bestG = costSoFar.get(current.getPos());
            if (bestG == null || !(current.getGCost() > bestG)) {
               if (goal.isInGoal(current.getPos())) {
                  return reconstructPath(current);
               }

               if (current != startNode) {
                  if (current.getHCost() < minHeuristic) {
                     minHeuristic = current.getHCost();
                     closestNode = current;
                  }
               }

               if (current.getHCost() < bestHeuristic) {
                  bestHeuristic = current.getHCost();
                  bestNode = current;
               }

               for (PathNode neighbor : getNeighbors(world, current, goal, curve, avoidPos, hostilePositions)) {
                  BlockPos nPos = neighbor.getPos();
                  double newGCost = neighbor.getGCost();
                  Double existingG = costSoFar.get(nPos);
                  if (existingG == null || newGCost < existingG) {
                     costSoFar.put(nPos, newGCost);
                     openQueue.add(neighbor);
                     if (neighbor.getHCost() < bestHeuristic) {
                        bestHeuristic = neighbor.getHCost();
                        bestNode = neighbor;
                     }
                     if (neighbor.getHCost() < minHeuristic) {
                        minHeuristic = neighbor.getHCost();
                        closestNode = neighbor;
                     }
                  }
               }
            }
         }

         if (bestNode != null && bestNode != startNode) {
            return reconstructPath(bestNode);
         } else if (closestNode != null && closestNode.getGCost() <= 8.0
            && closestNode.getHCost() <= startNode.getHCost() + 2.0) {
            return reconstructPath(closestNode);
         } else {
            return Collections.emptyList();
         }
      } else {
         return Collections.emptyList();
      }
   }

   private static List<PathNode> getNeighbors(World world, PathNode current, NavGoal goal, PathCurve curve, BlockPos avoidPos, List<Vec3d> hostilePositions) {
      List<PathNode> neighbors = new ArrayList<>();
      BlockPos pos = current.getPos();

      for (int[] dir : CARDINALS) {
         int dx = dir[0];
         int dz = dir[1];
         tryAddMovements(world, current, pos, dx, dz, 1.0, false, goal, curve, avoidPos, hostilePositions, neighbors);
      }

      for (int[] dir : DIAGONALS) {
         int dx = dir[0];
         int dz = dir[1];
         tryAddMovements(world, current, pos, dx, dz, 1.4142, true, goal, curve, avoidPos, hostilePositions, neighbors);
      }

      if (isClimbable(world, pos)) {
         BlockPos upPos = pos.up();
         if (isClimbable(world, upPos) || isPassable(world, upPos) && isPassable(world, upPos.up())) {
            neighbors.add(new PathNode(upPos, current, current.getGCost() + 1.1, goal.heuristic(upPos), MovementType.WALK));
         }

         BlockPos downPos = pos.down();
         if (isClimbable(world, downPos) || isPassable(world, downPos) && (isStandable(world, downPos.down()) || isClimbable(world, downPos.down()))) {
            neighbors.add(new PathNode(downPos, current, current.getGCost() + 1.0, goal.heuristic(downPos), MovementType.WALK));
         }
      }

      if (isWater(world, pos)) {
         BlockPos upPos = pos.up();
         if (isWater(world, upPos)) {
            int depth = getDepthBelowWaterSurface(world, upPos);
            double depthPenalty = depth >= 100 ? 45.0 : (depth <= 2 ? 0.0 : (depth - 2) * 2.5);
            neighbors.add(new PathNode(upPos, current, current.getGCost() + 0.85 + depthPenalty, goal.heuristic(upPos), MovementType.SWIM));
         }

         BlockPos downPos = pos.down();
         if (isWater(world, downPos)) {
            int depth = getDepthBelowWaterSurface(world, downPos);
            double depthPenalty = depth >= 100 ? 45.0 : (depth <= 2 ? 0.0 : (depth - 2) * 2.5);
            double floorPenalty = isStandable(world, downPos.down()) ? 0.35 : 0.0;
            neighbors.add(new PathNode(downPos, current, current.getGCost() + 0.85 + depthPenalty + floorPenalty, goal.heuristic(downPos), MovementType.SWIM));
         }
      }

      if (!safeMode && Boolean.TRUE.equals(BaritoneCompat.getBooleanSetting("allowParkour"))
         && !isWater(world, pos) && !isClimbable(world, pos) && isStandable(world, pos.down())) {
         for (int[] dir : CARDINALS) {
            int dx = dir[0];
            int dz = dir[1];
            tryAddParkourMovements(world, current, pos, dx, dz, goal, curve, avoidPos, hostilePositions, neighbors);
         }
      }

      return neighbors;
   }

   private static void tryAddMovements(
      World world,
      PathNode parent,
      BlockPos pos,
      int dx,
      int dz,
      double baseCost,
      boolean diagonal,
      NavGoal goal,
      PathCurve curve,
      BlockPos avoidPos,
      List<Vec3d> hostilePositions,
      List<PathNode> out
   ) {
      BlockPos targetPos = pos.add(dx, 0, dz);
      if (isChunkLoaded(world, targetPos)) {
         if (diagonal) {
            if (isWater(world, pos) && !isWater(world, targetPos)) {
               return;
            }

            BlockPos cornerA = pos.add(dx, 0, 0);
            BlockPos cornerB = pos.add(0, 0, dz);
            if (!isPassable(world, cornerA) || !isPassable(world, cornerA.up()) || !isPassable(world, cornerB) || !isPassable(world, cornerB.up())) {
               return;
            }
         }

         double curveCost = 0.0;
         if (curve != null && curve.hasCurve()) {
            double dev = curve.getDeviation(targetPos.getX() + 0.5, targetPos.getZ() + 0.5);
            curveCost = 0.08 * Math.min(dev, 6.0);
         }

         if (avoidPos != null
            && Math.abs(targetPos.getX() - avoidPos.getX()) <= 2
            && Math.abs(targetPos.getZ() - avoidPos.getZ()) <= 2
            && Math.abs(targetPos.getY() - avoidPos.getY()) <= 2) {
            baseCost += 80.0;
         }

         double clearanceCost = 0.0;
         if (!isPassable(world, targetPos.east())
            || !isPassable(world, targetPos.west())
            || !isPassable(world, targetPos.north())
            || !isPassable(world, targetPos.south())
            || !isPassable(world, targetPos.east().up())
            || !isPassable(world, targetPos.west().up())
            || !isPassable(world, targetPos.north().up())
            || !isPassable(world, targetPos.south().up())) {
            clearanceCost = 0.05;
         }

         double mobCost = calculateMobCost(targetPos, hostilePositions);
         double dangerPenalty = getDangerPenalty(world, targetPos);
         if (isPassable(world, targetPos) && isPassable(world, targetPos.up())) {
            if (!isWater(world, targetPos) && (isStandable(world, targetPos.down()) || isClimbable(world, targetPos) || isClimbable(world, targetPos.down()))
               )
             {
               if (diagonal) {
                  BlockPos cornerA = pos.add(dx, 0, 0);
                  BlockPos cornerB = pos.add(0, 0, dz);
                  if (!isStandable(world, cornerA.down()) && !isStandable(world, cornerB.down())) {
                     return;
                  }
               }

               out.add(
                  new PathNode(
                     targetPos,
                     parent,
                     parent.getGCost() + baseCost + curveCost + clearanceCost + dangerPenalty + mobCost,
                     goal.heuristic(targetPos),
                     diagonal ? MovementType.WALK_DIAGONAL : MovementType.WALK
                  )
               );
               return;
            }

            if (isWater(world, targetPos)) {
               int depth = getDepthBelowWaterSurface(world, targetPos);
               double depthPenalty = depth >= 100 ? 45.0 : (depth <= 2 ? 0.0 : (depth - 2) * 2.5);
               double floorPenalty = isStandable(world, targetPos.down()) ? 0.35 : 0.0;
               out.add(
                  new PathNode(
                     targetPos,
                     parent,
                     parent.getGCost() + baseCost * 0.85 + depthPenalty + floorPenalty + curveCost + clearanceCost + dangerPenalty + mobCost,
                     goal.heuristic(targetPos),
                     MovementType.SWIM
                  )
               );
               return;
            }

            if (isWater(world, targetPos.down())) {
               int depth = getDepthBelowWaterSurface(world, targetPos.down());
               double depthPenalty = depth >= 100 ? 45.0 : (depth <= 2 ? 0.0 : (depth - 2) * 2.5);
               out.add(
                  new PathNode(
                     targetPos.down(),
                     parent,
                     parent.getGCost() + baseCost * 0.85 + depthPenalty + curveCost + clearanceCost + dangerPenalty + mobCost,
                     goal.heuristic(targetPos.down()),
                     MovementType.SWIM
                  )
               );
               return;
            }

            for (int fall = 1; fall <= (safeMode ? 1 : 3); fall++) {
               BlockPos fallPos = targetPos.down(fall);
               if (!isPassable(world, fallPos.up())) {
                  break;
               }

               boolean fallCornersPassable = true;
               if (diagonal) {
                  BlockPos cornerA = pos.add(dx, 0, 0);
                  BlockPos cornerB = pos.add(0, 0, dz);
                  if (!isPassable(world, cornerA.down(fall - 1)) || !isPassable(world, cornerB.down(fall - 1))) {
                     fallCornersPassable = false;
                  }
               }

               if (fallCornersPassable
                  && isPassable(world, fallPos)
                  && isPassable(world, fallPos.up())
                  && (isStandable(world, fallPos.down()) || isWater(world, fallPos) || isClimbable(world, fallPos) || isClimbable(world, fallPos.down()))
                  && (!isWater(world, fallPos) || getDepthBelowWaterSurface(world, fallPos) < 100)) {
                  boolean isStep = isStepBlock(world, fallPos.down()) || isClimbable(world, fallPos) || isClimbable(world, fallPos.down());
                  MovementType mType = isStep ? MovementType.WALK : MovementType.FALL_DOWN;
                  out.add(
                     new PathNode(
                        fallPos,
                        parent,
                        parent.getGCost() + baseCost + fall * 0.35 + curveCost + clearanceCost + dangerPenalty + mobCost,
                        goal.heuristic(fallPos),
                        mType
                     )
                  );
                  return;
               }
            }
         }

         BlockPos jumpTarget = targetPos.up(1);
         boolean jumpCornersPassable = !diagonal;
         if (jumpCornersPassable
            && isPassable(world, pos.up(2))
            && isPassable(world, jumpTarget)
            && isPassable(world, jumpTarget.up())
            && (canJumpOnto(world, jumpTarget.down()) || isClimbable(world, jumpTarget) || isClimbable(world, jumpTarget.down()))
            && (!isWater(world, pos) || !isWater(world, pos.up(1)))) {
            boolean isStep = isStepBlock(world, jumpTarget.down());
            boolean isLadder = isClimbable(world, jumpTarget) || isClimbable(world, jumpTarget.down());
            MovementType mType = !isStep && !isLadder ? MovementType.JUMP_UP : (diagonal ? MovementType.WALK_DIAGONAL : MovementType.WALK);
            double stepPenalty = !isStep && !isLadder ? 0.35 : 0.05;
            out.add(
               new PathNode(
                  jumpTarget,
                  parent,
                  parent.getGCost() + baseCost + stepPenalty + curveCost + clearanceCost + dangerPenalty + mobCost,
                  goal.heuristic(jumpTarget),
                  mType
               )
            );
         }
      }
   }

   private static void tryAddParkourMovements(
      World world,
      PathNode parent,
      BlockPos pos,
      int dx,
      int dz,
      NavGoal goal,
      PathCurve curve,
      BlockPos avoidPos,
      List<Vec3d> hostilePositions,
      List<PathNode> out
   ) {
      BlockPos landing1 = pos.add(dx * 2, 0, dz * 2);
      if (isChunkLoaded(world, landing1) && isPassable(world, pos.up(2))) {
         BlockPos gap1 = pos.add(dx, 0, dz);
         if (isPassable(world, gap1) && isPassable(world, gap1.up(1))) {
            double curveCost = 0.0;
            if (curve != null && curve.hasCurve()) {
               double dev = curve.getDeviation(landing1.getX() + 0.5, landing1.getZ() + 0.5);
               curveCost = 0.08 * Math.min(dev, 6.0);
            }

            if (isPassable(world, landing1)
               && isPassable(world, landing1.up(1))
               && isStandable(world, landing1.down(1))
               && !isStandable(world, gap1.down(1))) {
               double danger = getDangerPenalty(world, landing1);
               double mob = calculateMobCost(landing1, hostilePositions);
               double avoid = 0.0;
               if (avoidPos != null && Math.abs(landing1.getX() - avoidPos.getX()) <= 2 && Math.abs(landing1.getZ() - avoidPos.getZ()) <= 2) {
                  avoid = 80.0;
               }

               out.add(
                  new PathNode(landing1, parent, parent.getGCost() + 2.2 + curveCost + danger + mob + avoid, goal.heuristic(landing1), MovementType.PARKOUR)
               );
            }

            BlockPos landingUp = pos.add(dx * 2, 1, dz * 2);
            if (isChunkLoaded(world, landingUp)
               && isPassable(world, gap1.up(2))
               && isPassable(world, landingUp)
               && isPassable(world, landingUp.up(1))
               && isStandable(world, landingUp.down(1))
               && !isStandable(world, gap1.down(1))) {
               double danger = getDangerPenalty(world, landingUp);
               double mob = calculateMobCost(landingUp, hostilePositions);
               double avoid = 0.0;
               if (avoidPos != null && Math.abs(landingUp.getX() - avoidPos.getX()) <= 2 && Math.abs(landingUp.getZ() - avoidPos.getZ()) <= 2) {
                  avoid = 80.0;
               }

               out.add(
                  new PathNode(landingUp, parent, parent.getGCost() + 2.8 + curveCost + danger + mob + avoid, goal.heuristic(landingUp), MovementType.PARKOUR)
               );
            }

            BlockPos landingDown = pos.add(dx * 2, -1, dz * 2);
            if (isChunkLoaded(world, landingDown)
               && isPassable(world, landingDown)
               && isPassable(world, landingDown.up(1))
               && isPassable(world, landingDown.up(2))
               && isStandable(world, landingDown.down(1))
               && !isStandable(world, gap1.down(1))) {
               double danger = getDangerPenalty(world, landingDown);
               double mob = calculateMobCost(landingDown, hostilePositions);
               double avoid = 0.0;
               if (avoidPos != null && Math.abs(landingDown.getX() - avoidPos.getX()) <= 2 && Math.abs(landingDown.getZ() - avoidPos.getZ()) <= 2) {
                  avoid = 80.0;
               }

               out.add(
                  new PathNode(
                     landingDown, parent, parent.getGCost() + 2.5 + curveCost + danger + mob + avoid, goal.heuristic(landingDown), MovementType.PARKOUR
                  )
               );
            }

            BlockPos gap2 = pos.add(dx * 2, 0, dz * 2);
            BlockPos landing2 = pos.add(dx * 3, 0, dz * 3);
            if (isChunkLoaded(world, landing2)
               && isPassable(world, gap1.up(2))
               && isPassable(world, gap2)
               && isPassable(world, gap2.up(1))
               && isPassable(world, gap2.up(2))
               && isPassable(world, landing2)
               && isPassable(world, landing2.up(1))
               && isStandable(world, landing2.down(1))
               && !isStandable(world, gap1.down(1))
               && !isStandable(world, gap2.down(1))) {
               double danger = getDangerPenalty(world, landing2);
               double mob = calculateMobCost(landing2, hostilePositions);
               double avoid = 0.0;
               if (avoidPos != null && Math.abs(landing2.getX() - avoidPos.getX()) <= 2 && Math.abs(landing2.getZ() - avoidPos.getZ()) <= 2) {
                  avoid = 80.0;
               }

               out.add(
                  new PathNode(landing2, parent, parent.getGCost() + 3.2 + curveCost + danger + mob + avoid, goal.heuristic(landing2), MovementType.PARKOUR)
               );
            }
         }
      }
   }

   public static double calculateMobCost(BlockPos targetPos, List<Vec3d> hostilePositions) {
      if (hostilePositions != null && !hostilePositions.isEmpty()) {
         double mobCost = 0.0;

         for (Vec3d mobPos : hostilePositions) {
            double mdx = targetPos.getX() + 0.5 - mobPos.x;
            double mdy = targetPos.getY() - mobPos.y;
            double mdz = targetPos.getZ() + 0.5 - mobPos.z;
            double distSq = mdx * mdx + mdz * mdz;
            if (Math.abs(mdy) < 3.5 && distSq < 36.0) {
               double dist = Math.sqrt(distSq);
               if (dist < 2.5) {
                  mobCost += (2.5 - dist) * 12.0 + 8.0;
               } else {
                  mobCost += (6.0 - dist) * 2.0;
               }
            }
         }

         return Math.min(mobCost, 35.0);
      } else {
         return 0.0;
      }
   }

   public static double getDangerPenalty(World world, BlockPos pos) {
      if (world != null && pos != null && isChunkLoaded(world, pos)) {
         double penalty = 0.0;

         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               for (int dy = -1; dy <= 1; dy++) {
                  BlockPos checkPos = pos.add(dx, dy, dz);
                  FluidState fluid = world.getFluidState(checkPos);
                  if (fluid.getFluid() == Fluids.LAVA || fluid.getFluid() == Fluids.FLOWING_LAVA) {
                     penalty += dx == 0 && dz == 0 ? 50.0 : (Math.abs(dx) + Math.abs(dz) <= 1 ? 35.0 : 20.0);
                  }

                  BlockState bs = world.getBlockState(checkPos);
                  Block b = bs.getBlock();
                  if (b instanceof FireBlock || b instanceof CampfireBlock) {
                     penalty += 25.0;
                  } else if (b instanceof MagmaBlock || b instanceof SweetBerryBushBlock || b instanceof CactusBlock || b instanceof WitherRoseBlock) {
                     penalty += 15.0;
                  } else if (b instanceof AbstractPressurePlateBlock || b instanceof TripwireBlock || b instanceof TripwireHookBlock) {
                     penalty += dx == 0 && dz == 0 ? (safeMode ? 35.0 : 8.0) : (safeMode ? 2.0 : 0.5);
                  } else if (b instanceof PowderSnowBlock) {
                     penalty += 30.0;
                  }
               }
            }
         }

         for (int[] dir : CARDINALS) {
            BlockPos adj = pos.add(dir[0], 0, dir[1]);
            if (isPassable(world, adj) && !isStandable(world, adj.down(1)) && !isWater(world, adj.down(1)) && !isClimbable(world, adj)) {
               int drop = 0;
               boolean hasLavaBelow = false;
               int dy = 1;

               while (dy <= 8) {
                  BlockPos downPos = adj.down(dy);
                  FluidState f = world.getFluidState(downPos);
                  if (f.getFluid() != Fluids.LAVA && f.getFluid() != Fluids.FLOWING_LAVA) {
                     if (!isStandable(world, downPos) && !isWater(world, downPos)) {
                        dy++;
                        continue;
                     }

                     drop = dy;
                     break;
                  }

                  hasLavaBelow = true;
                  break;
               }

               if (hasLavaBelow) {
                  penalty += 45.0;
               } else if (drop >= 5 || drop == 0) {
                  penalty += 8.0;
               } else if (drop >= 3) {
                  penalty += 3.0;
               } else {
                  penalty += 0.5;
               }
            }
         }

         return penalty;
      } else {
         return 0.0;
      }
   }

   public static boolean isChunkLoaded(World world, BlockPos pos) {
      return world == null ? false : world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4);
   }

   public static boolean isWater(World world, BlockPos pos) {
      if (world != null && pos.getY() >= world.getBottomY() && pos.getY() < world.getTopYInclusive()) {
         FluidState fluid = world.getFluidState(pos);
         if (fluid.isEmpty()) {
            return false;
         } else if (fluid.getFluid() == Fluids.WATER) {
            return true;
         } else {
            return fluid.getFluid() == Fluids.FLOWING_WATER ? fluid.getLevel() >= 7 : false;
         }
      } else {
         return false;
      }
   }

   public static int getDepthBelowWaterSurface(World world, BlockPos pos) {
      if (world == null) {
         return 0;
      }

      int depth = 0;
      Mutable check = pos.mutableCopy();

      while (depth < 24) {
         check.move(Direction.UP);
         if (!isWater(world, check)) {
            BlockState state = world.getBlockState(check);
            if (!state.isAir() && (!state.getFluidState().isEmpty() || !isPassable(world, check))) {
               return 999;
            }

            return depth;
         }

         depth++;
      }

      return depth;
   }

   public static boolean isPassable(World world, BlockPos pos) {
      if (world != null && pos.getY() >= world.getBottomY() && pos.getY() < world.getTopYInclusive()) {
         BlockState state = world.getBlockState(pos);
         if (state.isAir()) {
            return true;
         }

         Block block = state.getBlock();
         if (!(block instanceof CactusBlock)
            && !(block instanceof SweetBerryBushBlock)
            && !(block instanceof WitherRoseBlock)
            && !(block instanceof FireBlock)
            && !(block instanceof CampfireBlock)
            && !(block instanceof MagmaBlock)
            && !(block instanceof CobwebBlock)
            && !(block instanceof PowderSnowBlock)) {
            FluidState fluid = state.getFluidState();
            if (fluid.getFluid() != Fluids.LAVA && fluid.getFluid() != Fluids.FLOWING_LAVA) {
               if (block instanceof TrapdoorBlock && !(Boolean)state.get(TrapdoorBlock.OPEN) && state.get(TrapdoorBlock.HALF) == BlockHalf.TOP) {
                  BlockPos below = pos.down();
                  BlockState belowState = world.getBlockState(below);
                  if (belowState.getCollisionShape(world, below).isEmpty()
                     && belowState.getFluidState().isEmpty()
                     && isStandable(world, below.down())
                     && world.getBlockState(below.down()).getCollisionShape(world, below.down()).getMax(Axis.Y) >= 1.0) {
                     return true;
                  }
               }

               return state.getCollisionShape(world, pos).isEmpty();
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

   public static boolean isStandable(World world, BlockPos pos) {
      if (world != null && pos.getY() >= world.getBottomY() && pos.getY() < world.getTopYInclusive()) {
         BlockState state = world.getBlockState(pos);
         if (state.isAir()) {
            return false;
         } else {
            Block block = state.getBlock();
            if (!(block instanceof CactusBlock)
               && !(block instanceof SweetBerryBushBlock)
               && !(block instanceof WitherRoseBlock)
               && !(block instanceof FireBlock)
               && !(block instanceof CampfireBlock)
               && !(block instanceof MagmaBlock)
               && !(block instanceof CobwebBlock)
               && !(block instanceof FenceBlock)
               && !(block instanceof FenceGateBlock)
               && !(block instanceof WallBlock)
               && !(block instanceof PowderSnowBlock)) {
               FluidState fluid = state.getFluidState();
               return fluid.getFluid() != Fluids.LAVA && fluid.getFluid() != Fluids.FLOWING_LAVA ? !state.getCollisionShape(world, pos).isEmpty() : false;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   public static boolean canJumpOnto(World world, BlockPos pos) {
      return isStandable(world, pos) && NavPathSafety.canJumpOnto(
            world.getBlockState(pos).getCollisionShape(world, pos).getMax(Axis.Y));
   }

   public static boolean isTightSpace(World world, BlockPos pos) {
      if (world != null && pos != null) {
         boolean eastBlocked = !isPassable(world, pos.east()) || !isPassable(world, pos.east().up());
         boolean westBlocked = !isPassable(world, pos.west()) || !isPassable(world, pos.west().up());
         boolean northBlocked = !isPassable(world, pos.north()) || !isPassable(world, pos.north().up());
         boolean southBlocked = !isPassable(world, pos.south()) || !isPassable(world, pos.south().up());
         return eastBlocked && westBlocked || northBlocked && southBlocked;
      } else {
         return false;
      }
   }

   public static boolean isStepBlock(World world, BlockPos pos) {
      if (world != null && pos != null) {
         BlockState state = world.getBlockState(pos);
         Block block = state.getBlock();
         return block instanceof StairsBlock || block instanceof SlabBlock;
      } else {
         return false;
      }
   }

   public static boolean isClimbable(World world, BlockPos pos) {
      if (world != null && pos != null) {
         BlockState state = world.getBlockState(pos);
         Block block = state.getBlock();
         return block instanceof LadderBlock || block instanceof VineBlock || block instanceof ScaffoldingBlock || state.isIn(BlockTags.CLIMBABLE);
      } else {
         return false;
      }
   }

   private static List<PathNode> reconstructPath(PathNode endNode) {
      List<PathNode> path = new ArrayList<>();

      for (PathNode curr = endNode; curr != null; curr = curr.getParent()) {
         path.add(curr);
      }

      Collections.reverse(path);
      return path;
   }
}
