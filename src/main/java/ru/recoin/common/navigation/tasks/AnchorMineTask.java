package ru.recoin.common.navigation.tasks;

import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.NavMovementController;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.control.NavInventory;
import ru.recoin.common.navigation.control.NavSilentRotation;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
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

public class AnchorMineTask implements NavTask {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final BlockPos target;
   private final double reach;
   private final NavGoal goal;
   private List<PathNode> path = Collections.emptyList();
   private boolean finished;
   private boolean mining;
   private int miningTicks;
   private int confirmTicks;
   private int recalculateCooldown;
   private int restored;
   private final Random random = new Random();
   private boolean near;
   private String lastStatus = "идёт";

   public AnchorMineTask(BlockPos target) {
      this.target = target;
      double r = Baritone.INSTANCE != null ? Baritone.INSTANCE.blockReach.getValue() : 4.0;
      this.reach = Math.min(r > 0.5 ? r : 4.0, 4.5);
      this.goal = new GoalNear(target, Math.max(1.5, this.reach * 0.7));
   }

   @Override
   public void onStart() {
      this.finished = false;
      this.mining = false;
      this.miningTicks = 0;
      this.confirmTicks = 0;
      this.recalculatePath();
   }

   @Override
   public void onTick() {
      if (this.mc.player != null && this.mc.world != null && !this.finished && this.mc.interactionManager != null) {
         BlockState state = this.mc.world.getBlockState(this.target);
         if (!state.isOf(Blocks.RESPAWN_ANCHOR)) {
            if (this.mining) {
               if (this.mc.options != null) {
                  this.mc.options.attackKey.setPressed(false);
               }

               this.mining = false;
               this.confirmTicks = 0;
            }

            if (++this.confirmTicks >= 15) {
               this.finished = true;
            }
         } else {
            if (this.confirmTicks > 0) {
               this.confirmTicks = 0;
               this.restored++;
            }

            Vec3d center = Vec3d.ofCenter(this.target);
            if (this.mc.player.getEyePos().squaredDistanceTo(center) <= this.reach * this.reach) {
               this.near = true;
               NavigationManager.getInstance().getMovementController().reset();
            } else {
               this.near = false;
               if (this.mining) {
                  this.abort();
               }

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

   public void mineUpdate(boolean clientLook) {
      if (this.near && !this.finished && this.mc.player != null && this.mc.world != null && this.mc.interactionManager != null) {
         BlockState state = this.mc.world.getBlockState(this.target);
         if (state.isOf(Blocks.RESPAWN_ANCHOR)) {
            Vec3d eye = this.mc.player.getEyePos();
            BlockPos minePos = this.target;
            Vec3d center = Vec3d.ofCenter(this.target);
            BlockHitResult direct = this.clip(eye, center);
            if (direct.getType() == Type.BLOCK && !direct.getBlockPos().equals(this.target)) {
               Vec3d face = null;

               for (Direction d : Direction.values()) {
                  Vec3d p = center.add(d.getOffsetX() * 0.45, d.getOffsetY() * 0.45, d.getOffsetZ() * 0.45);
                  BlockHitResult h = this.clip(eye, p);
                  if (h.getType() == Type.BLOCK && h.getBlockPos().equals(this.target)) {
                     face = p;
                     break;
                  }
               }

               if (face != null) {
                  center = face;
               } else {
                  BlockPos obstacle = direct.getBlockPos();
                  BlockState os = this.mc.world.getBlockState(obstacle);
                  if (!os.isAir()
                     && os.getHardness(this.mc.world, obstacle) >= 0.0F
                     && eye.squaredDistanceTo(Vec3d.ofCenter(obstacle)) <= this.reach * this.reach) {
                     minePos = obstacle;
                     state = os;
                     center = Vec3d.ofCenter(obstacle);
                  }
               }
            }

            double dx = center.x - eye.x;
            double dy = center.y - eye.y;
            double dz = center.z - eye.z;
            float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
            float pitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
            float dist = (float)Math.hypot(MathHelper.wrapDegrees(yaw - this.mc.player.getYaw()), pitch - this.mc.player.getPitch());
            float speed = Math.max(1.2F, MathHelper.clamp(dist * 0.45F, 6.0F, 40.0F) * (0.92F + this.random.nextFloat() * 0.16F));
            NavSilentRotation.update(yaw, pitch, speed, clientLook);
            BlockHitResult hit = this.raycast();
            if (hit != null && hit.getType() == Type.BLOCK && hit.getBlockPos().equals(minePos)) {
               this.equipPickaxe(state);
               this.mining = true;
               this.miningTicks++;
               if (this.mc.options != null) {
                  this.mc.options.attackKey.setPressed(false);
               }

               this.mc.interactionManager.updateBlockBreakingProgress(minePos, hit.getSide());
               this.lastStatus = (minePos.equals(this.target) ? "копает " : "ломает помеху ")
                  + this.miningTicks
                  + "т, "
                  + this.mc.player.getMainHandStack().getName().getString();
               this.mc.player.swingHand(Hand.MAIN_HAND);
            } else {
               this.lastStatus = "наводится";
            }
         }
      }
   }

   private void abort() {
      this.mining = false;
      this.miningTicks = 0;
      if (this.mc.options != null) {
         this.mc.options.attackKey.setPressed(false);
      }

      if (this.mc.interactionManager != null) {
         this.mc.interactionManager.cancelBlockBreaking();
      }

      NavSilentRotation.stop();
   }

   private BlockHitResult clip(Vec3d from, Vec3d to) {
      return this.mc.world.raycast(new RaycastContext(from, to, ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
   }

   private BlockHitResult raycast() {
      Vec3d eye = this.mc.player.getEyePos();
      Vec3d dir = this.mc.player.getRotationVec(1.0F);
      return this.mc.world.raycast(new RaycastContext(eye, eye.add(dir.multiply(this.reach + 0.5)), ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
   }

   private void equipPickaxe(BlockState state) {
      int best = -1;
      float bestSpeed = 1.0F;

      for (int i = 0; i < 9; i++) {
         ItemStack stack = this.mc.player.getInventory().getStack(i);
         if (stack.isSuitableFor(state)) {
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
               bestSpeed = speed;
               best = i;
            }
         }
      }

      if (best != -1 && this.mc.player.getInventory().getSelectedSlot() != best) {
         NavInventory.selectHotbarSlot(best);
         this.abort();
      }
   }

   private void recalculatePath() {
      if (this.mc.player != null && this.mc.world != null) {
         List<PathNode> newPath = PathFinder.findPath(this.mc.world, this.mc.player.getBlockPos(), this.goal);
         if (newPath != null && !newPath.isEmpty()) {
            this.path = newPath;
            NavigationManager.getInstance().getMovementController().setPath(newPath);
         }
      }
   }

   public String getDebug() {
      return this.lastStatus + ", near=" + this.near + ", восст=" + this.restored;
   }

   public boolean isNear() {
      return this.near && !this.finished;
   }

   public int getRestored() {
      return this.restored;
   }

   @Override
   public boolean isFinished() {
      return this.finished;
   }

   @Override
   public void onStop() {
      NavigationManager.getInstance().getMovementController().reset();
      this.abort();
   }

   @Override
   public String getName() {
      return "Anchor " + this.target.getX() + ", " + this.target.getY() + ", " + this.target.getZ();
   }

   @Override
   public String getStatus() {
      if (this.finished) {
         return "Добыт";
      } else {
         return this.mining ? "Копает (" + this.miningTicks + " тиков)" : "Идёт к якорю";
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
}
