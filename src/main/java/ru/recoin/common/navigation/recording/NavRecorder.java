package ru.recoin.common.navigation.recording;

import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.common.navigation.control.GCDUtil;
import ru.recoin.common.navigation.pathfinding.PathNode;
import java.io.BufferedWriter;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class NavRecorder {
   private static final int FLUSH_INTERVAL = 256;
   public static final int REQUIRED_TICKS = 12000;
   private static final double TICKS_PER_MINUTE = 1200.0;
   private static final String CSV_HEADER = "t,x,y,z,vx,vy,vz,yaw,pitch,dyaw,dpitch,gcd,tyaw,tpitch,ryaw,rpitch,dist,hdist,ground,water,sprint,sneak,jump,fwd,strafe,mining\n";
   private final MinecraftClient mc = MinecraftClient.getInstance();
   private BufferedWriter writer;
   private Path currentFile;
   private String currentName = "walk";
   private boolean recording;
   private int sessionRecordedTicks;
   private int flushCounter;
   private boolean hasPrevRot;
   private float prevYaw;
   private float prevPitch;

   public static Path getDataDir() {
      MinecraftClient mc = MinecraftClient.getInstance();
      Path root = mc != null && mc.runDirectory != null ? mc.runDirectory.toPath() : Path.of("run");
      return root.resolve("recoin").resolve("nav").resolve("data");
   }

   public String start(String name) {
      if (this.recording) {
         return "Запись навигации уже идёт: " + this.currentName;
      }

      try {
         Path dir = getDataDir();
         Files.createDirectories(dir);
         Path file = dir.resolve(name + ".csv");
         boolean isNew = !Files.isRegularFile(file) || Files.size(file) == 0L;
         if (!isNew) {
            truncateBrokenTail(file);
         }

         this.writer = Files.newBufferedWriter(file, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
         if (isNew) {
            this.writer
               .write("t,x,y,z,vx,vy,vz,yaw,pitch,dyaw,dpitch,gcd,tyaw,tpitch,ryaw,rpitch,dist,hdist,ground,water,sprint,sneak,jump,fwd,strafe,mining\n");
         }

         this.currentFile = file;
      } catch (Exception exception) {
         return "Не удалось открыть файл " + name + ".csv";
      }

      this.currentName = name;
      this.flushCounter = 0;
      this.sessionRecordedTicks = 0;
      this.hasPrevRot = false;
      this.recording = true;
      return null;
   }

   public String stop() {
      if (!this.recording) {
         return "Запись навигации не идёт.";
      }

      this.recording = false;
      this.closeWriter();
      int totalInFile = this.currentFile == null ? this.sessionRecordedTicks : getFileTicks(this.currentFile);
      String missing = getMissingTimeString(totalInFile);
      return this.currentName
         + ".csv: +"
         + formatMinutes(this.sessionRecordedTicks)
         + " за сессию, всего "
         + formatMinutes(totalInFile)
         + " ("
         + rateMinutes(totalInFile)
         + ")"
         + (missing == null ? " [Готово для модели!]" : ". До 10 мин не хватает: " + missing);
   }

   public void onTick() {
      if (this.recording && this.mc.player != null && this.mc.world != null && this.writer != null) {
         float yaw = this.mc.player.getYaw();
         float pitch = this.mc.player.getPitch();
         float dyaw = this.hasPrevRot ? MathHelper.wrapDegrees(yaw - this.prevYaw) : 0.0F;
         float dpitch = this.hasPrevRot ? pitch - this.prevPitch : 0.0F;
         this.prevYaw = yaw;
         this.prevPitch = pitch;
         this.hasPrevRot = true;
         Vec3d pos = this.mc.player.getEntityPos();
         Vec3d vel = this.mc.player.getVelocity();
         float targetYaw = yaw;
         float targetPitch = pitch;
         double dist = 0.0;
         double hdist = 0.0;
         PathNode node = NavigationManager.getInstance().getMovementController().getCurrentNode();
         if (node != null) {
            BlockPos bpos = node.getPos();
            Vec3d targetVec = new Vec3d(bpos.getX() + 0.5, bpos.getY() + 0.5, bpos.getZ() + 0.5);
            double dx = targetVec.x - this.mc.player.getX();
            double dy = targetVec.y - this.mc.player.getEyeY();
            double dz = targetVec.z - this.mc.player.getZ();
            hdist = Math.hypot(dx, dz);
            dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            targetYaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
            targetPitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.max(0.001, hdist))));
         }

         float relYaw = MathHelper.wrapDegrees(targetYaw - yaw);
         float relPitch = targetPitch - pitch;
         float gcd = GCDUtil.getGCDValue();
         float fwd = 0.0F;
         float strafe = 0.0F;
         boolean jumping = false;
         boolean sneaking = false;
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
            sneaking = this.mc.player.input.playerInput.sneak();
         }

         boolean sprinting = this.mc.player.isSprinting();
         boolean onGround = this.mc.player.isOnGround();
         boolean inWater = this.mc.player.isTouchingWater();
         boolean mining = this.mc.options.attackKey.isPressed();

         try {
            this.writer
               .write(
                  String.format(
                     Locale.ROOT,
                     "%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f,%.2f,%.2f,%.2f,%.6f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%d,%d,%d,%d,%d,%.1f,%.1f,%d\n",
                     this.sessionRecordedTicks,
                     pos.x,
                     pos.y,
                     pos.z,
                     vel.x,
                     vel.y,
                     vel.z,
                     yaw,
                     pitch,
                     dyaw,
                     dpitch,
                     gcd,
                     targetYaw,
                     targetPitch,
                     relYaw,
                     relPitch,
                     dist,
                     hdist,
                     onGround ? 1 : 0,
                     inWater ? 1 : 0,
                     sprinting ? 1 : 0,
                     sneaking ? 1 : 0,
                     jumping ? 1 : 0,
                     fwd,
                     strafe,
                     mining ? 1 : 0
                  )
               );
            this.sessionRecordedTicks++;
            if (++this.flushCounter >= 256) {
               this.flushCounter = 0;
               this.writer.flush();
            }
         } catch (Exception e) {
            this.closeWriter();
         }
      }
   }

   private static void truncateBrokenTail(Path path) {
      try (FileChannel fileChannel = FileChannel.open(path, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
         long size = fileChannel.size();
         ByteBuffer byteBuffer = ByteBuffer.allocate((int)Math.min(size, 8192L));
         fileChannel.read(byteBuffer, size - byteBuffer.capacity());
         byte[] bytes = byteBuffer.array();

         for (int i = bytes.length - 1; i >= 0; i--) {
            if (bytes[i] == 10) {
               long validSize = size - bytes.length + i + 1L;
               if (validSize < size) {
                  fileChannel.truncate(validSize);
               }

               return;
            }
         }
      } catch (Exception ignored) {
      }
   }

   private void closeWriter() {
      try {
         if (this.writer != null) {
            this.writer.flush();
            this.writer.close();
         }
      } catch (Exception ignored) {
      }

      this.writer = null;
   }

   public static String formatMinutes(int ticks) {
      return String.format(Locale.ROOT, "%.1f мин", ticks / 1200.0);
   }

   public static String getMissingTimeString(int ticks) {
      return ticks >= 12000 ? null : formatMinutes(12000 - ticks);
   }

   public static String rateMinutes(int ticks) {
      if (ticks < 3600) {
         return "мало";
      } else if (ticks < 7200) {
         return "маловато";
      } else if (ticks < 12000) {
         return "почти готово";
      } else {
         return ticks < 24000 ? "нормально" : "отлично";
      }
   }

   public static List<String> listDatasets() {
      List<String> list = new ArrayList<>();

      try (Stream<Path> stream = Files.list(getDataDir())) {
         stream.filter(p -> p.getFileName().toString().endsWith(".csv")).sorted().forEach(p -> {
            int ticks = getFileTicks(p);
            list.add(p.getFileName().toString().replaceFirst("\\.csv$", "") + " · " + formatMinutes(ticks) + " · " + rateMinutes(ticks));
         });
      } catch (Exception ignored) {
      }

      return list;
   }

   private static int getFileTicks(Path path) {
      int valid = 0;

      try (Stream<String> lines = Files.lines(path)) {
         Iterator<String> it = lines.iterator();

         while (it.hasNext()) {
            String line = it.next();
            if (!line.isBlank() && !line.startsWith("t,")) {
               valid++;
            }
         }
      } catch (Exception ignored) {
      }

      return valid;
   }

   public boolean isRecording() {
      return this.recording;
   }

   public String getCurrentName() {
      return this.currentName;
   }

   public int getSessionRecordedTicks() {
      return this.sessionRecordedTicks;
   }
}
