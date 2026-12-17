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
import net.minecraft.util.Hand;
import net.minecraft.item.ItemStack;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.block.BlockState;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult.Type;

public class MineBlockTask implements NavTask {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final BlockPos targetBlock;
   private final double reach;
   private final NavGoal goal;
   private List<PathNode> path = Collections.emptyList();
   private boolean finished;
   private int miningTicks;
   private int recalculateCooldown;

   public MineBlockTask(BlockPos targetBlock, double reach) {
      this.targetBlock = targetBlock;
      this.reach = reach > 0.5 ? reach : 3.6;
      this.goal = new GoalNear(targetBlock, Math.max(1.5, this.reach * 0.8));
   }

   public MineBlockTask(BlockPos targetBlock) {
      this(targetBlock, Baritone.INSTANCE != null ? Baritone.INSTANCE.blockReach.getValue() : 3.6);
   }

   @Override
   public void onStart() {
      this.finished = false;
      this.miningTicks = 0;
      this.recalculateCooldown = 0;
      this.recalculatePath();
   }

   @Override
   public void onTick() {
      if (this.mc.player != null && this.mc.world != null && !this.finished) {
         BlockState state = this.mc.world.getBlockState(this.targetBlock);
         if (state.isAir()) {
            this.stopMining();
            this.finished = true;
         } else {
            Vec3d eyePos = this.mc.player.getEyePos();
            Vec3d blockCenter = new Vec3d(this.targetBlock.getX() + 0.5, this.targetBlock.getY() + 0.5, this.targetBlock.getZ() + 0.5);
            double distSq = eyePos.squaredDistanceTo(blockCenter);
            if (distSq <= this.reach * this.reach) {
               NavigationManager.getInstance().getMovementController().reset();
               this.tickBreaking(this.targetBlock, state, blockCenter);
            } else {
               this.stopMining();
               if (this.recalculateCooldown > 0) {
                  this.recalculateCooldown--;
               }

               NavMovementController movement = NavigationManager.getInstance().getMovementController();
               if ((movement.isStuck() || !movement.isActive()) && this.recalculateCooldown <= 0) {
                  this.recalculateCooldown = 20;
                  this.recalculatePath();
               }
            }
         }
      }
   }

   protected final void tickBreaking(BlockPos block, BlockState state, Vec3d blockCenter) {
      NavRotationController rotation = NavigationManager.getInstance().getRotationController();
      rotation.lookAt(blockCenter);
      rotation.update(30.0F);
      BlockHitResult hit = this.raycastToBlock(block);
      if (hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(block)) {
         this.equipBestTool(state);
         this.miningTicks++;
         this.mc.crosshairTarget = new BlockHitResult(hit.getPos(), hit.getSide(), block, false);
         if (this.mc.options != null) {
            this.mc.options.attackKey.setPressed(true);
         }

         if (this.mc.interactionManager != null) {
            this.mc.interactionManager.updateBlockBreakingProgress(block, hit.getSide());
            this.mc.player.swingHand(Hand.MAIN_HAND);
         }
      } else if (this.mc.options != null) {
         this.mc.options.attackKey.setPressed(false);
      }
   }

   protected final void stopMining() {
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
         Vec3d rotVec = ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.INSTANCE.hasActiveRotation()
            ? ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController.INSTANCE.getRotation().toVector()
            : this.mc.player.getRotationVec(1.0F);
         Vec3d end = eyePos.add(rotVec.x * this.reach, rotVec.y * this.reach, rotVec.z * this.reach);
         return this.mc.world.raycast(new RaycastContext(eyePos, end, ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
      } else {
         return null;
      }
   }

   protected void equipBestTool(BlockState state) {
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

   private void recalculatePath() {
      if (this.mc.player != null && this.mc.world != null) {
         BlockPos start = this.mc.player.getBlockPos();
         List<PathNode> newPath = PathFinder.findPath(this.mc.world, start, this.goal);
         if (newPath != null && !newPath.isEmpty()) {
            this.path = newPath;
            NavigationManager.getInstance().getMovementController().setPath(newPath);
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
      return "Mine " + this.targetBlock.getX() + ", " + this.targetBlock.getY() + ", " + this.targetBlock.getZ();
   }

   @Override
   public String getStatus() {
      if (this.finished) {
         return "Вскопано";
      }

      if (this.mc.player != null
         && this.mc
               .player
               .getEyePos()
               .squaredDistanceTo(new Vec3d(this.targetBlock.getX() + 0.5, this.targetBlock.getY() + 0.5, this.targetBlock.getZ() + 0.5))
            <= this.reach * this.reach) {
         return "Копает (" + this.miningTicks + " тиков)";
      }

      NavMovementController movement = NavigationManager.getInstance().getMovementController();
      int left = this.path.isEmpty() ? 0 : Math.max(0, this.path.size() - movement.getCurrentIndex());
      return "Идёт к блоку, осталось точек: " + left;
   }

   @Override
   public NavGoal getGoal() {
      return this.goal;
   }

   @Override
   public List<PathNode> getPath() {
      return this.path;
   }

   public BlockPos getTargetBlock() {
      return this.targetBlock;
   }
}
