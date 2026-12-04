package ru.recoin.common.navigation.tasks;

import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.NavMovementController;
import ru.recoin.common.navigation.control.NavRotationController;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.control.NavInventory;
import ru.recoin.common.navigation.control.NavSilentRotation;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult.Type;

public class NukerTask implements NavTask {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final NukerTask.NukerMode mode;
   private final String targetQuery;
   private final Block customBlock;
   private final double reach;
   private final double radius;
   private final boolean autoWalk;
   private final boolean breakUnder;
   private final int delayTicks;
   private BlockPos currentMiningTarget;
   private int miningTicks;
   private int minedCount;
   private int breakDelay;
   private int recalculateCooldown;
   private int failedAttempts;
   private boolean finished;
   private List<PathNode> path = Collections.emptyList();
   private NavGoal goal;
   private final Set<BlockPos> unreachableBlocks = new HashSet<>();

   public NukerTask(NukerTask.NukerMode mode, double reach, double radius, boolean autoWalk, boolean breakUnder, int delayTicks) {
      this(mode, "", reach, radius, autoWalk, breakUnder, delayTicks);
   }

   public NukerTask(NukerTask.NukerMode mode, String targetQuery, double reach, double radius, boolean autoWalk, boolean breakUnder, int delayTicks) {
      this.mode = mode;
      this.targetQuery = targetQuery != null ? targetQuery.trim().toLowerCase(Locale.ROOT) : "";
      this.customBlock = this.mode == NukerTask.NukerMode.CUSTOM && !this.targetQuery.isEmpty() ? NukerTargets.findBlock(this.targetQuery) : null;
      this.reach = reach > 0.5 ? reach : 3.6;
      this.radius = radius > 1.0 ? radius : 16.0;
      this.autoWalk = autoWalk;
      this.breakUnder = breakUnder;
      this.delayTicks = Math.max(0, delayTicks);
   }

   public NukerTask(NukerTask.NukerMode mode, Block block, double reach, double radius, boolean autoWalk, boolean breakUnder, int delayTicks) {
      this.mode = mode;
      this.customBlock = block;
      this.targetQuery = block != null ? Registries.BLOCK.getId(block).getPath() : "";
      this.reach = reach > 0.5 ? reach : 3.6;
      this.radius = radius > 1.0 ? radius : 16.0;
      this.autoWalk = autoWalk;
      this.breakUnder = breakUnder;
      this.delayTicks = Math.max(0, delayTicks);
   }

   @Override
   public void onStart() {
      this.finished = false;
      this.minedCount = 0;
      this.currentMiningTarget = null;
      this.miningTicks = 0;
      this.breakDelay = 0;
      this.recalculateCooldown = 0;
      this.failedAttempts = 0;
      this.unreachableBlocks.clear();
   }

   @Override
   public void onTick() {
      if (this.mc.player != null && this.mc.world != null && !this.finished) {
         if (this.unreachableBlocks.size() > 64) {
            this.unreachableBlocks.clear();
         }

         if (this.currentMiningTarget != null) {
            BlockState state = this.mc.world.getBlockState(this.currentMiningTarget);
            if (!state.isAir() && this.matchesTarget(state, this.currentMiningTarget)) {
               Vec3d eyePos = this.mc.player.getEyePos();
               Vec3d blockCenter = Vec3d.ofCenter(this.currentMiningTarget);
               double distSq = eyePos.squaredDistanceTo(blockCenter);
               if (distSq <= this.reach * this.reach) {
                  if (this.isFire(state)) {
                     this.extinguishFire(this.currentMiningTarget);
                     this.minedCount++;
                     this.currentMiningTarget = null;
                     this.miningTicks = 0;
                     this.breakDelay = this.delayTicks;
                     return;
                  }

                  if (this.canSeeBlock(this.currentMiningTarget)) {
                     NavigationManager.getInstance().getMovementController().reset();
                     this.rotateTo(blockCenter);
                     BlockHitResult hit = this.raycastToBlock(this.currentMiningTarget);
                     Direction side = hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(this.currentMiningTarget)
                        ? hit.getSide()
                        : Direction.UP;
                     if (this.breakDelay > 0) {
                        this.breakDelay--;
                        return;
                     }

                     this.equipBestTool(state);
                     this.miningTicks++;
                     this.mc.crosshairTarget = new BlockHitResult(blockCenter, side, this.currentMiningTarget, false);
                     if (this.mc.options != null) {
                        this.mc.options.attackKey.setPressed(true);
                     }

                     if (this.mc.interactionManager != null) {
                        this.mc.interactionManager.updateBlockBreakingProgress(this.currentMiningTarget, side);
                        this.mc.player.swingHand(Hand.MAIN_HAND);
                     }

                     return;
                  }

                  this.stopMining();
                  this.currentMiningTarget = null;
                  this.miningTicks = 0;
               } else {
                  this.stopMining();
                  this.currentMiningTarget = null;
                  this.miningTicks = 0;
               }
            } else {
               this.minedCount++;
               this.currentMiningTarget = null;
               this.miningTicks = 0;
               this.breakDelay = this.delayTicks;
               this.stopMining();
            }
         }

         BlockPos reachable = this.findBestReachableBlock();
         if (reachable != null) {
            this.currentMiningTarget = reachable;
            this.miningTicks = 0;
            BlockState state = this.mc.world.getBlockState(reachable);
            Vec3d blockCenter = Vec3d.ofCenter(reachable);
            NavigationManager.getInstance().getMovementController().reset();
            this.rotateTo(blockCenter);
            if (this.isFire(state)) {
               this.extinguishFire(reachable);
               this.minedCount++;
               this.currentMiningTarget = null;
               this.breakDelay = this.delayTicks;
            } else {
               BlockHitResult hit = this.raycastToBlock(reachable);
               Direction side = hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(reachable) ? hit.getSide() : Direction.UP;
               if (this.breakDelay > 0) {
                  this.breakDelay--;
               } else {
                  this.equipBestTool(state);
                  this.miningTicks++;
                  this.mc.crosshairTarget = new BlockHitResult(blockCenter, side, reachable, false);
                  if (this.mc.options != null) {
                     this.mc.options.attackKey.setPressed(true);
                  }

                  if (this.mc.interactionManager != null) {
                     this.mc.interactionManager.updateBlockBreakingProgress(reachable, side);
                     this.mc.player.swingHand(Hand.MAIN_HAND);
                  }
               }
            }
         } else {
            this.stopMining();
            if (this.autoWalk) {
               BlockPos nextTarget = this.findNextNavTarget();
               if (nextTarget == null) {
                  NavigationManager.getInstance().getMovementController().reset();
                  this.path = Collections.emptyList();
                  this.finished = true;
                  NavigationManager.getInstance().printMessage("§b§lBaritone Nuker §7» §aРабота завершена! Уничтожено блоков: " + this.minedCount);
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
   }

   private void extinguishFire(BlockPos pos) {
      if (this.mc.interactionManager != null && this.mc.player != null) {
         NavigationManager.getInstance().getMovementController().reset();
         this.rotateTo(Vec3d.ofCenter(pos));
         this.mc.interactionManager.attackBlock(pos, Direction.UP);
         this.mc.player.swingHand(Hand.MAIN_HAND);
      }
   }

   private boolean isClientLook() {
      return true;
   }

   private void rotateTo(Vec3d target) {
      if (this.mc.player != null) {
         if (this.isClientLook()) {
            NavRotationController rotation = NavigationManager.getInstance().getRotationController();
            rotation.lookAt(target);
            rotation.update(30.0F);
         } else {
            Vec3d eyes = this.mc.player.getEyePos();
            double dx = target.x - eyes.x;
            double dy = target.y - eyes.y;
            double dz = target.z - eyes.z;
            double dist2d = Math.hypot(dx, dz);
            float yaw = dist2d > 0.001 ? (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F : this.mc.player.getYaw();
            float pitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.max(dist2d, 0.001))));
            NavSilentRotation.update(yaw, pitch, 30.0F, false);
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

   private boolean isFire(BlockState state) {
      return state == null ? false : state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE) || state.getBlock() instanceof AbstractFireBlock;
   }

   private boolean isBreakable(BlockPos pos) {
      if (this.mc.world == null) {
         return false;
      }

      BlockState state = this.mc.world.getBlockState(pos);
      if (state == null || state.isAir() || !state.getFluidState().isEmpty()) {
         return false;
      }

      if (this.isFire(state)) {
         return true;
      }

      float hardness = state.getHardness(this.mc.world, pos);
      if (hardness < 0.0F) {
         return false;
      }

      Block b = state.getBlock();
      return b != Blocks.BEDROCK && b != Blocks.BARRIER && b != Blocks.END_PORTAL && b != Blocks.END_PORTAL_FRAME && b != Blocks.NETHER_PORTAL;
   }

   private boolean matchesTarget(BlockState state, BlockPos pos) {
      if (state == null || state.isAir()) {
         return false;
      }

      if (this.isFire(state)) {
         if (this.mode == NukerTask.NukerMode.FIRE || this.mode == NukerTask.NukerMode.ALL || this.mode == NukerTask.NukerMode.LIST) {
            return true;
         } else if (this.mode != NukerTask.NukerMode.CUSTOM) {
            return false;
         } else {
            return this.customBlock == null || this.customBlock != Blocks.FIRE && this.customBlock != Blocks.SOUL_FIRE
               ? this.targetQuery.contains("fire") || this.targetQuery.contains("огонь")
               : true;
         }
      } else {
         if (this.mode == NukerTask.NukerMode.FIRE) {
            return false;
         }

         if (this.mode == NukerTask.NukerMode.ALL) {
            return this.isBreakable(pos);
         }

         if (this.mode == NukerTask.NukerMode.LIST) {
            return NukerTargets.containsBlock(state.getBlock()) && this.isBreakable(pos);
         }

         if (this.mode != NukerTask.NukerMode.CUSTOM) {
            return false;
         }

         if (this.customBlock != null && state.isOf(this.customBlock)) {
            return this.isBreakable(pos);
         }

         if (!this.targetQuery.isEmpty()) {
            String id = Registries.BLOCK.getId(state.getBlock()).getPath().toLowerCase(Locale.ROOT);
            if (id.contains(this.targetQuery)) {
               return this.isBreakable(pos);
            }
         }

         return false;
      }
   }

   private boolean isUnderPlayer(BlockPos pos) {
      if (this.mc.player == null) {
         return false;
      }

      BlockPos playerPos = this.mc.player.getBlockPos();
      if (pos.equals(playerPos.down())) {
         return true;
      }

      double minX = this.mc.player.getBoundingBox().minX;
      double maxX = this.mc.player.getBoundingBox().maxX;
      double minZ = this.mc.player.getBoundingBox().minZ;
      double maxZ = this.mc.player.getBoundingBox().maxZ;
      int playerY = playerPos.getY();
      return pos.getY() != playerY - 1
         ? false
         : pos.getX() >= Math.floor(minX) && pos.getX() <= Math.floor(maxX) && pos.getZ() >= Math.floor(minZ) && pos.getZ() <= Math.floor(maxZ);
   }

   private BlockPos findBestReachableBlock() {
      if (this.mc.player != null && this.mc.world != null) {
         Vec3d eyePos = this.mc.player.getEyePos();
         double maxDistSq = this.reach * this.reach;
         int reachCeil = (int)Math.ceil(this.reach) + 1;
         int minReachX = (int)Math.floor(eyePos.x - reachCeil);
         int maxReachX = (int)Math.floor(eyePos.x + reachCeil);
         int minReachY = (int)Math.floor(eyePos.y - reachCeil);
         int maxReachY = (int)Math.floor(eyePos.y + reachCeil);
         int minReachZ = (int)Math.floor(eyePos.z - reachCeil);
         int maxReachZ = (int)Math.floor(eyePos.z + reachCeil);
         BlockPos best = null;
         double bestDistSq = Double.MAX_VALUE;
         int highestY = Integer.MIN_VALUE;

         for (int y = maxReachY; y >= minReachY; y--) {
            for (int x = minReachX; x <= maxReachX; x++) {
               for (int z = minReachZ; z <= maxReachZ; z++) {
                  BlockPos pos = new BlockPos(x, y, z);
                  if (this.breakUnder || !this.isUnderPlayer(pos)) {
                     BlockState state = this.mc.world.getBlockState(pos);
                     if (this.matchesTarget(state, pos) && this.isBreakable(pos)) {
                        double distSq = eyePos.squaredDistanceTo(x + 0.5, y + 0.5, z + 0.5);
                        if (!(distSq > maxDistSq)) {
                           if (this.isFire(state)) {
                              if (this.canSeeFire(pos) && distSq < bestDistSq) {
                                 best = pos;
                                 bestDistSq = distSq;
                              }
                           } else if (this.isExposed(pos) && this.canSeeBlock(pos)) {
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
               }
            }

            if (best != null && this.isFire(this.mc.world.getBlockState(best))) {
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
         BlockPos playerPos = this.mc.player.getBlockPos();
         BlockPos best = null;
         double bestDistSq = Double.MAX_VALUE;
         int r = (int)this.radius;
         int rY = Math.min(r, 16);

         for (int y = rY; y >= -rY; y--) {
            for (int x = -r; x <= r; x++) {
               for (int z = -r; z <= r; z++) {
                  BlockPos pos = playerPos.add(x, y, z);
                  if (!this.unreachableBlocks.contains(pos) && (this.breakUnder || !this.isUnderPlayer(pos))) {
                     BlockState state = this.mc.world.getBlockState(pos);
                     if (this.matchesTarget(state, pos) && this.isBreakable(pos) && (this.isFire(state) || this.isExposed(pos))) {
                        double distSq = eyePos.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                        if (distSq < bestDistSq) {
                           bestDistSq = distSq;
                           best = pos;
                        }
                     }
                  }
               }
            }
         }

         return best;
      } else {
         return null;
      }
   }

   private boolean canSeeFire(BlockPos pos) {
      if (this.mc.player != null && this.mc.world != null && pos != null) {
         Vec3d eyePos = this.mc.player.getEyePos();
         Vec3d center = Vec3d.ofCenter(pos);
         BlockHitResult hit = this.mc
            .world
            .raycast(new RaycastContext(eyePos, center, net.minecraft.world.RaycastContext.ShapeType.COLLIDER, FluidHandling.NONE, this.mc.player));
         return hit == null || hit.getType() == Type.MISS || hit.getBlockPos().equals(pos);
      } else {
         return false;
      }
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
            BlockHitResult hit = this.mc
               .world
               .raycast(new RaycastContext(eyePos, pt, net.minecraft.world.RaycastContext.ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
            if (hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(pos)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private BlockHitResult raycastToBlock(BlockPos pos) {
      if (this.mc.player != null && this.mc.world != null && pos != null) {
         Vec3d eyePos = this.mc.player.getEyePos();
         Vec3d rotVec = this.mc.player.getRotationVec(1.0F);
         Vec3d end = eyePos.add(rotVec.x * this.reach, rotVec.y * this.reach, rotVec.z * this.reach);
         return this.mc.world.raycast(new RaycastContext(eyePos, end, net.minecraft.world.RaycastContext.ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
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
         if (nState.isAir() || !nState.isOpaqueFullCube()) {
            return true;
         }
      }

      return false;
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
         NavGoal navGoal = new GoalNear(target, Math.max(1.5, this.reach * 0.8));
         this.goal = navGoal;
         List<PathNode> newPath = PathFinder.findPath(this.mc.world, start, navGoal);
         if (newPath != null && !newPath.isEmpty()) {
            this.path = newPath;
            this.failedAttempts = 0;
            NavigationManager.getInstance().getMovementController().setPath(newPath);
         } else {
            this.failedAttempts++;
            if (this.failedAttempts >= 5) {
               this.unreachableBlocks.add(target);
               this.failedAttempts = 0;
            }

            NavigationManager.getInstance().getMovementController().reset();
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
      if (!this.isClientLook()) {
         NavSilentRotation.stop();
      }
   }

   @Override
   public String getName() {
      return "Nuker [" + this.mode.name() + (this.mode == NukerTask.NukerMode.CUSTOM ? ": " + this.targetQuery : "") + "]";
   }

   @Override
   public String getStatus() {
      if (this.finished) {
         return "Завершено (уничтожено: " + this.minedCount + ")";
      } else if (this.currentMiningTarget != null) {
         return "Ломает: "
            + this.currentMiningTarget.getX()
            + ", "
            + this.currentMiningTarget.getY()
            + ", "
            + this.currentMiningTarget.getZ()
            + " ("
            + this.miningTicks
            + " тиков, вскопано: "
            + this.minedCount
            + ")";
      } else {
         NavMovementController movement = NavigationManager.getInstance().getMovementController();
         if (movement.isActive() && this.path != null && !this.path.isEmpty()) {
            int left = Math.max(0, this.path.size() - movement.getCurrentIndex());
            return "Идёт к цели, осталось точек: " + left + " (уничтожено: " + this.minedCount + ")";
         } else {
            return "Ожидание блоков в радиусе (уничтожено: " + this.minedCount + ")";
         }
      }
   }

   @Override
   public NavGoal getGoal() {
      return this.goal;
   }

   @Override
   public List<PathNode> getPath() {
      return this.path;
   }

   public enum NukerMode {
      LIST,
      FIRE,
      ALL,
      CUSTOM;
   }
}
