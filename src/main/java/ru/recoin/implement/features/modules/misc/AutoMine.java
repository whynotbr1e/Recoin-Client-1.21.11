package ru.recoin.implement.features.modules.misc;

import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.event.EventHandler;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.mining.*;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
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
import net.minecraft.util.Hand;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.world.World;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Box;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.scoreboard.ScoreboardObjective;

public class AutoMine extends Module {
   private final MineNavigator navigator = new MineNavigator();
   private static AutoMine instance() { return MiningServerContext.module(AutoMine.class); }
   MultiSelectSetting selectedOres;
   TextSetting firstAnarchy;
   TextSetting secondAnarchy;
   TextSetting thirdAnarchy;
   BooleanSetting autoEat;
   BooleanSetting saveResources;
   ValueSetting stacksBeforeSave;
   TextSetting saveAnarchy;
   TextSetting anarchyList;
   BooleanSetting digAll;
   BooleanSetting eliteOnly;
   ValueSetting maxCooldown;
   BooleanSetting dropJunk;
   BooleanSetting autoRepair;
   BooleanSetting diamondStubs;
   BooleanSetting telegramMines;
   TextSetting telegramApiId;
   TextSetting telegramApiHash;
   TextSetting telegramPhone;
   final MiningStopwatch telegramNoticeStopwatch = new MiningStopwatch();
   final Map<String, String> levelByAnarchy = new HashMap<>();
   final MiningStopwatch junkDropStopwatch = new MiningStopwatch();
   final MiningStopwatch repairStopwatch = new MiningStopwatch();
   final MiningStopwatch repairUseStopwatch = new MiningStopwatch();
   int repairBuyAttempts;
   long repairLastBuyClick;
   int repairBottlesUsed;
   int repairDurabilityAtStart;
   boolean repairPickaxeInOffhand;
   boolean repairDisabled;
   boolean levelWarned;
   static final String LEVEL_COMMON = "обычная";
   static final String LEVEL_MYTHIC = "мифическая";
   static final String LEVEL_LEGENDARY = "легендарная";
   public static final int MINE_MIN_X = -68;
   public static final int MINE_MAX_X = -48;
   public static final int MINE_MIN_Y = 69;
   public static final int MINE_MAX_Y = 78;
   public static final int MINE_MIN_Z = 24;
   public static final int MINE_MAX_Z = 44;
   static final double doubleValue26 = -50.0;
   static final double doubleValue29 = 78.0;
   static final double doubleValue30 = 34.0;
   static final double doubleValue27 = 2.5;
   static final double doubleValue28 = 1.0;
   static final long кI = 2000L;
   static final Pattern resetCountdownPattern = Pattern.compile(AutoMine.COUNTDOWN_REGEX);
   AutoMine.State phase;
   MiningStopwatch stairsWarpStopwatch;
   MiningHumanBehavior humanBehavior;
   MiningStopwatch scanStopwatch;
   MiningStopwatch statusLogStopwatch;
   MiningStopwatch hubStopwatch;
   MiningStopwatch mineWarpStopwatch;
   MiningStopwatch anarchySwitchStopwatch;
   MiningStopwatch armorStandCountStopwatch;
   BlockPos positionBeforeMineWarp;
   String tourTargetAnarchy;
   public String currentAnarchy;
   final Map<String, Long> resetTimesByAnarchy;
   int tourIndex;
   String earliestResetAnarchy;
   AutoMine.Ore ore;
   boolean selectedOreAvailable;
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
   int tourIndexBeforeSave;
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
   MiningStopwatch blockedOreStopwatch;
   MiningStopwatch blockedOreScanStopwatch;
   BlockPos blockedOreTarget;
   MiningStopwatch stalledPathCancelStopwatch;
   private static final long кц = 20000L;
   MiningStopwatch pickaxeUseStopwatch;
   long pickaxeUseDelayMillis;
   private static final Set<Object> ownersRestrictingMineBounds = ConcurrentHashMap.newKeySet();
   MiningStopwatch unusedStopwatch;
   boolean tourCooldown;
   MiningStopwatch tourCooldownStopwatch;
   int tourEmptyChecks;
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
   private static final String FIRST_ANARCHY_LABEL = "Анка 1";
   private static final String FIRST_ANARCHY_DEFAULT = "/an215";
   private static final String SECOND_ANARCHY_LABEL = "Анка 2";
   private static final String SECOND_ANARCHY_DEFAULT = "/an503";
   private static final String THIRD_ANARCHY_LABEL = "Анка 3";
   private static final String THIRD_ANARCHY_DEFAULT = "/an509";
   private static final String AUTO_EAT_LABEL = "Автоеда";
   private static final String SAVE_RESOURCES_LABEL = "Сейвить ресы";
   private static final String SAVE_RESOURCES_DESCRIPTION = "Ресурсы";
   private static final String STACKS_BEFORE_SAVE_LABEL = "Стаков для сейва";
   private static final float DEFAULT_STACKS_BEFORE_SAVE = 3.0F;
   private static final float MAX_STACKS_BEFORE_SAVE = 9.0F;
   private static final String STACKS_BEFORE_SAVE_DESCRIPTION = "Ресурсы";
   private static final String SAVE_ANARCHY_LABEL = "Анка сейва";
   private static final String SAVE_ANARCHY_DEFAULT = "/an509";
   private static final String SAVE_ANARCHY_DESCRIPTION = "Ресурсы";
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
   private static final String STATUS_ANARCHY_TOUR = "обход анархий";
   private static final String STATUS_MINING = "копает";
   private static final String STATUS_PICKUP = "подбирает";
   private static final String STATUS_HUB = "хаб";
   private static final String STATUS_TRANSITION = "переход";
   private static final String STATUS_SAVE_RESOURCES = "сейв ресов";
   private static final String GUARD_CONTEXT = "Шахта";
   private static final long STAIRS_WARP_RANDOM_BASE_MILLIS = 8000L;
   private static final long STAIRS_WARP_RANDOM_RANGE_MILLIS = 2400L;
   private static final double STAIRS_WARP_INTERVAL_MILLIS = 8000.0;
   private static final String STAIRS_WARP_COMMAND = "/warp mine";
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
   private static final String ANARCHY_STRIP_REGEX = "\\D";
   private static final long BLACKLIST_RESET_THRESHOLD_MILLIS = 5000L;
   private static final double ARMOR_STAND_COUNT_INTERVAL_MILLIS = 1000.0;
   private static final String RESET_SUMMARY_EQUALS = "=";
   private static final String RESET_SUMMARY_UNKNOWN = "?";
   private static final long RESET_SUMMARY_SECONDS_DIVISOR = 1000L;
   private static final String RESET_SUMMARY_SEPARATOR = " ";
   private static final double COUNTDOWN_MIN_X = -52.5;
   private static final double COUNTDOWN_MIN_Y = 75.5;
   private static final double COUNTDOWN_MIN_Z = 31.5;
   private static final double COUNTDOWN_MAX_X = -47.5;
   private static final double COUNTDOWN_MAX_Y = 80.5;
   private static final double COUNTDOWN_MAX_Z = 36.5;
   private static final long SECONDS_PER_MINUTE = 60L;
   private static final long MILLIS_PER_SECOND = 1000L;
   private static final double TOUR_COOLDOWN_MILLIS = 30000.0;
   private static final long TOUR_SWITCH_RANDOM_BASE_MILLIS = 1300L;
   private static final long TOUR_SWITCH_RANDOM_RANGE_MILLIS = 800L;
   private static final double TOUR_SWITCH_INTERVAL_MILLIS = 1000.0;
   private static final double PICKUP_TARGET_SEARCH_RADIUS = 1.5;
   private static final double INITIAL_PICKUP_DISTANCE_SQUARED = Double.MAX_VALUE;
   private static final double PICKUP_SCAN_RADIUS = 2.0;
   private static final double PICKUP_NEAR_X_THRESHOLD = 0.3;
   private static final double PICKUP_NEAR_Z_THRESHOLD = 0.3;
   private static final double PICKUP_NEAR_Y_THRESHOLD = 0.3;
   private static final double MAX_PICKUP_DISTANCE_SQUARED = 4.0;
   private static final int MAX_MINE_COUNT = Integer.MAX_VALUE;
   private static final double WARP_MOVEMENT_THRESHOLD = 8.0;
   private static final double WARP_MOVE_SETTLE_MILLIS = 1500.0;
   private static final long WARP_RANDOM_BASE_MILLIS = 6000L;
   private static final long WARP_RANDOM_RANGE_MILLIS = 2000L;
   private static final double WARP_INTERVAL_MILLIS = 6000.0;
   private static final String WARP_COMMAND = "/warp mine";
   private static final String HUB_COMMAND = "/hub";
   private static final long INITIAL_EARLIEST_RESET_TIME_MILLIS = Long.MAX_VALUE;
   private static final long HUB_RANDOM_BASE_MILLIS = 4200L;
   private static final long HUB_RANDOM_RANGE_MILLIS = 1600L;
   private static final double HUB_INTERVAL_MILLIS = 4000.0;
   private static final String HUB_RETRY_COMMAND = "/hub";
   private static final long HUMAN_RESET_ENTRY_LEAD_MILLIS = 2000L;
   private static final long RESET_ENTRY_LEAD_MILLIS = 2000L;
   private static final long ENTRY_SWITCH_RANDOM_BASE_MILLIS = 1300L;
   private static final long ENTRY_SWITCH_RANDOM_RANGE_MILLIS = 800L;
   private static final double ENTRY_SWITCH_INTERVAL_MILLIS = 1000.0;
   private static final String ENTRY_TRACE_CHANNEL = "mine";
   private static final double POST_ENTRY_SCAN_WAIT_MILLIS = 2000.0;
   private static final long POST_RESET_SCAN_EXTRA_WAIT_MILLIS = 1500L;
   private static final double POST_RESET_SCAN_MAX_WAIT_MILLIS = 8000.0;
   private static final String ARRIVAL_ACTION_KEY = "arrive";
   private static final long ARRIVAL_ACTION_MIN_MILLIS = 120L;
   private static final long ARRIVAL_ACTION_MAX_MILLIS = 450L;
   private static final double ARRIVAL_ACTION_PROBABILITY = 0.3;
   private static final long ARRIVAL_ACTION_COOLDOWN_MILLIS = 1100L;
   private static final double ARRIVAL_LOOK_X = -57.5;
   private static final double ARRIVAL_LOOK_Y = 73.5;
   private static final double ARRIVAL_LOOK_Z = 34.5;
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
   private static final long TOUR_HUMAN_COOLDOWN_MIN_MILLIS = 24000L;
   private static final long TOUR_HUMAN_COOLDOWN_MAX_MILLIS = 38000L;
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
      return new Box(COUNTDOWN_MIN_X, COUNTDOWN_MIN_Y, COUNTDOWN_MIN_Z, COUNTDOWN_MAX_X, COUNTDOWN_MAX_Y, COUNTDOWN_MAX_Z);
   }




   private void updateGoHub() {
      if (this.isInHub()) {
         this.phase = AutoMine.State.HUB_WAIT;
      } else {
         if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.hubStopwatch.hasElapsedRandomized(HUB_RANDOM_BASE_MILLIS, HUB_RANDOM_RANGE_MILLIS) : this.hubStopwatch.hasElapsed(HUB_INTERVAL_MILLIS, true)) {
            this.sendChatOrCommand(HUB_RETRY_COMMAND);
         }
      }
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

   private String findEarliestResetAnarchy() {
      String earliestAnarchy = null;
      long earliestResetMillis = INITIAL_EARLIEST_RESET_TIME_MILLIS;

      for (int tourIndex = 0; tourIndex < this.tourCount(); tourIndex++) {
         String anarchy = this.getTourAnarchyDigits(tourIndex);
         if (anarchy != null && !anarchy.isEmpty() && this.levelAllowed(anarchy)) {
            Long resetMillis = this.resetTimesByAnarchy.get(anarchy);
            if (resetMillis != null && resetMillis < earliestResetMillis) {
               earliestResetMillis = resetMillis;
               earliestAnarchy = anarchy;
            }
         }
      }

      return earliestAnarchy;
   }

   private void updatePickup() {
      if (this.pickupTarget != null && this.hasPickupAt(this.pickupTarget)) {
         this.pathToBlock(this.pickupTarget);
      } else {
         this.pickupTarget = null;
         this.pathGoal = null;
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
                  || this.phase == AutoMine.State.TOUR_GO
            )
            && !this.tourCooldown
            && !this.humanBehavior.isBehaviorWaiting();
         if (!canTrackMovement) {
            this.lastMovementPosition = mc.player.getBlockPos();
            this.movementStopwatch.reset();
            this.cancelStalledPath();
            return false;
         }

         BlockPos position = mc.player.getBlockPos();
         if (this.lastMovementPosition == null) {
            this.lastMovementPosition = position;
            this.movementStopwatch.reset();
            return false;
         }

         if (Math.sqrt(this.lastMovementPosition.getSquaredDistance(position)) > MOVEMENT_THRESHOLD) {
            this.lastMovementPosition = position;
            this.movementStopwatch.reset();
            return false;
         }

         if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? !this.movementStopwatch.hasElapsedCached(() -> this.humanBehavior.sampleTriangularDelay(HUMAN_STUCK_TIMEOUT_MIN_MILLIS, HUMAN_STUCK_TIMEOUT_MAX_MILLIS)) : !this.movementStopwatch.hasElapsedAtLeast(STUCK_MOVE_TIMEOUT_MILLIS)) {
            return false;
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
      int x = Math.max(-67, Math.min(-49, position.getX()));
      int z = Math.max(25, Math.min(43, position.getZ()));
      BlockPos.Mutable scanPosition = new BlockPos.Mutable();
      BlockPos walkPosition = null;

      for (int y = 78; y >= 69; y--) {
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
            x, Math.max(69, Math.min(78, position.getY())), z
         );
      }

      this.pathToBlock(walkPosition);
   }

   private void updateTourCheck() {
      if (this.tourTargetAnarchy == null) {
         this.phase = AutoMine.State.TOUR_GO;
      } else {
         this.updateCurrentAnarchy();
         if (this.currentAnarchy.equals(this.tourTargetAnarchy)) {
            this.anarchySwitchAttempts = 0;
            if (this.prepareMineScan()) {
               this.updateResetTimes();
               if (this.pickReadyMine()) {
                  return;
               }
               this.scanSelectedOres();
               if (this.resetTimesByAnarchy.containsKey(this.currentAnarchy) && this.digAll.isValue()) {
                  this.tourEmptyChecks = 9;
               }
               if (this.tourCanMineHere()) {
                  if (!this.performArrivalBehavior()) {
                     this.tourTargetAnarchy = null;
                     this.tourEmptyChecks = 0;
                     this.phase = AutoMine.State.MINING;
                  }
               } else {
                  this.tourEmptyChecks++;
                  if (this.tourEmptyChecks >= 10) {
                     this.tourEmptyChecks = 0;
                     this.tourTargetAnarchy = null;
                     if (!this.startSaveIfNeeded()) {
                        this.tourIndex++;
                        if (this.tourIndex >= this.tourCount()) {
                           this.finishAnarchyTour();
                        } else {
                           this.phase = AutoMine.State.TOUR_GO;
                        }
                     }
                  }
               }
            }
         } else {
            if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.anarchySwitchStopwatch.hasElapsedRandomized(TOUR_SWITCH_RANDOM_BASE_MILLIS, TOUR_SWITCH_RANDOM_RANGE_MILLIS) : this.anarchySwitchStopwatch.hasElapsed(TOUR_SWITCH_INTERVAL_MILLIS, true)) {
               if (++this.anarchySwitchAttempts >= 15) {
                  this.anarchySwitchAttempts = 0;
                  this.tourEmptyChecks = 0;
                  this.tourTargetAnarchy = null;
                  if (this.startSaveIfNeeded()) {
                     return;
                  }

                  this.tourIndex++;
                  if (this.tourIndex >= this.tourCount()) {
                     this.finishAnarchyTour();
                  } else {
                     this.phase = AutoMine.State.TOUR_GO;
                  }

                  return;
               }

               this.sendChatOrCommand("/an" + this.tourTargetAnarchy);
            }
         }
      }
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

   private void finishAnarchyTour() {
      this.earliestResetAnarchy = this.findEarliestResetAnarchy();
      if (this.earliestResetAnarchy == null) {
         this.tourCooldown = true;
         this.tourCooldownStopwatch.reset();
         this.tourIndex = 0;
         this.phase = AutoMine.State.TOUR_GO;
      } else {
         this.cancelMiningAndPathing();
         this.sendChatOrCommand(HUB_COMMAND);
         this.hubStopwatch.reset();
         this.phase = AutoMine.State.GO_HUB;
         MiningServerContext.message("минимальная анка " + this.earliestResetAnarchy + " (" + this.formatResetSummary() + ")");
      }
   }

   private void updatePostEntryScan() {
      this.updateResetTimes();
      this.scanSelectedOres();
      if (this.selectedOreAvailable) {
         if (!this.performArrivalBehavior()) {
            this.humanBehavior.scheduledOpeningAt = 0L;
            this.phase = AutoMine.State.MINING;
         }
      } else {
         boolean scanWaitElapsed = this.hubStopwatch.hasElapsedAtLeast(POST_ENTRY_SCAN_WAIT_MILLIS);
         if (MiningHumanBehavior.HUB_LEAD_ENABLED && this.humanBehavior.scheduledOpeningAt > 0L && System.currentTimeMillis() < this.humanBehavior.scheduledOpeningAt + POST_RESET_SCAN_EXTRA_WAIT_MILLIS && !this.hubStopwatch.hasElapsedAtLeast(POST_RESET_SCAN_MAX_WAIT_MILLIS)) {
            scanWaitElapsed = false;
         }

         if (scanWaitElapsed) {
            this.hubStopwatch.reset();
            this.humanBehavior.scheduledOpeningAt = 0L;
            this.tourIndex = 0;
            this.phase = AutoMine.State.TOUR_GO;
         }
      }
   }

   private void updateAnarchyTour() {
      if (this.needsRepair()) {
         this.startRepair();
         return;
      }
      if (this.tourCooldown) {
         if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? !this.tourCooldownStopwatch.hasElapsedCached(() -> this.humanBehavior.sampleTriangularDelay(TOUR_HUMAN_COOLDOWN_MIN_MILLIS, TOUR_HUMAN_COOLDOWN_MAX_MILLIS)) : !this.tourCooldownStopwatch.hasElapsedAtLeast(TOUR_COOLDOWN_MILLIS)) {
            return;
         }

         this.tourCooldown = false;
      }

      if (this.telegramPick()) {
         return;
      }

      String anarchy;
      for (anarchy = this.getTourAnarchyDigits(this.tourIndex);
         (anarchy == null || anarchy.isEmpty()) && this.tourIndex < this.tourCount();
         anarchy = this.getTourAnarchyDigits(this.tourIndex)
      ) {
         this.tourIndex++;
      }

      if (this.tourIndex >= this.tourCount()) {
         this.finishAnarchyTour();
      } else if (!this.currentAnarchy.equals(anarchy)) {
         this.tourTargetAnarchy = anarchy;
         this.sendChatOrCommand("/an" + anarchy);
         this.anarchySwitchStopwatch.reset();
         this.phase = AutoMine.State.TOUR_CHECK;
      } else if (this.prepareMineScan()) {
         this.updateResetTimes();
         if (this.pickReadyMine()) {
            return;
         }
         this.scanSelectedOres();
         if (this.tourCanMineHere()) {
            if (!this.performArrivalBehavior()) {
               this.phase = AutoMine.State.MINING;
            }
         } else if (!this.startSaveIfNeeded()) {
            this.tourIndex++;
            if (this.tourIndex >= this.tourCount()) {
               this.finishAnarchyTour();
            }
         }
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


   private void updateMining() {
      if (this.needsRepair()) {
         this.startRepair();
         return;
      }
      if (!this.digAll.isValue() && this.freeInventorySlots() <= 1) {
         if (this.startSaveIfNeeded()) {
            return;
         }
         if (this.hasJunk()) {
            this.cancelMiningAndPathing();
            this.dropJunkTick();
            return;
         }
      }
      this.scanSelectedOres();
      boolean mineProcessActive = this.getPlayerBaritone().getMineProcess().isActive();
      if (!mineProcessActive) {
         if (this.digAll.isValue() && this.prepareDiamondStubs()) {
            return;
         }
         if (this.selectedOreAvailable && (this.digAll.isValue() || this.ore != null)) {
            this.startSelectedOreMining();
         } else {
            BlockPos pickup = this.findNearbyPickup();
            if (pickup != null) {
               this.pickupTarget = pickup;
               this.phase = AutoMine.State.PICKUP;
            } else {
               this.cancelMiningAndPathing();
               if (this.digAll.isValue() && this.hasJunk()) {
                  this.dropJunkTick();
                  return;
               }
               boolean saved = this.digAll.isValue() && this.saveConfigured() && this.hasDepositable()
                  ? this.startResourceSaveNow()
                  : this.startSaveIfNeeded();
               if (!saved) {
                  this.tourIndex = 0;
                  this.phase = AutoMine.State.TOUR_GO;
               }
            }
         }
      }
   }

   private boolean hasDepositable() {
      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (isDepositItem(stack.getItem()) && stack.getCount() >= 2) return true;
      }
      return false;
   }

   private boolean prepareDiamondStubs() {
      if (!this.diamondStubs.isValue() || mc.player.currentScreenHandler != mc.player.playerScreenHandler
         || !mc.player.playerScreenHandler.getCursorStack().isEmpty()) {
         return false;
      }
      int bulldozer = this.findBulldozerSlot();
      java.util.List<Integer> empty = new java.util.ArrayList<>();
      for (int slot = 0; slot < 9; slot++) {
         if (slot != bulldozer && mc.player.getInventory().getStack(slot).isEmpty()) empty.add(slot);
      }
      if (empty.isEmpty()) {
         return false;
      }
      int source = -1;
      int sourceCount = 1;
      for (int slot = 35; slot >= 0; slot--) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (stack.isOf(Items.DIAMOND) && stack.getCount() > sourceCount) {
            source = slot;
            sourceCount = stack.getCount();
         }
      }
      if (source < 0) {
         return false;
      }
      int syncId = mc.player.playerScreenHandler.syncId;
      int spare = Math.min(empty.size(), sourceCount - 1);
      mc.interactionManager.clickSlot(syncId, playerScreenSlot(source), 0, SlotActionType.PICKUP, mc.player);
      for (int i = 0; i < spare; i++) {
         mc.interactionManager.clickSlot(syncId, playerScreenSlot(empty.get(i)), 1, SlotActionType.PICKUP, mc.player);
      }
      mc.interactionManager.clickSlot(syncId, playerScreenSlot(source), 0, SlotActionType.PICKUP, mc.player);
      return true;
   }

   private boolean saveConfigured() {
      return this.saveResources.isValue() && !this.getSaveAnarchyDigits().isEmpty();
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
      Items.STONE, Items.COBBLESTONE, Items.DEEPSLATE, Items.COBBLED_DEEPSLATE, Items.ANDESITE, Items.DIORITE, Items.GRANITE,
      Items.TUFF, Items.CALCITE, Items.DIRT, Items.COARSE_DIRT, Items.GRAVEL, Items.FLINT, Items.SAND, Items.RED_SAND,
      Items.SANDSTONE, Items.NETHERRACK, Items.BLACKSTONE, Items.BASALT, Items.SMOOTH_BASALT, Items.END_STONE,
      Items.MOSSY_COBBLESTONE, Items.CLAY_BALL, Items.CLAY, Items.DRIPSTONE_BLOCK, Items.POINTED_DRIPSTONE, Items.MAGMA_BLOCK,
      Items.SOUL_SAND, Items.SOUL_SOIL, Items.TERRACOTTA, Items.STONE_BRICKS, Items.DEEPSLATE_BRICKS, Items.POLISHED_DEEPSLATE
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
      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
         mc.player.closeHandledScreen();
         return true;
      }
      if (!this.junkDropStopwatch.hasElapsedAtLeast(150.0)) {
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
      return this.autoRepair.isValue() && !this.repairDisabled && this.pickaxeDurability() < 0.2F;
   }

   private int countBottles() {
      int count = 0;
      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (stack.isOf(Items.EXPERIENCE_BOTTLE)) count += stack.getCount();
      }
      return count;
   }

   private void startRepair() {
      this.cancelMiningAndPathing();
      this.releaseInteractionKeys();
      this.repairBuyAttempts = 0;
      this.repairBottlesUsed = 0;
      this.repairStopwatch.setElapsed(10000L);
      this.repairUseStopwatch.reset();
      this.repairDurabilityAtStart = Math.round(this.pickaxeDurability() * 1000.0F);
      MiningServerContext.message("прочность кирки " + Math.round(this.pickaxeDurability() * 100.0F) + "% — чиню опытом");
      this.phase = this.countBottles() > 0 ? AutoMine.State.REPAIR_USE : AutoMine.State.REPAIR_BUY;
   }

   private static String screenTitle() {
      return mc.currentScreen == null ? "" : MiningServerRules.clean(mc.currentScreen.getTitle().getString()).toLowerCase(java.util.Locale.ROOT);
   }

   private void updateRepairBuy() {
      if (this.countBottles() > 0) {
         if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
            return;
         }
         this.repairUseStopwatch.reset();
         this.phase = AutoMine.State.REPAIR_USE;
         return;
      }
      if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler menu)) {
         if (this.repairStopwatch.hasElapsedAtLeast(6000.0)) {
            this.repairStopwatch.reset();
            if (++this.repairBuyAttempts > 5) {
               MiningServerContext.message("не получилось купить опыт на аукционе — продолжаю без починки", Formatting.RED);
               this.repairDisabled = true;
               this.tourIndex = 0;
               this.phase = AutoMine.State.TOUR_GO;
               return;
            }
            this.sendChatOrCommand("/ah search опыт");
         }
         return;
      }
      if (!this.repairStopwatch.hasElapsedAtLeast(400.0)) {
         return;
      }
      String title = screenTitle();
      int containerSlots = Math.max(0, menu.slots.size() - 36);
      if (title.contains("подтверж") || title.contains("покуп") || title.contains("confirm")) {
         for (int i = 0; i < containerSlots; i++) {
            ItemStack stack = menu.getSlot(i).getStack();
            if (stack.isOf(Items.LIME_STAINED_GLASS_PANE) || stack.isOf(Items.GREEN_STAINED_GLASS_PANE)
               || stack.isOf(Items.LIME_STAINED_GLASS) || stack.isOf(Items.GREEN_STAINED_GLASS)) {
               mc.interactionManager.clickSlot(menu.syncId, i, 0, SlotActionType.PICKUP, mc.player);
               this.repairStopwatch.reset();
               return;
            }
         }
         mc.player.closeHandledScreen();
         this.repairStopwatch.reset();
         return;
      }
      if (System.currentTimeMillis() - this.repairLastBuyClick < 2500L) {
         return;
      }
      int best = -1;
      double bestUnit = Double.MAX_VALUE;
      for (int i = 0; i < containerSlots; i++) {
         ItemStack stack = menu.getSlot(i).getStack();
         if (!stack.isOf(Items.EXPERIENCE_BOTTLE)) continue;
         java.util.List<net.minecraft.text.Text> tooltip = stack.getTooltip(Item.TooltipContext.DEFAULT, mc.player, net.minecraft.item.tooltip.TooltipType.BASIC);
         if (ru.recoin.common.util.auction.AuctionListingUtil.isUnavailable(stack, tooltip)) continue;
         long total = ru.recoin.common.util.auction.AuctionPriceParser.getTooltipTotal(tooltip);
         if (total <= 0L) continue;
         double unit = total / (double)Math.max(1, stack.getCount());
         if (unit < bestUnit) {
            bestUnit = unit;
            best = i;
         }
      }
      this.repairStopwatch.reset();
      if (best < 0) {
         mc.player.closeHandledScreen();
         this.repairStopwatch.setElapsed(0L);
         return;
      }
      mc.interactionManager.clickSlot(menu.syncId, best, 0, SlotActionType.QUICK_MOVE, mc.player);
      this.repairLastBuyClick = System.currentTimeMillis();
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
            if (!this.repairUseStopwatch.hasElapsedAtLeast(1500.0)) return;
            this.restoreOffhandSphere();
            return;
         }
         if (useless) {
            MiningServerContext.message("кирка не чинится опытом — нужна Починка; авто-починка выключена до перезапуска модуля", Formatting.RED);
            this.repairDisabled = true;
         } else if (noBottles && !done) {
            this.phase = AutoMine.State.REPAIR_BUY;
            this.repairStopwatch.setElapsed(10000L);
            return;
         } else {
            MiningServerContext.message("кирка починена: " + Math.round(this.pickaxeDurability() * 100.0F) + "%");
         }
         this.tourIndex = 0;
         this.phase = AutoMine.State.SCAN_ON_START;
         return;
      }
      if (!this.repairPickaxeInOffhand) {
         int pickaxe = this.findBulldozerSlot();
         if (pickaxe < 0) return;
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, playerScreenSlot(pickaxe), 40, SlotActionType.SWAP, mc.player);
         this.repairPickaxeInOffhand = true;
         this.repairUseStopwatch.reset();
         return;
      }
      int bottleSlot = -1;
      for (int slot = 0; slot < 36; slot++) {
         if (mc.player.getInventory().getStack(slot).isOf(Items.EXPERIENCE_BOTTLE)) {
            bottleSlot = slot;
            break;
         }
      }
      if (bottleSlot < 0) return;
      if (bottleSlot > 8) {
         mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, bottleSlot, mc.player.getInventory().getSelectedSlot(), SlotActionType.SWAP, mc.player);
         return;
      }
      if (mc.player.getInventory().getSelectedSlot() != bottleSlot) {
         mc.player.getInventory().setSelectedSlot(bottleSlot);
         return;
      }
      mc.player.setPitch(90.0F);
      if (this.repairUseStopwatch.hasElapsedAtLeast(250.0)) {
         this.repairUseStopwatch.reset();
         mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
         this.repairBottlesUsed++;
      }
   }

   private void restoreOffhandSphere() {
      for (int slot = 0; slot < 36; slot++) {
         if (isEridaSphere(mc.player.getInventory().getStack(slot))) {
            mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, playerScreenSlot(slot), 40, SlotActionType.SWAP, mc.player);
            break;
         }
      }
      this.repairPickaxeInOffhand = false;
   }

   private void readMineLevel() {
      if (this.currentAnarchy == null || this.currentAnarchy.isEmpty()) return;
      Box area = new Box(MINE_MIN_X, MINE_MIN_Y, MINE_MIN_Z, MINE_MAX_X + 1, MINE_MAX_Y + 12, MINE_MAX_Z + 1).expand(48);
      java.util.List<net.minecraft.entity.Entity> labels = new java.util.ArrayList<>();
      for (net.minecraft.entity.Entity entity : mc.world.getOtherEntities(mc.player, area,
            entity -> entity instanceof ArmorStandEntity && entity.hasCustomName() || entity instanceof net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity)) {
         labels.add(entity);
      }
      String level = null;
      for (net.minecraft.entity.Entity title : labels) {
         if (!MiningServerRules.isMineTitle(labelText(title))) continue;
         for (net.minecraft.entity.Entity label : labels) {
            if (Math.hypot(label.getX() - title.getX(), label.getZ() - title.getZ()) > 4.0 || Math.abs(label.getY() - title.getY()) > 8.0) continue;
            String text = labelText(label).toLowerCase(java.util.Locale.ROOT).replace('ё', 'е');
            if (text.contains("легенд")) level = LEVEL_LEGENDARY;
            else if (text.contains("мифич") && !LEVEL_LEGENDARY.equals(level)) level = LEVEL_MYTHIC;
            else if (text.contains("обычн") && level == null) level = LEVEL_COMMON;
         }
      }
      if (level != null) {
         this.levelByAnarchy.put(this.currentAnarchy, level);
      } else if (this.eliteOnly.isValue() && !this.levelWarned && !labels.isEmpty()) {
         this.levelWarned = true;
         MiningServerContext.message("не вижу уровень шахты на голограмме — шахты без уровня не пропускаю", Formatting.YELLOW);
      }
   }

   private static String labelText(net.minecraft.entity.Entity entity) {
      if (entity instanceof net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity display) {
         return MiningServerRules.clean(display.getText().getString());
      }
      return MiningServerRules.clean(entity.getCustomName() == null ? "" : entity.getCustomName().getString());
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
      for (int y = 69; y <= 78; y++) {
         for (int x = -68; x <= -48; x++) {
            for (int z = 24; z <= 44; z++) {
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
      this.phase = AutoMine.State.TOUR_GO;
      this.tourIndex = 0;
      this.earliestResetAnarchy = null;
      this.tourTargetAnarchy = null;
      this.tourCooldown = false;
      this.tourCooldownStopwatch.reset();

      MiningServerContext.message(PICKAXE_RECOMMENDATION_MESSAGE, Formatting.RED);
      this.repairPickaxeInOffhand = false;
      this.repairDisabled = false;
      this.levelWarned = false;
      this.levelByAnarchy.clear();
      if (!this.ensureRequirements()) return;
      if (!isState()) return;
      if (this.telegramMines.isValue()) {
         SpookyMinesFeed.Status status = SpookyMinesFeed.getInstance().status();
         if (status == SpookyMinesFeed.Status.OFF || status == SpookyMinesFeed.Status.ERROR) {
            this.connectTelegram();
         }
      }
      this.setAllowBreakOverride(true);
      this.getOwnerBlacklists().clear();
      this.getOwnerBlacklistResetTimes().clear();
      this.resetTimesByAnarchy.clear();
      this.tourIndex = 0;
      this.earliestResetAnarchy = null;
      this.tourTargetAnarchy = null;
      this.resetResourceSave();
      this.stopEating();
      this.saveBaritoneSettings();
      this.configureMiningSettings();
   }

   private java.util.List<String> listedAnarchies() {
      java.util.List<String> anarchies = new java.util.ArrayList<>();
      String text = this.anarchyList.getText();
      if (text != null) {
         for (String part : text.split("[,;\\s]+")) {
            String digits = stripNonDigits(part);
            if (!digits.isEmpty() && !anarchies.contains(digits)) anarchies.add(digits);
         }
      }
      return anarchies;
   }

   private int tourCount() {
      java.util.List<String> listed = this.listedAnarchies();
      return listed.isEmpty() ? 3 : listed.size();
   }

   private String getTourAnarchyDigits(int tourIndex) {
      java.util.List<String> listed = this.listedAnarchies();
      String anarchy;
      if (!listed.isEmpty()) {
         if (tourIndex < 0 || tourIndex >= listed.size()) return "";
         anarchy = listed.get(tourIndex);
      } else if (tourIndex >= 0 && tourIndex <= 2) {
         anarchy = this.getConfiguredAnarchyCommand(tourIndex + 1).replaceAll(ANARCHY_STRIP_REGEX, "");
      } else {
         return "";
      }
      String saveAnarchy = stripNonDigits(this.saveAnarchy.getText());
      return !saveAnarchy.isEmpty() && saveAnarchy.equals(anarchy) ? "" : anarchy;
   }

   private boolean levelAllowed(String anarchy) {
      if (!this.eliteOnly.isValue()) return true;
      String level = this.levelByAnarchy.get(anarchy);
      return level == null || !level.equals(LEVEL_COMMON);
   }

   private String levelLabel(String anarchy) {
      String level = this.levelByAnarchy.get(anarchy);
      return level == null ? "уровень ?" : level;
   }

   public static AutoMine getInstance() {
      return instance();
   }

   public void connectTelegram() {
      SpookyMinesFeed.getInstance().connect(this.telegramApiId.getText() == null ? "" : this.telegramApiId.getText(),
         this.telegramApiHash.getText() == null ? "" : this.telegramApiHash.getText(),
         this.telegramPhone.getText() == null ? "" : this.telegramPhone.getText());
   }

   private boolean telegramActive() {
      return this.telegramMines.isValue() && SpookyMinesFeed.getInstance().status() == SpookyMinesFeed.Status.READY;
   }

   private void syncTelegramMines() {
      if (!this.telegramActive()) return;
      SpookyMinesFeed feed = SpookyMinesFeed.getInstance();
      feed.requestIfStale(20000L);
      if (feed.ageMillis() > 90000L) return;
      for (SpookyMinesFeed.Mine mine : feed.mines()) {
         String anarchy = Integer.toString(mine.anarchy());
         this.resetTimesByAnarchy.put(anarchy, mine.resetAt());
         if (mine.level() != null) this.levelByAnarchy.put(anarchy, mine.level());
      }
   }

   private boolean telegramPick() {
      if (!this.telegramActive()) return false;
      this.syncTelegramMines();
      SpookyMinesFeed feed = SpookyMinesFeed.getInstance();
      if (feed.ageMillis() > 90000L || feed.mines().isEmpty()) return false;
      String saveAnarchy = this.getSaveAnarchyDigits();
      long limit = (long)(this.maxCooldown.getValue() * 1000.0F);
      SpookyMinesFeed.Mine best = null;
      SpookyMinesFeed.Mine nearest = null;
      for (SpookyMinesFeed.Mine mine : feed.mines()) {
         String anarchy = Integer.toString(mine.anarchy());
         if (anarchy.equals(saveAnarchy) || !this.levelAllowed(anarchy)) continue;
         long left = mine.leftMillis();
         if (left < 0L) continue;
         if (nearest == null || left < nearest.leftMillis()) nearest = mine;
         if (left <= limit && (best == null || left < best.leftMillis())) best = mine;
      }
      if (best == null) {
         if (this.telegramNoticeStopwatch.hasElapsed(30000.0, true)) {
            MiningServerContext.message(nearest == null
               ? "в /mines нет подходящих шахт — жду"
               : "жду шахту с КД до " + (int)this.maxCooldown.getValue() + "с, ближайшая: " + nearest.anarchy() + " ("
                  + nearest.level() + ") через " + nearest.leftMillis() / 1000L + "с");
         }
         return true;
      }
      String anarchy = Integer.toString(best.anarchy());
      this.earliestResetAnarchy = anarchy;
      this.tourTargetAnarchy = null;
      this.tourEmptyChecks = 0;
      this.anarchySwitchAttempts = 0;
      this.cancelMiningAndPathing();
      this.sendChatOrCommand(HUB_COMMAND);
      this.hubStopwatch.reset();
      this.phase = AutoMine.State.GO_HUB;
      MiningServerContext.message("из Telegram: шахта на " + anarchy + " (" + best.level() + ") откроется через " + best.leftMillis() / 1000L + "с — жду в хабе");
      return true;
   }

   private boolean pickReadyMine() {
      if (this.currentAnarchy == null || this.currentAnarchy.isEmpty() || !this.levelAllowed(this.currentAnarchy)) return false;
      Long resetMillis = this.resetTimesByAnarchy.get(this.currentAnarchy);
      if (resetMillis == null) return false;
      long left = resetMillis - System.currentTimeMillis();
      if (left < 0L || left > (long)(this.maxCooldown.getValue() * 1000.0F)) return false;
      this.earliestResetAnarchy = this.currentAnarchy;
      this.tourTargetAnarchy = null;
      this.tourEmptyChecks = 0;
      this.anarchySwitchAttempts = 0;
      this.cancelMiningAndPathing();
      this.sendChatOrCommand(HUB_COMMAND);
      this.hubStopwatch.reset();
      this.phase = AutoMine.State.GO_HUB;
      MiningServerContext.message("шахта на " + this.currentAnarchy + " (" + this.levelLabel(this.currentAnarchy) + ") откроется через " + left / 1000L + "с — жду в хабе");
      return true;
   }

   private boolean tourCanMineHere() {
      return !this.digAll.isValue() && this.selectedOreAvailable && this.levelAllowed(this.currentAnarchy);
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
      this.tourIndex = 0;
      this.earliestResetAnarchy = null;
      this.tourTargetAnarchy = null;
      this.resetResourceSave();
      this.stopEating();
      this.releaseInteractionKeys();
      this.setAllowBreakOverride(null);
      this.restoreBaritoneSettings();
   }

   private void startResourceSave() {
      this.cancelMiningAndPathing();
      this.returnAnarchy = this.currentAnarchy;
      if (this.returnAnarchy == null || this.returnAnarchy.isEmpty()) {
         this.returnAnarchy = this.getTourAnarchyDigits(0);
      }

      this.tourIndexBeforeSave = this.tourIndex;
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
      this.pathGoal = null;
      this.tourEmptyChecks = 0;
      this.pickupTarget = null;
      this.tourTargetAnarchy = null;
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
                        if (!blacklist.contains(scanPosition)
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
      if (!anarchy.isEmpty()) this.currentAnarchy = anarchy;
      else if (this.isInHub()) this.currentAnarchy = "";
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
            int emptySlot = this.findEmptyChestSlot(menu);
            if (emptySlot != -1) {
               mc.interactionManager.clickSlot(containerId, emptySlot, 0, SlotActionType.PICKUP, mc.player);
            } else {
               this.returningFromSave = false;
               this.phase = AutoMine.State.SAVE_RETURN;
            }
         } else {
            int resourceSlot = -1;

            for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
               Slot slot = menu.slots.get(slotIndex);
               if (slot.inventory == mc.player.getInventory()) {
                  ItemStack stack = slot.getStack();
                  if (this.isSelectedSaveItem(stack.getItem()) && stack.getCount() >= 2) {
                     resourceSlot = slotIndex;
                     break;
                  }
               }
            }

            if (resourceSlot == -1) {
               this.returningFromSave = false;
               this.phase = AutoMine.State.SAVE_RETURN;
            } else {
               int emptySlot = this.findEmptyChestSlot(menu);
               if (emptySlot == -1) {
                  this.returningFromSave = false;
                  this.phase = AutoMine.State.SAVE_RETURN;
               } else {
                  mc.interactionManager.clickSlot(containerId, resourceSlot, 0, SlotActionType.PICKUP, mc.player);
                  mc.interactionManager.clickSlot(containerId, resourceSlot, 1, SlotActionType.PICKUP, mc.player);
                  mc.interactionManager.clickSlot(containerId, emptySlot, 0, SlotActionType.PICKUP, mc.player);
               }
            }
         }
      }
   }

   private boolean isInsideMineBounds() {
      BlockPos position = mc.player.getBlockPos();
      return position.getX() >= -68
         && position.getX() <= -48
         && position.getY() >= 69
         && position.getY() <= 78
         && position.getZ() >= 24
         && position.getZ() <= 44;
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
      if (this.countFullResourceStacks() >= this.stacksBeforeSave.getInt()) return true;
      return this.freeInventorySlots() <= 1 && (this.countResourceItems() > 0 || this.hasJunk());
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
            int emptySlot = this.findEmptyChestSlot(menu);
            this.humanBehavior.saveSplitStage = 0;
            if (emptySlot == -1) {
               this.returningFromSave = false;
               this.phase = AutoMine.State.SAVE_RETURN;
            } else {
               mc.interactionManager.clickSlot(containerId, emptySlot, 0, SlotActionType.PICKUP, mc.player);
            }
         } else {
            ItemStack carried = menu.getCursorStack();
            if (!carried.isEmpty()) {
               int emptySlot = this.findEmptyChestSlot(menu);
               if (emptySlot != -1) {
                  mc.interactionManager.clickSlot(containerId, emptySlot, 0, SlotActionType.PICKUP, mc.player);
               } else {
                  this.returningFromSave = false;
                  this.phase = AutoMine.State.SAVE_RETURN;
               }
            } else {
               int resourceSlot = -1;

               for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
                  Slot slot = menu.slots.get(slotIndex);
                  if (slot.inventory == mc.player.getInventory()) {
                     ItemStack stack = slot.getStack();
                     if (this.isSelectedSaveItem(stack.getItem()) && stack.getCount() >= 2) {
                        resourceSlot = slotIndex;
                        break;
                     }
                  }
               }

               if (resourceSlot != -1 && this.findEmptyChestSlot(menu) != -1) {
                  mc.interactionManager.clickSlot(containerId, resourceSlot, 0, SlotActionType.PICKUP, mc.player);
                  this.humanBehavior.saveSourceSlot = resourceSlot;
                  this.humanBehavior.saveSplitStage = 1;
               } else {
                  this.returningFromSave = false;
                  this.phase = AutoMine.State.SAVE_RETURN;
               }
            }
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

   private void updateMineWarp() {
      BlockPos position = mc.player.getBlockPos();
      boolean movedAfterWarp = this.positionBeforeMineWarp != null && Math.sqrt(this.positionBeforeMineWarp.getSquaredDistance(position)) > WARP_MOVEMENT_THRESHOLD;
      if (movedAfterWarp) {
         if (this.mineWarpStopwatch.hasElapsedAtLeast(WARP_MOVE_SETTLE_MILLIS)) {
            this.positionBeforeMineWarp = null;
            this.phase = AutoMine.State.MINING;
         }
      } else if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.mineWarpStopwatch.hasElapsedRandomized(WARP_RANDOM_BASE_MILLIS, WARP_RANDOM_RANGE_MILLIS) : this.mineWarpStopwatch.hasElapsed(WARP_INTERVAL_MILLIS, true)) {
         this.sendChatOrCommand(WARP_COMMAND);
         this.positionBeforeMineWarp = mc.player.getBlockPos();
      }
   }

   public AutoMine() {
      super("AutoMine", "Auto Mine", ModuleCategory.MISC);
      this.selectedOres = new MultiSelectSetting(ORES_LABEL, "Ресурсы для добычи").value(DEBRIS_LABEL, DIAMONDS_LABEL, GOLD_LABEL, LAPIS_LABEL, REDSTONE_LABEL, IRON_LABEL);
      this.firstAnarchy = new TextSetting(FIRST_ANARCHY_LABEL, "Номер анархии").setText(FIRST_ANARCHY_DEFAULT);
      this.secondAnarchy = new TextSetting(SECOND_ANARCHY_LABEL, "Номер анархии").setText(SECOND_ANARCHY_DEFAULT);
      this.thirdAnarchy = new TextSetting(THIRD_ANARCHY_LABEL, "Номер анархии").setText(THIRD_ANARCHY_DEFAULT);
      this.autoEat = new BooleanSetting(AUTO_EAT_LABEL, "Есть при голоде").setValue(true);
      this.saveResources = new BooleanSetting(SAVE_RESOURCES_LABEL, SAVE_RESOURCES_DESCRIPTION).setValue(false);
      this.stacksBeforeSave = new ValueSetting(STACKS_BEFORE_SAVE_LABEL, STACKS_BEFORE_SAVE_DESCRIPTION).setValue(DEFAULT_STACKS_BEFORE_SAVE).range(1.0F, MAX_STACKS_BEFORE_SAVE).step(1.0F);
      this.saveAnarchy = new TextSetting(SAVE_ANARCHY_LABEL, "Номер анархии").setText(SAVE_ANARCHY_DEFAULT);
      this.phase = AutoMine.State.TOUR_GO;
      this.stairsWarpStopwatch = new MiningStopwatch();
      this.humanBehavior = new MiningHumanBehavior();
      this.scanStopwatch = new MiningStopwatch();
      this.statusLogStopwatch = new MiningStopwatch();
      this.hubStopwatch = new MiningStopwatch();
      this.mineWarpStopwatch = new MiningStopwatch();
      this.anarchySwitchStopwatch = new MiningStopwatch();
      this.armorStandCountStopwatch = new MiningStopwatch();
      this.positionBeforeMineWarp = null;
      this.tourTargetAnarchy = null;
      this.currentAnarchy = "";
      this.resetTimesByAnarchy = new HashMap<>();
      this.tourIndex = 0;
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
      this.tourIndexBeforeSave = 0;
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
      this.tourCooldown = false;
      this.tourCooldownStopwatch = new MiningStopwatch();
      this.tourEmptyChecks = 0;
      this.anarchySwitchAttempts = 0;
      this.anarchyList = new TextSetting("Анархии", "Список анарх через запятую, например 215,503,509. Пусто — Анка 1-3").setText("").setMax(256);
      this.digAll = new BooleanSetting("Копать всё", "Вскапывать всю шахту 21x21, а не только выбранные руды").setValue(true);
      this.eliteOnly = new BooleanSetting("Только миф. и лег.", "Лутать только мифические и легендарные шахты").setValue(false);
      this.maxCooldown = new ValueSetting("КД шахты до", "Сразу идти на шахту, если до открытия меньше стольких секунд").setValue(45.0F).range(5.0F, 300.0F).step(5.0F);
      this.dropJunk = new BooleanSetting("Выкидывать мусор", "Выкидывать камень и мусор на спавне анки сейва").setValue(true);
      this.autoRepair = new BooleanSetting("Чинить кирку опытом", "При прочности ниже 20% купить самый дешёвый опыт на /ah и починить кирку").setValue(false);
      this.diamondStubs = new BooleanSetting("Алмазы по 1 в хотбар", "Раскладывать по 1 алмазу в пустые слоты хотбара, чтобы добытые алмазы шли туда, даже когда инвентарь забит камнем").setValue(true);
      this.diamondStubs.visible(() -> this.digAll.isValue());
      this.telegramMines = new BooleanSetting("Шахты из Telegram", "Брать шахты из @spookytimebot (/mines) вместо обхода анархий").setValue(true);
      this.telegramApiId = new TextSetting("Telegram api_id", "Число с my.telegram.org → API development tools").setText("").setMax(16);
      this.telegramApiHash = new TextSetting("Telegram api_hash", "Строка с my.telegram.org → API development tools").setText("").setMax(64);
      this.telegramPhone = new TextSetting("Telegram телефон", "Номер аккаунта в формате +79991234567").setText("").setMax(20);
      this.telegramApiId.visible(() -> this.telegramMines.isValue());
      this.telegramApiHash.visible(() -> this.telegramMines.isValue());
      this.telegramPhone.visible(() -> this.telegramMines.isValue());
      this.setup(this.telegramMines, this.telegramApiId, this.telegramApiHash, this.telegramPhone,
            this.selectedOres, this.digAll, this.diamondStubs, this.eliteOnly, this.maxCooldown, this.anarchyList, this.firstAnarchy, this.secondAnarchy, this.thirdAnarchy, this.autoEat,
            this.saveResources, this.stacksBeforeSave, this.saveAnarchy, this.dropJunk, this.autoRepair);
      this.selectedOres.visible(() -> !this.digAll.isValue());
      this.firstAnarchy.visible(() -> this.anarchyList.getText() == null || this.anarchyList.getText().isBlank());
      this.secondAnarchy.visible(() -> this.anarchyList.getText() == null || this.anarchyList.getText().isBlank());
      this.thirdAnarchy.visible(() -> this.anarchyList.getText() == null || this.anarchyList.getText().isBlank());
      this.saveAnarchy.visible(() -> this.saveResources.isValue());
      this.dropJunk.visible(() -> this.saveResources.isValue());
      this.stacksBeforeSave.visible(() -> this.saveResources.isValue());
   }

   private void resumeAfterResourceSave() {
      this.savingResources = false;
      this.returningFromSave = false;
      this.saveAnarchyArrived = false;
      this.returnAnarchyArrived = false;
      this.saveChest = null;
      this.tourIndex = this.tourIndexBeforeSave;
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
               Block block = mc.world.getBlockState(candidate).getBlock();
               if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST) {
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
         this.saveChest = this.findNearbyChest(3);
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
         this.resourcesBeforeDeposit = this.countResourceItems();
         this.depositStopwatch.reset();
         this.phase = AutoMine.State.SAVE_DEPOSIT;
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
         ? x < -68
            || x > -48
            || y < 69
            || y > 78
            || z < 24
            || z > 44
         : false;
   }

   private int countResourceItems() {
      int count = 0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (this.isSelectedSaveItem(stack.getItem())) {
            count += stack.getCount();
         }
      }

      return count;
   }

   private int countFullResourceStacks() {
      int fullStacks = 0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (this.isSelectedSaveItem(stack.getItem()) && stack.getCount() >= stack.getMaxCount()) {
            fullStacks++;
         }
      }

      return fullStacks;
   }

   private void updateWaitForReset() {
      this.syncTelegramMines();
      if (this.earliestResetAnarchy == null) {
         this.tourIndex = 0;
         this.phase = AutoMine.State.TOUR_GO;
      } else {
         Long resetMillis = this.resetTimesByAnarchy.get(this.earliestResetAnarchy);
         if (resetMillis == null) {
            this.tourIndex = 0;
            this.phase = AutoMine.State.TOUR_GO;
         } else {
            long timeUntilResetMillis = resetMillis - System.currentTimeMillis();
            long entryLeadMillis = MiningHumanBehavior.HUB_LEAD_ENABLED ? this.humanBehavior.getHubLeadDelay(this.earliestResetAnarchy, HUMAN_RESET_ENTRY_LEAD_MILLIS) : RESET_ENTRY_LEAD_MILLIS;
            if (timeUntilResetMillis <= entryLeadMillis) {
               this.sendChatOrCommand("/an" + this.earliestResetAnarchy);
               if (MiningHumanBehavior.HUB_LEAD_ENABLED) {
                  this.humanBehavior.clearHubTarget();
                  this.humanBehavior.scheduledOpeningAt = resetMillis;
               }

               this.anarchySwitchStopwatch.reset();
               this.phase = AutoMine.State.ENTER_ANARCHY;
            }
         }
      }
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
      BlockPos minePosition = new BlockPos(-58, 73, 34);
      return mc.world.isChunkLoaded(minePosition) && mc.player.squaredDistanceTo(Vec3d.ofCenter(minePosition)) <= 4096;
   }

   private boolean prepareMineScan() {
      BlockPos minePosition = new BlockPos(-58, 73, 34);
      if (mc.world.isChunkLoaded(minePosition) && mc.player.squaredDistanceTo(Vec3d.ofCenter(minePosition)) <= 4096) return true;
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
         this.tourIndex = 0;
         this.phase = AutoMine.State.TOUR_GO;
      } else {
         this.updateCurrentAnarchy();
         if (this.currentAnarchy.equals(this.earliestResetAnarchy)) {
            if (this.prepareMineScan()) {
               this.scanStopwatch.reset();
               this.hubStopwatch.reset();
               this.phase = AutoMine.State.SCAN_AFTER_ENTER;
            }
         } else {
            if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.anarchySwitchStopwatch.hasElapsedRandomized(ENTRY_SWITCH_RANDOM_BASE_MILLIS, ENTRY_SWITCH_RANDOM_RANGE_MILLIS) : this.anarchySwitchStopwatch.hasElapsed(ENTRY_SWITCH_INTERVAL_MILLIS, true)) {
               if (++this.anarchySwitchAttempts >= 15) {
                  this.anarchySwitchAttempts = 0;
                  MiningServerContext.trace(ENTRY_TRACE_CHANNEL, "на " + this.earliestResetAnarchy + " не попасть за 15 попыток — возвращаюсь к обходу");
                  this.earliestResetAnarchy = null;
                  this.tourIndex = 0;
                  this.phase = AutoMine.State.TOUR_GO;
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
      if (!this.returningFromSave && this.dropJunk.isValue() && this.dropJunkTick()) {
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
         String returnAnarchy = this.returnAnarchy;
         if (returnAnarchy == null || returnAnarchy.isEmpty()) {
            returnAnarchy = this.getTourAnarchyDigits(0);
         }

         this.setAllowBreakOverride(true);
         this.sendChatOrCommand("/an" + returnAnarchy);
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
               String anarchy = this.returnAnarchy.isEmpty() ? this.getTourAnarchyDigits(0) : this.returnAnarchy;
               this.sendChatOrCommand("/an" + anarchy);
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
            this.readMineLevel();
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

         this.phase = AutoMine.State.MINING;
      } else {
         this.tourIndex = 0;
         this.phase = AutoMine.State.TOUR_GO;
      }
   }

   private static Vec3d getArrivalLookPosition() {
      return new Vec3d(ARRIVAL_LOOK_X, ARRIVAL_LOOK_Y, ARRIVAL_LOOK_Z);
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




   private String formatResetSummary() {
      StringBuilder summary = new StringBuilder();
      long nowMillis = System.currentTimeMillis();

      for (int tourIndex = 0; tourIndex < this.tourCount(); tourIndex++) {
         String anarchy = this.getTourAnarchyDigits(tourIndex);
         if (anarchy != null && !anarchy.isEmpty()) {
            Long resetMillis = this.resetTimesByAnarchy.get(anarchy);
            summary.append(anarchy)
               .append(RESET_SUMMARY_EQUALS)
               .append(resetMillis == null ? RESET_SUMMARY_UNKNOWN : (resetMillis - nowMillis) / RESET_SUMMARY_SECONDS_DIVISOR + "с")
               .append(RESET_SUMMARY_SEPARATOR);
         }
      }

      return summary.toString();
   }

   private boolean startSaveIfNeeded() {
      if (this.shouldSaveResources()) {
         this.startResourceSave();
         return true;
      } else {
         return false;
      }
   }

   private String getConfiguredAnarchyCommand(int anarchyIndex) {
      return switch (anarchyIndex) {
         case 1 -> this.firstAnarchy.getText();
         case 2 -> this.secondAnarchy.getText();
         default -> this.thirdAnarchy.getText();
      };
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

            if (mc.world.getBlockState(mc.player.getBlockPos().down()).getBlock() == Blocks.SPRUCE_STAIRS) {
               if (MiningHumanBehavior.TIMING_SPREAD_ENABLED ? this.stairsWarpStopwatch.hasElapsedRandomized(STAIRS_WARP_RANDOM_BASE_MILLIS, STAIRS_WARP_RANDOM_RANGE_MILLIS) : this.stairsWarpStopwatch.hasElapsed(STAIRS_WARP_INTERVAL_MILLIS, true)) {
                  this.sendChatOrCommand(STAIRS_WARP_COMMAND);
               }
            } else {
               this.stairsWarpStopwatch.reset();
            }

            if (!this.updateStuckRecovery()) {
               if (!this.eating) {
                  this.breakHeadObstruction();
               }

               this.updateCurrentAnarchy();
               this.updateBlockedOreBlacklist();
               this.updateResetTimes();
               boolean scanElapsed = this.scanStopwatch.hasElapsed(SCAN_INTERVAL_MILLIS, true);
               if (this.savingResources) {
                  this.updateResourceSave();
               } else if (!this.isInHub() && this.isSaveAnarchy() && this.isAnarchyMiningState()) {
                  MineNavigator baritone = this.getPlayerBaritone();
                  if (baritone != null) {
                     baritone.getPathingBehavior().cancelEverything();
                     baritone.getMineProcess().cancel();
                  }

                  this.pathGoal = null;
                  this.phase = AutoMine.State.GO_HUB;
               } else {
                  if (this.autoEat.isValue()) {
                     this.updateAutoEat();
                     if (this.eating || this.humanBehavior.hasPerformedClick()) {
                        return;
                     }
                  }

                  this.updatePickaxeUse();
                  if (this.isBoundedMiningState() && !this.isInsideMineBounds() && !this.nearMine()) {
                     this.cancelMiningAndPathing();
                     this.pathGoal = null;
                     this.phase = AutoMine.State.SCAN_ON_START;
                     this.updateInitialScan();
                  } else if (this.isBoundedMiningState() && !this.isInsideMineBounds()) {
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
                        case TOUR_GO:
                           this.updateAnarchyTour();
                           break;
                        case TOUR_CHECK:
                           this.updateTourCheck();
                           break;
                        case MINING:
                           this.updateMining();
                           break;
                        case PICKUP:
                           this.updatePickup();
                           break;
                        case GO_HUB:
                           this.updateGoHub();
                           break;
                        case HUB_WAIT:
                           this.updateWaitForReset();
                           break;
                        case ENTER_ANARCHY:
                           this.updateEnterAnarchy();
                           break;
                        case SCAN_AFTER_ENTER:
                           this.updatePostEntryScan();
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
                        case REPAIR_BUY:
                           this.updateRepairBuy();
                           break;
                        case REPAIR_USE:
                           this.updateRepairUse();
                     }

                     if (this.statusLogStopwatch.hasElapsed(STATUS_TRACE_INTERVAL_MILLIS, true)) {
                        Long targetResetMillis = this.earliestResetAnarchy == null ? null : this.resetTimesByAnarchy.get(this.earliestResetAnarchy);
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
                              + ", обход "
                              + this.tourIndex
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
         || this.phase == AutoMine.State.TOUR_GO
         || this.phase == AutoMine.State.TOUR_CHECK
         || this.phase == AutoMine.State.MINING
         || this.phase == AutoMine.State.PICKUP
         || this.phase == AutoMine.State.SCAN_AFTER_ENTER;
   }

   private boolean shouldPreventBreaking() {
      return switch (this.phase) {
         case SAVE_WAIT_ANARCHY, SAVE_FIND_CHEST, SAVE_DEPOSIT -> true;
         case SAVE_RETURN -> false;
         default -> this.isSaveAnarchy();
      };
   }

   private void updateIdleLooking() {
      boolean transitionState = this.phase == AutoMine.State.TOUR_CHECK
         || this.phase == AutoMine.State.SCAN_AFTER_ENTER
         || this.phase == AutoMine.State.HUB_WAIT
         || this.phase == AutoMine.State.GO_HUB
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
      IRON("Железо", new Block[]{Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE}, new Item[]{Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE});

      final String settingLabel;
      final Block[] blocks;
      final Item[] items;

      Ore(String settingLabel, Block[] blocks, Item[] items) {
         this.settingLabel = settingLabel;
         this.blocks = blocks;
         this.items = items;
      }
   }

   enum State {
      TOUR_GO,
      TOUR_CHECK,
      MINING,
      PICKUP,
      GO_HUB,
      HUB_WAIT,
      ENTER_ANARCHY,
      SCAN_AFTER_ENTER,
      WARP_WAIT,
      SCAN_ON_START,
      SAVE_WAIT_ANARCHY,
      SAVE_FIND_CHEST,
      SAVE_DEPOSIT,
      SAVE_RETURN,
      REPAIR_BUY,
      REPAIR_USE;
   }
}
