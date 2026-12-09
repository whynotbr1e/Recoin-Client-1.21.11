package ru.recoin.common.util.mining;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import net.minecraft.client.MinecraftClient;

public final class NeuroModelLoader {
   private static final String WEIGHTS_PATH = "recoin/mining/neuro_weights.bin";
   private static volatile RotationNeuralNetwork model;
   private static volatile boolean loading;
   private static volatile boolean failed;
   private static final String LOADER_THREAD_NAME = "NeuroBrain-Load";
   private static final String DATASET_UNAVAILABLE_MESSAGE = "[NeuroBrain] датасет паттернов недоступен — сеть не обучается";
   private static final String MODEL_FILE_PATH = "recoin/mining/neuro_weights.bin";
   private static final double TRAINING_LEARNING_RATE = 5.0E-4;
   private static final long TRAINING_SEED = 1234L;

   private static RotationNeuralNetwork train(RotationDataset dataset) {
      int sampleCount = dataset.size();
      if (sampleCount < 2) {
         return null;
      }

      double[][] features = new double[sampleCount - 1][7];
      double[][] targets = new double[sampleCount - 1][2];

      for (int sampleIndex = 1; sampleIndex < sampleCount; sampleIndex++) {
         RotationSample sample = dataset.getCyclic(sampleIndex);
         RotationSample previousSample = dataset.getCyclic(sampleIndex - 1);
         int trainingIndex = sampleIndex - 1;
         features[trainingIndex][0] = Math.abs(sample.yawError);
         features[trainingIndex][1] = Math.abs(sample.pitchError);
         features[trainingIndex][2] = sample.distance;
         features[trainingIndex][3] = sample.targetSpeed;
         features[trainingIndex][4] = sample.critical ? 1.0 : 0.0;
         features[trainingIndex][5] = Math.abs(previousSample.yawStep);
         features[trainingIndex][6] = Math.abs(previousSample.pitchStep);
         targets[trainingIndex][0] = Math.abs(sample.yawStep);
         targets[trainingIndex][1] = Math.abs(sample.pitchStep);
      }

      return RotationNeuralNetwork.train(features, targets, 40, TRAINING_LEARNING_RATE, TRAINING_SEED);
   }

   private static File getFile() {
      return new File(MinecraftClient.getInstance().runDirectory, MODEL_FILE_PATH);
   }

   private static void saveAtomically(RotationNeuralNetwork network, File file) throws IOException {
      File temporaryFile = new File(file.getParentFile(), file.getName() + ".tmp");
      network.save(temporaryFile);

      try {
         Files.move(temporaryFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException atomicMoveUnavailable) {
         Files.move(temporaryFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
   }

   private NeuroModelLoader() {
   }

   private static void loadOrTrain() {
      try {
         File file = getFile();
         RotationNeuralNetwork network = RotationNeuralNetwork.load(file);
         if (network == null) {
            RotationDataset dataset = RotationDataset.loadBundled();
            if (dataset == null || dataset.size() < 100) {
               System.out.println(DATASET_UNAVAILABLE_MESSAGE);
               failed = true;
               return;
            }

            System.out.println("[NeuroBrain] весов нет, обучаю на " + dataset.size() + " кадрах...");
            network = train(dataset);
            if (network != null) {
               saveAtomically(network, file);
               System.out.println("[NeuroBrain] веса сохранены: " + file.getAbsolutePath());
            }
         } else {
            System.out.println("[NeuroBrain] веса загружены из " + file.getAbsolutePath());
         }

         if (network == null) {
            failed = true;
         } else {
            model = network;
         }
      } catch (Throwable loadTrainFailure) {
         failed = true;
         System.out.println("[NeuroBrain] ошибка загрузки/обучения: " + loadTrainFailure);
         loadTrainFailure.printStackTrace(System.out);
         return;
      } finally {
         loading = false;
      }
   }

   public static RotationNeuralNetwork getModel() {
      RotationNeuralNetwork network = model;
      if (network == null) {
         startLoading();
      }

      return network;
   }

   private static synchronized void startLoading() {
      if (model == null && !loading && !failed) {
         loading = true;
         Thread loaderThread = new Thread(NeuroModelLoader::loadOrTrain, LOADER_THREAD_NAME);
         loaderThread.setDaemon(true);

         try {
            loaderThread.start();
         } catch (Throwable threadStartFailure) {
            loading = false;
            failed = true;
         }
      }
   }
}
