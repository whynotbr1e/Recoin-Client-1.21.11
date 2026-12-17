package ru.recoin.implement.features.modules.misc;

import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.event.EventHandler;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.mining.*;
import ru.recoin.implement.screens.menu.TelegramEventsService;
import ru.recoin.implement.screens.menu.TelegramEventsService.Mine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.util.Formatting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.util.Hand;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.text.Text;
import net.minecraft.world.World;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.scoreboard.ScoreboardObjective;

public class AutoMine extends Module {
   private final MineNavigator navigator = new MineNavigator();
   private static AutoMine instance() { return MiningServerContext.module(AutoMine.class); }
   MultiSelectSetting selectedOres;
   TextSetting saveAnarchy;
   BooleanSetting digAll;
   BooleanSetting eliteOnly;
   ValueSetting maxCooldown;
   BooleanSetting autoSell;
   MultiSelectSetting sellOres;
   BooleanSetting useSpeedPotion;
   private final TelegramEventsService bridge = TelegramEventsService.getInstance();

   private final MiningStopwatch bridgeNoticeStopwatch = new MiningStopwatch();
   final MiningStopwatch junkDropStopwatch = new MiningStopwatch();
   final MiningStopwatch repairStopwatch = new MiningStopwatch();
   final MiningStopwatch repairUseStopwatch = new MiningStopwatch();
   int repairBuyAttempts;
   int repairBottlesUsed;
   int repairDurabilityAtStart;
   boolean repairPickaxeInOffhand;
   boolean repairHadSphereInOffhand;
   boolean repairTeleportedToBase;
   boolean repairBaseArrived;
   boolean repairReturning;
   boolean repairReturnArrived;
   boolean repairTookFromChest;
   String repairReturnAnarchy = "";
   BlockPos repairChest;
   int repairChestOpenAttempts;
   boolean repairDisabled;

   final MiningStopwatch buyerStopwatch = new MiningStopwatch();
   final MiningStopwatch buyerTotalStopwatch = new MiningStopwatch();
   boolean buyerConfiguredForVisit;
   boolean buyerInSubmenu;
   boolean buyerTryingGems;
   int buyerOpenAttempts;
   final Set<BuyerOre> buyerToggledItems = EnumSet.noneOf(BuyerOre.class);
   final Map<BuyerOre, Integer> buyerClickCounts = new HashMap<>();

   boolean drinkingSpeed;
   long speedStartedMillis;
   int speedHotbarSlot = -1;
   int speedSwappedFromSlot = -1;
   int speedPreviousSlot = -1;
   public static final int MINE_MIN_X = MineBounds.MIN_X;
   public static final int MINE_MAX_X = MineBounds.MAX_X;
   public static final int MINE_MIN_Y = MineBounds.MIN_Y;
   public static final int MINE_MAX_Y = MineBounds.MAX_Y;
   public static final int MINE_MIN_Z = MineBounds.MIN_Z;
   public static final int MINE_MAX_Z = MineBounds.MAX_Z;
   private static final BlockPos MINE_CENTER = new BlockPos(MineBounds.CENTER_X, MineBounds.CENTER_Y, MineBounds.CENTER_Z);
   static final long кI = 2000L;
   static final Pattern resetCountdownPattern = Pattern.compile(AutoMine.COUNTDOWN_REGEX);
   AutoMine.State phase;
   private Mine selectedReset;
   private final Map<BlockPos, Block> beforeReset = new HashMap<>();
   private boolean resetConfirmed;
   private MineEntrance entrance;
   private int skippedEntrances;
   private int warpAttempts;
   private final MiningStopwatch descentWatch = new MiningStopwatch();
   private final MiningStopwatch resetScanWatch = new MiningStopwatch();
   MiningHumanBehavior humanBehavior;
   MiningStopwatch scanStopwatch;
   MiningStopwatch statusLogStopwatch;
   MiningStopwatch mineWarpStopwatch;
   MiningStopwatch anarchySwitchStopwatch;
   MiningStopwatch armorStandCountStopwatch;
   public String currentAnarchy;
   final Map<String, Long> resetTimesByAnarchy;
   String earliestResetAnarchy;
   AutoMine.Ore ore;
   boolean selectedOreAvailable;
   int initialDiamondOres = -1;
   boolean finishingMine;
   boolean droppingJunkBatch;
   boolean skipWarp;
   BlockPos pathGoal;
   BlockPos pickupTarget;
   private final Map<Object, Map<String, Set<BlockPos>>> blacklistsByOwner;
   private final Map<Object, Map<String, Long>> blacklistResetTimesByOwner;
   boolean savingResources;
   boolean saveAnarchyArrived;
   boolean returningFromSave;
   boolean returnAnarchyArrived;
   BlockPos saveChest;
   BlockPos transitionOrigin;
   BlockPos stableArrivalPosition;
   String transitionDimension;
   String returnAnarchy;
   int resourcesBeforeDeposit;
   int chestOpenAttempts;
   MiningStopwatch saveAnarchyStopwatch;
   MiningStopwatch chestOpenStopwatch;
   MiningStopwatch depositStopwatch;
   MiningStopwatch saveReturnStopwatch;
   boolean eating;
   int eatingHotbarSlot;
   long eatingStartedMillis;
   static final int цп = 2;
   MiningStopwatch foodSwapStopwatch;
   private static long savedUnusedMillis = 0L;
   MiningStopwatch movementStopwatch;
   MiningStopwatch stuckWarpStopwatch;
   BlockPos lastMovementPosition;
   boolean waitingForStuckWarp;
   int stuckInMineRetries;
   MiningStopwatch blockedOreStopwatch;
   MiningStopwatch blockedOreScanStopwatch;
   BlockPos blockedOreTarget;
   MiningStopwatch stalledPathCancelStopwatch;
   private static final long кц = 20000L;
   MiningStopwatch pickaxeUseStopwatch;
   long pickaxeUseDelayMillis;
   private static final Set<Object> ownersRestrictingMineBounds = ConcurrentHashMap.newKeySet();
   MiningStopwatch unusedStopwatch;
   int anarchySwitchAttempts;
   private static final long ко = 8000L;
   private static final String MODULE_NAME = "AutoMine";
   private static final String MODULE_DESCRIPTION = "Баритон на шахту";
   private static final String ORES_LABEL = "Что копать";
   private static final String DEBRIS_LABEL = "Обломки";
   private static final String DIAMONDS_LABEL = "Алмазы";
   private static final String GOLD_LABEL = "Золото";
   private static final String LAPIS_LABEL = "Лазурит";
   private static final String REDSTONE_LABEL = "Редстоун";
   private static final String IRON_LABEL = "Железо";
   private static final String COAL_LABEL = "Уголь";
   private static final String SAVE_ANARCHY_LABEL = "Анка сейва";
   private static final String SAVE_ANARCHY_DEFAULT = "/an509";
   private static final String BULLDOZER_PICKAXE_MESSAGE = "Нужна кирка с бульдозером — положите её в инвентарь";
   private static final String ERIDA_SPHERE_MESSAGE = "Обязательно: возьмите в левую руку Сферу Эрида";
   private static final String BULLDOZER_CUSTOM_DATA_TOKEN = "бульдозер";
   private static final String BULLDOZER_DISPLAY_TOKEN = "бульдозер";
   private static final String XRAY_INCOMPATIBLE_MESSAGE = "Сначала выключите XrayBaritone — модули несовместимы";
   private static final String PICKAXE_RECOMMENDATION_MESSAGE = "\n\nЛучше всего использовать кирку с зачарованиями - Удача 5, Эффективность 5,Починка,Прочность 5(Или зачары выше)\n";
   private static final double STALLED_PATH_CANCEL_INTERVAL_MILLIS = 1000.0;
   private static final String STALLED_PATH_TRACE_CHANNEL = "mine";
   private static final double STUCK_WARP_WAIT_MILLIS = 7000.0;
   private static final double MOVEMENT_THRESHOLD = 2.0;
   private static final double STUCK_MOVE_TIMEOUT_MILLIS = 7500.0;
   private static final String STUCK_WARP_COMMAND = "/warp mine";
   private static final double BLOCKED_ORE_TIMEOUT_MILLIS = 20000.0;
   private static final double BLOCKED_ORE_SCAN_INTERVAL_MILLIS = 1000.0;
   private static final double INITIAL_BLOCKED_ORE_DISTANCE_SQUARED = Double.MAX_VALUE;
   private static final long PICKAXE_USE_MIN_DELAY_MILLIS = 2000L;
   private static final double PICKAXE_USE_RANDOM_DELAY_RANGE_MILLIS = 13000.0;
   private static final double SMOOTH_LOOK_SPEED = 0.85;
   private static final String STATUS_NO_DATA = "нет данных";
   private static final String STATUS_SCAN = "скан";
   private static final String STATUS_MINING = "копает";
   private static final String STATUS_PICKUP = "подбирает";
   private static final String STATUS_TRANSITION = "переход";
   private static final String STATUS_SAVE_RESOURCES = "сейв ресов";
   private static final String GUARD_CONTEXT = "Шахта";
   private static final double SCAN_INTERVAL_MILLIS = 1000.0;
   private static final String BREAK_TRACE_CHANNEL = "mine";
   private static final String LOOKING_AROUND_SUFFIX = ", осматриваюсь";
   private static final double STATUS_TRACE_INTERVAL_MILLIS = 2000.0;
   private static final String STATUS_TRACE_CHANNEL = "mine";
   private static final String UNKNOWN_ANARCHY_LABEL = "?";
   private static final String NO_TARGET_ANARCHY_LABEL = "нет";
   private static final long STATUS_SECONDS_DIVISOR = 1000L;
   private static final String NO_ORE_LABEL = "нет";
   private static final String NO_PICKUP_LABEL = "нет";
   private static final double YAW_OFFSET_DEGREES = 90.0;
   private static final String ANARCHY_OBJECTIVE_TOKEN = "Анархия-";
   private static final String ANARCHY_SPLIT_TOKEN = "Анархия-";
   private static final String ANARCHY_NON_DIGITS_REGEX = "\\D+";
   private static final long BLACKLIST_RESET_THRESHOLD_MILLIS = 5000L;
   private static final double ARMOR_STAND_COUNT_INTERVAL_MILLIS = 1000.0;
   private static final long SECONDS_PER_MINUTE = 60L;
   private static final long MILLIS_PER_SECOND = 1000L;
   private static final double PICKUP_TARGET_SEARCH_RADIUS = 1.5;
   private static final double INITIAL_PICKUP_DISTANCE_SQUARED = Double.MAX_VALUE;
   private static final double PICKUP_SCAN_RADIUS = 2.0;
   private static final double PICKUP_NEAR_X_THRESHOLD = 0.3;
   private static final double PICKUP_NEAR_Z_THRESHOLD = 0.3;
   private static final double PICKUP_NEAR_Y_THRESHOLD = 0.3;
   private static final double MAX_PICKUP_DISTANCE_SQUARED = 4.0;
   private static final int MAX_MINE_COUNT = Integer.MAX_VALUE;
   private static final double WARP_INTERVAL_MILLIS = 6000.0;
   private static final String WARP_COMMAND = "/warp mine";
   private static final long ENTRY_SWITCH_RANDOM_BASE_MILLIS = 1300L;
   private static final long ENTRY_SWITCH_RANDOM_RANGE_MILLIS = 800L;
   private static final double ENTRY_SWITCH_INTERVAL_MILLIS = 1000.0;
   private static final String ENTRY_TRACE_CHANNEL = "mine";
   private static final String ARRIVAL_ACTION_KEY = "arrive";
   private static final long ARRIVAL_ACTION_MIN_MILLIS = 120L;
   private static final long ARRIVAL_ACTION_MAX_MILLIS = 450L;
   private static final double ARRIVAL_ACTION_PROBABILITY = 0.3;
   private static final long ARRIVAL_ACTION_COOLDOWN_MILLIS = 1100L;
   private static final float MIN_BREAK_HEALTH = 14.0F;
   private static final double OTHER_PLAYER_BREAK_DISTANCE_SQUARED = 256.0;
   private static final String COMMAND_PREFIX = "/";
   private static final float LOW_HEALTH_FOOD_THRESHOLD = 15.0F;
   private static final long EAT_TIMEOUT_MILLIS = 8000L;
   private static final double FOOD_SWAP_MOVEMENT_THRESHOLD = 0.02;
   private static final long FOOD_SWAP_WAIT_MILLIS = 600L;
   private static final double FOOD_SWAP_INTERVAL_MILLIS = 80.0;
   private static final String SAVE_ANARCHY_STRIP_REGEX = "\\D";
   private static final double SAVE_ARRIVAL_DISTANCE_THRESHOLD = 32.0;
   private static final long SAVE_SWITCH_RANDOM_BASE_MILLIS = 8000L;
   private static final long SAVE_SWITCH_RANDOM_RANGE_MILLIS = 2400L;
   private static final double SAVE_SWITCH_INTERVAL_MILLIS = 8000.0;
   private static final double SAVE_STABLE_DISTANCE_THRESHOLD = 2.0;
   private static final double SAVE_ARRIVAL_SETTLE_MILLIS = 2500.0;
   private static final double INITIAL_CHEST_DISTANCE_SQUARED = Double.MAX_VALUE;
   private static final long INITIAL_CHEST_OPEN_ELAPSED_MILLIS = 10000L;
   private static final double CHEST_FIND_TIMEOUT_MILLIS = 20000.0;
   private static final long CHEST_INTERACTION_FALLBACK_WAIT_MILLIS = 2500L;
   private static final double HUMAN_CHEST_OPEN_INTERVAL_MILLIS = 10000.0;
   private static final double CHEST_OPEN_INTERVAL_MILLIS = 10000.0;
   private static final long MISSING_CHEST_MENU_ELAPSED_MILLIS = 10000L;
   private static final double DEPOSIT_CLICK_INTERVAL_MILLIS = 120.0;
   private static final double RETURN_ARRIVAL_DISTANCE_THRESHOLD = 32.0;
   private static final long RETURN_SWITCH_RANDOM_BASE_MILLIS = 8000L;
   private static final long RETURN_SWITCH_RANDOM_RANGE_MILLIS = 2400L;
   private static final double RETURN_SWITCH_INTERVAL_MILLIS = 8000.0;
   private static final double RETURN_STABLE_DISTANCE_THRESHOLD = 2.0;
   private static final double RETURN_SETTLE_MILLIS = 2500.0;
   private static final double RETURN_SETTLE_TIMEOUT_MILLIS = 12000.0;
   private static final long RETURN_HUMAN_SETTLE_MIN_MILLIS = 2000L;
   private static final long RETURN_HUMAN_SETTLE_MAX_MILLIS = 3200L;
   private static final long SAVE_HUMAN_SETTLE_MIN_MILLIS = 2000L;
   private static final long SAVE_HUMAN_SETTLE_MAX_MILLIS = 3200L;
   private static final long HUMAN_PICKAXE_USE_MIN_MILLIS = 40000L;
   private static final long HUMAN_PICKAXE_USE_MAX_MILLIS = 120000L;
   private static final long HUMAN_STUCK_TIMEOUT_MIN_MILLIS = 6800L;
   private static final long HUMAN_STUCK_TIMEOUT_MAX_MILLIS = 8800L;
   private static final long HUMAN_STUCK_WARP_MIN_MILLIS = 6200L;
   private static final long HUMAN_STUCK_WARP_MAX_MILLIS = 8200L;
   private static final String COUNTDOWN_REGEX = "(\\d{1,2}):(\\d{2})";




   private void sendChatOrCommand(String text) {
      if (mc.player != null && mc.player.networkHandler != null) {
         if (text.startsWith(COMMAND_PREFIX)) {
            mc.player.networkHandler.sendChatCommand(text.substring(1));
         } else {
            mc.player.networkHandler.sendChatMessage(text);
         }
      }
   }

   private Box getCountdownBounds() {
      return new Box(MINE_MIN_X, MINE_MAX_Y - 2, MINE_MIN_Z, MINE_MAX_X + 1, MineBounds.SURFACE_Y + 6, MINE_MAX_Z + 1);
   }




   private boolean isSelectedPickupItem(Item item) {
      if (this.digAll.isValue()) {
         return isDepositItem(item);
      }
      for (AutoMine.Ore ore : AutoMine.Ore.values()) {
         if (this.selectedOres.isSelected(ore.settingLabel)) {
            for (Item oreItem : ore.items) {
               if (item == oreItem) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void updatePickup() {
      if (this.pickupTarget != null && this.hasPickupAt(this.pickupTarget)) {
         this.pathToBlock(this.pickupTarget);
      } else {
         this.pickupTarget = null;
         this.pathGoal = null;
         this.resetConfirmed = true;
         this.phase = AutoMine.State.MINING;
      }
   }

   private boolean updateStuckRecovery() {
      if (this.waitingForStuckWarp) {
         if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.stuckWarpStopwatch.hasElapsedCached(() -> this.humanBehavior.sampleTriangularDelay(HUMAN_STUCK_WARP_MIN_MILLIS, HUMAN_STUCK_WARP_MAX_MILLIS)) : this.stuckWarpStopwatch.hasElapsedAtLeast(STUCK_WARP_WAIT_MILLIS)) {
            this.waitingForStuckWarp = false;
            this.lastMovementPosition = mc.player.getBlockPos();
            this.movementStopwatch.reset();
         }

         return true;
      } else {
         boolean canTrackMovement = (
               this.phase == AutoMine.State.MINING
                  || this.phase == AutoMine.State.PICKUP
                  || this.phase == AutoMine.State.SCAN_ON_START
            )
            && !this.humanBehavior.isBehaviorWaiting();
         if (!canTrackMovement) {
            this.lastMovementPosition = mc.player.getBlockPos();
            this.movementStopwatch.reset();
            if (this.phase != State.DESCEND) this.cancelStalledPath();
            return false;
         }

         BlockPos position = mc.player.getBlockPos();
         if (this.lastMovementPosition == null) {
            this.lastMovementPosition = position;
            this.movementStopwatch.reset();
            this.stuckInMineRetries = 0;
            return false;
         }

         if (Math.sqrt(this.lastMovementPosition.getSquaredDistance(position)) > MOVEMENT_THRESHOLD) {
            this.lastMovementPosition = position;
            this.movementStopwatch.reset();
            this.stuckInMineRetries = 0;
            return false;
         }

         if (this.phase == State.MINING && this.navigator.hasRecentDigProgress(4500L)) {
            this.movementStopwatch.reset();
            this.stuckInMineRetries = 0;
            return false;
         }

         if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? !this.movementStopwatch.hasElapsedCached(() -> this.humanBehavior.sampleTriangularDelay(HUMAN_STUCK_TIMEOUT_MIN_MILLIS, HUMAN_STUCK_TIMEOUT_MAX_MILLIS)) : !this.movementStopwatch.hasElapsedAtLeast(STUCK_MOVE_TIMEOUT_MILLIS)) {
            return false;
         }

         if (this.phase == State.MINING && (this.isInsideMineBounds() || this.atMineEntrance()) && this.stuckInMineRetries == 0) {
            this.stuckInMineRetries = 1;
            this.cancelMiningAndPathing();
            this.movementStopwatch.reset();
            this.startSelectedOreMining();
            return false;
         }
         this.stuckInMineRetries = 0;

         if (this.phase == State.MINING && this.selectedReset != null) {
            this.warpAttempts = 0;
            this.skippedEntrances = 0;
            this.warpToMine();
            return true;
         }
         this.sendChatOrCommand(STUCK_WARP_COMMAND);
         this.waitingForStuckWarp = true;
         this.stuckWarpStopwatch.reset();
         return true;
      }
   }

   private int findFoodSlot() {
      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (this.hasFoodComponent(stack.getItem())) {
            return slot;
         }
      }

      return -1;
   }

   private void returnToMineBounds() {
      BlockPos position = mc.player.getBlockPos();
      int x = Math.max(MINE_MIN_X + 1, Math.min(MINE_MAX_X - 1, position.getX()));
      int z = Math.max(MINE_MIN_Z + 1, Math.min(MINE_MAX_Z - 1, position.getZ()));
      BlockPos.Mutable scanPosition = new BlockPos.Mutable();
      BlockPos walkPosition = null;

      for (int y = MINE_MIN_Y; y <= MineBounds.SURFACE_Y; y++) {
         scanPosition.set(x, y, z);
         if (mc.world.isChunkLoaded(scanPosition)) {
            BlockState below = mc.world
               .getBlockState(scanPosition.set(x, y - 1, z));
            BlockState feet = mc.world
               .getBlockState(scanPosition.set(x, y, z));
            BlockState head = mc.world
               .getBlockState(scanPosition.set(x, y + 1, z));
            if (!below.isAir() && feet.isAir() && head.isAir()) {
               walkPosition = new BlockPos(x, y, z);
               break;
            }
         }
      }

      if (walkPosition == null) {
         walkPosition = new BlockPos(
            x, Math.max(MINE_MIN_Y, Math.min(MineBounds.SURFACE_Y, position.getY())), z
         );
      }

      this.pathToBlock(walkPosition);
   }

   private void resetResourceSave() {
      this.savingResources = false;
      this.saveAnarchyArrived = false;
      this.returningFromSave = false;
      this.returnAnarchyArrived = false;
      this.saveChest = null;
      this.chestOpenAttempts = 0;
   }

   private String getSaveAnarchyDigits() {
      return this.saveAnarchy.getText().replaceAll(SAVE_ANARCHY_STRIP_REGEX, "");
   }

   private void updatePickaxeUse() {
      if (!this.eating) {
         if (this.phase == AutoMine.State.MINING) {
            if (this.getPlayerBaritone().getMineProcess().isActive()) {
               if (MiningHumanBehavior.VANILLA_RIGHT_CLICK_ENABLED) {
                  if (this.pickaxeUseStopwatch.hasElapsedCached(() -> this.humanBehavior.sampleTriangularDelay(HUMAN_PICKAXE_USE_MIN_MILLIS, HUMAN_PICKAXE_USE_MAX_MILLIS)) && this.humanBehavior.performVanillaRightClick()) {
                     this.pickaxeUseStopwatch.reset();
                  }
               } else {
                  if (this.pickaxeUseStopwatch.hasElapsed(this.pickaxeUseDelayMillis, true)) {
                     mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                     mc.player.swingHand(Hand.MAIN_HAND);
                     this.pickaxeUseDelayMillis = this.randomPickaxeUseDelayMillis();
                  }
               }
            }
         }
      }
   }

   private void lookAtBlock(BlockPos block) {
      Vec3d eye = mc.player.getEyePos();
      Vec3d target = Vec3d.ofCenter(block);
      double deltaX = target.x - eye.x;
      double deltaY = target.y - eye.y;
      double deltaZ = target.z - eye.z;
      double horizontalDistance = Math.sqrt(
         deltaX * deltaX + deltaZ * deltaZ
      );
      float yaw = (float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - YAW_OFFSET_DEGREES);
      float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, horizontalDistance)));
      mc.player.setYaw(yaw);
      mc.player.setPitch(pitch);
   }

   private void breakHeadObstruction() {
      BlockPos eyeBlock = BlockPos.ofFloored(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ());
      if (!MineBounds.containsBlock(eyeBlock.getX(), eyeBlock.getY(), eyeBlock.getZ())) return;
      BlockState eyeState = mc.world.getBlockState(eyeBlock);
      if (!eyeState.isAir() && eyeState.getBlock() != Blocks.BEDROCK) {
         mc.interactionManager.updateBlockBreakingProgress(eyeBlock, Direction.UP);
         mc.player.swingHand(Hand.MAIN_HAND);
      }
   }

   private BlockPos findNearbyPickup() {
      if (mc.world != null && mc.player != null) {
         BlockPos nearestPickup = null;
         double nearestDistanceSquared = INITIAL_PICKUP_DISTANCE_SQUARED;
         Vec3d position = mc.player.getEntityPos();

         for (ItemEntity itemEntity : mc.world.getEntitiesByClass(ItemEntity.class, mc.player.getBoundingBox().expand(PICKUP_SCAN_RADIUS), entity -> true)) {
            if (this.isSelectedPickupItem(itemEntity.getStack().getItem())) {
               double deltaX = Math.abs(itemEntity.getX() - position.x);
               double deltaY = Math.abs(itemEntity.getY() - position.y);
               double deltaZ = Math.abs(itemEntity.getZ() - position.z);
               if (!(deltaX <= PICKUP_NEAR_X_THRESHOLD) || !(deltaZ <= PICKUP_NEAR_Z_THRESHOLD) || !(deltaY <= PICKUP_NEAR_Y_THRESHOLD)) {
                  double distanceSquared = mc.player.squaredDistanceTo(itemEntity);
                  if (!(distanceSquared > MAX_PICKUP_DISTANCE_SQUARED) && distanceSquared < nearestDistanceSquared) {
                     nearestDistanceSquared = distanceSquared;
                     nearestPickup = itemEntity.getBlockPos();
                  }
               }
            }
         }

         return nearestPickup;
      } else {
         return null;
      }
   }

   private void selectMine() {
      if (this.needsRepair()) {
         this.startRepair();
         return;
      }
      this.selectedReset = null;
      this.earliestResetAnarchy = null;
      var feed = this.bridge.getMines();
      if (!feed.fresh()) {
         if (this.bridgeNoticeStopwatch.hasElapsed(30000.0, true)) {
            MiningServerContext.message("Жду свежие таймеры шахт. Проверьте start.bat.");
         }
         return;
      }

      String storage = this.getSaveAnarchyDigits();
      Mine best = MineSelector.choose(feed.mines(), System.currentTimeMillis(),
            (long)(this.maxCooldown.getValue() * 1000), this.eliteOnly.isValue(), storage);
      if (best == null) {
         if (this.bridgeNoticeStopwatch.hasElapsed(30000.0, true)) {
            MiningServerContext.message("Жду подходящую шахту с КД до " + this.maxCooldown.getInt() + " с");
         }
         return;
      }

      this.earliestResetAnarchy = Integer.toString(best.anarchy());
      this.resetTimesByAnarchy.put(this.earliestResetAnarchy, best.resetAt());
      this.anarchySwitchAttempts = 0;
      this.cancelMiningAndPathing();
      this.selectedReset = best;
      this.beforeReset.clear();
      this.resetConfirmed = false;
      this.buyerConfiguredForVisit = false;
      this.initialDiamondOres = -1;
      this.finishingMine = false;
      this.droppingJunkBatch = false;
      this.skipWarp = false;
      this.warpAttempts = 0;
      this.skippedEntrances = 0;
      this.entrance = null;
      String level = best.level() == null ? "уровень неизвестен" : best.level();
      MiningServerContext.message("Анка " + best.anarchy() + " — следующая шахта " + level
            + ", обновление через " + Math.max(0, best.leftMillis() / 1000) + " с");
      if (this.earliestResetAnarchy.equals(MiningServerContext.anarchy())) {
         this.approachMine();
      } else {
         this.sendChatOrCommand("/an" + this.earliestResetAnarchy);
         this.anarchySwitchStopwatch.reset();
         this.phase = State.ENTER_ANARCHY;
      }
   }

   private boolean performArrivalBehavior() {
      if (!MiningHumanBehavior.REACTIONS_ENABLED) {
         return false;
      }

      if (!this.humanBehavior.waitForReaction(ARRIVAL_ACTION_KEY, ARRIVAL_ACTION_MIN_MILLIS, ARRIVAL_ACTION_MAX_MILLIS, ARRIVAL_ACTION_PROBABILITY, ARRIVAL_ACTION_COOLDOWN_MILLIS)) {
         return false;
      }

      if (MiningHumanBehavior.IDLE_LOOK_ENABLED && this.canPerformIdleBehavior()) {
         this.humanBehavior.updateIdleLook(getArrivalLookPosition(), false);
      }

      return true;
   }

   private void setAllowBreakOverride(Boolean allowBreak) { this.navigator.setAllowBreak(allowBreak); }


   private int countMineDiamondOres() {
      if (mc.world == null) return 0;
      int count = 0;
      BlockPos.Mutable pos = new BlockPos.Mutable();
      for (int y = MINE_MIN_Y; y <= MINE_MAX_Y; y++) {
         for (int x = MINE_MIN_X; x <= MINE_MAX_X; x++) {
            for (int z = MINE_MIN_Z; z <= MINE_MAX_Z; z++) {
               pos.set(x, y, z);
               if (!mc.world.isChunkLoaded(pos)) continue;
               Block block = mc.world.getBlockState(pos).getBlock();
               if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) {
                  count++;
               }
            }
         }
      }
      return count;
   }

   private boolean isDiamondQuotaReached() {
      if (this.initialDiamondOres <= 0) return false;
      int remaining = this.countMineDiamondOres();
      int mined = this.initialDiamondOres - remaining;
      return mined * 4 >= this.initialDiamondOres * 3;
   }

   private void finishCurrentMine() {
      this.cancelMiningAndPathing();
      if (this.hasJunk()) {
         this.dropJunkTick();
         return;
      }
      this.finishingMine = false;
      if (this.needsRepair()) {
         this.startRepair();
         return;
      }
      boolean saved = this.saveConfigured() && this.hasSaveableItems() && this.startResourceSaveNow();
      if (!saved) {
         this.phase = AutoMine.State.SELECT_MINE;
      }
   }

   private void updateMining() {
      if (this.finishingMine) {
         this.finishCurrentMine();
         return;
      }
      if (this.droppingJunkBatch) {
         this.cancelMiningAndPathing();
         if (this.hasJunk()) {
            this.dropJunkTick();
            return;
         }
         this.droppingJunkBatch = false;
      }
      if (this.freeInventorySlots() <= 1 && this.hasJunk()) {
         this.droppingJunkBatch = true;
         this.cancelMiningAndPathing();
         this.dropJunkTick();
         return;
      }
      if (this.needsRepair()) {
         this.cancelMiningAndPathing();
         if (this.hasJunk()) {
            this.dropJunkTick();
            return;
         }
         this.startRepair();
         return;
      }
      if (this.initialDiamondOres < 0 && mc.world.isChunkLoaded(MINE_CENTER)) {
         this.initialDiamondOres = this.countMineDiamondOres();
      }
      if (this.isDiamondQuotaReached()) {
         this.cancelMiningAndPathing();
         BlockPos pickup = this.freeInventorySlots() > 0 ? this.findNearbyPickup() : null;
         this.finishingMine = true;
         if (pickup != null) {
            this.pickupTarget = pickup;
            this.phase = AutoMine.State.PICKUP;
         } else {
            this.finishCurrentMine();
         }
         return;
      }
      this.scanSelectedOres();
      boolean mineProcessActive = this.getPlayerBaritone().getMineProcess().isActive();
      if (mineProcessActive) {
         if (mc.player.age % 12 == 0) {
            this.prepareDiamondStubs();
         }
         return;
      }
      if (!mineProcessActive) {
         if (this.prepareDiamondStubs()) {
            return;
         }
         if (this.selectedOreAvailable && (this.digAll.isValue() || this.ore != null)) {
            this.startSelectedOreMining();
         } else {
            BlockPos pickup = this.freeInventorySlots() > 0 ? this.findNearbyPickup() : null;
            if (pickup != null) {
               this.pickupTarget = pickup;
               this.phase = AutoMine.State.PICKUP;
            } else {
               this.finishingMine = true;
               this.finishCurrentMine();
            }
         }
      }
   }

   private boolean isAutoSoldItem(Item item) {
      if (!this.autoSell.isValue()) return false;
      for (BuyerOre bo : BuyerOre.values()) {
         if (this.sellOres.isSelected(bo.label) && bo.matches(item)) {
            return true;
         }
      }
      return false;
   }

   private boolean isSaveTargetItem(Item item) {
      return this.isSelectedSaveItem(item) && !this.isAutoSoldItem(item);
   }

   private boolean hasSaveableItems() {
      Map<Item, Integer> totals = new HashMap<>();
      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (stack.isEmpty()) continue;
         Item item = stack.getItem();
         if (!this.isSaveTargetItem(item)) continue;
         int sum = totals.merge(item, stack.getCount(), Integer::sum);
         if (sum >= 2) return true;
      }
      return false;
   }

   private static final Item[] INVENTORY_STUB_ORES = {
      Items.EMERALD, Items.ANCIENT_DEBRIS,
      Items.GOLD_INGOT, Items.RAW_GOLD,
      Items.IRON_INGOT, Items.RAW_IRON,
      Items.LAPIS_LAZULI, Items.REDSTONE, Items.COAL,
      Items.COPPER_INGOT, Items.RAW_COPPER
   };

   private boolean prepareDiamondStubs() {
      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler
         || !mc.player.playerScreenHandler.getCursorStack().isEmpty()) {
         return false;
      }
      int syncId = mc.player.playerScreenHandler.syncId;
      int bulldozer = this.findBulldozerSlot();

      // 1. Move junk out of hotbar into empty main-inventory slots so diamonds can occupy the full hotbar.
      for (int h = 0; h < 9; h++) {
         if (h == bulldozer) continue;
         ItemStack hStack = mc.player.getInventory().getStack(h);
         if (!hStack.isEmpty() && isJunkItem(hStack.getItem())) {
            for (int inv = 9; inv < 36; inv++) {
               if (mc.player.getInventory().getStack(inv).isEmpty()) {
                  mc.interactionManager.clickSlot(syncId, inv, h, SlotActionType.SWAP, mc.player);
                  return true;
               }
            }
         }
      }

      // 2. Spread 1 Diamond into EVERY empty hotbar slot.
      java.util.List<Integer> emptyHotbar = new java.util.ArrayList<>();
      for (int slot = 0; slot < 9; slot++) {
         if (slot != bulldozer && mc.player.getInventory().getStack(slot).isEmpty()) emptyHotbar.add(slot);
      }
      if (!emptyHotbar.isEmpty()) {
         int source = -1;
         int sourceCount = 1;
         for (int slot = 35; slot >= 0; slot--) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isOf(Items.DIAMOND) && stack.getCount() > sourceCount) {
               source = slot;
               sourceCount = stack.getCount();
            }
         }
         if (source >= 0) {
            int spare = Math.min(emptyHotbar.size(), sourceCount - 1);
            mc.interactionManager.clickSlot(syncId, playerScreenSlot(source), 0, SlotActionType.PICKUP, mc.player);
            for (int i = 0; i < spare; i++) {
               mc.interactionManager.clickSlot(syncId, playerScreenSlot(emptyHotbar.get(i)), 1, SlotActionType.PICKUP, mc.player);
            }
            mc.interactionManager.clickSlot(syncId, playerScreenSlot(source), 0, SlotActionType.PICKUP, mc.player);
            return true;
         }
      }

      // 3. Spread other non-auto-sold ores into 2-3 slots of 1 item in main inventory (9..35),
      // while keeping at least 2 free inventory slots so new pickups always fit.
      java.util.List<Integer> emptyMain = new java.util.ArrayList<>();
      for (int slot = 9; slot < 36; slot++) {
         if (mc.player.getInventory().getStack(slot).isEmpty()) emptyMain.add(slot);
      }
      if (emptyMain.size() <= 2) {
         return false;
      }

      for (Item oreItem : INVENTORY_STUB_ORES) {
         if (this.isAutoSoldItem(oreItem)) continue;
         int existingSlots = 0;
         int source = -1;
         int sourceCount = 1;
         for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.isOf(oreItem)) {
               existingSlots++;
               if (stack.getCount() > sourceCount) {
                  source = slot;
                  sourceCount = stack.getCount();
               }
            }
         }
         if (existingSlots < 3 && source >= 0) {
            int maxAllowed = emptyMain.size() - 2;
            int need = Math.min(3 - existingSlots, Math.min(maxAllowed, sourceCount - 1));
            if (need <= 0) continue;
            mc.interactionManager.clickSlot(syncId, playerScreenSlot(source), 0, SlotActionType.PICKUP, mc.player);
            for (int i = 0; i < need; i++) {
               mc.interactionManager.clickSlot(syncId, playerScreenSlot(emptyMain.get(i)), 1, SlotActionType.PICKUP, mc.player);
            }
            mc.interactionManager.clickSlot(syncId, playerScreenSlot(source), 0, SlotActionType.PICKUP, mc.player);
            return true;
         }
      }

      return false;
   }

   private boolean saveConfigured() {
      return !this.getSaveAnarchyDigits().isEmpty();
   }

   private boolean startResourceSaveNow() {
      this.startResourceSave();
      return this.savingResources;
   }

   private int freeInventorySlots() {
      int free = 0;
      for (int slot = 0; slot < 36; slot++) {
         if (mc.player.getInventory().getStack(slot).isEmpty()) free++;
      }
      return free;
   }

   private static final Set<Item> DEPOSIT_ITEMS = Set.of(
      Items.DIAMOND, Items.DIAMOND_ORE, Items.DEEPSLATE_DIAMOND_ORE,
      Items.EMERALD, Items.EMERALD_ORE, Items.DEEPSLATE_EMERALD_ORE,
      Items.RAW_GOLD, Items.GOLD_INGOT, Items.GOLD_NUGGET, Items.GOLD_ORE, Items.DEEPSLATE_GOLD_ORE, Items.NETHER_GOLD_ORE,
      Items.RAW_IRON, Items.IRON_INGOT, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE,
      Items.RAW_COPPER, Items.COPPER_INGOT, Items.COPPER_ORE, Items.DEEPSLATE_COPPER_ORE,
      Items.LAPIS_LAZULI, Items.LAPIS_ORE, Items.DEEPSLATE_LAPIS_ORE,
      Items.REDSTONE, Items.REDSTONE_ORE, Items.DEEPSLATE_REDSTONE_ORE,
      Items.COAL, Items.COAL_ORE, Items.DEEPSLATE_COAL_ORE,
      Items.QUARTZ, Items.NETHER_QUARTZ_ORE, Items.AMETHYST_SHARD,
      Items.ANCIENT_DEBRIS, Items.NETHERITE_SCRAP, Items.NETHERITE_INGOT,
      Items.DIAMOND_BLOCK, Items.EMERALD_BLOCK, Items.GOLD_BLOCK, Items.IRON_BLOCK, Items.LAPIS_BLOCK, Items.REDSTONE_BLOCK,
      Items.RAW_GOLD_BLOCK, Items.RAW_IRON_BLOCK, Items.RAW_COPPER_BLOCK, Items.COAL_BLOCK
   );

   private static final Set<Item> JUNK_ITEMS = Set.of(
      Items.STONE, Items.SMOOTH_STONE, Items.COBBLESTONE, Items.DEEPSLATE, Items.COBBLED_DEEPSLATE,
      Items.ANDESITE, Items.POLISHED_ANDESITE, Items.DIORITE, Items.POLISHED_DIORITE, Items.GRANITE, Items.POLISHED_GRANITE,
      Items.TUFF, Items.CALCITE, Items.DIRT, Items.COARSE_DIRT, Items.GRAVEL, Items.FLINT, Items.SAND, Items.RED_SAND,
      Items.SANDSTONE, Items.NETHERRACK, Items.BLACKSTONE, Items.BASALT, Items.SMOOTH_BASALT, Items.END_STONE,
      Items.MOSSY_COBBLESTONE, Items.CLAY_BALL, Items.CLAY, Items.DRIPSTONE_BLOCK, Items.POINTED_DRIPSTONE, Items.MAGMA_BLOCK,
      Items.SOUL_SAND, Items.SOUL_SOIL, Items.TERRACOTTA, Items.STONE_BRICKS, Items.DEEPSLATE_BRICKS, Items.POLISHED_DEEPSLATE,
      Items.GLASS_BOTTLE
   );

   static boolean isDepositItem(Item item) {
      return DEPOSIT_ITEMS.contains(item);
   }

   static boolean isJunkItem(Item item) {
      return JUNK_ITEMS.contains(item);
   }

   private boolean hasJunk() {
      for (int slot = 0; slot < 36; slot++) {
         if (isJunkItem(mc.player.getInventory().getStack(slot).getItem())) return true;
      }
      return false;
   }

   private static int playerScreenSlot(int inventorySlot) {
      return inventorySlot < 9 ? 36 + inventorySlot : inventorySlot;
   }

   private boolean dropJunkTick() {
      if (!this.hasJunk()) {
         return false;
      }
      this.movementStopwatch.reset();
      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
         mc.player.closeHandledScreen();
         return true;
      }
      if (!this.junkDropStopwatch.hasElapsedAtLeast(40.0)) {
         return true;
      }
      for (int slot = 0; slot < 36; slot++) {
         if (isJunkItem(mc.player.getInventory().getStack(slot).getItem())) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, playerScreenSlot(slot), 1, SlotActionType.THROW, mc.player);
            this.junkDropStopwatch.reset();
            return true;
         }
      }
      return false;
   }

   private int findBulldozerSlot() {
      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (!stack.isEmpty() && stack.isIn(ItemTags.PICKAXES) && this.isBulldozerPickaxe(stack)) return slot;
      }
      return -1;
   }

   private void selectBulldozer() {
      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
      int slot = this.findBulldozerSlot();
      if (slot < 0) return;
      if (slot > 8) {
         int hotbar = mc.player.getInventory().getSelectedSlot();
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, hotbar, SlotActionType.SWAP, mc.player);
         return;
      }
      if (mc.player.getInventory().getSelectedSlot() != slot) {
         mc.player.getInventory().setSelectedSlot(slot);
      }
   }

   private static boolean isEridaSphere(ItemStack stack) {
      if (stack == null || stack.isEmpty()) return false;
      String name = MiningServerRules.clean(stack.getName().getString()).toLowerCase(java.util.Locale.ROOT);
      return name.contains("сфера") && name.contains("эрид");
   }

   private boolean ensureRequirements() {
      if (this.findBulldozerSlot() < 0 && !this.repairPickaxeInOffhand) {
         MiningServerContext.message(BULLDOZER_PICKAXE_MESSAGE, Formatting.RED);
         MiningServerContext.disable(this);
         return false;
      }
      if (isEridaSphere(mc.player.getOffHandStack()) || this.repairPickaxeInOffhand) {
         return true;
      }
      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
         return true;
      }
      for (int slot = 0; slot < 36; slot++) {
         if (isEridaSphere(mc.player.getInventory().getStack(slot))) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, playerScreenSlot(slot), 40, SlotActionType.SWAP, mc.player);
            return true;
         }
      }
      MiningServerContext.message(ERIDA_SPHERE_MESSAGE, Formatting.RED);
      MiningServerContext.disable(this);
      return false;
   }

   private float pickaxeDurability() {
      int slot = this.findBulldozerSlot();
      ItemStack stack = slot >= 0 ? mc.player.getInventory().getStack(slot)
         : this.repairPickaxeInOffhand ? mc.player.getOffHandStack() : ItemStack.EMPTY;
      if (stack.isEmpty() || !stack.isDamageable()) return 1.0F;
      return (stack.getMaxDamage() - stack.getDamage()) / (float)stack.getMaxDamage();
   }

   private boolean needsRepair() {
      return !this.repairDisabled && this.pickaxeDurability() < 0.2F;
   }

   private int countBottles() {
      int count = 0;
      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (stack.isOf(Items.EXPERIENCE_BOTTLE)) count += stack.getCount();
      }
      return count;
   }

   private int findEridaSphereSlot() {
      for (int slot = 0; slot < 36; slot++) {
         if (isEridaSphere(mc.player.getInventory().getStack(slot))) return slot;
      }
      return -1;
   }

   private void startRepair() {
      this.cancelMiningAndPathing();
      this.stopSpeedPotion();
      this.releaseInteractionKeys();
      this.repairBuyAttempts = 0;
      this.repairBottlesUsed = 0;
      this.repairChest = null;
      this.repairChestOpenAttempts = 0;
      this.repairTeleportedToBase = false;
      this.repairBaseArrived = false;
      this.repairReturning = false;
      this.repairReturnArrived = false;
      this.repairTookFromChest = false;
      this.repairReturnAnarchy = this.currentAnarchy == null ? "" : this.currentAnarchy;
      this.repairHadSphereInOffhand = isEridaSphere(mc.player.getOffHandStack()) || this.findEridaSphereSlot() >= 0;
      this.repairStopwatch.reset();
      this.repairUseStopwatch.reset();
      this.repairDurabilityAtStart = Math.round(this.pickaxeDurability() * 1000.0F);
      MiningServerContext.message("прочность кирки " + Math.round(this.pickaxeDurability() * 100.0F) + "% — чиню опытом");
      if (this.countBottles() > 0) {
         this.phase = AutoMine.State.REPAIR_USE;
      } else {
         this.goToBaseForRepair();
      }
   }

   private void goToBaseForRepair() {
      String baseDigits = this.getSaveAnarchyDigits();
      if (baseDigits.isEmpty()) {
         MiningServerContext.message("Укажите анку базы ('Анка сейва') с сундуком 'Опыт' — авто-починка пропущена", Formatting.RED);
         this.repairDisabled = true;
         this.phase = AutoMine.State.SELECT_MINE;
         return;
      }
      this.repairChest = null;
      this.repairChestOpenAttempts = 0;
      this.repairStopwatch.reset();
      if (baseDigits.equals(stripNonDigits(MiningServerContext.anarchy()))) {
         this.setAllowBreakOverride(false);
         this.phase = AutoMine.State.REPAIR_TAKE_XP;
         return;
      }
      this.repairTeleportedToBase = true;
      this.repairBaseArrived = false;
      this.transitionOrigin = mc.player.getBlockPos();
      this.transitionDimension = mc.world.getRegistryKey().getValue().toString();
      this.stableArrivalPosition = null;
      this.setAllowBreakOverride(false);
      this.sendChatOrCommand("/an" + baseDigits);
      this.phase = AutoMine.State.REPAIR_GO_BASE;
   }

   private static String screenTitle() {
      return mc.currentScreen == null ? "" : MiningServerRules.clean(mc.currentScreen.getTitle().getString()).toLowerCase(Locale.ROOT);
   }

   private void updateRepairGoBase() {
      BlockPos position = mc.player.getBlockPos();
      String dimension = mc.world.getRegistryKey().getValue().toString();
      if (!this.repairBaseArrived) {
         boolean arrived = !dimension.equals(this.transitionDimension)
            || this.transitionOrigin != null && Math.sqrt(this.transitionOrigin.getSquaredDistance(position)) > SAVE_ARRIVAL_DISTANCE_THRESHOLD
            || this.getSaveAnarchyDigits().equals(stripNonDigits(MiningServerContext.anarchy())) && this.repairStopwatch.hasElapsedAtLeast(2500.0);
         if (arrived) {
            this.repairBaseArrived = true;
            this.stableArrivalPosition = position;
            this.repairStopwatch.reset();
         } else if (this.repairStopwatch.hasElapsed(8000.0, true)) {
            if (++this.repairBuyAttempts > 4) {
               MiningServerContext.message("Не удалось перейти на базу для починки кирки", Formatting.RED);
               this.repairDisabled = true;
               this.phase = AutoMine.State.SELECT_MINE;
               return;
            }
            this.sendChatOrCommand("/an" + this.getSaveAnarchyDigits());
         }
      } else {
         if (this.stableArrivalPosition == null || Math.sqrt(this.stableArrivalPosition.getSquaredDistance(position)) > SAVE_STABLE_DISTANCE_THRESHOLD) {
            this.stableArrivalPosition = position;
            this.repairStopwatch.reset();
            return;
         }
         if (this.repairStopwatch.hasElapsedAtLeast(1800.0)) {
            this.repairChest = null;
            this.repairChestOpenAttempts = 0;
            this.repairStopwatch.reset();
            this.chestOpenStopwatch.setElapsed(10000L);
            this.phase = AutoMine.State.REPAIR_TAKE_XP;
         }
      }
   }

   private void updateRepairTakeXp() {
      if (this.freeInventorySlots() == 0 && this.hasJunk()) {
         if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
            return;
         }
         this.dropJunkTick();
         return;
      }

      if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler menu) {
         if (!this.repairUseStopwatch.hasElapsedAtLeast(140.0)) return;
         this.repairUseStopwatch.reset();
         int containerSlots = Math.max(0, menu.slots.size() - 36);
         if (this.countBottles() < 128 && this.freeInventorySlots() > 0) {
            for (int i = 0; i < containerSlots; i++) {
               ItemStack stack = menu.getSlot(i).getStack();
               if (stack.isOf(Items.EXPERIENCE_BOTTLE)) {
                  mc.interactionManager.clickSlot(menu.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                  this.repairTookFromChest = true;
                  return;
               }
            }
         }
         mc.player.closeHandledScreen();
         if (this.countBottles() == 0) {
            MiningServerContext.message("В сундуке с табличкой 'Опыт' нет пузырьков опыта", Formatting.RED);
            this.repairDisabled = true;
            this.finishRepairPhase();
         } else {
            this.repairDurabilityAtStart = Math.round(this.pickaxeDurability() * 1000.0F);
            this.repairBottlesUsed = 0;
            this.repairUseStopwatch.reset();
            this.phase = AutoMine.State.REPAIR_USE;
         }
         return;
      }

      if (this.repairChest == null) {
         this.repairChest = this.findExperienceChest(7);
         if (this.repairChest != null) {
            this.chestOpenStopwatch.setElapsed(10000L);
         }
      }
      if (this.repairChest == null) {
         if (this.repairStopwatch.hasElapsedAtLeast(12000.0)) {
            MiningServerContext.message("Не найден сундук с табличкой 'Опыт' на базе — продолжаю без починки", Formatting.RED);
            this.repairDisabled = true;
            this.finishRepairPhase();
         }
         return;
      }

      double interactRange = mc.player.getBlockInteractionRange();
      if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(this.repairChest)) > interactRange * interactRange) {
         this.pathToBlock(this.repairChest);
         return;
      }
      this.cancelMiningAndPathing();

      if (this.chestOpenStopwatch.hasElapsed(2500.0, true)) {
         if (++this.repairChestOpenAttempts > 4) {
            MiningServerContext.message("Не удалось открыть сундук 'Опыт' на базе", Formatting.RED);
            this.repairDisabled = true;
            this.finishRepairPhase();
            return;
         }
         this.lookAtBlock(this.repairChest);
         BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(this.repairChest), Direction.UP, this.repairChest, false);
         mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      }
   }

   private void updateRepairUse() {
      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
         mc.player.closeHandledScreen();
         return;
      }
      boolean done = this.pickaxeDurability() >= 0.95F;
      boolean noBottles = this.countBottles() == 0;
      boolean useless = this.repairBottlesUsed >= 16 && Math.round(this.pickaxeDurability() * 1000.0F) <= this.repairDurabilityAtStart;
      if (done || noBottles || useless) {
         if (this.repairPickaxeInOffhand) {
            if (!this.repairUseStopwatch.hasElapsedAtLeast(450.0)) return;
            this.restoreOffhandSphere();
            return;
         }
         if (useless) {
            MiningServerContext.message("кирка не чинится опытом — нужна Починка; авто-починка выключена до перезапуска модуля", Formatting.RED);
            this.repairDisabled = true;
            this.finishRepairPhase();
            return;
         }
         if (noBottles && !done && !this.repairTookFromChest) {
            this.goToBaseForRepair();
            return;
         }
         MiningServerContext.message("кирка починена: " + Math.round(this.pickaxeDurability() * 100.0F) + "%");
         this.finishRepairPhase();
         return;
      }

      // 1. Move Bulldozer pickaxe into Left Hand (Offhand), swapping directly with Erida Sphere.
      if (!this.repairPickaxeInOffhand) {
         int pickaxe = this.findBulldozerSlot();
         if (pickaxe < 0) return;
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, playerScreenSlot(pickaxe), 40, SlotActionType.SWAP, mc.player);
         this.repairPickaxeInOffhand = true;
         this.repairUseStopwatch.reset();
         return;
      }

      // 2. Put Experience Bottles into Main Hand (Right Hand) and throw downwards to repair.
      int bottleSlot = -1;
      for (int slot = 0; slot < 36; slot++) {
         if (mc.player.getInventory().getStack(slot).isOf(Items.EXPERIENCE_BOTTLE)) {
            bottleSlot = slot;
            break;
         }
      }
      if (bottleSlot < 0) return;
      if (bottleSlot > 8) {
         int hotbarTarget = mc.player.getInventory().getSelectedSlot();
         if (isEridaSphere(mc.player.getInventory().getStack(hotbarTarget))) {
            for (int h = 0; h < 9; h++) {
               if (!isEridaSphere(mc.player.getInventory().getStack(h))) {
                  hotbarTarget = h;
                  break;
               }
            }
         }
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, bottleSlot, hotbarTarget, SlotActionType.SWAP, mc.player);
         mc.player.getInventory().setSelectedSlot(hotbarTarget);
         return;
      }
      if (mc.player.getInventory().getSelectedSlot() != bottleSlot) {
         mc.player.getInventory().setSelectedSlot(bottleSlot);
         return;
      }
      mc.player.setPitch(89.0F);
      this.repairUseStopwatch.reset();
      mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
      mc.player.swingHand(Hand.MAIN_HAND);
      this.repairBottlesUsed++;
   }

   private void restoreOffhandSphere() {
      int syncId = mc.player.playerScreenHandler.syncId;
      boolean swappedSphere = false;
      if (this.repairHadSphereInOffhand || this.findEridaSphereSlot() >= 0) {
         int sphereSlot = this.findEridaSphereSlot();
         if (sphereSlot >= 0) {
            mc.interactionManager.clickSlot(syncId, playerScreenSlot(sphereSlot), 40, SlotActionType.SWAP, mc.player);
            swappedSphere = true;
         }
      }
      if (!swappedSphere && this.isBulldozerPickaxe(mc.player.getOffHandStack())) {
         int hotbar = mc.player.getInventory().getSelectedSlot();
         mc.interactionManager.clickSlot(syncId, playerScreenSlot(hotbar), 40, SlotActionType.SWAP, mc.player);
      }
      this.repairPickaxeInOffhand = false;
      this.selectBulldozer();
   }

   private void finishRepairPhase() {
      this.selectBulldozer();
      if (this.repairTeleportedToBase && this.repairReturnAnarchy != null && !this.repairReturnAnarchy.isEmpty()
            && !this.repairReturnAnarchy.equals(stripNonDigits(MiningServerContext.anarchy()))) {
         this.setAllowBreakOverride(true);
         this.repairReturning = true;
         this.repairReturnArrived = false;
         this.transitionOrigin = mc.player.getBlockPos();
         this.transitionDimension = mc.world.getRegistryKey().getValue().toString();
         this.stableArrivalPosition = null;
         this.repairStopwatch.reset();
         this.sendChatOrCommand("/an" + this.repairReturnAnarchy);
         this.phase = AutoMine.State.REPAIR_RETURN;
      } else {
         this.setAllowBreakOverride(true);
         this.repairTeleportedToBase = false;
         this.phase = AutoMine.State.SELECT_MINE;
      }
   }

   private void updateRepairReturn() {
      BlockPos position = mc.player.getBlockPos();
      String dimension = mc.world.getRegistryKey().getValue().toString();
      if (!this.repairReturnArrived) {
         boolean arrived = !dimension.equals(this.transitionDimension)
            || this.transitionOrigin != null && Math.sqrt(this.transitionOrigin.getSquaredDistance(position)) > RETURN_ARRIVAL_DISTANCE_THRESHOLD
            || this.repairReturnAnarchy.equals(MiningServerContext.anarchy()) && this.repairStopwatch.hasElapsedAtLeast(2500.0);
         if (arrived) {
            this.repairReturnArrived = true;
            this.stableArrivalPosition = position;
            this.repairStopwatch.reset();
         } else if (this.repairStopwatch.hasElapsed(8000.0, true)) {
            this.sendChatOrCommand("/an" + this.repairReturnAnarchy);
         }
      } else {
         if (this.stableArrivalPosition == null || Math.sqrt(this.stableArrivalPosition.getSquaredDistance(position)) > RETURN_STABLE_DISTANCE_THRESHOLD) {
            this.stableArrivalPosition = position;
            this.repairStopwatch.reset();
            return;
         }
         if (this.repairStopwatch.hasElapsedAtLeast(2000.0)) {
            this.repairTeleportedToBase = false;
            this.repairReturning = false;
            this.scanStopwatch.reset();
            this.phase = AutoMine.State.SCAN_ON_START;
         }
      }
   }

   private static boolean signContainsExperience(SignBlockEntity sign) {
      if (sign == null) return false;
      for (Text line : sign.getFrontText().getMessages(false)) {
         if (MiningServerRules.clean(line.getString()).toLowerCase(Locale.ROOT).contains("опыт")) return true;
      }
      for (Text line : sign.getBackText().getMessages(false)) {
         if (MiningServerRules.clean(line.getString()).toLowerCase(Locale.ROOT).contains("опыт")) return true;
      }
      return false;
   }

   private boolean hasExperienceSignAttached(BlockPos singleChestPos) {
      for (Direction dir : Direction.values()) {
         BlockPos signPos = singleChestPos.offset(dir);
         if (!mc.world.isChunkLoaded(signPos)) continue;
         if (!(mc.world.getBlockEntity(signPos) instanceof SignBlockEntity sign)) continue;
         if (!signContainsExperience(sign)) continue;
         BlockState signState = mc.world.getBlockState(signPos);
         if (signState.contains(WallSignBlock.FACING)) {
            Direction attachedTo = signState.get(WallSignBlock.FACING).getOpposite();
            if (signPos.offset(attachedTo).equals(singleChestPos)) return true;
         } else if (dir == Direction.UP || dir.getAxis().isHorizontal()) {
            return true;
         }
      }
      return false;
   }

   private boolean isExperienceChest(BlockPos chestPos) {
      if (chestPos == null || mc.world == null || !mc.world.isChunkLoaded(chestPos)) return false;
      if (this.hasExperienceSignAttached(chestPos)) return true;
      BlockState state = mc.world.getBlockState(chestPos);
      if (state.contains(ChestBlock.CHEST_TYPE) && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE) {
         BlockPos otherHalf = chestPos.offset(ChestBlock.getFacing(state));
         if (mc.world.isChunkLoaded(otherHalf) && mc.world.getBlockEntity(otherHalf) instanceof ChestBlockEntity) {
            return this.hasExperienceSignAttached(otherHalf);
         }
      }
      return false;
   }

   private BlockPos findExperienceChest(int radius) {
      BlockPos position = mc.player.getBlockPos();
      BlockPos nearest = null;
      double nearestSq = Double.MAX_VALUE;
      for (int ox = -radius; ox <= radius; ox++) {
         for (int oy = -radius; oy <= radius; oy++) {
            for (int oz = -radius; oz <= radius; oz++) {
               BlockPos candidate = position.add(ox, oy, oz);
               if (!mc.world.isChunkLoaded(candidate)) continue;
               Block block = mc.world.getBlockState(candidate).getBlock();
               if ((block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block == Blocks.BARREL)
                     && this.isExperienceChest(candidate)) {
                  double dSq = position.getSquaredDistance(candidate);
                  if (dSq < nearestSq) {
                     nearestSq = dSq;
                     nearest = candidate;
                  }
               }
            }
         }
      }
      return nearest;
   }

   private boolean shouldConfigureBuyer() {
      if (!this.autoSell.isValue() || this.buyerConfiguredForVisit) return false;
      for (BuyerOre bo : BuyerOre.values()) {
         if (this.sellOres.isSelected(bo.label)) return true;
      }
      return false;
   }

   private void startBuyerSetup() {
      this.cancelMiningAndPathing();
      this.buyerInSubmenu = false;
      this.buyerTryingGems = false;
      this.buyerOpenAttempts = 0;
      this.buyerToggledItems.clear();
      this.buyerClickCounts.clear();
      this.buyerStopwatch.setElapsed(3000L);
      this.buyerTotalStopwatch.reset();
      this.phase = AutoMine.State.BUYER_SETUP;
   }

   private static List<String> cleanTooltipLines(ItemStack stack) {
      if (stack == null || stack.isEmpty() || mc.player == null) return List.of();
      List<String> clean = new ArrayList<>();
      List<Text> raw = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, TooltipType.BASIC);
      for (Text line : raw) {
         clean.add(MiningServerRules.clean(line.getString()).toLowerCase(Locale.ROOT));
      }
      var lore = stack.get(DataComponentTypes.LORE);
      if (lore != null) {
         for (Text line : lore.lines()) {
            clean.add(MiningServerRules.clean(line.getString()).toLowerCase(Locale.ROOT));
         }
      }
      return clean;
   }

   private static boolean isBuyerAutoSellEnabled(List<String> lines) {
      for (String line : lines) {
         if ((line.contains("авто-скупка") || line.contains("автоскупка") || line.contains("авто-продажа"))
               && !line.contains("выключ")
               && (line.contains("включ") || line.contains("актив") || line.contains("вкл"))) {
            return true;
         }
      }
      return false;
   }

   private static boolean isBuyerSellableSlot(List<String> lines) {
      for (String line : lines) {
         if (line.contains("авто-скупка") || line.contains("автоскупка") || line.contains("авто-продажа")
               || line.contains("цена за") || line.contains("продать")) {
            return true;
         }
      }
      return false;
   }

   private static boolean hasAnySellableSlot(GenericContainerScreenHandler menu, int containerSlots) {
      for (int i = 0; i < containerSlots; i++) {
         ItemStack stack = menu.getSlot(i).getStack();
         if (!stack.isEmpty() && isBuyerSellableSlot(cleanTooltipLines(stack))) return true;
      }
      return false;
   }

   private int findBuyerCategorySlot(GenericContainerScreenHandler menu, int containerSlots, boolean gemsCategory) {
      for (int i = 0; i < containerSlots; i++) {
         ItemStack stack = menu.getSlot(i).getStack();
         if (stack.isEmpty()) continue;
         String name = MiningServerRules.clean(stack.getName().getString()).toLowerCase(Locale.ROOT);
         List<String> lines = cleanTooltipLines(stack);
         if (!gemsCategory) {
            if (name.contains("шахтёр") || name.contains("шахтер")) return i;
            for (String line : lines) {
               if (line.contains("шахтёр") || line.contains("шахтер")) return i;
            }
         } else {
            if (name.contains("драгоцен") || name.contains("ювелир")) return i;
            for (String line : lines) {
               if (line.contains("драгоцен") || line.contains("ювелир")) return i;
            }
         }
      }
      // Fallback by slot position in 6x9 /buyer menu: РЕСУРСЫ is top-right (slot 16), ДРАГОЦЕННОСТИ is center (slot 22).
      int fallback = gemsCategory ? 22 : 16;
      if (fallback < containerSlots && !menu.getSlot(fallback).getStack().isEmpty()) {
         List<String> lines = cleanTooltipLines(menu.getSlot(fallback).getStack());
         for (String line : lines) {
            if (line.contains("нажмите") && line.contains("перейти")) return fallback;
         }
      }
      return -1;
   }

   private void finishBuyerSetup() {
      if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) {
         mc.player.closeHandledScreen();
      }
      this.buyerConfiguredForVisit = true;
      if (!this.skipWarp && !this.nearMine()) {
         this.mineWarpStopwatch.reset();
      }
      this.phase = AutoMine.State.WARP_WAIT;
   }

   private void updateBuyerSetup() {
      if (this.buyerTotalStopwatch.hasElapsedAtLeast(14000.0)) {
         this.finishBuyerSetup();
         return;
      }

      if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler menu)) {
         this.buyerInSubmenu = false;
         if (this.buyerStopwatch.hasElapsedAtLeast(2500.0)) {
            this.buyerStopwatch.reset();
            if (++this.buyerOpenAttempts > 3) {
               this.finishBuyerSetup();
               return;
            }
            this.sendChatOrCommand("/buyer");
         }
         return;
      }

      if (!this.buyerStopwatch.hasElapsedAtLeast(450.0)) {
         return;
      }

      int containerSlots = Math.max(0, menu.slots.size() - 36);
      String title = screenTitle();
      boolean submenuConfirmed = title.contains("скупщик") || title.contains("руд")
            || title.contains("драгоцен") || hasAnySellableSlot(menu, containerSlots);
      int categorySlot = this.findBuyerCategorySlot(menu, containerSlots, this.buyerTryingGems);
      if (!submenuConfirmed) {
         if (!this.buyerInSubmenu && categorySlot >= 0) {
            mc.interactionManager.clickSlot(menu.syncId, categorySlot, 0, SlotActionType.PICKUP, mc.player);
            this.buyerInSubmenu = true;
            this.buyerStopwatch.reset();
         }
         return;
      }

      // Inside СКУПЩИК РУД (or ДРАГОЦЕННОСТИ): toggle Q ONCE only on selected ores that are NOT already enabled.
      for (BuyerOre ore : BuyerOre.values()) {
         if (!this.sellOres.isSelected(ore.label) || this.buyerToggledItems.contains(ore)) continue;
         for (int i = 0; i < containerSlots; i++) {
            ItemStack stack = menu.getSlot(i).getStack();
            if (!stack.isOf(ore.buyerIcon)) continue;
            List<String> lines = cleanTooltipLines(stack);
            if (!isBuyerSellableSlot(lines)) continue;
            if (isBuyerAutoSellEnabled(lines)) {
               this.buyerToggledItems.add(ore);
               break;
            }
            // Button 0 + SlotActionType.THROW sends a single 'Q' key press to enable auto-sell.
            mc.interactionManager.clickSlot(menu.syncId, i, 0, SlotActionType.THROW, mc.player);
            this.buyerToggledItems.add(ore);
            this.buyerStopwatch.reset();
            return;
         }
      }

      // If Diamond was selected and wasn't present in СКУПЩИК РУД, check ДРАГОЦЕННОСТИ once.
      if (this.sellOres.isSelected(BuyerOre.DIAMOND.label)
            && !this.buyerToggledItems.contains(BuyerOre.DIAMOND)
            && !this.buyerTryingGems) {
         this.buyerTryingGems = true;
         this.buyerInSubmenu = false;
         mc.player.closeHandledScreen();
         this.buyerOpenAttempts = 0;
         this.buyerStopwatch.setElapsed(3000L);
         return;
      }

      this.finishBuyerSetup();
   }

   private boolean hasActiveSpeed() {
      if (mc.player == null) return false;
      var effect = mc.player.getStatusEffect(StatusEffects.SPEED);
      return effect != null && effect.getDuration() > 300;
   }

   private static boolean isSpeedPotionStack(ItemStack stack) {
      if (stack == null || stack.isEmpty()) return false;
      if (!stack.isOf(Items.POTION) && !stack.isOf(Items.SPLASH_POTION)) return false;
      PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
      if (contents != null) {
         for (var effect : contents.getEffects()) {
            if (effect.getEffectType().equals(StatusEffects.SPEED)) return true;
         }
      }
      String name = MiningServerRules.clean(stack.getName().getString()).toLowerCase(Locale.ROOT);
      return name.contains("стремительност") || name.contains("скорост") || name.contains("swiftness");
   }

   private int findSpeedPotionSlot() {
      int splashFallback = -1;
      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (!isSpeedPotionStack(stack)) continue;
         if (stack.isOf(Items.POTION)) return slot;
         if (splashFallback < 0) splashFallback = slot;
      }
      return splashFallback;
   }

   private void startSpeedPotion() {
      if (!this.useSpeedPotion.isValue() || this.eating || this.hasActiveSpeed()) return;
      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) return;
      int slot = this.findSpeedPotionSlot();
      if (slot < 0) return;

      this.speedPreviousSlot = mc.player.getInventory().getSelectedSlot();
      this.speedSwappedFromSlot = -1;
      int hotbarSlot = slot;
      if (slot > 8) {
         int bulldozer = this.findBulldozerSlot();
         hotbarSlot = 8;
         for (int h = 8; h >= 0; h--) {
            if (h != bulldozer) {
               hotbarSlot = h;
               break;
            }
         }
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, hotbarSlot, SlotActionType.SWAP, mc.player);
         this.speedSwappedFromSlot = slot;
      }
      this.speedHotbarSlot = hotbarSlot;
      mc.player.getInventory().setSelectedSlot(hotbarSlot);
      this.speedStartedMillis = System.currentTimeMillis();
      this.drinkingSpeed = true;
   }

   private boolean updateSpeedPotion() {
      if (!this.drinkingSpeed) return false;
      if (mc.player == null || mc.interactionManager == null
            || this.hasActiveSpeed()
            || System.currentTimeMillis() - this.speedStartedMillis > 2800L) {
         this.stopSpeedPotion();
         return false;
      }
      if (this.speedHotbarSlot < 0 || this.speedHotbarSlot > 8) {
         this.stopSpeedPotion();
         return false;
      }
      if (mc.player.getInventory().getSelectedSlot() != this.speedHotbarSlot) {
         mc.player.getInventory().setSelectedSlot(this.speedHotbarSlot);
      }
      ItemStack held = mc.player.getMainHandStack();
      if (!isSpeedPotionStack(held)) {
         this.stopSpeedPotion();
         return false;
      }
      if (held.isOf(Items.SPLASH_POTION)) {
         mc.player.setPitch(88.0F);
         mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
         mc.player.swingHand(Hand.MAIN_HAND);
         this.stopSpeedPotion();
         return false;
      }
      this.setUsingMainHandItem(true);
      return true;
   }

   private void stopSpeedPotion() {
      if (!this.drinkingSpeed) return;
      this.setUsingMainHandItem(false);
      this.drinkingSpeed = false;
      if (mc.player != null && mc.interactionManager != null
            && mc.player.currentScreenHandler == mc.player.playerScreenHandler) {
         int syncId = mc.player.playerScreenHandler.syncId;
         if (this.speedHotbarSlot >= 0 && this.speedHotbarSlot <= 8
               && mc.player.getInventory().getStack(this.speedHotbarSlot).isOf(Items.GLASS_BOTTLE)) {
            mc.interactionManager.clickSlot(syncId, playerScreenSlot(this.speedHotbarSlot), 1, SlotActionType.THROW, mc.player);
         }
         for (int slot = 0; slot < 36; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(Items.GLASS_BOTTLE)) {
               mc.interactionManager.clickSlot(syncId, playerScreenSlot(slot), 1, SlotActionType.THROW, mc.player);
            }
         }
         if (this.speedSwappedFromSlot >= 9 && this.speedHotbarSlot >= 0 && this.speedHotbarSlot <= 8
               && !mc.player.getInventory().getStack(this.speedHotbarSlot).isEmpty()) {
            mc.interactionManager.clickSlot(syncId, this.speedSwappedFromSlot, this.speedHotbarSlot, SlotActionType.SWAP, mc.player);
         } else if (this.speedPreviousSlot >= 0 && this.speedPreviousSlot <= 8) {
            mc.player.getInventory().setSelectedSlot(this.speedPreviousSlot);
         }
         this.selectBulldozer();
      }
      this.speedHotbarSlot = -1;
      this.speedSwappedFromSlot = -1;
      this.speedPreviousSlot = -1;
      this.speedStartedMillis = 0L;
   }

   private void updateResourceSave() {
      if (mc.world != null && mc.player != null) {
         switch (this.phase) {
            case SAVE_WAIT_ANARCHY:
               this.updateSaveAnarchyArrival();
               break;
            case SAVE_FIND_CHEST:
               this.updateFindSaveChest();
               break;
            case SAVE_DEPOSIT:
               this.updateDeposit();
               break;
            case SAVE_RETURN:
               this.updateSaveReturn();
               break;
            default:
               this.savingResources = false;
         }
      }
   }

   private boolean hasUnblacklistedOre(AutoMine.Ore ore, BlockPos.Mutable scanPosition, Set<BlockPos> blacklist) {
      for (int y = MINE_MIN_Y; y <= MINE_MAX_Y; y++) {
         for (int x = MINE_MIN_X; x <= MINE_MAX_X; x++) {
            for (int z = MINE_MIN_Z; z <= MINE_MAX_Z; z++) {
               scanPosition.set(x, y, z);
               if (mc.world.isChunkLoaded(scanPosition) && !blacklist.contains(scanPosition)) {
                  Block block = mc.world.getBlockState(scanPosition).getBlock();

                  for (Block oreBlock : ore.blocks) {
                     if (block == oreBlock) {
                        return true;
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   private int countCountdownArmorStands() {
      Box bounds = this.getCountdownBounds();
      return mc.world.getEntitiesByClass(ArmorStandEntity.class, bounds, entity -> true).size();
   }

   private Long readResetCountdownMillis() {
      for (ArmorStandEntity armorStand : mc.world.getEntitiesByClass(ArmorStandEntity.class, this.getCountdownBounds(), entity -> true)) {
         if (armorStand.getCustomName() != null) {
            Long countdown = MiningServerRules.countdownMillis(armorStand.getCustomName().getString());
            if (countdown != null) return countdown;
         }
      }
      var stands = mc.world.getEntitiesByClass(ArmorStandEntity.class,
         new Box(MINE_MIN_X, MINE_MIN_Y, MINE_MIN_Z, MINE_MAX_X + 1, MINE_MAX_Y + 12, MINE_MAX_Z + 1).expand(48),
         entity -> entity.getCustomName() != null);
      var titles = stands.stream().filter(entity -> MiningServerRules.isMineTitle(entity.getCustomName().getString())).toList();
      Long result = null;
      double nearest = Double.POSITIVE_INFINITY;
      for (var title : titles) {
         for (var timer : stands) {
            double horizontal = Math.hypot(timer.getX() - title.getX(), timer.getZ() - title.getZ());
            double vertical = Math.abs(timer.getY() - title.getY());
            if (horizontal > 4 || vertical > 8) continue;
            Long countdown = MiningServerRules.countdownMillis(timer.getCustomName().getString());
            double distance = horizontal * 10 + vertical;
            if (countdown != null && distance < nearest) { nearest = distance; result = countdown; }
         }
      }
      if (result != null) return result;
      return null;
   }

   private static boolean isMinableState(BlockState state) {
      return !state.isAir() && state.getFluidState().isEmpty() && state.getBlock() != Blocks.BEDROCK
         && state.getBlock() != Blocks.BARRIER && state.getBlock().getHardness() >= 0.0F;
   }

   private boolean hasMinableBlock(BlockPos.Mutable scanPosition, Set<BlockPos> blacklist) {
      for (int y = MINE_MIN_Y; y <= MINE_MAX_Y; y++) {
         for (int x = MINE_MIN_X; x <= MINE_MAX_X; x++) {
            for (int z = MINE_MIN_Z; z <= MINE_MAX_Z; z++) {
               scanPosition.set(x, y, z);
               if (mc.world.isChunkLoaded(scanPosition) && !blacklist.contains(scanPosition) && isMinableState(mc.world.getBlockState(scanPosition))) {
                  return true;
               }
            }
         }
      }
      return false;
   }

   private void startSelectedOreMining() {
      if (this.digAll.isValue()) {
         if (!this.navigator.getMineProcess().isActive()) {
            this.pathGoal = null;
            this.selectBulldozer();
            this.navigator.mine((pos, state) -> isMinableState(state), this.getCurrentAnarchyBlacklist());
         }
         return;
      }
      if (!this.navigator.getMineProcess().isActive() && this.ore != null) {
         this.pathGoal = null;
         this.selectBulldozer();
         this.navigator.mine(this.ore.blocks, this.getCurrentAnarchyBlacklist());
      }
   }


   public static void blacklistBlock(BlockPos block) {
      try {
         AutoMine module = instance();
         if (module != null
            && module.isState()
            && module.currentAnarchy != null
            && !module.currentAnarchy.isEmpty()) {
            module.getOwnerBlacklists()
               .computeIfAbsent(module.currentAnarchy, anarchy -> new HashSet<>())
               .add(block.toImmutable());
            Long resetMillis = module.resetTimesByAnarchy.get(module.currentAnarchy);
            if (resetMillis != null) {
               module.getOwnerBlacklistResetTimes().putIfAbsent(module.currentAnarchy, resetMillis);
            }
         }
      } catch (Exception ignoredBlacklistFailure) {
      }
   }

   @Override
   public void activate() {
      super.activate();
      this.resetMining();
      this.phase = AutoMine.State.SELECT_MINE;

      MiningServerContext.message(PICKAXE_RECOMMENDATION_MESSAGE, Formatting.RED);
      this.repairPickaxeInOffhand = false;
      this.repairDisabled = false;
      this.buyerConfiguredForVisit = false;
      this.stopSpeedPotion();
      if (!this.ensureRequirements()) return;
      if (!isState()) return;
      this.bridge.ensureStarted();
      if (this.bridge.firstPollComplete() && !this.bridge.getMines().fresh()) this.bridge.refreshNow(false);
      this.setAllowBreakOverride(true);
      this.getOwnerBlacklists().clear();
      this.getOwnerBlacklistResetTimes().clear();
      this.resetTimesByAnarchy.clear();
      this.earliestResetAnarchy = null;
      this.resetResourceSave();
      this.stopSpeedPotion();
      this.stopEating();
      this.saveBaritoneSettings();
      this.configureMiningSettings();
   }

   public static AutoMine getInstance() {
      return instance();
   }

   public boolean controlsBlockBreaking() {
      return this.isState() && this.phase == State.MINING
         && !this.eating && mc.currentScreen == null
         && this.navigator.isActivelyDigging();
   }

   private void restoreBaritoneSettings() { this.navigator.restoreSettings(); }


   @Override
   public void deactivate() {
      super.deactivate();
      Object owner = MiningServerContext.owner();
      if (owner != null) {
         ownersRestrictingMineBounds.remove(owner);
      }
      this.cancelMiningAndPathing();
      if (this.repairPickaxeInOffhand && mc.player != null && mc.interactionManager != null) {
         this.restoreOffhandSphere();
      }
      this.resetMining();
      this.getOwnerBlacklists().clear();
      this.getOwnerBlacklistResetTimes().clear();
      this.resetTimesByAnarchy.clear();
      this.earliestResetAnarchy = null;
      this.resetResourceSave();
      this.stopSpeedPotion();
      this.stopEating();
      this.releaseInteractionKeys();
      this.setAllowBreakOverride(null);
      this.restoreBaritoneSettings();
   }

   private void startResourceSave() {
      this.cancelMiningAndPathing();
      this.returnAnarchy = this.currentAnarchy;
      this.savingResources = true;
      this.saveAnarchyArrived = false;
      this.returningFromSave = false;
      this.returnAnarchyArrived = false;
      this.saveChest = null;
      this.chestOpenAttempts = 0;
      this.transitionOrigin = mc.player.getBlockPos();
      this.transitionDimension = mc.world.getRegistryKey().getValue().toString();
      this.stableArrivalPosition = null;
      String saveAnarchy = this.getSaveAnarchyDigits();
      if (saveAnarchy.isEmpty()) {
         this.savingResources = false;
      } else {
         this.setAllowBreakOverride(false);
         this.sendChatOrCommand("/an" + saveAnarchy);
         this.saveAnarchyStopwatch.reset();
         this.phase = AutoMine.State.SAVE_WAIT_ANARCHY;
      }
   }

   private static String stripNonDigits(String text) {
      return text == null ? "" : text.replaceAll(ANARCHY_NON_DIGITS_REGEX, "");
   }

   private void resetMining() {
      this.ore = null;
      this.selectedOreAvailable = false;
      this.initialDiamondOres = -1;
      this.finishingMine = false;
      this.droppingJunkBatch = false;
      this.skipWarp = false;
      this.pathGoal = null;
      this.pickupTarget = null;
      this.scanStopwatch.reset();
      this.lastMovementPosition = null;
      this.movementStopwatch.reset();
      this.waitingForStuckWarp = false;
   }

   private boolean needsFood() {
      int foodLevel = mc.player.getHungerManager().getFoodLevel();
      boolean lowHealth = mc.player.getHealth() < LOW_HEALTH_FOOD_THRESHOLD;
      return foodLevel < 15 || lowHealth && foodLevel < 20;
   }

   private void scanSelectedOres() {
      this.ore = null;
      this.selectedOreAvailable = false;
      Set<BlockPos> blacklist = this.getCurrentAnarchyBlacklist();
      BlockPos.Mutable scanPosition = new BlockPos.Mutable();
      if (this.digAll.isValue()) {
         this.selectedOreAvailable = this.hasMinableBlock(scanPosition, blacklist);
         return;
      }

      for (AutoMine.Ore ore : AutoMine.Ore.values()) {
         if (this.selectedOres.isSelected(ore.settingLabel) && this.hasUnblacklistedOre(ore, scanPosition, blacklist)) {
            this.ore = ore;
            this.selectedOreAvailable = true;
            return;
         }
      }
   }

   private void updateBlockedOreBlacklist() {
      if (this.isAnarchyMiningState() && mc.player != null && mc.world != null) {
         if (this.currentAnarchy != null && !this.currentAnarchy.isEmpty()) {
            if (this.blockedOreTarget != null && !this.isSelectedOreBlock(mc.world.getBlockState(this.blockedOreTarget).getBlock())) {
               this.blockedOreTarget = null;
            }

            if (this.blockedOreTarget != null) {
               if (this.blockedOreStopwatch.hasElapsedAtLeast(BLOCKED_ORE_TIMEOUT_MILLIS)) {
                  this.getCurrentAnarchyBlacklist().add(this.blockedOreTarget);
                  this.blockedOreTarget = null;
               }
            } else if (this.blockedOreScanStopwatch.hasElapsed(BLOCKED_ORE_SCAN_INTERVAL_MILLIS, true)) {
               BlockPos position = mc.player.getBlockPos();
               Set<BlockPos> blacklist = this.getCurrentAnarchyBlacklist();
               BlockPos.Mutable scanPosition = new BlockPos.Mutable();
               BlockPos nearestOre = null;
               double nearestDistanceSquared = INITIAL_BLOCKED_ORE_DISTANCE_SQUARED;
               int radius = 10;

               for (int offsetX = -radius;
                  offsetX <= radius;
                  offsetX++
               ) {
                  for (int offsetY = -radius;
                     offsetY <= radius;
                     offsetY++
                  ) {
                     for (int offsetZ = -radius;
                        offsetZ <= radius;
                        offsetZ++
                     ) {
                        scanPosition.set(
                           position.getX() + offsetX,
                           position.getY() + offsetY,
                           position.getZ() + offsetZ
                        );
                        if (MineBounds.containsBlock(scanPosition.getX(), scanPosition.getY(), scanPosition.getZ())
                           && !blacklist.contains(scanPosition)
                           && this.isSelectedOreBlock(mc.world.getBlockState(scanPosition).getBlock())) {
                           double distanceSquared = scanPosition.getSquaredDistance(position);
                           if (distanceSquared < nearestDistanceSquared) {
                              nearestDistanceSquared = distanceSquared;
                              nearestOre = scanPosition.toImmutable();
                           }
                        }
                     }
                  }
               }

               if (nearestOre != null) {
                  this.blockedOreTarget = nearestOre;
                  this.blockedOreStopwatch.reset();
               }
            }
         }
      }
   }

   private boolean canTakeMiningBreak() {
      if (mc.player == null || mc.world == null || mc.interactionManager == null) {
         return false;
      }

      if (!this.eating && !mc.interactionManager.isBreakingBlock() && mc.player.isOnGround()) {
         if (!mc.player.isTouchingWater() && !mc.player.isInLava() && !(mc.player.getHealth() < MIN_BREAK_HEALTH)) {
            if (!this.getPlayerBaritone().getMineProcess().isActive()) {
               return false;
            }

            for (PlayerEntity otherPlayer : mc.world.getPlayers()) {
               if (otherPlayer != mc.player
                  && !MiningServerContext.isKnownAccountName(otherPlayer.getName().getString())
                  && otherPlayer.squaredDistanceTo(mc.player) < OTHER_PLAYER_BREAK_DISTANCE_SQUARED) {
                  return false;
               }
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private void updateCurrentAnarchy() {
      String anarchy = MiningServerContext.anarchy();
      if (!anarchy.isEmpty()) {
         if (!anarchy.equals(this.currentAnarchy)) {
            this.buyerConfiguredForVisit = false;
         }
         this.currentAnarchy = anarchy;
      } else if (this.isInHub()) {
         this.currentAnarchy = "";
         this.buyerConfiguredForVisit = false;
      }
   }

   private int findChestSlotForItem(GenericContainerScreenHandler menu, ItemStack stackToPlace, int minNeededSpace) {
      int firstEmpty = -1;
      for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
         Slot slot = menu.slots.get(slotIndex);
         if (slot.inventory != menu.getInventory()) continue;
         ItemStack existing = slot.getStack();
         if (existing.isEmpty()) {
            if (firstEmpty == -1) firstEmpty = slotIndex;
         } else if (ItemStack.areItemsAndComponentsEqual(existing, stackToPlace)
               && existing.getMaxCount() - existing.getCount() >= minNeededSpace) {
            return slotIndex;
         }
      }
      return firstEmpty;
   }

   private boolean hasChestSpaceFor(GenericContainerScreenHandler menu, ItemStack stack) {
      int remaining = stack.getCount();
      for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
         Slot slot = menu.slots.get(slotIndex);
         if (slot.inventory != menu.getInventory()) continue;
         ItemStack existing = slot.getStack();
         if (existing.isEmpty()) return true;
         if (ItemStack.areItemsAndComponentsEqual(existing, stack)) {
            remaining -= Math.max(0, existing.getMaxCount() - existing.getCount());
            if (remaining <= 0) return true;
         }
      }
      return false;
   }

   private Map<Item, Integer> countSingleStubSlots(GenericContainerScreenHandler menu) {
      Map<Item, Integer> singles = new HashMap<>();
      for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
         Slot slot = menu.slots.get(slotIndex);
         if (slot.inventory != mc.player.getInventory()) continue;
         ItemStack stack = slot.getStack();
         if (!stack.isEmpty() && this.isSaveTargetItem(stack.getItem()) && stack.getCount() == 1) {
            singles.merge(stack.getItem(), 1, Integer::sum);
         }
      }
      return singles;
   }

   private void updateDeposit() {
      if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler menu)) {
         this.humanBehavior.saveSplitStage = 0;
         this.chestOpenStopwatch.setElapsed(MISSING_CHEST_MENU_ELAPSED_MILLIS);
         this.phase = AutoMine.State.SAVE_FIND_CHEST;
      } else if (MiningHumanBehavior.PACED_CLICKS_ENABLED) {
         this.updateHumanDeposit(menu);
      } else if (this.depositStopwatch.hasElapsedAtLeast(DEPOSIT_CLICK_INTERVAL_MILLIS)) {
         this.depositStopwatch.reset();
         int containerId = menu.syncId;
         ItemStack carried = menu.getCursorStack();
         if (!carried.isEmpty()) {
            int targetSlot = this.findChestSlotForItem(menu, carried, carried.getCount());
            if (targetSlot != -1) {
               mc.interactionManager.clickSlot(containerId, targetSlot, 0, SlotActionType.PICKUP, mc.player);
            } else {
               this.returningFromSave = false;
               this.phase = AutoMine.State.SAVE_RETURN;
            }
            return;
         }

         Map<Item, Integer> singleStubs = this.countSingleStubSlots(menu);
         // 1. Any item that ALREADY has at least one 1-item stub in inventory: quick-move full extra stacks / extra 1s.
         for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
            Slot slot = menu.slots.get(slotIndex);
            if (slot.inventory != mc.player.getInventory()) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty() || !this.isSaveTargetItem(stack.getItem())) continue;
            int singles = singleStubs.getOrDefault(stack.getItem(), 0);
            boolean depositWholeSlot = (stack.getCount() >= 2 && singles >= 1) || (stack.getCount() == 1 && singles >= 2);
            if (depositWholeSlot) {
               if (!this.hasChestSpaceFor(menu, stack)) {
                  this.returningFromSave = false;
                  this.phase = AutoMine.State.SAVE_RETURN;
                  return;
               }
               mc.interactionManager.clickSlot(containerId, slotIndex, 0, SlotActionType.QUICK_MOVE, mc.player);
               return;
            }
         }

         // 2. Otherwise split a >=2 stack so exactly 1 item stays in inventory and the rest goes to the chest.
         for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
            Slot slot = menu.slots.get(slotIndex);
            if (slot.inventory != mc.player.getInventory()) continue;
            ItemStack stack = slot.getStack();
            if (stack.isEmpty() || !this.isSaveTargetItem(stack.getItem()) || stack.getCount() < 2) continue;
            int targetChestSlot = this.findChestSlotForItem(menu, stack, stack.getCount() - 1);
            if (targetChestSlot == -1) {
               this.returningFromSave = false;
               this.phase = AutoMine.State.SAVE_RETURN;
               return;
            }
            mc.interactionManager.clickSlot(containerId, slotIndex, 0, SlotActionType.PICKUP, mc.player);
            mc.interactionManager.clickSlot(containerId, slotIndex, 1, SlotActionType.PICKUP, mc.player);
            mc.interactionManager.clickSlot(containerId, targetChestSlot, 0, SlotActionType.PICKUP, mc.player);
            return;
         }

         this.returningFromSave = false;
         this.phase = AutoMine.State.SAVE_RETURN;
      }
   }

   private boolean isInsideMineBounds() {
      BlockPos position = mc.player.getBlockPos();
      return MineBounds.containsFeet(position.getX(), position.getY(), position.getZ());
   }

   private boolean isInMineWorkArea() {
      BlockPos pos = mc.player.getBlockPos();
      return pos.getX() >= MINE_MIN_X - 5 && pos.getX() <= MINE_MAX_X + 5
         && pos.getZ() >= MINE_MIN_Z - 5 && pos.getZ() <= MINE_MAX_Z + 5
         && pos.getY() >= MINE_MIN_Y - 2 && pos.getY() <= MineBounds.SURFACE_Y + 3;
   }

   private void saveBaritoneSettings() { this.navigator.captureSettings(); }





   private void swapFoodToHotbar(int inventorySlot, int hotbarSlot) {
      if (inventorySlot >= 9 && inventorySlot <= 35 && hotbarSlot >= 0 && hotbarSlot <= 8) {
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, inventorySlot, hotbarSlot, SlotActionType.SWAP, mc.player);
      }
   }

   private long randomPickaxeUseDelayMillis() {
      return PICKAXE_USE_MIN_DELAY_MILLIS + (long)(Math.random() * PICKAXE_USE_RANDOM_DELAY_RANGE_MILLIS);
   }

   private void stopEating() {
      this.setUsingMainHandItem(false);
      this.humanBehavior.clearClickState();
      this.eating = false;
      this.eatingHotbarSlot = -1;
      this.eatingStartedMillis = 0L;
   }

   private boolean shouldSaveResources() {
      if (!this.saveConfigured()) return false;
      return this.freeInventorySlots() <= 1 && this.hasSaveableItems();
   }

   private void expireBlacklistOnReset() {
      if (this.currentAnarchy != null && !this.currentAnarchy.isEmpty()) {
         Long resetMillis = this.resetTimesByAnarchy.get(this.currentAnarchy);
         if (resetMillis != null) {
            Long blacklistResetMillis = this.getOwnerBlacklistResetTimes().get(this.currentAnarchy);
            if (blacklistResetMillis == null) {
               this.getOwnerBlacklistResetTimes().put(this.currentAnarchy, resetMillis);
            } else {
               if (resetMillis > blacklistResetMillis + BLACKLIST_RESET_THRESHOLD_MILLIS) {
                  Set<BlockPos> blacklist = this.getOwnerBlacklists().get(this.currentAnarchy);
                  if (blacklist != null && !blacklist.isEmpty()) {
                     blacklist.clear();
                  }

                  this.getOwnerBlacklistResetTimes().put(this.currentAnarchy, resetMillis);
               }
            }
         }
      }
   }

   private boolean isBulldozerPickaxe(ItemStack stack) {
      try {
         String customDataText = stack.getComponents().toString();
         if (customDataText != null && customDataText.toLowerCase().contains(BULLDOZER_CUSTOM_DATA_TOKEN)) {
            return true;
         }
      } catch (Throwable ignoredCustomDataFailure) {
      }

      try {
         String displayName = stack.getName().getString();
         if (displayName != null && displayName.toLowerCase().contains(BULLDOZER_DISPLAY_TOKEN)) {
            return true;
         }
      } catch (Throwable ignoredDisplayNameFailure) {
      }

      return false;
   }

   private void updateHumanDeposit(GenericContainerScreenHandler menu) {
      if (this.depositStopwatch.hasElapsedAtLeast(this.humanBehavior.saveClickDelayMillis)) {
         this.depositStopwatch.reset();
         this.humanBehavior.saveClickDelayMillis = this.humanBehavior.sampleSaveClickDelay();
         int containerId = menu.syncId;
         if (this.humanBehavior.saveSplitStage == 1) {
            mc.interactionManager.clickSlot(containerId, this.humanBehavior.saveSourceSlot, 1, SlotActionType.PICKUP, mc.player);
            this.humanBehavior.saveSplitStage = 2;
         } else if (this.humanBehavior.saveSplitStage == 2) {
            ItemStack carried = menu.getCursorStack();
            int targetSlot = carried.isEmpty() ? -1 : this.findChestSlotForItem(menu, carried, carried.getCount());
            this.humanBehavior.saveSplitStage = 0;
            if (targetSlot == -1) {
               this.returningFromSave = false;
               this.phase = AutoMine.State.SAVE_RETURN;
            } else {
               mc.interactionManager.clickSlot(containerId, targetSlot, 0, SlotActionType.PICKUP, mc.player);
            }
         } else {
            ItemStack carried = menu.getCursorStack();
            if (!carried.isEmpty()) {
               int targetSlot = this.findChestSlotForItem(menu, carried, carried.getCount());
               if (targetSlot != -1) {
                  mc.interactionManager.clickSlot(containerId, targetSlot, 0, SlotActionType.PICKUP, mc.player);
               } else {
                  this.returningFromSave = false;
                  this.phase = AutoMine.State.SAVE_RETURN;
               }
               return;
            }

            Map<Item, Integer> singleStubs = this.countSingleStubSlots(menu);
            for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
               Slot slot = menu.slots.get(slotIndex);
               if (slot.inventory != mc.player.getInventory()) continue;
               ItemStack stack = slot.getStack();
               if (stack.isEmpty() || !this.isSaveTargetItem(stack.getItem())) continue;
               int singles = singleStubs.getOrDefault(stack.getItem(), 0);
               boolean depositWholeSlot = (stack.getCount() >= 2 && singles >= 1) || (stack.getCount() == 1 && singles >= 2);
               if (depositWholeSlot) {
                  if (!this.hasChestSpaceFor(menu, stack)) {
                     this.returningFromSave = false;
                     this.phase = AutoMine.State.SAVE_RETURN;
                     return;
                  }
                  mc.interactionManager.clickSlot(containerId, slotIndex, 0, SlotActionType.QUICK_MOVE, mc.player);
                  return;
               }
            }

            for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
               Slot slot = menu.slots.get(slotIndex);
               if (slot.inventory != mc.player.getInventory()) continue;
               ItemStack stack = slot.getStack();
               if (stack.isEmpty() || !this.isSaveTargetItem(stack.getItem()) || stack.getCount() < 2) continue;
               if (this.findChestSlotForItem(menu, stack, stack.getCount() - 1) == -1) {
                  this.returningFromSave = false;
                  this.phase = AutoMine.State.SAVE_RETURN;
                  return;
               }
               mc.interactionManager.clickSlot(containerId, slotIndex, 0, SlotActionType.PICKUP, mc.player);
               this.humanBehavior.saveSourceSlot = slotIndex;
               this.humanBehavior.saveSplitStage = 1;
               return;
            }

            this.returningFromSave = false;
            this.phase = AutoMine.State.SAVE_RETURN;
         }
      }
   }

   private Map<String, Set<BlockPos>> getOwnerBlacklists() {
      Object owner = MiningServerContext.owner();
      synchronized (this.blacklistsByOwner) {
         return this.blacklistsByOwner.computeIfAbsent(owner, blacklistOwnerKey -> new HashMap<>());
      }
   }

   private void startEating(int hotbarSlot) {
      this.cancelMiningAndPathing();
      this.getPlayerBaritone().getInputOverrideHandler().clearAllKeys();
      this.eatingHotbarSlot = hotbarSlot;
      mc.player.getInventory().setSelectedSlot(hotbarSlot);
      this.eatingStartedMillis = System.currentTimeMillis();
      this.humanBehavior.sampleItemUseReactionDelay();
      this.eating = true;
   }

   private double distanceSqToMineBounds(BlockPos pos) {
      int cx = Math.max(MINE_MIN_X, Math.min(MINE_MAX_X, pos.getX()));
      int cy = Math.max(MINE_MIN_Y, Math.min(MINE_MAX_Y, pos.getY()));
      int cz = Math.max(MINE_MIN_Z, Math.min(MINE_MAX_Z, pos.getZ()));
      return pos.getSquaredDistance(cx, cy, cz);
   }

   private boolean isWithinMineRadius(double blocks) {
      if (mc.player == null || mc.world == null || !mc.world.isChunkLoaded(MINE_CENTER)) return false;
      return this.distanceSqToMineBounds(mc.player.getBlockPos()) <= blocks * blocks;
   }

   private void approachMine() {
      if (this.isWithinMineRadius(15.0)) {
         this.cancelMiningAndPathing();
         this.skipWarp = true;
         this.warpAttempts = 0;
         this.entrance = null;
         this.mineWarpStopwatch.reset();
         this.phase = State.WARP_WAIT;
         this.startSpeedPotion();
      } else {
         this.warpToMine();
      }
   }

   private void warpToMine() {
      this.cancelMiningAndPathing();
      this.skipWarp = false;
      this.sendChatOrCommand(WARP_COMMAND);
      this.mineWarpStopwatch.reset();
      this.warpAttempts++;
      this.entrance = null;
      this.phase = State.WARP_WAIT;
      this.startSpeedPotion();
   }

   private void updateMineWarp() {
      if (this.updateSpeedPotion()) return;
      if (this.shouldConfigureBuyer()) {
         this.startBuyerSetup();
         return;
      }
      if (this.skipWarp) {
         this.skipWarp = false;
         if (this.selectedReset.leftMillis() > 0) this.mineHasReset();
         if ((this.isInsideMineBounds() || this.atMineEntrance()) && this.mineHasReset()) {
            this.resetConfirmed = true;
            this.phase = State.MINING;
            this.movementStopwatch.reset();
            this.lastMovementPosition = mc.player.getBlockPos();
            this.startSelectedOreMining();
            return;
         }
         this.phase = State.DESCEND;
         this.descentWatch.setElapsed(1000);
         this.updateDescent();
         return;
      }
      if (!this.mineWarpStopwatch.hasElapsedAtLeast(750)) return;
      if (this.nearMine() && mc.player.squaredDistanceTo(Vec3d.ofCenter(MINE_CENTER)) < 36 * 36
            && this.earliestResetAnarchy.equals(MiningServerContext.anarchy())) {
         this.phase = State.DESCEND;
         if (this.selectedReset.leftMillis() > 0) this.mineHasReset();
         this.descentWatch.setElapsed(1000);
         this.updateDescent();
      } else if (this.mineWarpStopwatch.hasElapsedAtLeast(WARP_INTERVAL_MILLIS)) {
         this.stopSpeedPotion();
         if (this.warpAttempts < 3) this.warpToMine();
         else this.abandonApproach("Не удалось попасть на /warp mine");
      }
   }

   private void abandonApproach(String message) {
      this.cancelMiningAndPathing();
      MiningServerContext.message(message, Formatting.YELLOW);
      this.phase = State.SELECT_MINE;
   }

   private boolean atMineEntrance() {
      BlockPos pos = mc.player.getBlockPos();
      return MineEntrance.atBottom(pos.getX(), pos.getY(), pos.getZ());
   }

   private void updateDescent() {
      if (this.updateSpeedPotion()) return;
      if (this.atMineEntrance() && mc.player.isOnGround()) {
         this.cancelMiningAndPathing();
         this.phase = State.WAIT_RESET;
         this.resetScanWatch.reset();
         this.updateWaitForReset();
         return;
      }
      if (this.entrance != null) {
         if (this.navigator.getPathingBehavior().isPathing() && !this.descentWatch.hasElapsedAtLeast(15000)) return;
         this.cancelMiningAndPathing();
         this.skippedEntrances |= 1 << this.entrance.ordinal();
         this.entrance = null;
      }
      if (!this.descentWatch.hasElapsed(500, true)) return;
      this.entrance = this.navigator.descend(this.skippedEntrances);
      if (this.entrance == null && this.mineWarpStopwatch.hasElapsedAtLeast(WARP_INTERVAL_MILLIS)) {
         if (this.warpAttempts >= 3) this.abandonApproach("Не найден проход к нижней площадке");
         else {
            this.skippedEntrances = 0;
            this.warpToMine();
         }
      }
   }

   public AutoMine() {
      super("AutoMine", "Auto Mine", ModuleCategory.MISC);
      this.selectedOres = new MultiSelectSetting(ORES_LABEL, "Ресурсы для добычи").value(DEBRIS_LABEL, DIAMONDS_LABEL, GOLD_LABEL, LAPIS_LABEL, REDSTONE_LABEL, IRON_LABEL, COAL_LABEL);
      this.saveAnarchy = new TextSetting(SAVE_ANARCHY_LABEL, "Номер анархии базы для сейва ресурсов и починки кирки").setText(SAVE_ANARCHY_DEFAULT);
      this.phase = AutoMine.State.SELECT_MINE;
      this.humanBehavior = new MiningHumanBehavior();
      this.scanStopwatch = new MiningStopwatch();
      this.statusLogStopwatch = new MiningStopwatch();
      this.mineWarpStopwatch = new MiningStopwatch();
      this.anarchySwitchStopwatch = new MiningStopwatch();
      this.armorStandCountStopwatch = new MiningStopwatch();
      this.currentAnarchy = "";
      this.resetTimesByAnarchy = new HashMap<>();
      this.earliestResetAnarchy = null;
      this.ore = null;
      this.selectedOreAvailable = false;
      this.pathGoal = null;
      this.pickupTarget = null;
      this.blacklistsByOwner = new WeakHashMap<>();
      this.blacklistResetTimesByOwner = new WeakHashMap<>();
      this.savingResources = false;
      this.saveAnarchyArrived = false;
      this.returningFromSave = false;
      this.returnAnarchyArrived = false;
      this.saveChest = null;
      this.transitionOrigin = null;
      this.stableArrivalPosition = null;
      this.transitionDimension = "";
      this.returnAnarchy = "";
      this.resourcesBeforeDeposit = 0;
      this.chestOpenAttempts = 0;
      this.saveAnarchyStopwatch = new MiningStopwatch();
      this.chestOpenStopwatch = new MiningStopwatch();
      this.depositStopwatch = new MiningStopwatch();
      this.saveReturnStopwatch = new MiningStopwatch();
      this.eating = false;
      this.eatingHotbarSlot = -1;
      this.eatingStartedMillis = 0L;
      this.foodSwapStopwatch = new MiningStopwatch();
      this.movementStopwatch = new MiningStopwatch();
      this.stuckWarpStopwatch = new MiningStopwatch();
      this.lastMovementPosition = null;
      this.waitingForStuckWarp = false;
      this.blockedOreStopwatch = new MiningStopwatch();
      this.blockedOreScanStopwatch = new MiningStopwatch();
      this.blockedOreTarget = null;
      this.stalledPathCancelStopwatch = new MiningStopwatch();
      this.pickaxeUseStopwatch = new MiningStopwatch();
      this.pickaxeUseDelayMillis = this.randomPickaxeUseDelayMillis();
      this.unusedStopwatch = new MiningStopwatch();
      this.anarchySwitchAttempts = 0;
      this.digAll = new BooleanSetting("Копать всё", "Вскапывать всю шахту 21x21, а не только выбранные руды").setValue(true);
      this.eliteOnly = new BooleanSetting("Только миф. и лег.", "Лутать только мифические и легендарные шахты").setValue(false);
      this.maxCooldown = new ValueSetting("КД шахты до", "За сколько секунд до обновления шахты начинать путь к ней").setValue(45.0F).range(5.0F, 300.0F).step(5.0F);
      this.useSpeedPotion = new BooleanSetting("Использовать скорость", "Пить зелье скорости (стремительности) после /warp mine во время телепортации").setValue(false);
      this.autoSell = new BooleanSetting("Продавать в /buyer", "Включать авто-скупку выбранных ресурсов через /buyer (клавиша Q)").setValue(false);
      this.sellOres = new MultiSelectSetting("Продавать", "Какие руды продавать в /buyer и не сейвить на базу")
            .value(BuyerOre.COAL.label, BuyerOre.LAPIS.label, BuyerOre.REDSTONE.label, BuyerOre.IRON.label, BuyerOre.GOLD.label, BuyerOre.DIAMOND.label);
      this.sellOres.visible(() -> this.autoSell.isValue());
      this.setup(this.selectedOres, this.digAll, this.eliteOnly, this.maxCooldown, this.useSpeedPotion,
            this.autoSell, this.sellOres, this.saveAnarchy);
      this.selectedOres.visible(() -> !this.digAll.isValue());
   }

   private void resumeAfterResourceSave() {
      this.savingResources = false;
      this.returningFromSave = false;
      this.saveAnarchyArrived = false;
      this.returnAnarchyArrived = false;
      this.saveChest = null;
      this.scanStopwatch.reset();
      this.phase = AutoMine.State.SCAN_ON_START;
   }

   private boolean pathToBlock(BlockPos block) {
      if (block == null) return false;
      if (mc.player.squaredDistanceTo(Vec3d.ofCenter(block)) <= 1.0) return true;
      if (!block.equals(this.pathGoal) || !this.navigator.getCustomGoalProcess().isActive()) {
         this.pathGoal = block.toImmutable();
         this.navigator.getCustomGoalProcess().setGoalAndPath(new MineNavigator.GoalBlock(block.getX(), block.getY(), block.getZ()));
      }
      return false;
   }


   private void configureMiningSettings() { this.navigator.configureMining(); }


   public String getSessionStatus() { return this.phase.name() + (this.ore == null ? "" : " · " + this.ore.settingLabel); }


   private boolean isSaveAnarchy() {
      String saveAnarchy = stripNonDigits(this.saveAnarchy.getText());
      return !saveAnarchy.isEmpty() && saveAnarchy.equals(stripNonDigits(this.currentAnarchy));
   }

   private void cancelStalledPath() {
      try {
         MineNavigator baritone = this.getPlayerBaritone();
         if (baritone == null) {
            return;
         }

         boolean pathOrMineActive = baritone.getMineProcess().isActive()
            || baritone.getPathingBehavior().isPathing()
            || baritone.getCustomGoalProcess().isActive();
         if (!pathOrMineActive) {
            return;
         }

         if (!this.stalledPathCancelStopwatch.hasElapsed(STALLED_PATH_CANCEL_INTERVAL_MILLIS, true)) {
            return;
         }

         MiningServerContext.trace(STALLED_PATH_TRACE_CHANNEL, "стадия " + this.phase + " не двигается, а Baritone активен — гашу");
         this.cancelMiningAndPathing();
         baritone.getInputOverrideHandler().clearAllKeys();
      } catch (Throwable ignoredCancelFailure) {
      }
   }

   private boolean isBoundedMiningState() {
      return this.phase == AutoMine.State.SCAN_ON_START || this.phase == AutoMine.State.MINING || this.phase == AutoMine.State.PICKUP;
   }

   private BlockPos findNearbyChest(int radius) {
      BlockPos position = mc.player.getBlockPos();
      BlockPos nearestChest = null;
      double nearestDistanceSquared = INITIAL_CHEST_DISTANCE_SQUARED;

      for (int offsetX = -radius; offsetX <= radius; offsetX++) {
         for (int offsetY = -radius; offsetY <= radius; offsetY++) {
            for (int offsetZ = -radius; offsetZ <= radius; offsetZ++) {
               BlockPos candidate = position.add(
                  offsetX, offsetY, offsetZ
               );
               if (!mc.world.isChunkLoaded(candidate)) continue;
               Block block = mc.world.getBlockState(candidate).getBlock();
               if ((block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST) && !this.isExperienceChest(candidate)) {
                  double distanceSquared = position.getSquaredDistance(candidate);
                  if (distanceSquared < nearestDistanceSquared) {
                     nearestDistanceSquared = distanceSquared;
                     nearestChest = candidate;
                  }
               }
            }
         }
      }

      return nearestChest;
   }

   private void updateFindSaveChest() {
      if (this.saveChest == null) {
         this.saveChest = this.findNearbyChest(5);
         if (this.saveChest != null) {
            this.chestOpenStopwatch.setElapsed(INITIAL_CHEST_OPEN_ELAPSED_MILLIS);
         }
      }

      if (this.saveChest == null) {
         if (this.saveAnarchyStopwatch.hasElapsedAtLeast(CHEST_FIND_TIMEOUT_MILLIS)) {
            this.returningFromSave = false;
            this.phase = AutoMine.State.SAVE_RETURN;
         }
      } else if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) {
         this.cancelMiningAndPathing();
         this.resourcesBeforeDeposit = this.countResourceItems();
         this.depositStopwatch.reset();
         this.phase = AutoMine.State.SAVE_DEPOSIT;
      } else if (mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(this.saveChest)) > mc.player.getBlockInteractionRange() * mc.player.getBlockInteractionRange()) {
         this.pathToBlock(this.saveChest);
      } else if (!MiningHumanBehavior.HUMAN_AIM_ENABLED) {
         if (this.chestOpenStopwatch.hasElapsed(CHEST_OPEN_INTERVAL_MILLIS, true)) {
            if (++this.chestOpenAttempts > 3) {
               this.returningFromSave = false;
               this.phase = AutoMine.State.SAVE_RETURN;
               return;
            }

            this.lookAtBlock(this.saveChest);
            BlockHitResult directHit = new BlockHitResult(Vec3d.ofCenter(this.saveChest), Direction.UP, this.saveChest, false);
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, directHit);
         }
      } else {
         BlockHitResult suggestedHit = MiningHumanBehavior.findVisibleBlockHit(this.saveChest);
         this.humanBehavior.aimAtPoint(this.humanBehavior.getAimPointOnFace(this.saveChest, suggestedHit));
         BlockHitResult reachableHit = this.humanBehavior.getSafeBlockHit(this.saveChest, mc.player.getBlockInteractionRange());
         boolean allowFallbackHit = reachableHit == null && this.humanBehavior.hasAimedAtBlockLongerThan(this.saveChest, CHEST_INTERACTION_FALLBACK_WAIT_MILLIS);
         if ((reachableHit != null || allowFallbackHit) && this.chestOpenStopwatch.hasElapsedAtLeast(HUMAN_CHEST_OPEN_INTERVAL_MILLIS)) {
            this.chestOpenStopwatch.reset();
            if (++this.chestOpenAttempts > 3) {
               this.returningFromSave = false;
               this.phase = AutoMine.State.SAVE_RETURN;
               return;
            }

            MiningHumanBehavior.useMainHandOnBlock(reachableHit != null ? reachableHit : MiningHumanBehavior.getBlockHitOrFallback(this.saveChest));
         }
      }
   }

   private Set<BlockPos> getCurrentAnarchyBlacklist() {
      if (this.currentAnarchy != null && !this.currentAnarchy.isEmpty()) {
         this.expireBlacklistOnReset();
         return this.getOwnerBlacklists().computeIfAbsent(this.currentAnarchy, anarchy -> new HashSet<>());
      } else {
         return Collections.emptySet();
      }
   }

   public static boolean isOutsideRestrictedMineBounds(int x, int y, int z) {
      AutoMine module = instance();
      return module != null && module.isState() && !ownersRestrictingMineBounds.isEmpty()
         && !MineBounds.containsBlock(x, y, z);
   }

   private int countResourceItems() {
      int count = 0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (this.isSaveTargetItem(stack.getItem())) {
            count += stack.getCount();
         }
      }

      return count;
   }

   private boolean mineHasReset() {
      if (this.resetConfirmed) return true;
      long remaining = this.selectedReset.leftMillis();
      if (remaining > 0) {
         if (this.beforeReset.isEmpty()) {
            // Sample both bottom layers across the mine. Removing ore alone isn't a refill.
            for (int x = MINE_MIN_X; x <= MINE_MAX_X; x += 4) {
               for (int z = MINE_MIN_Z; z <= MINE_MAX_Z; z += 4) {
                  for (int y = MINE_MIN_Y; y <= MINE_MIN_Y + 1; y++) {
                     BlockPos pos = new BlockPos(x, y, z);
                     if (mc.world.isChunkLoaded(pos)) this.beforeReset.put(pos, mc.world.getBlockState(pos).getBlock());
                  }
               }
            }
         }
         return false;
      }
      int replaced = 0;
      for (var entry : this.beforeReset.entrySet()) {
         if (!mc.world.isChunkLoaded(entry.getKey())) continue;
         BlockState state = mc.world.getBlockState(entry.getKey());
         if (isMinableState(state) && state.getBlock() != entry.getValue() && ++replaced >= 3) return true;
      }
      // A late arrival may have missed the block changes. Verify the next timer for this anarchy.
      var feed = this.bridge.getMines();
      if (feed.fresh() && feed.updatedAtMs() >= this.selectedReset.resetAt()) {
         for (Mine mine : feed.mines()) {
            if (mine.anarchy() == this.selectedReset.anarchy() && mine.resetAt() > this.selectedReset.resetAt() + 5000) return true;
         }
      }
      Long timer = this.resetTimesByAnarchy.get(this.earliestResetAnarchy);
      if (timer != null && timer > this.selectedReset.resetAt() + 5000) return true;
      if (this.beforeReset.isEmpty() && remaining <= -1500) {
         this.scanSelectedOres();
         return this.selectedOreAvailable;
      }
      if (!this.beforeReset.isEmpty() && remaining <= -6000) {
         int filled = 0;
         for (BlockPos pos : this.beforeReset.keySet()) {
            if (mc.world.isChunkLoaded(pos) && isMinableState(mc.world.getBlockState(pos))) filled++;
         }
         if (filled >= Math.max(3, this.beforeReset.size() / 2)) return true;
      }
      return false;
   }

   private void updateWaitForReset() {
      if (!this.atMineEntrance() || !mc.player.isOnGround()) {
         this.entrance = null;
         this.phase = State.DESCEND;
         return;
      }
      if (!this.earliestResetAnarchy.equals(MiningServerContext.anarchy())) return;
      if (!this.mineHasReset()) {
         if (this.selectedReset.leftMillis() < -45000) this.abandonApproach("Не удалось подтвердить обновление шахты");
         return;
      }
      if (!this.resetConfirmed) {
         this.resetConfirmed = true;
         this.initialDiamondOres = -1;
         this.finishingMine = false;
         this.resetScanWatch.reset();
         this.beforeReset.clear();
      }
      this.getOwnerBlacklists().remove(this.earliestResetAnarchy);
      this.blockedOreTarget = null;
      this.scanSelectedOres();
      if (!this.selectedOreAvailable) {
         if (this.resetScanWatch.hasElapsedAtLeast(3000)) {
            this.phase = State.SELECT_MINE;
         }
         return;
      }
      this.phase = State.MINING;
      this.setAllowBreakOverride(true);
      this.movementStopwatch.reset();
      this.lastMovementPosition = mc.player.getBlockPos();
      this.startSelectedOreMining();
   }

   public static boolean isConfiguredOreItem(Item item) {
      AutoMine module;
      try {
         module = instance();
      } catch (Exception ignoredModuleLookupFailure) {
         return false;
      }

      if (module == null) {
         return false;
      }

      for (AutoMine.Ore ore : AutoMine.Ore.values()) {
         if (module.selectedOres.isSelected(ore.settingLabel)) {
            for (Item oreItem : ore.items) {
               if (item == oreItem) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void updateAutoEat() {
      if (this.eating) {
         if (this.eatingStartedMillis != 0L && System.currentTimeMillis() - this.eatingStartedMillis <= EAT_TIMEOUT_MILLIS) {
            if (this.eatingHotbarSlot >= 0 && this.eatingHotbarSlot <= 8 && mc.player.getInventory().getSelectedSlot() != this.eatingHotbarSlot) {
               mc.player.getInventory().setSelectedSlot(this.eatingHotbarSlot);
            }

            if (!this.hasFoodComponent(mc.player.getMainHandStack().getItem())) {
               this.stopEating();
            } else if (!MiningHumanBehavior.REACTIONS_ENABLED || System.currentTimeMillis() - this.eatingStartedMillis >= this.humanBehavior.itemUseReactionDelayMillis) {
               this.setUsingMainHandItem(true);
               if (mc.player.getHungerManager().getFoodLevel() >= 20) {
                  this.stopEating();
               }
            }
         } else {
            this.stopEating();
         }
      } else if (!this.needsFood()) {
         this.humanBehavior.clearClickState();
      } else {
         int foodSlot = this.findFoodSlot();
         if (foodSlot == -1) {
            this.humanBehavior.clearClickState();
         } else if (foodSlot > 8) {
            if (MiningHumanBehavior.PACED_CLICKS_ENABLED) {
               if (!this.humanBehavior.hasPerformedClick()) {
                  this.cancelMiningAndPathing();
                  this.getPlayerBaritone().getInputOverrideHandler().clearAllKeys();
                  this.humanBehavior.markClickPerformed();
               } else {
                  Vec3d velocity = mc.player.getVelocity();
                  if (!(
                        Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z)
                           > FOOD_SWAP_MOVEMENT_THRESHOLD
                     )
                     || this.humanBehavior.hasTimeSinceClick(FOOD_SWAP_WAIT_MILLIS)) {
                     if (this.humanBehavior.isInteractionReady()) {
                        this.swapFoodToHotbar(foodSlot, 2);
                        this.humanBehavior.scheduleInteractionDelay();
                     }
                  }
               }
            } else {
               if (this.foodSwapStopwatch.hasElapsed(FOOD_SWAP_INTERVAL_MILLIS, true)) {
                  this.moveFoodToHotbarByClicks(foodSlot, 2);
               }
            }
         } else if (!MiningHumanBehavior.PACED_CLICKS_ENABLED || !this.humanBehavior.hasPerformedClick() || !this.humanBehavior.waitForClickCooldown()) {
            this.startEating(foodSlot);
         }
      }
   }

   private boolean isSelectedSaveItem(Item item) {
      if (this.digAll.isValue()) {
         return isDepositItem(item);
      }
      for (AutoMine.Ore ore : AutoMine.Ore.values()) {
         if (this.selectedOres.isSelected(ore.settingLabel)) {
            for (Item oreItem : ore.items) {
               if (item == oreItem) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private boolean nearMine() {
      return mc.world.isChunkLoaded(MINE_CENTER) && mc.player.squaredDistanceTo(Vec3d.ofCenter(MINE_CENTER)) <= 4096;
   }

   private boolean prepareMineScan() {
      if (this.nearMine()) return true;
      if (this.mineWarpStopwatch.hasElapsed(WARP_INTERVAL_MILLIS, true)) {
         this.cancelMiningAndPathing();
         this.sendChatOrCommand(WARP_COMMAND);
      }
      return false;
   }

   private boolean isSelectedOreBlock(Block block) {
      if (this.digAll.isValue()) {
         return isMinableState(block.getDefaultState());
      }
      for (AutoMine.Ore ore : AutoMine.Ore.values()) {
         if (this.selectedOres.isSelected(ore.settingLabel)) {
            for (Block oreBlock : ore.blocks) {
               if (oreBlock == block) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void updateEnterAnarchy() {
      if (this.earliestResetAnarchy == null) {
         this.phase = AutoMine.State.SELECT_MINE;
      } else {
         this.updateCurrentAnarchy();
         if (this.earliestResetAnarchy.equals(MiningServerContext.anarchy())) {
            this.approachMine();
         } else {
            if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.anarchySwitchStopwatch.hasElapsedRandomized(ENTRY_SWITCH_RANDOM_BASE_MILLIS, ENTRY_SWITCH_RANDOM_RANGE_MILLIS) : this.anarchySwitchStopwatch.hasElapsed(ENTRY_SWITCH_INTERVAL_MILLIS, true)) {
               if (++this.anarchySwitchAttempts >= 15) {
                  this.anarchySwitchAttempts = 0;
                  MiningServerContext.trace(ENTRY_TRACE_CHANNEL, "на " + this.earliestResetAnarchy + " не попасть за 15 попыток — выбираю следующую шахту");
                  this.earliestResetAnarchy = null;
                  this.phase = AutoMine.State.SELECT_MINE;
                  return;
               }

               this.sendChatOrCommand("/an" + this.earliestResetAnarchy);
            }
         }
      }
   }

   private MineNavigator getPlayerBaritone() { return this.navigator; }


   private Map<String, Long> getOwnerBlacklistResetTimes() {
      Object owner = MiningServerContext.owner();
      synchronized (this.blacklistResetTimesByOwner) {
         return this.blacklistResetTimesByOwner.computeIfAbsent(owner, resetTimesOwnerKey -> new HashMap<>());
      }
   }

   private boolean hasPickupAt(BlockPos block) {
      Box bounds = new Box(block).expand(PICKUP_TARGET_SEARCH_RADIUS);

      for (ItemEntity itemEntity : mc.world.getEntitiesByClass(ItemEntity.class, bounds, entity -> true)) {
         if (this.isSelectedPickupItem(itemEntity.getStack().getItem())) {
            return true;
         }
      }

      return false;
   }

   private void updateSaveReturn() {
      if (!this.returningFromSave && this.dropJunkTick()) {
         return;
      }
      if (!this.returningFromSave) {
         if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) {
            mc.player.closeHandledScreen();
         }

         if (mc.currentScreen != null) {
            mc.setScreen(null);
         }

         int depositedItems = Math.max(0, this.resourcesBeforeDeposit - this.countResourceItems());
         if (this.returnAnarchy == null || this.returnAnarchy.isEmpty()) {
            this.setAllowBreakOverride(true);
            this.resetResourceSave();
            this.phase = AutoMine.State.SELECT_MINE;
            return;
         }

         this.setAllowBreakOverride(true);
         this.sendChatOrCommand("/an" + this.returnAnarchy);
         this.returningFromSave = true;
         this.returnAnarchyArrived = false;
         this.transitionOrigin = mc.player.getBlockPos();
         this.transitionDimension = mc.world.getRegistryKey().getValue().toString();
         this.stableArrivalPosition = null;
         this.saveReturnStopwatch.reset();
      } else {
         BlockPos position = mc.player.getBlockPos();
         String dimension = mc.world.getRegistryKey().getValue().toString();
         if (!this.returnAnarchyArrived) {
            boolean arrived = !dimension.equals(this.transitionDimension)
               || this.transitionOrigin != null && Math.sqrt(this.transitionOrigin.getSquaredDistance(position)) > RETURN_ARRIVAL_DISTANCE_THRESHOLD;
            if (arrived) {
               this.returnAnarchyArrived = true;
               this.stableArrivalPosition = position;
               this.saveReturnStopwatch.reset();
            } else if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.saveReturnStopwatch.hasElapsedRandomized(RETURN_SWITCH_RANDOM_BASE_MILLIS, RETURN_SWITCH_RANDOM_RANGE_MILLIS) : this.saveReturnStopwatch.hasElapsed(RETURN_SWITCH_INTERVAL_MILLIS, true)) {
               this.sendChatOrCommand("/an" + this.returnAnarchy);
            }
         } else {
            if (this.stableArrivalPosition == null || Math.sqrt(this.stableArrivalPosition.getSquaredDistance(position)) > RETURN_STABLE_DISTANCE_THRESHOLD) {
               this.stableArrivalPosition = position;
               this.saveReturnStopwatch.reset();
               return;
            }

            if (MiningHumanBehavior.IDLE_LOOK_ENABLED && this.canPerformIdleBehavior()) {
               this.humanBehavior.updateIdleLook(null, false);
            }

            if ((MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.saveReturnStopwatch.hasElapsedCached(() -> this.humanBehavior.sampleTriangularDelay(RETURN_HUMAN_SETTLE_MIN_MILLIS, RETURN_HUMAN_SETTLE_MAX_MILLIS)) : this.saveReturnStopwatch.hasElapsedAtLeast(RETURN_SETTLE_MILLIS)) && this.currentAnarchy.equals(this.returnAnarchy)) {
               this.resumeAfterResourceSave();
            } else if (this.saveReturnStopwatch.hasElapsedAtLeast(RETURN_SETTLE_TIMEOUT_MILLIS)) {
               this.resumeAfterResourceSave();
            }
         }
      }
   }

   private boolean isInHub() { return MiningServerContext.isHub(); }


   private void updateResetTimes() {
      if (!this.currentAnarchy.isEmpty()) {
         Long countdownMillis = this.readResetCountdownMillis();
         if (countdownMillis != null) {
            this.resetTimesByAnarchy.put(this.currentAnarchy, System.currentTimeMillis() + countdownMillis);
         }

         if (this.armorStandCountStopwatch.hasElapsed(ARMOR_STAND_COUNT_INTERVAL_MILLIS, true) && !this.isInHub()) {
            int unusedArmorStandCount = this.countCountdownArmorStands();
         }
      }
   }

   private void updateSaveAnarchyArrival() {
      BlockPos position = mc.player.getBlockPos();
      String dimension = mc.world.getRegistryKey().getValue().toString();
      if (!this.saveAnarchyArrived) {
         boolean arrived = !dimension.equals(this.transitionDimension)
            || this.transitionOrigin != null && Math.sqrt(this.transitionOrigin.getSquaredDistance(position)) > SAVE_ARRIVAL_DISTANCE_THRESHOLD;
         if (arrived) {
            this.saveAnarchyArrived = true;
            this.stableArrivalPosition = position;
            this.saveAnarchyStopwatch.reset();
         } else if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.saveAnarchyStopwatch.hasElapsedRandomized(SAVE_SWITCH_RANDOM_BASE_MILLIS, SAVE_SWITCH_RANDOM_RANGE_MILLIS) : this.saveAnarchyStopwatch.hasElapsed(SAVE_SWITCH_INTERVAL_MILLIS, true)) {
            this.sendChatOrCommand("/an" + this.getSaveAnarchyDigits());
         }
      } else {
         if (this.stableArrivalPosition == null || Math.sqrt(this.stableArrivalPosition.getSquaredDistance(position)) > SAVE_STABLE_DISTANCE_THRESHOLD) {
            this.stableArrivalPosition = position;
            this.saveAnarchyStopwatch.reset();
            return;
         }

         if (MiningHumanBehavior.IDLE_LOOK_ENABLED && this.canPerformIdleBehavior()) {
            this.humanBehavior.updateIdleLook(null, false);
         }

         if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.saveAnarchyStopwatch.hasElapsedCached(() -> this.humanBehavior.sampleTriangularDelay(SAVE_HUMAN_SETTLE_MIN_MILLIS, SAVE_HUMAN_SETTLE_MAX_MILLIS)) : this.saveAnarchyStopwatch.hasElapsedAtLeast(SAVE_ARRIVAL_SETTLE_MILLIS)) {
            this.saveChest = null;
            this.chestOpenAttempts = 0;
            this.chestOpenStopwatch.reset();
            this.saveAnarchyStopwatch.reset();
            this.phase = AutoMine.State.SAVE_FIND_CHEST;
         }
      }
   }




   private void updateInitialScan() {
      if (this.needsRepair()) {
         this.startRepair();
         return;
      }
      if (!this.prepareMineScan()) {
         return;
      }
      this.scanSelectedOres();
      if (this.selectedOreAvailable && (this.digAll.isValue() || this.ore != null)) {
         if (this.performArrivalBehavior()) {
            return;
         }

         this.resetConfirmed = true;
         this.phase = AutoMine.State.MINING;
      } else {
         this.phase = AutoMine.State.SELECT_MINE;
      }
   }

   private static Vec3d getArrivalLookPosition() {
      return Vec3d.ofCenter(MINE_CENTER);
   }

   private void cancelMiningAndPathing() {
      MineNavigator baritone = this.getPlayerBaritone();
      baritone.getPathingBehavior().cancelEverything();
         baritone.getMineProcess().cancel();
   }

   private int findEmptyChestSlot(GenericContainerScreenHandler menu) {
      for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
         Slot slot = menu.slots.get(slotIndex);
         if (slot.inventory == menu.getInventory() && slot.getStack().isEmpty()) {
            return slotIndex;
         }
      }

      return -1;
   }

   private void moveFoodToHotbarByClicks(int inventorySlot, int hotbarSlot) {
      if (inventorySlot >= 0 && hotbarSlot >= 0 && hotbarSlot <= 8) {
         int containerId = mc.player.playerScreenHandler.syncId;
         int sourceSlot = inventorySlot;
         int targetSlot = 36 + hotbarSlot;
         mc.interactionManager.clickSlot(containerId, sourceSlot, 0, SlotActionType.PICKUP, mc.player);
         mc.interactionManager.clickSlot(containerId, targetSlot, 0, SlotActionType.PICKUP, mc.player);
         mc.interactionManager.clickSlot(containerId, sourceSlot, 0, SlotActionType.PICKUP, mc.player);
         this.foodSwapStopwatch.reset();
      }
   }




   private boolean startSaveIfNeeded() {
      if (this.shouldSaveResources()) {
         this.startResourceSave();
         return true;
      } else {
         return false;
      }
   }

   private boolean hasFoodComponent(Item item) {
      return new ItemStack(item).contains(DataComponentTypes.FOOD);
   }

   @EventHandler
   public void onPlayerUpdate(TickEvent event) {
      if (mc.world != null && mc.player != null && mc.interactionManager != null) {
         if (MiningServerContext.checkSupportedServer(this)) {
            if (mc.player.age % 40 == 0 && !this.ensureRequirements()) {
               return;
            }
            this.humanBehavior.bindBehaviorContext(this.phase);
            this.setAllowBreakOverride(!this.shouldPreventBreaking());
            Object owner = MiningServerContext.owner();
            if (owner != null) {
               if (this.isBoundedMiningState()) {
                  ownersRestrictingMineBounds.add(owner);
               } else {
                  ownersRestrictingMineBounds.remove(owner);
               }
            }

            if ((this.phase == State.DESCEND || this.phase == State.BUYER_SETUP || this.phase == State.WAIT_RESET)
                  && !this.earliestResetAnarchy.equals(MiningServerContext.anarchy())) {
               this.cancelMiningAndPathing();
               this.phase = State.ENTER_ANARCHY;
               this.anarchySwitchStopwatch.reset();
               return;
            }
            if (!this.updateStuckRecovery()) {
               if (!this.eating && this.phase == State.MINING && !this.shouldPreventBreaking()) {
                  this.breakHeadObstruction();
               }

               this.updateCurrentAnarchy();
               this.updateBlockedOreBlacklist();
               this.updateResetTimes();
               if (this.savingResources) {
                  this.updateResourceSave();
               } else if (!this.isInHub() && this.isSaveAnarchy() && this.isAnarchyMiningState()) {
                  MineNavigator baritone = this.getPlayerBaritone();
                  if (baritone != null) {
                     baritone.getPathingBehavior().cancelEverything();
                     baritone.getMineProcess().cancel();
                  }

                  this.pathGoal = null;
                  this.phase = State.SELECT_MINE;
               } else {
                  this.updateAutoEat();
                  if (this.eating || this.humanBehavior.hasPerformedClick()) {
                     return;
                  }

                  this.updatePickaxeUse();
                  if (this.isBoundedMiningState() && !this.isInMineWorkArea() && !this.nearMine()) {
                     this.cancelMiningAndPathing();
                     this.pathGoal = null;
                     this.phase = AutoMine.State.SCAN_ON_START;
                     this.updateInitialScan();
                  } else if (this.isBoundedMiningState() && !this.isInMineWorkArea()) {
                     if (this.getPlayerBaritone().getMineProcess().isActive()) {
                        this.getPlayerBaritone().getMineProcess().cancel();
                        this.pathGoal = null;
                     }

                     this.returnToMineBounds();
                  } else if (MiningHumanBehavior.BREATHER_ENABLED && this.phase == AutoMine.State.MINING && this.humanBehavior.updateBreather(this.canTakeMiningBreak())) {
                     if (this.humanBehavior.consumeBreatherStarted()) {
                        this.cancelMiningAndPathing();
                        this.getPlayerBaritone().getInputOverrideHandler().clearAllKeys();
                        this.blockedOreStopwatch.reset();
                        MiningServerContext.trace(BREAK_TRACE_CHANNEL, "передышка " + this.humanBehavior.getRemainingBreatherMillis() + " мс" + (this.humanBehavior.hasFixedBreatherTarget() ? LOOKING_AROUND_SUFFIX : ""));
                     }
                  } else {
                     if (MiningHumanBehavior.IDLE_LOOK_ENABLED) {
                        this.updateIdleLooking();
                     }

                     switch (this.phase) {
                        case SELECT_MINE:
                           this.selectMine();
                           break;
                        case MINING:
                           this.updateMining();
                           break;
                        case PICKUP:
                           this.updatePickup();
                           break;
                        case ENTER_ANARCHY:
                           this.updateEnterAnarchy();
                           break;
                        case DESCEND:
                           this.updateDescent();
                           break;
                        case BUYER_SETUP:
                           this.updateBuyerSetup();
                           break;
                        case WAIT_RESET:
                           this.updateWaitForReset();
                           break;
                        case WARP_WAIT:
                           this.updateMineWarp();
                           break;
                        case SCAN_ON_START:
                           this.updateInitialScan();
                           break;
                        case SAVE_WAIT_ANARCHY:
                        case SAVE_FIND_CHEST:
                        case SAVE_DEPOSIT:
                        case SAVE_RETURN:
                           this.updateResourceSave();
                           break;
                        case REPAIR_GO_BASE:
                           this.updateRepairGoBase();
                           break;
                        case REPAIR_TAKE_XP:
                           this.updateRepairTakeXp();
                           break;
                        case REPAIR_USE:
                           this.updateRepairUse();
                           break;
                        case REPAIR_RETURN:
                           this.updateRepairReturn();
                     }

                     if (this.statusLogStopwatch.hasElapsed(STATUS_TRACE_INTERVAL_MILLIS, true)) {
                        Long targetResetMillis = this.selectedReset == null ? null : this.selectedReset.resetAt();
                        MiningServerContext.trace(
                           STATUS_TRACE_CHANNEL,
                           this.phase
                              + ": "
                              + (int)mc.player.getX()
                              + " "
                              + (int)mc.player.getY()
                              + " "
                              + (int)mc.player.getZ()
                              + ", анка "
                              + (this.currentAnarchy.isEmpty() ? UNKNOWN_ANARCHY_LABEL : this.currentAnarchy)
                              + ", в кубе "
                              + this.isInsideMineBounds()
                              + ", цель "
                              + (this.earliestResetAnarchy == null ? NO_TARGET_ANARCHY_LABEL : this.earliestResetAnarchy)
                              + (targetResetMillis == null ? "" : " (через " + (targetResetMillis - System.currentTimeMillis()) / STATUS_SECONDS_DIVISOR + "с)")
                              + ", копаю "
                              + (this.ore == null ? NO_ORE_LABEL : this.ore.settingLabel)
                              + ", подбор "
                              + (this.pickupTarget == null ? NO_PICKUP_LABEL : this.pickupTarget.toShortString())
                              + ", сейв "
                              + this.savingResources
                        );
                     }
                  }
               }
            }
         }
      }
   }

   private boolean canPerformIdleBehavior() {
      if (mc.player == null || this.eating || mc.player.isUsingItem()) {
         return false;
      }

      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
         return false;
      }

      MineNavigator baritone = this.getPlayerBaritone();
      return baritone == null
         ? false
         : !baritone.getPathingBehavior().isPathing()
            && !baritone.getMineProcess().isActive()
            && !baritone.getCustomGoalProcess().isActive();
   }

   private boolean isAnarchyMiningState() {
      return this.phase == AutoMine.State.SCAN_ON_START
         || this.phase == AutoMine.State.MINING
         || this.phase == AutoMine.State.PICKUP;
   }

   private boolean shouldPreventBreaking() {
      return switch (this.phase) {
         case SELECT_MINE, ENTER_ANARCHY, WARP_WAIT, DESCEND, BUYER_SETUP, WAIT_RESET,
              SAVE_WAIT_ANARCHY, SAVE_FIND_CHEST, SAVE_DEPOSIT,
              REPAIR_GO_BASE, REPAIR_TAKE_XP, REPAIR_USE -> true;
         case SAVE_RETURN, REPAIR_RETURN -> false;
         default -> this.isSaveAnarchy();
      };
   }

   private void updateIdleLooking() {
      boolean transitionState = this.phase == AutoMine.State.SELECT_MINE
         || this.phase == State.WAIT_RESET
         || this.phase == AutoMine.State.ENTER_ANARCHY
         || this.phase == AutoMine.State.WARP_WAIT;
      if (transitionState && this.canPerformIdleBehavior()) {
         boolean inHub = this.isInHub();
         this.humanBehavior.updateIdleLook(inHub ? null : getArrivalLookPosition(), inHub);
      }
   }

   private void releaseInteractionKeys() {
      this.navigator.getInputOverrideHandler().clearAllKeys();
   }

   private void setUsingMainHandItem(boolean using) {
      mc.options.useKey.setPressed(using);
      if (mc.player == null || mc.interactionManager == null) return;
      if (using && !mc.player.isUsingItem()) mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
      if (!using && mc.player.isUsingItem()) mc.interactionManager.stopUsingItem(mc.player);
   }

   enum Ore {
      DEBRIS("Обломки", new Block[]{Blocks.ANCIENT_DEBRIS}, new Item[]{Items.ANCIENT_DEBRIS}),
      DIAMOND(
         "Алмазы", new Block[]{Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE}, new Item[]{Items.DIAMOND, Items.DIAMOND_ORE, Items.DEEPSLATE_DIAMOND_ORE}
      ),
      GOLD(
         "Золото",
         new Block[]{Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE},
         new Item[]{Items.RAW_GOLD, Items.GOLD_ORE, Items.GOLD_INGOT, Items.DEEPSLATE_GOLD_ORE}
      ),
      LAPIS("Лазурит", new Block[]{Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE}, new Item[]{Items.LAPIS_LAZULI, Items.LAPIS_ORE, Items.DEEPSLATE_LAPIS_ORE}),
      REDSTONE(
         "Редстоун",
         new Block[]{Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE},
         new Item[]{Items.REDSTONE, Items.REDSTONE_ORE, Items.DEEPSLATE_REDSTONE_ORE}
      ),
      IRON("Железо", new Block[]{Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE}, new Item[]{Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE}),
      COAL("Уголь", new Block[]{Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE}, new Item[]{Items.COAL, Items.COAL_ORE, Items.DEEPSLATE_COAL_ORE});

      final String settingLabel;
      final Block[] blocks;
      final Item[] items;

      Ore(String settingLabel, Block[] blocks, Item[] items) {
         this.settingLabel = settingLabel;
         this.blocks = blocks;
         this.items = items;
      }
   }

   enum BuyerOre {
      COAL("Уголь", Items.COAL, Items.COAL, Items.COAL_ORE, Items.DEEPSLATE_COAL_ORE),
      LAPIS("Лазурит", Items.LAPIS_LAZULI, Items.LAPIS_LAZULI, Items.LAPIS_ORE, Items.DEEPSLATE_LAPIS_ORE),
      REDSTONE("Редстоуновая пыль", Items.REDSTONE, Items.REDSTONE, Items.REDSTONE_ORE, Items.DEEPSLATE_REDSTONE_ORE),
      IRON("Железный слиток", Items.IRON_INGOT, Items.IRON_INGOT, Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE),
      GOLD("Золотой слиток", Items.GOLD_INGOT, Items.GOLD_INGOT, Items.RAW_GOLD, Items.GOLD_NUGGET, Items.GOLD_ORE, Items.DEEPSLATE_GOLD_ORE, Items.NETHER_GOLD_ORE),
      DIAMOND("Алмаз", Items.DIAMOND, Items.DIAMOND, Items.DIAMOND_ORE, Items.DEEPSLATE_DIAMOND_ORE);

      final String label;
      final Item buyerIcon;
      final Item[] items;

      BuyerOre(String label, Item buyerIcon, Item... items) {
         this.label = label;
         this.buyerIcon = buyerIcon;
         this.items = items;
      }

      boolean matches(Item item) {
         for (Item candidate : this.items) {
            if (candidate == item) return true;
         }
         return false;
      }
   }

   enum State {
      SELECT_MINE,
      MINING,
      PICKUP,
      ENTER_ANARCHY,
      DESCEND,
      BUYER_SETUP,
      WAIT_RESET,
      WARP_WAIT,
      SCAN_ON_START,
      SAVE_WAIT_ANARCHY,
      SAVE_FIND_CHEST,
      SAVE_DEPOSIT,
      SAVE_RETURN,
      REPAIR_GO_BASE,
      REPAIR_TAKE_XP,
      REPAIR_USE,
      REPAIR_RETURN;
   }
}
