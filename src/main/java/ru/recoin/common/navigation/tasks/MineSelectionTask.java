package ru.recoin.common.navigation.tasks;

import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.NavMovementController;
import ru.recoin.common.navigation.control.NavRotationController;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.control.NavInventory;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult.Type;

public class MineSelectionTask implements NavTask {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final BlockPos minPos;
   private final BlockPos maxPos;
   private final double reach;
   private final int totalVolume;
   private int minedCount;
   private BlockPos currentMiningTarget;
   private int miningTicks;
   private int recalculateCooldown;
   private int breakDelay;
   private int failedAttempts;
   private List<PathNode> path = Collections.emptyList();
   private NavGoal goal;
   private boolean finished;

   public MineSelectionTask(BlockPos pos1, BlockPos pos2, double reach) {
      this.minPos = new BlockPos(Math.min(pos1.getX(), pos2.getX()), Math.min(pos1.getY(), pos2.getY()), Math.min(pos1.getZ(), pos2.getZ()));
      this.maxPos = new BlockPos(Math.max(pos1.getX(), pos2.getX()), Math.max(pos1.getY(), pos2.getY()), Math.max(pos1.getZ(), pos2.getZ()));
      int dx = this.maxPos.getX() - this.minPos.getX() + 1;
      int dy = this.maxPos.getY() - this.minPos.getY() + 1;
      int dz = this.maxPos.getZ() - this.minPos.getZ() + 1;
      this.totalVolume = dx * dy * dz;
      this.reach = reach > 0.5 ? reach : 3.6;
   }

   public MineSelectionTask(BlockPos pos1, BlockPos pos2) {
      this(pos1, pos2, Baritone.INSTANCE != null ? Baritone.INSTANCE.blockReach.getValue() : 3.6);
   }

   @Override
   public void onStart() {
      this.finished = false;
      this.minedCount = 0;
      this.currentMiningTarget = null;
      this.miningTicks = 0;
      this.recalculateCooldown = 0;
      this.breakDelay = 0;
      this.failedAttempts = 0;
   }

   @Override
   public void onTick() {
      if (this.mc.player != null && this.mc.world != null && !this.finished) {
         if (this.currentMiningTarget != null) {
            if (!this.isBreakable(this.currentMiningTarget)) {
               this.minedCount++;
               this.currentMiningTarget = null;
               this.miningTicks = 0;
               this.breakDelay = 3;
               this.stopMining();
            } else {
               Vec3d eyePos = this.mc.player.getEyePos();
               Vec3d blockCenter = new Vec3d(this.currentMiningTarget.getX() + 0.5, this.currentMiningTarget.getY() + 0.5, this.currentMiningTarget.getZ() + 0.5);
               double distSq = eyePos.squaredDistanceTo(blockCenter);
               if (distSq <= this.reach * this.reach && this.canSeeBlock(this.currentMiningTarget)) {
                  NavigationManager.getInstance().getMovementController().reset();
                  NavRotationController rotation = NavigationManager.getInstance().getRotationController();
                  rotation.lookAt(blockCenter);
                  rotation.update(30.0F);
                  BlockHitResult hit = this.raycastToBlock(this.currentMiningTarget);
                  if (hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(this.currentMiningTarget)) {
                     if (this.breakDelay > 0) {
                        this.breakDelay--;
                        return;
                     }

                     BlockState state = this.mc.world.getBlockState(this.currentMiningTarget);
                     this.equipBestTool(state);
                     this.miningTicks++;
                     this.mc.crosshairTarget = new BlockHitResult(hit.getPos(), hit.getSide(), this.currentMiningTarget, false);
                     if (this.mc.options != null) {
                        this.mc.options.attackKey.setPressed(true);
                     }

                     if (this.mc.interactionManager != null) {
                        this.mc.interactionManager.updateBlockBreakingProgress(this.currentMiningTarget, hit.getSide());
                        this.mc.player.swingHand(Hand.MAIN_HAND);
                     }
                  } else if (this.mc.options != null) {
                     this.mc.options.attackKey.setPressed(false);
                  }

                  return;
               }

               this.stopMining();
               this.currentMiningTarget = null;
               this.miningTicks = 0;
            }
         }

         BlockPos bestReachable = this.findBestReachableBlock();
         if (bestReachable != null) {
            this.currentMiningTarget = bestReachable;
            this.miningTicks = 0;
            Vec3d blockCenter = new Vec3d(this.currentMiningTarget.getX() + 0.5, this.currentMiningTarget.getY() + 0.5, this.currentMiningTarget.getZ() + 0.5);
            NavigationManager.getInstance().getMovementController().reset();
            NavRotationController rotation = NavigationManager.getInstance().getRotationController();
            rotation.lookAt(blockCenter);
            rotation.update(30.0F);
            BlockHitResult hit = this.raycastToBlock(this.currentMiningTarget);
            if (hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(this.currentMiningTarget)) {
               if (this.breakDelay > 0) {
                  this.breakDelay--;
                  return;
               }

               BlockState state = this.mc.world.getBlockState(this.currentMiningTarget);
               this.equipBestTool(state);
               this.miningTicks++;
               this.mc.crosshairTarget = new BlockHitResult(hit.getPos(), hit.getSide(), this.currentMiningTarget, false);
               if (this.mc.options != null) {
                  this.mc.options.attackKey.setPressed(true);
               }

               if (this.mc.interactionManager != null) {
                  this.mc.interactionManager.updateBlockBreakingProgress(this.currentMiningTarget, hit.getSide());
                  this.mc.player.swingHand(Hand.MAIN_HAND);
               }
            } else if (this.mc.options != null) {
               this.mc.options.attackKey.setPressed(false);
            }
         } else {
            this.stopMining();
            BlockPos nextTarget = this.findNextNavTarget();
            if (nextTarget == null) {
               this.finished = true;
               NavigationManager.getInstance().printMessage("§aВыделенная территория полностью вскопана! (Всего блоков: " + this.minedCount + ")");
            } else {
               if (this.recalculateCooldown > 0) {
                  this.recalculateCooldown--;
               }

               NavMovementController movement = NavigationManager.getInstance().getMovementController();
               boolean needsPath = this.path == null || this.path.isEmpty() || !movement.isActive() || movement.isStuck() || this.recalculateCooldown <= 0;
               if (needsPath && this.recalculateCooldown <= 0) {
                  this.recalculateCooldown = 20;
                  this.goal = new GoalNear(nextTarget, Math.max(1.5, this.reach * 0.8));
                  this.recalculatePath(nextTarget);
               }
            }
         }
      }
   }

   private void stopMining() {
      if (this.mc.options != null) {
         this.mc.options.attackKey.setPressed(false);
      }

      if (this.mc.interactionManager != null) {
         this.mc.interactionManager.cancelBlockBreaking();
      }
   }

   private BlockHitResult raycastToBlock(BlockPos pos) {
      if (this.mc.player != null && this.mc.world != null && pos != null) {
         Vec3d eyePos = this.mc.player.getEyePos();
         Vec3d rotVec = this.mc.player.getRotationVec(1.0F);
         Vec3d end = eyePos.add(rotVec.x * this.reach, rotVec.y * this.reach, rotVec.z * this.reach);
         return this.mc.world.raycast(new RaycastContext(eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
      } else {
         return null;
      }
   }

   private boolean isExposed(BlockPos pos) {
      if (this.mc.world == null) {
         return false;
      }

      for (Direction dir : Direction.values()) {
         BlockPos neighbor = pos.offset(dir);
         BlockState nState = this.mc.world.getBlockState(neighbor);
         if (nState.isAir() || !nState.isSolid()) {
            return true;
         }
      }

      return false;
   }

   private boolean canSeeBlock(BlockPos pos) {
      if (this.mc.player != null && this.mc.world != null && pos != null) {
         Vec3d eyePos = this.mc.player.getEyePos();
         Vec3d[] checkPoints = new Vec3d[]{
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.1, pos.getY() + 0.5, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.9, pos.getY() + 0.5, pos.getZ() + 0.5),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.1),
            new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.9)
         };

         for (Vec3d pt : checkPoints) {
            BlockHitResult hit = this.mc.world.raycast(new RaycastContext(eyePos, pt, ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
            if (hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(pos)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private BlockPos findBestReachableBlock() {
      if (this.mc.player != null && this.mc.world != null) {
         Vec3d eyePos = this.mc.player.getEyePos();
         double maxDistSq = this.reach * this.reach;
         int reachCeil = (int)Math.ceil(this.reach) + 1;
         int minReachX = Math.max(this.minPos.getX(), (int)Math.floor(eyePos.x - reachCeil));
         int maxReachX = Math.min(this.maxPos.getX(), (int)Math.floor(eyePos.x + reachCeil));
         int minReachY = Math.max(this.minPos.getY(), (int)Math.floor(eyePos.y - reachCeil));
         int maxReachY = Math.min(this.maxPos.getY(), (int)Math.floor(eyePos.y + reachCeil));
         int minReachZ = Math.max(this.minPos.getZ(), (int)Math.floor(eyePos.z - reachCeil));
         int maxReachZ = Math.min(this.maxPos.getZ(), (int)Math.floor(eyePos.z + reachCeil));
         BlockPos best = null;
         double bestDistSq = Double.MAX_VALUE;
         int highestY = Integer.MIN_VALUE;

         for (int y = maxReachY; y >= minReachY; y--) {
            for (int x = minReachX; x <= maxReachX; x++) {
               for (int z = minReachZ; z <= maxReachZ; z++) {
                  BlockPos pos = new BlockPos(x, y, z);
                  if (this.isBreakable(pos) && this.isExposed(pos)) {
                     double distSq = eyePos.squaredDistanceTo(x + 0.5, y + 0.5, z + 0.5);
                     if (distSq <= maxDistSq && this.canSeeBlock(pos)) {
                        if (y > highestY) {
                           highestY = y;
                           best = pos;
                           bestDistSq = distSq;
                        } else if (y == highestY && distSq < bestDistSq) {
                           best = pos;
                           bestDistSq = distSq;
                        }
                     }
                  }
               }
            }

            if (best != null) {
               return best;
            }
         }

         return best;
      } else {
         return null;
      }
   }

   private BlockPos findNextNavTarget() {
      if (this.mc.player != null && this.mc.world != null) {
         Vec3d eyePos = this.mc.player.getEyePos();
         BlockPos best = null;
         double bestDistSq = Double.MAX_VALUE;

         for (int y = this.maxPos.getY(); y >= this.minPos.getY(); y--) {
            for (int x = this.minPos.getX(); x <= this.maxPos.getX(); x++) {
               for (int z = this.minPos.getZ(); z <= this.maxPos.getZ(); z++) {
                  BlockPos pos = new BlockPos(x, y, z);
                  if (this.isBreakable(pos) && this.isExposed(pos)) {
                     double distSq = eyePos.squaredDistanceTo(x + 0.5, y + 0.5, z + 0.5);
                     if (distSq < bestDistSq) {
                        bestDistSq = distSq;
                        best = pos;
                     }
                  }
               }
            }

            if (best != null) {
               return best;
            }
         }

         return best;
      } else {
         return null;
      }
   }

   private boolean isBreakable(BlockPos pos) {
      if (this.mc.world == null) {
         return false;
      }

      BlockState state = this.mc.world.getBlockState(pos);
      if (!state.isAir() && state.getFluidState().isEmpty()) {
         float hardness = state.getHardness(this.mc.world, pos);
         if (hardness < 0.0F) {
            return false;
         }

         net.minecraft.block.Block b = state.getBlock();
         return b != Blocks.BEDROCK && b != Blocks.BARRIER && b != Blocks.END_PORTAL && b != Blocks.END_PORTAL_FRAME && b != Blocks.NETHER_PORTAL;
      } else {
         return false;
      }
   }

   private void equipBestTool(BlockState state) {
      if (this.mc.player != null) {
         int bestSlot = -1;
         float bestSpeed = 1.0F;

         for (int i = 0; i < 9; i++) {
            ItemStack stack = this.mc.player.getInventory().getStack(i);
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
               bestSpeed = speed;
               bestSlot = i;
            }
         }

         if (bestSlot != -1 && this.mc.player.getInventory().getSelectedSlot() != bestSlot) {
            NavInventory.selectHotbarSlot(bestSlot);
         }
      }
   }

   private void recalculatePath(BlockPos target) {
      if (this.mc.player != null && this.mc.world != null) {
         BlockPos start = this.mc.player.getBlockPos();
         NavGoal navGoal = new GoalNear(target, 2.5);
         this.goal = navGoal;
         List<PathNode> newPath = PathFinder.findPath(this.mc.world, start, navGoal);
         if (newPath != null && !newPath.isEmpty()) {
            this.path = newPath;
            this.failedAttempts = 0;
            NavigationManager.getInstance().getMovementController().setPath(newPath);
         } else {
            this.failedAttempts++;
            if (this.failedAttempts >= 30) {
               NavigationManager.getInstance().failTask("Не удалось построить путь к блоку");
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
      this.stopMining();
   }

   @Override
   public String getName() {
      return "Mine Sel ["
         + this.minPos.getX()
         + " "
         + this.minPos.getY()
         + " "
         + this.minPos.getZ()
         + " -> "
         + this.maxPos.getX()
         + " "
         + this.maxPos.getY()
         + " "
         + this.maxPos.getZ()
         + "]";
   }

   @Override
   public String getStatus() {
      if (this.finished) {
         return "Вскопано (" + this.minedCount + " блоков)";
      }

      if (this.currentMiningTarget != null) {
         return "Копает "
            + this.currentMiningTarget.getX()
            + ", "
            + this.currentMiningTarget.getY()
            + ", "
            + this.currentMiningTarget.getZ()
            + " ("
            + this.miningTicks
            + " тиков)";
      }

      NavMovementController movement = NavigationManager.getInstance().getMovementController();
      int left = this.path.isEmpty() ? 0 : Math.max(0, this.path.size() - movement.getCurrentIndex());
      return "Идёт к блоку, осталось точек пути: " + left;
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
