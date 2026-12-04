package ru.recoin.common.navigation;

import ru.recoin.api.event.EventHandler;
import ru.recoin.core.Main;
import ru.recoin.implement.events.player.TickEvent;
import ru.recoin.implement.features.modules.movement.Baritone;
import ru.recoin.common.navigation.control.NavMovementController;
import ru.recoin.common.navigation.control.NavRotationController;
import ru.recoin.common.navigation.pathfinding.PathNode;
import ru.recoin.common.navigation.recording.NavRecorder;
import ru.recoin.common.navigation.render.PathRenderer;
import ru.recoin.common.navigation.tasks.CreeperFarmTask;
import ru.recoin.common.navigation.tasks.CreeperHuntTask;
import ru.recoin.common.navigation.tasks.NavTask;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.text.Text;
import net.minecraft.util.PlayerInput;

public class NavigationManager {
   private static final NavigationManager INSTANCE = new NavigationManager();
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private NavMovementController movementController = new NavMovementController();
   private NavRotationController rotationController = new NavRotationController();
   private final NavRecorder recorder = new NavRecorder();
   private final PathRenderer pathRenderer = new PathRenderer();
   private NavTask currentTask;
   private boolean baritoneFreeLookActive;
   private static boolean initialized;
   private boolean processingSession;
   private boolean quiet;
   private boolean paused;

   public static NavigationManager.Session emptySession() {
      return new NavigationManager.Session(null, new NavMovementController(), new NavRotationController());
   }

   public NavigationManager.Session exchangeSession(NavigationManager.Session session) {
      NavigationManager.Session previous = new NavigationManager.Session(this.currentTask, this.movementController, this.rotationController);
      this.currentTask = session.task();
      this.movementController = session.movement();
      this.rotationController = session.rotation();
      this.baritoneFreeLookActive = false;
      return previous;
   }

   public static void init() {
      if (!initialized && Main.getInstance() != null && Main.getInstance().getEventManager() != null) {
         Main.getInstance().getEventManager().register(INSTANCE);
         Main.getInstance().getEventManager().register(INSTANCE.pathRenderer);
         initialized = true;
      }
   }

   public static NavigationManager getInstance() {
      if (!initialized) {
         init();
      }

      return INSTANCE;
   }

   public void startTaskSilently(NavTask task) {
      this.startTask(task, true);
   }

   public void startTask(NavTask task) {
      this.startTask(task, false);
   }

   private void startTask(NavTask task, boolean quiet) {
      if (this.currentTask != null) {
         this.currentTask.onStop();
      }

      this.currentTask = task;
      this.quiet = quiet;
      this.paused = false;
      if (task != null) {
         if (Baritone.INSTANCE != null && !Baritone.INSTANCE.isState()) {
            Baritone.INSTANCE.setState(true);
         }

         this.updateFreeLookState(true);
         task.onStart();
         this.printMessage("§aНачата задача: §f" + task.getName());
      } else {
         this.updateFreeLookState(false);
      }
   }

   public void stopTask() {
      if (this.currentTask != null) {
         this.currentTask.onStop();
         this.printMessage("§7Задача остановлена: §f" + this.currentTask.getName());
         this.currentTask = null;
      }

      this.movementController.reset();
      this.rotationController.reset();
      this.updateFreeLookState(false);
   }

   public void failTask(String reason) {
      if (this.currentTask != null) {
         this.printMessage("§c" + reason + ": §f" + this.currentTask.getName());
         this.currentTask.onStop();
         this.currentTask = null;
      }

      this.movementController.reset();
      this.rotationController.reset();
      this.updateFreeLookState(false);
   }

   @EventHandler
   public void onUpdate(TickEvent event) {
      this.onTick();
   }

   public void onTick() {
      if (this.mc.player != null && this.mc.world != null && this.mc.player.isAlive()) {
         if (this.paused && this.currentTask != null) {
            this.recorder.onTick();
            return;
         }

         if (this.currentTask != null) {
            this.updateFreeLookState(true);
            this.currentTask.onTick();
            if (this.movementController.isActive()) {
               this.movementController.update(this.rotationController);
            }

            if (this.currentTask != null && this.currentTask.isFinished()) {
               this.printMessage("§aЗадача завершена: §f" + this.currentTask.getName());
               this.currentTask.onStop();
               this.currentTask = null;
               this.movementController.reset();
               this.rotationController.reset();
               this.updateFreeLookState(false);
            }
         } else if (this.movementController.isActive() || this.rotationController.isActive() || this.baritoneFreeLookActive) {
            this.movementController.reset();
            this.rotationController.reset();
            this.updateFreeLookState(false);
         }

         this.recorder.onTick();
      } else {
         if (this.currentTask != null) {
            this.stopTask();
         } else if (this.baritoneFreeLookActive) {
            this.updateFreeLookState(false);
         }
      }
   }

   private void updateFreeLookState(boolean shouldBeActiveIfAllowed) {
      if (!processingSession) {
         boolean shouldBeActive = shouldBeActiveIfAllowed
            && (
               Baritone.INSTANCE == null
                  || Baritone.INSTANCE.freeLook.isValue()
                  || this.currentTask instanceof CreeperFarmTask
                  || this.currentTask instanceof CreeperHuntTask
            );
         if (shouldBeActive && !this.baritoneFreeLookActive) {
            this.baritoneFreeLookActive = true;
            FreeLookStorage.setActive("baritone", true);
         } else if (!shouldBeActive && this.baritoneFreeLookActive) {
            this.baritoneFreeLookActive = false;
            FreeLookStorage.setActive("baritone", false);
         }
      }
   }

   public void onMoveInput(NavMoveInput event) {
      if (this.currentTask != null && !this.paused) {
         this.currentTask.onMoveInput(event);
         if (this.movementController.isActive()) {
            this.movementController.onMoveInput(event);
         }

         if (this.currentTask != null) {
            this.currentTask.afterMoveInput(event);
         }
      }
   }

   public static boolean isEatingBusy() {
      MinecraftClient client = MinecraftClient.getInstance();
      return client.player != null && client.player.isUsingItem() && client.player.getActiveItem().contains(DataComponentTypes.FOOD);
   }

   public PlayerInput applyInput(PlayerInput input) {
      NavMoveInput event = new NavMoveInput(
         input.forward() == input.backward() ? 0.0F : (input.forward() ? 1.0F : -1.0F),
         input.left() == input.right() ? 0.0F : (input.left() ? 1.0F : -1.0F),
         input.jump(),
         input.sneak(),
         input.sprint()
      );
      this.onMoveInput(event);
      return new PlayerInput(
         event.getForward() > 0.0F, event.getForward() < 0.0F, event.getStrafe() > 0.0F, event.getStrafe() < 0.0F, event.isJump(), event.isSneak(), event.isSprint()
      );
   }

   public void printMessage(String text) {
      if (this.mc.player != null && !this.quiet) {
         this.mc.player.sendMessage(Text.literal("§b§lBaritone §7» " + text), false);
      }
   }

   public void setPaused(boolean paused) {
      this.paused = paused;
   }

   public boolean isPaused() {
      return this.paused;
   }

   public void setProcessingSession(boolean processingSession) {
      this.processingSession = processingSession;
   }

   public boolean isNavigating() {
      return this.currentTask != null && !this.currentTask.isFinished();
   }

   public NavMovementController getMovementController() {
      return this.movementController;
   }

   public NavRotationController getRotationController() {
      return this.rotationController;
   }

   public NavRecorder getRecorder() {
      return this.recorder;
   }

   public PathRenderer getPathRenderer() {
      return this.pathRenderer;
   }

   public NavTask getCurrentTask() {
      return this.currentTask;
   }

   public List<PathNode> getCurrentPath() {
      if (this.currentTask != null && this.currentTask.getPath() != null) {
         return this.currentTask.getPath();
      } else {
         return this.movementController.getCurrentPath() != null ? this.movementController.getCurrentPath() : Collections.emptyList();
      }
   }

   public record Session(NavTask task, NavMovementController movement, NavRotationController rotation) {
   }
}
