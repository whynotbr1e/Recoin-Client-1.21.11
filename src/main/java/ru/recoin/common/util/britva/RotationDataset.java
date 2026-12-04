package ru.recoin.common.util.britva;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class RotationDataset {
   private static final String BUNDLED_RESOURCE = "/assets/recoin/patterns/mining_rotations.csv";
   static final String LEGACY_HEADER = "yaw,pitch,distance,targetSpeed,critical,fallDistance,targetHealth,attackCooldown,yawSpeed,pitchSpeed";
   public static final String RECORDED_HEADER = "tick,errYaw,errPitch,distance,targetSpeed,targetYawSpeed,targetPitchSpeed,critical,fallDistance,targetHealth,attackCooldown,stepYaw,stepPitch";
   private static final float floatValue8 = 17.0F;
   private static final float floatValue2 = 25.0F;
   private static final float floatValue5 = 3.0F;
   private static final float floatValue9 = 0.25F;
   private static final float floatValue = 1.6F;
   private static final float floatValue4 = 1.2F;
   private static final float floatValue7 = 0.6F;
   private static final float floatValue6 = 0.5F;
   private static final float floatValue3 = 0.4F;
   private final RotationSample[] samples;
   private final int formatVersion;
   private static final String RESOURCE_LOOKUP_PATH = "/assets/recoin/patterns/mining_rotations.csv";
   private static final String UNREADABLE_FILE_MESSAGE = "файл нечитаем: ";
   private static final String EMPTY_FILE_MESSAGE = "файл пуст";
   private static final String MIXED_FORMAT_MESSAGE = "в файле смешаны форматы: с некоторого места идёт v";
   private static final String PREFIX_FORMAT_MESSAGE = ", прочитано только начало (v";
   private static final String FORMAT_MESSAGE_SUFFIX = ")";
   private static final String CSV_SEPARATOR = ",";
   private static final int HEADER_BOM = 65279;
   private static final String RECORDED_FORMAT_HEADER = "tick,errYaw,errPitch,distance,targetSpeed,targetYawSpeed,targetPitchSpeed,critical,fallDistance,targetHealth,attackCooldown,stepYaw,stepPitch";
   private static final String LEGACY_FORMAT_HEADER = "yaw,pitch,distance,targetSpeed,critical,fallDistance,targetHealth,attackCooldown,yawSpeed,pitchSpeed";
   private static final String FALSE_NUMERIC_LITERAL = "0";
   private static final String FALSE_WORD_LITERAL = "false";
   private static final float INITIAL_NEAREST_DISTANCE = Float.MAX_VALUE;
   private static final float SAMPLING_DISTANCE_EPSILON = 0.05F;
   private static final float YAW_ERROR_SCALE = 17.0F;
   private static final float PITCH_ERROR_SCALE = 25.0F;
   private static final float DISTANCE_SCALE = 3.0F;
   private static final float TARGET_SPEED_SCALE = 0.25F;
   private static final float YAW_ERROR_WEIGHT = 1.6F;
   private static final float PITCH_ERROR_WEIGHT = 1.2F;
   private static final float DISTANCE_WEIGHT = 0.6F;
   private static final float TARGET_SPEED_WEIGHT = 0.5F;
   private static final float CRITICAL_WEIGHT = 0.4F;

   private static int detectFormatVersion(String header) {
      if (RECORDED_FORMAT_HEADER.equals(header)) {
         return 2;
      } else {
         return LEGACY_FORMAT_HEADER.equals(header) ? 1 : 0;
      }
   }

   public int size() {
      return this.samples.length;
   }

   public int getFormatVersion() {
      return this.formatVersion;
   }

   private static RotationDataset load(InputStream input, StringBuilder diagnostics) throws IOException {
      List<RotationSample> samples = new ArrayList<>(24000);

      int formatVersion;
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
         String header = normalizeHeader(reader.readLine());
         formatVersion = detectFormatVersion(header);
         if (formatVersion == 0) {
            if (diagnostics != null) {
               diagnostics.append(
                  header != null && !header.isEmpty() ? "заголовок не опознан: " + header : EMPTY_FILE_MESSAGE
               );
            }

            return null;
         }

         String line;
         while ((line = reader.readLine()) != null) {
            if (!line.isEmpty()) {
               int lineFormat = detectFormatVersion(line.trim());
               if (lineFormat != formatVersion) {
                  if (lineFormat != 0) {
                     if (diagnostics != null) {
                        diagnostics.append(MIXED_FORMAT_MESSAGE)
                           .append(lineFormat)
                           .append(PREFIX_FORMAT_MESSAGE)
                           .append(formatVersion)
                           .append(FORMAT_MESSAGE_SUFFIX);
                     }
                     break;
                  }

                  String[] columns = line.split(CSV_SEPARATOR);
                  RotationSample sample = formatVersion == 2
                     ? parseRecordedSample(columns)
                     : parseLegacySample(columns);
                  if (sample != null) {
                     samples.add(sample);
                  }
               }
            }
         }
      }

      return new RotationDataset(samples.toArray(new RotationSample[0]), formatVersion);
   }

   public RotationSample sampleNearest(
      float yawError,
      float pitchError,
      float distance,
      float targetSpeed,
      boolean critical,
      int neighborCount,
      Random random
   ) {
      int sampleIndex = this.sampleNearestIndex(
         yawError,
         pitchError,
         distance,
         targetSpeed,
         critical,
         neighborCount,
         random
      );
      return sampleIndex < 0 ? null : this.samples[sampleIndex];
   }

   private RotationDataset(RotationSample[] samples, int formatVersion) {
      this.samples = samples;
      this.formatVersion = formatVersion;
   }

   public RotationSample getCyclic(int index) {
      return this.samples[(index % this.samples.length + this.samples.length) % this.samples.length];
   }

   private static String normalizeHeader(String header) {
      if (header == null) {
         return null;
      }

      if (!header.isEmpty() && header.charAt(0) == HEADER_BOM) {
         header = header.substring(1);
      }

      return header.trim().replace(",isCritical,", ",critical,");
   }

   private static RotationSample parseLegacySample(String[] columns) {
      return columns.length < 10
         ? null
         : new RotationSample(
            parseFloat(columns[0]),
            parseFloat(columns[1]),
            parseFloat(columns[2]),
            parseFloat(columns[3]),
            parseBoolean(columns[4]),
            parseFloat(columns[5]),
            parseFloat(columns[6]),
            parseFloat(columns[7]),
            parseFloat(columns[8]),
            parseFloat(columns[9])
         );
   }

   private static RotationSample parseRecordedSample(String[] columns) {
      return columns.length < 13
         ? null
         : new RotationSample(
            (int)parseFloat(columns[0]),
            parseFloat(columns[1]),
            parseFloat(columns[2]),
            parseFloat(columns[3]),
            parseFloat(columns[4]),
            parseFloat(columns[5]),
            parseFloat(columns[6]),
            parseBoolean(columns[7]),
            parseFloat(columns[8]),
            parseFloat(columns[9]),
            parseFloat(columns[10]),
            parseFloat(columns[11]),
            parseFloat(columns[12])
         );
   }

   public int sampleNearestIndex(
      float yawError,
      float pitchError,
      float distance,
      float targetSpeed,
      boolean critical,
      int neighborCount,
      Random random
   ) {
      if (this.samples.length == 0) {
         return -1;
      }

      neighborCount = Math.max(1, Math.min(neighborCount, this.samples.length));
      float[] nearestDistances = new float[neighborCount];
      int[] nearestIndices = new int[neighborCount];
      Arrays.fill(nearestDistances, INITIAL_NEAREST_DISTANCE);
      Arrays.fill(nearestIndices, -1);

      for (int sampleIndex = 0; sampleIndex < this.samples.length; sampleIndex++) {
         float featureDistance = this.featureDistance(
            this.samples[sampleIndex],
            yawError,
            pitchError,
            distance,
            targetSpeed,
            critical
         );
         if (featureDistance < nearestDistances[neighborCount - 1]) {
            int insertIndex;
            for (insertIndex = neighborCount - 1;
               insertIndex > 0 && nearestDistances[insertIndex - 1] > featureDistance;
               insertIndex--
            ) {
               nearestDistances[insertIndex] = nearestDistances[insertIndex - 1];
               nearestIndices[insertIndex] = nearestIndices[insertIndex - 1];
            }

            nearestDistances[insertIndex] = featureDistance;
            nearestIndices[insertIndex] = sampleIndex;
         }
      }

      float totalWeight = 0.0F;
      float[] weights = new float[neighborCount];

      for (int weightIndex = 0;
         weightIndex < neighborCount && nearestIndices[weightIndex] >= 0;
         weightIndex++
      ) {
         weights[weightIndex] = 1.0F / (nearestDistances[weightIndex] + SAMPLING_DISTANCE_EPSILON);
         totalWeight += weights[weightIndex];
      }

      float selectionWeight = random.nextFloat() * totalWeight;

      for (int selectionIndex = 0;
         selectionIndex < neighborCount && nearestIndices[selectionIndex] >= 0;
         selectionIndex++
      ) {
         selectionWeight -= weights[selectionIndex];
         if (selectionWeight <= 0.0F) {
            return nearestIndices[selectionIndex];
         }
      }

      return nearestIndices[0];
   }

   public static RotationDataset loadBundled() {
      try (InputStream input = RotationDataset.class.getResourceAsStream(RESOURCE_LOOKUP_PATH)) {
         return input == null ? null : load(input, null);
      } catch (IOException readFailure) {
         return null;
      }
   }

   private static boolean parseBoolean(String value) {
      String trimmedValue = value.trim();
      return !FALSE_NUMERIC_LITERAL.equals(trimmedValue) && !FALSE_WORD_LITERAL.equalsIgnoreCase(trimmedValue);
   }

   public static RotationDataset load(File file) {
      return load(file, null);
   }

   private static float parseFloat(String value) {
      try {
         return Float.parseFloat(value.trim());
      } catch (NumberFormatException parseFailure) {
         return 0.0F;
      }
   }

   public static RotationDataset load(File file, StringBuilder diagnostics) {
      if (file != null && file.isFile()) {
         try (InputStream input = new FileInputStream(file)) {
            return load(input, diagnostics);
         } catch (IOException readFailure) {
            if (diagnostics != null) {
               diagnostics.append(UNREADABLE_FILE_MESSAGE).append(readFailure.getMessage());
            }

            return null;
         }
      } else {
         return null;
      }
   }

   private float featureDistance(
      RotationSample sample,
      float yawError,
      float pitchError,
      float distance,
      float targetSpeed,
      boolean critical
   ) {
      float yawDelta = (sample.yawError - yawError) / YAW_ERROR_SCALE;
      float pitchDelta = (sample.pitchError - pitchError) / PITCH_ERROR_SCALE;
      float distanceDelta = (sample.distance - distance) / DISTANCE_SCALE;
      float speedDelta = (sample.targetSpeed - targetSpeed) / TARGET_SPEED_SCALE;
      float criticalMismatch = sample.critical == critical ? 0.0F : 1.0F;
      return YAW_ERROR_WEIGHT * yawDelta * yawDelta
         + PITCH_ERROR_WEIGHT * pitchDelta * pitchDelta
         + DISTANCE_WEIGHT * distanceDelta * distanceDelta
         + TARGET_SPEED_WEIGHT * speedDelta * speedDelta
         + CRITICAL_WEIGHT * criticalMismatch;
   }
}
