package ru.recoin.common.navigation.tasks;

import ru.recoin.common.navigation.NavMoveInput;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.NavMovementController;
import ru.recoin.common.navigation.control.NavRotationController;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.control.NavInventory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public class CreeperHuntTask implements NavTask {
   private static final double IGNITE = 3.0;
   private static final double HIT_RANGE = 3.25;
   private static final double SAFE = 7.5;
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final BlockPos minPos;
   private final BlockPos maxPos;
   private final int floorY;
   private final List<BlockPos> patrol = new ArrayList<>();
   private int patrolIndex;
   private int kills;
   private int attackCooldown;
   private int repath;
   private int backoffTicks;
   private float moveForward;
   private float moveStrafe;
   private boolean sprint;
   private boolean manual;
   private boolean fleeing;
   private String status = "патруль";
   private List<PathNode> path = Collections.emptyList();
   private NavGoal goal;

   public CreeperHuntTask(BlockPos pos1, BlockPos pos2) {
      this.floorY = Math.min(pos1.getY(), pos2.getY());
      this.minPos = new BlockPos(Math.min(pos1.getX(), pos2.getX()), this.floorY, Math.min(pos1.getZ(), pos2.getZ()));
      this.maxPos = new BlockPos(Math.max(pos1.getX(), pos2.getX()), this.floorY + 1, Math.max(pos1.getZ(), pos2.getZ()));
   }

   @Override
   public void onStart() {
      this.patrol.clear();
      int x0 = Math.min(this.minPos.getX() + 1, this.maxPos.getX());
      int x1 = Math.max(this.maxPos.getX() - 1, this.minPos.getX());
      int z0 = Math.min(this.minPos.getZ() + 1, this.maxPos.getZ());
      int z1 = Math.max(this.maxPos.getZ() - 1, this.minPos.getZ());
      List<BlockPos> forward = new ArrayList<>();
      boolean down = true;
      int x = x0;

      while (true) {
         int lane = Math.min(x, x1);
         forward.add(new BlockPos(lane, this.floorY, down ? z0 : z1));
         forward.add(new BlockPos(lane, this.floorY, down ? z1 : z0));
         down = !down;
         if (lane >= x1) {
            List<BlockPos> route = new ArrayList<>(forward);

            for (int i = forward.size() - 2; i > 0; i--) {
               route.add(forward.get(i));
            }

            for (BlockPos p : route) {
               BlockPos spot = this.freeSpot(p);
               if (spot != null) {
                  this.patrol.add(spot);
               }
            }

            NavigationManager.getInstance().printMessage("§7CreeperHunt: §fохота на криперов запущена");
            return;
         }

         x += 4;
      }
   }

   @Override
   public void onTick() {
      this.manual = false;
      this.sprint = false;
      this.fleeing = false;
      this.moveForward = 0.0F;
      this.moveStrafe = 0.0F;
      if (this.mc.player != null && this.mc.world != null && this.mc.interactionManager != null) {
         if (this.attackCooldown > 0) {
            this.attackCooldown--;
         }

         if (NavigationManager.isEatingBusy()) {
            NavigationManager.getInstance().getMovementController().reset();
         } else {
            CreeperEntity danger = null;
            double dangerDist = Double.MAX_VALUE;
            CreeperEntity target = null;
            double targetDist = Double.MAX_VALUE;
            HostileEntity other = null;
            double otherDist = Double.MAX_VALUE;

            for (Entity entity : this.mc.world.getEntities()) {
               if (entity instanceof HostileEntity monster && monster.isAlive()) {
                  double d = Math.sqrt(this.mc.player.squaredDistanceTo(monster));
                  if (monster instanceof CreeperEntity creeper) {
                     if (this.isSwelling(creeper) && d < 7.5 && d < dangerDist) {
                        danger = creeper;
                        dangerDist = d;
                     }

                     if (this.inFarm(creeper) && d < targetDist) {
                        target = creeper;
                        targetDist = d;
                     }
                  } else if (d < 3.5 && this.mc.player.canSee(monster) && d < otherDist) {
                     other = monster;
                     otherDist = d;
                  }
               }
            }

            if (danger != null) {
               this.flee(danger);
            } else {
               if (this.backoffTicks > 0 && target != null) {
                  this.backoffTicks--;
                  if (targetDist < 4.5) {
                     this.status = "отхожу после удара";
                     this.retreat(target);
                     return;
                  }

                  this.backoffTicks = 0;
               }

               if (other == null || target != null && !(targetDist > 5.0)) {
                  if (target != null && targetDist < 10.0) {
                     this.engage(target, targetDist);
                  } else {
                     ItemEntity loot = this.nearestLoot();
                     if (loot != null) {
                        this.status = "собираю порох";
                        this.walkTo(loot.getBlockPos(), 0.5);
                     } else if (target != null) {
                        this.engage(target, targetDist);
                     } else {
                        this.patrol();
                     }
                  }
               } else {
                  this.status = "бью " + other.getName().getString();
                  this.stand();
                  this.strike(other);
               }
            }
         }
      }
   }

   private void engage(CreeperEntity creeper, double distance) {
      this.status = "крипер " + String.format("%.1f", distance);
      Vec3d aimPoint = creeper.getEntityPos().add(0.0, creeper.getHeight() * 0.6, 0.0);
      if (!(distance > 6.0) && this.mc.player.canSee(creeper)) {
         this.stand();
         this.face(aimPoint, 45.0F);
         boolean ready = this.mc.player.getAttackCooldownProgress(0.5F) >= 0.95F && this.attackCooldown <= 0;
         boolean inReach = this.mc.player.getEyePos().squaredDistanceTo(this.closest(creeper)) <= 10.2625;
         if (inReach && ready && this.aimed(10.0F)) {
            this.strike(creeper);
            this.backoffTicks = 12;
         } else if (!ready) {
            if (distance < 3.8) {
               this.retreat(creeper);
            }
         } else {
            if (!inReach) {
               this.manual = true;
               this.sprint = distance > 3.6;
               this.steer(creeper.getEntityPos().subtract(this.mc.player.getEntityPos()), 1.0);
            }
         }
      } else {
         this.walkTo(creeper.getBlockPos(), 3.0);
      }
   }

   private void flee(CreeperEntity creeper) {
      this.status = "убегаю от крипера";
      this.stand();
      Vec3d away = this.mc.player.getEntityPos().subtract(creeper.getEntityPos()).multiply(1.0, 0.0, 1.0);
      if (away.lengthSquared() < 1.0E-4) {
         away = new Vec3d(1.0, 0.0, 0.0);
      }

      away = this.avoidWalls(away.normalize());
      this.face(this.mc.player.getEyePos().add(away.multiply(5.0)), 60.0F);
      this.manual = true;
      this.sprint = true;
      this.fleeing = true;
      this.steer(away, 1.0);
   }

   private void retreat(CreeperEntity creeper) {
      this.manual = true;
      Vec3d away = this.mc.player.getEntityPos().subtract(creeper.getEntityPos()).multiply(1.0, 0.0, 1.0);
      if (away.lengthSquared() < 1.0E-4) {
         away = new Vec3d(1.0, 0.0, 0.0);
      }

      this.steer(this.avoidWalls(away.normalize()), 1.0);
   }

   private Vec3d avoidWalls(Vec3d dir) {
      Vec3d best = dir;
      double bestScore = -Double.MAX_VALUE;

      for (int i = -4; i <= 4; i++) {
         double angle = Math.toRadians(i * 30.0);
         double cos = Math.cos(angle);
         double sin = Math.sin(angle);
         Vec3d cand = new Vec3d(dir.x * cos - dir.z * sin, 0.0, dir.x * sin + dir.z * cos);
         int free = 0;

         for (int step = 1; step <= 3; step++) {
            BlockPos p = BlockPos.ofFloored(this.mc.player.getX() + cand.x * step, this.mc.player.getY() + 0.1, this.mc.player.getZ() + cand.z * step);
            if (!PathFinder.isPassable(this.mc.world, p) || !PathFinder.isPassable(this.mc.world, p.up())) {
               break;
            }

            free++;
         }

         double score = free * 2.0 + cand.dotProduct(dir);
         if (score > bestScore) {
            bestScore = score;
            best = cand;
         }
      }

      return best;
   }

   private ItemEntity nearestLoot() {
      if (this.mc.player.getInventory().getEmptySlot() == -1 && !this.hasRoomForGunpowder()) {
         return null;
      }

      ItemEntity best = null;
      double bestDist = Double.MAX_VALUE;

      for (Entity entity : this.mc.world.getEntities()) {
         if (entity instanceof ItemEntity item && item.isAlive() && item.getStack().isOf(Items.GUNPOWDER) && this.inFarm(item)) {
            double d = this.mc.player.squaredDistanceTo(item);
            if (d < bestDist) {
               bestDist = d;
               best = item;
            }
         }
      }

      return best;
   }

   private boolean hasRoomForGunpowder() {
      PlayerInventory inv = this.mc.player.getInventory();

      for (int i = 0; i < 36; i++) {
         ItemStack stack = inv.getStack(i);
         if (stack.isOf(Items.GUNPOWDER) && stack.getCount() < stack.getMaxCount()) {
            return true;
         }
      }

      return false;
   }

   private void patrol() {
      if (this.patrol.isEmpty()) {
         this.status = "жду криперов";
         this.stand();
      } else {
         BlockPos point = this.patrol.get(this.patrolIndex % this.patrol.size());
         this.status = "патруль " + (this.patrolIndex % this.patrol.size() + 1) + "/" + this.patrol.size() + " · убито " + this.kills;
         if (this.mc.player.getEntityPos().squaredDistanceTo(Vec3d.ofBottomCenter(point)) < 2.0) {
            this.patrolIndex++;
            this.path = Collections.emptyList();
         } else {
            this.walkTo(point, 1.0);
         }
      }
   }

   private void strike(Entity target) {
      this.selectWeapon();
      this.face(target.getEntityPos().add(0.0, target.getHeight() * 0.6, 0.0), 45.0F);
      if (this.aimed(12.0F) && this.attackCooldown <= 0 && !(this.mc.player.getAttackCooldownProgress(0.5F) < 0.92F)) {
         boolean wasAlive = target.isAlive();
         this.mc.interactionManager.attackEntity(this.mc.player, target);
         this.mc.player.swingHand(Hand.MAIN_HAND);
         this.attackCooldown = 2;
         if (wasAlive && target instanceof CreeperEntity creeper && creeper.getHealth() <= 0.0F) {
            this.kills++;
         }
      }
   }

   private void steer(Vec3d dir, double speed) {
      double yaw = Math.toRadians(this.mc.player.getYaw());
      double fwd = dir.x * -Math.sin(yaw) + dir.z * Math.cos(yaw);
      double side = dir.x * Math.cos(yaw) + dir.z * Math.sin(yaw);
      double max = Math.max(Math.abs(fwd), Math.abs(side));
      if (!(max < 0.001)) {
         this.moveForward = (float)(fwd / max * speed);
         this.moveStrafe = (float)(side / max * speed);
         if (this.moveForward < 0.5F) {
            this.sprint = false;
         }
      }
   }

   private void walkTo(BlockPos target, double radius) {
      NavMovementController movement = NavigationManager.getInstance().getMovementController();
      if (this.repath > 0) {
         this.repath--;
      }

      if (this.path.isEmpty() || !movement.isActive() || movement.isStuck() || this.repath <= 0) {
         this.repath = 10;
         this.goal = new GoalNear(target, radius);
         List<PathNode> newPath = PathFinder.findPath(this.mc.world, this.mc.player.getBlockPos(), this.goal);
         if (newPath != null && !newPath.isEmpty()) {
            this.path = newPath;
            movement.setPath(newPath);
         } else {
            this.path = Collections.emptyList();
            movement.reset();
            if (!this.patrol.isEmpty()) {
               this.patrolIndex++;
            }
         }
      }
   }

   private void stand() {
      NavigationManager.getInstance().getMovementController().reset();
      this.path = Collections.emptyList();
   }

   private void face(Vec3d point, float speed) {
      NavRotationController rotation = NavigationManager.getInstance().getRotationController();
      rotation.lookAt(point);
      rotation.update(speed);
   }

   private boolean aimed(float tolerance) {
      NavRotationController rotation = NavigationManager.getInstance().getRotationController();
      float yawDiff = Math.abs(MathHelper.wrapDegrees(rotation.getTargetYaw() - this.mc.player.getYaw()));
      float pitchDiff = Math.abs(rotation.getTargetPitch() - this.mc.player.getPitch());
      return yawDiff < tolerance && pitchDiff < tolerance + 5.0F;
   }

   private Vec3d closest(Entity entity) {
      Box box = entity.getBoundingBox();
      Vec3d eyes = this.mc.player.getEyePos();
      return new Vec3d(MathHelper.clamp(eyes.x, box.minX, box.maxX), MathHelper.clamp(eyes.y, box.minY, box.maxY), MathHelper.clamp(eyes.z, box.minZ, box.maxZ));
   }

   private boolean isSwelling(CreeperEntity creeper) {
      return creeper.getLerpedFuseTime(1.0F) > 0.0F || creeper.getFuseSpeed() > 0;
   }

   private boolean inFarm(Entity entity) {
      return entity.getX() >= this.minPos.getX() - 1
         && entity.getX() <= this.maxPos.getX() + 2
         && entity.getZ() >= this.minPos.getZ() - 1
         && entity.getZ() <= this.maxPos.getZ() + 2
         && entity.getY() >= this.floorY - 2
         && entity.getY() <= this.floorY + 3;
   }

   private BlockPos freeSpot(BlockPos around) {
      for (int r = 0; r <= 2; r++) {
         for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
               BlockPos p = around.add(dx, 0, dz);
               if (PathFinder.isPassable(this.mc.world, p)
                  && PathFinder.isPassable(this.mc.world, p.up())
                  && PathFinder.isStandable(this.mc.world, p.down())) {
                  return p;
               }
            }
         }
      }

      return null;
   }

   private void selectWeapon() {
      PlayerInventory inv = this.mc.player.getInventory();
      int best = -1;

      for (int i = 0; i < 9; i++) {
         String id = Registries.ITEM.getId(inv.getStack(i).getItem()).getPath();
         if (id.endsWith("_sword")) {
            best = i;
            break;
         }

         if (best == -1 && id.endsWith("_axe")) {
            best = i;
         }
      }

      if (best != -1 && inv.getSelectedSlot() != best) {
         NavInventory.selectHotbarSlot(best);
      }
   }

   @Override
   public void onMoveInput(NavMoveInput event) {
      if (this.mc.player != null) {
         if (!this.manual) {
            NavMovementController movement = NavigationManager.getInstance().getMovementController();
            event.setJump(true);
            if (movement.isActive() && !movement.isPlayerClimbing() && !this.mc.player.isTouchingWater()) {
               event.setSprint(true);
               event.setJump(true);
               if (!this.mc.player.horizontalCollision && this.mc.player.getHungerManager().getFoodLevel() > 6) {
                  this.mc.player.setSprinting(true);
               }
            }
         } else {
            event.setForward(this.moveForward);
            event.setStrafe(this.moveStrafe);
            event.setSprint(this.sprint && this.moveForward > 0.5F);
            event.setSneak(false);
            event.setJump(true);
         }
      }
   }

   @Override
   public boolean isFinished() {
      return false;
   }

   @Override
   public void onStop() {
      NavigationManager.getInstance().getMovementController().reset();
   }

   @Override
   public String getName() {
      return "CreeperHunt [" + this.minPos.getX() + " " + this.minPos.getZ() + " -> " + this.maxPos.getX() + " " + this.maxPos.getZ() + "]";
   }

   @Override
   public String getStatus() {
      return this.status;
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
