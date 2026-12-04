package ru.recoin.common.navigation.tasks;

import ru.recoin.common.navigation.NavMoveInput;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.NavMovementController;
import ru.recoin.common.navigation.control.NavRotationController;
import ru.recoin.common.navigation.pathfinding.NavGoal;
import ru.recoin.common.navigation.pathfinding.PathFinder;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.pathfinding.goals.GoalNear;
import ru.recoin.common.navigation.schematic.LitematicSchematic;
import ru.recoin.common.navigation.control.NavInventory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.Hand;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.ShapeType;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.util.BlockRotation;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.HitResult.Type;

public class SchematicBuildTask implements NavTask {
   private static final int BREAK_TIMEOUT = 200;
   private static final int PLACE_TIMEOUT = 40;
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private final LitematicSchematic schematic;
   private final BlockPos origin;
   private final Map<BlockPos, BlockState> targets;
   private final Set<BlockPos> skipped = new HashSet<>();
   private List<PathNode> path = Collections.emptyList();
   private NavGoal goal;
   private BlockPos walkTarget;
   private BlockPos breakTarget;
   private int breakTicks;
   private BlockPos placeTarget;
   private int placeTicks;
   private int actionDelay;
   private int recalculateCooldown;
   private int pathFails;
   private int skipResets;
   private int remaining;
   private boolean finished;
   private String status = "Старт";

   public SchematicBuildTask(LitematicSchematic schematic, BlockPos origin, BlockRotation rotation) {
      this.schematic = schematic;
      this.origin = origin;
      this.targets = new LinkedHashMap<>(schematic.place(origin, rotation));
   }

   @Override
   public void onStart() {
      this.finished = false;
      NavigationManager.getInstance().getMovementController().reset();
      NavigationManager.getInstance().printMessage("§7Schematic: §f" + this.schematic.getName() + " §7(" + this.targets.size() + " блоков)");
   }

   private double reach() {
      return 4.3;
   }

   private boolean replaceWrong() {
      return false;
   }

   private int placeDelay() {
      return 2;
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

         if (NavigationManager.isEatingBusy()) {
            this.stopBreaking();
            NavigationManager.getInstance().getMovementController().reset();
         } else if (this.breakTarget != null) {
            this.tickBreak();
         } else {
            List<BlockPos> todo = new ArrayList<>();
            List<BlockPos> wrong = new ArrayList<>();

            for (Entry<BlockPos, BlockState> e : this.targets.entrySet()) {
               BlockPos pos = e.getKey();
               if (this.mc.world.isPosLoaded(pos)) {
                  BlockState current = this.mc.world.getBlockState(pos);
                  if (!this.matches(current, e.getValue()) && !this.skipped.contains(pos)) {
                     if (!current.isReplaceable()) {
                        if (this.replaceWrong()) {
                           wrong.add(pos);
                        }
                     } else {
                        todo.add(pos);
                     }
                  }
               }
            }

            this.remaining = todo.size() + wrong.size();
            if (!todo.isEmpty() || !wrong.isEmpty()) {
               Vec3d eyes = this.mc.player.getEyePos();
               double reach = this.reach();
               double reachSq = reach * reach;

               for (BlockPos pos : wrong) {
                  if (!(eyes.squaredDistanceTo(Vec3d.ofCenter(pos)) > reachSq)) {
                     this.breakTarget = pos;
                     this.breakTicks = 0;
                     this.status = "Ломает " + format(pos);
                     return;
                  }
               }

               List<BlockPos> placeable = new ArrayList<>();
               Set<Item> missing = new HashSet<>();

               for (BlockPos pos : todo) {
                  Item item = this.targets.get(pos).getBlock().asItem();
                  if (!this.hasItem(item)) {
                     missing.add(item);
                  } else {
                     placeable.add(pos);
                  }
               }

               if (placeable.isEmpty() && wrong.isEmpty()) {
                  StringBuilder sb = new StringBuilder();

                  for (Item item : missing) {
                     if (sb.length() > 0) {
                        sb.append(", ");
                     }

                     sb.append(item.getName(item.getDefaultStack()).getString());
                     if (sb.length() > 200) {
                        break;
                     }
                  }

                  NavigationManager.getInstance().printMessage("§cНе хватает блоков: §f" + sb);
                  this.finish();
               } else {
                  int minY = Integer.MAX_VALUE;

                  for (BlockPos pos : placeable) {
                     minY = Math.min(minY, pos.getY());
                  }

                  int layer = minY;
                  BlockPos best = null;
                  SchematicBuildTask.Placement bestPlacement = null;
                  double bestDist = Double.MAX_VALUE;

                  for (BlockPos pos : placeable) {
                     if (pos.getY() <= layer + 1) {
                        double dist = eyes.squaredDistanceTo(Vec3d.ofCenter(pos));
                        if (!(dist > reachSq) && !(dist >= bestDist) && !this.intersectsPlayer(pos)) {
                           SchematicBuildTask.Placement placement = this.findPlacement(pos);
                           if (placement != null) {
                              best = pos;
                              bestPlacement = placement;
                              bestDist = dist;
                           }
                        }
                     }
                  }

                  if (best != null) {
                     NavigationManager.getInstance().getMovementController().reset();
                     this.path = Collections.emptyList();
                     this.walkTarget = null;
                     this.status = "Ставит " + format(best);
                     if (!best.equals(this.placeTarget)) {
                        this.placeTarget = best;
                        this.placeTicks = 0;
                     }

                     if (++this.placeTicks > 40) {
                        this.skipped.add(best);
                        this.placeTarget = null;
                     } else if (this.aim(bestPlacement.hitVec()) && this.actionDelay <= 0) {
                        Item item = this.targets.get(best).getBlock().asItem();
                        if (this.holdItem(item)) {
                           BlockHitResult hit = new BlockHitResult(bestPlacement.hitVec(), bestPlacement.face(), bestPlacement.support(), false);
                           this.mc.interactionManager.interactBlock(this.mc.player, Hand.MAIN_HAND, hit);
                           this.mc.player.swingHand(Hand.MAIN_HAND);
                           this.actionDelay = this.placeDelay();
                        }
                     }
                  } else {
                     List<BlockPos> candidates = new ArrayList<>(placeable);
                     candidates.addAll(wrong);
                     candidates.sort(Comparator.comparingInt(Vec3i::getY).thenComparingDouble(px -> this.mc.player.squaredDistanceTo(Vec3d.ofCenter(px))));
                     BlockPos dest = null;

                     for (BlockPos p : candidates) {
                        if (this.findPlacement(p) != null || wrong.contains(p)) {
                           dest = p;
                           break;
                        }
                     }

                     if (dest == null) {
                        dest = candidates.get(0);
                     }

                     BlockPos d = dest;
                     this.status = "Идёт к " + format(d);
                     this.walkTo(d, Math.max(1.5, reach - 1.5), () -> this.skipped.add(d));
                  }
               }
            } else if (!this.skipped.isEmpty() && this.skipResets < 3) {
               this.skipResets++;
               this.skipped.clear();
            } else {
               this.finish();
            }
         }
      }
   }

   private void tickBreak() {
      BlockState current = this.mc.world.getBlockState(this.breakTarget);
      if (!current.isReplaceable() && !this.matches(current, this.targets.get(this.breakTarget))) {
         if (++this.breakTicks <= 200
            && !(this.mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(this.breakTarget)) > this.reach() * this.reach() + 1.0)) {
            NavigationManager.getInstance().getMovementController().reset();
            this.path = Collections.emptyList();
            if (this.aim(Vec3d.ofCenter(this.breakTarget))) {
               if (!this.equipBestTool(current)) {
                  Direction face = Direction.UP;
                  Vec3d eyes = this.mc.player.getEyePos();
                  Vec3d end = eyes.add(this.mc.player.getRotationVec(1.0F).multiply(this.reach() + 1.0));
                  BlockHitResult view = this.mc.world.raycast(new RaycastContext(eyes, end, ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player));
                  if (view.getType() == Type.BLOCK && view.getBlockPos().equals(this.breakTarget)) {
                     face = view.getSide();
                  }

                  this.mc.interactionManager.updateBlockBreakingProgress(this.breakTarget, face);
                  this.mc.player.swingHand(Hand.MAIN_HAND);
               }
            }
         } else {
            this.skipped.add(this.breakTarget);
            this.stopBreaking();
         }
      } else {
         this.stopBreaking();
      }
   }

   private void stopBreaking() {
      if (this.breakTarget != null && this.mc.interactionManager != null) {
         this.mc.interactionManager.cancelBlockBreaking();
      }

      this.breakTarget = null;
      this.breakTicks = 0;
   }

   private boolean matches(BlockState current, BlockState desired) {
      return desired == null ? true : current.getBlock() == desired.getBlock();
   }

   private SchematicBuildTask.Placement findPlacement(BlockPos pos) {
      Vec3d eyes = this.mc.player.getEyePos();
      SchematicBuildTask.Placement best = null;
      double bestDist = Double.MAX_VALUE;

      for (Direction dir : Direction.values()) {
         BlockPos support = pos.offset(dir);
         BlockState state = this.mc.world.getBlockState(support);
         if (!state.isReplaceable() && !state.getCollisionShape(this.mc.world, support).isEmpty()) {
            Direction face = dir.getOpposite();
            Vec3d hitVec = Vec3d.ofCenter(support).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
            double dist = eyes.squaredDistanceTo(hitVec);
            if (dist < bestDist) {
               bestDist = dist;
               best = new SchematicBuildTask.Placement(support.toImmutable(), face, hitVec);
            }
         }
      }

      return best;
   }

   private boolean intersectsPlayer(BlockPos pos) {
      return this.mc.player.getBoundingBox().intersects(new Box(pos));
   }

   private void walkTo(BlockPos target, double radius, Runnable onFail) {
      NavMovementController movement = NavigationManager.getInstance().getMovementController();
      if (!target.equals(this.walkTarget)) {
         this.walkTarget = target;
         this.path = Collections.emptyList();
         this.pathFails = 0;
      }

      boolean needsPath = this.path.isEmpty() || !movement.isActive() || movement.isStuck();
      if (needsPath && this.recalculateCooldown <= 0) {
         this.recalculateCooldown = 10;
         this.goal = new GoalNear(target, radius);
         List<PathNode> newPath = PathFinder.findPath(this.mc.world, this.mc.player.getBlockPos(), this.goal);
         if (newPath != null && !newPath.isEmpty()) {
            this.path = newPath;
            this.pathFails = 0;
            movement.setPath(newPath);
         } else {
            this.path = Collections.emptyList();
            movement.reset();
            if (++this.pathFails >= 5) {
               this.pathFails = 0;
               this.walkTarget = null;
               onFail.run();
            }
         }
      }
   }

   private void turnTo(Vec3d point, float speed) {
      NavRotationController rotation = NavigationManager.getInstance().getRotationController();
      rotation.lookAt(point);
      rotation.update(speed);
   }

   private boolean aim(Vec3d target) {
      NavRotationController rotation = NavigationManager.getInstance().getRotationController();
      this.turnTo(target, 30.0F);
      float yawDiff = Math.abs(MathHelper.wrapDegrees(rotation.getTargetYaw() - this.mc.player.getYaw()));
      float pitchDiff = Math.abs(rotation.getTargetPitch() - this.mc.player.getPitch());
      return yawDiff < 4.0F && pitchDiff < 4.0F;
   }

   private boolean isItem(ItemStack stack, Item item) {
      return !stack.isEmpty() && stack.getItem() == item && stack.getItem() instanceof BlockItem;
   }

   private boolean hasItem(Item item) {
      PlayerInventory inv = this.mc.player.getInventory();

      for (int i = 0; i < 36; i++) {
         if (this.isItem(inv.getStack(i), item)) {
            return true;
         }
      }

      return false;
   }

   private boolean holdItem(Item item) {
      PlayerInventory inv = this.mc.player.getInventory();
      if (this.isItem(inv.getStack(inv.getSelectedSlot()), item)) {
         return true;
      }

      for (int i = 0; i < 9; i++) {
         if (this.isItem(inv.getStack(i), item)) {
            NavInventory.selectHotbarSlot(i);
            this.actionDelay = 2;
            return false;
         }
      }

      for (int i = 9; i < 36; i++) {
         if (this.isItem(inv.getStack(i), item)) {
            int slot = inv.getSelectedSlot();
            this.mc.interactionManager.clickSlot(this.mc.player.playerScreenHandler.syncId, i, slot, SlotActionType.SWAP, this.mc.player);
            this.actionDelay = 3;
            return false;
         }
      }

      return false;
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

      if (bestSlot != -1 && inv.getSelectedSlot() != bestSlot) {
         NavInventory.selectHotbarSlot(bestSlot);
         return true;
      } else {
         return false;
      }
   }

   private void finish() {
      this.finished = true;
      this.stopBreaking();
      NavigationManager.getInstance().getMovementController().reset();
      int left = 0;

      for (Entry<BlockPos, BlockState> e : this.targets.entrySet()) {
         if (this.mc.world.isPosLoaded(e.getKey()) && !this.matches(this.mc.world.getBlockState(e.getKey()), e.getValue())) {
            left++;
         }
      }

      if (left == 0) {
         NavigationManager.getInstance().printMessage("§aСхематика §f" + this.schematic.getName() + " §aпостроена!");
      } else {
         NavigationManager.getInstance().printMessage("§eСтройка остановлена, осталось блоков: §f" + left);
      }
   }

   private static String format(BlockPos pos) {
      return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
   }

   public Map<BlockPos, BlockState> getTargets() {
      return this.targets;
   }

   public BlockPos getOrigin() {
      return this.origin;
   }

   @Override
   public void onMoveInput(NavMoveInput event) {
      if (this.mc.player != null) {
         if (this.breakTarget != null || this.placeTarget != null && this.walkTarget == null) {
            event.setSprint(false);
            event.setJump(false);
         }
      }
   }

   @Override
   public boolean isFinished() {
      return this.finished;
   }

   @Override
   public void onStop() {
      this.stopBreaking();
      NavigationManager.getInstance().getMovementController().reset();
   }

   @Override
   public String getName() {
      return "Schematic [" + this.schematic.getName() + " @ " + format(this.origin) + "]";
   }

   @Override
   public String getStatus() {
      return this.status + " §7(осталось " + this.remaining + ")";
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
}
