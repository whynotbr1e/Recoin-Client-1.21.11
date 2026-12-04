package ru.recoin.common.navigation.mine;

import ru.recoin.core.Main;
import ru.recoin.api.event.EventHandler;
import ru.recoin.implement.events.block.BreakBlockEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;

public class MinePatternRecorder {
   private static final MinePatternRecorder INSTANCE = new MinePatternRecorder();
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private boolean recording = false;
   private String currentName = "mine_session";
   private MineRecordingData currentData;
   private int sessionTicks = 0;
   private int breakCount = 0;
   private long startTimestamp = 0L;
   private boolean hasPrevRot = false;
   private float prevYaw = 0.0F;
   private float prevPitch = 0.0F;
   private String pendingAction = "NONE";
   private BlockPos pendingActionPos = null;

   public static MinePatternRecorder getInstance() {
      return INSTANCE;
   }

   public static Path getRecordsDir() {
      MinecraftClient mc = MinecraftClient.getInstance();
      Path root = mc != null && mc.runDirectory != null ? mc.runDirectory.toPath() : Path.of("run");
      return root.resolve("recoin").resolve("mine").resolve("records");
   }

   public String start(String name) {
      if (this.recording) {
         return "Запись уже идёт: " + this.currentName;
      }

      String cleanName = name != null && !name.trim().isEmpty() ? name.trim() : "mine_" + System.currentTimeMillis();

      try {
         Path dir = getRecordsDir();
         Files.createDirectories(dir);
      } catch (Exception e) {
         return "Ошибка создания папки для записей: " + e.getMessage();
      }

      this.currentName = cleanName;
      this.startTimestamp = System.currentTimeMillis();
      this.currentData = new MineRecordingData(cleanName, this.startTimestamp);
      this.sessionTicks = 0;
      this.breakCount = 0;
      this.hasPrevRot = false;
      this.pendingAction = "NONE";
      this.pendingActionPos = null;
      this.recording = true;
      Main.getInstance().getEventManager().register(this);
      return null;
   }

   public MinePatternModel stop() {
      if (!this.recording) {
         return null;
      }

      this.recording = false;
      Main.getInstance().getEventManager().unregister(this);
      if (this.currentData != null) {
         this.currentData.setEndTime(System.currentTimeMillis());
         this.currentData.setTotalTicks(this.sessionTicks);
         this.currentData.setBreakCount(this.breakCount);

         try {
            Path file = getRecordsDir().resolve(this.currentName + ".json");
            this.currentData.save(file);
         } catch (Exception ignored) {
         }
      }

      return MineModelTrainer.study(this.currentName);
   }

   @EventHandler
   public void onBlockDestroyed(BreakBlockEvent event) {
      this.onBlockBreak(event.blockPos());
   }

   public void onBlockBreak(BlockPos pos) {
      if (this.recording) {
         this.pendingAction = "BREAK";
         this.pendingActionPos = pos;
         this.breakCount++;
      }
   }

   public void onTick() {
      if (this.recording && this.mc.player != null) {
         float yaw = this.mc.player.getYaw();
         float pitch = this.mc.player.getPitch();
         float dyaw = this.hasPrevRot ? MathHelper.wrapDegrees(yaw - this.prevYaw) : 0.0F;
         float dpitch = this.hasPrevRot ? pitch - this.prevPitch : 0.0F;
         this.prevYaw = yaw;
         this.prevPitch = pitch;
         this.hasPrevRot = true;
         float fwd = 0.0F;
         float strafe = 0.0F;
         boolean jumping = false;
         boolean sprinting = this.mc.player.isSprinting();
         if (this.mc.player.input != null && this.mc.player.input.playerInput != null) {
            if (this.mc.player.input.playerInput.forward()) {
               fwd++;
            }

            if (this.mc.player.input.playerInput.backward()) {
               fwd--;
            }

            if (this.mc.player.input.playerInput.left()) {
               strafe++;
            }

            if (this.mc.player.input.playerInput.right()) {
               strafe--;
            }

            jumping = this.mc.player.input.playerInput.jump();
         }

         String targetBlock = "none";
         float targetDist = 0.0F;
         float hitOffsetY = 0.5F;
         if (this.mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == Type.BLOCK && this.mc.world != null) {
            BlockPos bp = hit.getBlockPos();
            targetBlock = this.mc.world.getBlockState(bp).getBlock().getTranslationKey();
            targetDist = (float)Math.sqrt(this.mc.player.getEyePos().squaredDistanceTo(hit.getPos()));
            hitOffsetY = (float)(hit.getPos().y - bp.getY());
         }

         MineFrame frame = new MineFrame(
            System.currentTimeMillis(), yaw, pitch, dyaw, dpitch, fwd, strafe, jumping, sprinting, this.pendingAction, targetBlock, targetDist, hitOffsetY
         );
         if (this.currentData != null) {
            this.currentData.getFrames().add(frame);
         }

         this.pendingAction = "NONE";
         this.pendingActionPos = null;
         this.sessionTicks++;
      }
   }

   public boolean isRecording() {
      return this.recording;
   }

   public String getCurrentName() {
      return this.currentName;
   }

   public int getSessionTicks() {
      return this.sessionTicks;
   }

   public int getBreakCount() {
      return this.breakCount;
   }
}
