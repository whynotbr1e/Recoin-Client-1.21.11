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

public class MineRecordingData {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private String name;
   private long startTime;
   private long endTime;
   private int totalTicks;
   private int breakCount;
   private List<MineFrame> frames = new ArrayList<>();

   public MineRecordingData() {
   }

   public MineRecordingData(String name, long startTime) {
      this.name = name;
      this.startTime = startTime;
   }

   public void save(Path file) throws Exception {
      if (file.getParent() != null) {
         Files.createDirectories(file.getParent());
      }

      try (BufferedWriter writer = Files.newBufferedWriter(file, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
         GSON.toJson(this, writer);
      }
   }

   public static MineRecordingData load(Path file) throws Exception {
      if (!Files.exists(file)) {
         return null;
      }

      try (BufferedReader reader = Files.newBufferedReader(file)) {
         return (MineRecordingData)GSON.fromJson(reader, MineRecordingData.class);
      }
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public long getStartTime() {
      return this.startTime;
   }

   public void setStartTime(long startTime) {
      this.startTime = startTime;
   }

   public long getEndTime() {
      return this.endTime;
   }

   public void setEndTime(long endTime) {
      this.endTime = endTime;
   }

   public int getTotalTicks() {
      return this.totalTicks;
   }

   public void setTotalTicks(int totalTicks) {
      this.totalTicks = totalTicks;
   }

   public int getBreakCount() {
      return this.breakCount;
   }

   public void setBreakCount(int breakCount) {
      this.breakCount = breakCount;
   }

   public List<MineFrame> getFrames() {
      return this.frames;
   }

   public void setFrames(List<MineFrame> frames) {
      this.frames = frames;
   }
}
