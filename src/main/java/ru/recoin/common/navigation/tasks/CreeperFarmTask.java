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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.Hand;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult.Type;

public class CreeperFarmTask implements NavTask {
   private static final boolean KILL_MOBS = true;
   private static final boolean BUNNY_HOP = true;
   private static final double KILL_RANGE = 5.0;
   private static final double CHASE_RANGE = 16.0;
   private static final double REACH = 4.3;
   private static final int CHEST_RADIUS = 24;
   private static final int CHEST_HEIGHT = 8;
   private static final int MINE_TIMEOUT = 160;
   private static final double MINE_REACH = 3.0;
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final BlockPos minPos;
   private final BlockPos maxPos;
   private final int floorY;
   private CreeperFarmTask.Stage stage;
   private List<BlockPos> chests = new ArrayList<>();
   private final Set<BlockPos> visitedChests = new HashSet<>();
   private final Set<BlockPos> skipped = new HashSet<>();
   private BlockPos currentChest;
   private BlockPos miningTarget;
   private int miningTicks;
   private boolean runForward;
   private BlockPos shaftColumn;
   private int shaftPhase;
   private int pillarBaseY;
   private boolean pillarJump;
   private final Set<BlockPos> doneShafts = new HashSet<>();
   private int attackCooldown;
   private boolean lootTaken;
   private boolean wantSneak;
   private Vec3d crawlTarget;
   private int crawlTicks;
   private boolean walkedThisTick;
   private int creeperMove;
   private int creeperRetreat;
   private BlockPos chest1;
   private BlockPos chest2;
   private int threatTicks;
   private int chaseRepath;
   private int minedCount;
   private int openTicks;
   private BlockPos placeTarget;
   private int placeTicks;
   private boolean rowWalking;
   private float rowMoveForward;
   private float rowStrafe;
   private Float rowYaw;
   private Vec3d lastPos;
   private int stillTicks;
   private int unstickTicks;
   private float unstickStrafe;
   private final Set<BlockPos> rowSkipped = new HashSet<>();
   private int actionDelay;
   private int recalculateCooldown;
   private int pathFails;
   private List<PathNode> path = Collections.emptyList();
   private NavGoal goal;
   private boolean finished;

   public CreeperFarmTask(BlockPos pos1, BlockPos pos2, BlockPos chest1, BlockPos chest2) {
      this(pos1, pos2);
      this.chest1 = chest1;
      this.chest2 = chest2;
   }

   public CreeperFarmTask(BlockPos pos1, BlockPos pos2) {
      this.floorY = Math.min(pos1.getY(), pos2.getY());
      this.minPos = new BlockPos(Math.min(pos1.getX(), pos2.getX()), this.floorY, Math.min(pos1.getZ(), pos2.getZ()));
      this.maxPos = new BlockPos(Math.max(pos1.getX(), pos2.getX()), this.floorY + 1, Math.max(pos1.getZ(), pos2.getZ()));
   }

   @Override
   public void onStart() {
      this.finished = false;
      this.stage = this.hasItem(this::isPickaxe) ? CreeperFarmTask.Stage.MINE : CreeperFarmTask.Stage.LOOT_PICKAXE;
      this.beginStage();
   }

   private void beginStage() {
      this.visitedChests.clear();
      this.skipped.clear();
      this.rowSkipped.clear();
      this.doneShafts.clear();
      this.shaftColumn = null;
      this.shaftPhase = 0;
      this.pillarJump = false;
      this.currentChest = null;
      this.miningTarget = null;
      this.miningTicks = 0;
      this.actionDelay = 0;
      this.pathFails = 0;
      this.recalculateCooldown = 0;
      this.path = Collections.emptyList();
      if (this.stage == CreeperFarmTask.Stage.LOOT_PICKAXE
         || this.stage == CreeperFarmTask.Stage.LOOT_TRAPDOORS
         || this.stage == CreeperFarmTask.Stage.LOOT_SLABS) {
         this.lootTaken = false;
         this.chests = this.findChests();
      }

      NavigationManager.getInstance().getMovementController().reset();
      NavigationManager.getInstance().printMessage("§7CreeperFarm: §f" + this.stageName());
   }

   private void nextStage(CreeperFarmTask.Stage next) {
      this.wantSneak = false;
      this.crawlTarget = null;
      this.stopMining();
      this.closeContainer();
      this.stage = next;
      if (this.stage == CreeperFarmTask.Stage.DONE) {
         this.finished = true;
         NavigationManager.getInstance().printMessage("§aФерма криперов построена!");
      } else {
         this.beginStage();
      }
   }

   @Override
   public void onTick() {
      if (this.mc.player != null && this.mc.world != null && this.mc.interactionManager != null && !this.finished) {
         if (this.actionDelay > 0) {
            this.actionDelay--;
         }

         if (this.recalculateCooldown > 0) {
            this.recalculateCooldown--;
         }

         if (this.attackCooldown > 0) {
            this.attackCooldown--;
         }

         this.rowWalking = false;
         if (NavigationManager.isEatingBusy()) {
            this.creeperMove = 0;
            this.stopMining();
            this.runForward = false;
            NavigationManager.getInstance().getMovementController().reset();
         } else if (this.tickDefend()) {
            this.crawlTarget = null;
         } else {
            this.walkedThisTick = false;
            if (this.unstickTicks > 0) {
               this.unstickTicks--;
               NavigationManager.getInstance().getMovementController().reset();
               this.path = Collections.emptyList();
            } else {
               switch (this.stage) {
                  case LOOT_PICKAXE:
                  case LOOT_TRAPDOORS:
                  case LOOT_SLABS:
                     this.tickLoot();
                     break;
                  case MINE:
                     this.tickMine();
                     break;
                  case FILL:
                     this.tickFill();
                     break;
                  case TRAPDOORS:
                     this.tickTrapdoorRows();
                     break;
                  case SLABS:
                     this.tickSlabRows();
               }

               if (!this.walkedThisTick) {
                  this.crawlTarget = null;
               }

               this.tickStuck();
            }
         }
      }
   }

   private void tickStuck() {
      boolean wantsMove = this.crawlTarget != null
         || NavigationManager.getInstance().getMovementController().isActive()
         || this.rowWalking && (Math.abs(this.rowMoveForward) > 0.3F || Math.abs(this.rowStrafe) > 0.3F);
      Vec3d pos = this.mc.player.getEntityPos();
      if (!wantsMove || this.lastPos == null || pos.squaredDistanceTo(this.lastPos) > 9.0E-4) {
         this.stillTicks = 0;
         this.lastPos = pos;
      } else if (++this.stillTicks >= 30) {
         this.stillTicks = 0;
         this.lastPos = null;
         this.unstickTicks = 12;
         this.unstickStrafe = ThreadLocalRandom.current().nextBoolean() ? 1.0F : -1.0F;
         this.crawlTarget = null;
         this.recalculateCooldown = 0;
         this.pathFails = 0;
         this.path = Collections.emptyList();
         NavigationManager.getInstance().getMovementController().reset();
      }
   }

   private void tickMine() {
      this.runForward = false;
      if (this.miningTarget != null && !this.isBreakable(this.miningTarget)) {
         this.minedCount++;
         this.miningTarget = null;
         this.miningTicks = 0;
      }

      if (this.miningTarget != null && this.mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(this.miningTarget)) > 16.0) {
         this.stopMining();
         this.miningTarget = null;
         this.miningTicks = 0;
      }

      if (this.miningTarget == null) {
         this.miningTarget = this.findReachableBlock();
         this.miningTicks = 0;
      }

      if (this.miningTarget != null) {
         NavigationManager.getInstance().getMovementController().reset();
         this.path = Collections.emptyList();
         Vec3d center = Vec3d.ofCenter(this.miningTarget);
         double aimY = this.miningTarget.getY() > this.floorY ? this.miningTarget.getY() + 0.3 : this.miningTarget.getY() + 0.7;
         NavRotationController rotation = NavigationManager.getInstance().getRotationController();
         this.turnTo(new Vec3d(center.x, aimY, center.z), 25.0F);
         float yawDiff = Math.abs(MathHelper.wrapDegrees(rotation.getTargetYaw() - this.mc.player.getYaw()));
         float pitchDiff = Math.abs(rotation.getTargetPitch() - this.mc.player.getPitch());
         boolean instant = this.isInstant(this.miningTarget);
         double horizontal = Math.hypot(center.x - this.mc.player.getX(), center.z - this.mc.player.getZ());
         this.runForward = instant && yawDiff < 15.0F && horizontal > 1.3;
         if (this.mc.options != null) {
            this.mc.options.attackKey.setPressed(false);
         }

         if (!(yawDiff > 5.0F) && !(pitchDiff > 5.0F)) {
            if (++this.miningTicks > 160) {
               this.stopMining();
               this.skipped.add(this.miningTarget);
               this.miningTarget = null;
            } else {
               Vec3d eyes = this.mc.player.getEyePos();
               Vec3d end = eyes.add(this.mc.player.getRotationVec(1.0F).multiply(4.0));
               BlockHitResult view = this.mc.world.raycast(new RaycastContext(eyes, end, ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
               if (view.getType() != Type.BLOCK) {
                  if (this.mc.options != null) {
                     this.mc.options.attackKey.setPressed(false);
                  }
               } else {
                  BlockPos looked = view.getBlockPos();
                  if (!this.inArea(looked)) {
                     if (this.mc.options != null) {
                        this.mc.options.attackKey.setPressed(false);
                     }
                  } else if (!looked.equals(this.miningTarget)) {
                     if (this.isBreakable(looked)) {
                        this.stopMining();
                        this.miningTarget = looked.toImmutable();
                        this.miningTicks = 0;
                     } else if (this.mc.options != null) {
                        this.mc.options.attackKey.setPressed(false);
                     }
                  } else if (!this.equipBestTool(this.mc.world.getBlockState(this.miningTarget))) {
                     Direction face = view.getSide();
                     this.mc.crosshairTarget = view;
                     if (this.mc.options != null) {
                        this.mc.options.attackKey.setPressed(!instant);
                     }

                     this.mc.interactionManager.updateBlockBreakingProgress(this.miningTarget, face);
                     this.mc.player.swingHand(Hand.MAIN_HAND);
                  }
               }
            }
         }
      } else {
         BlockPos next = this.findNearestBlock();
         if (next == null) {
            if (!this.skipped.isEmpty() && this.countRemaining() > 0) {
               this.skipped.clear();
            } else {
               NavigationManager.getInstance().printMessage("§aОбласть вскопана (" + this.minedCount + " блоков)");
               this.nextStage(CreeperFarmTask.Stage.FILL);
            }
         } else {
            if (this.mc.options != null) {
               this.mc.options.attackKey.setPressed(false);
            }

            this.walkTo(next, 1.5, () -> this.skipped.add(next));
         }
      }
   }

   private void tickFill() {
      if (this.countRemaining() > 0) {
         this.stage = CreeperFarmTask.Stage.MINE;
         this.miningTarget = null;
      } else {
         if (this.shaftColumn == null) {
            this.shaftColumn = this.findTallShaft();
         }

         if (this.shaftColumn != null) {
            this.tickShaft();
         } else {
            List<BlockPos> holes = this.fillTargets();
            holes.removeIf(this.skipped::contains);
            if (holes.isEmpty()) {
               this.nextStage(CreeperFarmTask.Stage.LOOT_TRAPDOORS);
            } else if (!this.hasItem(this::isFiller)) {
               NavigationManager.getInstance().printMessage("§cНет блоков для застройки пустот, пропускаю");
               this.nextStage(CreeperFarmTask.Stage.LOOT_TRAPDOORS);
            } else {
               Vec3d eyes = this.mc.player.getEyePos();
               BlockPos best = null;
               Direction bestSide = null;
               double bestDist = Double.MAX_VALUE;
               BlockPos nearest = null;
               double nearestDist = Double.MAX_VALUE;

               for (BlockPos pos : holes) {
                  double d = eyes.squaredDistanceTo(Vec3d.ofCenter(pos));
                  Direction side = this.supportSide(pos);
                  if (side != null) {
                     if (d < nearestDist) {
                        nearestDist = d;
                        nearest = pos;
                     }

                     if (!this.intersectsPlayer(pos) && !(d > 18.49) && !holes.contains(pos.up())) {
                        Direction visibleSide = this.visibleSupport(pos);
                        if (visibleSide != null) {
                           d -= pos.getY() * 100.0;
                           if (d < bestDist) {
                              bestDist = d;
                              best = pos;
                              bestSide = visibleSide;
                           }
                        }
                     }
                  }
               }

               if (nearest == null) {
                  this.skipped.addAll(holes);
               } else if (best == null) {
                  BlockPos dest = nearest;
                  this.walkTo(dest, 2.0, () -> this.skipped.add(dest));
               } else {
                  NavigationManager.getInstance().getMovementController().reset();
                  BlockPos support = best.offset(bestSide);
                  Direction face = bestSide.getOpposite();
                  Vec3d hitVec = Vec3d.ofCenter(support).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
                  if (this.aim(hitVec) && this.actionDelay <= 0) {
                     if (this.holdItem(this::isFiller)) {
                        BlockHitResult view = this.crosshair(support, face);
                        if (view != null) {
                           this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, view);
                           this.mc.player.swingHand(Hand.MAIN_HAND);
                           this.actionDelay = 3;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private Direction visibleSupport(BlockPos pos) {
      Direction primary = pos.getY() < this.floorY ? Direction.DOWN : Direction.UP;
      Direction[] order = new Direction[]{primary, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

      for (Direction dir : order) {
         BlockPos n = pos.offset(dir);
         if (this.mc.world.getBlockState(n).isSideSolidFullSquare(this.mc.world, n, dir.getOpposite())) {
            Direction face = dir.getOpposite();
            Vec3d hitVec = Vec3d.ofCenter(n).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
            if (this.canSee(n, face, hitVec)) {
               return dir;
            }
         }
      }

      return null;
   }

   private boolean canSee(BlockPos support, Direction face, Vec3d point) {
      Vec3d eyes = this.mc.player.getEyePos();
      Vec3d end = point.add(point.subtract(eyes).normalize().multiply(0.05));
      BlockHitResult hit = this.mc.world.raycast(new RaycastContext(eyes, end, ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
      return hit.getType() == Type.BLOCK && hit.getBlockPos().equals(support) && hit.getSide() == face;
   }

   private BlockHitResult crosshair(BlockPos support, Direction face) {
      Vec3d eyes = this.mc.player.getEyePos();
      Vec3d end = eyes.add(this.mc.player.getRotationVec(1.0F).multiply(4.8));
      BlockHitResult hit = this.mc.world.raycast(new RaycastContext(eyes, end, ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
      return hit.getType() == Type.BLOCK && hit.getBlockPos().equals(support) && hit.getSide() == face ? hit : null;
   }

   private BlockPos findTallShaft() {
      for (int x = this.minPos.getX(); x <= this.maxPos.getX(); x++) {
         for (int z = this.minPos.getZ(); z <= this.maxPos.getZ(); z++) {
            BlockPos column = new BlockPos(x, this.floorY, z);
            if (!this.doneShafts.contains(column)
               && this.isHole(new BlockPos(x, this.floorY + 2, z))
               && this.isHole(new BlockPos(x, this.floorY + 6, z))
               && this.isHole(new BlockPos(x, this.floorY + 3, z))
               && this.isHole(new BlockPos(x, this.floorY + 4, z))
               && this.isHole(new BlockPos(x, this.floorY + 5, z))) {
               return column;
            }
         }
      }

      return null;
   }

   private void tickShaft() {
      if (!this.hasItem(this::isFiller)) {
         this.pillarJump = false;
         this.doneShafts.add(this.shaftColumn);
         this.shaftColumn = null;
      } else {
         BlockPos feet = this.mc.player.getBlockPos();
         boolean inColumn = feet.getX() == this.shaftColumn.getX() && feet.getZ() == this.shaftColumn.getZ();
         NavRotationController rotation = NavigationManager.getInstance().getRotationController();
         if (this.shaftPhase == 0) {
            if (inColumn && feet.getY() == this.floorY && this.mc.player.isOnGround()) {
               NavigationManager.getInstance().getMovementController().reset();
               this.shaftPhase = 1;
               this.pillarBaseY = feet.getY();
            } else {
               BlockPos column = this.shaftColumn;
               this.walkTo(column, 0.5, () -> {
                  this.doneShafts.add(column);
                  this.shaftColumn = null;
               });
            }
         } else {
            NavigationManager.getInstance().getMovementController().reset();
            this.path = Collections.emptyList();
            if (this.shaftPhase == 1) {
               rotation.setTarget(this.mc.player.getYaw(), 89.0F);
               rotation.update(25.0F);
               if (this.mc.player.isOnGround()) {
                  this.pillarBaseY = feet.getY();
                  if (this.isHole(feet.up(2)) && feet.getY() - this.floorY <= 40) {
                     this.pillarJump = true;
                     this.holdItem(this::isFiller);
                  } else {
                     this.pillarJump = false;
                     this.shaftPhase = 2;
                  }
               } else {
                  BlockPos cell = new BlockPos(this.shaftColumn.getX(), this.pillarBaseY, this.shaftColumn.getZ());
                  if (this.mc.player.getY() >= this.pillarBaseY + 1.05 && this.isHole(cell) && this.holdItem(this::isFiller)) {
                     BlockPos support = cell.down();
                     Vec3d hitVec = new Vec3d(support.getX() + 0.5, support.getY() + 1.0, support.getZ() + 0.5);
                     this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, new BlockHitResult(hitVec, Direction.UP, support, false));
                     this.mc.player.swingHand(Hand.MAIN_HAND);
                  }
               }
            } else {
               this.pillarJump = false;
               if (this.mc.player.isOnGround()) {
                  BlockPos top = feet.up(2);
                  if (this.isHole(top)) {
                     Direction side = this.supportSide(top);
                     if (side != null) {
                        BlockPos support = top.offset(side);
                        Direction face = side.getOpposite();
                        Vec3d hitVec = Vec3d.ofCenter(support).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
                        if (this.aim(hitVec) && this.actionDelay <= 0) {
                           if (!this.holdItem(this::isFiller)) {
                              return;
                           }

                           BlockHitResult view = this.crosshair(support, face);
                           if (view == null) {
                              return;
                           }

                           this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, view);
                           this.mc.player.swingHand(Hand.MAIN_HAND);
                           this.actionDelay = 3;
                           return;
                        }

                        return;
                     }

                     this.skipped.add(top);
                  }

                  if (feet.getY() > this.floorY) {
                     BlockPos below = feet.down();
                     this.turnTo(Vec3d.ofCenter(below).add(0.0, 0.5, 0.0), 25.0F);
                     if (!(Math.abs(rotation.getTargetPitch() - this.mc.player.getPitch()) > 5.0F)) {
                        if (!this.equipBestTool(this.mc.world.getBlockState(below))) {
                           this.mc.crosshairTarget = new BlockHitResult(Vec3d.ofCenter(below).add(0.0, 0.5, 0.0), Direction.UP, below, false);
                           if (this.mc.options != null) {
                              this.mc.options.attackKey.setPressed(true);
                           }

                           this.mc.interactionManager.updateBlockBreakingProgress(below, Direction.UP);
                           this.mc.player.swingHand(Hand.MAIN_HAND);
                        }
                     }
                  } else {
                     if (this.mc.options != null) {
                        this.mc.options.attackKey.setPressed(false);
                     }

                     this.doneShafts.add(this.shaftColumn);
                     this.shaftColumn = null;
                     this.shaftPhase = 0;
                  }
               }
            }
         }
      }
   }

   private boolean tickDefend() {
      if (KILL_MOBS) {
         if (this.shaftPhase != 0 && this.shaftColumn != null) {
            return false;
         }

         this.creeperMove = 0;
         if (this.mc.player.hurtTime > 0) {
            this.threatTicks = 100;
         } else if (this.threatTicks > 0) {
            this.threatTicks--;
         }

         for (Entity entity : this.mc.world.getEntities()) {
            if (entity instanceof CreeperEntity creeper && creeper.isAlive() && (!(creeper.getLerpedFuseTime(1.0F) <= 0.0F) || creeper.getFuseSpeed() > 0)) {
               double d = Math.sqrt(this.mc.player.squaredDistanceTo(creeper));
               if (!(d >= 7.5)) {
                  this.stopMining();
                  this.runForward = false;
                  return this.fightCreeper(creeper, d);
               }
            }
         }

         double melee = KILL_RANGE;
         double chase = CHASE_RANGE;
         HostileEntity target = null;
         double bestScore = Double.MAX_VALUE;

         for (Entity entity : this.mc.world.getEntities()) {
            if (entity instanceof HostileEntity monster && monster.isAlive()) {
               double d = Math.sqrt(this.mc.player.squaredDistanceTo(monster));
               boolean ranged = monster instanceof RangedAttackMob;
               boolean near = d <= melee && this.mc.player.canSee(monster);
               boolean far = d <= chase && (ranged || this.threatTicks > 0) && this.mc.player.canSee(monster);
               if (near || far) {
                  double score = d - (ranged ? 6.0 : 0.0);
                  if (score < bestScore) {
                     bestScore = score;
                     target = monster;
                  }
               }
            }
         }

         if (target == null) {
            this.creeperRetreat = 0;
            return false;
         } else {
            this.stopMining();
            this.runForward = false;
            double distance = Math.sqrt(this.mc.player.squaredDistanceTo(target));
            if (target instanceof CreeperEntity creeper) {
               return this.fightCreeper(creeper, distance);
            } else {
               if (distance > 3.0) {
                  NavMovementController movement = NavigationManager.getInstance().getMovementController();
                  if (this.chaseRepath > 0 && movement.isActive()) {
                     this.chaseRepath--;
                  } else {
                     this.chaseRepath = 10;
                     this.goal = new GoalNear(target.getBlockPos(), 1.5);
                     List<PathNode> newPath = PathFinder.findPath(this.mc.world, this.mc.player.getBlockPos(), this.goal);
                     if (newPath != null && !newPath.isEmpty()) {
                        this.path = newPath;
                        movement.setPath(newPath);
                     }
                  }

                  if (distance > 5.0) {
                     return true;
                  }
               } else {
                  NavigationManager.getInstance().getMovementController().reset();
                  this.path = Collections.emptyList();
               }

               NavRotationController rotation = NavigationManager.getInstance().getRotationController();
               Vec3d aimPoint = target.getEntityPos().add(0.0, target.getHeight() * 0.6, 0.0);
               this.turnTo(aimPoint, 40.0F);
               float yawDiff = Math.abs(MathHelper.wrapDegrees(rotation.getTargetYaw() - this.mc.player.getYaw()));
               float pitchDiff = Math.abs(rotation.getTargetPitch() - this.mc.player.getPitch());
               if (!(yawDiff > 10.0F) && !(pitchDiff > 15.0F)) {
                  this.selectWeapon();
                  if (this.attackCooldown > 0 || this.mc.player.getAttackCooldownProgress(0.5F) < 0.92F) {
                     return true;
                  }

                  if (this.mc.player.getEyePos().squaredDistanceTo(aimPoint) > 10.240000000000002) {
                     return true;
                  }

                  this.mc.interactionManager.attackEntity(this.mc.player, target);
                  this.mc.player.swingHand(Hand.MAIN_HAND);
                  this.attackCooldown = 2;
                  return true;
               } else {
                  return true;
               }
            }
         }
      } else {
         return false;
      }
   }

   private boolean fightCreeper(CreeperEntity creeper, double distance) {
      Vec3d aimPoint = creeper.getEntityPos().add(0.0, creeper.getHeight() * 0.6, 0.0);
      boolean swelling = creeper.getLerpedFuseTime(1.0F) > 0.0F || creeper.getFuseSpeed() > 0;
      if (this.creeperRetreat > 0) {
         this.creeperRetreat--;
      }

      if ((!swelling || !(distance < 7.5)) && (this.creeperRetreat <= 0 || !(distance < 5.0))) {
         if (!(distance > 5.0)) {
            NavigationManager.getInstance().getMovementController().reset();
            this.path = Collections.emptyList();
            this.turnTo(aimPoint, 40.0F);
            this.selectWeapon();
            NavRotationController rotation = NavigationManager.getInstance().getRotationController();
            float yawDiff = Math.abs(MathHelper.wrapDegrees(rotation.getTargetYaw() - this.mc.player.getYaw()));
            boolean inReach = this.mc.player.getEyePos().squaredDistanceTo(aimPoint) <= 9.0;
            if (!inReach) {
               if (yawDiff < 20.0F && this.mc.player.getAttackCooldownProgress(0.5F) >= 0.8F) {
                  this.creeperMove = 1;
               }

               return true;
            } else if (!(yawDiff > 10.0F) && this.attackCooldown <= 0 && !(this.mc.player.getAttackCooldownProgress(0.5F) < 0.92F)) {
               this.mc.interactionManager.attackEntity(this.mc.player, creeper);
               this.mc.player.swingHand(Hand.MAIN_HAND);
               this.attackCooldown = 2;
               this.creeperRetreat = 15;
               return true;
            } else {
               return true;
            }
         } else {
            NavMovementController movement = NavigationManager.getInstance().getMovementController();
            if (this.chaseRepath > 0 && movement.isActive()) {
               this.chaseRepath--;
            } else {
               this.chaseRepath = 10;
               this.goal = new GoalNear(creeper.getBlockPos(), 2.5);
               List<PathNode> newPath = PathFinder.findPath(this.mc.world, this.mc.player.getBlockPos(), this.goal);
               if (newPath != null && !newPath.isEmpty()) {
                  this.path = newPath;
                  movement.setPath(newPath);
               }
            }

            return true;
         }
      } else {
         NavigationManager.getInstance().getMovementController().reset();
         this.path = Collections.emptyList();
         Vec3d away = this.mc.player.getEntityPos().subtract(creeper.getEntityPos()).multiply(1.0, 0.0, 1.0);
         if (away.lengthSquared() < 1.0E-4) {
            away = new Vec3d(1.0, 0.0, 0.0);
         }

         Vec3d fleePoint = this.mc.player.getEyePos().add(away.normalize().multiply(5.0));
         this.turnTo(fleePoint, 60.0F);
         float fleeDiff = Math.abs(MathHelper.wrapDegrees(NavigationManager.getInstance().getRotationController().getTargetYaw() - this.mc.player.getYaw()));
         this.creeperMove = fleeDiff < 60.0F ? 1 : -1;
         return true;
      }
   }

   private void selectWeapon() {
      PlayerInventory inv = this.mc.player.getInventory();

      for (int i = 0; i < 9; i++) {
         String path = Registries.ITEM.getId(inv.getStack(i).getItem()).getPath();
         if (path.endsWith("_sword") || path.endsWith("_axe")) {
            if (inv.getSelectedSlot() != i) {
               NavInventory.selectHotbarSlot(i);
            }

            return;
         }
      }
   }

   private List<BlockPos> fillTargets() {
      List<BlockPos> list = new ArrayList<>();

      for (int x = this.minPos.getX(); x <= this.maxPos.getX(); x++) {
         for (int z = this.minPos.getZ(); z <= this.maxPos.getZ(); z++) {
            BlockPos floor = new BlockPos(x, this.floorY - 1, z);
            if (this.isHole(floor)) {
               list.add(floor);
            }

            for (int y = this.floorY + 2; y <= this.floorY + 5; y++) {
               BlockPos ceiling = new BlockPos(x, y, z);
               if (!this.isHole(ceiling)) {
                  break;
               }

               list.add(ceiling);
            }
         }
      }

      return list;
   }

   private boolean isHole(BlockPos pos) {
      BlockState state = this.mc.world.getBlockState(pos);
      return state.isReplaceable() && !state.isFullCube(this.mc.world, pos);
   }

   private Direction supportSide(BlockPos pos) {
      Direction primary = pos.getY() < this.floorY ? Direction.DOWN : Direction.UP;
      List<Direction> order = new ArrayList<>();
      order.add(primary);
      order.add(Direction.NORTH);
      order.add(Direction.SOUTH);
      order.add(Direction.WEST);
      order.add(Direction.EAST);

      for (Direction dir : order) {
         BlockPos n = pos.offset(dir);
         if (this.mc.world.getBlockState(n).isSideSolidFullSquare(this.mc.world, n, dir.getOpposite())) {
            return dir;
         }
      }

      return null;
   }

   private boolean isFiller(ItemStack stack) {
      if (stack.getItem() instanceof BlockItem bi) {
         net.minecraft.block.Block block = bi.getBlock();
         if (block instanceof FallingBlock || block instanceof SlabBlock || block instanceof TrapdoorBlock) {
            return false;
         } else {
            return block instanceof BlockEntityProvider ? false : block.getDefaultState().isFullCube(this.mc.world, BlockPos.ORIGIN);
         }
      } else {
         return false;
      }
   }

   private boolean inArea(BlockPos p) {
      return p.getX() >= this.minPos.getX()
         && p.getX() <= this.maxPos.getX()
         && p.getY() >= this.minPos.getY()
         && p.getY() <= this.maxPos.getY()
         && p.getZ() >= this.minPos.getZ()
         && p.getZ() <= this.maxPos.getZ();
   }

   private int countRemaining() {
      int count = 0;

      for (BlockPos pos : BlockPos.iterate(this.minPos, this.maxPos)) {
         if (this.isBreakable(pos)) {
            count++;
         }
      }

      return count;
   }

   private List<BlockPos> snakeOrder() {
      List<BlockPos> order = new ArrayList<>();
      int row = 0;

      for (int x = this.minPos.getX(); x <= this.maxPos.getX(); row++) {
         boolean forward = row % 2 == 0;

         for (int i = 0; i <= this.maxPos.getZ() - this.minPos.getZ(); i++) {
            int z = forward ? this.minPos.getZ() + i : this.maxPos.getZ() - i;
            order.add(new BlockPos(x, this.floorY + 1, z));
            order.add(new BlockPos(x, this.floorY, z));
         }

         x++;
      }

      return order;
   }

   private BlockPos findReachableBlock() {
      BlockPos next = this.findNearestBlock();
      if (next == null) {
         return null;
      }

      if (this.mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(next)) > 9.0) {
         return null;
      }

      BlockPos feet = this.mc.player.getBlockPos();
      return next.getX() == feet.getX() && next.getZ() == feet.getZ() && next.getY() < feet.getY() ? null : next;
   }

   private BlockPos findNearestBlock() {
      for (BlockPos p : this.snakeOrder()) {
         if (!this.skipped.contains(p) && this.isBreakable(p)) {
            return p;
         }
      }

      return null;
   }

   private boolean isBreakable(BlockPos pos) {
      BlockState state = this.mc.world.getBlockState(pos);
      if (!state.isAir() && state.getFluidState().isEmpty()) {
         net.minecraft.block.Block block = state.getBlock();
         if (pos.getY() == this.floorY + 1 && block instanceof TrapdoorBlock) {
            return false;
         } else {
            return pos.getY() == this.floorY && block instanceof SlabBlock ? false : state.getHardness(this.mc.world, pos) >= 0.0F;
         }
      } else {
         return false;
      }
   }

   private boolean equipBestTool(BlockState state) {
      PlayerInventory inv = this.mc.player.getInventory();
      int bestSlot = -1;
      float bestSpeed = 1.0F;

      for (int i = 0; i < 9; i++) {
         float speed = inv.getStack(i).getMiningSpeedMultiplier(state);
         if (speed > bestSpeed) {
            bestSpeed = speed;
            bestSlot = i;
         }
      }

      if (bestSlot == -1) {
         for (int i = 9; i < 36; i++) {
            if (inv.getStack(i).getMiningSpeedMultiplier(state) > 1.0F) {
               this.mc.interactionManager.clickSlot(this.mc.player.playerScreenHandler.syncId, i, this.freeHotbarSlot(), SlotActionType.SWAP, this.mc.player);
               return true;
            }
         }
      }

      if (bestSlot != -1 && inv.getSelectedSlot() != bestSlot) {
         NavInventory.selectHotbarSlot(bestSlot);
         return true;
      } else {
         return false;
      }
   }

   private void stopMining() {
      this.runForward = false;
      if (this.mc.options != null) {
         this.mc.options.attackKey.setPressed(false);
      }

      if (this.mc.interactionManager != null && this.miningTarget != null) {
         this.mc.interactionManager.cancelBlockBreaking();
      }
   }

   private boolean isInstant(BlockPos pos) {
      return this.mc.world.getBlockState(pos).calcBlockBreakingDelta(this.mc.player, this.mc.world, pos) >= 1.0F;
   }

   private void tickLoot() {
      if (this.lootSatisfied()) {
         this.finishLoot();
      } else {
         ScreenHandler menu = this.mc.player.currentScreenHandler;
         boolean open = menu != this.mc.player.playerScreenHandler;
         if (!open && this.stage == CreeperFarmTask.Stage.LOOT_PICKAXE && this.actionDelay <= 0 && this.freeSlots() < 2 && this.dropJunk()) {
            this.actionDelay = 3;
         } else if (this.currentChest != null && open) {
            if (this.actionDelay <= 0) {
               int top = menu.slots.size() - 36;
               if (this.freeSlots() != 0 || this.stage != CreeperFarmTask.Stage.LOOT_PICKAXE && this.hasJunk() && this.chestHasSpace(menu, top)) {
                  if (this.stage != CreeperFarmTask.Stage.LOOT_PICKAXE && this.chestHasSpace(menu, top)) {
                     for (int i = top; i < menu.slots.size(); i++) {
                        if (this.isJunk(((Slot)menu.slots.get(i)).getStack())) {
                           this.mc.interactionManager.clickSlot(menu.syncId, i, 0, SlotActionType.QUICK_MOVE, this.mc.player);
                           this.actionDelay = 2;
                           return;
                        }
                     }
                  }

                  for (int i = 0; i < top; i++) {
                     ItemStack stack = ((Slot)menu.slots.get(i)).getStack();
                     if (!stack.isEmpty() && this.wanted(stack)) {
                        this.lootTaken = true;
                        this.mc.interactionManager.clickSlot(menu.syncId, i, 0, SlotActionType.QUICK_MOVE, this.mc.player);
                        this.actionDelay = 3;
                        return;
                     }
                  }

                  this.closeContainer();
                  this.visitedChests.add(this.currentChest);
                  this.currentChest = null;
                  this.actionDelay = 4;
               } else {
                  this.finishLoot();
               }
            }
         } else if (this.currentChest != null && this.openTicks > 0) {
            if (--this.openTicks == 0) {
               this.visitedChests.add(this.currentChest);
               this.currentChest = null;
            }
         } else {
            BlockPos chest = this.nearestChest();
            if (chest == null) {
               this.finishLoot();
            } else {
               Vec3d center = Vec3d.ofCenter(chest);
               if (this.mc.player.getEyePos().squaredDistanceTo(center) <= 18.49 && this.seesBlock(this.mc.player.getEyePos(), chest)) {
                  NavigationManager.getInstance().getMovementController().reset();
                  if (this.aim(center) && this.actionDelay <= 0) {
                     Vec3d eyesPos = this.mc.player.getEyePos();
                     BlockHitResult hit = this.mc
                        .world
                        .raycast(new RaycastContext(eyesPos, eyesPos.add(this.mc.player.getRotationVec(1.0F).multiply(4.8)), ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
                     if (hit.getType() == Type.BLOCK && hit.getBlockPos().equals(chest)) {
                        this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, hit);
                        this.mc.player.swingHand(Hand.MAIN_HAND);
                        this.currentChest = chest;
                        this.openTicks = 30;
                        this.actionDelay = 4;
                     } else {
                        if (++this.openTicks > 40) {
                           this.openTicks = 0;
                           this.visitedChests.add(chest);
                        }
                     }
                  }
               } else {
                  BlockPos spot = this.chestSpot(chest);
                  if (spot == null) {
                     this.walkTo(chest, 1.5, () -> this.visitedChests.add(chest));
                  } else {
                     this.walkTo(spot, 0.5, () -> this.visitedChests.add(chest));
                  }
               }
            }
         }
      }
   }

   private boolean seesBlock(Vec3d eyes, BlockPos target) {
      BlockHitResult hit = this.mc.world.raycast(new RaycastContext(eyes, Vec3d.ofCenter(target), ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
      return hit.getType() != Type.BLOCK || hit.getBlockPos().equals(target);
   }

   private BlockPos chestSpot(BlockPos chest) {
      BlockPos best = null;
      double bestDist = Double.MAX_VALUE;
      Vec3d center = Vec3d.ofCenter(chest);

      for (BlockPos p : BlockPos.iterate(chest.add(-3, -3, -3), chest.add(3, 1, 3))) {
         if (PathFinder.isPassable(this.mc.world, p) && PathFinder.isPassable(this.mc.world, p.up()) && PathFinder.isStandable(this.mc.world, p.down())) {
            Vec3d eyes = new Vec3d(p.getX() + 0.5, p.getY() + 1.62, p.getZ() + 0.5);
            if (!(eyes.squaredDistanceTo(center) > 16.0) && this.seesBlock(eyes, chest)) {
               double d = this.mc.player.getEntityPos().squaredDistanceTo(Vec3d.ofBottomCenter(p));
               if (d < bestDist) {
                  bestDist = d;
                  best = p.toImmutable();
               }
            }
         }
      }

      return best;
   }

   private void finishLoot() {
      this.closeContainer();
      if (this.stage == CreeperFarmTask.Stage.LOOT_PICKAXE) {
         if (!this.hasItem(this::isPickaxe)) {
            NavigationManager.getInstance().failTask("В сундуках нет кирки");
            return;
         }

         this.nextStage(CreeperFarmTask.Stage.MINE);
      } else if (this.stage == CreeperFarmTask.Stage.LOOT_TRAPDOORS) {
         if (!this.hasItem(this::isTrapdoor)) {
            NavigationManager.getInstance().printMessage("§cВ сундуках нет люков, пропускаю");
         }

         this.nextStage(CreeperFarmTask.Stage.TRAPDOORS);
      } else {
         if (!this.hasItem(this::isSlab)) {
            NavigationManager.getInstance().printMessage("§cВ сундуках нет плит, пропускаю");
         }

         this.nextStage(CreeperFarmTask.Stage.SLABS);
      }
   }

   private boolean isJunk(ItemStack stack) {
      if (!stack.isEmpty() && !this.isTool(stack) && !this.isSlab(stack) && !this.isTrapdoor(stack)) {
         String id = Registries.ITEM.getId(stack.getItem()).getPath();
         return !id.endsWith("_helmet")
            && !id.endsWith("_chestplate")
            && !id.endsWith("_leggings")
            && !id.endsWith("_boots")
            && !id.equals("elytra")
            && !id.equals("shield")
            && !id.equals("ender_pearl")
            && !id.endsWith("golden_apple");
      } else {
         return false;
      }
   }

   private boolean chestHasSpace(ScreenHandler menu, int top) {
      for (int i = 0; i < top; i++) {
         if (((Slot)menu.slots.get(i)).getStack().isEmpty()) {
            return true;
         }
      }

      return false;
   }

   private boolean hasJunk() {
      for (int i = 0; i < 36; i++) {
         if (this.isJunk(this.mc.player.getInventory().getStack(i))) {
            return true;
         }
      }

      return false;
   }

   private boolean lootSatisfied() {
      if (this.stage == CreeperFarmTask.Stage.LOOT_PICKAXE) {
         return this.hasItem(this::isPickaxe);
      } else if (this.hasJunk()) {
         return false;
      } else {
         return this.stage == CreeperFarmTask.Stage.LOOT_TRAPDOORS
            ? this.countItems(this::isTrapdoor) >= this.trapdoorTargets().size()
            : this.countItems(this::isSlab) >= this.slabTargets().size();
      }
   }

   private boolean wanted(ItemStack stack) {
      if (this.stage == CreeperFarmTask.Stage.LOOT_PICKAXE) {
         return this.isPickaxe(stack);
      } else if (this.stage == CreeperFarmTask.Stage.LOOT_TRAPDOORS) {
         return this.isTrapdoor(stack) && this.countItems(this::isTrapdoor) < this.trapdoorTargets().size();
      } else {
         return this.stage != CreeperFarmTask.Stage.LOOT_SLABS ? false : this.isSlab(stack) && this.countItems(this::isSlab) < this.slabTargets().size();
      }
   }

   private void tickPlace(List<BlockPos> targets, Predicate<ItemStack> item, boolean slab) {
      targets.removeIf(this.skipped::contains);
      if (!targets.isEmpty() && !this.hasItem(item) && this.lootTaken) {
         this.wantSneak = false;
         this.nextStage(slab ? CreeperFarmTask.Stage.LOOT_SLABS : CreeperFarmTask.Stage.LOOT_TRAPDOORS);
      } else if (!targets.isEmpty() && this.hasItem(item)) {
         targets.sort(this::snakeCompare);
         if (!slab) {
            this.tickTrapdoorsUnder(targets, item);
         } else {
            Vec3d eyes = this.mc.player.getEyePos();
            BlockPos best = null;
            CreeperFarmTask.Placement bestPlacement = null;

            for (BlockPos pos : targets) {
               if (!this.intersectsPlayer(pos) && !(eyes.squaredDistanceTo(Vec3d.ofCenter(pos)) > 18.49)) {
                  CreeperFarmTask.Placement placement = slab ? this.slabPlacement(pos) : this.trapdoorPlacement(pos, true);
                  if (placement != null) {
                     best = pos;
                     bestPlacement = placement;
                     break;
                  }
               }
            }

            if (best != null) {
               NavigationManager.getInstance().getMovementController().reset();
               this.path = Collections.emptyList();
               this.wantSneak = !slab;
               if (!best.equals(this.placeTarget)) {
                  this.placeTarget = best;
                  this.placeTicks = 0;
               }

               if (++this.placeTicks > 60) {
                  this.skipped.add(best);
                  this.placeTarget = null;
               } else if (this.aim(bestPlacement.hitVec()) && this.actionDelay <= 0) {
                  if (this.holdItem(item)) {
                     if (!this.wantSneak || this.mc.player.isSneaking()) {
                        BlockHitResult hit = this.crosshair(bestPlacement.support(), bestPlacement.face());
                        if (hit == null) {
                           hit = new BlockHitResult(bestPlacement.hitVec(), bestPlacement.face(), bestPlacement.support(), false);
                        }

                        this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, hit);
                        this.mc.player.swingHand(Hand.MAIN_HAND);
                        this.actionDelay = 3;
                     }
                  }
               }
            } else {
               this.wantSneak = false;
               BlockPos dest = null;

               for (BlockPos pos : targets) {
                  if (slab || this.trapdoorPlacement(pos, false) != null) {
                     dest = pos;
                     break;
                  }
               }

               if (dest == null) {
                  NavigationManager.getInstance().printMessage("§cОставшимся люкам не к чему крепиться (" + targets.size() + "), пропускаю");
                  this.skipped.addAll(targets);
               } else {
                  BlockPos walkTarget = dest;
                  if (Math.sqrt(this.mc.player.squaredDistanceTo(Vec3d.ofCenter(walkTarget))) < 2.0) {
                     this.skipped.add(walkTarget);
                  } else {
                     this.walkTo(walkTarget, 1.5, () -> this.skipped.add(walkTarget));
                  }
               }
            }
         }
      } else {
         this.wantSneak = false;
         this.nextStage(slab ? CreeperFarmTask.Stage.DONE : CreeperFarmTask.Stage.LOOT_SLABS);
      }
   }

   private void tickTrapdoorRows() {
      this.rowWalking = false;
      List<BlockPos> targets = this.trapdoorTargets();
      targets.removeIf(this.skipped::contains);
      if (!targets.isEmpty() && !this.hasItem(this::isTrapdoor) && this.lootTaken) {
         this.nextStage(CreeperFarmTask.Stage.LOOT_TRAPDOORS);
      } else if (!targets.isEmpty() && this.hasItem(this::isTrapdoor)) {
         List<BlockPos> rowTargets = new ArrayList<>(targets);
         rowTargets.removeIf(this.rowSkipped::contains);
         if (rowTargets.isEmpty()) {
            this.tickPlace(targets, this::isTrapdoor, false);
         } else {
            rowTargets.sort(this::snakeCompare);
            BlockPos first = rowTargets.get(0);
            int rowX = first.getX();
            BlockPos feet = this.mc.player.getBlockPos();
            double dz = first.getZ() + 0.5 - this.mc.player.getZ();
            boolean inRow = feet.getX() == rowX && Math.abs(feet.getY() - this.floorY) <= 1 && Math.abs(dz) <= 2.5;
            if (!inRow) {
               this.walkTo(new BlockPos(rowX, this.floorY, first.getZ()), 0.5, () -> this.rowSkipped.add(first));
            } else {
               NavigationManager.getInstance().getMovementController().reset();
               this.path = Collections.emptyList();
               this.rowWalking = true;
               BlockPos ceiling = first.up();
               if (Math.abs(dz) > 1.5 || this.rowYaw == null) {
                  this.rowYaw = dz >= 0.0 ? 0.0F : 180.0F;
               }

               NavRotationController rotation = NavigationManager.getInstance().getRotationController();
               rotation.setTarget(this.rowYaw, -90.0F);
               rotation.update(40.0F);
               double offset = rowX + 0.5 - this.mc.player.getX();
               double dirX = Math.abs(offset) < 0.15 ? 0.0 : Math.signum(offset);
               double dirZ = Math.abs(dz) > 0.25 ? Math.signum(dz) : 0.0;
               double yaw = Math.toRadians(this.mc.player.getYaw());
               this.rowMoveForward = keyInput((float)(dirX * -Math.sin(yaw) + dirZ * Math.cos(yaw)));
               this.rowStrafe = keyInput((float)(dirX * Math.cos(yaw) + dirZ * Math.sin(yaw)));
               if (!(Math.abs(dz) > 0.75) && !(Math.abs(offset) > 0.45)) {
                  if (!first.equals(this.placeTarget)) {
                     this.placeTarget = first;
                     this.placeTicks = 0;
                  }

                  if (!this.mc.world.getBlockState(ceiling).isSideSolidFullSquare(this.mc.world, ceiling, Direction.DOWN) || ++this.placeTicks > 40) {
                     this.rowSkipped.add(first);
                  } else if (!(this.mc.player.getPitch() > -85.0F) && this.actionDelay <= 0) {
                     if (this.holdItem(this::isTrapdoor)) {
                        Vec3d hitVec = new Vec3d(
                           MathHelper.clamp(this.mc.player.getX(), rowX + 0.01, rowX + 0.99),
                           ceiling.getY(),
                           MathHelper.clamp(this.mc.player.getZ(), first.getZ() + 0.01, first.getZ() + 0.99)
                        );
                        this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, new BlockHitResult(hitVec, Direction.DOWN, ceiling, false));
                        this.mc.player.swingHand(Hand.MAIN_HAND);
                        this.actionDelay = 1;
                     }
                  }
               }
            }
         }
      } else {
         this.nextStage(CreeperFarmTask.Stage.LOOT_SLABS);
      }
   }

   private int slabPair(BlockPos p) {
      return (p.getX() - this.minPos.getX()) / 6;
   }

   private int slabCompare(BlockPos a, BlockPos b) {
      int pa = this.slabPair(a);
      int pb = this.slabPair(b);
      if (pa != pb) {
         return Integer.compare(pa, pb);
      }

      int byZ = pa % 2 == 0 ? Integer.compare(a.getZ(), b.getZ()) : Integer.compare(b.getZ(), a.getZ());
      return byZ != 0 ? byZ : Integer.compare(a.getX(), b.getX());
   }

   private void tickSlabRows() {
      this.rowWalking = false;
      List<BlockPos> targets = this.slabTargets();
      targets.removeIf(this.skipped::contains);
      if (!targets.isEmpty() && !this.hasItem(this::isSlab) && this.lootTaken) {
         this.nextStage(CreeperFarmTask.Stage.LOOT_SLABS);
      } else if (!targets.isEmpty() && this.hasItem(this::isSlab)) {
         List<BlockPos> rowTargets = new ArrayList<>(targets);
         rowTargets.removeIf(this.rowSkipped::contains);
         if (rowTargets.isEmpty()) {
            this.tickPlace(targets, this::isSlab, true);
         } else {
            rowTargets.sort(this::slabCompare);
            BlockPos first = rowTargets.get(0);
            int pair = this.slabPair(first);
            int rowX = this.minPos.getX() + pair * 6;
            double laneX;
            if (rowX + 3 <= this.maxPos.getX()) {
               laneX = rowX + 2.0;
            } else if (rowX + 1 <= this.maxPos.getX()) {
               laneX = rowX + 1.5;
            } else if (rowX - 1 >= this.minPos.getX()) {
               laneX = rowX - 0.5;
            } else {
               laneX = rowX + 0.5;
            }

            double dz = first.getZ() + 0.5 - this.mc.player.getZ();
            double dx = laneX - this.mc.player.getX();
            boolean inLane = Math.abs(dx) < 0.6 && Math.abs(dz) <= 3.0 && Math.abs(this.mc.player.getY() - this.floorY) < 1.0;
            boolean inArea = this.mc.player.getX() >= this.minPos.getX()
               && this.mc.player.getX() <= this.maxPos.getX() + 1
               && this.mc.player.getZ() >= this.minPos.getZ()
               && this.mc.player.getZ() <= this.maxPos.getZ() + 1
               && Math.abs(this.mc.player.getY() - this.floorY) < 1.0;
            if (!inLane && inArea && Math.abs(dz) <= 3.0) {
               NavigationManager.getInstance().getMovementController().reset();
               this.path = Collections.emptyList();
               this.rowWalking = true;
               int gapZ = first.getZ() + 1 <= this.maxPos.getZ() ? first.getZ() + 1 : first.getZ() - 1;
               double gz = gapZ + 0.5 - this.mc.player.getZ();
               if (Math.abs(gz) > 0.25) {
                  this.setRowMove(0.0, MathHelper.clamp(gz * 3.0, -1.0, 1.0));
               } else {
                  this.setRowMove(MathHelper.clamp(dx * 3.0, -1.0, 1.0), MathHelper.clamp(gz * 3.0, -1.0, 1.0));
               }
            } else if (!inLane) {
               this.walkTo(new BlockPos(MathHelper.floor(laneX - 0.01), this.floorY, first.getZ()), 0.5, () -> this.rowSkipped.add(first));
            } else {
               NavigationManager.getInstance().getMovementController().reset();
               this.path = Collections.emptyList();
               this.rowWalking = true;
               Vec3d eyes = this.mc.player.getEyePos();
               BlockPos best = null;
               CreeperFarmTask.Placement bestPlacement = null;

               for (BlockPos pos : rowTargets) {
                  if (this.slabPair(pos) != pair) {
                     break;
                  }

                  if (!this.intersectsPlayer(pos) && !(eyes.squaredDistanceTo(Vec3d.ofCenter(pos)) > 18.49)) {
                     CreeperFarmTask.Placement placement = this.slabPlacement(pos);
                     if (placement != null) {
                        best = pos;
                        bestPlacement = placement;
                        break;
                     }
                  }
               }

               double dirX = Math.abs(dx) < 0.08 ? 0.0 : MathHelper.clamp(dx * 3.0, -1.0, 1.0);
               double dirZ = Math.abs(dz) > 1.0 ? Math.signum(dz) : 0.0;
               if (best == null && dirZ == 0.0) {
                  if (!first.equals(this.placeTarget)) {
                     this.placeTarget = first;
                     this.placeTicks = 0;
                  }

                  if (++this.placeTicks > 10) {
                     this.rowSkipped.add(first);
                  }
               }

               double yaw = Math.toRadians(this.mc.player.getYaw());
               double fwd = dirX * -Math.sin(yaw) + dirZ * Math.cos(yaw);
               double side = dirX * Math.cos(yaw) + dirZ * Math.sin(yaw);
               double max = Math.max(Math.abs(fwd), Math.abs(side));
               double scale = Math.min(1.0, Math.hypot(dirX, dirZ));
               this.rowMoveForward = max > 0.001 ? (float)(fwd / max * scale) : 0.0F;
               this.rowStrafe = max > 0.001 ? (float)(side / max * scale) : 0.0F;
               if (best != null) {
                  if (!best.equals(this.placeTarget)) {
                     this.placeTarget = best;
                     this.placeTicks = 0;
                  }

                  if (++this.placeTicks > 40) {
                     this.rowSkipped.add(best);
                  } else if (this.aim(bestPlacement.hitVec()) && this.actionDelay <= 0) {
                     if (this.holdItem(this::isSlab)) {
                        BlockHitResult hit = this.crosshair(bestPlacement.support(), bestPlacement.face());
                        if (hit == null) {
                           hit = new BlockHitResult(bestPlacement.hitVec(), bestPlacement.face(), bestPlacement.support(), false);
                        }

                        this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, hit);
                        this.mc.player.swingHand(Hand.MAIN_HAND);
                        this.actionDelay = 2;
                     }
                  }
               }
            }
         }
      } else {
         this.nextStage(CreeperFarmTask.Stage.DONE);
      }
   }

   private void setRowMove(double dirX, double dirZ) {
      double yaw = Math.toRadians(this.mc.player.getYaw());
      double fwd = dirX * -Math.sin(yaw) + dirZ * Math.cos(yaw);
      double side = dirX * Math.cos(yaw) + dirZ * Math.sin(yaw);
      double max = Math.max(Math.abs(fwd), Math.abs(side));
      double scale = Math.min(1.0, Math.hypot(dirX, dirZ));
      this.rowMoveForward = max > 0.001 ? (float)(fwd / max * scale) : 0.0F;
      this.rowStrafe = max > 0.001 ? (float)(side / max * scale) : 0.0F;
   }

   private void tickTrapdoorsUnder(List<BlockPos> targets, Predicate<ItemStack> item) {
      BlockPos target = null;

      for (BlockPos pos : targets) {
         BlockPos above = pos.up();
         if (this.mc.world.getBlockState(above).isSideSolidFullSquare(this.mc.world, above, Direction.DOWN)) {
            target = pos;
            break;
         }
      }

      if (target == null) {
         this.wantSneak = false;
         NavigationManager.getInstance().printMessage("§cНад оставшимися клетками нет потолка (" + targets.size() + "), пропускаю");
         this.skipped.addAll(targets);
      } else {
         BlockPos feet = this.mc.player.getBlockPos();
         boolean underTarget = feet.getX() == target.getX() && feet.getZ() == target.getZ() && feet.getY() == this.floorY;
         if (!underTarget) {
            this.wantSneak = false;
            BlockPos stand = new BlockPos(target.getX(), this.floorY, target.getZ());
            double dx = stand.getX() + 0.5 - this.mc.player.getX();
            double dz = stand.getZ() + 0.5 - this.mc.player.getZ();
            if (Math.hypot(dx, dz) < 1.6) {
               NavigationManager.getInstance().getMovementController().reset();
               this.path = Collections.emptyList();
               this.crawlTarget = Vec3d.ofBottomCenter(stand);
               this.crawlTicks = 0;
               this.walkedThisTick = true;
               this.turnTo(new Vec3d(this.crawlTarget.x, this.mc.player.getEyeY(), this.crawlTarget.z), 25.0F);
            } else {
               BlockPos goalPos = stand;
               this.walkTo(goalPos, 0.5, () -> this.skipped.add(goalPos.up()));
            }
         } else {
            NavigationManager.getInstance().getMovementController().reset();
            this.path = Collections.emptyList();
            BlockPos ceiling = target.up();
            Vec3d hitVec = new Vec3d(target.getX() + 0.5, ceiling.getY(), target.getZ() + 0.5);
            NavRotationController rotation = NavigationManager.getInstance().getRotationController();
            rotation.setTarget(this.mc.player.getYaw(), -89.0F);
            rotation.update(25.0F);
            if (!(Math.abs(this.mc.player.getPitch() + 89.0F) > 4.0F) && this.actionDelay <= 0) {
               if (this.holdItem(item)) {
                  BlockHitResult hit = this.crosshair(ceiling, Direction.DOWN);
                  if (hit == null) {
                     new BlockHitResult(hitVec, Direction.DOWN, ceiling, false);
                     Vec3d eyes = this.mc.player.getEyePos();
                     BlockHitResult view = this.mc.world.raycast(new RaycastContext(eyes, eyes.add(0.0, 4.3, 0.0), ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
                     if (view.getType() != Type.BLOCK || !view.getBlockPos().equals(ceiling)) {
                        this.skipped.add(target);
                        return;
                     }

                     hit = view;
                  }

                  this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, hit);
                  this.mc.player.swingHand(Hand.MAIN_HAND);
                  this.actionDelay = 3;
               }
            }
         }
      }
   }

   private int snakeCompare(BlockPos a, BlockPos b) {
      if (a.getX() != b.getX()) {
         return Integer.compare(a.getX(), b.getX());
      }

      boolean forward = (a.getX() - this.minPos.getX()) % 2 == 0;
      return forward ? Integer.compare(a.getZ(), b.getZ()) : Integer.compare(b.getZ(), a.getZ());
   }

   private CreeperFarmTask.Placement slabPlacement(BlockPos pos) {
      BlockPos support = pos.down();
      Vec3d hitVec = new Vec3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
      return this.canSee(support, Direction.UP, hitVec) ? new CreeperFarmTask.Placement(support, Direction.UP, hitVec) : null;
   }

   private CreeperFarmTask.Placement trapdoorPlacement(BlockPos pos, boolean checkSight) {
      BlockPos above = pos.up();
      if (this.mc.world.getBlockState(above).isSideSolidFullSquare(this.mc.world, above, Direction.DOWN)) {
         Vec3d hitVec = new Vec3d(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
         if (!checkSight || this.canSee(above, Direction.DOWN, hitVec)) {
            return new CreeperFarmTask.Placement(above, Direction.DOWN, hitVec);
         }
      }

      for (Direction dir : Direction.Type.HORIZONTAL) {
         BlockPos n = pos.offset(dir);
         BlockState state = this.mc.world.getBlockState(n);
         boolean topTrapdoor = state.getBlock() instanceof TrapdoorBlock && state.get(TrapdoorBlock.HALF) == BlockHalf.TOP;
         if (topTrapdoor || state.isSideSolidFullSquare(this.mc.world, n, dir.getOpposite())) {
            Direction face = dir.getOpposite();
            Vec3d hitVec = new Vec3d(pos.getX() + 0.5 + dir.getOffsetX() * 0.5, pos.getY() + 0.9, pos.getZ() + 0.5 + dir.getOffsetZ() * 0.5);
            if (!checkSight || this.canSee(n, face, hitVec)) {
               return new CreeperFarmTask.Placement(n, face, hitVec);
            }
         }
      }

      return null;
   }

   private List<BlockPos> slabTargets() {
      List<BlockPos> list = new ArrayList<>();

      for (int x = this.minPos.getX(); x <= this.maxPos.getX(); x++) {
         for (int z = this.minPos.getZ(); z <= this.maxPos.getZ(); z++) {
            if ((x - this.minPos.getX()) % 3 == 0 && (z - this.minPos.getZ()) % 3 == 0) {
               BlockPos pos = new BlockPos(x, this.floorY, z);
               BlockState state = this.mc.world.getBlockState(pos);
               if (!(state.getBlock() instanceof SlabBlock) && state.isAir()) {
                  BlockPos below = pos.down();
                  if (this.mc.world.getBlockState(below).isSideSolidFullSquare(this.mc.world, below, Direction.UP)) {
                     list.add(pos);
                  }
               }
            }
         }
      }

      return list;
   }

   private List<BlockPos> trapdoorTargets() {
      List<BlockPos> list = new ArrayList<>();

      for (int x = this.minPos.getX(); x <= this.maxPos.getX(); x++) {
         for (int z = this.minPos.getZ(); z <= this.maxPos.getZ(); z++) {
            BlockPos pos = new BlockPos(x, this.floorY + 1, z);
            BlockState state = this.mc.world.getBlockState(pos);
            if (!(state.getBlock() instanceof TrapdoorBlock) && state.isAir()) {
               list.add(pos);
            }
         }
      }

      return list;
   }

   private boolean intersectsPlayer(BlockPos pos) {
      return this.mc.player.getBoundingBox().intersects(new Box(pos));
   }

   private void walkTo(BlockPos target, double radius, Runnable onFail) {
      this.walkedThisTick = true;
      NavMovementController movement = NavigationManager.getInstance().getMovementController();
      if (this.crawlTarget != null) {
         double dx = this.crawlTarget.x - this.mc.player.getX();
         double dz = this.crawlTarget.z - this.mc.player.getZ();
         if (!(Math.hypot(dx, dz) <= Math.max(0.6, radius - 0.5)) && ++this.crawlTicks <= 200) {
            this.turnTo(new Vec3d(this.crawlTarget.x, this.mc.player.getEyeY(), this.crawlTarget.z), 25.0F);
         } else {
            this.crawlTarget = null;
         }
      }

      if (this.underTrapdoor()) {
         if (movement.isActive()) {
            movement.reset();
         }

         this.path = Collections.emptyList();
         if (this.crawlTarget == null) {
            this.crawlTarget = Vec3d.ofBottomCenter(target);
            this.crawlTicks = 0;
            this.turnTo(new Vec3d(this.crawlTarget.x, this.mc.player.getEyeY(), this.crawlTarget.z), 25.0F);
         }
      } else {
         boolean needsPath = this.path.isEmpty() || !movement.isActive() || movement.isStuck();
         if (needsPath && this.recalculateCooldown <= 0) {
            this.recalculateCooldown = 10;
            this.goal = new GoalNear(target, radius);
            List<PathNode> newPath = PathFinder.findPath(this.mc.world, this.mc.player.getBlockPos(), this.goal);
            if (newPath != null && !newPath.isEmpty()) {
               this.path = newPath;
               this.pathFails = 0;
               this.crawlTarget = null;
               movement.setPath(newPath);
            } else {
               this.path = Collections.emptyList();
               movement.reset();
               if (this.crawlTarget == null) {
                  this.crawlTarget = Vec3d.ofBottomCenter(target);
                  this.crawlTicks = 0;
               }

               if (++this.pathFails >= 30) {
                  this.pathFails = 0;
                  this.crawlTarget = null;
                  onFail.run();
               }
            }
         }
      }
   }

   private boolean underTrapdoor() {
      BlockPos head = BlockPos.ofFloored(this.mc.player.getX(), this.mc.player.getY() + 1.0, this.mc.player.getZ());
      return !(this.mc.world.getBlockState(head).getBlock() instanceof TrapdoorBlock)
            && (
               !(this.mc.world.getBlockState(head.up()).getBlock() instanceof TrapdoorBlock)
                  || !(this.mc.player.getY() - Math.floor(this.mc.player.getY()) > 0.3)
            )
         ? this.nearTrapdoors()
         : true;
   }

   private boolean nearTrapdoors() {
      BlockPos feet = this.mc.player.getBlockPos();
      if (feet.getY() >= this.floorY - 1 && feet.getY() <= this.floorY + 1) {
         if (feet.getX() >= this.minPos.getX() - 1 && feet.getX() <= this.maxPos.getX() + 1) {
            if (feet.getZ() >= this.minPos.getZ() - 1 && feet.getZ() <= this.maxPos.getZ() + 1) {
               for (int dx = -2; dx <= 2; dx++) {
                  for (int dz = -2; dz <= 2; dz++) {
                     if (this.mc.world.getBlockState(new BlockPos(feet.getX() + dx, this.floorY + 1, feet.getZ() + dz)).getBlock() instanceof TrapdoorBlock) {
                        return true;
                     }
                  }
               }

               return false;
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

   private void turnTo(Vec3d point, float speed) {
      NavRotationController rotation = NavigationManager.getInstance().getRotationController();
      boolean wasActive = rotation.isActive();
      float oldYaw = rotation.getTargetYaw();
      rotation.lookAt(point);
      if (wasActive && Math.abs(MathHelper.wrapDegrees(rotation.getTargetYaw() - oldYaw)) > 30.0F) {
         float yaw = rotation.getTargetYaw();
         float pitch = rotation.getTargetPitch();
         rotation.reset();
         rotation.setTarget(yaw, pitch);
      }

      rotation.update(speed);
   }

   private boolean aim(Vec3d target) {
      NavRotationController rotation = NavigationManager.getInstance().getRotationController();
      this.turnTo(target, 30.0F);
      float yawDiff = Math.abs(MathHelper.wrapDegrees(rotation.getTargetYaw() - this.mc.player.getYaw()));
      float pitchDiff = Math.abs(rotation.getTargetPitch() - this.mc.player.getPitch());
      return yawDiff < 4.0F && pitchDiff < 4.0F;
   }

   private boolean holdItem(Predicate<ItemStack> item) {
      PlayerInventory inv = this.mc.player.getInventory();
      if (item.test(inv.getStack(inv.getSelectedSlot()))) {
         return true;
      }

      for (int i = 0; i < 9; i++) {
         if (item.test(inv.getStack(i))) {
            NavInventory.selectHotbarSlot(i);
            this.actionDelay = 2;
            return false;
         }
      }

      for (int i = 9; i < 36; i++) {
         if (item.test(inv.getStack(i))) {
            int slot = this.freeHotbarSlot();
            this.mc.interactionManager.clickSlot(this.mc.player.playerScreenHandler.syncId, i, slot, SlotActionType.SWAP, this.mc.player);
            NavInventory.selectHotbarSlot(slot);
            this.actionDelay = 3;
            return false;
         }
      }

      return false;
   }

   private int freeHotbarSlot() {
      PlayerInventory inv = this.mc.player.getInventory();

      for (int i = 8; i >= 0; i--) {
         if (inv.getStack(i).isEmpty()) {
            return i;
         }
      }

      for (int i = 8; i >= 0; i--) {
         if (!this.isTool(inv.getStack(i))) {
            return i;
         }
      }

      return 8;
   }

   private boolean isTool(ItemStack stack) {
      String path = Registries.ITEM.getId(stack.getItem()).getPath();
      return path.endsWith("_sword")
         || path.endsWith("_axe")
         || path.endsWith("_pickaxe")
         || path.endsWith("_shovel")
         || path.equals("bow")
         || path.equals("crossbow")
         || path.equals("trident")
         || path.equals("mace")
         || path.equals("totem_of_undying")
         || stack.contains(DataComponentTypes.FOOD);
   }

   private int freeSlots() {
      int free = 0;

      for (int i = 0; i < 36; i++) {
         if (this.mc.player.getInventory().getStack(i).isEmpty()) {
            free++;
         }
      }

      return free;
   }

   private boolean dropJunk() {
      PlayerInventory inv = this.mc.player.getInventory();
      int keptFiller = 0;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = inv.getStack(i);
         if (!stack.isEmpty()
            && !this.isTool(stack)
            && !this.isSlab(stack)
            && !this.isTrapdoor(stack)
            && !(stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof BlockEntityProvider)) {
            if (!this.isFiller(stack) || keptFiller >= 1) {
               int menuSlot = i < 9 ? 36 + i : i;
               this.mc.interactionManager.clickSlot(this.mc.player.playerScreenHandler.syncId, menuSlot, 1, SlotActionType.THROW, this.mc.player);
               return true;
            }

            keptFiller++;
         }
      }

      return false;
   }

   private List<BlockPos> findChests() {
      Set<BlockPos> found = new HashSet<>();
      if (this.chest1 == null && this.chest2 == null) {
         BlockPos player = this.mc.player.getBlockPos();
         this.scanChests(found, player.add(-24, -8, -24), player.add(24, 8, 24));
         BlockPos farm = new BlockPos((this.minPos.getX() + this.maxPos.getX()) / 2, this.floorY, (this.minPos.getZ() + this.maxPos.getZ()) / 2);
         this.scanChests(found, farm.add(-24, -8, -24), farm.add(24, 8, 24));
      } else {
         BlockPos a = this.chest1 != null ? this.chest1 : this.chest2;
         BlockPos b = this.chest2 != null ? this.chest2 : this.chest1;
         this.scanChests(found, BlockPos.min(a, b).add(-2, -2, -2), BlockPos.max(a, b).add(2, 2, 2));
      }

      if (found.isEmpty()) {
         NavigationManager.getInstance().printMessage("§cСундуки не найдены. Укажи их: §f.autobuild chest1 §7/ §f.autobuild chest2");
      }

      return new ArrayList<>(found);
   }

   private void scanChests(Set<BlockPos> out, BlockPos from, BlockPos to) {
      for (BlockPos pos : BlockPos.iterate(from, to)) {
         net.minecraft.block.Block block = this.mc.world.getBlockState(pos).getBlock();
         if (block instanceof ChestBlock || block instanceof BarrelBlock) {
            out.add(pos.toImmutable());
         }
      }
   }

   private BlockPos nearestChest() {
      Vec3d eyes = this.mc.player.getEyePos();
      BlockPos best = null;
      double bestDist = Double.MAX_VALUE;

      for (BlockPos pos : this.chests) {
         if (!this.visitedChests.contains(pos)) {
            double d = eyes.squaredDistanceTo(Vec3d.ofCenter(pos));
            if (d < bestDist) {
               bestDist = d;
               best = pos;
            }
         }
      }

      return best;
   }

   private void closeContainer() {
      if (this.mc.player != null && this.mc.player.currentScreenHandler != this.mc.player.playerScreenHandler) {
         this.mc.player.closeHandledScreen();
      }
   }

   private boolean hasItem(Predicate<ItemStack> item) {
      return this.countItems(item) > 0;
   }

   private int countItems(Predicate<ItemStack> item) {
      if (this.mc.player == null) {
         return 0;
      }

      int count = 0;

      for (int i = 0; i < 36; i++) {
         ItemStack stack = this.mc.player.getInventory().getStack(i);
         if (!stack.isEmpty() && item.test(stack)) {
            count += stack.getCount();
         }
      }

      return count;
   }

   private boolean isPickaxe(ItemStack stack) {
      return Registries.ITEM.getId(stack.getItem()).getPath().endsWith("_pickaxe");
   }

   private boolean isSlab(ItemStack stack) {
      return stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof SlabBlock;
   }

   private boolean isTrapdoor(ItemStack stack) {
      return stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof TrapdoorBlock;
   }

   private String stageName() {
      return switch (this.stage) {
         case LOOT_PICKAXE -> "ищу кирку в сундуках";
         case MINE -> "раскапываю область";
         case FILL -> "застраиваю пустоты в полу и потолке";
         case LOOT_TRAPDOORS -> "беру люки из сундуков";
         case TRAPDOORS -> "ставлю люки на потолок";
         case LOOT_SLABS -> "беру плиты из сундуков";
         case SLABS -> "ставлю плиты";
         case DONE -> "готово";
      };
   }

   @Override
   public void onMoveInput(NavMoveInput event) {
      if (this.creeperMove != 0) {
         event.setForward(this.creeperMove);
         event.setStrafe(0.0F);
         event.setSprint(this.creeperMove > 0);
         event.setSneak(false);
         event.setJump(false);
      } else if (this.unstickTicks > 0) {
         event.setForward(-1.0F);
         event.setStrafe(this.unstickStrafe);
         event.setSprint(false);
         event.setSneak(false);
         event.setJump(false);
      } else if ((this.stage == CreeperFarmTask.Stage.TRAPDOORS || this.stage == CreeperFarmTask.Stage.SLABS) && this.rowWalking) {
         float forward = keyInput(this.rowMoveForward);
         float strafe = keyInput(this.rowStrafe);
         event.setForward(forward);
         event.setStrafe(strafe);
         if (this.stage == CreeperFarmTask.Stage.TRAPDOORS) {
            event.setSprint(false);
            event.setJump(false);
            event.setSneak(false);
         } else {
            event.setSprint(false);
            event.setJump(false);
            event.setSneak(false);
         }
      } else if (this.stage == CreeperFarmTask.Stage.TRAPDOORS && this.wantSneak) {
         event.setForward(0.0F);
         event.setStrafe(0.0F);
         event.setSprint(false);
         event.setJump(false);
         event.setSneak(true);
      } else if (this.stage == CreeperFarmTask.Stage.FILL && this.shaftColumn != null && this.shaftPhase > 0) {
         event.setForward(0.0F);
         event.setStrafe(0.0F);
         event.setSprint(false);
         event.setJump(this.pillarJump);
      } else if (this.stage == CreeperFarmTask.Stage.MINE && this.runForward && this.mc.player != null) {
         event.setForward(1.0F);
         event.setStrafe(0.0F);
         event.setSprint(true);
      } else if (this.mc.player != null) {
         NavMovementController nav = NavigationManager.getInstance().getMovementController();
         if (this.crawlTarget != null && !nav.isActive()) {
            event.setForward(1.0F);
            event.setStrafe(0.0F);
            event.setSprint(false);
            event.setSneak(true);
            event.setJump(this.mc.player.horizontalCollision && !this.underTrapdoor());
         } else if (!this.underTrapdoor()) {
            if (BUNNY_HOP) {
               NavMovementController movement = NavigationManager.getInstance().getMovementController();
               if (movement.isActive() && !movement.isPlayerClimbing() && !movement.isPlayerOnOrNearStairs()) {
                  if (this.mc.player.isOnGround() && !this.mc.player.isTouchingWater()) {
                     if (!(this.goal instanceof GoalNear near && Math.sqrt(this.mc.player.getBlockPos().getSquaredDistance(near.getTarget())) < 3.5)) {
                        event.setJump(true);
                        event.setSprint(true);
                     }
                  }
               }
            }
         } else {
            boolean moving = nav.isActive() && this.stage != CreeperFarmTask.Stage.SLABS && this.stage != CreeperFarmTask.Stage.LOOT_SLABS;
            event.setJump(moving);
            event.setSprint(moving);
         }
      }
   }

   private static float keyInput(float value) {
      return Math.abs(value) < 0.25F ? 0.0F : Math.signum(value);
   }

   @Override
   public void afterMoveInput(NavMoveInput event) {
      if (this.mc.player != null && this.mc.world != null && this.creeperMove == 0) {
         if (this.stage != CreeperFarmTask.Stage.FILL || this.shaftColumn == null || this.shaftPhase <= 0) {
            if (this.stage != CreeperFarmTask.Stage.TRAPDOORS || !this.rowWalking) {
               if (this.underTrapdoor()) {
                  event.setJump(false);
                  event.setSprint(false);
                  event.setSneak(true);
                  this.mc.player.setSprinting(false);
               }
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
      this.stopMining();
      NavigationManager.getInstance().getMovementController().reset();
      this.closeContainer();
   }

   @Override
   public String getName() {
      return "CreeperFarm ["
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
      return this.stage == CreeperFarmTask.Stage.MINE && this.miningTarget != null
         ? "Копает " + this.miningTarget.getX() + ", " + this.miningTarget.getY() + ", " + this.miningTarget.getZ()
         : this.stageName();
   }

   @Override
   public NavGoal getGoal() {
      return this.goal;
   }

   @Override
   public List<PathNode> getPath() {
      return this.path;
   }

   private record Placement(BlockPos support, Direction face, Vec3d hitVec) {
   }

   private enum Stage {
      LOOT_PICKAXE,
      MINE,
      FILL,
      LOOT_TRAPDOORS,
      TRAPDOORS,
      LOOT_SLABS,
      SLABS,
      DONE;
   }
}
