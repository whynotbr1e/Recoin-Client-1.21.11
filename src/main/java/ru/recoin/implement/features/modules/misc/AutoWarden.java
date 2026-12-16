package ru.recoin.implement.features.modules.misc;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.common.util.bot.BotSessions;
import ru.recoin.common.util.bot.BotSession;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.warden.navigation.*;
import ru.recoin.common.util.warden.WardenArea;
import ru.recoin.common.util.warden.WardenTimerCache;
import ru.recoin.common.util.warden.WardenText;
import ru.recoin.common.util.warden.WardenSafeNavigator;
import ru.recoin.common.util.warden.WardenChestCircuit;
import ru.recoin.common.util.warden.navigation.WardenSupport.*;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.render.WorldRenderEvent;
import ru.recoin.implement.events.render.DrawEvent;
import ru.recoin.implement.features.modules.render.WardenHelper;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.common.util.render.MatrixStackCompat;
import ru.recoin.api.system.font.Fonts;
import net.minecraft.text.Text;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.TrappedChestBlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity.TextDisplayEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.TridentItem;
import net.minecraft.network.packet.s2c.play.DeathMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.Team;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;
import org.joml.Matrix4f;

public final class AutoWarden extends WardenFarmBase {
   private static AutoWarden autoWardenModule;
   private static final AtomicLong GO_SLOT = new AtomicLong();
   private static final Pattern patternA = Pattern.compile("\\d+");
   private static final Pattern patternB = Pattern.compile(".*Телепортация через[:\\s]*(\\d+(?:[.,]\\d+)?)\\s*сек.*");
   private static final String[] textArray = new String[]{
      "#set allowBreak false",
      "#set allowPlace false",
      "#set allowSprint true",
      "#set sprintInWater true",
      "#set allowParkour true",
      "#set allowDiagonalDescend true",
      "#set allowDownward true",
      "#set avoidance true",
      "#set allowVines false",
      "#set blocksToAvoid twisting_vines,twisting_vines_plant,weeping_vines,weeping_vines_plant,sculk_sensor,sculk_shrieker",
      "#set costHeuristic 3.5",
      "#set primaryTimeoutMS 100",
      "#set failureTimeoutMS 700",
      "#set planAheadPrimaryTimeoutMS 1500",
      "#set planAheadFailureTimeoutMS 1500",
      "#set movementTimeoutTicks 40",
      "#set freeLook true",
      "#set smoothLook true",
      "#set smoothLookTicks 4",
      "#set randomLooking 0.35",
      "#set randomLooking113 0.35",
      "#set renderPath true",
      "#set renderPathAsLine true",
      "#set renderGoal false",
      "#set chunkCaching false",
      "#set pruneRegionsFromRAM true"
   };
   private static final String[] textArrayA = new String[]{
      "#set allowBreak false",
      "#set allowPlace false",
      "#set renderPath true",
      "#set renderGoal true",
      "#set renderPathAsLine false",
      "#set colorCurrentPath 255,0,0",
      "#set colorNextPath 255,0,255"
   };
   public WardenNumber sliderSettingA;
   private final WardenTimer startedAtMillisComponent = new WardenTimer();
   private final WardenTimer startedAtMillisComponentA = new WardenTimer();
   private final ArrayList<BlockPos> elements = new ArrayList<>();
   private final ArrayList<BlockPos> elementsA = new ArrayList<>();
   public final ArrayList<Integer> elementsB = new ArrayList<>();
   private AutoWarden.ValuesMode valuesMode;
   private AutoWarden.ValuesMode valuesModeA;
   private String text;
   private int count;
   private boolean enabledA;
   private boolean enabledB;
   private BlockPos blockPos;
   private BlockPos blockPosA;
   private BlockPos blockPosB;
   private final WardenTimer startedAtMillisComponentB = new WardenTimer();
   private final ArrayList<BlockPos> elementsC = new ArrayList<>();
   private final HashMap<BlockPos, Long> lookup = new HashMap<>();
   private final HashMap<BlockPos, Long> tempSkip = new HashMap<>();
   private final HashMap<BlockPos, Long> unreachableUntil = new HashMap<>();
   private final HashMap<BlockPos, Integer> unreachableFails = new HashMap<>();
   private BlockPos progressChest;
   private double progressBest;
   private long progressAt;
   private final HashMap<BlockPos, Long> trialChecked = new HashMap<>();
   private final HashSet<BlockPos> trialResult = new HashSet<>();
   private final HashSet<BlockPos> trialBlocked = new HashSet<>();
   private final HashSet<BlockPos> countedChests = new HashSet<>();
   private boolean containerWasOpen;
   private long limitSince;
   private long lastRespawnAt;
   private final HashMap<BlockPos, HashSet<BlockPos>> badStands = new HashMap<>();
   private WardenBoolean fleeSetting;
   private WardenBoolean useInvisibility;
   private WardenNumber chestsPerRound;
   private WardenNumber inactiveRange;
   private WardenBoolean chestEsp;
   private WardenBoolean packetOpen;
   private WardenBoolean diagnostics;
   private WardenBoolean dropJunk;
   private WardenBoolean avoidItems;
   private WardenBoolean pathPrecheck;
   private static final Map<String, Map<Item, Integer>> JUNK_HELD = new ConcurrentHashMap<>();
   private Map<Item, Integer> lootBeforeItems;
   private Map<Item, Integer> kitBaseline = new HashMap<>();
   private long baselineAt;
   private boolean baselineReady;
   private BlockPos sentTarget;
   private long lastJunkDrop;
   private long junkDelay = 150L;
   private int junkDrops;
   private float junkYaw;
   private boolean junkYawSet;
   private long junkWindowStart;
   private WardenNumber openDistance;
   private volatile List<AutoWarden.ChestEspEntry> espChests = Collections.emptyList();
   private WardenNumber fleeDistance;

   private WardenMode depositMode;
   private WardenMode carrotSource;
   private BlockPos hopperPos;
   private BlockPos hopperStand;
   private final HashSet<BlockPos> hopperBad = new HashSet<>();
   private int hopperTicks;
   private long hopperEmptySince;
   private long lastHopperDrop;
   private long hopperDelay = 90L;
   private long hopperNoneMsg;
   private long hopperScanAt;
   private long chestChosenAt;
   private double chestPathEta = -1.0;
   private BlockPos waitGonePos;
   private long chestWaitSince;
   private long waitGoneSince;
   private int waitGoneTries;
   private long reachAt;
   private boolean reachValue;
   private long dropWanderUntil;
   private long nextWanderAt;
   private BlockPos cornerPos;
   private float cornerYaw;
   private int cornerTicks;
   private int ecTries;

   private WardenBoolean hideAtEdge;
   private WardenBoolean silentLook;
   private final HashMap<BlockPos, Integer> openCounts = new HashMap<>();
   private BlockPos patrolChest;
   private long patrolSwitchAt;
   private List<BlockPos> patrolCandidates = List.of();
   private final WardenChestCircuit<BlockPos> chestCircuit = new WardenChestCircuit<>();
   private BlockPos roamingChest;
   private long roamingProgressAt;
   private double roamingDistance = Double.MAX_VALUE;
   private String patrolDetail = "Поиск сундука";
   private boolean combatWasActive;
   private boolean depositAfterCombat;
   private long ignoreLookUntil;
   private boolean hiding;
   private BlockPos hideSpot;
   private long hideRecalcAt;
   private long hideGoAt;
   private long nextIdleLookAt;
   private long farSince;
   private long rememberedGoAt;
   private final LinkedHashSet<BlockPos> inactiveMemory = new LinkedHashSet<>();
   private boolean fleeing;
   private long fleeUntil;
   private long lastFleeGo;
   private WardenBoolean fleePlayers;
   private WardenNumber playerFleeDistance;
   private WardenBoolean relogWithLoot;
   private WardenNumber relogDelay;
   private final HashMap<UUID, double[]> playerTrack = new HashMap<>();
   private PlayerEntity armedThreat;
   private long threatUntil;
   private boolean playerFleeing;
   private long lastPlayerFleeGo;
   private boolean relogging;
   private long relogAt;
   private WardenMode lootEscape;
   private boolean hubPending;
   private long hubSince;
   private long hubWait;
   private int hubAnarchy;
   private long lootEscapeAt;
   private WardenBoolean stayAtBase;
   private volatile boolean trialKeyRefused;
   private boolean lootSinceDeposit;
   private long statTickAt;
   private boolean enabledC;
   private boolean enabledD;
   private boolean enabledE;
   private boolean enabledF;
   private boolean enabledG;
   private int countA;
   private int countB;
   private int countC;
   private int countD;
   private int countE;
   private int countF;
   private int countG = -1;
   private Vec3d vec3d = Vec3d.ZERO;
   private long timestamp;
   private long timestampA;
   private long timestampB;
   private long timestampC;
   private long timestampD;
   private long timestampE;
   private long timestampF;
   private float magnitude;
   private float magnitudeA;
   private float magnitudeB;
   private int countH;
   private int countI;
   private int countJ;
   private int countK;
   private Object anarchySentWorld;
   private Object anarchyWorld;
   private int anarchyOverride;

   private static final boolean GIVE_UP_EARLY = false;
   private static final long REACH_TTL = 20000L;
   private static final ArrayList<WardenReachMap> SHARED_REACH = new ArrayList<>();
   private static long reachWindow;
   private static long reachUsed;
   private WardenReachMap reach;
   private Object reachWorld;


   private BlockPos chestStuckPos;
   private BlockPos chestFarPos;
   private long chestFarSince;
   private long chestStuckSince;
   private final HashMap<BlockPos, Integer> stuckCount = new HashMap<>();
   private int chestClicks;
   private long lastUiClick;
   private long supplyNoticeAt;
   private long uiDelay = 90L;
   private long lastOpenClick;
   private long openDelay = 300L;
   private boolean standsGaveUp;
   private long noAnarchySince;
   private long depositWaitSince;
   private long lobbyCommandAt;
   private Map<String, Integer> depositBefore;
   private Map<String, Integer> lootBefore;
   private final Map<String, Integer> sessionLoot = new LinkedHashMap<>();
   private final Map<String, Integer> sessionDeposited = new LinkedHashMap<>();
   private boolean lastLootGained;
   private final HashMap<BlockPos, long[]> timerCache = new HashMap<>();
   private Object timerCacheWorld;
   private final HashMap<Long, Object[]> chunkChests = new HashMap<>();
   private Object chunkChestWorld;
   private static final ExecutorService DIAG_WRITER = Executors.newSingleThreadExecutor(runnableU -> {
      Thread threadJ = new Thread(runnableU, "recoin-awlog");
      threadJ.setDaemon(true);
      return threadJ;
   });
   private BlockPos failedGoal;
   private int failedGoalTimes;
   private long failedGoalRetryAt;
   private long goalSentAt;
   private long homeGuardAt;
   private long junkBusySince;
   private long junkPausedUntil;

   private static synchronized WardenReachMap sharedReach(int countAGG, int countAGH, int countAGI, long timestampFQ) {
      SHARED_REACH.removeIf(probeMinXComponent -> timestampFQ - probeMinXComponent.createdAt() > 20000L);

      for (WardenReachMap probeMinXComponentA : SHARED_REACH) {
         if (probeMinXComponentA.seen(countAGG, countAGH, countAGI)
            || probeMinXComponentA.seen(countAGG, countAGH - 1, countAGI)
            || probeMinXComponentA.seen(countAGG, countAGH + 1, countAGI)) {
            return probeMinXComponentA;
         }
      }

      return null;
   }

   private static synchronized void shareReach(WardenReachMap probeMinXComponentB) {
      SHARED_REACH.removeIf(probeMinXComponentC -> System.currentTimeMillis() - probeMinXComponentC.createdAt() > 20000L);
      if (SHARED_REACH.size() < 6 && !SHARED_REACH.contains(probeMinXComponentB)) {
         SHARED_REACH.add(probeMinXComponentB);
      }
   }

   private WardenReachMap reachMap() {
      if (this.pathPrecheck.isChecked() && mc.world != null && mc.player != null && this.checkStateB()) {
         long timestampFR = System.currentTimeMillis();
         BlockPos blockPosEJ = mc.player.getBlockPos();
         WardenReachMap probeMinXComponentD = this.reach;
         if (probeMinXComponentD != null && this.reachWorld == mc.world && timestampFR - probeMinXComponentD.createdAt() <= 20000L) {
            int countAGJ = !probeMinXComponentD.seen(blockPosEJ.getX(), blockPosEJ.getY(), blockPosEJ.getZ())
                  && !probeMinXComponentD.seen(blockPosEJ.getX(), blockPosEJ.getY() - 1, blockPosEJ.getZ())
                  && !probeMinXComponentD.seen(blockPosEJ.getX(), blockPosEJ.getY() + 1, blockPosEJ.getZ())
               ? 0
               : 1;
            if (!probeMinXComponentD.done() || probeMinXComponentD.partial() && timestampFR - probeMinXComponentD.createdAt() < 1500L || countAGJ != 0) {
               return probeMinXComponentD;
            }
         }

         probeMinXComponentD = sharedReach(blockPosEJ.getX(), blockPosEJ.getY(), blockPosEJ.getZ(), timestampFR);
         if (probeMinXComponentD == null) {
            probeMinXComponentD = new WardenReachMap(
               new AutoWarden.WorldProbe(mc.world),
               -2084,
               -1904,
               -2093,
               -1912,
               mc.world.getBottomY(),
               mc.world.getBottomY() + mc.world.getHeight(),
               blockPosEJ.getX(),
               blockPosEJ.getY(),
               blockPosEJ.getZ(),
               timestampFR
            );
         }

         this.reach = probeMinXComponentD;
         this.reachWorld = mc.world;
         return probeMinXComponentD;
      } else {
         this.reach = null;
         return null;
      }
   }

   private void stepReach() {
      WardenReachMap probeMinXComponentE = this.reach;
      if (probeMinXComponentE != null && !probeMinXComponentE.done() && this.isState()) {
         long timestampFS = System.currentTimeMillis();
         long timestampFT;
         synchronized (AutoWarden.class) {
            if (timestampFS - reachWindow >= 50L) {
               reachWindow = timestampFS;
               reachUsed = 0L;
            }

            timestampFT = 2000000L - reachUsed;
         }

         if (timestampFT > 0L) {
            long timestampFU = System.nanoTime();
            boolean enabledFK = probeMinXComponentE.step(timestampFT);
            synchronized (AutoWarden.class) {
               reachUsed = reachUsed + (System.nanoTime() - timestampFU);
            }

            if (enabledFK && probeMinXComponentE.decisive() && !probeMinXComponentE.sawUnloaded()) {
               shareReach(probeMinXComponentE);
            }
         }
      }
   }

   private boolean chestCutOff(BlockPos blockPosEK) {
      WardenReachMap probeMinXComponentF = this.reachMap();
      return probeMinXComponentF != null && probeMinXComponentF.cutOff(blockPosEK.getX(), blockPosEK.getY(), blockPosEK.getZ(), 4);
   }

   private boolean standCutOff(BlockPos blockPosEL) {
      WardenReachMap probeMinXComponentG = this.reachMap();
      return probeMinXComponentG != null && probeMinXComponentG.deadCell(blockPosEL.getX(), blockPosEL.getY(), blockPosEL.getZ());
   }

   private boolean checkStateForBlockPos(BlockPos blockPosEM) {
      return mc.world.getBlockState(blockPosEM).getCollisionShape(mc.world, blockPosEM).isEmpty()
         && mc.world.getBlockState(blockPosEM.up()).getCollisionShape(mc.world, blockPosEM.up()).isEmpty()
         && !mc.world.getBlockState(blockPosEM.down()).getCollisionShape(mc.world, blockPosEM.down()).isEmpty()
         && !this.checkStateForBlockPosC(blockPosEM)
         && !this.checkStateForBlockPosC(blockPosEM.up())
         && !this.checkStateForBlockPosC(blockPosEM.down());
   }

   public static boolean checkState() {
      AutoWarden module = getInstance();
      return module != null && module.isState();
   }

   public static boolean autoWardenRunning() {
      return checkState();
   }

   private void updateState() {
      if (mc.player != null && mc.world != null && mc.interactionManager != null) {
         this.statTick();
         if (this.relogging) {
            if (System.currentTimeMillis() - this.relogAt < (long)this.relogDelay.getValue() * 1000L + 60000L) {
               return;
            }

            this.relogging = false;
         }

         if (this.hubPending) {
            if (System.currentTimeMillis() - this.hubSince < Math.max(3000L, this.hubWait)) {
               return;
            }

            this.hubPending = false;
            this.lootEscapeAt = System.currentTimeMillis();
            this.updateStateForText("home", Math.max(0, this.hubAnarchy), AutoWarden.ValuesMode.DEPOSIT);
         }

         if (this.countH <= 0) {
            this.countH = this.getCountB();
         }

         if (this.lobbyTick()) {
            return;
         }

         if (mc.player.getEntityPos().squaredDistanceTo(this.vec3d) < 0.0025) {
            this.countC++;
         } else {
            this.countC = 0;
         }

         this.vec3d = mc.player.getEntityPos();
         this.autoRespawn();
         if (!this.enabledF && !(mc.currentScreen instanceof DeathScreen)) {
            this.countOpenedChest();
            if (this.trialKeyRefused) {
               this.trialKeyRefused = false;
               this.skipKeyChest();
               return;
            }

            this.updateStateC();
            this.updateStateB();
            this.updateStateG();
            if (this.arenaGuard()) {
               return;
            }

            if (this.armedPlayerTick()) {
               return;
            }

            if (this.fleeFromWarden()) {
               return;
            }

            this.homeGuard();
            if (this.depositAfterCombat && !this.pvpActive()
                  && (this.valuesMode == ValuesMode.HUNT || this.valuesMode == ValuesMode.CHEST)
                  && !this.checkStateC()) {
               this.depositAfterCombat = false;
               this.updateStateF();
               this.updateStateForText("home home", this.baseAnarchy(), ValuesMode.DEPOSIT);
               return;
            }
            if (this.dropJunkTick()) {
               return;
            }

            if (this.checkStateG()) {
               this.updateStateE();
            } else if (this.checkStateN() || this.checkStateL()) {
               return;
            }

            if (this.checkStateB() || this.valuesMode != AutoWarden.ValuesMode.HUNT && this.valuesMode != AutoWarden.ValuesMode.CHEST) {
               switch (this.valuesMode) {
                  case SUPPLY:
                     if (this.checkStateC()) {
                        if (!this.ecMode()) {
                           this.learnChest(true);
                        }
                        if (this.checkStateA()
                           || this.startedAtMillisComponent.hasExceededMillis(15000L) && mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
                           this.updateStateA();
                           if (this.blockPos != null) {
                              this.elementsA.add(this.blockPos);
                           }

                           if (this.checkStateI() && System.currentTimeMillis() - this.supplyNoticeAt > 15000L) {
                              this.supplyNoticeAt = System.currentTimeMillis();
                              WardenSupplyPlan supplies = this.supplyPlan();
                              List<String> missing = new ArrayList<>();
                              if (supplies.needsFood()) missing.add("золотые морковки " + supplies.food() + "/" + WardenSupplyPlan.FOOD_TARGET);
                              if (supplies.needsSpeed()) missing.add("зелье скорости");
                              if (supplies.needsInvisibility()) missing.add("зелье невидимости");
                              WardenMessages.updateStateForTextE("Не хватает: " + String.join(", ", missing) + ". Остаюсь на базе, ищу расходники.");
                           }
                           this.updateStateForValuesMode(this.checkStateI() ? AutoWarden.ValuesMode.SUPPLY : AutoWarden.ValuesMode.BUFF);
                           return;
                        }

                        return;
                     }

                     if (mc.player.age % 20 == 0 && this.depositReachable()) {
                        this.updateStateForValuesMode(AutoWarden.ValuesMode.DEPOSIT);
                        return;
                     }

                     if (!this.checkStateI()) {
                        this.updateStateForValuesMode(AutoWarden.ValuesMode.BUFF);
                        return;
                     }

                     if (this.ecMode()) {
                        this.ecOpenTick();
                     } else {
                        this.updateStateForChestType(ChestType.SINGLE, AutoWarden.ValuesMode.SUPPLY);
                     }
                     break;
                  case BUFF:
                     if (mc.player.getHealth() < 16.0F && mc.player.getHungerManager().getFoodLevel() >= 18) {
                        return;
                     }

                     int countAGK = this.workAnarchy();
                     if (!this.onArena() || countAGK > 0 && this.getCountB() != countAGK) {
                        if (this.separateMode() && countAGK > 0 && this.getCountB() <= 0 && !this.startedAtMillisComponent.hasExceededMillis(20000L)) {
                           return;
                        }

                        if (this.onArena() && countAGK > 0 && this.getCountB() <= 0 && !this.startedAtMillisComponent.hasExceededMillis(8000L)) {
                           return;
                        }

                        if (countAGK > 0 && this.getCountB() > 0 && this.getCountB() != countAGK) {
                           this.updateStateForText(this.huntCommandLine(), countAGK, AutoWarden.ValuesMode.HUNT);
                           return;
                        }

                        this.updateStateForText(this.huntCommandLine(), 0, AutoWarden.ValuesMode.HUNT);
                        break;
                     }

                     this.elements.clear();
                     this.countedChests.clear();
this.resetPatrol();
                     this.tempSkip.clear();
                     this.countK = 0;
                     this.badStands.clear();
                     this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
                     return;
                  case WARP:
                     if (this.valuesModeA == ValuesMode.HUNT && this.onArena() && this.getCountB() == this.workAnarchy()
                           && (this.count <= 0 || this.getCountB() == this.count)) {
                        this.count = 0;
                        this.text = null;
                        this.elements.clear();
                        this.countedChests.clear();
                        this.resetPatrol();
                        this.tempSkip.clear();
                        this.countK = 0;
                        this.limitSince = 0L;
                        this.badStands.clear();
                        this.hiding = false;
                        this.hideSpot = null;
                        this.updateStateF();
                        this.updateStateForValuesMode(ValuesMode.HUNT);
                        return;
                     }
                     if (this.count > 0) {
                        if (this.enabledA
                           && this.anarchySentWorld != null
                           && mc.world != null
                           && mc.world != this.anarchySentWorld
                           && this.getCountB() != this.count) {
                           this.anarchyWorld = mc.world;
                           this.anarchyOverride = this.count;
                        }

                        if (this.getCountB() != this.count) {
                           if (this.enabledA && !this.startedAtMillisComponent.hasExceededMillis(20000L)) {
                              return;
                           }

                           this.updateStateA();
                           this.updateStateF();
                           this.sendCommand("an" + this.count);
                           this.anarchySentWorld = mc.world;
                           this.enabledA = true;
                           this.startedAtMillisComponent.reset();
                           return;
                        }

                        if (this.enabledA && !this.startedAtMillisComponent.hasExceededMillis(4000L)) {
                           return;
                        }

                        this.count = 0;
                        this.enabledA = false;
                        this.enabledB = false;
                        this.startedAtMillisComponent.reset();
                        return;
                     }

                     if (this.text == null) {
                        this.updateStateForValuesMode(this.valuesModeA);
                        return;
                     }

                     if (!this.enabledA) {
                        this.updateStateA();
                        this.updateStateF();
                        this.sendCommand(this.text);
                        this.enabledA = true;
                        this.startedAtMillisComponent.reset();
                        return;
                     }

                     if (!this.enabledB) {
                        if (this.checkStateK()) {
                           this.startedAtMillisComponent.reset();
                        }

                        if (this.startedAtMillisComponent.hasExceededMillis(8000L)) {
                           this.enabledA = false;
                        }

                        return;
                     }

                     if (this.checkStateK()) {
                        return;
                     }

                     if (this.checkStateD()) {
                        return;
                     }

                     if (this.valuesModeA == AutoWarden.ValuesMode.HUNT) {
                        if (!this.separateMode() && this.getCountB() > 0 && this.getCountC() > 0 && this.getCountB() != this.getCountC()) {
                           WardenMessages.updateStateForTextE(
                              "Клан-хом утащил на анархию " + this.getCountB() + " вместо " + this.getCountC() + " — убираю её из списка выездных."
                           );
                           this.elementsB.remove(Integer.valueOf(this.getCountC()));
                        }

                        this.elements.clear();
                        this.countedChests.clear();
this.resetPatrol();
                        this.tempSkip.clear();
                        this.countK = 0;
                        this.badStands.clear();
                        this.hiding = false;
                        this.hideSpot = null;
                        this.pruneChestMemory();
                     }

                     this.updateStateForValuesMode(this.valuesModeA);
                     break;
                  case HUNT:
                     if (!this.atHome() && !this.onMainAnarchy() && this.onArena()) {
                        if (!this.checkStateForBlockPosE(mc.player.getBlockPos())) {
                           if (mc.player.age % 20 == 0 && this.countK >= (int)this.chestsPerRound.getValue() && this.depositReachable()) {
                              this.updateStateF();
                              this.updateStateForValuesMode(AutoWarden.ValuesMode.DEPOSIT);
                              return;
                           }

                           if (!this.startedAtMillisComponentA.hasExceededMillis(3000L)) {
                              return;
                           }

                           this.startedAtMillisComponentA.reset();
                           this.updateStateForBlockPosA(this.getBlockPosForBlockPos(mc.player.getBlockPos()));
                           return;
                        }

                        if (this.trialScreen()) {
                           return;
                        }

                        if (this.checkStateC()) {
                           this.lootSnapshot();
                           if (!this.checkStateForEnabled(true, slotAB -> !this.checkStateForItemStackD(slotAB.getStack()))) {
                              return;
                           }

                           this.lootReport();
                           this.updateStateA();
                           this.enabledG = false;
                           return;
                        }

                        if (this.countK < (int)this.chestsPerRound.getValue()
                           && !this.checkStateE()
                           && !(mc.player.getHealth() < 7F)
                           && mc.player.getHungerManager().getFoodLevel() > 6) {
                           this.patrolTick();
                           break;
                        }

                        if (this.limitSince == 0L) {
                           this.limitSince = System.currentTimeMillis();
                        }

                        if (this.pvpActive()) {
                           if (this.hideAtEdge.isChecked()) {
                              this.hideAtEdgeTick();
                           } else {
                              this.updateStateD();
                           }

                           return;
                        }

                        this.limitSince = 0L;
                        this.hiding = false;
                        this.hideSpot = null;
                        this.updateStateF();
                        this.updateStateForValuesMode(AutoWarden.ValuesMode.ARENA);
                        return;
                     }

                     this.updateStateF();
                     this.updateStateForValuesMode(AutoWarden.ValuesMode.DEPOSIT);
                     return;
                  case CHEST:
                     if (this.blockPos != null && mc.world.getBlockEntity(this.blockPos) instanceof ChestBlockEntity && !this.ignoredChest(this.blockPos)) {
                        if (this.trialScreen()) {
                           return;
                        }

                        if (this.checkStateC()) {
                           this.chestStuckSince = System.currentTimeMillis();
                           this.lootSnapshot();
                           if (!this.checkStateForEnabled(true, slotAC -> !this.checkStateForItemStackD(slotAC.getStack()))
                              && !this.startedAtMillisComponent.hasExceededMillis(10000L)) {
                              return;
                           }

                           this.lootReport();
                           this.updateStateA();
                           int countAGL = this.getCountForBlockPos(this.blockPos);
                           if (!this.lastLootGained && countAGL >= 0 && countAGL <= 3 && this.waitGoneTries < 2) {
                              this.waitGoneTries++;
                              this.waitGonePos = this.blockPos;
                              this.waitGoneSince = System.currentTimeMillis();
                              BlockPos blockPosEP = this.blockPos;
                              BlockPos blockPosEQ = this.blockPosA;
                              boolean enabledFL = this.enabledG;
                              this.updateStateForValuesMode(AutoWarden.ValuesMode.CHEST);
                              this.blockPos = blockPosEP;
                              this.blockPosA = blockPosEQ;
                              this.enabledG = enabledFL;
                              return;
                           }

                           this.waitGoneTries = 0;
                           this.waitGonePos = null;
                           this.unreachableFails.remove(this.blockPos);
                           this.unreachableUntil.remove(this.blockPos);
                           this.stuckCount.remove(this.blockPos);
                           this.elements.add(this.blockPos);
                           this.enabledG = false;
                           this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
                           return;
                        }

                        if (mc.player.age % 10 == 0 && this.trialChest(this.blockPos)) {
                           this.skipKeyChest();
                           return;
                        }

                        if (this.chestStuck()) {
                           return;
                        }

                        if (this.goalDeadEnd()) {
                           this.forgetDeadEnd();
                           if (this.blockPosA != null) {
                              this.badStands.computeIfAbsent(this.blockPos, blockPosER -> new HashSet<>()).add(this.blockPosA);
                              BlockPos blockPosES = this.getBlockPosForBlockPosA(this.blockPos);
                              if (blockPosES != null) {
                                 this.blockPosA = blockPosES;
                                 this.countA = 0;
                                 this.enabledC = false;
                                 this.updateStateForBlockPosA(blockPosES);
                                 return;
                              }
                           }

                           this.badStands.remove(this.blockPos);
                           this.blockPosA = this.getBlockPosForBlockPosA(this.blockPos);
                           this.countA = 0;
                           this.enabledC = false;
                           if (this.blockPosA != null) {
                              this.updateStateForBlockPosA(this.blockPosA);
                           }

                           return;
                        }

                        int countAGM = this.getCountForBlockPos(this.blockPos);
                        if (countAGM > this.openWindow(this.blockPos)) {
                           if (this.diagOn()) {
                              this.diag("EXIT timer-above-window" + this.chestInfo(this.blockPos));
                           }

                           WardenMessages.updateStateForTextE(
                              "&7[AW] уход: таймер " + countAGM + " с больше окна " + this.openWindow(this.blockPos) + " с"
                           );
                           this.tempSkip.put(this.blockPos, System.currentTimeMillis() + (countAGM - this.openWindow(this.blockPos)) * 1000L);
                           this.updateStateF();
                           this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
                           return;
                        }

                        if (this.enabledD) {
                           int countAGN = this.getCountForBlockPos(this.blockPos);
                           if (countAGN > this.openWindow(this.blockPos)) {
                              WardenMessages.updateStateForTextE("&7[AW] уход: таймер " + countAGN + " с больше окна");
                              this.tempSkip.put(this.blockPos, System.currentTimeMillis() + (countAGN - this.openWindow(this.blockPos)) * 1000L);
                              this.updateStateF();
                              this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
                              return;
                           }

                           if (countAGN >= 0) {
                              this.enabledD = false;
                           } else if (mc.player.age % 10 == 0) {
                              BlockPos blockPosET = this.getBlockPos();
                              if (blockPosET != null && !blockPosET.equals(this.blockPos) && this.getCountForBlockPos(blockPosET) >= 0) {
                                 this.blockPos = blockPosET;
                                 this.blockPosA = this.getBlockPosForBlockPosA(blockPosET);
                                 this.countA = 0;
                                 this.enabledC = false;
                                 this.updateStateForBlockPosA(this.blockPosA);
                                 return;
                              }
                           }
                        }

                        if (!this.checkStateForBlockPosB(this.blockPos, this.blockPosA)) {
                           return;
                        }

                        this.standsGaveUp = false;
                        if (this.blockPos.equals(this.waitGonePos)) {
                           int countAGO = this.getCountForBlockPos(this.blockPos);
                           if (countAGO >= 0 && countAGO <= 3 && System.currentTimeMillis() - this.waitGoneSince < 20000L) {
                              this.updateStateF();
                              return;
                           }

                           this.waitGonePos = null;
                           this.countB = 0;
                        }

                        if (mc.player.age % 10 == 0) {
                           int countAGP = this.getCountForBlockPos(this.blockPos);
                           if (countAGP > 5) {
                              BlockPos blockPosEU = this.getBlockPos();
                              if (blockPosEU != null
                                 && !blockPosEU.equals(this.blockPos)
                                 && this.getCountForBlockPos(blockPosEU) == 0
                                 && this.chestEta(blockPosEU) < countAGP) {
                                 WardenMessages.updateStateForTextE(
                                    "&7[AW] уход к готовому сундуку " + blockPosEU.toShortString() + " (здесь ещё " + countAGP + " с)"
                                 );
                                 this.updateStateF();
                                 this.blockPos = blockPosEU;
                                 this.blockPosA = this.getBlockPosForBlockPosA(blockPosEU);
                                 this.countA = 0;
                                 this.enabledC = false;
                                 this.waitGonePos = null;
                                 this.waitGoneTries = 0;
                                 this.updateStateForBlockPosA(this.blockPosA != null ? this.blockPosA : blockPosEU);
                                 return;
                              }
                           }
                        }

                        if (mc.player.age % 20 == 0 && this.diagOn()) {
                           this.diag("TICK " + this.chestInfo(this.blockPos));
                        }

                        if (this.getCountForBlockPos(this.blockPos) > 0) {
                           if (this.chestWaitSince == 0L) {
                              this.chestWaitSince = System.currentTimeMillis();
                           }

                           if (System.currentTimeMillis() - this.chestWaitSince < (this.sliderSettingA.intValue() + 25) * 1000L) {
                              this.updateStateF();
                              return;
                           }

                           this.chestWaitSince = 0L;
                           if (this.diagOn()) {
                              this.diag("EXIT waited-timer-limit" + this.chestInfo(this.blockPos));
                           }

                           WardenMessages.updateStateForTextE("&7[AW] уход: ждал таймер дольше лимита");
                           this.tempSkip.put(this.blockPos, System.currentTimeMillis() + 30000L);
                           this.updateStateF();
                           this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
                           return;
                        }

                        if (this.countB++ > (this.chestClicks >= 4 ? 200 : 600)) {
                           if (this.diagOn()) {
                              this.diag("EXIT cannot-open" + this.chestInfo(this.blockPos));
                           }

                           int countAGQ = this.stuckCount.merge(this.blockPos.toImmutable(), 1, Integer::sum);
                           long timestampFV = Math.min(600000L, 45000L * countAGQ * countAGQ);
                           WardenMessages.updateStateForTextE(
                              "&7[AW] уход: не смог открыть за "
                                 + (this.chestClicks >= 4 ? 10 : 30)
                                 + " с (кликов "
                                 + this.chestClicks
                                 + "), попытка "
                                 + countAGQ
                                 + ", пропуск "
                                 + timestampFV / 1000L
                                 + " с, таймер читается "
                                 + this.getCountForBlockPos(this.blockPos)
                                 + ", рядом: "
                                 + this.nearbyTexts(this.blockPos)
                           );
                           this.tempSkip.put(this.blockPos.toImmutable(), System.currentTimeMillis() + timestampFV);
                           this.updateStateF();
                           this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
                           return;
                        }

                        if (!this.checkStateForBlockPosG(this.blockPos)) {
                           if (this.countB % 20 == 1) {
                              this.updateStateForBlockPosA(this.blockPosA != null ? this.blockPosA : this.blockPos);
                           }

                           return;
                        }

                        this.updateStateF();
                        this.updateStateForBlockPos(this.blockPos);
                        break;
                     }

                     if (this.blockPos != null) {
                        WardenMessages.updateStateForTextE(
                           "&7[AW] уход от "
                              + this.blockPos.toShortString()
                              + ": "
                              + (this.ignoredChest(this.blockPos) ? "сундук в игноре" : "блока-сундука нет")
                        );
                     }

                     this.updateStateF();
                     this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
                     return;
                  case ARENA:
                     if (this.dropJunkTick(true)) {
                        return;
                     }

                     if (this.checkStateD()) {
                        return;
                     }

                     if (this.getCountA() != -1) {
                        if (!this.uiReady()) {
                           return;
                        }

                        WardenInventory.updateStateForCountF(this.getCountA(), 0, SlotActionType.PICKUP, false);
                        this.startedAtMillisComponent.reset();
                        return;
                     }

                     if (this.enabledB) {
                        if (!this.startedAtMillisComponent.hasExceededMillis(1500L)) {
                           return;
                        }

                        this.updateStateForText("home home", this.baseAnarchy(), AutoWarden.ValuesMode.DEPOSIT);
                        return;
                     }

                     if (this.baseAnarchy() > 0 && this.getCountB() > 0 && this.getCountB() != this.baseAnarchy()) {
                        this.updateStateForText("home home", this.baseAnarchy(), AutoWarden.ValuesMode.DEPOSIT);
                        return;
                     }

                     if (!this.enabledA) {
                        this.sendCommand("darena");
                        this.enabledA = true;
                        this.startedAtMillisComponent.reset();
                        return;
                     }

                     if (!this.startedAtMillisComponent.hasExceededMillis(4000L)) {
                        return;
                     }

                     this.updateStateA();
                     this.enabledA = false;
                     break;
                  case DEPOSIT:
                     if (this.hopperMode()) {
                        this.hopperDepositTick();
                     } else {
                        if (this.checkStateC()) {
                           this.learnChest(false);
                           if (this.depositBefore == null) {
                              this.depositBefore = this.inventoryCounts();
                           }

                           if (!this.checkStateForEnabled(false, this::checkStateForSlot)) {
                              if (this.getCountForGenericContainerScreenHandlerA((GenericContainerScreenHandler)mc.player.currentScreenHandler) != -1) {
                                 return;
                              }

                              WardenMessages.updateStateForTextE("Сундук выгрузки заполнен, ищу следующий.");
                              this.elementsA.add(this.blockPos);
                              this.updateStateA();
                              this.updateStateForValuesMode(AutoWarden.ValuesMode.DEPOSIT);
                              return;
                           }

                           if (!this.checkStateF()) {
                              return;
                           }

                           this.notifyDeposit();
                           this.updateStateA();
                           if (++this.countJ > 2) {
                              this.countI++;
                           }

                           this.updateStateForValuesMode(AutoWarden.ValuesMode.SUPPLY);
                           return;
                        }

                        this.updateStateForChestType(ChestType.LEFT, AutoWarden.ValuesMode.DEPOSIT);
                     }
               }
            } else {
               WardenMessages.updateStateForTextE(
                  "Измерение «" + mc.world.getRegistryKey().getValue().getPath() + "» вместо оверворлда — ухожу домой сдаваться."
               );
               this.updateStateForText("home", Math.max(0, this.baseAnarchy()), AutoWarden.ValuesMode.DEPOSIT);
            }
         } else {
            this.updateStateH();
         }
      }
   }

   private boolean checkStateForItemStack(ItemStack itemStackEW, RegistryEntry<StatusEffect> registryEntryF) {
      if (itemStackEW.isOf(Items.POTION) && itemStackEW.get(DataComponentTypes.POTION_CONTENTS) != null) {
         for (StatusEffectInstance statusEffectInstanceK : ((PotionContentsComponent)itemStackEW.get(DataComponentTypes.POTION_CONTENTS)).getEffects()) {
            if (statusEffectInstanceK.getEffectType().value() == registryEntryF.value()) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private double getMagnitudeForBlockPos(BlockPos blockPosEV) {
      double magnitudeATQ = Double.MAX_VALUE;

      for (BlockPos blockPosEW : this.elementsC) {
         magnitudeATQ = Math.min(magnitudeATQ, Math.hypot(blockPosEW.getX() - blockPosEV.getX(), blockPosEW.getZ() - blockPosEV.getZ()));
      }

      return magnitudeATQ;
   }

   private void sendCommand(String textXQ) {
      BotSession nickRealComponentCF = BotSessions.contextSession();
      WardenMessages.updateStateForTextE(
         (nickRealComponentCF != null && !nickRealComponentCF.isActive() ? "&7" + nickRealComponentCF.getName() + "&r: " : "") + "AutoWarden пишет &7/" + textXQ
      );
      mc.player.networkHandler.sendChatCommand(textXQ);
   }

   private void countOpenedChest() {
      this.containerWasOpen = this.checkStateC();
   }

   private void countLootedChest() {
      if ((this.valuesMode == AutoWarden.ValuesMode.HUNT || this.valuesMode == AutoWarden.ValuesMode.CHEST)
         && (mc.currentScreen == null || !keyText(mc.currentScreen.getTitle().getString()))
         && (this.blockPos == null || this.countedChests.add(this.blockPos))) {
         this.countK++;
         ru.recoin.common.util.warden.FarmStats.chest();
         WardenMessages.updateStateForTextE("Сундук &7" + this.countK + "&r из &7" + (int)this.chestsPerRound.getValue());
      }
   }

   private static boolean keyText(String textXR) {
      String textXS = textXR.toLowerCase(Locale.ROOT);
      return textXS.contains("испытани") || textXS.contains("зловещ") || textXS.contains("ominous") || textXS.contains("trial") || textXS.contains("ключ");
   }

   private boolean trialScreen() {
      if (this.checkStateC() && mc.currentScreen != null && keyText(mc.currentScreen.getTitle().getString())) {
         if (this.blockPos != null) {
            this.trialBlocked.add(this.blockPos);
            this.elements.add(this.blockPos);
            this.rememberTrial(this.blockPos);
         }

         WardenMessages.updateStateForTextE("Сундук испытания — пропускаю.");
         this.updateStateA();
         this.blockPos = null;
         this.blockPosA = null;
         this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
         return true;
      } else {
         return false;
      }
   }

   private boolean chestStuck() {
      return false;
   }

   private void skipKeyChest() {
      BlockPos blockPosEX = this.blockPos;
      if (blockPosEX != null && (this.valuesMode == AutoWarden.ValuesMode.CHEST || this.valuesMode == AutoWarden.ValuesMode.HUNT)) {
         this.trialBlocked.add(blockPosEX);
         this.trialResult.add(blockPosEX);
         this.elements.add(blockPosEX);
         WardenMessages.updateStateForTextE("Сундук " + blockPosEX.toShortString() + " открывается только ключом испытаний — пропускаю.");
         this.rememberTrial(blockPosEX);
         this.updateStateF();
         this.blockPos = null;
         this.blockPosA = null;
         this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
      }
   }

   private void rememberTrial(BlockPos blockPosEY) {
      if (!WardenProfiles.ignored(blockPosEY.getX(), blockPosEY.getZ())
         && WardenProfiles.ignore(blockPosEY.getX(), blockPosEY.getZ())) {
         WardenMessages.updateStateForTextE(
            "&7Сундук испытания "
               + blockPosEY.getX()
               + " "
               + blockPosEY.getZ()
               + " добавлен в игнор навсегда (убрать: .autowarden ignore del "
               + blockPosEY.getX()
               + " "
               + blockPosEY.getZ()
               + ")."
         );
      }
   }

   private boolean trialChest(BlockPos blockPosEZ) {
      if (mc.world == null || !this.checkStateForBlockPosE(blockPosEZ)) {
         return false;
      }

      if (this.trialBlocked.contains(blockPosEZ)) {
         return true;
      }

      long timestampFW = System.currentTimeMillis();
      Long longStateE = this.trialChecked.get(blockPosEZ);
      if (longStateE != null
         && timestampFW - longStateE
            < (mc.player != null && mc.player.squaredDistanceTo(Vec3d.ofCenter(blockPosEZ)) > 1600.0 ? 3000L : 500L)) {
         return this.trialResult.contains(blockPosEZ);
      }

      byte countAGR = 0;

      for (Entity entityU : mc.world
         .getOtherEntities(
            mc.player,
            new Box(blockPosEZ).expand(2.0, 1.0, 2.0).stretch(0.0, 5.5, 0.0),
            entityV -> entityV instanceof ArmorStandEntity armorStandEntityF && armorStandEntityF.hasCustomName() || entityV instanceof TextDisplayEntity
         )) {
         String textXT = (entityU instanceof TextDisplayEntity textDisplayEntity ? textDisplayEntity.getText() : entityU.getName()).getString();
         if (keyText(textXT)) {
            countAGR = 1;
            break;
         }
      }

      this.trialChecked.put(blockPosEZ, timestampFW);
      if (countAGR != 0) {
         this.trialResult.add(blockPosEZ);
      } else {
         this.trialResult.remove(blockPosEZ);
      }

      return countAGR != 0;
   }

   private boolean checkStateForBlockPosA(BlockPos blockPosFA, ChestType chestType) {
      if (!mc.world.getBlockState(blockPosFA).contains(ChestBlock.CHEST_TYPE)) {
         return false;
      } else if (this.ignoredChest(blockPosFA)) {
         return false;
      } else if (chestType == ChestType.SINGLE && this.trialChest(blockPosFA)) {
         return false;
      } else {
         return chestType == ChestType.SINGLE
            ? mc.world.getBlockState(blockPosFA).get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE
            : mc.world.getBlockState(blockPosFA).get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE;
      }
   }

   public AutoWarden() {
      super("AutoWarden", "Auto Warden");
      settings().clear();
      if (autoWardenModule == null) autoWardenModule = this;
      sliderSettingA = new WardenNumber("Открывать от", "", 45, 5, 300, 1);
      chestsPerRound = new WardenNumber("Сундуков за заход", "", 2, 1, 5, 1);
      inactiveRange = new WardenNumber("Дальность поиска", "", 60, 5, 120, 5);
      chestEsp = new WardenBoolean("Подсветка сундуков", "Показывать сундуки на арене", true);
      packetOpen = new WardenBoolean("Открывать пакетом", "", false);
      diagnostics = new WardenBoolean("Диагностика", "", false);
      openDistance = new WardenNumber("Дистанция открытия", "", 3, 2, 4.5, 0.5);
      dropJunk = new WardenBoolean("Выкидывать лишнее", "", true);
      avoidItems = new WardenBoolean("Обходить мусор", "", true);
      pathPrecheck = new WardenBoolean("Проверять пути", "", true);
      useInvisibility = new WardenBoolean("Зелье невидимости", "Пить инвиз только после перехода на анархию фарма", true);
      fleeSetting = new WardenBoolean("Убегать от Вардена", "", true);
      fleeDistance = new WardenNumber("Дистанция бегства", "", 16, 6, 28, 1);
      fleePlayers = new WardenBoolean("Убегать от игроков", "", true);
      relogWithLoot = new WardenBoolean("Уносить лут", "", true);
      lootEscape = new WardenMode("Куда уносить лут", "", "Сразу на основу", "Сразу на основу");
      playerFleeDistance = new WardenNumber("Дистанция до игрока", "", 7, 3, 20, 1);
      relogDelay = new WardenNumber("Переждать", "", 30, 5, 300, 5);
      depositMode = new WardenMode("Сдача лута", "", "Сундук", "Сундук");
      stayAtBase = new WardenBoolean("Не бегать на основе", "", false);
      carrotSource = new WardenMode("Морковки", "", "Сундук", "Сундук");
      hideAtEdge = new WardenBoolean("Прятаться на краю", "", true);
      silentLook = new WardenBoolean("Скрытый поворот", "Голова крутится только на сервере, камера остаётся на месте", true);
      setup(supplyMemory(), lootMemory(), useSpeed, useInvisibility, silentLook, chestEsp);
   }

   private boolean uiReady() {
      long timestampFX = System.currentTimeMillis();
      if (timestampFX - this.lastUiClick < this.uiDelay) {
         return false;
      }

      this.lastUiClick = timestampFX;
      this.uiDelay = (long)WardenRandom.randomFloat(55F, 150F);
      if (ThreadLocalRandom.current().nextFloat() < 0.08F) {
         this.uiDelay = this.uiDelay + (long)WardenRandom.randomFloat(150F, 350.0F);
      }

      return true;
   }

   private boolean openReady() {
      long timestampFY = System.currentTimeMillis();
      if (timestampFY - this.lastOpenClick < this.openDelay) {
         return false;
      }

      this.lastOpenClick = timestampFY;
      boolean farming = this.valuesMode == ValuesMode.HUNT || this.valuesMode == ValuesMode.CHEST;
      this.openDelay = farming ? (this.remainingMs(this.blockPos) >= 0L ? 300L : 50L) : 100L;
      return true;
   }

   private double chestEta(BlockPos blockPosFB) {
      return Math.sqrt(mc.player.squaredDistanceTo(Vec3d.ofCenter(blockPosFB))) / 3.0 + 1.0;
   }

   private int openWindow(BlockPos blockPosFC) {
      return Math.max(this.sliderSettingA.intValue(), (int)Math.ceil(this.chestEta(blockPosFC) + 4.0));
   }

   private boolean hopperMode() {
      return this.depositMode != null && this.depositMode.isSelected("Воронки");
   }

   private boolean noWarp() {
      return this.hopperMode() && this.ecMode();
   }

   private boolean solidAt(BlockPos blockPosFD) {
      return !mc.world.getBlockState(blockPosFD).getCollisionShape(mc.world, blockPosFD).isEmpty();
   }

   private void pickCorner() {
      BlockPos blockPosFE = mc.player.getBlockPos();
      BlockPos blockPosFF = null;
      double magnitudeATR = Double.MAX_VALUE;
      float magnitudeATS = 0F;

      for (int countAGS = -20; countAGS <= 20; countAGS++) {
         for (int countAGT = -20; countAGT <= 20; countAGT++) {
            for (int countAGU = -2; countAGU <= 2; countAGU++) {
               BlockPos blockPosFG = blockPosFE.add(countAGS, countAGU, countAGT);
               if (this.checkStateForBlockPos(blockPosFG)) {
                  int countAGV = 0;
                  int countAGW = 0;
                  int countAGX = 0;

                  for (Direction directionP : Type.HORIZONTAL) {
                     BlockPos blockPosFH = blockPosFG.offset(directionP);
                     if (this.solidAt(blockPosFH) && this.solidAt(blockPosFH.up())) {
                        countAGX++;
                        countAGV += directionP.getOffsetX();
                        countAGW += directionP.getOffsetZ();
                     }
                  }

                  if (countAGX == 2 && countAGV != 0 && countAGW != 0) {
                     double magnitudeATT = Math.sqrt(countAGS * countAGS + countAGT * countAGT + countAGU * countAGU)
                        + ThreadLocalRandom.current().nextDouble() * 6.0;
                     if (magnitudeATT < magnitudeATR) {
                        magnitudeATR = magnitudeATT;
                        blockPosFF = blockPosFG;
                        magnitudeATS = (float)Math.toDegrees(Math.atan2(-countAGV, countAGW));
                     }
                  }
               }
            }
         }
      }

      this.cornerPos = blockPosFF != null ? blockPosFF : blockPosFE;
      this.cornerYaw = blockPosFF != null
         ? magnitudeATS
         : mc.player.getYaw() + WardenRandom.randomFloat(-40F, 40F);
      this.cornerTicks = 0;
   }

   private void wanderTick(long timestampFZ) {
      if (timestampFZ < this.nextWanderAt) {
         this.idleLook();
      } else {
         this.nextWanderAt = timestampFZ + (long)WardenRandom.randomFloat(700.0F, 1500.0F);
         if (ThreadLocalRandom.current().nextFloat() < 0.65F) {
            for (int countAGY = 0; countAGY < 8; countAGY++) {
               BlockPos blockPosFI = mc.player.getBlockPos().add(ThreadLocalRandom.current().nextInt(-3, 4), 0, ThreadLocalRandom.current().nextInt(-3, 4));
               if (this.checkStateForBlockPos(blockPosFI)) {
                  this.enabledC = false;
                  this.updateStateForBlockPosA(blockPosFI);
                  return;
               }
            }
         }

         this.updateStateF();
         this.idleLook();
      }
   }

   private void dropInPlace(int countAGZ, long timestampGA) {
      if (this.dropWanderUntil == 0L) {
         this.dropWanderUntil = timestampGA + (long)WardenRandom.randomFloat(2200F, 4200F);
      }

      if (timestampGA < this.dropWanderUntil) {
         this.wanderTick(timestampGA);
      } else {
         if (this.cornerPos == null) {
            this.updateStateF();
            this.pickCorner();
         }

         if (mc.player.squaredDistanceTo(Vec3d.ofBottomCenter(this.cornerPos)) > 0.8 && ++this.cornerTicks < 300) {
            this.updateStateForBlockPosA(this.cornerPos);
         } else {
            this.updateStateF();
            WardenMovement.getInstance().pauseForTicks(2);
            WardenRotation.getInstance()
               .updateStateForRotation(
                  new LookAngle(this.cornerYaw, 5F),
                  new TurnSpeed(40.0F, 40F, 30.0F, 30F),
                  300L
               );
            if (!(Math.abs(MathHelper.wrapDegrees(this.cornerYaw - mc.player.getYaw())) > 8F)
               && !(Math.abs(mc.player.getPitch() - 5.0F) > 8.0F)
               && timestampGA - this.lastHopperDrop >= this.hopperDelay) {
               this.lastHopperDrop = timestampGA;
               this.hopperDelay = (long)WardenRandom.randomFloat(60.0F, 130F);
               mc.interactionManager.clickSlot(0, countAGZ, 1, SlotActionType.THROW, mc.player);
            }
         }
      }
   }

   private boolean ecMode() {
      return this.carrotSource != null && this.carrotSource.isSelected("Эндер-сундук");
   }

   private int hopperDropSlot() {
      for (int countAHA = 0; countAHA < 36; countAHA++) {
         ItemStack itemStackEX = mc.player.getInventory().getStack(countAHA);
         if (!itemStackEX.isEmpty() && !this.checkStateForItemStackE(itemStackEX)) {
            return countAHA < 9 ? 36 + countAHA : countAHA;
         }
      }

      return -1;
   }

   private int droppableCount() {
      int countAHB = 0;

      for (int countAHC = 0; countAHC < 36; countAHC++) {
         ItemStack itemStackEY = mc.player.getInventory().getStack(countAHC);
         if (!itemStackEY.isEmpty() && !this.checkStateForItemStackE(itemStackEY)) {
            countAHB += itemStackEY.getCount();
         }
      }

      return countAHB;
   }

   private boolean hasHopperChest(BlockPos blockPosFJ) {
      for (int countAHD = -1; countAHD <= 1; countAHD++) {
         for (int countAHE = -1; countAHE <= 1; countAHE++) {
            for (int countAHF = -1; countAHF <= 1; countAHF++) {
               if ((countAHD != 0 || countAHE != 0 || countAHF != 0)
                  && mc.world.getBlockEntity(blockPosFJ.add(countAHD, countAHE, countAHF)) instanceof ChestBlockEntity) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private BlockPos findHopper(double magnitudeATU) {
      BlockPos blockPosFK = null;
      double magnitudeATV = magnitudeATU * magnitudeATU;

      for (int countAHG = mc.player.getChunkPos().x - 9; countAHG <= mc.player.getChunkPos().x + 9; countAHG++) {
         for (int countAHH = mc.player.getChunkPos().z - 9; countAHH <= mc.player.getChunkPos().z + 9; countAHH++) {
            if (mc.world.isChunkLoaded(countAHG, countAHH)) {
               for (BlockEntity blockEntityE : mc.world.getChunk(countAHG, countAHH).getBlockEntities().values()) {
                  if (blockEntityE instanceof HopperBlockEntity && !this.hopperBad.contains(blockEntityE.getPos())) {
                     double magnitudeATW = mc.player.squaredDistanceTo(Vec3d.ofCenter(blockEntityE.getPos()));
                     if (magnitudeATW < magnitudeATV && this.hasHopperChest(blockEntityE.getPos())) {
                        magnitudeATV = magnitudeATW;
                        blockPosFK = blockEntityE.getPos().toImmutable();
                     }
                  }
               }
            }
         }
      }

      return blockPosFK;
   }

   private BlockPos hopperStandFor(BlockPos blockPosFL) {
      BlockPos blockPosFM = null;
      double magnitudeATX = Double.MAX_VALUE;

      for (int countAHI = -3; countAHI <= 3; countAHI++) {
         for (int countAHJ = -3; countAHJ <= 3; countAHJ++) {
            int countAHK = countAHI * countAHI + countAHJ * countAHJ;
            if (countAHK >= 2 && countAHK <= 12) {
               for (int countAHL = -2; countAHL <= 2; countAHL++) {
                  BlockPos blockPosFN = blockPosFL.add(countAHI, countAHL, countAHJ);
                  if (this.checkStateForBlockPos(blockPosFN)) {
                     double magnitudeATY = mc.player.squaredDistanceTo(Vec3d.ofBottomCenter(blockPosFN));
                     if (magnitudeATY < magnitudeATX) {
                        magnitudeATX = magnitudeATY;
                        blockPosFM = blockPosFN;
                     }
                  }
               }
            }
         }
      }

      return blockPosFM;
   }

   private boolean depositReachable() {
      if (this.droppableCount() < 4) {
         return false;
      }

      if (this.hopperMode()) {
         long timestampGB = System.currentTimeMillis();
         if (timestampGB - this.reachAt > 3000L) {
            this.reachAt = timestampGB;
            this.reachValue = this.hopperDropSlot() != -1 && this.findHopper(32.0) != null;
         }

         return this.reachValue;
      } else {
         return this.checkStateM()
            && this.getBlockPosForPredicate(
                  blockPosFO -> this.storageChest(blockPosFO, false)
                     && !this.elementsA.contains(blockPosFO)
                     && mc.player.squaredDistanceTo(Vec3d.ofCenter(blockPosFO)) < 1024.0
                     && (!this.atHome() || this.homeReach(blockPosFO))
               )
               != null;
      }
   }

   private void hopperDepositTick() {
      if (mc.currentScreen instanceof HandledScreen) {
         mc.player.closeHandledScreen();
      } else {
         long timestampGC = System.currentTimeMillis();
         int countAHM = this.hopperDropSlot();
         if (countAHM < 0) {
            if (this.hopperEmptySince == 0L) {
               this.hopperEmptySince = timestampGC;
            }

            if (timestampGC - this.hopperEmptySince >= 900L) {
               this.updateStateF();
               this.notifyDeposit();
               if (++this.countJ > 2) {
                  this.countI++;
               }

               this.updateStateForValuesMode(AutoWarden.ValuesMode.SUPPLY);
            }
         } else {
            this.hopperEmptySince = 0L;
            if (this.depositBefore == null) {
               this.depositBefore = this.inventoryCounts();
            }

            if (this.hopperPos == null || !(mc.world.getBlockEntity(this.hopperPos) instanceof HopperBlockEntity)) {
               if (timestampGC - this.hopperScanAt < 1500L) {
                  if (this.noWarp()) {
                     this.dropInPlace(countAHM, timestampGC);
                  }

                  return;
               }

               this.hopperScanAt = timestampGC;
               this.hopperPos = this.findHopper(64.0);
               this.hopperStand = this.hopperPos == null ? null : this.hopperStandFor(this.hopperPos);
               this.hopperTicks = 0;
               if (this.hopperPos != null && this.hopperStand == null) {
                  this.hopperBad.add(this.hopperPos);
                  this.hopperPos = null;
                  return;
               }

               if (this.hopperPos == null && this.noWarp()) {
                  this.dropInPlace(countAHM, timestampGC);
                  return;
               }

               if (this.hopperPos == null) {
                  if (timestampGC - this.hopperNoneMsg > 20000L) {
                     this.hopperNoneMsg = timestampGC;
                     this.hopperBad.clear();
                     WardenMessages.updateStateForTextE("Не вижу воронок рядом с сундуком — они должны стоять там, куда ведёт /home home. Жду.");
                  }

                  return;
               }

               WardenMessages.updateStateForTextE("Сдаю лут на воронки " + this.hopperPos.toShortString() + ".");
            }

            Vec3d vec3dIT = Vec3d.ofCenter(this.hopperPos).add(0.0, 0.2, 0.0);
            int countAHN = this.atHome() || this.onMainAnarchy() || this.stayAtBase != null && this.stayAtBase.isChecked() ? 1 : 0;
            int countAHO = countAHN != 0
                  || (
                     this.hopperStand != null
                        ? mc.player.squaredDistanceTo(Vec3d.ofBottomCenter(this.hopperStand)) < 0.8
                        : mc.player.getEyePos().distanceTo(vec3dIT) < 3.0
                  )
               ? 1
               : 0;
            if (countAHN != 0) {
               this.updateStateF();
            } else if (countAHO == 0) {
               this.updateStateForBlockPosA(this.hopperStand != null ? this.hopperStand : this.hopperPos);
               if (++this.hopperTicks > 400) {
                  this.hopperBad.add(this.hopperPos);
                  this.hopperPos = null;
               }

               return;
            }

            this.updateStateF();
            this.hopperTicks = 0;
            WardenMovement.getInstance().pauseForTicks(2);
            LookAngle rotationS = WardenAngles.getRotationForVec3d(vec3dIT.subtract(mc.player.getEyePos()));
            WardenRotation.getInstance()
               .updateStateForRotation(rotationS, new TurnSpeed(40.0F, 40.0F, 30F, 30F), 300L);
            if (!(Math.abs(MathHelper.wrapDegrees(rotationS.getMagnitude() - mc.player.getYaw())) > 6.0F)
               && !(Math.abs(rotationS.getMagnitudeAA() - mc.player.getPitch()) > 6F)
               && timestampGC - this.lastHopperDrop >= this.hopperDelay) {
               this.lastHopperDrop = timestampGC;
               this.hopperDelay = (long)WardenRandom.randomFloat(60F, 130.0F);
               mc.interactionManager.clickSlot(0, countAHM, 1, SlotActionType.THROW, mc.player);
            }
         }
      }
   }

   private void ecOpenTick() {
      if (!(mc.currentScreen instanceof HandledScreen)) {
         if (!this.enabledA) {
            if (this.ecTries++ >= 3) {
               WardenMessages.updateStateForTextE("&cЭндер-сундук не открылся по /ec — иду дальше без морковок.");
               this.updateStateForValuesMode(AutoWarden.ValuesMode.BUFF);
               return;
            }

            this.updateStateF();
            this.sendCommand("ec");
            this.enabledA = true;
            this.startedAtMillisComponent.reset();
         } else if (this.startedAtMillisComponent.hasExceededMillis(3500L)) {
            this.enabledA = false;
         }
      }
   }

   private boolean separateMode() { return true; }

   private String myNick() {
      BotSession nickRealComponentCG = BotSessions.contextSession();
      return nickRealComponentCG != null && !nickRealComponentCG.isActive() ? nickRealComponentCG.getName() : mc.getSession().getUsername();
   }

   private int baseAnarchy() { return WardenProfiles.mainAnarchy(); }

   private int workAnarchy() { return WardenProfiles.farmAnarchy(); }

   private String huntCommandLine() { return "home"; }

   private double arenaDistance() {
      double magnitudeATZ = mc.player.getX();
      double magnitudeAUA = mc.player.getZ();
      double magnitudeAUB = Math.max(
         Math.max(-2051.0 - magnitudeATZ, 0.0), magnitudeATZ + 1937.0
      );
      double magnitudeAUC = Math.max(
         Math.max(-2060.0 - magnitudeAUA, 0.0),
         magnitudeAUA + 1945.0
      );
      return Math.hypot(magnitudeAUB, magnitudeAUC);
   }

   private boolean onArena() {
      return mc.player != null && mc.world != null && this.checkStateB()
            && WardenArea.contains(mc.player.getBlockX(), mc.player.getBlockZ());
   }

   private boolean arenaGuard() {
      if (this.valuesMode != AutoWarden.ValuesMode.HUNT && this.valuesMode != AutoWarden.ValuesMode.CHEST) {
         this.farSince = 0L;
         return false;
      } else if (getCountB() <= 0) {
         this.updateStateF();
         return true;
      } else if (getCountB() != workAnarchy()) {
         this.updateStateForText(huntCommandLine(), workAnarchy(), ValuesMode.HUNT);
         return true;
      } else if (this.arenaDistance() < 150.0) {
         this.farSince = 0L;
         return false;
      } else {
         this.farSince = 0L;
         this.hiding = false;
         this.updateStateF();
         WardenMessages.updateStateForTextE("Я не на арене, а на базе — возвращаюсь к сдаче лута.");
         this.updateStateForText("home", Math.max(0, this.baseAnarchy()), AutoWarden.ValuesMode.DEPOSIT);
         return true;
      }
   }

   private void idleLook() {
      long timestampGD = System.currentTimeMillis();
      if (timestampGD >= this.nextIdleLookAt && mc.currentScreen == null) {
         this.nextIdleLookAt = timestampGD + (long)WardenRandom.randomFloat(550F, 1700.0F);
         float magnitudeAUD = mc.player.getYaw() + WardenRandom.randomFloat(-14.0F, 14F);
         float magnitudeAUE = MathHelper.clamp(
            mc.player.getPitch() + WardenRandom.randomFloat(-6F, 6F),
            -25F,
            35F
         );
         WardenRotation.getInstance()
            .updateStateForRotation(new LookAngle(magnitudeAUD, magnitudeAUE), new TurnSpeed(7.0F, 5.0F, 30F, 30.0F), 500L);
         if (ThreadLocalRandom.current().nextFloat() < 0.3F) {
            mc.player.swingHand(Hand.MAIN_HAND);
         }
      }
   }

   private boolean ignoredChest(BlockPos blockPosFP) {
      return WardenProfiles.ignored(blockPosFP.getX(), blockPosFP.getZ());
   }

   private void pruneChestMemory() {
      long timestampGE = System.currentTimeMillis();
      this.lookup
         .entrySet()
         .removeIf(
            entryAK -> timestampGE - entryAK.getValue() > 1800000L || !this.checkStateForBlockPosE(entryAK.getKey()) || this.ignoredChest(entryAK.getKey())
         );
      this.inactiveMemory.removeIf(blockPosFQ -> !this.checkStateForBlockPosE(blockPosFQ) || this.ignoredChest(blockPosFQ));
   }

   private boolean walkToRemembered() {
      long timestampGF = System.currentTimeMillis();
      BlockPos blockPosFR = null;
      double magnitudeAUF = Double.MAX_VALUE;

      for (BlockPos blockPosFS : this.inactiveMemory) {
         if (!this.ignoredChest(blockPosFS) && !this.elements.contains(blockPosFS) && !this.tempSkip.containsKey(blockPosFS) && !this.isUnreachable(blockPosFS)
            )
          {
            double magnitudeAUG = mc.player.squaredDistanceTo(Vec3d.ofCenter(blockPosFS));
            if (magnitudeAUG < magnitudeAUF) {
               magnitudeAUF = magnitudeAUG;
               blockPosFR = blockPosFS;
            }
         }
      }

      for (Entry entryAL : this.lookup.entrySet()) {
         BlockPos blockPosFT = (BlockPos)entryAL.getKey();
         if (!this.ignoredChest(blockPosFT)
            && !this.elements.contains(blockPosFT)
            && !this.tempSkip.containsKey(blockPosFT)
            && !this.isUnreachable(blockPosFT)
            && (Long)entryAL.getValue() - timestampGF <= (this.sliderSettingA.intValue() + 40) * 1000L) {
            double magnitudeAUH = mc.player.squaredDistanceTo(Vec3d.ofCenter(blockPosFT));
            if (magnitudeAUH < magnitudeAUF) {
               magnitudeAUF = magnitudeAUH;
               blockPosFR = blockPosFT;
            }
         }
      }

      if (blockPosFR == null) {
         return false;
      }

      if (magnitudeAUF < 100.0
         && mc.world.isChunkLoaded(blockPosFR.getX() >> 4, blockPosFR.getZ() >> 4)
         && !(mc.world.getBlockEntity(blockPosFR) instanceof ChestBlockEntity)) {
         this.inactiveMemory.remove(blockPosFR);
         this.lookup.remove(blockPosFR);
         return false;
      }

      if (timestampGF - this.rememberedGoAt >= 3000L) {
         this.rememberedGoAt = timestampGF;
         this.updateStateForBlockPosA(blockPosFR);
      }

      return true;
   }

   private void hideAtEdgeTick() {
      this.hiding = true;
      long timestampGG = System.currentTimeMillis();
      double magnitudeAUI = this.getMagnitudeForBlockPosA(mc.player.getBlockPos());
      int countAHR = this.hideSpot != null && mc.player.getBlockPos().isWithinDistance(this.hideSpot, 3.0) ? 1 : 0;
      if (this.hideSpot == null
         || magnitudeAUI < 22.0 && timestampGG > this.hideRecalcAt
         || countAHR != 0 && timestampGG - this.hideRecalcAt > 25000L) {
         BlockPos blockPosFU = this.pickHideSpot();
         if (blockPosFU != null) {
            this.hideSpot = blockPosFU;
            this.hideRecalcAt = timestampGG + 4000L;
            this.hideGoAt = 0L;
            WardenMessages.updateStateForTextE("Ухожу на край арены подальше от Вардена и игроков.");
         }
      }

      if (this.hideSpot == null) {
         this.updateStateD();
      } else if (countAHR == 0) {
         if (timestampGG - this.hideGoAt >= 3000L) {
            this.hideGoAt = timestampGG;
            this.updateStateForBlockPosA(this.hideSpot);
         }
      } else {
         this.updateStateF();
         this.idleLook();
      }
   }

   private BlockPos pickHideSpot() {
      BlockPos blockPosFV = null;
      double magnitudeAUJ = -1000000000.0;
      int countAHS = mc.player.getBlockX();
      int countAHT = mc.player.getBlockZ();

      for (int countAHU = 0; countAHU < 16; countAHU++) {
         double magnitudeAUK = countAHU * 3.141592653589793 / 8.0;

         for (double magnitudeAUL : new double[]{18.0, 30.0, 44.0}) {
            int countAHV = MathHelper.clamp(MathHelper.floor(countAHS + Math.cos(magnitudeAUK) * magnitudeAUL), -2051, -1937);
            int countAHW = MathHelper.clamp(MathHelper.floor(countAHT + Math.sin(magnitudeAUK) * magnitudeAUL), -2060, -1945);
            if (mc.world.getChunkManager().isChunkLoaded(countAHV >> 4, countAHW >> 4)) {
               int countAHX = Math.min(Math.min(countAHV + 2051, -1937 - countAHV), Math.min(countAHW + 2060, -1945 - countAHW));
               BlockPos blockPosFW = this.arenaFloor(countAHV, countAHW);
               if (blockPosFW == null) continue;
               double magnitudeAUM = Math.min(this.getMagnitudeForBlockPosA(blockPosFW), 70.0)
                  - countAHX * 0.7;
               if (magnitudeAUM > magnitudeAUJ) {
                  magnitudeAUJ = magnitudeAUM;
                  blockPosFV = blockPosFW;
               }
            }
         }
      }

      return blockPosFV;
   }

   private boolean checkStateForItemStackA(ItemStack itemStackEZ) {
      return this.useInvisibility.isChecked() && this.checkStateForItemStack(itemStackEZ, StatusEffects.INVISIBILITY);
   }

   private int lobbyBase() {
      int countAHY = this.baseAnarchy();
      return countAHY > 0 ? countAHY : WardenProfiles.mainAnarchy();
   }

   private boolean lobbyTick() {
      if (this.valuesMode != AutoWarden.ValuesMode.WARP && this.getCountB() <= 0) {
         long timestampGH = System.currentTimeMillis();
         if (this.noAnarchySince == 0L) {
            this.noAnarchySince = timestampGH;
         }

         if (timestampGH - this.noAnarchySince < 5000L) {
            return false;
         }

         this.updateStateF();
         int countAHZ = this.lobbyBase();
         if (this.valuesMode != AutoWarden.ValuesMode.DEPOSIT && countAHZ > 0) {
            WardenMessages.updateStateForTextE("Я в лобби — захожу на основную анархию &7" + countAHZ + "&r, сдаю ресы (если есть), потом на работу.");
            this.noAnarchySince = 0L;
            this.updateStateForText("home", countAHZ, AutoWarden.ValuesMode.DEPOSIT);
            return true;
         }

         int countAIA = this.valuesMode == AutoWarden.ValuesMode.DEPOSIT && countAHZ > 0 ? countAHZ : this.workAnarchy();
         if (timestampGH - this.lobbyCommandAt > 12000L) {
            this.lobbyCommandAt = timestampGH;
            if (countAIA > 0) {
               WardenMessages.updateStateForTextE("Я не на анархии (лобби или проверка) — захожу на &7" + countAIA + "&r.");
               this.sendCommand("an" + countAIA);
            } else {
               WardenMessages.updateStateForTextE("Я не на анархии (лобби или проверка) и не знаю, на какую идти — жду.");
            }
         }

         return true;
      } else {
         this.noAnarchySince = 0L;
         return false;
      }
   }

   private boolean onWorkAnarchy() {
      int countAIB = this.workAnarchy();
      int countAIC = this.getCountB();
      return countAIB <= 0 || countAIC <= 0 || countAIC == countAIB;
   }

   private boolean isUnreachable(BlockPos blockPosFX) {
      Long longStateF = this.unreachableUntil.get(blockPosFX);
      if (longStateF == null) {
         return false;
      }

      if (longStateF > System.currentTimeMillis()) {
         return true;
      }

      this.unreachableUntil.remove(blockPosFX);
      return false;
   }

   private void markUnreachable(BlockPos blockPosFY, String textXV) {
      int countAID = this.unreachableFails.merge(blockPosFY, 1, Integer::sum);
      long timestampGI = countAID <= 1 ? 30L : (countAID == 2 ? 120L : (countAID == 3 ? 360L : 900L));
      this.unreachableUntil.put(blockPosFY, System.currentTimeMillis() + timestampGI * 1000L);
      this.tempSkip.remove(blockPosFY);
      this.progressChest = null;
      WardenMessages.updateStateForTextE(
         "Сундук "
            + blockPosFY.toShortString()
            + ": "
            + textXV
            + " — пропускаю на "
            + (timestampGI < 60L ? timestampGI + " с" : timestampGI / 60L + " мин")
            + "."
      );
   }

   private boolean noProgressTo(BlockPos blockPosFZ) {
      return false;
   }

   private boolean checkStateForBlockPosB(BlockPos blockPosGA, BlockPos blockPosGB) {
      boolean enabledFM = this.seesChest(mc.player.getEyePos(), blockPosGA);
      int countAIE = this.valuesMode == AutoWarden.ValuesMode.CHEST && this.enabledD && this.getCountForBlockPos(blockPosGA) < 0 ? 1 : 0;
      if (!this.checkStateForBlockPosG(blockPosGA) || !enabledFM || countAIE == 0 && this.countA <= 40) {
         if ((blockPosGB == null || !(mc.player.squaredDistanceTo(Vec3d.ofBottomCenter(blockPosGB)) < 0.6))
            && (!enabledFM || !(mc.player.getEyePos().distanceTo(Vec3d.ofCenter(blockPosGA)) <= 2.5))) {
            this.countA++;
            if (this.countA % 20 == 0) {
               this.updateStateForBlockPosA(blockPosGB != null ? blockPosGB : blockPosGA);
            }

            if (this.countA > 300 || this.countA > 12 && this.countC > 20) {
               if (blockPosGB != null) {
                  this.badStands.computeIfAbsent(blockPosGA, blockPosGC -> new HashSet<>()).add(blockPosGB);
                  BlockPos blockPosGD = this.getBlockPosForBlockPosA(blockPosGA);
                  if (blockPosGD != null && !blockPosGD.equals(blockPosGB)) {
                     this.blockPosA = blockPosGD;
                     this.countA = 0;
                     this.countC = 0;
                     this.enabledC = false;
                     this.updateStateForBlockPosA(blockPosGD);
                     return false;
                  }
               }

               this.updateStateF();
               this.standsGaveUp = true;
               return true;
            } else {
               return false;
            }
         } else {
            this.countA = 0;
            return true;
         }
      } else {
         this.countA = 0;
         return true;
      }
   }

   private void lootSnapshot() {
      if (this.lootBefore == null) {
         this.lootBefore = this.inventoryCounts();
         this.lootBeforeItems = this.itemCounts();
      }
   }

   private Map<Item, Integer> itemCounts() {
      HashMap<Item, Integer> lookupAB = new HashMap<>();
      if (mc.player != null) {
         for (int countAIF = 0; countAIF < 36; countAIF++) {
            ItemStack itemStackFA = mc.player.getInventory().getStack(countAIF);
            if (!itemStackFA.isEmpty()) {
               lookupAB.merge(itemStackFA.getItem(), itemStackFA.getCount(), Integer::sum);
            }
         }
      }

      return lookupAB;
   }

   private Map<Item, Integer> junkHeld() {
      return JUNK_HELD.computeIfAbsent(this.myNick(), textXW -> new ConcurrentHashMap<>());
   }

   private void noteLootedJunk() {
      Map<Item, Integer> lookupAC = this.lootBeforeItems;
      this.lootBeforeItems = null;
      if (lookupAC != null && mc.player != null) {
         Map<Item, Integer> lookupAD = this.itemCounts();

         for (Entry entryAM : lookupAD.entrySet()) {
            int countAIG = (Integer)entryAM.getValue() - lookupAC.getOrDefault(entryAM.getKey(), 0);
            if (countAIG > 0) {
               for (int countAIH = 0; countAIH < 36; countAIH++) {
                  ItemStack itemStackFB = mc.player.getInventory().getStack(countAIH);
                  if (itemStackFB.getItem() == entryAM.getKey()) {
                     if (this.isJunk(itemStackFB)) {
                        this.junkHeld().merge((Item)entryAM.getKey(), countAIG, Integer::sum);
                     }
                     break;
                  }
               }
            }
         }
      }
   }

   private void lootReport() {
      this.lastLootGained = false;
      this.noteLootedJunk();
      Map<String, Integer> lookupAE = this.lootBefore;
      this.lootBefore = null;
      if (lookupAE != null && mc.player != null) {
         Map<String, Integer> lookupAF = this.inventoryCounts();
         StringBuilder stringBuilderAD = new StringBuilder();

         for (Entry entryAN : lookupAF.entrySet()) {
            int countAII = (Integer)entryAN.getValue() - lookupAE.getOrDefault(entryAN.getKey(), 0);
            if (countAII > 0) {
               if (stringBuilderAD.length() > 0) {
                  stringBuilderAD.append(", ");
               }

               stringBuilderAD.append((String)entryAN.getKey()).append(" x").append(countAII);
               this.sessionLoot.merge((String)entryAN.getKey(), countAII, Integer::sum);
               ru.recoin.common.util.warden.FarmStats.loot((String) entryAN.getKey(), countAII);
               this.lootSinceDeposit = true;
            }
         }

         if (stringBuilderAD.length() > 0) {
            this.lastLootGained = true;
            this.countLootedChest();
         }

         String textXX = "";
         if (stringBuilderAD.length() == 0 && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler genericContainerScreenHandlerK) {
            int countAIJ = genericContainerScreenHandlerK.getRows() * 9;
            int countAIK = 0;
            StringBuilder stringBuilderAE = new StringBuilder();

            for (int countAIL = 0; countAIL < countAIJ && countAIL < genericContainerScreenHandlerK.slots.size(); countAIL++) {
               ItemStack itemStackFC = ((Slot)genericContainerScreenHandlerK.slots.get(countAIL)).getStack();
               if (!itemStackFC.isEmpty()) {
                  countAIK++;
                  if (stringBuilderAE.length() < 60) {
                     stringBuilderAE.append(stringBuilderAE.length() > 0 ? ", " : "").append(itemStackFC.getName().getString());
                  }
               }
            }

            textXX = countAIK == 0 ? " &8(в окне ничего не лежало)" : " &8(в окне было " + countAIK + ", не из списка лута: " + stringBuilderAE + ")";
         }

         WardenMessages.updateStateForTextE("Из сундука: " + (stringBuilderAD.length() > 0 ? "&7" + stringBuilderAD : "&7пусто") + textXX);
      }
   }

   private static String totals(Map<String, Integer> lookupAG) {
      StringBuilder stringBuilderAF = new StringBuilder();

      for (Entry entryAO : lookupAG.entrySet()) {
         if (stringBuilderAF.length() > 0) {
            stringBuilderAF.append(", ");
         }

         stringBuilderAF.append((String)entryAO.getKey()).append(" x").append(entryAO.getValue());
      }

      return stringBuilderAF.length() > 0 ? stringBuilderAF.toString() : "ничего";
   }

   private Map<String, Integer> inventoryCounts() {
      LinkedHashMap<String, Integer> lookupAH = new LinkedHashMap<>();

      for (int countAIM = 0; countAIM < 36; countAIM++) {
         ItemStack itemStackFD = mc.player.getInventory().getStack(countAIM);
         if (!itemStackFD.isEmpty()) {
            lookupAH.merge(itemStackFD.getName().getString(), itemStackFD.getCount(), Integer::sum);
         }
      }

      return lookupAH;
   }

   private void notifyDeposit() {
      this.depositAfterCombat = false;
      Map<String, Integer> lookupAI = this.depositBefore;
      this.depositBefore = null;
      this.lootSinceDeposit = false;
      if (lookupAI != null && mc.player != null) {
         Map<String, Integer> lookupAJ = this.inventoryCounts();
         StringBuilder stringBuilderAG = new StringBuilder();

         for (Entry entryAP : lookupAI.entrySet()) {
            int countAIN = (Integer)entryAP.getValue() - lookupAJ.getOrDefault(entryAP.getKey(), 0);
            if (countAIN > 0) {
               if (stringBuilderAG.length() > 0) {
                  stringBuilderAG.append(", ");
               }

               stringBuilderAG.append((String)entryAP.getKey()).append(" x").append(countAIN);
            }
         }

         for (Entry entryAQ : lookupAI.entrySet()) {
            int countAIO = (Integer)entryAQ.getValue() - lookupAJ.getOrDefault(entryAQ.getKey(), 0);
            if (countAIO > 0) {
               this.sessionDeposited.merge((String)entryAQ.getKey(), countAIO, Integer::sum);
               ru.recoin.common.util.warden.FarmStats.deposit(countAIO);
            }
         }

         WardenMessages.updateStateForTextE(
            "Сдал: &7"
               + (stringBuilderAG.length() > 0 ? stringBuilderAG : "ничего")
               + "&r. Всего за сессию: залутано &7"
               + totals(this.sessionLoot)
               + "&r, сдано &7"
               + totals(this.sessionDeposited)
         );
      }
   }

   private void updateStateForValuesMode(AutoWarden.ValuesMode valuesModeD) {
      if (this.diagOn()) {
         this.diag("STATE " + this.valuesMode + " -> " + valuesModeD + " " + (this.blockPos == null ? "" : "chest=" + this.blockPos.toShortString()));
      }

      this.valuesMode = valuesModeD;
      this.standsGaveUp = false;
      this.startedAtMillisComponent.reset();
      this.chestWaitSince = 0L;
      this.countA = 0;
      this.countB = 0;
      this.countD = 0;
      this.countE = 0;
      this.countG = -1;
      if (valuesModeD != AutoWarden.ValuesMode.HUNT && valuesModeD != AutoWarden.ValuesMode.CHEST) {
         this.enabledG = false;
      }

      this.enabledA = false;
      this.enabledB = false;
      this.updateStateE();
      if (valuesModeD != AutoWarden.ValuesMode.CHEST) {
         this.blockPos = null;
         this.blockPosA = null;
      }

      if (valuesModeD == AutoWarden.ValuesMode.BUFF) {
         this.elementsA.clear();
      }

      if (valuesModeD == AutoWarden.ValuesMode.SUPPLY) {
         this.ecTries = 0;
      }

      if (valuesModeD != AutoWarden.ValuesMode.CHEST) {
         this.waitGonePos = null;
         this.waitGoneTries = 0;
      }

      this.hopperPos = null;
      this.hopperStand = null;
      this.hopperEmptySince = 0L;
      this.hopperTicks = 0;
      this.dropWanderUntil = 0L;
      this.cornerPos = null;
   }

   private boolean checkStateA() {
      if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler genericContainerScreenHandlerL) {
         WardenMovement.getInstance().pauseForTicks(1);
         if (!this.uiReady()) {
            return false;
         }

         if (!genericContainerScreenHandlerL.getCursorStack().isEmpty()) {
            ItemStack cursor = genericContainerScreenHandlerL.getCursorStack();
            if (this.checkStateForItemStackC(cursor)) {
               for (Slot slot : genericContainerScreenHandlerL.slots) {
                  if (slot.inventory == mc.player.getInventory() && slot.getIndex() >= 0 && slot.getIndex() < 36
                        && slot.canInsert(cursor) && (slot.getStack().isEmpty()
                        || ItemStack.areItemsAndComponentsEqual(slot.getStack(), cursor)
                        && slot.getStack().getCount() < slot.getMaxItemCount(cursor))) {
                     WardenInventory.updateStateForSlot(slot, 1, SlotActionType.PICKUP, false);
                     return false;
                  }
               }
            }
            int destination = this.countG;
            if (destination != -1) {
               ItemStack origin = ((Slot)genericContainerScreenHandlerL.slots.get(destination)).getStack();
               if (!origin.isEmpty() && !ItemStack.areItemsAndComponentsEqual(origin, cursor)) {
                  destination = -1;
               }
            }
            if (destination == -1) {
               destination = this.getCountForGenericContainerScreenHandler(genericContainerScreenHandlerL);
            }
            WardenInventory.updateStateForCountF(destination, 0, SlotActionType.PICKUP, false);
            this.countG = -1;
            return false;
         } else {
            this.countG = -1;
            this.countE = 0;
            for (Slot slotAD : genericContainerScreenHandlerL.slots) {
               if (slotAD.id < genericContainerScreenHandlerL.getRows() * 9 && slotAD.hasStack() && this.checkStateForItemStackC(slotAD.getStack())) {
                  this.countD = 0;
                  this.countG = slotAD.id;
                  WardenInventory.updateStateForSlot(slotAD, 0, SlotActionType.PICKUP, false);
                  return false;
               }
            }

            return ++this.countD >= 3;
         }
      } else {
         return true;
      }
   }

   private BlockPos getBlockPos() {
      BlockPos blockPosGE = null;
      double magnitudeAUN = Double.MAX_VALUE;
      BlockPos blockPosGF = null;
      double magnitudeAUO = Double.MAX_VALUE;
      long timestampGJ = System.currentTimeMillis();
      double magnitudeAUP = this.inactiveRange.getValue() * this.inactiveRange.getValue();
      int countAIP = (WardenArea.MIN_X >> 4);
      int countAIQ = (WardenArea.MAX_X >> 4);
      int countAIR = (WardenArea.MIN_Z >> 4);
      int countAIS = (WardenArea.MAX_Z >> 4);

      for (int countAIT = countAIP; countAIT <= countAIQ; countAIT++) {
         for (int countAIU = countAIR; countAIU <= countAIS; countAIU++) {
            if (mc.world.isChunkLoaded(countAIT, countAIU)) {
               for (BlockEntity blockEntityF : this.chestsIn(countAIT, countAIU)) {
                  if (blockEntityF instanceof ChestBlockEntity && !(blockEntityF instanceof TrappedChestBlockEntity)) {
                     BlockPos blockPosGG = blockEntityF.getPos().toImmutable();
                     if (this.checkStateForBlockPosE(blockPosGG) && this.checkStateForBlockPosA(blockPosGG, ChestType.SINGLE)) {
                        int countAIV = this.getCountForBlockPos(blockPosGG);
                        if (countAIV >= 0) {
                           this.lookup.put(blockPosGG, timestampGJ + countAIV * 1000L);
                        } else {
                           this.lookup.remove(blockPosGG);
                        }

                        if (!this.isUnreachable(blockPosGG)) {
                           Long longStateG = this.tempSkip.get(blockPosGG);
                           if (longStateG != null) {
                              if (longStateG > timestampGJ) {
                                 continue;
                              }

                              this.tempSkip.remove(blockPosGG);
                           }

                           if (countAIV < 0 && !this.elements.contains(blockPosGG)) {
                              this.inactiveMemory.add(blockPosGG);
                           } else if (countAIV >= 0) {
                              this.inactiveMemory.remove(blockPosGG);
                           }

                           if (!this.elements.contains(blockPosGG) && countAIV <= this.openWindow(blockPosGG)) {
                              double magnitudeAUQ = mc.player.squaredDistanceTo(Vec3d.ofCenter(blockPosGG));
                              if (countAIV >= 0) {
                                 double magnitudeAUR = Math.max(this.chestEta(blockPosGG), countAIV);
                                 if (magnitudeAUR < magnitudeAUN && !this.checkStateForBlockPosD(blockPosGG) && !this.chestCutOff(blockPosGG)) {
                                    magnitudeAUN = magnitudeAUR;
                                    blockPosGE = blockPosGG;
                                 }
                              } else if (blockPosGE == null
                                 && magnitudeAUQ <= magnitudeAUP
                                 && magnitudeAUQ < magnitudeAUO
                                 && !this.checkStateForBlockPosD(blockPosGG)
                                 && !this.chestCutOff(blockPosGG)) {
                                 magnitudeAUO = magnitudeAUQ;
                                 blockPosGF = blockPosGG;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return blockPosGE != null ? blockPosGE : blockPosGF;
   }

   private boolean checkStateForItemStackB(ItemStack itemStackFE) {
      return itemStackFE.isOf(Items.GOLDEN_CARROT);
   }

   private List<BlockEntity> chestsIn(int countAIW, int countAIX) {
      if (this.chunkChestWorld != mc.world) {
         this.chunkChests.clear();
         this.chunkChestWorld = mc.world;
      }

      long timestampGK = (long)countAIW << 32 ^ countAIX & 4294967295L;
      long timestampGL = System.currentTimeMillis();
      Object[] contextArrayE = this.chunkChests.get(timestampGK);
      if (contextArrayE != null && timestampGL - (Long)contextArrayE[0] < 1000L + (countAIW * 31 + countAIX & 7) * 60L) {
         List<BlockEntity> elementsDN = (List<BlockEntity>)contextArrayE[1];
         byte countAIY = 1;

         for (BlockEntity blockEntityG : elementsDN) {
            if (blockEntityG.isRemoved()) {
               countAIY = 0;
               break;
            }
         }

         if (countAIY != 0) {
            return elementsDN;
         }
      }

      ArrayList elementsDO = new ArrayList();

      for (BlockEntity blockEntityH : mc.world.getChunk(countAIW, countAIX).getBlockEntities().values()) {
         if (blockEntityH instanceof ChestBlockEntity) {
            BlockPos blockPosGH = blockEntityH.getPos();
            if (!this.checkStateForBlockPosE(blockPosGH) || !this.ignoredChest(blockPosGH)) {
               elementsDO.add(blockEntityH);
            }
         }
      }

      if (this.chunkChests.size() > 1500) {
         this.chunkChests.clear();
      }

      this.chunkChests.put(timestampGK, new Object[]{timestampGL, elementsDO});
      return elementsDO;
   }

   private int getCountForBlockPos(BlockPos blockPosGI) {
      if (blockPosGI != null && mc.world != null) {
         if (this.timerCacheWorld != mc.world) {
            this.timerCache.clear();
            this.timerCacheWorld = mc.world;
         }

         long timestampGM = System.currentTimeMillis();
         double magnitudeAUS = mc.player == null ? 0.0 : mc.player.squaredDistanceTo(Vec3d.ofCenter(blockPosGI));
         long timestampGN = magnitudeAUS < 144.0
            ? 300L
            : (magnitudeAUS < 1600.0 ? 600L : 1000L);
         long[] timestampArrayA = this.timerCache.get(blockPosGI);
         if (timestampArrayA != null && timestampGM - timestampArrayA[0] < timestampGN) {
            return (int)timestampArrayA[1];
         }

         int countAIZ = this.readTimer(blockPosGI);
         if (countAIZ > 0) {
            WardenTimerCache.update(this.getCountB(), blockPosGI, timestampGM + countAIZ * 1000L);
         } else if (countAIZ == 0) {
            WardenTimerCache.remove(this.getCountB(), blockPosGI);
         } else if (countAIZ < 0) {
            long remaining = WardenTimerCache.remaining(this.getCountB(), blockPosGI, timestampGM);
            if (remaining > 0L) countAIZ = (int) ((remaining + 999L) / 1000L);
         }
         if (timestampArrayA != null) {
            timestampArrayA[0] = timestampGM;
            timestampArrayA[1] = countAIZ;
            return countAIZ;
         }

         if (this.timerCache.size() > 4000) {
            this.timerCache.clear();
         }

         this.timerCache.put(blockPosGI.toImmutable(), new long[]{timestampGM, countAIZ});
         return countAIZ;
      } else {
         return -1;
      }
   }

   private boolean diagOn() {
      return this.diagnostics != null && this.diagnostics.isChecked() && mc.runDirectory != null;
   }

   private void diag(String textXY) {
      if (this.diagOn()) {
         Date date = new Date();
         String textXZ = mc.player != null ? mc.player.getName().getString() : "?";
         File fileG = new File(mc.runDirectory, "recoin/awlogs");

         try {
            DIAG_WRITER.execute(
               () -> {
                  try {
                     fileG.mkdirs();
                     File fileH = new File(fileG, "aw-" + new SimpleDateFormat("yyyyMMdd").format(date) + ".txt");
                     Files.writeString(
                        fileH.toPath(),
                        new SimpleDateFormat("HH:mm:ss.SSS").format(date) + " [" + textXZ + "] " + textXY + System.lineSeparator(),
                        StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND
                     );
                  } catch (RuntimeException | IOException var5) {
                  }
               }
            );
         } catch (RuntimeException var6) {
         }
      }
   }

   private String chestInfo(BlockPos blockPosGJ) {
      if (blockPosGJ != null && mc.player != null) {
         String textYA;
         if (mc.crosshairTarget instanceof BlockHitResult blockHitResultR && blockHitResultR.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
            textYA = "crosshair=" + blockHitResultR.getBlockPos().toShortString();
         } else {
            textYA = "crosshair=" + (mc.crosshairTarget == null ? "none" : mc.crosshairTarget.getType());
         }

         String textYB = textYA;
         return String.format(
            Locale.ROOT,
            "chest=%s dist=%.2f reach=%.2f timer=%d window=%d clicks=%d t=%d noTimerMode=%b packetOpen=%b %s screen=%s texts=[%s]",
            blockPosGJ.toShortString(),
            mc.player.getEyePos().distanceTo(Vec3d.ofCenter(blockPosGJ)),
            this.packetOpen.isChecked() ? this.openDistance.getValue() : mc.player.getBlockInteractionRange() - 1.0,
            this.getCountForBlockPos(blockPosGJ),
            this.openWindow(blockPosGJ),
            this.chestClicks,
            this.countB,
            this.enabledD,
            this.packetOpen.isChecked(),
            textYB,
            mc.player.currentScreenHandler == null ? "null" : mc.player.currentScreenHandler.getClass().getSimpleName(),
            this.nearbyTexts(blockPosGJ)
         );
      } else {
         return "chest=null";
      }
   }

   private String nearbyTexts(BlockPos blockPosGK) {
      if (blockPosGK != null && mc.world != null) {
         StringBuilder stringBuilderAH = new StringBuilder();
         int countAJA = 0;

         for (Entity entityW : mc.world
            .getOtherEntities(
               mc.player,
               new Box(blockPosGK)
                  .expand(
                     2.5,
                     3.5,
                     2.5
                  ),
               entityX -> entityX instanceof ArmorStandEntity armorStandEntityG && armorStandEntityG.hasCustomName() || entityX instanceof TextDisplayEntity
            )) {
            String textYC = (entityW instanceof TextDisplayEntity textDisplayEntityA ? textDisplayEntityA.getText() : entityW.getName())
               .getString()
               .replaceAll("(?i)§[0-9a-fk-or]", "")
               .replaceAll("\\s+", " ")
               .trim();
            if (!textYC.isEmpty() && countAJA++ < 4) {
               stringBuilderAH.append(countAJA > 1 ? " | " : "").append(textYC.length() > 40 ? textYC.substring(0, 40) : textYC);
            }
         }

         return stringBuilderAH.toString();
      } else {
         return "";
      }
   }

   private int readTimer(BlockPos blockPosGL) {
      if (blockPosGL != null && mc.world != null) {
         Vec3d vec3dIU = Vec3d.ofCenter(blockPosGL);
         int countAJB = -1;
         double magnitudeAUT = Double.MAX_VALUE;

         for (Entity entityY : mc.world
            .getOtherEntities(
               mc.player,
               new Box(blockPosGL).expand(2.5, 3.5, 2.5),
               entityZ -> entityZ instanceof ArmorStandEntity armorStandEntityH && armorStandEntityH.hasCustomName() || entityZ instanceof TextDisplayEntity
            )) {
            String textYD = (entityY instanceof TextDisplayEntity textDisplayEntityB ? textDisplayEntityB.getText() : entityY.getName())
               .getString()
               .replaceAll("(?i)§[0-9a-fk-or]", "")
               .trim();
            long duration = WardenText.duration(textYD);
            int countAJC = duration < 0L ? -1 : (int) Math.min(Integer.MAX_VALUE, duration / 1000L);

            if (countAJC >= 0) {
               double magnitudeAUU = entityY.getX() - vec3dIU.x;
               double magnitudeAUV = entityY.getZ() - vec3dIU.z;
               double magnitudeAUW = magnitudeAUU * magnitudeAUU + magnitudeAUV * magnitudeAUV + Math.abs(entityY.getY() - vec3dIU.y) * 0.25;
               if (magnitudeAUW < magnitudeAUT) {
                  magnitudeAUT = magnitudeAUW;
                  countAJB = countAJC;
               }
            }
         }

         return countAJB;
      } else {
         return -1;
      }
   }

   private boolean checkStateB() {
      return mc.world != null && mc.world.getRegistryKey().getValue().getPath().equals("overworld");
   }

   private boolean checkStateC() {
      return mc.currentScreen instanceof HandledScreen && mc.player.currentScreenHandler instanceof GenericContainerScreenHandler;
   }

   @Override
   public void deactivate() {
      this.releaseSilentLook();
      WardenReconnect.cancel(this);
      releaseBackgroundRun();
      this.updateStateE();
      WardenMovement.getInstance().pauseForTicks(-1);
      this.timestampB = 0L;

      if (mc.player != null) {
         this.updateStateF();
         WardenNavigation.wardenProfile(false, textArrayA);
         WardenRotation.getInstance().updateStateA();
         mc.player.setSneaking(false);
      }

      this.espChests = Collections.emptyList();
      this.trialChecked.clear();
      this.trialResult.clear();
      this.trialBlocked.clear();
      this.badStands.clear();
      this.tempSkip.clear();
      this.lookup.clear();
      this.inactiveMemory.clear();
      this.hiding = false;
      this.hideSpot = null;
      this.reach = null;
      this.reachWorld = null;
      this.timerCacheWorld = null;
      this.chunkChestWorld = null;
      this.chunkChests.clear();
      this.timerCache.clear();
      this.playerTrack.clear();
      this.armedThreat = null;
      this.playerFleeing = false;
      this.statTickAt = 0L;
      ru.recoin.common.util.warden.FarmStats.idle();
   }

   private boolean checkStateD() {
      if (mc.player.currentScreenHandler != mc.player.playerScreenHandler || WardenInventory.getCountForItemC(Items.GLASS_BOTTLE) == -1) {
         this.countF = 0;
         return false;
      }

      if (this.countF >= 5) {
         return false;
      }

      if (mc.player.age % 5 != 0) {
         return true;
      }

      this.countF++;
      WardenInventory.updateStateForCountF(WardenInventory.getCountForCount(WardenInventory.getCountForItemC(Items.GLASS_BOTTLE)), 1, SlotActionType.THROW, false);
      return true;
   }

   private int getCount() {
      for (int countAJF = 8; countAJF >= 0; countAJF--) {
         if (!mc.player.getInventory().getStack(countAJF).isEmpty() && !this.checkStateForItemStackE(mc.player.getInventory().getStack(countAJF))) {
            return countAJF;
         }
      }

      return -1;
   }

   private int getCountA() {
      if (mc.currentScreen instanceof HandledScreen handledScreenB) {
         if (handledScreenB.getScreenHandler().slots.size() > 24
            && handledScreenB.getScreenHandler().getSlot(24).hasStack()
            && handledScreenB.getScreenHandler().getSlot(24).getStack().isOf(Items.PUFFERFISH)) {
            return 24;
         }

         for (Slot slotAE : handledScreenB.getScreenHandler().slots) {
            if (slotAE.hasStack() && slotAE.getStack().getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").contains("На Смотровую")) {
               return slotAE.id;
            }
         }

         return -1;
      } else {
         return -1;
      }
   }

   private long getTimestamp() {
      return mc.player.getStatusEffect(StatusEffects.INVISIBILITY) == null ? 0L : mc.player.getStatusEffect(StatusEffects.INVISIBILITY).getDuration() * 50L;
   }

   private int getCountForGenericContainerScreenHandler(GenericContainerScreenHandler genericContainerScreenHandlerM) {
      return this.getCountForGenericContainerScreenHandlerA(genericContainerScreenHandlerM) != -1
         ? this.getCountForGenericContainerScreenHandlerA(genericContainerScreenHandlerM)
         : WardenInventory.getCountForCount(WardenInventory.getCountForCountA(0, 35));
   }

   private boolean checkStateForMagnitude(double magnitudeAUX) {
      for (PlayerEntity playerEntityP : mc.world.getPlayers()) {
         if (playerEntityP != mc.player && mc.player.squaredDistanceTo(playerEntityP) <= magnitudeAUX * magnitudeAUX) {
            return true;
         }
      }

      return false;
   }

   private void updateStateA() {
      if (mc.currentScreen != null) {
         mc.player.closeHandledScreen();
      }

      WardenInventory.updateState();
      WardenMovement.getInstance().pauseForTicks(-1);
   }

   private boolean checkStateForBlockPosC(BlockPos blockPosGM) {
      return mc.world.getBlockState(blockPosGM).isOf(Blocks.TWISTING_VINES)
         || mc.world.getBlockState(blockPosGM).isOf(Blocks.TWISTING_VINES_PLANT)
         || mc.world.getBlockState(blockPosGM).isOf(Blocks.WEEPING_VINES)
         || mc.world.getBlockState(blockPosGM).isOf(Blocks.WEEPING_VINES_PLANT)
         || mc.world.getBlockState(blockPosGM).isOf(Blocks.SCULK_SENSOR)
         || mc.world.getBlockState(blockPosGM).isOf(Blocks.SCULK_SHRIEKER);
   }

   private boolean checkStateForBlockPosD(BlockPos blockPosGN) {
      if (!mc.world
         .getEntitiesByClass(
            WardenEntity.class, new Box(blockPosGN).expand(6.0), wardenEntity -> wardenEntity.isAlive()
         )
         .isEmpty()) {
         return true;
      }

      for (PlayerEntity playerEntityQ : mc.world.getPlayers()) {
         if (playerEntityQ != mc.player
            && playerEntityQ.getEntityPos().squaredDistanceTo(Vec3d.ofCenter(blockPosGN)) <= 25.0
            && this.checkStateForPlayerEntity(playerEntityQ)) {
            return true;
         }
      }

      return false;
   }

   private void updateStateForBlockPos(BlockPos blockPosGO) {
      if (mc.player.isSneaking()) {
         mc.player.setSneaking(false);
      }

      Vec3d visiblePoint = this.getVec3dForBlockPos(blockPosGO);
      Vec3d vec3dIV = visiblePoint == null ? Vec3d.ofCenter(blockPosGO) : visiblePoint;
      LookAngle rotationT = WardenAngles.getRotationForVec3d(vec3dIV.subtract(mc.player.getEyePos()));
      float magnitudeAUY = (float)(
         (
               Math.sin(mc.player.age * 0.31F) * 0.5
                  + Math.sin(mc.player.age * 0.73F + 1.1F) * 0.3
                  + Math.sin(mc.player.age * 1.7F + 2.6F) * 0.2
            )
            * 1.5
      );
      WardenRotation.getInstance()
         .updateStateForRotation(
            new LookAngle(
               rotationT.getMagnitude() + magnitudeAUY,
               MathHelper.clamp(rotationT.getMagnitudeAA() + magnitudeAUY / 4F, -90.0F, 90F)
            ),
            new TurnSpeed(
               40F, 40F, 30F, 30F
            ),
            300L
         );
      int countAJG = Math.abs(MathHelper.wrapDegrees(rotationT.getMagnitude() + magnitudeAUY - mc.player.getYaw())) <= 5.0F
            && Math.abs(rotationT.getMagnitudeAA() + magnitudeAUY / 4F - mc.player.getPitch())
               <= 5F
         ? 1
         : 0;
      if (this.packetOpen.isChecked()) {
         if ((countAJG != 0 || this.countB > 60) && this.openReady()) {
            Vec3d vec3dIW = mc.player.getEyePos();
            Direction directionQ = Direction.getFacing(vec3dIW.x - vec3dIV.x, vec3dIW.y - vec3dIV.y, vec3dIW.z - vec3dIV.z);
            Vec3d vec3dIX = vec3dIV.add(
               directionQ.getOffsetX() * 0.5, directionQ.getOffsetY() * 0.5, directionQ.getOffsetZ() * 0.5
            );
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(vec3dIX, directionQ, blockPosGO, false));
            mc.player.swingHand(Hand.MAIN_HAND);
            this.chestClicks++;
            if (this.diagOn()) {
               this.diag("CLICK(packet)aimed=" + countAJG + " " + this.chestInfo(blockPosGO));
            }

            this.startedAtMillisComponent.reset();
            this.slowRetries(blockPosGO);
         }
      } else if (this.openReady()
         && (
            this.countB > 60
               || !(Math.abs(MathHelper.wrapDegrees(rotationT.getMagnitude() + magnitudeAUY - mc.player.getYaw())) > 5F)
                  && !(Math.abs(rotationT.getMagnitudeAA() + magnitudeAUY / 4.0F - mc.player.getPitch()) > 5.0F)
         )) {
         BlockHitResult blockHitResultS = mc.world
            .raycast(new RaycastContext(mc.player.getEyePos(), vec3dIV, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
         boolean enabledFN = this.checkStateForBlockPosF(blockHitResultS.getBlockPos(), blockPosGO);
         if (!enabledFN) {
            blockHitResultS = new BlockHitResult(vec3dIV, Direction.UP, blockPosGO, false);
         }

         mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, blockHitResultS);
         this.chestClicks++;
         if (this.diagOn()) {
            this.diag(
               "CLICK seen="
                  + enabledFN
                  + " hit="
                  + blockHitResultS.getBlockPos().toShortString()
                  + " side="
                  + blockHitResultS.getSide()
                  + " "
                  + this.chestInfo(blockPosGO)
            );
         }

         if (enabledFN) {
            mc.player.swingHand(Hand.MAIN_HAND);
         }

         this.startedAtMillisComponent.reset();
         this.slowRetries(blockPosGO);
      }
   }

   private void slowRetries(BlockPos blockPosGP) {
      if (this.getCountForBlockPos(blockPosGP) < 0) {
         this.openDelay = (long)WardenRandom.randomFloat(350F, 600.0F);
      }
   }

   private boolean checkStateForSlot(Slot slotAF) {
      if (this.checkStateForItemStackA(slotAF.getStack())) {
         return slotAF.getIndex() != WardenInventory.getCountForPredicate(this::checkStateForItemStackA);
      } else if (this.checkStateForItemStackG(slotAF.getStack())) {
         return slotAF.getIndex() != WardenInventory.getCountForPredicate(this::checkStateForItemStackG);
      } else {
         return this.checkStateForItemStackB(slotAF.getStack())
            ? slotAF.getIndex() != WardenInventory.getCountForPredicate(this::checkStateForItemStackB)
            : true;
      }
   }

   private void updateStateForText(String textYF, int countAJH, AutoWarden.ValuesMode valuesModeF) {
      if (valuesModeF != AutoWarden.ValuesMode.HUNT || mc.player == null || mc.world == null || !this.onArena() || countAJH > 0 && this.getCountB() != countAJH
         )
       {
         if (valuesModeF == AutoWarden.ValuesMode.DEPOSIT && this.ecMode() && mc.player != null && this.hopperDropSlot() == -1) {
            this.updateStateF();
            this.updateStateForValuesMode(AutoWarden.ValuesMode.SUPPLY);
         } else {
            if (valuesModeF == AutoWarden.ValuesMode.DEPOSIT && this.noWarp()) {
               textYF = null;
            }

            if (valuesModeF == AutoWarden.ValuesMode.DEPOSIT && this.separateMode() && WardenProfiles.mainAnarchy() > 0) {
               textYF = null;
            }

            this.text = textYF;
            this.count = countAJH;
            this.valuesModeA = valuesModeF;
            this.updateStateForValuesMode(AutoWarden.ValuesMode.WARP);
         }
      } else {
         this.updateStateF();
         this.elements.clear();
         this.countedChests.clear();
this.resetPatrol();
         this.tempSkip.clear();
         this.countK = 0;
         this.badStands.clear();
         this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
      }
   }

   @Override
   public void activate() {
      if (!requireRoute()) return;
      holdBackgroundRun();
      {
         this.kitBaseline.clear();
         this.playerTrack.clear();
         this.unreachableUntil.clear();
         this.unreachableFails.clear();
         this.progressChest = null;
         this.standsGaveUp = false;
         this.noAnarchySince = 0L;
         this.lobbyCommandAt = 0L;
         this.armedThreat = null;
         this.threatUntil = 0L;
         this.playerFleeing = false;
         this.relogging = false;
         this.trialKeyRefused = false;
         this.stuckCount.clear();
         this.chestStuckPos = null;
         this.hubPending = false;
         this.lootEscapeAt = 0L;
         this.lootSinceDeposit = false;
         this.statTickAt = 0L;
         this.sentTarget = null;
         this.junkDrops = 0;
         this.baselineReady = false;
         this.baselineAt = System.currentTimeMillis() + 2500L;
         this.hopperBad.clear();
         this.sessionLoot.clear();
         this.sessionDeposited.clear();
         this.lootBefore = null;
         this.elements.clear();
         this.countedChests.clear();
this.resetPatrol();
         this.tempSkip.clear();
         this.elementsA.clear();
         this.elementsC.clear();
         this.lookup.clear();
         this.inactiveMemory.clear();
         this.hiding = false;
         this.hideSpot = null;
         this.farSince = 0L;
         this.ignoreLookUntil = 0L;
         this.blockPos = null;
         this.blockPosA = null;
         this.count = 0;
         this.text = null;
         this.enabledC = true;
         this.enabledD = false;
         this.enabledE = false;
         this.enabledF = false;
         this.vec3d = Vec3d.ZERO;
         this.timestamp = 0L;
         this.timestampE = 0L;
         this.timestampF = 0L;
         this.timestampA = 0L;
         this.countH = 0;
         this.countI = 0;
         this.countJ = 0;
         this.countK = 0;
         this.limitSince = 0L;
         this.combatWasActive = false;
         this.depositAfterCombat = false;
         this.patrolCandidates = List.of();
         this.countC = 0;
         this.timestampB = System.currentTimeMillis();
         this.startedAtMillisComponentA.reset();

         if (this.onArena() && (getCountB() == workAnarchy() || getCountB() <= 0)) {
            this.updateStateForValuesMode(AutoWarden.ValuesMode.HUNT);
         } else {
            this.updateStateForText(
               "home", this.separateMode() ? Math.max(0, WardenProfiles.mainAnarchy()) : 0, AutoWarden.ValuesMode.DEPOSIT
            );
         }

         if (mc.player != null && mc.world != null) {
            String textYG = (0xFF55DDAA >> 16 & 0xFF) + "," + (0xFF55DDAA >> 8 & 0xFF) + "," + (0xFF55DDAA & 0xFF);
            String[] textArrayCT = Arrays.copyOf(textArray, textArray.length + 2);
            textArrayCT[textArray.length] = "#set colorCurrentPath " + textYG;
            textArrayCT[textArray.length + 1] = "#set colorNextPath " + textYG;
            WardenNavigation.wardenProfile(true, textArrayCT);
            WardenNavigation.enforceNoBreak();
         } else {
            this.setState(false);
         }
      }
   }

   private Vec3d getVec3dForBlockPos(BlockPos blockPosGQ) {
      return this.visibleChestPoint(mc.player.getEyePos(), blockPosGQ);
   }

   private Vec3d visibleChestPoint(Vec3d eye, BlockPos blockPosGQ) {
      Vec3d vec3dIY = Vec3d.ofCenter(blockPosGQ);
      BlockHitResult centerHit = mc.world.raycast(new RaycastContext(eye, vec3dIY, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
      if (this.checkStateForBlockPosF(centerHit.getBlockPos(), blockPosGQ)) return vec3dIY;
      Vec3d vec3dIZ = null;
      double magnitudeAUZ = Double.MAX_VALUE;

      for (double magnitudeAVA = -0.4; magnitudeAVA <= 0.41; magnitudeAVA += 0.4) {
         for (double magnitudeAVB = -0.4; magnitudeAVB <= 0.41; magnitudeAVB += 0.4) {
            for (double magnitudeAVC = -0.4;
               magnitudeAVC <= 0.41;
               magnitudeAVC += 0.4
            ) {
               Vec3d vec3dJA = vec3dIY.add(magnitudeAVA, magnitudeAVB, magnitudeAVC);
               if (!(vec3dJA.squaredDistanceTo(vec3dIY) >= magnitudeAUZ)
                  && this.checkStateForBlockPosF(
                     mc.world.raycast(new RaycastContext(eye, vec3dJA, ShapeType.COLLIDER, FluidHandling.NONE, mc.player)).getBlockPos(),
                     blockPosGQ
                  )) {
                  magnitudeAUZ = vec3dJA.squaredDistanceTo(vec3dIY);
                  vec3dIZ = vec3dJA;
               }
            }
         }
      }

      return vec3dIZ;
   }

   private void updateStateB() {
      if (mc.player.isSneaking()) mc.player.setSneaking(false);
   }

   private boolean isJunk(ItemStack itemStackFF) {
      return !itemStackFF.isEmpty() && this.checkStateForItemStackD(itemStackFF) && !this.checkStateForItemStackE(itemStackFF);
   }

   private BlockPos detourFor(BlockPos blockPosGR) {
      Vec3d vec3dJB = mc.player.getEntityPos();
      Vec3d vec3dJC = Vec3d.ofBottomCenter(blockPosGR);
      double magnitudeAVD = vec3dJC.x - vec3dJB.x;
      double magnitudeAVE = vec3dJC.z - vec3dJB.z;
      double magnitudeAVF = Math.hypot(magnitudeAVD, magnitudeAVE);
      if (magnitudeAVF < 4.0) {
         return null;
      }

      Box boxY = new Box(vec3dJB, vec3dJC).expand(3.0, 3.0, 3.0);
      List<ItemEntity> elementsDP = mc.world.getEntitiesByClass(ItemEntity.class, boxY, itemEntityL -> true);
      ItemEntity itemEntityM = null;
      double magnitudeAVG = Double.MAX_VALUE;
      double magnitudeAVH = 0.0;

      for (ItemEntity itemEntityN : elementsDP) {
         if (this.isJunk(itemEntityN.getStack())) {
            byte countAJI = 0;

            for (ItemEntity itemEntityO : elementsDP) {
               if (itemEntityO != itemEntityN && itemEntityO.squaredDistanceTo(itemEntityN) < 2.6 && !this.checkStateForItemStackD(itemEntityO.getStack())) {
                  countAJI = 1;
                  break;
               }
            }

            if (countAJI == 0) {
               double magnitudeAVI = itemEntityN.getX() - vec3dJB.x;
               double magnitudeAVJ = itemEntityN.getZ() - vec3dJB.z;
               double magnitudeAVK = (magnitudeAVI * magnitudeAVD + magnitudeAVJ * magnitudeAVE) / (magnitudeAVF * magnitudeAVF);
               if (!(magnitudeAVK <= 0.02) && !(magnitudeAVK >= 0.98)) {
                  double magnitudeAVL = magnitudeAVD * magnitudeAVK;
                  double magnitudeAVM = magnitudeAVE * magnitudeAVK;
                  double magnitudeAVN = Math.hypot(magnitudeAVI - magnitudeAVL, magnitudeAVJ - magnitudeAVM);
                  if (magnitudeAVN < 1.5 && magnitudeAVK < magnitudeAVG) {
                     magnitudeAVG = magnitudeAVK;
                     itemEntityM = itemEntityN;
                     magnitudeAVH = (magnitudeAVI - magnitudeAVL) * (-magnitudeAVE / magnitudeAVF)
                        + (magnitudeAVJ - magnitudeAVM) * (magnitudeAVD / magnitudeAVF);
                  }
               }
            }
         }
      }

      if (itemEntityM == null) {
         return null;
      }

      double magnitudeAVO = magnitudeAVH >= 0.0
         ? -1.0
         : 1.0;
      double magnitudeAVP = itemEntityM.getX() + magnitudeAVO * (-magnitudeAVE / magnitudeAVF) * 2.4;
      double magnitudeAVQ = itemEntityM.getZ() + magnitudeAVO * (magnitudeAVD / magnitudeAVF) * 2.4;
      return BlockPos.ofFloored(magnitudeAVP, itemEntityM.getY(), magnitudeAVQ);
   }

   private void updateStateForBlockPosA(BlockPos blockPosGS) {
      if (!this.atHome() && !this.onMainAnarchy() && (this.stayAtBase == null || !this.stayAtBase.isChecked() || this.onArena())) {
         if (blockPosGS != null) {
            BlockPos blockPosGT = this.avoidItems.isChecked() ? this.detourFor(blockPosGS) : null;
            if (blockPosGT == null) {
               blockPosGT = blockPosGS;
            }

            long timestampGO = System.currentTimeMillis();
            BotSession nickRealComponentCH = BotSessions.contextSession();
            if (blockPosGT.equals(this.sentTarget)
               && WardenNavigation.goalIs(nickRealComponentCH, blockPosGT)
               && WardenNavigation.failedSince(nickRealComponentCH, this.goalSentAt)) {
               if (!blockPosGT.equals(this.failedGoal)) {
                  this.failedGoal = blockPosGT;
                  this.failedGoalTimes = 0;
               }

               this.failedGoalTimes++;
               this.failedGoalRetryAt = timestampGO + Math.min(30000L, 2000L << Math.min(4, this.failedGoalTimes - 1));
               this.goalSentAt = timestampGO;
            }

            int countAJJ = this.sentTarget != null && !this.sentTarget.equals(this.blockPosB) && mc.player.getBlockPos().isWithinDistance(this.sentTarget, 1.9)
               ? 1
               : 0;
            int countAJK = this.enabledC && blockPosGS.equals(this.blockPosB) && blockPosGT.equals(this.sentTarget) && countAJJ == 0 ? 1 : 0;
            if (countAJK != 0
               && WardenNavigation.goalIs(nickRealComponentCH, blockPosGT)
               && (WardenNavigation.hasPath(nickRealComponentCH) || WardenNavigation.calculating(nickRealComponentCH))) {
               return;
            }

            if (blockPosGT.equals(this.failedGoal) && timestampGO < this.failedGoalRetryAt
               || countAJK != 0 && !this.startedAtMillisComponentB.hasExceededMillis(4000L)) {
               return;
            }

            long timestampGP = GO_SLOT.get();
            if (timestampGO < timestampGP || !GO_SLOT.compareAndSet(timestampGP, Math.max(timestampGO, timestampGP) + 50L)) {
               return;
            }

            WardenRotation.getInstance().updateStateA();
            this.enabledC = true;
            this.blockPosB = blockPosGS;
            this.sentTarget = blockPosGT;
            this.startedAtMillisComponentB.reset();
            this.goalSentAt = timestampGO;
            WardenNavigation.enforceNoBreak();
            WardenMessages.updateStateForText("#go " + blockPosGT.getX() + " " + blockPosGT.getY() + " " + blockPosGT.getZ());
         }
      } else {
         this.updateStateF();
      }
   }

   private boolean goalDeadEnd() {
      return this.failedGoal != null && this.failedGoalTimes >= 2 && this.failedGoal.equals(this.sentTarget);
   }

   private void forgetDeadEnd() {
      this.failedGoal = null;
      this.failedGoalTimes = 0;
      this.failedGoalRetryAt = 0L;
   }

   private boolean ensureBaseline() {
      if (this.baselineReady) {
         return true;
      }

      if (mc.player != null && mc.player.age >= 60 && System.currentTimeMillis() >= this.baselineAt) {
         this.kitBaseline.clear();

         for (int countAJL = 0; countAJL < 36; countAJL++) {
            ItemStack itemStackFG = mc.player.getInventory().getStack(countAJL);
            if (!itemStackFG.isEmpty()) {
               this.kitBaseline.merge(itemStackFG.getItem(), itemStackFG.getCount(), Integer::sum);
            }
         }

         for (Entry entryAR : this.junkHeld().entrySet()) {
            Integer integerG = this.kitBaseline.get(entryAR.getKey());
            if (integerG != null) {
               int countAJM = integerG - (Integer)entryAR.getValue();
               if (countAJM > 0) {
                  this.kitBaseline.put((Item)entryAR.getKey(), countAJM);
               } else {
                  this.kitBaseline.remove(entryAR.getKey());
               }
            }
         }

         this.baselineReady = true;
         return true;
      } else {
         return false;
      }
   }

   private int junkSlot(boolean[] enabledArrayB) {
      Map<Item, Integer> lookupAK = new HashMap<>(this.kitBaseline);

      for (int countAJN = 0; countAJN < 36; countAJN++) {
         ItemStack itemStackFH = mc.player.getInventory().getStack(countAJN);
         if (this.isJunk(itemStackFH)) {
            int countAJO = lookupAK.getOrDefault(itemStackFH.getItem(), 0);
            if (countAJO < itemStackFH.getCount()) {
               lookupAK.put(itemStackFH.getItem(), 0);
               enabledArrayB[0] = countAJO == 0;
               return countAJN < 9 ? 36 + countAJN : countAJN;
            }

            lookupAK.put(itemStackFH.getItem(), countAJO - itemStackFH.getCount());
         }
      }

      return -1;
   }

   private void homeGuard() {
      if (mc.player != null && (this.atHome() || this.onMainAnarchy())) {
         long timestampGQ = System.currentTimeMillis();
         if (timestampGQ - this.homeGuardAt >= 1000L) {
            this.homeGuardAt = timestampGQ;
            if (WardenNavigation.active(BotSessions.contextSession())) {
               WardenMessages.updateStateForText("#stop");
               this.enabledC = false;
               this.blockPosB = null;
            }

            WardenNavigation.enforceNoBreak();
         }
      }
   }

   private boolean dropJunkTick() {
      return this.dropJunkTick(false);
   }

   private boolean dropJunkTick(boolean enabledFO) {
      if (this.dropJunk.isChecked()
         && mc.player != null
         && mc.currentScreen == null
         && mc.player.currentScreenHandler == mc.player.playerScreenHandler
         && (this.valuesMode != AutoWarden.ValuesMode.WARP || this.enabledA)
         && this.onWorkAnarchy()
         && this.ensureBaseline()) {
         boolean[] enabledArrayC = new boolean[1];
         int countAJP = this.junkSlot(enabledArrayC);
         if (countAJP < 0) {
            this.junkYawSet = false;
            this.junkBusySince = 0L;
            return false;
         }

         long timestampGR = System.currentTimeMillis();
         if (timestampGR < this.junkPausedUntil) {
            return false;
         }

         if (this.junkBusySince == 0L) {
            this.junkBusySince = timestampGR;
         } else if (timestampGR - this.junkBusySince > 6000L) {
            this.junkBusySince = 0L;
            this.junkPausedUntil = timestampGR + 30000L;
            this.junkYawSet = false;
            return false;
         }

         if (timestampGR - this.junkWindowStart > 60000L) {
            this.junkWindowStart = timestampGR;
            this.junkDrops = 0;
         }

         if (this.junkDrops > 60 && !enabledFO) {
            return false;
         }

         if (!this.junkYawSet) {
            Vec3d vec3dJD = this.enabledC && this.sentTarget != null ? Vec3d.ofBottomCenter(this.sentTarget) : null;
            float magnitudeAVR = vec3dJD != null
               ? (float)Math.toDegrees(Math.atan2(-(vec3dJD.x - mc.player.getX()), vec3dJD.z - mc.player.getZ())) + 180F
               : mc.player.getYaw() + 180.0F;
            this.junkYaw = magnitudeAVR + WardenRandom.randomFloat(-15.0F, 15.0F);
            this.junkYawSet = true;
         }

         this.updateStateF();
         WardenMovement.getInstance().pauseForTicks(2);
         WardenRotation.getInstance()
            .updateStateForRotation(
               new LookAngle(this.junkYaw, -8F),
               new TurnSpeed(40F, 40F, 30.0F, 30F),
               300L
            );
         if (Math.abs(MathHelper.wrapDegrees(this.junkYaw - mc.player.getYaw())) > 12.0F) {
            return true;
         }

         if (timestampGR - this.lastJunkDrop >= this.junkDelay) {
            this.lastJunkDrop = timestampGR;
            this.junkBusySince = timestampGR;
            this.junkDelay = (long)WardenRandom.randomFloat(130F, 280F);
            this.junkDrops++;
            ItemStack itemStackFI = ((Slot)mc.player.currentScreenHandler.slots.get(countAJP)).getStack();
            if (!itemStackFI.isEmpty()) {
               Map lookupAL = this.junkHeld();
               Integer integerH = (Integer)lookupAL.get(itemStackFI.getItem());
               if (integerH != null) {
                  int countAJQ = integerH - (enabledArrayC[0] ? itemStackFI.getCount() : 1);
                  if (countAJQ > 0) {
                     lookupAL.put(itemStackFI.getItem(), countAJQ);
                  } else {
                     lookupAL.remove(itemStackFI.getItem());
                  }
               }
            }

            mc.interactionManager.clickSlot(0, countAJP, enabledArrayC[0] ? 1 : 0, SlotActionType.THROW, mc.player);
         }

         return true;
      } else {
         return false;
      }
   }

   private BlockPos getBlockPosA() {
      BlockPos blockPosGU = null;
      long timestampGS = System.currentTimeMillis() + this.sliderSettingA.intValue() * 1000L;

      for (BlockPos blockPosGV : this.lookup.keySet()) {
         if (mc.world.getBlockEntity(blockPosGV) instanceof ChestBlockEntity
            && !WardenProfiles.ignored(blockPosGV.getX(), blockPosGV.getZ())
            && !this.elements.contains(blockPosGV)
            && !this.tempSkip.containsKey(blockPosGV)
            && !this.isUnreachable(blockPosGV)
            && this.lookup.get(blockPosGV) < timestampGS) {
            timestampGS = this.lookup.get(blockPosGV);
            blockPosGU = blockPosGV;
         }
      }

      return blockPosGU;
   }

   private void onPacket(PacketEvent packetEventF) {
      if (packetEventF.isReceive()) {
         if (packetEventF.getPacket() instanceof DeathMessageS2CPacket deathMessageS2CPacket) {
            this.enabledF = true;
            if (mc.player != null && deathMessageS2CPacket.playerId() == mc.player.getId()) {
               String textYH = deathMessageS2CPacket.message().getString().replaceAll("(?i)§[0-9a-fk-or]", "").trim();
               WardenMessages.updateStateForTextE("&cБота убили: &7" + textYH + "&r (при себе было: &7" + totals(this.inventoryCounts()) + "&r)");
            }
         }

         if (packetEventF.getPacket() instanceof GameMessageS2CPacket gameMessageS2CPacketO && !gameMessageS2CPacketO.overlay()) {
            String textYI = gameMessageS2CPacketO.content().getString().toLowerCase(Locale.ROOT);
            if (textYI.contains("ключ") && (textYI.contains("испытани") || textYI.contains("зловещ") || textYI.contains("ominous") || textYI.contains("trial"))
               || textYI.contains("ominous") && textYI.contains("key")) {
               this.trialKeyRefused = true;
            }
         }

         if (packetEventF.getPacket() instanceof PlayerPositionLookS2CPacket && this.enabledA && System.currentTimeMillis() > this.ignoreLookUntil) {
            this.enabledB = true;
         }
      }
   }

   private void updateStateC() {
      for (PlayerEntity playerEntityR : mc.world.getPlayers()) {
         if (playerEntityR != mc.player
            && !(mc.player.squaredDistanceTo(playerEntityR) > 900.0)
            && !(
               Math.abs(
                     MathHelper.wrapDegrees(
                        playerEntityR.getHeadYaw()
                           - (float)Math.toDegrees(Math.atan2(playerEntityR.getX() - mc.player.getX(), mc.player.getZ() - playerEntityR.getZ()))
                     )
                  )
                  > 25.0F
            )
            && !(
               (mc.player.getX() - playerEntityR.getX()) * (playerEntityR.getX() - playerEntityR.lastX)
                     + (mc.player.getZ() - playerEntityR.getZ()) * (playerEntityR.getZ() - playerEntityR.lastZ)
                  <= 0.01
            )) {
            this.timestampF = System.currentTimeMillis();
            if (this.timestampE == 0L) {
               this.timestampE = System.currentTimeMillis();
            }

            return;
         }
      }

      if (System.currentTimeMillis() - this.timestampF > 1500L) {
         this.timestampE = 0L;
      }
   }

   private boolean checkStateForItemStackC(ItemStack itemStackFJ) {
      WardenSupplyPlan supplies = this.supplyPlan();
      return this.checkStateForItemStackA(itemStackFJ) && supplies.needsInvisibility()
         || this.checkStateForItemStackG(itemStackFJ) && supplies.needsSpeed()
         || this.checkStateForItemStackB(itemStackFJ) && supplies.needsFood();
   }

   private WardenSupplyPlan supplyPlan() {
      int food = 0, speed = 0, invisibility = 0;
      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (this.checkStateForItemStackB(stack)) food += stack.getCount();
         if (this.checkStateForItemStackG(stack)) speed += stack.getCount();
         if (this.checkStateForItemStackA(stack)) invisibility += stack.getCount();
      }
      return new WardenSupplyPlan(food, speed, invisibility, useSpeed.isValue(), useInvisibility.isChecked());
   }

   public static AutoWarden getInstance() { return Instance.get(AutoWarden.class); }

   private boolean checkStateE() {
      int countAJR = 0;

      for (int countAJS = 0; countAJS < 36; countAJS++) {
         if (!mc.player.getInventory().getStack(countAJS).isEmpty()) {
            if (++countAJR >= 24) {
               return true;
            }
         }
      }

      return false;
   }

   private boolean checkStateForBlockPosE(BlockPos blockPosGW) {
      return this.checkStateB() && WardenArea.contains(blockPosGW.getX(), blockPosGW.getZ());
   }

   private long getTimestampA() {
      return mc.player.getStatusEffect(StatusEffects.SPEED) == null ? 0L : mc.player.getStatusEffect(StatusEffects.SPEED).getDuration() * 50L;
   }

   private int getCountB() {
      if (mc.world == null) {
         return -1;
      }

      if (this.anarchyOverride > 0 && mc.world == this.anarchyWorld) {
         return this.anarchyOverride;
      }

      Scoreboard scoreboardC = mc.world.getScoreboard();
      ScoreboardObjective scoreboardObjectiveI = scoreboardC.getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR);
      if (scoreboardObjectiveI == null) {
         return -1;
      }

      Matcher matcherAQ = patternA.matcher(scoreboardObjectiveI.getDisplayName().getString().replaceAll("(?i)§[0-9a-fk-or]", ""));
      int countAJT = -1;

      while (matcherAQ.find()) {
         countAJT = Integer.parseInt(matcherAQ.group());
      }

      if (countAJT > 0) {
         return countAJT;
      }

      for (ScoreboardEntry scoreboardEntryD : scoreboardC.getScoreboardEntries(scoreboardObjectiveI)) {
         Team teamE = scoreboardC.getScoreHolderTeam(scoreboardEntryD.owner());
         String textYJ = Team.decorateName(teamE, scoreboardEntryD.name()).getString().replaceAll("(?i)§[0-9a-fk-or]", "");
         String textYK = textYJ.toLowerCase(Locale.ROOT);
         if (textYK.contains("анарх")
            || textYK.contains("anarch")
            || textYK.contains("гриф")
            || textYK.contains("сервер")
            || textYK.contains("server")
            || textYK.contains("#")) {
            Matcher matcherAR = patternA.matcher(textYJ);
            int countAJU = -1;

            while (matcherAR.find()) {
               countAJU = Integer.parseInt(matcherAR.group());
            }

            if (countAJU > 0) {
               return countAJU;
            }
         }
      }

      return -1;
   }

   private boolean supplyInRange(BlockPos blockPosGX) {
      return this.stayAtBase == null
         || !this.stayAtBase.isChecked()
         || mc.player.squaredDistanceTo(Vec3d.ofCenter(blockPosGX)) <= 49.0;
   }

   private BlockPos getBlockPosForPredicate(Predicate<BlockPos> predicateB) {
      BlockPos blockPosGY = null;
      double magnitudeAVS = Double.MAX_VALUE;

      for (int countAJV = mc.player.getChunkPos().x - 9; countAJV <= mc.player.getChunkPos().x + 9; countAJV++) {
         for (int countAJW = mc.player.getChunkPos().z - 9; countAJW <= mc.player.getChunkPos().z + 9; countAJW++) {
            if (mc.world.isChunkLoaded(countAJV, countAJW)) {
               for (BlockEntity blockEntityI : this.chestsIn(countAJV, countAJW)) {
                  if (blockEntityI instanceof ChestBlockEntity
                     && !(blockEntityI instanceof TrappedChestBlockEntity)
                     && !(mc.player.squaredDistanceTo(Vec3d.ofCenter(blockEntityI.getPos())) > 16384.0)
                     && !(mc.player.squaredDistanceTo(Vec3d.ofCenter(blockEntityI.getPos())) >= magnitudeAVS)
                     && predicateB.test(blockEntityI.getPos())) {
                     magnitudeAVS = mc.player.squaredDistanceTo(Vec3d.ofCenter(blockEntityI.getPos()));
                     blockPosGY = blockEntityI.getPos().toImmutable();
                  }
               }
            }
         }
      }

      return blockPosGY;
   }

   private boolean checkStateForBlockPosF(BlockPos blockPosGZ, BlockPos blockPosHA) {
      return blockPosGZ.equals(blockPosHA)
         || blockPosGZ.getSquaredDistance(blockPosHA) <= 1.0
            && mc.world.getBlockEntity(blockPosGZ) instanceof ChestBlockEntity
            && !this.checkStateForBlockPosA(blockPosHA, ChestType.SINGLE);
   }

   @Override
   @EventHandler
   public void onWorldRender(WorldRenderEvent clientComponentR) {
      this.drawChestEsp(clientComponentR);
      if (mc.player != null && mc.world != null && this.enabledC && this.blockPosB != null) {
         Matrix4f matrix4fN = clientComponentR.getStack().peek().getPositionMatrix();
         WardenDrawing.line(
            matrix4fN, mc.player.getEntityPos().add(0.0, 0.9, 0.0), Vec3d.ofCenter(this.blockPosB), 0xFF55DDAA
         );

      }
   }

   private void scanChestEsp() {
      if (this.chestEsp.isChecked() && !BotSessions.isBackground() && mc.player != null && mc.world != null && this.checkStateB()) {
         if (mc.player.age % 10 == 0) {
            int countAJX = (WardenArea.MIN_X >> 4);
            int countAJY = (WardenArea.MAX_X >> 4);
            int countAJZ = (WardenArea.MIN_Z >> 4);
            int countAKA = (WardenArea.MAX_Z >> 4);
            if (countAJX <= countAJY && countAJZ <= countAKA) {
               ArrayList elementsDQ = new ArrayList();

               for (int countAKB = countAJX; countAKB <= countAJY; countAKB++) {
                  for (int countAKC = countAJZ; countAKC <= countAKA; countAKC++) {
                     if (mc.world.isChunkLoaded(countAKB, countAKC)) {
                        for (BlockEntity blockEntityJ : this.chestsIn(countAKB, countAKC)) {
                           if (blockEntityJ instanceof ChestBlockEntity && !(blockEntityJ instanceof TrappedChestBlockEntity)) {
                              BlockPos blockPosHB = blockEntityJ.getPos().toImmutable();
                              if (this.checkStateForBlockPosE(blockPosHB)) {
                                 elementsDQ.add(new AutoWarden.ChestEspEntry(blockPosHB, this.getCountForBlockPos(blockPosHB)));
                              }
                           }
                        }
                     }
                  }
               }

               this.espChests = elementsDQ;
            } else if (!this.espChests.isEmpty()) {
               this.espChests = Collections.emptyList();
            }
         }
      } else if (!this.espChests.isEmpty()) {
         this.espChests = Collections.emptyList();
      }
   }

   private void drawChestEsp(WorldRenderEvent clientComponentRA) {
      if (this.isState() && this.chestEsp.isChecked() && mc.player != null && mc.world != null) {
         List<AutoWarden.ChestEspEntry> elementsDR = this.espChests;
         if (!elementsDR.isEmpty()) {
            Matrix4f matrix4fO = clientComponentRA.getStack().peek().getPositionMatrix();
            int countAKD = this.sliderSettingA.intValue();

            for (AutoWarden.ChestEspEntry chestEspEntry : elementsDR) {
               int countAKE;
               if (this.elements.contains(chestEspEntry.pos)) {
                  countAKE = -8355712;
               } else if (chestEspEntry.timer < 0) {
                  countAKE = -24006;
               } else if (chestEspEntry.timer <= countAKD) {
                  countAKE = -12910726;
               } else {
                  countAKE = -10839041;
               }

               WardenDrawing.boxOutline(matrix4fO, chestEspEntry.box, countAKE);
            }


         }
      }
   }

   private boolean checkStateForItemStackD(ItemStack itemStackFK) {
      return WardenLootFilter.getInstance().shouldSkip(itemStackFK);
   }

   private boolean checkStateF() {
      if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler genericContainerScreenHandlerN) {
         if (!this.uiReady()) {
            return false;
         }

         if (!genericContainerScreenHandlerN.getCursorStack().isEmpty()) {
            if (!this.checkStateForItemStackB(genericContainerScreenHandlerN.getCursorStack())) {
               return true;
            } else if (this.countG != -1 && !((Slot)genericContainerScreenHandlerN.slots.get(this.countG)).hasStack()) {
               WardenInventory.updateStateForCountF(this.countG, 1, SlotActionType.PICKUP, false);
               return false;
            } else if (this.getCountForGenericContainerScreenHandlerA(genericContainerScreenHandlerN) == -1) {
               WardenInventory.updateStateForCountF(this.countG, 0, SlotActionType.PICKUP, false);
               this.countG = -1;
               WardenMessages.updateStateForTextE("Сундук выгрузки полон — излишек морковки остаётся с собой.");
               return true;
            } else {
               WardenInventory.updateStateForCountF(
                  this.getCountForGenericContainerScreenHandlerA(genericContainerScreenHandlerN), 0, SlotActionType.PICKUP, false
               );
               return false;
            }
         } else {
            int countAKF = 0;

            for (Slot slotAG : genericContainerScreenHandlerN.slots) {
               if (slotAG.id >= genericContainerScreenHandlerN.getRows() * 9 && slotAG.hasStack() && this.checkStateForItemStackB(slotAG.getStack())) {
                  countAKF += slotAG.getStack().getCount();
               }
            }

            if (countAKF <= WardenSupplyPlan.FOOD_TARGET) {
               return true;
            }

            for (Slot slotAH : genericContainerScreenHandlerN.slots) {
               if (slotAH.id >= genericContainerScreenHandlerN.getRows() * 9 && slotAH.hasStack() && this.checkStateForItemStackB(slotAH.getStack())) {
                  this.countG = slotAH.id;
                  WardenInventory.updateStateForSlot(slotAH, 0, SlotActionType.PICKUP, false);
                  return false;
               }
            }

            return true;
         }
      } else {
         return true;
      }
   }

   private boolean checkStateG() {
      return this.timestampE != 0L && System.currentTimeMillis() - this.timestampE > 2500L;
   }

   private void updateStateD() {
      if (this.startedAtMillisComponentA.hasExceededMillis(this.countC >= 8 ? 1500L : 7000L)) {
         this.countC = 0;
         this.startedAtMillisComponentA.reset();
         BlockPos blockPosHC = null;
         double magnitudeAVT = -1.0;

         for (int countAKG = 0; countAKG < 24; countAKG++) {
            BlockPos blockPosHD = new BlockPos(
               ThreadLocalRandom.current().nextInt(-2051, -1937), mc.player.getBlockPos().getY(), ThreadLocalRandom.current().nextInt(-2060, -1945)
            );
            if (!(Math.min(this.getMagnitudeForBlockPos(blockPosHD), this.getMagnitudeForBlockPosA(blockPosHD)) <= magnitudeAVT)) {
               magnitudeAVT = Math.min(this.getMagnitudeForBlockPos(blockPosHD), this.getMagnitudeForBlockPosA(blockPosHD));
               blockPosHC = blockPosHD;
               if (magnitudeAVT >= 50.0) {
                  break;
               }
            }
         }

         this.elementsC.add(blockPosHC);
         if (this.elementsC.size() > 5) {
            this.elementsC.remove(0);
         }

         this.updateStateForBlockPosA(blockPosHC);
      }
   }

   private boolean checkStateH() {
      if (mc.currentScreen instanceof HandledScreen) {
         return false;
      }

      if (this.checkStateG()) {
         this.timestamp = System.currentTimeMillis() + 6000L;
      }

      if (System.currentTimeMillis() > this.timestamp) {
         return false;
      }

      if (!this.startedAtMillisComponentA.hasExceededMillis(this.checkStateG() ? 1000L : 2500L)) {
         return this.valuesMode == AutoWarden.ValuesMode.HUNT || this.valuesMode == AutoWarden.ValuesMode.CHEST;
      }

      this.startedAtMillisComponentA.reset();
      this.updateStateE();
      BlockPos blockPosHE = null;
      double magnitudeAVU = -1.0;

      for (int countAKH = 0; countAKH < 360; countAKH += 30) {
         BlockPos blockPosHF = mc.player
            .getBlockPos()
            .add(
               (int)(Math.cos(Math.toRadians(countAKH)) * (this.checkStateG() ? 32.0 : 25.0)),
               0,
               (int)(
                  Math.sin(Math.toRadians(countAKH))
                     * (this.checkStateG() ? 32.0 : 25.0)
               )
            );
         if (this.valuesMode == AutoWarden.ValuesMode.HUNT || this.valuesMode == AutoWarden.ValuesMode.CHEST) {
            blockPosHF = this.getBlockPosForBlockPos(blockPosHF);
         }

         if (!(this.getMagnitudeForBlockPosA(blockPosHF) <= magnitudeAVU)) {
            magnitudeAVU = this.getMagnitudeForBlockPosA(blockPosHF);
            blockPosHE = blockPosHF;
         }
      }

      this.updateStateForBlockPosA(blockPosHE);
      return this.valuesMode == AutoWarden.ValuesMode.HUNT || this.valuesMode == AutoWarden.ValuesMode.CHEST;
   }

   private boolean checkStateI() {
      return this.supplyPlan().incomplete();
   }

   private boolean checkStateJ() {
      for (PlayerEntity playerEntityS : mc.world.getPlayers()) {
         if (playerEntityS != mc.player
            && !(mc.player.squaredDistanceTo(playerEntityS) > 625.0)
            && (
               mc.player.squaredDistanceTo(playerEntityS) < 100.0
                  || this.checkStateForPlayerEntity(playerEntityS)
                  || Math.abs(
                        MathHelper.wrapDegrees(
                           playerEntityS.getHeadYaw()
                              - (float)Math.toDegrees(Math.atan2(playerEntityS.getX() - mc.player.getX(), mc.player.getZ() - playerEntityS.getZ()))
                        )
                     )
                     < 20F
            )) {
            return true;
         }
      }

      return false;
   }

   private boolean checkStateForPredicate(Predicate<ItemStack> predicateC, float magnitudeAVV) {
      this.enabledE = true;
      if (mc.player.getVelocity().horizontalLengthSquared() > 0.001) {
         this.updateStateF();
         return true;
      }

      WardenRotation.getInstance()
         .updateStateForRotation(
            new LookAngle(mc.player.getYaw(), magnitudeAVV),
            new TurnSpeed(35F, 35.0F, 30F, 30.0F),
            500L
         );
      if (Math.abs(mc.player.getPitch() - magnitudeAVV) > 15F) {
         return true;
      }

      if (WardenInventory.getCountForPredicateA(predicateC, 0, 8) == -1) {
         if (!WardenInventoryQueue.getInstance().checkState()) {
            WardenInventoryQueue.getInstance().updateStateForCountB(WardenInventory.getCountForPredicate(predicateC), 8, 1);
         }

         return true;
      } else {
         if (WardenInventory.getCount() != WardenInventory.getCountForPredicateA(predicateC, 0, 8)) {
            WardenInventory.updateStateForCountH(WardenInventory.getCountForPredicateA(predicateC, 0, 8), false);
            return true;
         }

         if (mc.currentScreen == null) {
            mc.options.useKey.setPressed(true);
            return true;
         }

         if (!mc.player.isUsingItem()) {
            WardenInventory.getActionResultForHand(Hand.MAIN_HAND);
         }

         return true;
      }
   }

   public boolean onMainAnarchy() {
      int base = WardenProfiles.mainAnarchy();
      return base > 0 && getCountB() == base;
   }

   private boolean atHome() {
      return this.valuesMode != AutoWarden.ValuesMode.DEPOSIT && this.valuesMode != AutoWarden.ValuesMode.SUPPLY ? this.onMainAnarchy() : true;
   }

   private boolean homeReach(BlockPos blockPosHG) {
      return blockPosHG != null && mc.player.getEyePos().distanceTo(Vec3d.ofCenter(blockPosHG)) <= 5.5;
   }

   private void updateStateForChestType(ChestType chestTypeA, AutoWarden.ValuesMode valuesModeG) {
      int countAKK = this.atHome() || this.onMainAnarchy() || this.stayAtBase != null && this.stayAtBase.isChecked() && !this.onArena() ? 1 : 0;
      if (countAKK != 0) {
         this.updateStateF();
      }

      if (this.blockPos == null) {
         this.idleLook();
         if (mc.player.age % 5 == 0) {
            boolean supply = chestTypeA == ChestType.SINGLE;
            Predicate<BlockPos> usable = blockPosHH -> !this.elementsA.contains(blockPosHH)
                  && (!supply || this.supplyInRange(blockPosHH))
                  && (countAKK == 0 || this.homeReach(blockPosHH));
            Predicate<BlockPos> wanted = blockPosHH -> this.storageChest(blockPosHH, supply) && usable.test(blockPosHH);
            BlockPos found = supply ? null : this.getBlockPosForPredicate(
                  blockPosHH -> this.hopperChest(blockPosHH) && !this.ignoredChest(blockPosHH) && usable.test(blockPosHH));
            if (found == null) {
               BlockPos remembered = this.onMainAnarchy() ? this.memoryChest(supply) : null;
               if (remembered != null
                     && mc.world.isChunkLoaded(remembered.getX() >> 4, remembered.getZ() >> 4)
                     && mc.player.squaredDistanceTo(Vec3d.ofCenter(remembered)) <= 16384.0
                     && wanted.test(remembered)) {
                  found = remembered;
               }
            }
            this.blockPos = found != null ? found : this.getBlockPosForPredicate(wanted);
            if (this.blockPos == null) {
               if (this.startedAtMillisComponent.hasExceededMillis(20000L)) {
                  if (!this.elementsA.isEmpty()) {
                     this.elementsA.clear();
                     this.startedAtMillisComponent.reset();
                  } else {
                     if (chestTypeA == ChestType.SINGLE) {
                        WardenMessages.updateStateForTextE("Рядом нет сундука с ресурсами.");
                        WardenMessages.updateStateForTextE(
                           "Поставь маленький сундук рядом с собой и заполни его: "
                              + (this.useInvisibility.isChecked() ? "&7Зелье невидимости&r, " : "")
                              + "&7золотые морковки&r, по желанию &7Зелье скорости&r."
                        );
                        WardenMessages.updateStateForTextE(
                           "Ещё на Warden оставь &7/clan home&r с любым названием, а дома — большой сундук, куда бот будет складывать ресурсы."
                        );
                     } else if (valuesModeG == this.valuesMode) {
                        if (this.depositWaitSince == 0L) {
                           this.depositWaitSince = System.currentTimeMillis();
                        }

                        if (System.currentTimeMillis() - this.depositWaitSince > 120000L) {
                           this.depositWaitSince = 0L;
                           WardenMessages.updateStateForTextE("Сундука для сдачи так и нет — иду дальше с лутом.");
                           this.updateStateForValuesMode(AutoWarden.ValuesMode.SUPPLY);
                           return;
                        }

                        WardenMessages.updateStateForTextE("Не вижу сундука для сдачи (с воронкой снизу, запомненного или двойного) — он должен стоять там, куда ведёт /home home. Жду.");
                        this.startedAtMillisComponent.reset();
                        return;
                     }

                     this.updateStateForValuesMode(valuesModeG);
                  }
               }
            } else {
               this.depositWaitSince = 0L;
               this.blockPosA = this.getBlockPosForBlockPosA(this.blockPos);
               if (this.valuesMode == AutoWarden.ValuesMode.DEPOSIT) {
                  WardenMessages.updateStateForTextE("Сдаю лут: сундук " + this.blockPos.toShortString() + ".");
               }

               if (countAKK == 0) {
                  this.updateStateForBlockPosA(this.blockPosA != null ? this.blockPosA : this.blockPos);
               }
            }
         }
      } else if (countAKK != 0) {
         if (this.homeReach(this.blockPos) && this.countB++ <= 200) {
            this.updateStateForBlockPos(this.blockPos);
         } else {
            WardenMessages.updateStateForTextE("Сундук " + this.blockPos.toShortString() + " не открывается с места — беру другой рядом.");
            this.elementsA.add(this.blockPos);
            this.updateStateForValuesMode(valuesModeG);
         }
      } else if (this.noProgressTo(this.blockPos)) {
         WardenMessages.updateStateForTextE("Не могу подойти к сундуку " + this.blockPos.toShortString() + " — беру другой.");
         this.elementsA.add(this.blockPos);
         this.updateStateF();
         this.updateStateForValuesMode(valuesModeG);
      } else if (this.checkStateForBlockPosB(this.blockPos, this.blockPosA)) {
         if (this.countB++ > 200) {
            WardenMessages.updateStateForTextE(
               "Не смог открыть сундук "
                  + this.blockPos.toShortString()
                  + " за 10с"
                  + (this.checkStateForBlockPosG(this.blockPos) ? " (стою рядом, но клик не проходит)" : " (не могу подойти)")
                  + "."
            );
            this.elementsA.add(this.blockPos);
            this.updateStateForValuesMode(valuesModeG);
         } else if (!this.checkStateForBlockPosG(this.blockPos)) {
            if (this.countB % 20 == 1) {
               this.updateStateForBlockPosA(this.blockPosA != null ? this.blockPosA : this.blockPos);
            }
         } else {
            this.updateStateF();
            this.updateStateForBlockPos(this.blockPos);
         }
      }
   }

   private void updateStateE() {
      if (mc.options != null) {
         mc.options.useKey.setPressed(false);
      }
   }

   private void updateStateF() {
      if (this.enabledC || WardenNavigation.active(BotSessions.contextSession())) {
         this.enabledC = false;
         this.blockPosB = null;
         WardenMessages.updateStateForText("#stop");
      }
   }

   private int getCountForGenericContainerScreenHandlerA(GenericContainerScreenHandler genericContainerScreenHandlerO) {
      for (Slot slotAI : genericContainerScreenHandlerO.slots) {
         if (slotAI.id < genericContainerScreenHandlerO.getRows() * 9 && !slotAI.hasStack()) {
            return slotAI.id;
         }
      }

      return -1;
   }

   private double getMagnitudeForBlockPosA(BlockPos blockPosHI) {
      double magnitudeAVW = Double.MAX_VALUE;

      for (Entity entityAA : mc.world
         .getOtherEntities(
            mc.player,
            new Box(blockPosHI).expand(64.0),
            entityAB -> entityAB instanceof PlayerEntity || entityAB instanceof WardenEntity
         )) {
         magnitudeAVW = Math.min(magnitudeAVW, Math.hypot(entityAA.getX() - blockPosHI.getX(), entityAA.getZ() - blockPosHI.getZ()));
      }

      return magnitudeAVW;
   }

   private boolean checkStateK() {
      for (ClientBossBar clientBossBarE : WardenBossBars.current().values()) {
         if (patternB.matcher(clientBossBarE.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").trim()).matches()) {
            return true;
         }
      }

      return false;
   }

   private boolean checkStateForItemStackE(ItemStack itemStackFL) {
      return this.checkStateForItemStackB(itemStackFL) || this.checkStateForItemStackA(itemStackFL) || this.checkStateForItemStackG(itemStackFL);
   }

   private boolean checkStateForBlockPosG(BlockPos blockPosHJ) {
      if (blockPosHJ == null) {
         return false;
      }

      double magnitudeAVX = this.packetOpen.isChecked() ? this.openDistance.getValue() : mc.player.getBlockInteractionRange() - 1.0;
      return mc.player.getEyePos().distanceTo(Vec3d.ofCenter(blockPosHJ)) <= magnitudeAVX;
   }

   @EventHandler
   public void onHudRender(DrawEvent event) {
      if (BotSessions.isBackground() || mc.player == null || valuesMode == null) return;
      var matrices = MatrixStackCompat.from(event.getDrawContext().getMatrices());
      Fonts.getSize(12, Fonts.Type.INTER_BOLD).drawCenteredString(matrices, "AutoWarden · " + getPatrolStatus(), window.getScaledWidth() / 2.0F, 38, 0xFFFFFFFF);
      Fonts.getSize(11).drawCenteredString(matrices, "Сундуки: " + countK + "/" + chestsPerRound.intValue(), window.getScaledWidth() / 2.0F, 49, 0xFFB6C5C0);
   }

   private boolean checkStateForItemStackF(ItemStack itemStackFM) {
      return !itemStackFM.isOf(Items.PHANTOM_MEMBRANE) && !itemStackFM.isOf(Items.ELYTRA)
         ? itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("снотворное")
            || itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("ассасина")
            || itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("святая")
            || itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("радиации")
            || itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("драконья")
            || itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("неизбежная")
            || itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("обледенения")
            || itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("световая")
            || itemStackFM.getName().getString().replaceAll("(?i)§[0-9a-fk-or]", "").toLowerCase().contains("палладина")
         : true;
   }

   private boolean checkStateForEnabled(boolean enabledFP, Predicate<Slot> predicateD) {
      if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler genericContainerScreenHandlerP) {
         WardenMovement.getInstance().pauseForTicks(1);
         boolean fastLoot = enabledFP && (this.valuesMode == ValuesMode.HUNT || this.valuesMode == ValuesMode.CHEST);
         if (fastLoot) {
            this.updateStateF();
            if (mc.player.getVelocity().horizontalLengthSquared() > 0.0025 || mc.player.age % 2 != 0) return false;
         }

         for (Slot slotAJ : genericContainerScreenHandlerP.slots) {
            if (slotAJ.id >= genericContainerScreenHandlerP.getRows() * 9 != enabledFP && slotAJ.hasStack() && predicateD.test(slotAJ)) {
               this.countD = 0;
               this.enabledG = true;
               if (fastLoot || this.uiReady()) {
                  WardenInventory.updateStateForSlot(slotAJ, 0, SlotActionType.QUICK_MOVE, false);
               }

               return false;
            }
         }

         return ++this.countD >= 3;
      } else {
         return true;
      }
   }

   private void statTick() {
      long timestampGU = System.currentTimeMillis();
      if (this.statTickAt != 0L && timestampGU - this.statTickAt < 5000L) {
         ru.recoin.common.util.warden.FarmStats.farming("AutoWarden", timestampGU);
      }

      this.statTickAt = timestampGU;

   }

   private static boolean armed(ItemStack itemStackFN) {
      return !itemStackFN.isEmpty() && (itemStackFN.isIn(ItemTags.SWORDS) || itemStackFN.isIn(ItemTags.AXES) || itemStackFN.getItem() instanceof TridentItem);
   }

   private Set<String> ourNicks() {
      Set<String> names = new HashSet<>();
      names.add(mc.getSession().getUsername().toLowerCase(Locale.ROOT));
      for (BotSession bot : BotSessions.sessions()) names.add(bot.getName().toLowerCase(Locale.ROOT));
      return names;
   }

   private static String weaponName(ItemStack itemStackFO) {
      if (itemStackFO.isIn(ItemTags.SWORDS)) {
         return "мечом";
      } else {
         return itemStackFO.isIn(ItemTags.AXES) ? "топором" : "трезубцем";
      }
   }

   private PlayerEntity findArmedThreat() {
      double magnitudeAVZ = this.playerFleeDistance.getValue();
      long timestampGV = mc.player.age;
      Vec3d vec3dJE = mc.player.getEntityPos();
      PlayerEntity playerEntityT = null;
      double magnitudeAWA = Double.MAX_VALUE;
      HashSet selectionM = new HashSet();
      Set selectionN = this.ourNicks();

      for (PlayerEntity playerEntityU : mc.world.getPlayers()) {
         if (playerEntityU != mc.player && playerEntityU.isAlive() && !playerEntityU.isSpectator()) {
            Vec3d vec3dJF = playerEntityU.getEntityPos();
            double magnitudeAWB = vec3dJF.distanceTo(vec3dJE);
            if (!(magnitudeAWB > magnitudeAVZ + 10.0) && !selectionN.contains(playerEntityU.getName().getString().toLowerCase(Locale.ROOT))) {
               UUID uUIDD = playerEntityU.getUuid();
               selectionM.add(uUIDD);
               double[] magnitudeArrayBW = this.playerTrack.get(uUIDD);
               double magnitudeAWC = 0.0;
               double magnitudeAWD = 0.0;
               if (magnitudeArrayBW != null && timestampGV > (long)magnitudeArrayBW[5] && timestampGV - (long)magnitudeArrayBW[5] <= 3L) {
                  double magnitudeAWE = timestampGV - magnitudeArrayBW[5];
                  double magnitudeAWF = vec3dJE.x - vec3dJF.x;
                  double magnitudeAWG = vec3dJE.z - vec3dJF.z;
                  double magnitudeAWH = Math.max(0.0001, Math.hypot(magnitudeAWF, magnitudeAWG));
                  double magnitudeAWI = ((vec3dJF.x - magnitudeArrayBW[0]) * magnitudeAWF + (vec3dJF.z - magnitudeArrayBW[1]) * magnitudeAWG)
                     / magnitudeAWH
                     / magnitudeAWE;
                  magnitudeAWC = magnitudeArrayBW[3] * 0.6
                     + (magnitudeArrayBW[2] - magnitudeAWB) / magnitudeAWE * 0.4;
                  magnitudeAWD = magnitudeArrayBW[4] * 0.6 + magnitudeAWI * 0.4;
               }

               this.playerTrack.put(uUIDD, new double[]{vec3dJF.x, vec3dJF.z, magnitudeAWB, magnitudeAWC, magnitudeAWD, timestampGV});
               if (!(magnitudeAWB > magnitudeAVZ) && armed(playerEntityU.getMainHandStack())) {
                  int countAKL = 0;
                  if (magnitudeAWB > 0.5) {
                     Vec3d vec3dJG = playerEntityU.getRotationVec(1F);
                     Vec3d vec3dJH = mc.player.getEyePos().subtract(playerEntityU.getEyePos()).normalize();
                     countAKL = vec3dJG.dotProduct(vec3dJH) > 0.94 ? 1 : 0;
                  }

                  if ((magnitudeAWC > 0.03 || magnitudeAWD > 0.05 || countAKL != 0) && magnitudeAWB < magnitudeAWA) {
                     magnitudeAWA = magnitudeAWB;
                     playerEntityT = playerEntityU;
                  }
               }
            }
         }
      }

      if (this.playerTrack.size() > selectionM.size()) {
         this.playerTrack.keySet().retainAll(selectionM);
      }

      return playerEntityT;
   }

   private boolean pvpActive() {
      for (ClientBossBar clientBossBarF : WardenBossBars.current().values()) {
         if (WardenText.combatActive(clientBossBarF.getName().getString())) {
            return true;
         }
      }

      return false;
   }

   private boolean armedPlayerTick() {
      boolean enabledFQ = this.fleePlayers.isChecked();
      boolean enabledFR = this.relogWithLoot.isChecked();
      if ((enabledFQ || enabledFR) && this.checkStateForBlockPosE(mc.player.getBlockPos())) {
         long timestampGW = System.currentTimeMillis();
         PlayerEntity playerEntityV = this.findArmedThreat();
         if (playerEntityV != null) {
            this.armedThreat = playerEntityV;
            this.threatUntil = timestampGW + 3000L;
         } else if (this.armedThreat != null
            && (
               timestampGW > this.threatUntil
                  || this.armedThreat.isRemoved()
                  || this.armedThreat.distanceTo(mc.player) > this.playerFleeDistance.getValue() + 6.0
                  || !armed(this.armedThreat.getMainHandStack())
            )) {
            this.armedThreat = null;
         }

         PlayerEntity playerEntityW = this.armedThreat;
         if (playerEntityW == null) {
            if (this.playerFleeing) {
               this.playerFleeing = false;
               this.enabledC = false;
            }

            return false;
         } else {
            if (enabledFR && this.lootSinceDeposit && System.currentTimeMillis() - this.lootEscapeAt < 20000L) {
               return false;
            }

            if (enabledFR && this.lootSinceDeposit && !this.pvpActive()) {
               long timestampGX = (long)this.relogDelay.getValue() * 1000L;
               String textYM = playerEntityW.getName().getString();
               String textYN = weaponName(playerEntityW.getMainHandStack());
               if (!this.lootEscape.isSelected("Выйти из игры")) {
                  if (mc.currentScreen instanceof HandledScreen) {
                     mc.player.closeHandledScreen();
                  }

                  this.updateStateF();
                  int countAKM = this.getCountB();
                  int countAKN = this.baseAnarchy();
                  if (this.lootEscape.isSelected("Сразу на основу") && countAKN > 0 && countAKM > 0 && countAKN != countAKM) {
                     WardenMessages.updateStateForTextE(
                        "&c" + textYM + "&r идёт к боту с " + textYN + ", PvP нет — ухожу с лутом на основу (анархия &7" + countAKN + "&r)."
                     );
                     this.updateStateForText("home", countAKN, AutoWarden.ValuesMode.DEPOSIT);
                     this.lootEscapeAt = System.currentTimeMillis();
                  } else {
                     this.hubAnarchy = countAKN > 0 ? countAKN : countAKM;
                     this.hubWait = this.lootEscape.isSelected("В /hub") ? timestampGX : 3000L;
                     this.hubSince = System.currentTimeMillis();
                     this.hubPending = true;
                     WardenMessages.updateStateForTextE(
                        "&c"
                           + textYM
                           + "&r идёт к боту с "
                           + textYN
                           + ", PvP нет — ухожу с лутом в /hub"
                           + (this.hubWait > 3000L ? ", вернусь через &7" + timestampGX / 1000L + "&r сек" : "")
                           + " и сдам на основе."
                     );
                     this.sendCommand("hub");
                  }

                  this.playerFleeing = false;
                  this.armedThreat = null;
                  return true;
               }

               if (WardenReconnect.leave(this, timestampGX, moduleAZ -> {
                  if (moduleAZ instanceof AutoWarden autoWarden) {
                     autoWarden.afterRelog();
                  }
               })) {
                  WardenMessages.updateStateForTextE(
                     "&c" + textYM + "&r идёт к боту с " + textYN + ", PvP нет — выхожу с лутом, вернусь через &7" + timestampGX / 1000L + "&r сек."
                  );
                  this.relogging = true;
                  this.relogAt = System.currentTimeMillis();
                  this.updateStateF();
                  return true;
               }
            }

            if (!enabledFQ) {
               return false;
            }

            if (mc.currentScreen instanceof HandledScreen) {
               mc.player.closeHandledScreen();
            }

            if (timestampGW - this.lastPlayerFleeGo >= 1000L) {
               this.lastPlayerFleeGo = timestampGW;
               BlockPos blockPosHK = this.fleeTarget(playerEntityW.getEntityPos(), 20.0);
               if (blockPosHK != null) {
                  if (!this.playerFleeing) {
                     WardenMessages.updateStateForTextE(
                        "&c" + playerEntityW.getName().getString() + "&r идёт к боту с " + weaponName(playerEntityW.getMainHandStack()) + " — ухожу."
                     );
                  }

                  this.updateStateF();
                  WardenMessages.updateStateForText("#go " + blockPosHK.getX() + " " + blockPosHK.getY() + " " + blockPosHK.getZ());
               }
            }

            this.playerFleeing = true;
            return true;
         }
      } else {
         if (this.playerFleeing) {
            this.playerFleeing = false;
            this.enabledC = false;
         }

         this.armedThreat = null;
         return false;
      }
   }

   private BlockPos fleeTarget(Vec3d vec3dJI, double magnitudeAWJ) {
      Vec3d vec3dJJ = mc.player.getEntityPos();
      BlockPos blockPosHL = null;
      double magnitudeAWK = -1.0;

      for (int countAKO = 0; countAKO < 16; countAKO++) {
         double magnitudeAWL = countAKO * Math.PI / 8.0;
         int countAKP = MathHelper.clamp(MathHelper.floor(vec3dJJ.x + Math.cos(magnitudeAWL) * magnitudeAWJ), -2051, -1937);
         int countAKQ = MathHelper.clamp(MathHelper.floor(vec3dJJ.z + Math.sin(magnitudeAWL) * magnitudeAWJ), -2060, -1945);
         if (mc.world.getChunkManager().isChunkLoaded(countAKP >> 4, countAKQ >> 4)) {
            BlockPos floor = this.arenaFloor(countAKP, countAKQ);
            if (floor == null) continue;
            double magnitudeAWM = Math.hypot(countAKP + 0.5 - vec3dJI.x, countAKQ + 0.5 - vec3dJI.z);
            if (magnitudeAWM > magnitudeAWK) {
               magnitudeAWK = magnitudeAWM;
               blockPosHL = floor;
            }
         }
      }

      return blockPosHL;
   }

   private BlockPos arenaFloor(int x, int z) {
      int originY = mc.player.getBlockY();
      for (int dy = 0; dy <= 3; dy++) {
         for (int y : new int[]{originY - dy, originY + dy}) {
            if (y < WardenArea.MIN_Y || y > WardenArea.MAX_Y) continue;
            for (int dx = -1; dx <= 1; dx++) {
               for (int dz = -1; dz <= 1; dz++) {
                  BlockPos candidate = new BlockPos(x + dx, y, z + dz);
                  if (WardenSafeNavigator.canStand(candidate) && !this.checkStateForBlockPosC(candidate)
                        && !this.checkStateForBlockPosC(candidate.down())) return candidate;
               }
            }
         }
      }
      return null;
   }

   public void afterRelog() {
      if (mc.player != null) {
         WardenMessages.updateStateForTextE("Вернулся после выхода с лутом — несу лут на базу.");
         if (this.valuesMode != AutoWarden.ValuesMode.DEPOSIT && this.valuesModeA != AutoWarden.ValuesMode.DEPOSIT) {
            this.updateStateForText(
               "home", this.separateMode() ? Math.max(0, WardenProfiles.mainAnarchy()) : 0, AutoWarden.ValuesMode.DEPOSIT
            );
         }
      }
   }

   private boolean fleeFromWarden() {
      if (!this.fleeSetting.isChecked()) {
         return false;
      }

      long timestampGY = System.currentTimeMillis();
      WardenEntity wardenEntityA = null;
      double magnitudeAWN = Double.MAX_VALUE;

      for (WardenEntity wardenEntityB : mc.world
         .getEntitiesByClass(WardenEntity.class, mc.player.getBoundingBox().expand(36.0), LivingEntity::isAlive)) {
         double magnitudeAWO = wardenEntityB.squaredDistanceTo(mc.player);
         if (magnitudeAWO < magnitudeAWN) {
            magnitudeAWN = magnitudeAWO;
            wardenEntityA = wardenEntityB;
         }
      }

      boolean enabledFS = this.fleeing && timestampGY < this.fleeUntil;
      double magnitudeAWP = this.hiding ? Math.min(this.fleeDistance.getValue(), 10.0) : this.fleeDistance.getValue();
      if (wardenEntityA != null
         && !(
            Math.sqrt(magnitudeAWN)
               > Math.max(magnitudeAWP, enabledFS ? (this.hiding ? 14.0 : 24.0) : 0.0)
         )) {
         if (mc.currentScreen instanceof HandledScreen) {
            mc.player.closeHandledScreen();
         }

         if (timestampGY - this.lastFleeGo >= 1500L) {
            this.lastFleeGo = timestampGY;
            Vec3d vec3dJK = mc.player.getEntityPos();
            BlockPos blockPosHM = null;
            double magnitudeAWQ = -1.0;

            for (int countAKR = 0; countAKR < 16; countAKR++) {
               double magnitudeAWR = countAKR * 3.141592653589793 / 8.0;
               int countAKS = MathHelper.clamp(MathHelper.floor(vec3dJK.x + Math.cos(magnitudeAWR) * 28.0), -2051, -1937);
               int countAKT = MathHelper.clamp(MathHelper.floor(vec3dJK.z + Math.sin(magnitudeAWR) * 28.0), -2060, -1945);
               if (mc.world.getChunkManager().isChunkLoaded(countAKS >> 4, countAKT >> 4)) {
                  double magnitudeAWS = Math.hypot(countAKS + 0.5 - wardenEntityA.getX(), countAKT + 0.5 - wardenEntityA.getZ());
                  if (magnitudeAWS > magnitudeAWQ) {
                     BlockPos floor = this.arenaFloor(countAKS, countAKT);
                     if (floor == null) continue;
                     magnitudeAWQ = magnitudeAWS;
                     blockPosHM = floor;
                  }
               }
            }

            if (blockPosHM != null) {
               if (!this.fleeing) {
                  WardenMessages.updateStateForTextE("Варден рядом — убегаю.");
               }

               this.updateStateF();
               WardenMessages.updateStateForText("#go " + blockPosHM.getX() + " " + blockPosHM.getY() + " " + blockPosHM.getZ());
            }
         }

         this.fleeing = true;
         this.fleeUntil = timestampGY + 4000L;
         return true;
      } else {
         if (this.fleeing && !enabledFS) {
            this.fleeing = false;
            this.enabledC = false;
         }

         return enabledFS;
      }
   }

   private BlockPos getBlockPosForBlockPos(BlockPos blockPosHN) {
      return new BlockPos(MathHelper.clamp(blockPosHN.getX(), WardenArea.MIN_X + 1, WardenArea.MAX_X - 1), blockPosHN.getY(),
            MathHelper.clamp(blockPosHN.getZ(), WardenArea.MIN_Z + 1, WardenArea.MAX_Z - 1));
   }

   private int getCountC() { return workAnarchy(); }

   private void updateStateG() {
      if ((this.valuesMode == AutoWarden.ValuesMode.HUNT || this.valuesMode == AutoWarden.ValuesMode.CHEST)
         && !WardenNavigation.active(BotSessions.contextSession())
         && !(mc.currentScreen instanceof HandledScreen)
         && !(mc.player.getVelocity().horizontalLengthSquared() < 0.004)) {
         if (System.currentTimeMillis() - this.timestampC > this.timestampD) {
            this.timestampC = System.currentTimeMillis();
            this.timestampD = (long)WardenRandom.randomFloat(900.0F, 1800F);
            this.magnitudeB = WardenRandom.randomFloat(2F, 4F);
            this.magnitude = WardenRandom.randomFloat(-3F, 3.0F);
            this.magnitudeA = WardenRandom.randomFloat(-2F, 3.0F);
         }

         float magnitudeAWT = (float)Math.toDegrees(Math.atan2(-mc.player.getVelocity().x, mc.player.getVelocity().z)) + this.magnitude;
         float magnitudeAWU = (float)(
            (
                  Math.sin(mc.player.age * 0.11F) * 0.6
                     + Math.sin(mc.player.age * 0.27F + 1.4F)
                        * 0.4
               )
               * 0.8
         );
         WardenRotation.getInstance()
            .updateStateForRotationC(
               new LookAngle(magnitudeAWT + magnitudeAWU, this.magnitudeA + magnitudeAWU / 3.0F),
               new TurnSpeed(this.magnitudeB, this.magnitudeB * 0.6F, 30F, 30F),
               0L,
               ReturnMode.EMPTY
            );
      }
   }

   private boolean checkStateL() {
      if (this.enabledE || mc.player.isUsingItem() || mc.player.isDead()
            || !mc.player.currentScreenHandler.getCursorStack().isEmpty()
            || mc.player.getMainHandStack().isEmpty()) return false;
      int emptyHotbar = WardenInventory.getCountForCountA(0, 8);
      if (emptyHotbar >= 0) {
         WardenInventory.updateStateForCountH(emptyHotbar, false);
         return false;
      }
      int emptyInventory = WardenInventory.getCountForCountA(9, 35);
      if (emptyInventory >= 0) {
         WardenInventory.updateStateForCountF(WardenInventory.getCountForCount(emptyInventory),
               WardenInventory.getCount(), SlotActionType.SWAP, false);
      } else {
         ItemStack held = mc.player.getMainHandStack();
         int selected = WardenInventory.getCount();
         for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (slot == selected || !ItemStack.areItemsAndComponentsEqual(held, stack)
                  || held.getCount() + stack.getCount() > stack.getMaxCount()) continue;
            WardenInventory.updateStateForCountF(WardenInventory.getCountForCount(selected), 0, SlotActionType.PICKUP, false);
            WardenInventory.updateStateForCountF(WardenInventory.getCountForCount(slot), 0, SlotActionType.PICKUP, false);
            if (!mc.player.currentScreenHandler.getCursorStack().isEmpty()) {
               WardenInventory.updateStateForCountF(WardenInventory.getCountForCount(selected), 0, SlotActionType.PICKUP, false);
            }
            break;
         }
      }
      return false;
   }

   private void autoRespawn() {
      boolean enabledFT = mc.currentScreen instanceof DeathScreen;
      if (mc.player != null && (enabledFT || mc.player.isDead())) {
         long timestampGZ = System.currentTimeMillis();
         if (timestampGZ - this.lastRespawnAt >= 1000L) {
            this.lastRespawnAt = timestampGZ;
            mc.player.requestRespawn();
            if (enabledFT) {
               mc.setScreen(null);
            }
         }
      }
   }

   private void updateStateH() {
      this.enabledF = false;
      this.updateStateE();
      WardenMovement.getInstance().pauseForTicks(-1);
      this.updateStateF();
      this.elements.clear();
      this.countedChests.clear();
this.resetPatrol();
      this.tempSkip.clear();
      this.hiding = false;
      this.hideSpot = null;
      this.farSince = 0L;
      this.ignoreLookUntil = System.currentTimeMillis() + 4000L;
      this.autoRespawn();
      this.updateStateForText("home", this.baseAnarchy(), AutoWarden.ValuesMode.DEPOSIT);
   }

   private boolean checkStateForItemStackG(ItemStack stack) {
      return useSpeed.isValue() && checkStateForItemStack(stack, StatusEffects.SPEED);
   }

   private BlockPos getBlockPosForBlockPosA(BlockPos blockPosHO) {
      BlockPos blockPosHP = null;
      double magnitudeAWV = Double.MAX_VALUE;
      HashSet selectionO = this.badStands.get(blockPosHO);

      for (int countAKU = 0; countAKU < 2 && blockPosHP == null; countAKU++) {
         for (int countAKV = -1; countAKV <= 1; countAKV++) {
            for (int countAKW = -1; countAKW <= 1; countAKW++) {
               for (int countAKX = -1; countAKX <= 1; countAKX++) {
                  if (countAKV != 0 || countAKW != 0) {
                     BlockPos blockPosHQ = blockPosHO.add(countAKV, countAKX, countAKW);
                     if (this.checkStateForBlockPos(blockPosHQ)
                        && WardenSafeNavigator.canStand(blockPosHQ)
                        && (selectionO == null || !selectionO.contains(blockPosHQ))
                        && !this.standCutOff(blockPosHQ)
                        && (countAKU == 1 || this.seesChest(Vec3d.ofBottomCenter(blockPosHQ).add(0.0, 1.62, 0.0), blockPosHO))) {
                        double magnitudeAWW = mc.player.squaredDistanceTo(Vec3d.ofBottomCenter(blockPosHQ));
                        if (magnitudeAWW < magnitudeAWV) {
                           magnitudeAWV = magnitudeAWW;
                           blockPosHP = blockPosHQ;
                        }
                     }
                  }
               }
            }
         }
      }

      if (blockPosHP == null) {
         BlockPos above = blockPosHO.up();
         if (this.checkStateForBlockPos(above) && (selectionO == null || !selectionO.contains(above))
               && WardenSafeNavigator.canStand(above)
               && !this.standCutOff(above) && this.seesChest(Vec3d.ofBottomCenter(above).add(0.0, 1.62, 0.0), blockPosHO)) {
            blockPosHP = above;
         }
      }
      return blockPosHP;
   }

   private boolean seesChest(Vec3d vec3dJL, BlockPos blockPosHR) {
      return this.visibleChestPoint(vec3dJL, blockPosHR) != null;
   }

   private boolean checkStateM() {
      int countAKY = 0;

      for (int countAKZ = 0; countAKZ < 36; countAKZ++) {
         if (!mc.player.getInventory().getStack(countAKZ).isEmpty()) {
            if (this.checkStateForItemStackB(mc.player.getInventory().getStack(countAKZ))) {
               countAKY += mc.player.getInventory().getStack(countAKZ).getCount();
            } else if (!this.checkStateForItemStackE(mc.player.getInventory().getStack(countAKZ))) {
               return true;
            }
         }
      }

      return countAKY > 1;
   }

   private boolean checkStateForPlayerEntity(PlayerEntity playerEntityX) {
      for (EquipmentSlot equipmentSlotB : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         if (!playerEntityX.getEquippedStack(equipmentSlotB).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   private boolean checkStateN() {
      enabledE = false;
      if (mc.currentScreen instanceof HandledScreen) {
         updateStateE();
         return false;
      }
      boolean farming = valuesMode == ValuesMode.HUNT || valuesMode == ValuesMode.CHEST;
      boolean spawnBuff = valuesMode == ValuesMode.WARP && valuesModeA == ValuesMode.HUNT && workAnarchy() > 0
            && getCountB() == workAnarchy() && (count > 0 || !enabledA);
      boolean canDrink = spawnBuff || WardenProfiles.allowsPotions(getCountB(), onArena(), farming);
      long invisibilityLeft = spawnBuff ? 30000L : 240000L;
      long speedLeft = spawnBuff ? 30000L : 50000L;
      if (mc.player.isUsingItem()
            && ((!canDrink || !useInvisibility.isChecked()) && checkStateForItemStack(mc.player.getActiveItem(), StatusEffects.INVISIBILITY)
                || (!canDrink || !useSpeed.isValue()) && checkStateForItemStack(mc.player.getActiveItem(), StatusEffects.SPEED))) {
         mc.interactionManager.stopUsingItem(mc.player);
         updateStateE();
      }
      if (canDrink && useInvisibility.isChecked() && getTimestamp() <= invisibilityLeft
            && WardenInventory.getCountForPredicate(this::checkStateForItemStackA) != -1) {
         return checkStateForPredicate(this::checkStateForItemStackA, 90.0F);
      }
      if (canDrink && useSpeed.isValue() && getTimestampA() <= speedLeft
            && WardenInventory.getCountForPredicate(this::checkStateForItemStackG) != -1) {
         return checkStateForPredicate(this::checkStateForItemStackG, 90.0F);
      }
      if (!farming && mc.player.getHungerManager().getFoodLevel() < 19
            && WardenInventory.getCountForPredicate(this::checkStateForItemStackB) != -1) {
         return checkStateForPredicate(this::checkStateForItemStackB, -90.0F);
      }
      updateStateE();
      return false;
   }

   public static final class ChestEspEntry {
      public final BlockPos pos;
      public final Box box;
      public final int timer;

      public ChestEspEntry(BlockPos blockPosHS, int countALA) {
         this.pos = blockPosHS;
         this.box = new Box(blockPosHS);
         this.timer = countALA;
      }
   }

   public enum ValuesMode {
      SUPPLY,
      BUFF,
      WARP,
      HUNT,
      CHEST,
      ARENA,
      DEPOSIT;
   }

   public static final class WorldProbe implements WardenReachMap.Probe {
      private final World world;
      private final Mutable pos = new Mutable();

      public WorldProbe(World worldA) {
         this.world = worldA;
      }

      @Override
      public boolean loaded(int countALB, int countALC) {
         return this.world.isChunkLoaded(countALB >> 4, countALC >> 4);
      }

      @Override
      public boolean open(int countALD, int countALE, int countALF) {
         BlockState blockStateAF = this.world.getBlockState(this.pos.set(countALD, countALE, countALF));
         if (!blockStateAF.isAir() && blockStateAF.getFluidState().isEmpty()) {
            Block blockJ = blockStateAF.getBlock();
            return !(blockJ instanceof DoorBlock)
                  && !(blockJ instanceof TrapdoorBlock)
                  && !(blockJ instanceof FenceGateBlock)
                  && !blockStateAF.isIn(BlockTags.CLIMBABLE)
               ? blockStateAF.getCollisionShape(this.world, this.pos).isEmpty()
               : true;
         } else {
            return true;
         }
      }

      @Override
      public boolean solid(int countALG, int countALH, int countALI) {
         BlockState blockStateAG = this.world.getBlockState(this.pos.set(countALG, countALH, countALI));
         return !blockStateAG.isAir() && !blockStateAG.getCollisionShape(this.world, this.pos).isEmpty();
      }

      @Override
      public boolean fluid(int countALJ, int countALK, int countALL) {
         return !this.world.getBlockState(this.pos.set(countALJ, countALK, countALL)).getFluidState().isEmpty();
      }

      @Override
      public boolean climb(int countALM, int countALN, int countALO) {
         return this.world.getBlockState(this.pos.set(countALM, countALN, countALO)).isIn(BlockTags.CLIMBABLE);
      }
   }

   private void resetPatrol() {
      this.openCounts.clear();
      this.patrolChest = null;
      this.patrolSwitchAt = 0L;
      this.patrolCandidates = List.of();
      this.chestCircuit.clear();
      this.roamingChest = null;
      this.patrolDetail = "Поиск сундука";
   }

   private long remainingMs(BlockPos pos) {
      if (pos == null) return -1L;
      int seconds = this.getCountForBlockPos(pos);
      return seconds < 0 ? -1L : seconds * 1000L;
   }

   private boolean wardenNearChest(BlockPos pos) {
      return !mc.world.getEntitiesByClass(WardenEntity.class, new Box(pos).expand(5.0), LivingEntity::isAlive).isEmpty();
   }

   private boolean playerNearChest(BlockPos pos, double range, boolean armoredOnly) {
      Vec3d center = Vec3d.ofCenter(pos);
      for (PlayerEntity player : mc.world.getPlayers()) {
         if (player != mc.player && player.getEntityPos().squaredDistanceTo(center) < range * range
               && (!armoredOnly || this.checkStateForPlayerEntity(player))) {
            return true;
         }
      }
      return false;
   }

   private List<BlockPos> patrolChests() {
      List<BlockPos> chests = new ArrayList<>();
      long now = System.currentTimeMillis();
      int minX = WardenArea.MIN_X >> 4;
      int maxX = WardenArea.MAX_X >> 4;
      int minZ = WardenArea.MIN_Z >> 4;
      int maxZ = WardenArea.MAX_Z >> 4;
      for (int chunkX = minX; chunkX <= maxX; chunkX++) {
         for (int chunkZ = minZ; chunkZ <= maxZ; chunkZ++) {
            if (!mc.world.isChunkLoaded(chunkX, chunkZ)) continue;
            for (BlockEntity blockEntity : this.chestsIn(chunkX, chunkZ)) {
               if (!(blockEntity instanceof ChestBlockEntity)) continue;
               BlockPos pos = blockEntity.getPos().toImmutable();
               if (!WardenArea.containsChest(pos.getX(), pos.getY(), pos.getZ())
                     || !WardenArea.containsPatrol(pos.getX(), pos.getZ())
                     || this.ignoredChest(pos) || this.trialChest(pos) || this.isUnreachable(pos)) continue;
               Long skipUntil = this.tempSkip.get(pos);
               if (skipUntil != null) {
                  if (skipUntil > now) continue;
                  this.tempSkip.remove(pos);
               }
               if (this.remainingMs(pos) > 6000L) this.openCounts.remove(pos);
               chests.add(pos);
            }
         }
      }
      return chests;
   }

   private long minCooldown(List<BlockPos> chests) {
      long min = Long.MAX_VALUE;
      for (BlockPos chest : chests) {
         long remaining = this.remainingMs(chest);
         if (remaining > 0L && remaining < min) min = remaining;
      }
      return min;
   }

   private boolean longerCooldown(BlockPos chest, long min) {
      long remaining = this.remainingMs(chest);
      return remaining > 0L && min != Long.MAX_VALUE && remaining > min + 1000L;
   }

   private BlockPos patrolNearest(List<BlockPos> chests) {
      long minCooldown = this.minCooldown(chests);
      BlockPos best = null;
      int bestTier = 99;
      double bestSq = Double.MAX_VALUE;
      for (BlockPos chest : chests) {
         double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(chest));
         boolean inReach = distSq <= 20.0 && this.getVec3dForBlockPos(chest) != null;
         if (this.playerNearChest(chest, Math.sqrt(20.0), true)
               || !inReach && this.getBlockPosForBlockPosA(chest) == null) continue;
         long remaining = this.remainingMs(chest);
         if (this.longerCooldown(chest, minCooldown)) continue;
         if (this.wardenNearChest(chest) && !(remaining < 0L && distSq <= 16.0)) continue;
         if (remaining < 0L && this.openCounts.getOrDefault(chest, 0) >= 3) continue;
         int tier = -1;
         if (remaining < 0L && distSq <= 25.0) tier = 0;
         else if (remaining >= 0L && remaining <= 5000L && distSq <= 144.0) tier = 1;
         else if (remaining < 0L && distSq <= 144.0) tier = 2;
         else if (remaining >= 0L && remaining <= 15000L && distSq <= 625.0) tier = 3;
         else if (remaining < 0L) tier = 4;
         if (tier < 0) continue;
         double up = Vec3d.ofCenter(chest).y - mc.player.getEyeY();
         double dx = chest.getX() + 0.5 - mc.player.getX();
         double dz = chest.getZ() + 0.5 - mc.player.getZ();
         double weightedSq = dx * dx + dz * dz + (up > 0.0 ? 2 : 1) * up * up;
         if (tier < bestTier || tier == bestTier && weightedSq < bestSq) {
            bestTier = tier;
            bestSq = weightedSq;
            best = chest;
         }
      }
      return best;
   }

   private BlockPos patrolBest(List<BlockPos> chests) {
      BlockPos best = null;
      long bestMs = 45000L;
      for (BlockPos chest : chests) {
         long remaining = this.remainingMs(chest);
         if (remaining >= 0L && remaining < bestMs && !this.wardenNearChest(chest)
               && !this.playerNearChest(chest, Math.sqrt(20.0), true) && this.getBlockPosForBlockPosA(chest) != null) {
            bestMs = remaining;
            best = chest;
         }
      }
      return best;
   }

   private BlockPos orbitSpot(BlockPos chest) {
      double angle = mc.player.age / 40 * 2.4;
      int x = WardenArea.clampPatrolX(chest.getX() + (int)(Math.cos(angle) * 10.0));
      int z = WardenArea.clampPatrolZ(chest.getZ() + (int)(Math.sin(angle) * 10.0));
      for (int dy = 0; dy <= 3; dy++) {
         BlockPos above = new BlockPos(x, chest.getY() + dy, z);
         if (this.checkStateForBlockPos(above)) return above;
         BlockPos below = new BlockPos(x, chest.getY() - dy, z);
         if (this.checkStateForBlockPos(below)) return below;
      }
      return this.getBlockPosForBlockPosA(chest);
   }

   private void patrolTick() {
      long now = System.currentTimeMillis();
      if (mc.player.age % 5 == 0 || this.patrolCandidates.isEmpty()) {
         List<BlockPos> chests = this.patrolChests();
         this.patrolCandidates = chests;
         BlockPos pick = this.patrolNearest(chests);
         if (pick == null) pick = this.patrolBest(chests);
         boolean stay = pick != null && this.patrolChest != null && !pick.equals(this.patrolChest)
               && this.remainingMs(this.patrolChest) > 25000L;
         if (!stay) this.patrolSwitchAt = now;
         if (!stay || now - this.patrolSwitchAt > 1000L) {
            if (pick == null || !pick.equals(this.patrolChest)) this.countB = 0;
            this.patrolChest = pick;
         }
      }

      BlockPos target = this.patrolChest;
      if (target == null) {
         this.patrolCenter();
         return;
      }
      this.roamingChest = null;

      long remaining = this.remainingMs(target);
      this.patrolDetail = remaining > 0L ? "К сундуку · КД " + (remaining + 999L) / 1000L + "с" : "Открытие сундука";

      if (this.goalDeadEnd()) {
         this.forgetDeadEnd();
         this.tempSkip.put(target, now + 30000L);
         this.patrolChest = null;
         this.updateStateF();
         return;
      }

      BlockPos stand = this.getBlockPosForBlockPosA(target);
      if (remaining > 1000L && this.playerNearChest(target, 7.0, false)) {
         if (stand != null) {
            if (mc.player.squaredDistanceTo(Vec3d.ofCenter(stand)) > 2.0) this.updateStateForBlockPosA(stand);
            else this.updateStateF();
         }
         return;
      }

      if (remaining > 6000L) {
         this.updateStateForBlockPosA(this.orbitSpot(target));
         return;
      }

      double distSq = mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(target));
      if (distSq <= 20.0 && this.getVec3dForBlockPos(target) != null) {
         this.updateStateF();
         this.blockPos = target;
         boolean cooling = remaining > 0L;
         if (this.openCounts.getOrDefault(target, 0) >= (cooling ? 1 : 3)) {
            if (cooling) {
               this.aimChest(target);
               this.patrolDetail = "Жду открытия · " + (remaining + 999L) / 1000L + "с";
            } else if (now - this.lastOpenClick > 1500L) {
               this.patrolDetail = "Сундук не открылся";
               this.tempSkip.put(target, now + 15000L);
               this.openCounts.remove(target);
               this.patrolChest = null;
            }
            return;
         }
         this.patrolDetail = "Открываю сундук";
         if (this.clickChest(target, now, cooling ? 300L : 50L)) this.openCounts.merge(target, 1, Integer::sum);
         return;
      }

      this.updateStateForBlockPosA(stand != null ? stand : target);
   }

   private void aimChest(BlockPos pos) {
      Vec3d point = this.getVec3dForBlockPos(pos);
      if (point == null) point = Vec3d.ofCenter(pos);
      WardenRotation.getInstance().updateStateForRotation(
            WardenAngles.getRotationForVec3d(point.subtract(mc.player.getEyePos())),
            new TurnSpeed(40F, 40F, 30F, 30F), 300L);
   }

   private boolean clickChest(BlockPos pos, long now, long rate) {
      Vec3d point = this.getVec3dForBlockPos(pos);
      if (point == null) return false;
      this.aimChest(pos);
      if (now - this.lastOpenClick < Math.max(rate, this.openDelay)) return false;
      LookAngle need = WardenAngles.getRotationForVec3d(point.subtract(mc.player.getEyePos()));
      if (Math.abs(MathHelper.wrapDegrees(need.yaw() - mc.player.getYaw())) > 25F
            || Math.abs(need.pitch() - mc.player.getPitch()) > 25F) return false;
      BlockHitResult hit = mc.world.raycast(new RaycastContext(mc.player.getEyePos(), point, ShapeType.COLLIDER, FluidHandling.NONE, mc.player));
      if (!this.checkStateForBlockPosF(hit.getBlockPos(), pos)) hit = new BlockHitResult(point, Direction.UP, pos, false);
      if (mc.player.isSneaking()) mc.player.setSneaking(false);
      mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      mc.player.swingHand(Hand.MAIN_HAND);
      this.chestClicks++;
      this.lastOpenClick = now;
      this.openDelay = (long)WardenRandom.randomFloat(110F, 170F);
      return true;
   }

   private void patrolCenter() {
      if (mc.player.age % 10 != 0) return;
      long now = System.currentTimeMillis();
      Map<BlockPos, BlockPos> stands = new LinkedHashMap<>();
      long minCooldown = this.minCooldown(this.patrolCandidates);
      for (BlockPos chest : this.patrolCandidates) {
         if (this.longerCooldown(chest, minCooldown) || this.wardenNearChest(chest) || this.playerNearChest(chest, Math.sqrt(20.0), true)) continue;
         BlockPos stand = this.getBlockPosForBlockPosA(chest);
         if (stand != null) stands.put(chest, stand);
      }
      if (this.roamingChest != null) {
         BlockPos stand = stands.get(this.roamingChest);
         double distance = stand == null ? Double.MAX_VALUE
               : mc.player.squaredDistanceTo(Vec3d.ofBottomCenter(stand));
         if (distance + 0.75 < this.roamingDistance) {
            this.roamingDistance = distance;
            this.roamingProgressAt = now;
         }
         if (stand == null || this.goalDeadEnd() || now - this.roamingProgressAt > 4000L) {
            this.chestCircuit.defer(this.roamingChest, now);
            this.roamingChest = null;
            this.forgetDeadEnd();
            this.updateStateF();
         } else if (distance <= 4.0) {
            this.chestCircuit.visit(this.roamingChest, now);
            this.roamingChest = null;
            this.updateStateF();
         }
      }
      List<WardenChestCircuit.Candidate<BlockPos>> candidates = new ArrayList<>();
      for (Entry<BlockPos, BlockPos> entry : stands.entrySet()) {
         double distance = mc.player.squaredDistanceTo(Vec3d.ofBottomCenter(entry.getValue()));
         if (distance <= 4.0) {
            this.chestCircuit.visit(entry.getKey(), now);
            continue;
         }
         candidates.add(new WardenChestCircuit.Candidate<>(entry.getKey(), this.remainingMs(entry.getKey()), distance));
      }
      if (this.roamingChest == null) {
         this.roamingChest = this.chestCircuit.choose(candidates, now);
         this.roamingDistance = Double.MAX_VALUE;
         this.roamingProgressAt = now;
      }
      if (this.roamingChest != null) {
         this.patrolDetail = "Обход сундуков · " + stands.size() + " целей";
         this.updateStateForBlockPosA(stands.get(this.roamingChest));
         return;
      }
      BlockPos destination = null;
      if (!stands.isEmpty() && candidates.isEmpty()) destination = this.orbitSpot(stands.keySet().iterator().next());
      if (destination == null) {
         int originY = MathHelper.clamp(mc.player.getBlockY(), WardenArea.MIN_Y, WardenArea.MAX_Y);
         for (int dy = 0; dy <= 12 && destination == null; dy++) {
            for (int radius = 0; radius <= 8 && destination == null; radius++) {
               for (int dx = -radius; dx <= radius && destination == null; dx++) {
                  for (int dz = -radius; dz <= radius; dz++) {
                     if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                     BlockPos candidate = new BlockPos(WardenArea.CENTER_X + dx, originY - dy, WardenArea.CENTER_Z + dz);
                     if (candidate.getY() < WardenArea.MIN_Y || !mc.world.isChunkLoaded(candidate.getX() >> 4, candidate.getZ() >> 4)) continue;
                     if (WardenSafeNavigator.canStand(candidate) && !this.wardenNearChest(candidate)
                           && !this.playerNearChest(candidate, Math.sqrt(20.0), true)) {
                        destination = candidate;
                        break;
                     }
                  }
               }
            }
         }
      }
      if (destination == null || mc.player.squaredDistanceTo(Vec3d.ofBottomCenter(destination)) <= 4.0) {
         this.patrolDetail = stands.isEmpty() ? "Нет безопасного подхода к сундукам" : "Повторный поиск прохода";
         this.updateStateF();
         return;
      }
      this.patrolDetail = "Возврат к сундукам в центре";
      this.updateStateForBlockPosA(destination);
   }
   private boolean hopperChest(BlockPos pos) {
      BlockState state = mc.world.getBlockState(pos);
      if (!state.contains(ChestBlock.CHEST_TYPE)) return false;
      if (mc.world.getBlockState(pos.down()).isOf(Blocks.HOPPER)) return true;
      if (state.get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE) return false;
      for (Direction direction : Type.HORIZONTAL) {
         BlockPos partner = pos.offset(direction);
         BlockState other = mc.world.getBlockState(partner);
         if (other.isOf(state.getBlock()) && other.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE
               && other.get(ChestBlock.CHEST_TYPE) != state.get(ChestBlock.CHEST_TYPE)
               && other.get(ChestBlock.FACING) == state.get(ChestBlock.FACING)
               && mc.world.getBlockState(partner.down()).isOf(Blocks.HOPPER)) {
            return true;
         }
      }
      return false;
   }

   private boolean sameChest(BlockPos first, BlockPos second) {
      if (first == null || second == null) return false;
      if (first.equals(second)) return true;
      if (first.getManhattanDistance(second) != 1 || !this.chestBlockAt(first) || !this.chestBlockAt(second)) return false;
      BlockState a = mc.world.getBlockState(first);
      BlockState b = mc.world.getBlockState(second);
      return a.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE && b.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE
            && a.get(ChestBlock.CHEST_TYPE) != b.get(ChestBlock.CHEST_TYPE)
            && a.get(ChestBlock.FACING) == b.get(ChestBlock.FACING);
   }

   private boolean storageChest(BlockPos pos, boolean supply) {
      if (!this.chestBlockAt(pos) || this.ignoredChest(pos)) return false;
      boolean single = mc.world.getBlockState(pos).get(ChestBlock.CHEST_TYPE) == ChestType.SINGLE;
      boolean hopper = this.hopperChest(pos);
      if (supply) {
         return !hopper && !this.trialChest(pos) && !this.sameChest(pos, this.memoryChest(false))
               && (single || this.sameChest(pos, this.memoryChest(true)));
      }
      return hopper || this.sameChest(pos, this.memoryChest(false))
            || !single && !this.sameChest(pos, this.memoryChest(true));
   }

   private void updateSilentLook() {
      if (BotSessions.contextSession() != null) return;
      ru.recoin.common.navigation.FreeLookStorage.setActive("autowarden", this.silentLook.isChecked());
   }

   private void releaseSilentLook() {
      if (BotSessions.contextSession() != null) return;
      ru.recoin.common.navigation.FreeLookStorage.setActive("autowarden", false);
   }

   @Override
   public void setState(boolean state) {
      super.setState(state);
      if (!state) this.releaseSilentLook();
   }

   @EventHandler
   public void onMouseRotation(ru.recoin.implement.events.keyboard.MouseRotationEvent event) {
      if (event.isCancelled() || !ru.recoin.common.navigation.FreeLookStorage.isActive()) return;
      ru.recoin.common.navigation.FreeLookStorage.rotateTowards(event.getCursorDeltaX(), event.getCursorDeltaY());
      event.cancel();
   }

   private ru.recoin.api.feature.module.setting.implement.TextSetting chestMemory(boolean supply) {
      return supply ? supplyMemory() : lootMemory();
   }

   private BlockPos memoryChest(boolean supply) {
      int anarchy = WardenProfiles.mainAnarchy();
      String text = this.chestMemory(supply).getText();
      if (anarchy <= 0 || text == null) return null;
      for (String entry : text.split(";")) {
         String[] pair = entry.split("=");
         if (pair.length != 2 || !pair[0].equals(String.valueOf(anarchy))) continue;
         String[] xyz = pair[1].split(",");
         if (xyz.length != 3) return null;
         try {
            return new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
         } catch (NumberFormatException ignored) {
            return null;
         }
      }
      return null;
   }

   private void memorizeChest(boolean supply, BlockPos pos) {
      int anarchy = WardenProfiles.mainAnarchy();
      if (anarchy <= 0) return;
      ru.recoin.api.feature.module.setting.implement.TextSetting memory = this.chestMemory(supply);
      String current = memory.getText() == null ? "" : memory.getText();
      StringBuilder value = new StringBuilder();
      for (String entry : current.split(";")) {
         if (entry.isBlank() || entry.startsWith(anarchy + "=")) continue;
         if (!value.isEmpty()) value.append(';');
         value.append(entry);
      }
      if (pos != null) {
         if (!value.isEmpty()) value.append(';');
         value.append(anarchy).append('=').append(pos.getX()).append(',').append(pos.getY()).append(',').append(pos.getZ());
      }
      if (value.toString().equals(current)) return;
      memory.setText(value.toString());
      ru.recoin.core.Main.getInstance().getFileController().requestSave();
   }

   private boolean chestBlockAt(BlockPos pos) {
      return mc.world.getBlockState(pos).contains(ChestBlock.CHEST_TYPE);
   }

   private void learnChest(boolean supply) {
      BlockPos pos = this.blockPos;
      if (pos == null || !this.onMainAnarchy() || !this.chestBlockAt(pos)) return;
      if (!supply && this.hopperChest(pos)) return;
      BlockPos known = this.memoryChest(supply);
      if (pos.equals(known)) return;
      if (known != null && (!mc.world.isChunkLoaded(known.getX() >> 4, known.getZ() >> 4) || this.chestBlockAt(known))) return;
      this.memorizeChest(supply, pos);
      WardenMessages.updateStateForTextE((supply ? "Запомнил сундук расходников: " : "Запомнил сундук выгрузки: ") + pos.toShortString() + ".");
   }

   public String markChest(boolean supply) {
      if (mc.player == null || mc.world == null) return "Зайди в мир.";
      if (WardenProfiles.mainAnarchy() <= 0) return "Сначала задай базу: .warden add <анархия>.";
      if (!(mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult hit) || !this.chestBlockAt(hit.getBlockPos())) {
         return "Наведись на сундук.";
      }
      BlockPos pos = hit.getBlockPos().toImmutable();
      if (supply && this.hopperChest(pos)) {
         return "Сундук с воронкой — это выгрузка, для расходников выбери другой.";
      }
      if (!supply && this.hopperChest(pos)) {
         return "Сундук с воронкой и так считается выгрузкой, запоминать не нужно.";
      }
      if (this.sameChest(pos, this.memoryChest(!supply))) {
         return "Этот сундук уже занят под " + (supply ? "выгрузку" : "расходники") + ".";
      }
      this.memorizeChest(supply, pos);
      return (supply ? "Сундук расходников: " : "Сундук выгрузки: ") + pos.toShortString();
   }

   public String chestMemoryInfo() {
      BlockPos supply = this.memoryChest(true);
      BlockPos loot = this.memoryChest(false);
      return "Расходники: " + (supply == null ? "не задан" : supply.toShortString())
            + " | Выгрузка: " + (loot == null ? "не задан" : loot.toShortString());
   }

   public void forgetChests() {
      this.memorizeChest(true, null);
      this.memorizeChest(false, null);
   }

   private boolean requireRoute() {
      if (WardenProfiles.configured()) return true;
      WardenMessages.updateStateForTextE("Сначала .warden add <база>, затем .warden add <фарм>.");
      setState(false);
      return false;
   }

   @Override
   @EventHandler
   public void onTick(TickEvent event) {
      if (!isState() || mc.player == null || mc.world == null || mc.interactionManager == null) return;
      if (!requireRoute()) return;
      if (valuesMode == null) activate();
      if (!isState()) return;
      boolean combatActive = this.pvpActive();
      if (this.combatWasActive && !combatActive && this.onArena() && this.hopperDropSlot() >= 0
            && (this.valuesMode == ValuesMode.HUNT || this.valuesMode == ValuesMode.CHEST)) {
         this.depositAfterCombat = true;
      }
      this.combatWasActive = combatActive;
      this.updateSilentLook();
      WardenMovement.getInstance().tick();
      this.updateState();
      if (mc.player == null || mc.world == null || !isState()) return;
      this.checkStateL();
      this.scanChestEsp();
      this.stepReach();
   }

   @Override
   @EventHandler
   public void onAnarchyMessage(PacketEvent event) { onPacket(event); }

   @Override
   @EventHandler
   public void onInput(InputEvent event) { WardenMovement.getInstance().apply(event); }

   @Override
   public String getPatrolStatus() {
      if (valuesMode == ValuesMode.HUNT || valuesMode == ValuesMode.CHEST) {
         if (this.playerFleeing) return "Уход от игрока";
         if (this.fleeing) return "Уход от вардена";
         if (this.enabledE) return "Использование расходника";
      }
      return valuesMode == null ? "Ожидание" : switch (valuesMode) {
         case SUPPLY -> "Пополнение запасов"; case BUFF -> "Подготовка"; case WARP -> "Телепортация";
         case HUNT -> this.patrolDetail;
         case CHEST -> "Сундук"; case ARENA -> "Переход на арену"; case DEPOSIT -> "Сдача лута";
      };
   }

   @Override
   public BlockPos getTargetChestPos() { return blockPos; }

   @Override
   public Phase getCurrentPhase() {
      if (valuesMode == null) return Phase.SEARCHING;
      return switch (valuesMode) {
         case SUPPLY, BUFF -> Phase.RESTOCK;
         case WARP, ARENA -> Phase.RETREATING;
         case HUNT -> Phase.SEARCHING;
         case CHEST -> Phase.OPENING;
         case DEPOSIT -> Phase.DEPOSIT;
      };
   }

   @Override
   public List<Integer> getAnarchies() { return WardenProfiles.anarchies(); }

   @Override
   public boolean addAnarchy(int value) { return WardenProfiles.addAnarchy(value); }

   @Override
   public boolean setBaseAnarchy(int value) { return false; }

   @Override
   public boolean removeAnarchy(int value) {
      boolean removed = WardenProfiles.removeAnarchy(value);
      if (removed) WardenReconnect.cancelAll();
      return removed;
   }

   @Override
   public void clearAnarchies() {
      WardenProfiles.clearAnarchies();
      WardenReconnect.cancelAll();
   }

}
