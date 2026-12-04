package ru.recoin.common.navigation.mine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MineModelTrainer {
   public static MinePatternModel study(String recordingName) {
      return study(recordingName, recordingName);
   }

   public static MinePatternModel study(String recordingName, String targetModelName) {
      String cleanRecName = recordingName.replaceFirst("\\.json$", "");
      String cleanModelName = targetModelName != null && !targetModelName.trim().isEmpty() ? targetModelName.replaceFirst("\\.json$", "").trim() : cleanRecName;
      Path recFile = MinePatternRecorder.getRecordsDir().resolve(cleanRecName + ".json");
      if (!Files.exists(recFile)) {
         return null;
      }

      MineRecordingData data;
      try {
         data = MineRecordingData.load(recFile);
      } catch (Exception e) {
         return null;
      }

      if (data != null && data.getFrames() != null && !data.getFrames().isEmpty()) {
         List<MineFrame> frames = data.getFrames();
         int totalFrames = frames.size();
         List<Float> yawDeltas = new ArrayList<>();
         List<Float> pitchDeltas = new ArrayList<>();
         List<Float> aimingYawDeltas = new ArrayList<>();
         List<Float> aimingPitchDeltas = new ArrayList<>();
         List<Long> breakIntervals = new ArrayList<>();
         long targetAcquiredTime = 0L;
         String prevTargetBlock = "none";

         for (int i = 0; i < totalFrames; i++) {
            MineFrame f = frames.get(i);
            float absDyaw = Math.abs(f.getDyaw());
            float absDpitch = Math.abs(f.getDpitch());
            if (absDyaw > 0.01F) {
               yawDeltas.add(absDyaw);
            }

            if (absDpitch > 0.01F) {
               pitchDeltas.add(absDpitch);
            }

            if (f.getTargetBlock() != null && !f.getTargetBlock().isEmpty()) {
               if (absDyaw > 0.01F) {
                  aimingYawDeltas.add(absDyaw);
               }

               if (absDpitch > 0.01F) {
                  aimingPitchDeltas.add(absDpitch);
               }
            }

            if (!f.getTargetBlock().equals(prevTargetBlock)) {
               targetAcquiredTime = f.getTimestamp();
               prevTargetBlock = f.getTargetBlock();
            }

            if ("BREAK".equalsIgnoreCase(f.getAction()) && targetAcquiredTime > 0L) {
               long delay = f.getTimestamp() - targetAcquiredTime;
               if (delay >= 20L && delay <= 800L) {
                  breakIntervals.add(delay);
               }
            }
         }

         MinePatternModel model = new MinePatternModel();
         model.setModelName(cleanModelName);
         model.setSourceRecording(cleanRecName);
         model.setTrainedAt(System.currentTimeMillis());
         model.setDatasetTicks(totalFrames);
         model.setBreakSamples(Math.max(data.getBreakCount(), breakIntervals.size()));
         float avgYawSpd = average(aimingYawDeltas.isEmpty() ? yawDeltas : aimingYawDeltas, 30.0F);
         float maxYawSpd = percentile(aimingYawDeltas.isEmpty() ? yawDeltas : aimingYawDeltas, 0.95F, 60.0F);
         float avgPitchSpd = average(aimingPitchDeltas.isEmpty() ? pitchDeltas : aimingPitchDeltas, 22.0F);
         float maxPitchSpd = percentile(aimingPitchDeltas.isEmpty() ? pitchDeltas : aimingPitchDeltas, 0.95F, 45.0F);
         model.setAvgYawSpeed(Math.clamp(avgYawSpd * 2.2F, 15.0F, 75.0F));
         model.setMaxYawSpeed(Math.clamp(maxYawSpd * 2.0F, 25.0F, 110.0F));
         model.setAvgPitchSpeed(Math.clamp(avgPitchSpd * 2.2F, 12.0F, 55.0F));
         model.setMaxPitchSpeed(Math.clamp(maxPitchSpd * 2.0F, 20.0F, 85.0F));
         float yawSmooth = Math.clamp(1.0F - avgYawSpd / (maxYawSpd + 0.001F), 0.3F, 0.65F);
         model.setYawSmoothing(yawSmooth);
         model.setPitchSmoothing(Math.clamp(yawSmooth + 0.05F, 0.35F, 0.7F));
         model.setMicroJitter(0.12F);
         model.setGcdSensitivity(0.002F);
         long breakMean = averageLong(breakIntervals, 60L);
         long breakMin = minLong(breakIntervals, 30L);
         long breakMax = maxLong(breakIntervals, 150L);
         long breakStd = stdDevLong(breakIntervals, breakMean, 15L);
         model.setBreakDelayMeanMs(Math.clamp(breakMean, 30L, 250L));
         model.setBreakDelayMinMs(Math.clamp(breakMin, 20L, breakMean));
         model.setBreakDelayMaxMs(Math.clamp(breakMax, breakMean, 400L));
         model.setBreakDelayStdDevMs(Math.clamp(breakStd, 5L, 40L));

         try {
            model.save(cleanModelName);
         } catch (Exception ignored) {
         }

         return model;
      } else {
         return null;
      }
   }

   private static float average(List<Float> list, float def) {
      if (list != null && !list.isEmpty()) {
         double sum = 0.0;

         for (float v : list) {
            sum += v;
         }

         return (float)(sum / list.size());
      } else {
         return def;
      }
   }

   private static float percentile(List<Float> list, float p, float def) {
      if (list != null && !list.isEmpty()) {
         List<Float> sorted = new ArrayList<>(list);
         Collections.sort(sorted);
         int idx = (int)(p * (sorted.size() - 1));
         return sorted.get(Math.clamp(idx, 0, sorted.size() - 1));
      } else {
         return def;
      }
   }

   private static long averageLong(List<Long> list, long def) {
      if (list != null && !list.isEmpty()) {
         double sum = 0.0;

         for (long v : list) {
            sum += v;
         }

         return (long)(sum / list.size());
      } else {
         return def;
      }
   }

   private static long minLong(List<Long> list, long def) {
      if (list != null && !list.isEmpty()) {
         long min = Long.MAX_VALUE;

         for (long v : list) {
            min = Math.min(min, v);
         }

         return min;
      } else {
         return def;
      }
   }

   private static long maxLong(List<Long> list, long def) {
      if (list != null && !list.isEmpty()) {
         long max = Long.MIN_VALUE;

         for (long v : list) {
            max = Math.max(max, v);
         }

         return max;
      } else {
         return def;
      }
   }

   private static long stdDevLong(List<Long> list, long mean, long def) {
      if (list != null && list.size() >= 2) {
         double sumSq = 0.0;

         for (long v : list) {
            double d = v - mean;
            sumSq += d * d;
         }

         return (long)Math.sqrt(sumSq / (list.size() - 1));
      } else {
         return def;
      }
   }
}
