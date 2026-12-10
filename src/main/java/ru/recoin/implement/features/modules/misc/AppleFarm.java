package ru.recoin.implement.features.modules.misc;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.HoeItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.EventType;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.ButtonSetting;
import ru.recoin.api.feature.module.setting.implement.TextSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.PlayerInventoryUtil;
import ru.recoin.common.util.entity.PlayerInventoryComponent;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.common.util.other.BaritoneCompat;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.warden.AppleHarvestCycle;
import ru.recoin.common.util.warden.AppleFarmRotationModel;
import ru.recoin.common.util.warden.AppleFarmTraining;
import ru.recoin.implement.features.modules.player.AutoTool;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.world.BlockInteractionAim;
import ru.recoin.implement.events.player.PostMotionEvent;
import ru.recoin.implement.events.block.BreakBlockEvent;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.events.player.RotationUpdateEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.combat.killaura.rotation.angle.AngleSmoothMode;

import java.nio.file.Path;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Predicate;

public class AppleFarm extends Module {
    private final TextSetting supplySign = new TextSetting("Табличка для припасов",
            "Текст на табличке рядом с сундуком с саженцами и костной мукой")
            .setText("Расходники").setMin(1).setMax(32);
    private final ValueSetting repairThreshold = new ValueSetting("Порог ремонта мотыги",
            "При какой остаточной прочности в процентах начинать ремонт")
            .setValue(15.0F).range(1.0F, 50.0F).step(1.0F);
    private final ButtonSetting recordingButton = new ButtonSetting("Свои движения",
            "Запиши ручную посадку, костную муку и рубку дерева. Во время записи автофарм на паузе")
            .setButtonName("Начать запись").setRunnable(this::toggleRecording);
    private final ButtonSetting trainingButton = new ButtonSetting("Обучение наведения",
            "Сначала сохрани запись: нужно от 300 примеров и 10 отдельных наведений. Модель сохранится и применится автоматически")
            .setButtonName("Обучить модель").setRunnable(this::trainModel);
    private final ButtonSetting modelStatus = new ButtonSetting("Модель наведения",
            "Нажми, чтобы увидеть состояние модели и путь к файлам")
            .setButtonName("Проверить модель").setRunnable(this::showModelStatus);
    private final ButtonSetting recordingHelp = new ButtonSetting("Как записывать",
            "Пошаговая инструкция по записи своих движений и обучению модели")
            .setButtonName("Показать инструкцию").setRunnable(this::showRecordingHelp);
    private AppleFarmTraining recording;
    private boolean training;
    private long nextRecordingSave;
    private int savedRecordingRevision;
    private AppleFarmRotationModel rotationModel;
    private AppleFarmRotationModel.Step lastStep = AppleFarmRotationModel.Step.ZERO;
    private AppleFarmRotationModel.Step earlierStep = AppleFarmRotationModel.Step.ZERO;
    private static final List<Item> SAPLINGS = List.of(
            Items.OAK_SAPLING,
            Items.SPRUCE_SAPLING,
            Items.BIRCH_SAPLING,
            Items.JUNGLE_SAPLING,
            Items.ACACIA_SAPLING,
            Items.DARK_OAK_SAPLING,
            Items.CHERRY_SAPLING,
            Items.MANGROVE_PROPAGULE
    );

    private static final int OFFHAND_BUTTON = 40;
    private static final int OFFHAND_SLOT_ID = 45;
    private static final int ACTION_DELAY = 150;
    private static final int BREAK_DELAY = 0;
    private static final int TOOL_SWITCH_DELAY = 300;
    private static final int SCAN_RADIUS = 10;
    private static final int SCAN_HEIGHT = 20;
    private static final float MAX_DISTANCE = 5.0F;
    private static final float INTERACT_TOLERANCE = 16.0F;
    private static final int REPAIR_USE_DELAY = 50;
    private static final int SUPPLY_SEARCH_RADIUS = 12;
    private static final long REFILL_CLICK_DELAY = 120L;
    private static final long REFILL_OPEN_TIMEOUT = 3000L;
    private static final long REFILL_RETRY_DELAY = 2500L;
    private static final long REFILL_WALK_TIMEOUT = 25_000L;
    private static final long PATH_RETRY_DELAY = 1000L;
    private static final double HOME_RADIUS = 1.5D;
    private static final int STUCK_TICKS = 24;
    private static final double LEAF_REACH_MARGIN = 0.5D;
    private static final long REQUIREMENTS_CHECK_DELAY = 5000L;
    private static final long REQUIREMENTS_REPEAT_DELAY = 45_000L;
    private static final String HOE_ENCHANTS = "Эффективность V, Удача III, Прочность III, Починка";
    private static final String AXE_ENCHANTS = "Эффективность V, Прочность III, Починка";
    private static final String REPAIR_BOTTLE_MARKER = "полностью ремонтирует";
    private static final double[][] FACE_OFFSETS = {
            {0.0D, 0.0D},
            {0.25D, 0.0D},
            {-0.25D, 0.0D},
            {0.0D, 0.25D},
            {0.0D, -0.25D}
    };

    private final AngleSmoothMode rotationMode = new AngleSmoothMode("AppleFarm") {
        @Override
        public Angle limitAngleChange(Angle current, Angle target, Vec3d aimPoint, Entity entity) {
            Angle delta = AngleUtil.calculateDelta(current, target);
            if (rotationModel == null || pendingAction == PendingAction.NONE) return target;

            var step = predictRotationStep(delta);
            earlierStep = lastStep;
            lastStep = step;
            return new Angle(current.getYaw() + step.yaw(),
                    MathHelper.clamp(current.getPitch() + step.pitch(), -90.0F, 90.0F));
        }

        @Override
        public Vec3d randomValue() {
            return Vec3d.ZERO;
        }
    };
    private final RotationConfig rotationConfig = new RotationConfig(rotationMode, true, true);

    private final StopWatch actionTimer = new StopWatch();
    private final StopWatch notifyTimer = new StopWatch();
    private final StopWatch toolSwitchTimer = new StopWatch();
    private final StopWatch breakTimer = new StopWatch();
    private final StopWatch repairTimer = new StopWatch();
    private final AppleHarvestCycle harvestCycle = new AppleHarvestCycle();
    private long lastBreakAt;

    private BlockPos farmPos;
    private BlockPos currentBreakTarget;
    private Direction currentBreakSide;
    private Vec3d currentAimPos;
    private int targetStuckTicks;
    private final Set<BlockPos> unreachableBlocks = new HashSet<>();
    private long lastBlacklistClearTime;
    private boolean repairingHoe;
    private int repairHoeSourceSlotId = -1;
    private int repairBottleSourceSlotId = -1;
    private int repairSelectedHotbarSlot = -1;
    private Angle requestedRotation;
    private BlockHitResult plannedInteractionHit;
    private enum PendingAction {
        NONE, BREAK, PLANT, BONE_MEAL
    }
    private PendingAction pendingAction = PendingAction.NONE;
    private RefillState refillState = RefillState.IDLE;
    private RefillItem refillItem;
    private BlockPos supplyChest;
    private long refillStateSince;
    private long refillNextAction;
    private long refillRetryAt;
    private BlockPos standPos;
    private boolean pathing;
    private long nextPathAt;
    private long nextRequirementsCheckAt;
    private long requirementsReportedAt;
    private String lastRequirements = "";

    private double getBreakRange() {
        return mc.player != null ? Math.min(mc.player.getBlockInteractionRange(), 4.5D) : 4.5D;
    }

    public AppleFarm() {
        super("AppleFarm", "Apple Farm", ModuleCategory.MISC);
        setup(supplySign, repairThreshold, recordingButton, trainingButton, modelStatus, recordingHelp);
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (isState() && recording != null && player == mc.player && world == mc.world && mc.currentScreen == null) {
                Item item = player.getStackInHand(hand).getItem();
                if (item == Items.BONE_MEAL || SAPLINGS.contains(item)) recording.record(hit.getPos());
            }
            return ActionResult.PASS;
        });
    }

    private Path modelFile() {
        return mc.runDirectory.toPath().resolve("recoin/applefarm/rotation-model.bin");
    }

    private Path examplesFile() {
        return modelFile().resolveSibling("movement-recording.bin");
    }

    private void showRecordingHelp() {
        chat("§bAppleFarm • Свои движения");
        chat("§f1. §7Включи AppleFarm в мире и нажми §f«Начать запись»§7. Автофарм остановится.");
        chat("§f2. §7Закрой меню. Вручную сажай дуб, применяй костную муку, руби ствол и листву. Наводись с разных сторон, как обычно играешь.");
        chat("§f3. §7Запиши несколько полных циклов: нужно §f300 примеров и 10 наведений§7. Счётчик виден на кнопке записи.");
        chat("§f4. §7Нажми §f«Сохранить»§7, затем §f«Обучить модель»§7. Готовая модель включится сама и останется после перезапуска.");
    }

    private void showModelStatus() {
        if (!isState()) rotationModel = AppleFarmRotationModel.preferred(modelFile());
        chat("§bAppleFarm • §f" + (training ? "идёт обучение" : recording != null ? "идёт запись" : rotationModel != null ? "своя модель загружена" : "модели нет; используется обычное наведение"));
        if (recording != null) chat("§7Записано: §f" + recording.size() + " §7примеров, §f" + recording.approaches() + " §7наведений.");
        chat("§7Модель: §f" + modelFile().toAbsolutePath());
        chat("§7Запись: §f" + examplesFile().toAbsolutePath());
    }

    private void toggleRecording() {
        if (recording != null) { finishRecording(); return; }
        if (training) { chat("§eAppleFarm: дождись окончания обучения."); return; }
        if (!isState() || mc.player == null || mc.world == null) {
            chat("§eAppleFarm: сначала включи модуль в мире. Кнопка «Как записывать» покажет инструкцию.");
            return;
        }
        try {
            recording = AppleFarmTraining.open(examplesFile());
        } catch (IOException error) {
            chat("§cAppleFarm: не удалось открыть запись: " + error.getMessage());
            return;
        }
        savedRecordingRevision = recording.revision();
        nextRecordingSave = System.currentTimeMillis() + 5000;
        stopPathing();
        stopRepairing();
        clearBreakingTarget();
        pendingAction = PendingAction.NONE;
        plannedInteractionHit = null;
        requestedRotation = null;
        RotationController.INSTANCE.release(this);
        updateRecordingButton();
        modelStatus.setButtonName("Запись идёт");
        chat("§aAppleFarm: запись включена, автофарм на паузе. §fЗакрой меню и фарми вручную.");
        chat("§7Для завершения нажми §f«Сохранить»§7. Нужно от 300 примеров и 10 отдельных наведений.");
    }

    private void updateRecordingButton() {
        if (recording != null) recordingButton.setButtonName("Сохранить · " + recording.size());
    }

    private void finishRecording() {
        if (recording == null) return;
        try {
            recording.save(examplesFile());
            chat("§aAppleFarm: запись сохранена. §f" + recording.size() + " §7примеров, §f" + recording.approaches() + " §7наведений. Теперь нажми «Обучить модель».");
            recording = null;
            recordingButton.setButtonName("Продолжить запись");
            modelStatus.setButtonName(rotationModel != null ? "Модель готова" : "Модели нет");
        } catch (IOException error) {
            chat("§cAppleFarm: запись пока только в памяти. Повтори сохранение: " + error.getMessage());
        }
    }

    private void trainModel() {
        if (training) return;
        if (recording != null) { chat("§eAppleFarm: сначала сохрани и закончи запись."); return; }
        training = true;
        trainingButton.setButtonName("Обучение · 0%");
        Path input = examplesFile(), output = modelFile();
        CompletableFuture.supplyAsync(() -> {
            try {
                return AppleFarmTraining.train(input, output,
                        percent -> mc.execute(() -> trainingButton.setButtonName("Обучение · " + percent + "%")));
            } catch (IOException error) { throw new CompletionException(error); }
        }).whenComplete((result, error) -> mc.execute(() -> {
            training = false;
            trainingButton.setButtonName("Обучить заново");
            if (error != null) {
                Throwable cause = error.getCause() != null ? error.getCause() : error;
                chat("§eAppleFarm: " + cause.getMessage());
                return;
            }
            rotationModel = result.model();
            resetRotationHistory();
            modelStatus.setButtonName("Модель готова");
            chat(String.format(java.util.Locale.ROOT,
                    "§aAppleFarm: модель обучена, сохранена и включена. §7Примеров: §f%d§7. Ошибка угла на отдельной проверочной записи: §f%.2f°§7 (RMSE).",
                    result.samples(), result.errorDegrees()));
        }));
    }

    @EventHandler
    public void recordView(TickEvent event) {
        if (recording == null) return;
        if (mc.player == null || mc.world == null || mc.currentScreen != null) recording.discardPending();
        else recording.tick(mc.player.getYaw(), mc.player.getPitch(), mc.player.getEyePos());
        updateRecordingButton();
        long now = System.currentTimeMillis();
        if (now >= nextRecordingSave && recording.revision() != savedRecordingRevision) {
            nextRecordingSave = now + 5000;
            try { recording.save(examplesFile()); savedRecordingRevision = recording.revision(); }
            catch (IOException error) { nextRecordingSave = now + 30_000; chat("§eAppleFarm: автосохранение не удалось; запись в памяти. " + error.getMessage()); }
        }
    }

    @EventHandler
    public void recordHarvest(BreakBlockEvent event) {
        if (recording == null || mc.player == null || mc.currentScreen != null || !event.successful() || event.previousState() == null) return;
        if (event.previousState().isIn(BlockTags.LOGS) || event.previousState().isIn(BlockTags.LEAVES))
            recording.record(mc.crosshairTarget instanceof BlockHitResult hit && hit.getBlockPos().equals(event.blockPos())
                    ? hit.getPos() : Vec3d.ofCenter(event.blockPos()));
    }

    private AppleFarmRotationModel.Step predictRotationStep(Angle delta) {
        float yaw = delta.getYaw();
        float pitch = delta.getPitch();
        if (Math.abs(yaw) < 1.5F && Math.abs(pitch) < 1.5F) return new AppleFarmRotationModel.Step(yaw, pitch);
        var step = rotationModel.predict(yaw, pitch, lastStep, earlierStep, ThreadLocalRandom.current());
        double remaining = Math.hypot(yaw, pitch);
        double predicted = Math.hypot(step.yaw(), step.pitch());
        if (!Double.isFinite(predicted) || remaining > 3.0 && (predicted < 0.15 || step.yaw() * yaw + step.pitch() * pitch <= 0.0F)) {
            return new AppleFarmRotationModel.Step(MathHelper.clamp(yaw, -45.0F, 45.0F),
                    MathHelper.clamp(pitch, -45.0F, 45.0F));
        }
        double limit = remaining * 1.25F + 0.5F;
        if (predicted <= limit) return step;
        float scale = (float) (limit / predicted);
        return new AppleFarmRotationModel.Step(step.yaw() * scale, step.pitch() * scale);
    }

    private void resetRotationHistory() {
        lastStep = earlierStep = AppleFarmRotationModel.Step.ZERO;
    }

    public static AppleFarm getInstance() {
        return Instance.get(AppleFarm.class);
    }

    @Override
    public void activate() {
        rotationModel = AppleFarmRotationModel.preferred(modelFile());
        modelStatus.setButtonName(rotationModel != null ? "Модель готова" : "Модели нет");
        resetRotationHistory();
        resetState();
        actionTimer.reset();
        notifyTimer.setMs(3000);
        toolSwitchTimer.setMs(TOOL_SWITCH_DELAY);
        breakTimer.setMs(BREAK_DELAY);
        repairTimer.setMs(50);

        farmPos = resolveFarmPos();
        if (farmPos == null) {
            chat("§cAppleFarm: не нашёл точку фермы. Наведись на землю, куда можно посадить дерево.");
            setState(false);
            return;
        }

        standPos = mc.player.getBlockPos();
        chat("§aAppleFarm включён: §f" + farmPos.toShortString());
        chat("§7Для фарма нужны: §fмотыга §7(" + HOE_ENCHANTS + "), §fтопор §7(" + AXE_ENCHANTS
                + "), §fсаженцы дуба§7, §fкостная мука§7, §fпузырьки опыта §7и сундук с табличкой §f«" + supplySignText() + "»§7.");
    }

    @Override
    public void deactivate() {
        finishRecording();
        rotationModel = null;
        resetRotationHistory();
        stopRepairing();
        if (mc.player != null && mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
        }
        RotationController.INSTANCE.release(this);
        stopPathing();
        resetState();
    }

    private void walkTo(BlockPos pos, int radius) {
        long now = System.currentTimeMillis();
        Object baritone = BaritoneCompat.getPrimaryBaritone();
        if (BaritoneCompat.isPathing(baritone) || now < nextPathAt) return;
        RotationController.INSTANCE.release(this);
        clearBreakingTarget();
        if (radius > 0) BaritoneCompat.goNear(baritone, pos, radius);
        else BaritoneCompat.goBlock(baritone, pos);
        pathing = true;
        nextPathAt = now + PATH_RETRY_DELAY;
    }

    private void stopPathing() {
        if (!pathing) return;
        pathing = false;
        BaritoneCompat.cancelPathing(BaritoneCompat.getPrimaryBaritone());
    }

    private boolean walkHome() {
        if (standPos == null) return false;
        if (mc.player.getEntityPos().squaredDistanceTo(standPos.toBottomCenterPos()) <= HOME_RADIUS * HOME_RADIUS) {
            stopPathing();
            return false;
        }
        walkTo(standPos, 0);
        return true;
    }

    private boolean inChestRange(BlockPos chest) {
        double range = mc.player.getBlockInteractionRange() - 0.5D;
        return mc.player.getEyePos().squaredDistanceTo(chest.toCenterPos()) <= range * range;
    }

    private void walkToSupplyChest() {
        if (inChestRange(supplyChest)) {
            stopPathing();
            setRefillState(RefillState.OPENING);
            return;
        }
        if (System.currentTimeMillis() - refillStateSince >= REFILL_WALK_TIMEOUT) {
            stopPathing();
            failRefill("не удалось дойти до сундука «" + supplySignText() + "»");
            return;
        }
        walkTo(supplyChest, 2);
    }

    @EventHandler
    public void onRotationUpdate(RotationUpdateEvent event) {
        if (recording != null) return;
        if (event.getType() == EventType.PRE) {
            updateActions();
            if (requestedRotation != null) {
                RotationController.INSTANCE.rotateTo(
                        requestedRotation,
                        2,
                        rotationConfig,
                        TaskPriority.HIGH_IMPORTANCE_1,
                        this
                );
            }
            return;
        }

        if (event.getType() == EventType.POST && pendingAction == PendingAction.BREAK) {
            executeActions();
        }
    }

    @EventHandler
    public void onPostMotion(PostMotionEvent event) {
        if (recording != null) return;
        if (pendingAction == PendingAction.PLANT || pendingAction == PendingAction.BONE_MEAL) executeActions();
    }

    private void updateActions() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        requestedRotation = null;
        plannedInteractionHit = null;
        pendingAction = PendingAction.NONE;
        if (PlayerInventoryComponent.isInventoryActionBusy()) return;
        AutoTool autoTool = Instance.get(AutoTool.class);
        if (autoTool != null && autoTool.isHoldingTool()) return;
        if (mc.currentScreen != null && refillState == RefillState.IDLE) return;

        if (System.currentTimeMillis() - lastBlacklistClearTime > 3000L) {
            if (!unreachableBlocks.isEmpty()) unreachableBlocks.clear();
            lastBlacklistClearTime = System.currentTimeMillis();
        }

        if (farmPos == null) {
            farmPos = resolveFarmPos();
            if (farmPos == null) return;
        }

        reportRequirements();

        if (refillState != RefillState.IDLE) {
            handleRefill();
            return;
        }

        if (walkHome()) return;

        double maxReach = getBreakRange() + 1.0D;
        if (mc.player.getEyePos().squaredDistanceTo(farmPos.toCenterPos()) > maxReach * maxReach) {
            notify("§eAppleFarm: ты далеко от точки фермы.");
            return;
        }

        if (handleHoeRepair()) return;

        if (!hasSaplingPlanted() && prepareBreakTree()) return;

        clearBreakingTarget();

        if (!hasSaplingPlanted()) {
            if (findSaplingItem() == Items.AIR) {
                requestRefill(RefillItem.SAPLING);
                return;
            }
            preparePlantSapling();
            return;
        }

        if (!hasInventoryItem(Items.BONE_MEAL)) {
            requestRefill(RefillItem.BONE_MEAL);
            return;
        }
        prepareUseBoneMeal();
    }

    private void executeActions() {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
        if (repairingHoe || refillState != RefillState.IDLE || mc.currentScreen != null
                || PlayerInventoryComponent.isInventoryActionBusy()) return;

        Angle currentAngle = RotationController.INSTANCE.getRotation();

        if (pendingAction == PendingAction.BREAK) {
            if (currentBreakTarget == null || mc.world.getBlockState(currentBreakTarget).isAir() || !isValidBreakTarget(currentBreakTarget)) {
                clearBreakingTarget();
                pendingAction = PendingAction.NONE;
                return;
            }

            BlockHitResult hit = getAimingHit(currentBreakTarget, currentAngle);
            if (hit != null && getAimingHit(currentBreakTarget, RotationController.INSTANCE.getServerAngle()) == null) hit = null;
            if (hit != null && hit.getBlockPos().equals(currentBreakTarget)) {
                targetStuckTicks = 0;
                currentBreakSide = hit.getSide();
                currentAimPos = hit.getPos();
                if (!switchBestTool(currentBreakTarget)) return;
                mc.player.swingHand(Hand.MAIN_HAND);
                mc.interactionManager.updateBlockBreakingProgress(currentBreakTarget, currentBreakSide);
                lastBreakAt = System.currentTimeMillis();
                breakTimer.reset();
                pendingAction = PendingAction.NONE;
            } else {
                targetStuckTicks++;
                if (targetStuckTicks > STUCK_TICKS) {
                    unreachableBlocks.add(currentBreakTarget);
                    clearBreakingTarget();
                    pendingAction = PendingAction.NONE;
                }
            }
            return;
        }

        if (plannedInteractionHit == null || !actionTimer.finished(ACTION_DELAY)) return;
        BlockHitResult hit = getAimingHit(plannedInteractionHit.getBlockPos(),
                RotationController.INSTANCE.getServerAngle());
        if (hit == null) return;
        if (pendingAction == PendingAction.PLANT && canPlantAt(farmPos) && hit.getSide() == Direction.UP) {
            plantSapling(hit);
        } else if (pendingAction == PendingAction.BONE_MEAL && hasSaplingPlanted()) {
            useBoneMeal(hit);
        } else {
            return;
        }
        actionTimer.reset();
        pendingAction = PendingAction.NONE;
    }

    private boolean prepareBreakTree() {
        if (!breakTimer.finished(BREAK_DELAY)) return true;

        if (currentBreakTarget == null || mc.world.getBlockState(currentBreakTarget).isAir()) {
            BreakTarget target = findBreakTarget();
            if (target == null) {
                clearBreakingTarget();
                return false;
            }
            currentBreakTarget = target.pos();
            currentBreakSide = target.side();
            currentAimPos = getRandomizedAimPoint(currentBreakTarget, currentBreakSide, target.hitPos());
            targetStuckTicks = 0;
        } else if (!isValidBreakTarget(currentBreakTarget)) {
            clearBreakingTarget();
            return true;
        }

        if (currentBreakTarget != null && currentAimPos != null) {
            pendingAction = PendingAction.BREAK;
            requestedRotation = AngleUtil.calculateAngle(currentAimPos);
        }
        return currentBreakTarget != null;
    }

    private void preparePlantSapling() {
        if (!canPlantAt(farmPos)) return;
        plannedInteractionHit = findInteractionHit(farmPos.down(), Direction.UP);
        if (plannedInteractionHit == null) {
            notify("§eAppleFarm: не вижу место посадки " + farmPos.toShortString() + ".");
            return;
        }
        pendingAction = PendingAction.PLANT;
        requestedRotation = AngleUtil.calculateAngle(plannedInteractionHit.getPos());
    }

    private void prepareUseBoneMeal() {
        plannedInteractionHit = findInteractionHit(farmPos, null);
        if (plannedInteractionHit == null) {
            notify("§eAppleFarm: не вижу саженец " + farmPos.toShortString() + " для костной муки.");
            return;
        }
        pendingAction = PendingAction.BONE_MEAL;
        requestedRotation = AngleUtil.calculateAngle(plannedInteractionHit.getPos());
    }

    private boolean handleHoeRepair() {
        if (repairingHoe) {
            return continueHoeRepair();
        }

        Slot hoeSlot = findDamagedHoeSlot();
        if (hoeSlot == null) return false;

        clearBreakingTarget();
        if (!hasExperienceBottle()) {
            requestRefill(RefillItem.EXPERIENCE_BOTTLE);
            return true;
        }
        if (!prepareHoeRepair(hoeSlot)) {
            notify("§cAppleFarm: не смог подготовить мотыгу и опыт для починки.");
            return true;
        }

        repairingHoe = true;
        repairTimer.setMs(50);
        return continueHoeRepair();
    }

    private boolean continueHoeRepair() {
        ItemStack hoe = mc.player.getMainHandStack();
        if (!isHoe(hoe)) {
            stopRepairing();
            return false;
        }
        if (!mc.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE)) {
            stopRepairing();
            clearRepairState();
            return false;
        }
        if (hoe.getDamage() <= 0) {
            stopRepairing();
            return true;
        }
        clearBreakingTarget();
        if (!repairTimer.finished(REPAIR_USE_DELAY)) return true;

        if (!isUsableExperienceBottle(mc.player.getOffHandStack())) {
            notify(hasExperienceBottle()
                    ? "§eAppleFarm: бутылка опыта в кулдауне."
                    : "§eAppleFarm: закончились бутылки опыта.");
            repairTimer.reset();
            return true;
        }

        useExperienceBottle();
        repairTimer.reset();
        return true;
    }

    private boolean prepareHoeRepair(Slot slot) {
        repairHoeSourceSlotId = -1;
        repairBottleSourceSlotId = -1;
        repairSelectedHotbarSlot = mc.player.getInventory().getSelectedSlot();

        boolean hoeAlreadySelected = slot.inventory == mc.player.getInventory()
                && slot.getIndex() == repairSelectedHotbarSlot;
        if (!hoeAlreadySelected) {
            repairHoeSourceSlotId = slot.id;
            PlayerInventoryUtil.clickSlot(slot.id, repairSelectedHotbarSlot, SlotActionType.SWAP, false);
        }
        if (!isHoe(mc.player.getMainHandStack())) {
            restoreRepairSlots();
            return false;
        }

        Slot bottleSlot = findExperienceBottleSlot();
        if (bottleSlot == null) {
            restoreRepairSlots();
            return false;
        }
        if (bottleSlot.id != OFFHAND_SLOT_ID) {
            repairBottleSourceSlotId = bottleSlot.id;
            PlayerInventoryUtil.clickSlot(bottleSlot.id, OFFHAND_BUTTON, SlotActionType.SWAP, false);
        }
        if (!mc.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE)) {
            restoreRepairSlots();
            return false;
        }
        return true;
    }

    private void restoreRepairSlots() {
        if (repairBottleSourceSlotId != -1) {
            PlayerInventoryUtil.clickSlot(repairBottleSourceSlotId, OFFHAND_BUTTON, SlotActionType.SWAP, false);
        }
        if (repairHoeSourceSlotId != -1 && repairSelectedHotbarSlot >= 0) {
            selectSlot(repairSelectedHotbarSlot);
            PlayerInventoryUtil.clickSlot(repairHoeSourceSlotId, repairSelectedHotbarSlot, SlotActionType.SWAP, false);
        }
    }

    private void stopRepairing() {
        restoreRepairSlots();
        clearRepairState();
    }

    private void clearRepairState() {
        repairingHoe = false;
        repairHoeSourceSlotId = -1;
        repairBottleSourceSlotId = -1;
        repairSelectedHotbarSlot = -1;
    }

    private Slot findDamagedHoeSlot() {
        Slot offhand = findSlotById(OFFHAND_SLOT_ID);
        if (offhand != null && needsRepair(offhand.getStack())) return offhand;

        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.id != OFFHAND_SLOT_ID && needsRepair(slot.getStack())) return slot;
        }
        return null;
    }

    private Slot findSlotById(int id) {
        return mc.player.currentScreenHandler.slots.stream().filter(slot -> slot.id == id).findFirst().orElse(null);
    }

    private boolean needsRepair(ItemStack stack) {
        return isHoe(stack) && durabilityPercent(stack) < repairThreshold.getValue();
    }

    private boolean isHoe(ItemStack stack) {
        return !stack.isEmpty() && stack.isDamageable() && stack.getItem() instanceof HoeItem;
    }

    private float durabilityPercent(ItemStack stack) {
        return stack.isDamageable() && stack.getMaxDamage() > 0
                ? (stack.getMaxDamage() - stack.getDamage()) * 100.0F / stack.getMaxDamage()
                : 100.0F;
    }

    private boolean hasExperienceBottle() {
        return mc.player.currentScreenHandler.slots.stream()
                .anyMatch(slot -> slot.inventory == mc.player.getInventory()
                        && isExperienceBottle(slot.getStack()));
    }

    private Slot findExperienceBottleSlot() {
        Slot normal = null;
        for (Slot slot : mc.player.currentScreenHandler.slots) {
            if (slot.inventory != mc.player.getInventory() || !isUsableExperienceBottle(slot.getStack())) continue;
            if (isRepairBottle(slot.getStack())) return slot;
            if (normal == null) normal = slot;
        }
        return normal;
    }

    private boolean isExperienceBottle(ItemStack stack) {
        return !stack.isEmpty() && stack.isOf(Items.EXPERIENCE_BOTTLE);
    }

    private boolean isUsableExperienceBottle(ItemStack stack) {
        return isExperienceBottle(stack) && !mc.player.getItemCooldownManager().isCoolingDown(stack);
    }

    private boolean isRepairBottle(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        return customData != null && customData.toString().toLowerCase().contains(REPAIR_BOTTLE_MARKER);
    }

    private void useExperienceBottle() {
        PlayerIntersectionUtil.interactItemVanilla(Hand.OFF_HAND, AngleUtil.pitch(90.0F));
    }

    private void requestRefill(RefillItem item) {
        if (System.currentTimeMillis() < refillRetryAt) return;

        BlockPos chest = findSupplyChest();
        if (chest == null) {
            notify("§eAppleFarm: не найден сундук с табличкой «" + supplySignText() + "».");
            refillRetryAt = System.currentTimeMillis() + REFILL_RETRY_DELAY;
            return;
        }
        stopRepairing();
        clearBreakingTarget();
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
        }
        refillItem = item;
        supplyChest = chest;
        setRefillState(inChestRange(chest) ? RefillState.OPENING : RefillState.WALKING);
    }

    private void handleRefill() {
        if (refillItem == null || supplyChest == null
                || !(mc.world.getBlockEntity(supplyChest) instanceof ChestBlockEntity)) {
            failRefill("сундук «" + supplySignText() + "» пропал");
            return;
        }
        if (System.currentTimeMillis() < refillNextAction) return;

        switch (refillState) {
            case WALKING -> walkToSupplyChest();
            case OPENING -> openSupplyChest();
            case WAITING_GUI -> waitForSupplyGui();
            case TAKING -> takeSupplyItem();
            case IDLE -> { }
        }
    }

    private void openSupplyChest() {
        if (System.currentTimeMillis() - refillStateSince >= REFILL_OPEN_TIMEOUT) {
            failRefill("не удалось открыть сундук «" + supplySignText() + "»");
            return;
        }
        double interactionRange = mc.player.getBlockInteractionRange();
        if (mc.player.squaredDistanceTo(supplyChest.toCenterPos()) > interactionRange * interactionRange) {
            failRefill("сундук «" + supplySignText() + "» находится слишком далеко");
            return;
        }

        Vec3d center = supplyChest.toCenterPos();
        Direction side = Direction.getFacing(mc.player.getEyePos().subtract(center));
        Vec3d hitPos = center.add(Vec3d.of(side.getVector()).multiply(0.5D));
        requestedRotation = AngleUtil.calculateAngle(hitPos);
        Angle currentAngle = RotationController.INSTANCE.getRotation();
        if (!isAimingNear(hitPos, currentAngle, INTERACT_TOLERANCE)) return;

        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                new BlockHitResult(hitPos, side, supplyChest, false));
        mc.player.swingHand(Hand.MAIN_HAND);
        setRefillState(RefillState.WAITING_GUI);
        refillNextAction = System.currentTimeMillis() + 250L;
    }

    private void waitForSupplyGui() {
        if (mc.player.currentScreenHandler instanceof GenericContainerScreenHandler) {
            setRefillState(RefillState.TAKING);
            return;
        }
        if (System.currentTimeMillis() - refillStateSince >= REFILL_OPEN_TIMEOUT) {
            failRefill("не удалось открыть сундук «" + supplySignText() + "»");
        }
    }

    private void takeSupplyItem() {
        if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler handler)) {
            failRefill("сундук «" + supplySignText() + "» закрылся");
            return;
        }
        if (hasRefillItem(refillItem)) {
            finishRefill();
            return;
        }
        if (System.currentTimeMillis() - refillStateSince >= REFILL_OPEN_TIMEOUT) {
            failRefill("не удалось забрать расходники — проверь свободное место в инвентаре");
            return;
        }

        int containerSlots = handler.getRows() * 9;
        Slot candidate = null;
        for (int i = 0; i < containerSlots; i++) {
            Slot slot = handler.getSlot(i);
            if (!slot.hasStack() || !matchesRefillItem(slot.getStack(), refillItem)) continue;
            if (candidate == null || refillItem == RefillItem.EXPERIENCE_BOTTLE && isRepairBottle(slot.getStack())) {
                candidate = slot;
                if (refillItem != RefillItem.EXPERIENCE_BOTTLE || isRepairBottle(slot.getStack())) break;
            }
        }

        if (candidate == null) {
            failRefill("в сундуке «" + supplySignText() + "» нет: " + refillItem.displayName + " — доложи их в сундук");
            return;
        }

        mc.interactionManager.clickSlot(handler.syncId, candidate.id, 0, SlotActionType.QUICK_MOVE, mc.player);
        refillNextAction = System.currentTimeMillis() + REFILL_CLICK_DELAY;
    }

    private void finishRefill() {
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
        }
        refillRetryAt = 0L;
        refillState = RefillState.IDLE;
        refillItem = null;
        supplyChest = null;
    }

    private void failRefill(String reason) {
        if (mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
            mc.player.closeHandledScreen();
        }
        notify("§eAppleFarm: " + reason + ".");
        refillRetryAt = System.currentTimeMillis() + REFILL_RETRY_DELAY;
        refillState = RefillState.IDLE;
        refillItem = null;
        supplyChest = null;
    }

    private void setRefillState(RefillState state) {
        refillState = state;
        refillStateSince = System.currentTimeMillis();
    }

    private BlockPos findSupplyChest() {
        BlockPos center = farmPos != null ? farmPos : mc.player.getBlockPos();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (BlockPos signPos : BlockPos.iterate(
                center.add(-SUPPLY_SEARCH_RADIUS, -SUPPLY_SEARCH_RADIUS, -SUPPLY_SEARCH_RADIUS),
                center.add(SUPPLY_SEARCH_RADIUS, SUPPLY_SEARCH_RADIUS, SUPPLY_SEARCH_RADIUS))) {
            if (!(mc.world.getBlockEntity(signPos) instanceof SignBlockEntity sign) || !isSupplySign(sign)) continue;

            for (BlockPos chestPos : BlockPos.iterate(signPos.add(-2, -2, -2), signPos.add(2, 2, 2))) {
                if (!(mc.world.getBlockEntity(chestPos) instanceof ChestBlockEntity)) continue;
                double distance = mc.player.squaredDistanceTo(chestPos.toCenterPos());
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = chestPos.toImmutable();
                }
            }
        }
        return nearest;
    }

    private String supplySignText() {
        String text = supplySign.getText();
        return text == null || text.isBlank() ? "Расходники" : text.strip();
    }

    private boolean isSupplySign(SignBlockEntity sign) {
        return containsSupplyLabel(sign.getFrontText().getMessages(false))
                || containsSupplyLabel(sign.getBackText().getMessages(false));
    }

    private boolean containsSupplyLabel(Text[] lines) {
        for (Text line : lines) {
            if (line != null && line.getString().trim().toLowerCase(java.util.Locale.ROOT).contains(supplySignText().toLowerCase(java.util.Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasInventoryItem(Item item) {
        for (int slot = 0; slot < 36; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(item)) return true;
        }
        return false;
    }

    private boolean hasRefillItem(RefillItem item) {
        if (item == RefillItem.SAPLING) return findSaplingItem() != Items.AIR;
        return hasInventoryItem(item.item);
    }

    private boolean matchesRefillItem(ItemStack stack, RefillItem item) {
        return item == RefillItem.SAPLING ? SAPLINGS.contains(stack.getItem()) : stack.isOf(item.item);
    }

    private boolean plantSapling(BlockHitResult hit) {
        Item sapling = findSaplingItem();
        if (sapling == Items.AIR) return false;
        if (mc.world.getBlockState(farmPos).isIn(BlockTags.SAPLINGS)) return true;
        if (!canPlantAt(farmPos)) return false;

        if (!hit.getBlockPos().equals(farmPos.down()) || hit.getSide() != Direction.UP) return false;
        boolean planted = interactWithItemOnBlock(sapling, hit);
        return planted;
    }

    private boolean useBoneMeal(BlockHitResult hit) {
        if (!hit.getBlockPos().equals(farmPos)) return false;
        return interactWithItemOnBlock(Items.BONE_MEAL, hit);
    }

    private boolean interactWithItemOnBlock(Item item, BlockHitResult hit) {
        int slot = findHotbarSlot(item);
        if (slot == -1) {
            int inventorySlot = findInventoryItem(item);
            if (inventorySlot == -1) return false;
            slot = swapInventoryStackToHotbar(inventorySlot);
            if (slot == -1) return false;
        }

        if (!mc.player.getInventory().getStack(slot).isOf(item)) return false;
        selectSlot(slot);
        ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
        mc.player.swingHand(Hand.MAIN_HAND);
        return result.isAccepted();
    }

    private boolean hasSaplingPlanted() {
        return mc.world.getBlockState(farmPos).isIn(BlockTags.SAPLINGS);
    }

    private boolean canPlantAt(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isAir() && !state.isReplaceable()) return false;

        BlockState ground = mc.world.getBlockState(pos.down());
        return ground.isIn(BlockTags.DIRT)
                || ground.isOf(Blocks.GRASS_BLOCK)
                || ground.isOf(Blocks.FARMLAND)
                || ground.isOf(Blocks.MUD);
    }

    private BlockPos resolveFarmPos() {
        if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos block = hit.getBlockPos();
            BlockPos above = block.up();
            if (canPlantAt(above)) return above;
            if (canPlantAt(block)) return block;
        }

        BlockPos inFront = mc.player.getBlockPos().offset(mc.player.getHorizontalFacing());
        return canPlantAt(inFront) ? inFront : null;
    }

    private Item findSaplingItem() {
        for (Item item : SAPLINGS) {
            if (findHotbarSlot(item) != -1 || findInventoryItem(item) != -1) return item;
        }
        return Items.AIR;
    }

    private boolean isValidBreakTarget(BlockPos pos) {
        if (pos == null || unreachableBlocks.contains(pos)) return false;
        BlockState state = mc.world.getBlockState(pos);
        if (!state.isIn(BlockTags.LOGS) && !state.isIn(BlockTags.LEAVES)) return false;

        ValidFace face = findBestVisibleFace(pos);
        if (face == null) return false;

        currentBreakSide = face.side();
        if (currentAimPos == null) {
            currentAimPos = getRandomizedAimPoint(pos, currentBreakSide, face.hitPos());
        }
        return true;
    }

    private BreakTarget findBreakTarget() {
        List<BreakTarget> leaves = new ArrayList<>();
        List<BreakTarget> logs = new ArrayList<>();
        int radius = SCAN_RADIUS;
        int height = SCAN_HEIGHT;
        Vec3d eye = mc.player.getEyePos();
        double reach = Math.min(getBreakRange(), 4.5D) - 0.05D;
        double maxBound = (reach + 0.87D) * (reach + 0.87D);
        double leafReach = reach - LEAF_REACH_MARGIN;

        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                for (int y = 0; y <= height; y++) {
                    BlockPos pos = farmPos.add(x, y, z);
                    if (unreachableBlocks.contains(pos)) continue;
                    BlockState state = mc.world.getBlockState(pos);
                    if (!state.isIn(BlockTags.LEAVES) && !state.isIn(BlockTags.LOGS)) continue;
                    if (eye.squaredDistanceTo(pos.toCenterPos()) > maxBound) continue;

                    ValidFace face = findBestVisibleFace(pos);
                    if (face == null) continue;

                    BreakTarget target = new BreakTarget(pos, face.side(), face.hitPos(), face.distanceSq());
                    if (state.isIn(BlockTags.LOGS)) logs.add(target);
                    else if (face.distanceSq() <= leafReach * leafReach) leaves.add(target);
                }
            }
        }

        Comparator<BreakTarget> comparator = Comparator.comparingDouble(BreakTarget::distance);
        BreakTarget leaf = leaves.stream().min(comparator).orElse(null);
        BreakTarget log = logs.stream().min(comparator).orElse(null);
        return switch (harvestCycle.choose(leaf != null, log != null)) {
            case LEAVES -> leaf;
            case LOGS -> log;
            case NONE -> null;
        };
    }

    private ValidFace findBestVisibleFace(BlockPos pos) {
        if (mc.player == null || mc.world == null || pos == null) return null;
        Vec3d eye = mc.player.getEyePos();
        Vec3d center = pos.toCenterPos();
        double reach = Math.min(getBreakRange(), 4.5D) - 0.05D;
        double reachSq = reach * reach;

        if (eye.squaredDistanceTo(center) > (reach + 0.87D) * (reach + 0.87D)) return null;

        ValidFace best = null;
        double bestDistSq = Double.MAX_VALUE;

        for (Direction side : Direction.values()) {
            BlockPos neighborPos = pos.offset(side);
            BlockState neighborState = mc.world.getBlockState(neighborPos);
            if (neighborState.isIn(BlockTags.LOGS) || neighborState.isIn(BlockTags.LEAVES) || neighborState.isSolidBlock(mc.world, neighborPos)) {
                continue;
            }

            Vec3d normal = Vec3d.of(side.getVector());
            Vec3d faceCenter = center.add(normal.multiply(0.5D));

            if (eye.subtract(faceCenter).dotProduct(normal) <= 0.001D) {
                continue;
            }

            for (double[] offset : FACE_OFFSETS) {
                Vec3d samplePoint = getFaceSamplePoint(faceCenter, side, offset[0], offset[1]);
                if (eye.squaredDistanceTo(samplePoint) > reachSq) continue;

                Vec3d rayEnd = samplePoint.subtract(normal.multiply(0.01D));
                BlockHitResult hit = mc.world.raycast(new RaycastContext(
                        eye, rayEnd, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
                ));

                if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) && hit.getSide() == side) {
                    double distSq = eye.squaredDistanceTo(hit.getPos());
                    if (distSq <= reachSq && distSq < bestDistSq) {
                        bestDistSq = distSq;
                        best = new ValidFace(side, hit.getPos(), distSq);
                        break;
                    }
                }
            }
        }
        return best;
    }

    private Vec3d getFaceSamplePoint(Vec3d faceCenter, Direction side, double u, double v) {
        return switch (side.getAxis()) {
            case Y -> faceCenter.add(u, 0.0D, v);
            case X -> faceCenter.add(0.0D, u, v);
            case Z -> faceCenter.add(u, v, 0.0D);
        };
    }

    private Vec3d getRandomizedAimPoint(BlockPos pos, Direction side, Vec3d fallback) {
        if (pos == null || side == null || fallback == null) return fallback;
        Vec3d eye = mc.player.getEyePos();
        Vec3d normal = Vec3d.of(side.getVector());
        Vec3d faceCenter = pos.toCenterPos().add(normal.multiply(0.5D));
        double reach = Math.min(getBreakRange(), 4.5D) - 0.05D;
        double reachSq = reach * reach;

        for (int i = 0; i < 4; i++) {
            double u = (Math.random() - 0.5D) * 0.44D;
            double v = (Math.random() - 0.5D) * 0.44D;
            Vec3d sample = getFaceSamplePoint(faceCenter, side, u, v);
            if (eye.squaredDistanceTo(sample) > reachSq) continue;

            Vec3d rayEnd = sample.subtract(normal.multiply(0.01D));
            BlockHitResult hit = mc.world.raycast(new RaycastContext(
                    eye, rayEnd, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player
            ));

            if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) && hit.getSide() == side) {
                if (eye.squaredDistanceTo(hit.getPos()) <= reachSq) {
                    return hit.getPos();
                }
            }
        }
        return fallback;
    }

    private boolean isAimingNear(Vec3d target, Angle angle, float tolerance) {
        if (mc.player == null || angle == null) return false;
        double reach = getBreakRange();
        if (mc.player.getEyePos().squaredDistanceTo(target) > reach * reach) return false;
        Angle delta = AngleUtil.calculateDelta(angle, AngleUtil.calculateAngle(target));
        return Math.abs(delta.getYaw()) <= tolerance && Math.abs(delta.getPitch()) <= tolerance;
    }

    private BlockHitResult findInteractionHit(BlockPos pos, Direction requiredSide) {
        Vec3d eye = mc.player.getEyePos();
        double reach = getBreakRange() - 0.05D;
        BlockHitResult best = null;
        double bestDistance = reach * reach;
        for (Box bounds : mc.world.getBlockState(pos).getOutlineShape(mc.world, pos).getBoundingBoxes()) {
            for (Direction side : Direction.values()) {
                if (requiredSide != null && side != requiredSide) continue;
                Vec3d point = BlockInteractionAim.faceCenter(bounds, pos, side);
                Vec3d end = point.subtract(Vec3d.of(side.getVector()).multiply(0.002D));
                BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, end,
                        RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
                if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos)
                        || requiredSide != null && hit.getSide() != requiredSide) continue;
                double distance = eye.squaredDistanceTo(hit.getPos());
                if (distance < bestDistance) {
                    best = hit;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    private BlockHitResult getAimingHit(BlockPos pos, Angle angle) {
        if (mc.player == null || mc.world == null || angle == null || pos == null) return null;
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = Vec3d.fromPolar(angle.getPitch(), angle.getYaw());
        double reach = Math.min(getBreakRange(), 4.5D) - 0.05D;
        Vec3d end = eye.add(look.multiply(reach + 0.2D));
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
            if (eye.squaredDistanceTo(hit.getPos()) <= reach * reach) {
                return hit;
            }
        }
        return null;
    }

    private boolean switchBestTool(BlockPos pos) {
        BlockState state = mc.world.getBlockState(pos);
        boolean leaves = state.isIn(BlockTags.LEAVES);
        int selectedSlot = mc.player.getInventory().getSelectedSlot();
        ItemStack selected = mc.player.getMainHandStack();
        int bestSlot = matchesHarvestTool(selected, leaves) ? selectedSlot : -1;
        float bestSpeed = bestSlot == -1 ? -1.0F : selected.getMiningSpeedMultiplier(state);
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (!matchesHarvestTool(stack, leaves)) continue;
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = slot;
            }
        }

        if (bestSlot != -1 && bestSlot != selectedSlot) {
            if (!toolSwitchTimer.finished(TOOL_SWITCH_DELAY)) return false;
            selectSlot(bestSlot);
            toolSwitchTimer.reset();
        }
        return true;
    }

    private boolean matchesHarvestTool(ItemStack stack, boolean leaves) {
        return leaves ? stack.getItem() instanceof HoeItem : stack.getItem() instanceof AxeItem;
    }

    public boolean controlsBlockBreaking() {
        return isState() && currentBreakTarget != null && mc.world != null && mc.currentScreen == null
                && mc.player != null && !mc.player.isUsingItem()
                && System.currentTimeMillis() - lastBreakAt < 250L;
    }

    private int findHotbarSlot(Item item) {
        return findHotbarSlot(stack -> stack.isOf(item));
    }

    private int findHotbarSlot(Predicate<ItemStack> predicate) {
        for (int slot = 0; slot < 9; slot++) {
            if (predicate.test(mc.player.getInventory().getStack(slot))) return slot;
        }
        return -1;
    }

    private int findInventoryItem(Item item) {
        return findInventoryStack(stack -> stack.isOf(item));
    }

    private int findInventoryStack(Predicate<ItemStack> predicate) {
        for (int slot = 9; slot < 36; slot++) {
            if (predicate.test(mc.player.getInventory().getStack(slot))) return slot;
        }
        return -1;
    }

    private int swapInventoryStackToHotbar(int inventorySlotId) {
        int hotbarSlot = findSafeHotbarSlot();
        if (hotbarSlot == -1) return -1;
        PlayerInventoryUtil.clickSlot(inventorySlotId, hotbarSlot, SlotActionType.SWAP, false);
        return hotbarSlot;
    }

    private int findSafeHotbarSlot() {
        for (int slot = 0; slot < 9; slot++) {
            Item item = mc.player.getInventory().getStack(slot).getItem();
            if (item == Items.AIR || !isImportantFarmItem(item)) return slot;
        }
        return -1;
    }

    private boolean isImportantFarmItem(Item item) {
        return item == Items.DIAMOND_AXE
                || item == Items.NETHERITE_AXE
                || item == Items.DIAMOND_HOE
                || item == Items.NETHERITE_HOE
                || item == Items.BONE_MEAL
                || item == Items.EXPERIENCE_BOTTLE
                || SAPLINGS.contains(item);
    }

    private void selectSlot(int slot) {
        if (slot < 0 || slot > 8 || mc.player.getInventory().getSelectedSlot() == slot) return;
        mc.player.getInventory().setSelectedSlot(slot);
    }

    private void clearBreakingTarget() {
        if (currentBreakTarget != null && mc.interactionManager != null) mc.interactionManager.cancelBlockBreaking();
        currentBreakTarget = null;
        currentBreakSide = null;
        currentAimPos = null;
        targetStuckTicks = 0;
        lastBreakAt = 0L;
    }

    private void resetState() {
        clearBreakingTarget();
        unreachableBlocks.clear();
        lastBlacklistClearTime = 0L;
        pendingAction = PendingAction.NONE;
        requestedRotation = null;
        plannedInteractionHit = null;
        repairingHoe = false;
        repairHoeSourceSlotId = -1;
        repairBottleSourceSlotId = -1;
        repairSelectedHotbarSlot = -1;
        refillState = RefillState.IDLE;
        refillItem = null;
        supplyChest = null;
        refillStateSince = 0L;
        refillNextAction = 0L;
        refillRetryAt = 0L;
        nextRequirementsCheckAt = 0L;
        requirementsReportedAt = 0L;
        lastRequirements = "";
        farmPos = null;
        standPos = null;
        pathing = false;
        nextPathAt = 0L;
    }

    private void reportRequirements() {
        long now = System.currentTimeMillis();
        if (now < nextRequirementsCheckAt) return;
        nextRequirementsCheckAt = now + REQUIREMENTS_CHECK_DELAY;

        List<String> missing = new ArrayList<>();
        ItemStack hoe = findTool(true, false);
        if (hoe.isEmpty()) hoe = findTool(true, true);
        if (hoe.isEmpty()) {
            missing.add("§cнет мотыги §7— ей ломается листва. Лучшие чары: §f" + HOE_ENCHANTS);
        } else {
            List<String> enchants = new ArrayList<>();
            if (enchantLevel(hoe, Enchantments.EFFICIENCY) < 5) enchants.add("Эффективность V");
            if (enchantLevel(hoe, Enchantments.FORTUNE) < 3) enchants.add("Удача III (больше яблок)");
            if (enchantLevel(hoe, Enchantments.UNBREAKING) < 3) enchants.add("Прочность III");
            if (enchantLevel(hoe, Enchantments.MENDING) < 1) enchants.add("Починка (без неё не чинится опытом)");
            if (enchantLevel(hoe, Enchantments.SILK_TOUCH) > 0) enchants.add("без Шёлкового касания (с ним яблоки не падают)");
            if (!enchants.isEmpty()) missing.add("§eмотыге не хватает: §f" + String.join(", ", enchants));
        }

        ItemStack axe = findTool(false, false);
        if (axe.isEmpty()) {
            missing.add(findTool(false, true).isEmpty()
                    ? "§cнет топора §7— им рубятся брёвна. Лучшие чары: §f" + AXE_ENCHANTS
                    : "§eтопор лежит не в хотбаре §7— переложи его в хотбар");
        } else {
            List<String> enchants = new ArrayList<>();
            if (enchantLevel(axe, Enchantments.EFFICIENCY) < 5) enchants.add("Эффективность V");
            if (enchantLevel(axe, Enchantments.UNBREAKING) < 3) enchants.add("Прочность III");
            if (enchantLevel(axe, Enchantments.MENDING) < 1) enchants.add("Починка");
            if (!enchants.isEmpty()) missing.add("§eтопору не хватает: §f" + String.join(", ", enchants));
        }

        boolean saplings = findSaplingItem() != Items.AIR;
        boolean boneMeal = hasInventoryItem(Items.BONE_MEAL);
        boolean bottles = hasExperienceBottle();
        if (saplings && !hasInventoryItem(Items.OAK_SAPLING)) {
            missing.add("§eсаженцы не дубовые §7— яблоки падают только с дуба, возьми §fсаженцы дуба");
        }
        if (!saplings || !boneMeal || !bottles) {
            List<String> supplies = new ArrayList<>();
            if (!saplings) supplies.add("саженцы дуба");
            if (!boneMeal) supplies.add("костная мука");
            if (!bottles) supplies.add("пузырьки опыта (чинить мотыгу)");
            missing.add(findSupplyChest() == null
                    ? "§cнет расходников: §f" + String.join(", ", supplies)
                    + " §7— положи их в инвентарь или поставь рядом сундук с табличкой §f«" + supplySignText() + "»"
                    : "§7в инвентаре нет: §f" + String.join(", ", supplies) + " §7— возьму из сундука «" + supplySignText() + "»");
        }

        String report = String.join("|", missing);
        if (report.isEmpty()) {
            lastRequirements = "";
            return;
        }
        if (report.equals(lastRequirements) && now - requirementsReportedAt < REQUIREMENTS_REPEAT_DELAY) return;
        lastRequirements = report;
        requirementsReportedAt = now;
        chat("§eAppleFarm: чего не хватает для фарма:");
        for (String line : missing) chat(" §8• " + line);
    }

    private ItemStack findTool(boolean hoe, boolean wholeInventory) {
        ItemStack best = ItemStack.EMPTY;
        int bestScore = -1;
        int size = wholeInventory ? 36 : 9;
        for (int slot = 0; slot < size; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (hoe ? !(stack.getItem() instanceof HoeItem) : !(stack.getItem() instanceof AxeItem)) continue;
            int score = enchantLevel(stack, Enchantments.EFFICIENCY) + enchantLevel(stack, Enchantments.FORTUNE);
            if (score > bestScore) {
                bestScore = score;
                best = stack;
            }
        }
        if (hoe && best.isEmpty() && mc.player.getOffHandStack().getItem() instanceof HoeItem) return mc.player.getOffHandStack();
        return best;
    }

    private int enchantLevel(ItemStack stack, RegistryKey<Enchantment> key) {
        for (var entry : EnchantmentHelper.getEnchantments(stack).getEnchantmentEntries()) {
            if (entry.getKey().matchesKey(key)) return entry.getIntValue();
        }
        return 0;
    }

    private void notify(String message) {
        if (notifyTimer.finished(2500)) {
            chat(message);
            notifyTimer.reset();
        }
    }

    private void chat(String message) {
        if (mc.player != null) mc.player.sendMessage(ru.recoin.common.QuickLogger.clientMessage(Text.literal(message)), false);
    }

    private record ValidFace(Direction side, Vec3d hitPos, double distanceSq) {
    }

    private record BreakTarget(BlockPos pos, Direction side, Vec3d hitPos, double distance) {
    }

    private enum RefillState {
        IDLE, WALKING, OPENING, WAITING_GUI, TAKING
    }

    private enum RefillItem {
        SAPLING(Items.AIR, "саженцы"),
        BONE_MEAL(Items.BONE_MEAL, "костная мука"),
        EXPERIENCE_BOTTLE(Items.EXPERIENCE_BOTTLE, "пузырьки опыта");

        private final Item item;
        private final String displayName;

        RefillItem(Item item, String displayName) {
            this.item = item;
            this.displayName = displayName;
        }
    }
}
