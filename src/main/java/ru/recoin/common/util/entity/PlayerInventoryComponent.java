package ru.recoin.common.util.entity;

import lombok.experimental.UtilityClass;
import net.minecraft.client.gui.screen.ingame.AbstractCommandBlockScreen;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.gui.screen.ingame.SignEditScreen;
import net.minecraft.client.gui.screen.ingame.StructureBlockScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.common.util.task.TaskPriority;
import ru.recoin.common.util.task.scripts.Script;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.features.modules.combat.killaura.rotation.AngleUtil;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationConfig;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;
import ru.recoin.implement.features.modules.movement.ScreenWalk;
import ru.recoin.implement.screens.menu.MenuScreen;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

@UtilityClass
public class PlayerInventoryComponent implements QuickImports {
    private static final int MAX_FROZEN_INPUT_TICKS = 60;
    public final List<KeyBinding> moveKeys = List.of(mc.options.forwardKey, mc.options.backKey, mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey);
    public static final Script script = new Script(), postScript = new Script();
    private final Queue<Runnable> inventoryActions = new ArrayDeque<>();
    public boolean canMove = true;
    public int frozenInputTicks;
    private boolean automatedJump;
    private boolean inventoryActionRunning;
    private int inventoryLockTicks;
    private ClientPlayerEntity contextPlayer;
    private ClientWorld contextWorld;
    public void tick() {
        checkContext();
        updateScript(script);
        if (!canMove && script.isFinished()) releaseMoveKeys();
        updateInventoryActions();
        ScreenWalkInventorySync.runNextPendingAction();
    }

    public void postMotion() {
        checkContext();
        updateScript(postScript);
    }

    public void input(InputEvent e) {
        if (canMove) return;
        if (++frozenInputTicks > MAX_FROZEN_INPUT_TICKS) {
            abortInventoryScript(script);
            LoggerUtil.warn("Inventory operation timed out while movement was blocked");
            return;
        }
        e.inputNonePreservingSneak();
        if (automatedJump) e.setJumping(true);
    }

    public void setAutomatedJump(boolean jumping) {
        automatedJump = jumping;
    }

    public void addTask(Runnable task) {
        if (shouldQueueInventoryAction()) {
            inventoryActions.offer(() -> addTask(task));
            return;
        }

        inventoryActionRunning = true;
        if (script.isFinished() && MovingUtil.hasPlayerMovement()) {
            switch (ServerUtil.server) {
                case "FunTime" -> {
                    script.cleanup().addTickStep(0, () -> {
                        PlayerInventoryComponent.disableMoveKeys();
                        PlayerInventoryComponent.rotateToCamera();
                    }).addTickStep(1, () -> {
                        task.run();
                        enableMoveKeys();
                    });
                    inventoryActionRunning = false;
                    lockInventoryActions(1);
                    return;
                }
                case "SpookyTime", "CopyTime" -> {
                    script.cleanup().addTickStep(0, ()-> {
                                PlayerInventoryComponent.disableMoveKeys();
                                PlayerInventoryComponent.rotateToCamera();
                            }).addTickStep(1, task::run)
                            .addTickStep(2, PlayerInventoryComponent::enableMoveKeys);
                    inventoryActionRunning = false;
                    lockInventoryActions(1);
                    return;
                }
            }
        }
        script.addTickStep(0, PlayerInventoryComponent::rotateToCamera);
        postScript.cleanup().addTickStep(0, () -> {
            task.run();
            PlayerInventoryUtil.closeScreen(true);
        });
        inventoryActionRunning = false;
        lockInventoryActions(1);
    }

    public void addFunTimeTask(Runnable task) {
        if (shouldQueueInventoryAction()) {
            inventoryActions.offer(() -> addFunTimeTask(task));
            return;
        }

        inventoryActionRunning = true;
        script.cleanup().addTickStep(0, () -> {
            disableMoveKeys();
            rotateToCamera();
        }).addTickStep(1, () -> {
            task.run();
            enableMoveKeys();
        });
        inventoryActionRunning = false;
        lockInventoryActions(2);
    }

    public void runInventoryAction(Runnable action) {
        if (shouldQueueInventoryAction()) {
            inventoryActions.offer(action);
            return;
        }

        boolean alreadyRunning = inventoryActionRunning;
        inventoryActionRunning = true;
        try {
            action.run();
        } finally {
            inventoryActionRunning = alreadyRunning;
            lockInventoryActions(1);
        }
    }

    public void lockInventoryActions(int ticks) {
        checkContext();
        inventoryLockTicks = Math.max(inventoryLockTicks, ticks);
    }

    public void unlockInventoryActions() {
        inventoryLockTicks = 0;
    }

    public boolean isInventoryActionRunning() {
        return inventoryActionRunning;
    }

    public boolean isInventoryActionBusy() {
        checkContext();
        return inventoryActionRunning
                || inventoryLockTicks > 0
                || !script.isFinished()
                || !postScript.isFinished();
    }

    private void checkContext() {
        if (contextPlayer == mc.player && contextWorld == mc.world) return;
        contextPlayer = mc.player;
        contextWorld = mc.world;
        PlayerInventoryUtil.clearSearchCache();
        script.cleanup();
        postScript.cleanup();
        inventoryActions.clear();
        ScreenWalkInventorySync.clearPendingOperations();
        inventoryLockTicks = 0;
        inventoryActionRunning = false;
        automatedJump = false;
        releaseMoveKeys();
    }

    private boolean shouldQueueInventoryAction() {
        if (inventoryActionRunning) return false;
        var airStuck = ru.recoin.implement.features.modules.movement.AirStuck.getInstance();
        return isInventoryActionBusy() || (airStuck != null && !airStuck.prepareRakejTestInventoryAction());
    }

    private void updateInventoryActions() {
        if (inventoryLockTicks > 0) {
            inventoryLockTicks--;
        }

        if (isInventoryActionBusy() || inventoryActions.isEmpty()) {
            return;
        }

        runInventoryAction(inventoryActions.poll());
    }

    private void updateScript(Script targetScript) {
        if (targetScript.isFinished()) {
            return;
        }

        inventoryActionRunning = true;
        try {
            targetScript.update();
        } catch (RuntimeException | LinkageError failure) {
            abortInventoryScript(targetScript);
            LoggerUtil.error("Inventory operation failed", failure);
        } finally {
            inventoryActionRunning = false;
        }
    }

    private void abortInventoryScript(Script targetScript) {
        targetScript.cleanup();
        targetScript.setInterrupt(false);
        unlockInventoryActions();
        if (targetScript == script) {
            automatedJump = false;
            releaseMoveKeys();
        }
    }

    public void rotateToCamera() {
        if (ru.recoin.implement.features.modules.combat.Aura.getInstance() != null
                && ru.recoin.implement.features.modules.combat.Aura.getInstance().isState()
                && ru.recoin.implement.features.modules.combat.Aura.getInstance().getTarget() != null) {
            return;
        }
        Module module = new Module("InventoryComponent","Inventory Component", ModuleCategory.PLAYER);
        module.state = true;
        RotationController.INSTANCE.rotateTo(AngleUtil.cameraAngle(), RotationConfig.DEFAULT, TaskPriority.HIGH_IMPORTANCE_3, module);
    }

    public void disableMoveKeys() {
        canMove = false;
        frozenInputTicks = 0;
        unPressMoveKeys();
    }

    public void enableMoveKeys() {
        try {
            PlayerInventoryUtil.closeScreen(true);
        } finally {
            releaseMoveKeys();
        }
    }

    public void releaseMoveKeys() {
        boolean wasBlocked = !canMove;
        canMove = true;
        frozenInputTicks = 0;
        ScreenWalk screenWalk = ScreenWalk.getInstance();
        if (screenWalk != null) screenWalk.setExternalInventorySwapBlocked(false);
        if (wasBlocked) updateMoveKeys();
    }

    public void unPressMoveKeys() {
        moveKeys.forEach(keyBinding -> keyBinding.setPressed(false));
    }

    public void updateMoveKeys() {
        moveKeys.forEach(keyBinding -> keyBinding.setPressed(isBoundKeyPressed(keyBinding)));
    }

    public boolean isBoundKeyPressed(KeyBinding binding) {
        if (binding == null || !mc.isWindowFocused() || mc.getWindow() == null) return false;
        InputUtil.Key key = InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey());
        if (key.getCode() < 0) return false;
        return switch (key.getCategory()) {
            case MOUSE -> GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key.getCode()) == GLFW.GLFW_PRESS;
            case KEYSYM -> InputUtil.isKeyPressed(mc.getWindow(), key.getCode());
            case SCANCODE -> isScanCodePressed(key.getCode());
        };
    }

    private boolean isScanCodePressed(int scanCode) {
        for (int keyCode = GLFW.GLFW_KEY_SPACE; keyCode <= GLFW.GLFW_KEY_LAST; keyCode++) {
            if (GLFW.glfwGetKeyScancode(keyCode) == scanCode && InputUtil.isKeyPressed(mc.getWindow(), keyCode)) return true;
        }
        return false;
    }

    public boolean shouldSkipExecution() {
        return mc.currentScreen != null && !PlayerIntersectionUtil.isChat(mc.currentScreen) && !(mc.currentScreen instanceof SignEditScreen) && !(mc.currentScreen instanceof AnvilScreen)
                && !(mc.currentScreen instanceof AbstractCommandBlockScreen) && !(mc.currentScreen instanceof StructureBlockScreen) && !(mc.currentScreen instanceof MenuScreen);
    }
}
