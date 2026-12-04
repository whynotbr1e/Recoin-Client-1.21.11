package ru.recoin.common.navigation.mine;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.MinecraftClient;

public class MinePatternModel {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private String modelName = "default";
   private String sourceRecording = "builtin";
   private long trainedAt = System.currentTimeMillis();
   private int datasetTicks = 1200;
   private int breakSamples = 50;
   private float avgYawSpeed = 32.0F;
   private float maxYawSpeed = 65.0F;
   private float avgPitchSpeed = 24.0F;
   private float maxPitchSpeed = 48.0F;
   private float yawSmoothing = 0.45F;
   private float pitchSmoothing = 0.48F;
   private float gcdSensitivity = 0.002F;
   private float microJitter = 0.12F;
   private float aimOffsetY = 0.5F;
   private float aimTolerance = 30.0F;
   private long breakDelayMeanMs = 60L;
   private long breakDelayMinMs = 40L;
   private long breakDelayMaxMs = 120L;
   private long breakDelayStdDevMs = 15L;
   private float forwardSpeed = 1.0F;
   private boolean preferSprint = true;
   private float turnSlowdown = 0.7F;

   public static Path getModelsDir() {
      MinecraftClient mc = MinecraftClient.getInstance();
      Path root = mc != null && mc.runDirectory != null ? mc.runDirectory.toPath() : Path.of("run");
      return root.resolve("recoin").resolve("mine").resolve("models");
   }

   public void save(String name) throws Exception {
      this.modelName = name;
      Path dir = getModelsDir();
      Files.createDirectories(dir);
      Path file = dir.resolve(name + ".json");

      try (BufferedWriter writer = Files.newBufferedWriter(file, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
         GSON.toJson(this, writer);
      }
   }

   public static MinePatternModel load(String name) throws Exception {
      String cleanName = name.replaceFirst("\\.json$", "");
      Path file = getModelsDir().resolve(cleanName + ".json");
      if (!Files.exists(file)) {
         return null;
      }

      try (BufferedReader reader = Files.newBufferedReader(file)) {
         return (MinePatternModel)GSON.fromJson(reader, MinePatternModel.class);
      }
   }

   public static List<String> listModels() {
      List<String> list = new ArrayList<>();
      Path dir = getModelsDir();
      if (!Files.exists(dir)) {
         return list;
      }

      try (Stream<Path> stream = Files.list(dir)) {
         stream.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().forEach(p -> {
            String name = p.getFileName().toString().replaceFirst("\\.json$", "");

            try {
               MinePatternModel m = load(name);
               if (m != null) {
                  list.add(name + " · " + m.getBreakSamples() + " блоков (" + m.getDatasetTicks() / 20 + "s)");
               } else {
                  list.add(name);
               }
            } catch (Exception e) {
               list.add(name);
            }
         });
      } catch (Exception ignored) {
      }

      return list;
   }

   public String getModelName() {
      return this.modelName;
   }

   public void setModelName(String modelName) {
      this.modelName = modelName;
   }

   public String getSourceRecording() {
      return this.sourceRecording;
   }

   public void setSourceRecording(String sourceRecording) {
      this.sourceRecording = sourceRecording;
   }

   public long getTrainedAt() {
      return this.trainedAt;
   }

   public void setTrainedAt(long trainedAt) {
      this.trainedAt = trainedAt;
   }

   public int getDatasetTicks() {
      return this.datasetTicks;
   }

   public void setDatasetTicks(int datasetTicks) {
      this.datasetTicks = datasetTicks;
   }

   public int getBreakSamples() {
      return this.breakSamples;
   }

   public void setBreakSamples(int breakSamples) {
      this.breakSamples = breakSamples;
   }

   public float getAvgYawSpeed() {
      return this.avgYawSpeed;
   }

   public void setAvgYawSpeed(float avgYawSpeed) {
      this.avgYawSpeed = avgYawSpeed;
   }

   public float getMaxYawSpeed() {
      return this.maxYawSpeed;
   }

   public void setMaxYawSpeed(float maxYawSpeed) {
      this.maxYawSpeed = maxYawSpeed;
   }

   public float getAvgPitchSpeed() {
      return this.avgPitchSpeed;
   }

   public void setAvgPitchSpeed(float avgPitchSpeed) {
      this.avgPitchSpeed = avgPitchSpeed;
   }

   public float getMaxPitchSpeed() {
      return this.maxPitchSpeed;
   }

   public void setMaxPitchSpeed(float maxPitchSpeed) {
      this.maxPitchSpeed = maxPitchSpeed;
   }

   public float getYawSmoothing() {
      return this.yawSmoothing;
   }

   public void setYawSmoothing(float yawSmoothing) {
      this.yawSmoothing = yawSmoothing;
   }

   public float getPitchSmoothing() {
      return this.pitchSmoothing;
   }

   public void setPitchSmoothing(float pitchSmoothing) {
      this.pitchSmoothing = pitchSmoothing;
   }

   public float getGcdSensitivity() {
      return this.gcdSensitivity;
   }

   public void setGcdSensitivity(float gcdSensitivity) {
      this.gcdSensitivity = gcdSensitivity;
   }

   public float getMicroJitter() {
      return this.microJitter;
   }

   public void setMicroJitter(float microJitter) {
      this.microJitter = microJitter;
   }

   public float getAimOffsetY() {
      return this.aimOffsetY;
   }

   public void setAimOffsetY(float aimOffsetY) {
      this.aimOffsetY = aimOffsetY;
   }

   public float getAimTolerance() {
      return this.aimTolerance;
   }

   public void setAimTolerance(float aimTolerance) {
      this.aimTolerance = aimTolerance;
   }

   public long getBreakDelayMeanMs() {
      return this.breakDelayMeanMs;
   }

   public void setBreakDelayMeanMs(long breakDelayMeanMs) {
      this.breakDelayMeanMs = breakDelayMeanMs;
   }

   public long getBreakDelayMinMs() {
      return this.breakDelayMinMs;
   }

   public void setBreakDelayMinMs(long breakDelayMinMs) {
      this.breakDelayMinMs = breakDelayMinMs;
   }

   public long getBreakDelayMaxMs() {
      return this.breakDelayMaxMs;
   }

   public void setBreakDelayMaxMs(long breakDelayMaxMs) {
      this.breakDelayMaxMs = breakDelayMaxMs;
   }

   public long getBreakDelayStdDevMs() {
      return this.breakDelayStdDevMs;
   }

   public void setBreakDelayStdDevMs(long breakDelayStdDevMs) {
      this.breakDelayStdDevMs = breakDelayStdDevMs;
   }

   public float getForwardSpeed() {
      return this.forwardSpeed;
   }

   public void setForwardSpeed(float forwardSpeed) {
      this.forwardSpeed = forwardSpeed;
   }

   public boolean isPreferSprint() {
      return this.preferSprint;
   }

   public void setPreferSprint(boolean preferSprint) {
      this.preferSprint = preferSprint;
   }

   public float getTurnSlowdown() {
      return this.turnSlowdown;
   }

   public void setTurnSlowdown(float turnSlowdown) {
      this.turnSlowdown = turnSlowdown;
   }
}
