package ru.recoin.common.navigation.control;

import ru.recoin.common.navigation.NavMoveInput;
import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.pathfinding.MovementType;
import ru.recoin.common.navigation.pathfinding.PathCurve;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.tasks.GotoTask;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.HitResult.Type;

public class NavMovementController {
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private List<PathNode> currentPath;
   private int currentIndex;
   private boolean active;
   private boolean shouldForward;
   private boolean shouldJump;
   private boolean shouldSprint;
   private float strafe;
   private Vec3d lastPos = Vec3d.ZERO;
   private int stuckTicks;
   private int offTrackTicks;
   private boolean stuck;
   private boolean surfacingForAir;
   private int lastIndex = -1;
   private int nodeTicks;
   private long pathSeed;
   private int alignTicks;

   public void setPath(List<PathNode> path) {
      this.currentPath = path;
      this.currentIndex = 0;
      this.active = path != null && !path.isEmpty();
      this.shouldForward = false;
      this.shouldJump = false;
      this.shouldSprint = false;
      this.strafe = 0.0F;
      this.alignTicks = 0;
      this.stuckTicks = 0;
      this.offTrackTicks = 0;
      this.stuck = false;
      this.surfacingForAir = false;
      this.lastIndex = -1;
      this.nodeTicks = 0;
      if (!this.active || this.pathSeed == 0L) {
         this.pathSeed = System.nanoTime();
      }

      if (this.mc.player != null) {
         this.lastPos = this.mc.player.getEntityPos();
      }
   }

   public void reset() {
      this.active = false;
      this.currentPath = null;
      this.currentIndex = 0;
      this.shouldForward = false;
      this.shouldJump = false;
      this.shouldSprint = false;
      this.strafe = 0.0F;
      this.alignTicks = 0;
      this.stuckTicks = 0;
      this.offTrackTicks = 0;
      this.stuck = false;
      this.surfacingForAir = false;
      this.lastIndex = -1;
      this.nodeTicks = 0;
   }

   public void update(NavRotationController rotationController) {
      if (this.active && this.mc.player != null && this.currentPath != null && this.currentIndex < this.currentPath.size()) {
         boolean inWater = this.mc.player.isTouchingWater();
         boolean climbing = this.isPlayerClimbing();
         boolean onStairs = this.isPlayerOnOrNearStairs();
         Vec3d playerPos = this.mc.player.getEntityPos();
         double movedH = Math.hypot(playerPos.x - this.lastPos.x, playerPos.z - this.lastPos.z);
         double movedV = Math.abs(playerPos.y - this.lastPos.y);
         double movedTotal = !inWater && !climbing ? movedH : Math.hypot(movedH, movedV);
         if (this.shouldForward && movedTotal < 0.03) {
            this.stuckTicks++;
            if (this.mc.player.horizontalCollision && !climbing && !onStairs) {
               this.stuckTicks += 2;
            }

            if (this.stuckTicks > 20) {
               this.stuck = true;
            }
         } else {
            this.stuckTicks = 0;
            this.stuck = false;
         }

         this.lastPos = playerPos;
         if (this.currentIndex == this.lastIndex) {
            this.nodeTicks++;
            if (this.nodeTicks > 40 && movedTotal < 0.03) {
               this.stuck = true;
            }
         } else {
            this.nodeTicks = 0;
            this.lastIndex = this.currentIndex;
         }

         if (this.currentIndex < this.currentPath.size()) {
            PathNode node = this.currentPath.get(this.currentIndex);
            double yDelta = node.getPos().getY() + 0.1 - playerPos.y;
            if (yDelta > 1.25 && (this.mc.player.isOnGround() || inWater) && this.stuckTicks > 25) {
               this.stuck = true;
            }
         }

         boolean submerged = this.mc.player.isSubmergedInWater();
         int air = this.mc.player.getAir();
         int maxAhead = Math.min(this.currentIndex + 20, this.currentPath.size() - 1);

         for (int i = maxAhead; i > this.currentIndex; i--) {
            PathNode ahead = this.currentPath.get(i);
            BlockPos apos = ahead.getPos();
            double adx = apos.getX() + 0.5 - playerPos.x;
            double adz = apos.getZ() + 0.5 - playerPos.z;
            double ahDist = Math.hypot(adx, adz);
            double ayDist = Math.abs(apos.getY() - playerPos.y);
            if (ayDist < 1.5 && ahDist < 4.0) {
               Vec3d eye = this.mc.player.getEyePos();
               Vec3d targetEye = new Vec3d(apos.getX() + 0.5, apos.getY() + 1.4, apos.getZ() + 0.5);
               Vec3d targetFoot = new Vec3d(apos.getX() + 0.5, apos.getY(), apos.getZ() + 0.5);
               if (this.isLineClear(eye, targetEye) && this.isLookPathSafe(playerPos, targetFoot)) {
                  this.currentIndex = i;
                  break;
               }
            }
         }

         while (this.currentIndex < this.currentPath.size()) {
            PathNode curr = this.currentPath.get(this.currentIndex);
            BlockPos cpos = curr.getPos();
            boolean currIsWater = PathFinder.isWater(this.mc.world, cpos);
            double cdx = cpos.getX() + 0.5 - playerPos.x;
            double cdz = cpos.getZ() + 0.5 - playerPos.z;
            double cdist = Math.hypot(cdx, cdz);
            double cydist = Math.abs(cpos.getY() - playerPos.y);
            boolean isLast = this.currentIndex == this.currentPath.size() - 1;
            boolean reached = false;
            if (inWater && !currIsWater) {
               if (!this.mc.player.isTouchingWater() || this.mc.player.isOnGround() && playerPos.y >= cpos.getY() - 0.4) {
                  reached = true;
               }
            } else if (curr.getType() == MovementType.PARKOUR) {
               if (cdist < (isLast ? 0.45 : 1.4) && cydist < 1.5 && this.mc.player.isOnGround()) {
                  reached = true;
               }
            } else if (curr.getType() == MovementType.JUMP_UP) {
               boolean onStep = PathFinder.isStepBlock(this.mc.world, cpos.down()) || PathFinder.isStepBlock(this.mc.world, cpos);
               double minYDiff = onStep ? 0.65 : 0.2;
               if (playerPos.y >= cpos.getY() - minYDiff && cdist < (isLast ? 0.35 : 1.8)) {
                  reached = true;
               }
            } else if (curr.getType() == MovementType.FALL_DOWN) {
               if (cydist < 1.5 && cdist < (isLast ? 0.35 : 1.8) && this.mc.player.isOnGround()) {
                  reached = true;
               }
            } else if (isLast) {
               if (cdist < 0.35 && cydist < 1.2) {
                  reached = true;
               }
            } else if (cdist < 1.1 && cydist < 1.5) {
               reached = true;
            } else if (this.currentIndex + 1 < this.currentPath.size()) {
               PathNode next = this.currentPath.get(this.currentIndex + 1);
               double ndx = next.getPos().getX() + 0.5 - playerPos.x;
               double ndz = next.getPos().getZ() + 0.5 - playerPos.z;
               double nextDist = Math.hypot(ndx, ndz);
               double nextYDist = Math.abs(next.getPos().getY() - playerPos.y);
               double segDx = next.getPos().getX() + 0.5 - (cpos.getX() + 0.5);
               double segDz = next.getPos().getZ() + 0.5 - (cpos.getZ() + 0.5);
               double segLenSq = segDx * segDx + segDz * segDz;
               double px = playerPos.x - (cpos.getX() + 0.5);
               double pz = playerPos.z - (cpos.getZ() + 0.5);
               double dot = px * segDx + pz * segDz;
               if (cydist < 1.6 && nextYDist < 1.6 && (nextDist < cdist || segLenSq > 0.01 && dot / segLenSq > 0.4 || nextDist < 1.3)) {
                  reached = true;
               }
            }

            if (reached && !isLast && cdist > 0.35 && !climbing && !inWater
                  && (curr.getType() == MovementType.WALK || curr.getType() == MovementType.WALK_DIAGONAL)) {
               BlockPos nextPos = this.currentPath.get(this.currentIndex + 1).getPos();
               if (Math.abs(nextPos.getY() - playerPos.y) < 0.6
                     && !this.isLookPathSafe(playerPos, Vec3d.ofBottomCenter(nextPos))) reached = false;
            }
            if (!reached) {
               break;
            }

            this.currentIndex++;
         }

         if (this.currentIndex >= this.currentPath.size()) {
            this.active = false;
            this.shouldForward = false;
            this.shouldJump = false;
            this.shouldSprint = false;
            if (rotationController != null) {
               rotationController.reset();
            }
         } else {
            double minDistanceToUpcoming = Double.MAX_VALUE;
            int checkLimit = Math.min(this.currentIndex + 16, this.currentPath.size());

            for (int i = this.currentIndex; i < checkLimit; i++) {
               PathNode pn = this.currentPath.get(i);
               double d = Math.hypot(pn.getPos().getX() + 0.5 - playerPos.x, pn.getPos().getZ() + 0.5 - playerPos.z);
               double yd = Math.abs(pn.getPos().getY() - playerPos.y);
               if (yd < 2.5 && d < minDistanceToUpcoming) {
                  minDistanceToUpcoming = d;
               }
            }

            if (minDistanceToUpcoming > 3.5 && !climbing && !inWater) {
               this.offTrackTicks++;
               if (this.offTrackTicks > 15) {
                  this.stuck = true;
               }
            } else {
               this.offTrackTicks = 0;
            }

            PathNode currentNode = this.currentPath.get(this.currentIndex);
            BlockPos pos = currentNode.getPos();
            Vec3d nodeCenter = new Vec3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            double dx = nodeCenter.x - playerPos.x;
            double dz = nodeCenter.z - playerPos.z;
            double hDist = Math.hypot(dx, dz);
            if (inWater && submerged && air <= 110) {
               this.surfacingForAir = true;
            } else if (!inWater || air >= 270) {
               this.surfacingForAir = false;
            }

            float yawDiff = 0.0F;
            if (rotationController != null) {
               Vec3d lookTarget = this.getLookaheadTarget(playerPos);
               rotationController.lookAt(lookTarget);
               if (this.surfacingForAir && submerged) {
                  float curPitch = rotationController.getTargetPitch();
                  if (curPitch > -18.0F) {
                     rotationController.setTarget(rotationController.getTargetYaw(), -18.0F);
                  }
               }

               rotationController.update();
               float targetYaw = rotationController.getTargetYaw();
               float curYaw = rotationController.getCurrentYaw();
               yawDiff = Math.abs(MathHelper.wrapDegrees(targetYaw - curYaw));
               boolean sprintSetting = this.sprintEnabled();
               boolean hasFood = this.mc.player.getHungerManager().getFoodLevel() > 6;
               if (this.shouldForward) {
                  if (yawDiff > 105.0F) {
                     this.shouldForward = false;
                     this.alignTicks = 0;
                  }
               } else if (yawDiff < 60.0F) {
                  this.shouldForward = true;
               }

               if (this.shouldForward) {
                  this.alignTicks++;
                  if (this.shouldSprint) {
                     if (yawDiff > 65.0F || climbing || !sprintSetting || !hasFood) {
                        this.shouldSprint = false;
                     }
                  } else if (yawDiff < 55.0F && !climbing && sprintSetting && hasFood) {
                     this.shouldSprint = true;
                  }
               } else {
                  this.shouldSprint = false;
               }
            } else {
               this.shouldForward = true;
               boolean sprintSetting = this.sprintEnabled();
               boolean hasFood = this.mc.player.getHungerManager().getFoodLevel() > 6;
               this.shouldSprint = sprintSetting && hasFood && !climbing;
            }

            if (climbing) {
               this.shouldSprint = false;
            }

            this.strafe = 0.0F;
            boolean isParkour = currentNode.getType() == MovementType.PARKOUR;
            if (isParkour) {
               this.shouldForward = true;
               this.shouldSprint = true;
            }

            boolean jumpSetting = Baritone.INSTANCE == null || Baritone.INSTANCE.autoJump.isValue();
            this.shouldJump = false;
            double yStep = nodeCenter.y + 0.1 - playerPos.y;
            double nextYStep = this.currentIndex + 1 < this.currentPath.size()
               ? this.currentPath.get(this.currentIndex + 1).getPos().getY() + 0.1 - playerPos.y
               : 0.0;
            double nextDist = this.currentIndex + 1 < this.currentPath.size()
               ? Math.hypot(
                  this.currentPath.get(this.currentIndex + 1).getPos().getX() + 0.5 - playerPos.x,
                  this.currentPath.get(this.currentIndex + 1).getPos().getZ() + 0.5 - playerPos.z
               )
               : 999.0;
            float forwardYaw = rotationController != null && rotationController.isActive() ? rotationController.getCurrentYaw() : this.mc.player.getYaw();
            double rad = Math.toRadians(forwardYaw);
            double fwdX = -Math.sin(rad);
            double fwdZ = Math.cos(rad);
            boolean safeNav = NavigationManager.getInstance().getCurrentTask() instanceof GotoTask goto_ && goto_.isSafe();
            if (safeNav) {
               this.shouldSprint = false;
            }

            if (!onStairs && !climbing && jumpSetting && this.mc.player.isOnGround()) {
               if (isParkour) {
                  BlockPos edgeCheck = BlockPos.ofFloored(playerPos.x + fwdX * 0.65, playerPos.y - 0.2, playerPos.z + fwdZ * 0.65);
                  boolean hasGroundAhead = PathFinder.isStandable(this.mc.world, edgeCheck)
                     || PathFinder.isStepBlock(this.mc.world, edgeCheck)
                     || PathFinder.isStepBlock(this.mc.world, edgeCheck.down(1));
                  if (hDist <= 2.2 && (!hasGroundAhead || hDist <= 1.45)) {
                     this.shouldJump = true;
                     this.shouldForward = true;
                     this.shouldSprint = true;
                  }
               } else if ((!(yStep > 0.35) || !(yStep <= 1.35) || !(hDist < 1.75)) && (!(nextYStep > 0.35) || !(nextYStep <= 1.35) || !(nextDist < 1.65))) {
                  if (currentNode.getType() == MovementType.JUMP_UP && hDist < 1.75 && yStep > 0.1 && yStep <= 1.35) {
                     this.shouldJump = true;
                     this.shouldForward = true;
                  } else if (this.currentIndex + 1 < this.currentPath.size()
                     && this.currentPath.get(this.currentIndex + 1).getType() == MovementType.JUMP_UP
                     && nextDist < 1.65
                     && nextYStep > 0.1
                     && nextYStep <= 1.35) {
                     this.shouldJump = true;
                     this.shouldForward = true;
                  } else {
                     BlockPos feetAhead = BlockPos.ofFloored(playerPos.x + fwdX * 0.7, playerPos.y, playerPos.z + fwdZ * 0.7);
                     if (!PathFinder.isPassable(this.mc.world, feetAhead)
                        && PathFinder.canJumpOnto(this.mc.world, feetAhead)
                        && PathFinder.isPassable(this.mc.world, feetAhead.up(1))
                        && PathFinder.isPassable(this.mc.world, feetAhead.up(2))
                        && PathFinder.isPassable(this.mc.world, this.mc.player.getBlockPos().up(2))) {
                        this.shouldJump = true;
                        this.shouldForward = true;
                     } else if (this.mc.player.horizontalCollision && this.shouldForward
                           && PathFinder.canJumpOnto(this.mc.world, feetAhead)) {
                        BlockPos headPos = this.mc.player.getBlockPos().up(2);
                        if (PathFinder.isPassable(this.mc.world, headPos)) {
                           this.shouldJump = true;
                           this.shouldForward = true;
                        }
                     } else {
                        boolean hasSpeed = this.mc.player.hasStatusEffect(StatusEffects.SPEED);
                        if (!safeNav && !hasSpeed && !this.mc.player.horizontalCollision
                              && this.shouldSprint && this.shouldForward && yawDiff < 55.0F && !this.isSharpTurn(this.currentIndex, 2)) {
                           BlockPos headPos = this.mc.player.getBlockPos().up(2);
                           BlockPos headAhead = BlockPos.ofFloored(playerPos.x + fwdX * 1.2, playerPos.y + 2.0, playerPos.z + fwdZ * 1.2);
                           if (PathFinder.isPassable(this.mc.world, headPos) && PathFinder.isPassable(this.mc.world, headAhead)) {
                              BlockPos landCheck = BlockPos.ofFloored(playerPos.x + fwdX * 1.8, playerPos.y, playerPos.z + fwdZ * 1.8);
                              boolean groundSafe = PathFinder.isStandable(this.mc.world, landCheck.down(1))
                                 || PathFinder.isStandable(this.mc.world, landCheck.down(2))
                                 || PathFinder.isStandable(this.mc.world, landCheck.down(3))
                                 || PathFinder.isWater(this.mc.world, landCheck.down(1));
                              boolean bodyClear = PathFinder.isPassable(this.mc.world, landCheck.up(1));
                              if (groundSafe && bodyClear) {
                                 this.shouldJump = true;
                                 this.shouldForward = true;
                              }
                           }
                        }
                     }
                  }
               } else {
                  this.shouldJump = true;
                  this.shouldForward = true;
               }
            }

            boolean nextIsJump = this.currentIndex + 1 < this.currentPath.size()
               && (
                  this.currentPath.get(this.currentIndex + 1).getType() == MovementType.JUMP_UP
                     || this.currentPath.get(this.currentIndex + 1).getType() == MovementType.PARKOUR
               );
            if (!inWater
               && !this.mc.player.isOnGround()
               && (currentNode.getType() == MovementType.JUMP_UP || currentNode.getType() == MovementType.PARKOUR || nextIsJump || yStep > 0.15)) {
               this.shouldForward = true;
               if (currentNode.getType() == MovementType.PARKOUR || nextIsJump && this.currentPath.get(this.currentIndex + 1).getType() == MovementType.PARKOUR
                  )
                {
                  this.shouldSprint = true;
               }
            }

            boolean targetIsWater = PathFinder.isWater(this.mc.world, currentNode.getPos());
            if (inWater) {
               this.shouldForward = true;
               double yDelta = nodeCenter.y - playerPos.y;
               BlockPos pPos = this.mc.player.getBlockPos();
               int dirX = Integer.compare(pos.getX(), pPos.getX());
               int dirZ = Integer.compare(pos.getZ(), pPos.getZ());
               BlockPos stepAhead = dirX == 0 && dirZ == 0 ? pPos.offset(this.mc.player.getHorizontalFacing()) : pPos.add(dirX, 0, dirZ);
               boolean wallCanStep = PathFinder.isPassable(this.mc.world, stepAhead.up(1))
                  && PathFinder.isPassable(this.mc.world, stepAhead.up(2))
                  && PathFinder.isPassable(this.mc.world, pPos.up(2));
               if (dirX != 0 && dirZ != 0) {
                  wallCanStep = wallCanStep
                     && PathFinder.isPassable(this.mc.world, pPos.add(dirX, 1, 0))
                     && PathFinder.isPassable(this.mc.world, pPos.add(0, 1, dirZ));
               }

               if (!targetIsWater) {
                  this.shouldSprint = false;
                  if (yDelta > 0.1 && yDelta <= 1.25 && hDist < 1.35 && wallCanStep && jumpSetting) {
                     this.shouldJump = true;
                  }
               } else {
                  if (this.sprintEnabled()) {
                     this.shouldSprint = true;
                  }

                  if (this.surfacingForAir && submerged) {
                     if (jumpSetting) {
                        this.shouldJump = true;
                     }
                  } else if (yDelta > 0.4 && yDelta <= 1.25 && wallCanStep) {
                     if (jumpSetting) {
                        this.shouldJump = true;
                     }
                  } else if (this.mc.player.horizontalCollision && wallCanStep) {
                     if (jumpSetting) {
                        this.shouldJump = true;
                     }
                  } else if (this.mc.player.isOnGround() && yDelta > 0.0 && yDelta <= 1.25 && wallCanStep && jumpSetting) {
                     this.shouldJump = true;
                  }
               }
            }

            if (!inWater && !onStairs && !climbing && this.mc.player.horizontalCollision && jumpSetting && this.mc.player.isOnGround()) {
               BlockPos headPos = this.mc.player.getBlockPos().up(2);
               BlockPos obstacle = BlockPos.ofFloored(playerPos.x + fwdX * 0.7, playerPos.y, playerPos.z + fwdZ * 0.7);
               if (PathFinder.isPassable(this.mc.world, headPos) && PathFinder.canJumpOnto(this.mc.world, obstacle)) {
                  this.shouldJump = true;
                  this.shouldForward = true;
               } else {
                  this.shouldJump = false;
                  if (this.stuckTicks > 6) this.stuck = true;
               }
            }

            if (this.stuckTicks > 8 && inWater && jumpSetting) {
               double yDelta = nodeCenter.y - playerPos.y;
               BlockPos pPos = this.mc.player.getBlockPos();
               int dirX = Integer.compare(pos.getX(), pPos.getX());
               int dirZ = Integer.compare(pos.getZ(), pPos.getZ());
               BlockPos stepAhead = dirX == 0 && dirZ == 0 ? pPos.offset(this.mc.player.getHorizontalFacing()) : pPos.add(dirX, 0, dirZ);
               boolean wallCanStep = PathFinder.isPassable(this.mc.world, stepAhead.up(1))
                  && PathFinder.isPassable(this.mc.world, stepAhead.up(2))
                  && PathFinder.isPassable(this.mc.world, pPos.up(2));
               if (dirX != 0 && dirZ != 0) {
                  wallCanStep = wallCanStep
                     && PathFinder.isPassable(this.mc.world, pPos.add(dirX, 1, 0))
                     && PathFinder.isPassable(this.mc.world, pPos.add(0, 1, dirZ));
               }

               if (yDelta <= 1.25 && wallCanStep) {
                  this.shouldJump = true;
                  if (!targetIsWater) {
                     this.shouldSprint = false;
                     this.shouldForward = true;
                  }
               }
            }

            if (onStairs || climbing) {
               this.shouldJump = false;
            }
         }
      } else {
         this.shouldForward = false;
         this.shouldJump = false;
         this.shouldSprint = false;
         if (rotationController != null) {
            rotationController.reset();
         }
      }
   }

   private boolean isLineClear(Vec3d from, Vec3d to) {
      if (this.mc.world == null) {
         return false;
      }

      BlockHitResult hit = this.mc.world.raycast(new RaycastContext(from, to, ShapeType.COLLIDER, FluidHandling.NONE, this.mc.player));
      return hit == null || hit.getType() == Type.MISS;
   }

   private boolean isLookPathSafe(Vec3d from, Vec3d to) {
      if (this.mc.world == null) {
         return false;
      }
      if (!this.isBodyPathClear(from, to)) return false;

      double dx = to.x - from.x;
      double dz = to.z - from.z;
      double dist = Math.hypot(dx, dz);
      if (dist < 0.5) {
         return true;
      }

      int steps = (int)Math.ceil(dist / 0.4);

      for (int s = 1; s <= steps; s++) {
         double t = (double)s / steps;
         double x = from.x + dx * t;
         double z = from.z + dz * t;
         double y = from.y + (to.y - from.y) * t;
         BlockPos bpos = BlockPos.ofFloored(x, y, z);
         if (!PathFinder.isPassable(this.mc.world, bpos)) {
            if (!PathFinder.isStepBlock(this.mc.world, bpos)
               || !PathFinder.isPassable(this.mc.world, bpos.up(1))
               || !PathFinder.isPassable(this.mc.world, bpos.up(2))) {
               return false;
            }
         } else if (!PathFinder.isPassable(this.mc.world, bpos.up())) {
            return false;
         }

         if (!PathFinder.isStandable(this.mc.world, bpos.down(1))
            && !PathFinder.isStandable(this.mc.world, bpos.down(2))
            && !PathFinder.isStandable(this.mc.world, bpos.down(3))
            && !PathFinder.isClimbable(this.mc.world, bpos)
            && !PathFinder.isClimbable(this.mc.world, bpos.down(1))
            && !PathFinder.isWater(this.mc.world, bpos)
            && !PathFinder.isWater(this.mc.world, bpos.down(1))) {
            return false;
         }
      }

      return true;
   }

   private boolean isBodyPathClear(Vec3d from, Vec3d to) {
      if (this.mc.world == null || this.mc.player == null) return false;
      double halfWidth = this.mc.player.getWidth() / 2.0 + 0.01;
      double height = this.mc.player.getHeight();
      return NavPathSafety.canTraverse(from.x, from.y, from.z, to.x, to.y, to.z, (x, y, z) -> {
         Box body = new Box(x - halfWidth, y + 0.02, z - halfWidth, x + halfWidth, y + height - 0.01, z + halfWidth);
         if (this.mc.world.isSpaceEmpty(this.mc.player, body)) return true;
         BlockPos feet = BlockPos.ofFloored(x, y, z);
         return PathFinder.isStepBlock(this.mc.world, feet)
               && this.mc.world.isSpaceEmpty(this.mc.player, body.offset(0.0, 0.6, 0.0));
      });
   }

   private Vec3d getLookaheadTarget(Vec3d playerPos) {
      if (this.currentPath != null && !this.currentPath.isEmpty() && this.currentIndex < this.currentPath.size()) {
         PathNode currentNode = this.currentPath.get(this.currentIndex);
         BlockPos currentPos = currentNode.getPos();
         boolean inWater = this.mc.player != null && this.mc.player.isTouchingWater();
         double lookYOffset = inWater ? 0.5 : 1.4;
         if (!this.isPlayerClimbing() && !PathFinder.isClimbable(this.mc.world, currentPos)) {
            if (this.currentIndex >= this.currentPath.size() - 1) {
               return new Vec3d(currentPos.getX() + 0.5, currentPos.getY() + lookYOffset, currentPos.getZ() + 0.5);
            }

            PathNode nextNode = this.currentPath.get(this.currentIndex + 1);
            double segDx = nextNode.getPos().getX() + 0.5 - (currentPos.getX() + 0.5);
            double segDz = nextNode.getPos().getZ() + 0.5 - (currentPos.getZ() + 0.5);
            double segLenSq = segDx * segDx + segDz * segDz;
            double progress = 0.0;
            if (segLenSq > 0.01) {
               double px = playerPos.x - (currentPos.getX() + 0.5);
               double pz = playerPos.z - (currentPos.getZ() + 0.5);
               progress = MathHelper.clamp((px * segDx + pz * segDz) / segLenSq, 0.0, 1.0);
            }

            double playerT = this.currentIndex + progress;
            Vec3d eye = this.mc.player != null ? this.mc.player.getEyePos() : playerPos.add(0.0, 1.6, 0.0);
            Vec3d waist = playerPos.add(0.0, 0.8, 0.0);
            boolean sharpTurn = this.isSharpTurn(this.currentIndex, 2);
            double baseOffset = sharpTurn ? 1.2 : 2.2;

            for (double offset = baseOffset; offset >= 0.4; offset -= 0.3) {
               double lookT = Math.min(playerT + offset, this.currentPath.size() - 1);
               Vec3d pt = PathCurve.getSplinePoint(this.currentPath, lookT);
               Vec3d ptEye = pt.add(0.0, lookYOffset, 0.0);
               Vec3d ptWaist = pt.add(0.0, inWater ? 0.3 : 0.8, 0.0);
               if (this.isLineClear(eye, ptEye) && this.isLineClear(waist, ptWaist)
                     && this.isLookPathSafe(playerPos, pt)) {
                  return ptEye;
               }
            }

            return new Vec3d(currentPos.getX() + 0.5, currentPos.getY() + lookYOffset, currentPos.getZ() + 0.5);
         } else {
            return new Vec3d(currentPos.getX() + 0.5, currentPos.getY() + 1.2, currentPos.getZ() + 0.5);
         }
      } else {
         return playerPos.add(0.0, 1.5, 0.0);
      }
   }

   public BlockPos getStuckObstaclePos() {
      if (this.mc.player != null && this.mc.world != null) {
         BlockPos pPos = this.mc.player.getBlockPos();
         if (this.mc.player.horizontalCollision) {
            BlockPos facing = pPos.offset(this.mc.player.getHorizontalFacing());
            if (!PathFinder.isPassable(this.mc.world, facing)) {
               return facing;
            }

            BlockPos facingUp = facing.up();
            if (!PathFinder.isPassable(this.mc.world, facingUp)) {
               return facingUp;
            }
         }

         if (this.currentPath != null && this.currentIndex < this.currentPath.size()) {
            BlockPos targetPos = this.currentPath.get(this.currentIndex).getPos();
            int dx = Integer.compare(targetPos.getX(), pPos.getX());
            int dz = Integer.compare(targetPos.getZ(), pPos.getZ());
            if (dx != 0 || dz != 0) {
               BlockPos direct = pPos.add(dx, 0, dz);
               if (!PathFinder.isPassable(this.mc.world, direct)) {
                  return direct;
               }

               BlockPos directUp = direct.up();
               if (!PathFinder.isPassable(this.mc.world, directUp)) {
                  return directUp;
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public boolean isCollidedStuck() {
      return this.mc.player != null && this.mc.player.horizontalCollision && this.shouldForward && this.stuckTicks > 25;
   }

   public boolean isOffTrack() {
      return this.offTrackTicks > 12;
   }

   public void onMoveInput(NavMoveInput event) {
      if (this.active && this.mc.player != null && this.mc.world != null) {
         if (this.isPlayerClimbing()) {
            event.setSprint(false);
            event.setJump(false);
            event.setSneak(false);
            event.setForward(1.0F);
            event.setStrafe(0.0F);
         } else {
            if (this.shouldForward) {
               event.setForward(1.0F);
            } else {
               event.setForward(0.0F);
            }

            event.setStrafe(this.strafe);
            event.setSneak(false);
            boolean onStairs = this.isPlayerOnOrNearStairs();
            event.setJump(this.shouldJump && !onStairs);

            if (this.shouldForward && this.shouldSprint) {
               event.setSprint(true);
               if (!event.isSneak() && !this.mc.player.isUsingItem()
                     && this.mc.player.getHungerManager().getFoodLevel() > 6
                     && !this.mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                     && (!this.mc.player.horizontalCollision || this.mc.player.collidedSoftly)) {
                  this.mc.player.setSprinting(true);
               }
            } else {
               event.setSprint(false);
            }
         }
      }
   }

   private boolean sprintEnabled() {
      return NavigationManager.getInstance().getCurrentTask() instanceof GotoTask task && task.isSprintForced()
            || Baritone.INSTANCE == null || Baritone.INSTANCE.sprint.isValue();
   }
   public boolean isPlayerClimbing() {
      if (this.mc.player == null || this.mc.world == null) {
         return false;
      }

      if (this.mc.player.isClimbing()) {
         return true;
      }

      BlockPos bp = this.mc.player.getBlockPos();
      BlockPos fl = BlockPos.ofFloored(this.mc.player.getX(), this.mc.player.getY(), this.mc.player.getZ());
      return PathFinder.isClimbable(this.mc.world, bp)
         || PathFinder.isClimbable(this.mc.world, bp.up())
         || PathFinder.isClimbable(this.mc.world, fl)
         || PathFinder.isClimbable(this.mc.world, fl.up());
   }

   public boolean isPlayerOnOrNearStairs() {
      if (this.mc.player != null && this.mc.world != null) {
         BlockPos pos = this.mc.player.getBlockPos();
         return PathFinder.isStepBlock(this.mc.world, pos) || PathFinder.isStepBlock(this.mc.world, pos.down());
      } else {
         return false;
      }
   }

   public boolean isActive() {
      return this.active;
   }

   public boolean isStuck() {
      return this.stuck;
   }

   public void clearStuck() {
      this.stuck = false;
      this.stuckTicks = 0;
      this.nodeTicks = 0;
      this.offTrackTicks = 0;
   }

   public int getCurrentIndex() {
      return this.currentIndex;
   }

   public PathNode getCurrentNode() {
      return this.currentPath != null && this.currentIndex >= 0 && this.currentIndex < this.currentPath.size() ? this.currentPath.get(this.currentIndex) : null;
   }

   public List<PathNode> getCurrentPath() {
      return this.currentPath;
   }

   public boolean isTurnNode(int index) {
      if (this.currentPath != null && index > 0 && index < this.currentPath.size() - 1) {
         PathNode prev = this.currentPath.get(index - 1);
         PathNode curr = this.currentPath.get(index);
         PathNode next = this.currentPath.get(index + 1);
         int dx1 = curr.getPos().getX() - prev.getPos().getX();
         int dz1 = curr.getPos().getZ() - prev.getPos().getZ();
         int dx2 = next.getPos().getX() - curr.getPos().getX();
         int dz2 = next.getPos().getZ() - curr.getPos().getZ();
         return dx1 != dx2 || dz1 != dz2;
      } else {
         return false;
      }
   }

   public boolean isUpcomingTurn(int fromIndex, int count) {
      if (this.currentPath == null) {
         return false;
      }

      int max = Math.min(fromIndex + count, this.currentPath.size() - 1);

      for (int i = fromIndex; i <= max; i++) {
         if (this.isTurnNode(i)) {
            return true;
         }
      }

      return false;
   }

   public boolean isSharpTurn(int fromIndex, int count) {
      if (this.currentPath == null) {
         return false;
      }

      int max = Math.min(fromIndex + count, this.currentPath.size() - 2);

      for (int i = fromIndex; i <= max; i++) {
         PathNode p0 = this.currentPath.get(Math.max(0, i - 1));
         PathNode p1 = this.currentPath.get(i);
         PathNode p2 = this.currentPath.get(i + 1);
         int dx1 = p1.getPos().getX() - p0.getPos().getX();
         int dz1 = p1.getPos().getZ() - p0.getPos().getZ();
         int dx2 = p2.getPos().getX() - p1.getPos().getX();
         int dz2 = p2.getPos().getZ() - p1.getPos().getZ();
         if (dx1 * dx2 + dz1 * dz2 <= 0 && (dx1 != 0 || dz1 != 0) && (dx2 != 0 || dz2 != 0)) {
            return true;
         }
      }

      return false;
   }
}
