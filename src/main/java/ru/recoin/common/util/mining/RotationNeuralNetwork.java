package ru.recoin.common.util.mining;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Random;

public final class RotationNeuralNetwork {
   private static final int MAGIC = 1313166674;
   private static final int INPUT_SIZE = 7;
   private static final int HIDDEN1_SIZE = 24;
   private static final int HIDDEN2_SIZE = 24;
   private static final int OUTPUT_SIZE = 2;
   private final double[][] hidden1Weights = new double[24][7];
   private final double[] hidden1Biases = new double[24];
   private final double[][] hidden2Weights = new double[24][24];
   private final double[] hidden2Biases = new double[24];
   private final double[][] outputWeights = new double[2][24];
   private final double[] outputBiases = new double[2];
   private final double[] inputMean = new double[7];
   private final double[] inputStdDev = new double[7];
   private final double[] outputMean = new double[2];
   private final double[] outputStdDev = new double[2];
   private static final double HIDDEN1_INITIAL_VARIANCE = 0.2857142857142857;
   private static final double HIDDEN2_INITIAL_VARIANCE = 0.08333333333333333;
   private static final double OUTPUT_INITIAL_VARIANCE = 0.08333333333333333;
   private static final String LOSS_FORMAT = "%.5f";
   private static final String TRAINING_COMPLETE_MESSAGE = "[NeuroNet] обучение завершено";
   private static final double MIN_INPUT_STD_DEV = 1.0E-6;
   private static final double MIN_OUTPUT_STD_DEV = 1.0E-6;
   private static final double HALF_SQUARED_ERROR_SCALE = 0.5;
   private static final int WRITTEN_MODEL_MAGIC = 1313166674;
   private static final int EXPECTED_MODEL_MAGIC = 1313166674;

   private void fitNormalization(double[][] inputs, double[][] targets) {
      int sampleCount = inputs.length;

      for (int inputIndex = 0; inputIndex < 7; inputIndex++) {
         double inputMean = 0.0;

         for (double[] meanInputSample : inputs) {
            inputMean += meanInputSample[inputIndex];
         }

         inputMean /= sampleCount;
         double inputVariance = 0.0;

         for (double[] varianceInputSample : inputs) {
            double inputDifference = varianceInputSample[inputIndex] - inputMean;
            inputVariance += inputDifference * inputDifference;
         }

         inputVariance /= sampleCount;
         this.inputMean[inputIndex] = inputMean;
         this.inputStdDev[inputIndex] = Math.max(MIN_INPUT_STD_DEV, Math.sqrt(inputVariance));
      }

      for (int outputIndex = 0; outputIndex < 2; outputIndex++) {
         double outputMean = 0.0;

         for (double[] meanOutputSample : targets) {
            outputMean += meanOutputSample[outputIndex];
         }

         outputMean /= sampleCount;
         double outputVariance = 0.0;

         for (double[] varianceOutputSample : targets) {
            double outputDifference = varianceOutputSample[outputIndex] - outputMean;
            outputVariance += outputDifference * outputDifference;
         }

         outputVariance /= sampleCount;
         this.outputMean[outputIndex] = outputMean;
         this.outputStdDev[outputIndex] = Math.max(MIN_OUTPUT_STD_DEV, Math.sqrt(outputVariance));
      }
   }

   public static RotationNeuralNetwork train(
      double[][] inputs,
      double[][] targets,
      int epochs,
      double learningRate,
      long seed
   ) {
      RotationNeuralNetwork network = new RotationNeuralNetwork();
      network.fitNormalization(inputs, targets);
      Random random = new Random(seed);
      double hidden1InitialStdDev = Math.sqrt(HIDDEN1_INITIAL_VARIANCE);
      double hidden2InitialStdDev = Math.sqrt(HIDDEN2_INITIAL_VARIANCE);
      double outputInitialStdDev = Math.sqrt(OUTPUT_INITIAL_VARIANCE);

      for (int hidden1Neuron = 0; hidden1Neuron < 24; hidden1Neuron++) {
         for (int hidden1Input = 0; hidden1Input < 7; hidden1Input++) {
            network.hidden1Weights[hidden1Neuron][hidden1Input] = random.nextGaussian()
               * hidden1InitialStdDev;
         }
      }

      for (int hidden2Neuron = 0; hidden2Neuron < 24; hidden2Neuron++) {
         for (int hidden2Input = 0; hidden2Input < 24; hidden2Input++) {
            network.hidden2Weights[hidden2Neuron][hidden2Input] = random.nextGaussian()
               * hidden2InitialStdDev;
         }
      }

      for (int outputNeuron = 0; outputNeuron < 2; outputNeuron++) {
         for (int outputInput = 0; outputInput < 24; outputInput++) {
            network.outputWeights[outputNeuron][outputInput] = random.nextGaussian()
               * outputInitialStdDev;
         }
      }

      RotationNeuralNetwork.AdamOptimizer optimizer = new RotationNeuralNetwork.AdamOptimizer(
         network, learningRate
      );
      int sampleCount = inputs.length;
      int[] sampleOrder = new int[sampleCount];
      int orderIndex = 0;

      while (orderIndex < sampleCount) {
         sampleOrder[orderIndex] = orderIndex++;
      }

      System.out.println("[NeuroNet] старт обучения: " + sampleCount + " примеров, " + epochs + " эпох");

      for (int epoch = 0; epoch < epochs; epoch++) {
         for (int shuffleIndex = sampleCount - 1; shuffleIndex > 0; shuffleIndex--) {
            int shuffledIndex = random.nextInt(shuffleIndex + 1);
            int previousIndex = sampleOrder[shuffleIndex];
            sampleOrder[shuffleIndex] = sampleOrder[shuffledIndex];
            sampleOrder[shuffledIndex] = previousIndex;
         }

         double epochLoss = 0.0;

         for (int sampleIndex = 0; sampleIndex < sampleCount; sampleIndex++) {
            epochLoss += network.trainSample(
               inputs[sampleOrder[sampleIndex]],
               targets[sampleOrder[sampleIndex]],
               optimizer
            );
         }

         if (epoch == 0 || (epoch + 1) % 5 == 0 || epoch == epochs - 1) {
            System.out
               .println(
                  "[NeuroNet] эпоха "
                     + (epoch + 1)
                     + "/"
                     + epochs
                     + " mse="
                     + String.format(LOSS_FORMAT, epochLoss / sampleCount)
               );
         }
      }

      System.out.println(TRAINING_COMPLETE_MESSAGE);
      return network;
   }

   private RotationNeuralNetwork() {
   }

   public void save(File file) throws IOException {
      File parentDirectory = file.getParentFile();
      if (parentDirectory != null) {
         parentDirectory.mkdirs();
      }

      try (DataOutputStream output = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
         output.writeInt(WRITTEN_MODEL_MAGIC);
         output.writeInt(7);
         output.writeInt(24);
         output.writeInt(24);
         output.writeInt(2);

         for (double[] hidden1Row : this.hidden1Weights) {
            for (double hidden1Weight : hidden1Row) {
               output.writeDouble(hidden1Weight);
            }
         }

         for (double hidden1Bias : this.hidden1Biases) {
            output.writeDouble(hidden1Bias);
         }

         for (double[] hidden2Row : this.hidden2Weights) {
            for (double hidden2Weight : hidden2Row) {
               output.writeDouble(hidden2Weight);
            }
         }

         for (double hidden2Bias : this.hidden2Biases) {
            output.writeDouble(hidden2Bias);
         }

         for (double[] outputRow : this.outputWeights) {
            for (double outputWeight : outputRow) {
               output.writeDouble(outputWeight);
            }
         }

         for (double outputBias : this.outputBiases) {
            output.writeDouble(outputBias);
         }

         for (double inputMean : this.inputMean) {
            output.writeDouble(inputMean);
         }

         for (double inputStdDev : this.inputStdDev) {
            output.writeDouble(inputStdDev);
         }

         for (double outputMean : this.outputMean) {
            output.writeDouble(outputMean);
         }

         for (double outputStdDev : this.outputStdDev) {
            output.writeDouble(outputStdDev);
         }
      }
   }

   private double trainSample(double[] input, double[] target, RotationNeuralNetwork.AdamOptimizer optimizer) {
      double[] normalizedInput = new double[7];

      for (int inputIndex = 0; inputIndex < 7; inputIndex++) {
         normalizedInput[inputIndex] = (
               input[inputIndex] - this.inputMean[inputIndex]
            )
            / this.inputStdDev[inputIndex];
      }

      double[] normalizedTarget = new double[2];

      for (int targetIndex = 0; targetIndex < 2; targetIndex++) {
         normalizedTarget[targetIndex] = (
               target[targetIndex] - this.outputMean[targetIndex]
            )
            / this.outputStdDev[targetIndex];
      }

      double[] hidden1Activations = new double[24];
      double[] hidden1PreActivations = new double[24];

      for (int hidden1Neuron = 0; hidden1Neuron < 24; hidden1Neuron++) {
         double hidden1Sum = this.hidden1Biases[hidden1Neuron];

         for (int hidden1Input = 0; hidden1Input < 7; hidden1Input++) {
            hidden1Sum += this.hidden1Weights[hidden1Neuron][hidden1Input]
               * normalizedInput[hidden1Input];
         }

         hidden1PreActivations[hidden1Neuron] = hidden1Sum;
         hidden1Activations[hidden1Neuron] = Math.tanh(hidden1Sum);
      }

      double[] hidden2Activations = new double[24];

      for (int hidden2Neuron = 0; hidden2Neuron < 24; hidden2Neuron++) {
         double hidden2Sum = this.hidden2Biases[hidden2Neuron];

         for (int hidden2Input = 0; hidden2Input < 24; hidden2Input++) {
            hidden2Sum += this.hidden2Weights[hidden2Neuron][hidden2Input]
               * hidden1Activations[hidden2Input];
         }

         hidden2Activations[hidden2Neuron] = Math.tanh(hidden2Sum);
      }

      double[] outputs = new double[2];

      for (int outputNeuron = 0; outputNeuron < 2; outputNeuron++) {
         double outputSum = this.outputBiases[outputNeuron];

         for (int outputInput = 0; outputInput < 24; outputInput++) {
            outputSum += this.outputWeights[outputNeuron][outputInput]
               * hidden2Activations[outputInput];
         }

         outputs[outputNeuron] = outputSum;
      }

      double[] outputErrors = new double[2];
      double loss = 0.0;

      for (int outputErrorIndex = 0; outputErrorIndex < 2; outputErrorIndex++) {
         outputErrors[outputErrorIndex] = outputs[outputErrorIndex]
            - normalizedTarget[outputErrorIndex];
         loss += HALF_SQUARED_ERROR_SCALE
            * outputErrors[outputErrorIndex]
            * outputErrors[outputErrorIndex];
      }

      double[] hidden2ActivationGradients = new double[24];

      for (int outputGradientIndex = 0; outputGradientIndex < 2; outputGradientIndex++) {
         for (int hidden2GradientIndex = 0; hidden2GradientIndex < 24; hidden2GradientIndex++) {
            optimizer.outputWeightGradients[outputGradientIndex][hidden2GradientIndex] = outputErrors[outputGradientIndex]
               * hidden2Activations[hidden2GradientIndex];
            hidden2ActivationGradients[hidden2GradientIndex] += this.outputWeights[outputGradientIndex][hidden2GradientIndex]
               * outputErrors[outputGradientIndex];
         }

         optimizer.outputBiasGradients[outputGradientIndex] = outputErrors[outputGradientIndex];
      }

      double[] hidden2Deltas = new double[24];

      for (int hidden2DeltaIndex = 0; hidden2DeltaIndex < 24; hidden2DeltaIndex++) {
         hidden2Deltas[hidden2DeltaIndex] = hidden2ActivationGradients[hidden2DeltaIndex]
            * (1.0 - hidden2Activations[hidden2DeltaIndex] * hidden2Activations[hidden2DeltaIndex]);
      }

      double[] hidden1ActivationGradients = new double[24];

      for (int hidden2WeightIndex = 0; hidden2WeightIndex < 24; hidden2WeightIndex++) {
         for (int hidden1WeightIndex = 0; hidden1WeightIndex < 24; hidden1WeightIndex++) {
            optimizer.hidden2WeightGradients[hidden2WeightIndex][hidden1WeightIndex] = hidden2Deltas[hidden2WeightIndex]
               * hidden1Activations[hidden1WeightIndex];
            hidden1ActivationGradients[hidden1WeightIndex] += this.hidden2Weights[hidden2WeightIndex][hidden1WeightIndex]
               * hidden2Deltas[hidden2WeightIndex];
         }

         optimizer.hidden2BiasGradients[hidden2WeightIndex] = hidden2Deltas[hidden2WeightIndex];
      }

      double[] hidden1Deltas = new double[24];

      for (int hidden1DeltaIndex = 0; hidden1DeltaIndex < 24; hidden1DeltaIndex++) {
         hidden1Deltas[hidden1DeltaIndex] = hidden1ActivationGradients[hidden1DeltaIndex]
            * (1.0 - hidden1Activations[hidden1DeltaIndex] * hidden1Activations[hidden1DeltaIndex]);
      }

      for (int hidden1GradientIndex = 0; hidden1GradientIndex < 24; hidden1GradientIndex++) {
         for (int inputGradientIndex = 0; inputGradientIndex < 7; inputGradientIndex++) {
            optimizer.hidden1WeightGradients[hidden1GradientIndex][inputGradientIndex] = hidden1Deltas[hidden1GradientIndex]
               * normalizedInput[inputGradientIndex];
         }

         optimizer.hidden1BiasGradients[hidden1GradientIndex] = hidden1Deltas[hidden1GradientIndex];
      }

      optimizer.step();
      return loss;
   }

   public double[] predict(double[] input) {
      double[] normalizedInput = new double[7];

      for (int inputIndex = 0; inputIndex < 7; inputIndex++) {
         normalizedInput[inputIndex] = (
               input[inputIndex] - this.inputMean[inputIndex]
            )
            / this.inputStdDev[inputIndex];
      }

      double[] hidden1Activations = new double[24];

      for (int hidden1Neuron = 0; hidden1Neuron < 24; hidden1Neuron++) {
         double hidden1Sum = this.hidden1Biases[hidden1Neuron];

         for (int hidden1Input = 0; hidden1Input < 7; hidden1Input++) {
            hidden1Sum += this.hidden1Weights[hidden1Neuron][hidden1Input]
               * normalizedInput[hidden1Input];
         }

         hidden1Activations[hidden1Neuron] = Math.tanh(hidden1Sum);
      }

      double[] hidden2Activations = new double[24];

      for (int hidden2Neuron = 0; hidden2Neuron < 24; hidden2Neuron++) {
         double hidden2Sum = this.hidden2Biases[hidden2Neuron];

         for (int hidden2Input = 0; hidden2Input < 24; hidden2Input++) {
            hidden2Sum += this.hidden2Weights[hidden2Neuron][hidden2Input]
               * hidden1Activations[hidden2Input];
         }

         hidden2Activations[hidden2Neuron] = Math.tanh(hidden2Sum);
      }

      double[] outputs = new double[2];

      for (int outputNeuron = 0; outputNeuron < 2; outputNeuron++) {
         double outputSum = this.outputBiases[outputNeuron];

         for (int outputInput = 0; outputInput < 24; outputInput++) {
            outputSum += this.outputWeights[outputNeuron][outputInput]
               * hidden2Activations[outputInput];
         }

         outputs[outputNeuron] = Math.max(
            0.0, outputSum * this.outputStdDev[outputNeuron] + this.outputMean[outputNeuron]
         );
      }

      return outputs;
   }

   public static RotationNeuralNetwork load(File file) {
      if (file != null && file.isFile()) {
         try (DataInputStream input = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            if (input.readInt() != EXPECTED_MODEL_MAGIC) {
               return null;
            }

            if (input.readInt() != 7
               || input.readInt() != 24
               || input.readInt() != 24
               || input.readInt() != 2) {
               return null;
            }

            RotationNeuralNetwork network = new RotationNeuralNetwork();

            for (double[] hidden1Row : network.hidden1Weights) {
               for (int hidden1WeightIndex = 0; hidden1WeightIndex < hidden1Row.length; hidden1WeightIndex++) {
                  hidden1Row[hidden1WeightIndex] = input.readDouble();
               }
            }

            for (int hidden1BiasIndex = 0;
               hidden1BiasIndex < network.hidden1Biases.length;
               hidden1BiasIndex++
            ) {
               network.hidden1Biases[hidden1BiasIndex] = input.readDouble();
            }

            for (double[] hidden2Row : network.hidden2Weights) {
               for (int hidden2WeightIndex = 0; hidden2WeightIndex < hidden2Row.length; hidden2WeightIndex++) {
                  hidden2Row[hidden2WeightIndex] = input.readDouble();
               }
            }

            for (int hidden2BiasIndex = 0;
               hidden2BiasIndex < network.hidden2Biases.length;
               hidden2BiasIndex++
            ) {
               network.hidden2Biases[hidden2BiasIndex] = input.readDouble();
            }

            for (double[] outputRow : network.outputWeights) {
               for (int outputWeightIndex = 0; outputWeightIndex < outputRow.length; outputWeightIndex++) {
                  outputRow[outputWeightIndex] = input.readDouble();
               }
            }

            for (int outputBiasIndex = 0;
               outputBiasIndex < network.outputBiases.length;
               outputBiasIndex++
            ) {
               network.outputBiases[outputBiasIndex] = input.readDouble();
            }

            for (int inputMeanIndex = 0; inputMeanIndex < network.inputMean.length; inputMeanIndex++) {
               network.inputMean[inputMeanIndex] = input.readDouble();
            }

            for (int inputStdDevIndex = 0;
               inputStdDevIndex < network.inputStdDev.length;
               inputStdDevIndex++
            ) {
               network.inputStdDev[inputStdDevIndex] = input.readDouble();
            }

            for (int outputMeanIndex = 0;
               outputMeanIndex < network.outputMean.length;
               outputMeanIndex++
            ) {
               network.outputMean[outputMeanIndex] = input.readDouble();
            }

            for (int outputStdDevIndex = 0;
               outputStdDevIndex < network.outputStdDev.length;
               outputStdDevIndex++
            ) {
               network.outputStdDev[outputStdDevIndex] = input.readDouble();
            }

            return network;
         } catch (IOException readFailure) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static final class AdamOptimizer {
      private final RotationNeuralNetwork network;
      private final double learningRate;
      private final double beta1;
      private final double beta2;
      private final double epsilon;
      private int steps;
      final double[][] hidden1WeightGradients;
      final double[] hidden1BiasGradients;
      final double[][] hidden2WeightGradients;
      final double[] hidden2BiasGradients;
      final double[][] outputWeightGradients;
      final double[] outputBiasGradients;
      private final double[][] hidden1WeightFirstMoment;
      private final double[][] hidden1WeightSecondMoment;
      private final double[] hidden1BiasFirstMoment;
      private final double[] hidden1BiasSecondMoment;
      private final double[][] hidden2WeightFirstMoment;
      private final double[][] hidden2WeightSecondMoment;
      private final double[] hidden2BiasFirstMoment;
      private final double[] hidden2BiasSecondMoment;
      private final double[][] outputWeightFirstMoment;
      private final double[][] outputWeightSecondMoment;
      private final double[] outputBiasFirstMoment;
      private final double[] outputBiasSecondMoment;
      private static final double DEFAULT_BETA1 = 0.9;
      private static final double DEFAULT_BETA2 = 0.999;
      private static final double DEFAULT_EPSILON = 1.0E-8;
      private static final double FIRST_MOMENT_CORRECTION_BASE = 0.9;
      private static final double SECOND_MOMENT_CORRECTION_BASE = 0.999;
      private static final double FIRST_MOMENT_DECAY = 0.9;
      private static final double FIRST_MOMENT_GRADIENT_WEIGHT = 0.09999999999999998;
      private static final double SECOND_MOMENT_DECAY = 0.999;
      private static final double SECOND_MOMENT_GRADIENT_WEIGHT = 0.0010000000000000009;
      private static final double UPDATE_EPSILON = 1.0E-8;

      private void updateParameters(
         double[][] parameters,
         double[][] gradients,
         double[][] firstMoments,
         double[][] secondMoments,
         double firstMomentCorrection,
         double secondMomentCorrection
      ) {
         for (int row = 0; row < parameters.length; row++) {
            this.updateParameters(
               parameters[row],
               gradients[row],
               firstMoments[row],
               secondMoments[row],
               firstMomentCorrection,
               secondMomentCorrection
            );
         }
      }

      void step() {
         this.steps++;
         double firstMomentCorrection = 1.0 - Math.pow(FIRST_MOMENT_CORRECTION_BASE, this.steps);
         double secondMomentCorrection = 1.0 - Math.pow(SECOND_MOMENT_CORRECTION_BASE, this.steps);
         this.updateParameters(
            this.network.hidden1Weights,
            this.hidden1WeightGradients,
            this.hidden1WeightFirstMoment,
            this.hidden1WeightSecondMoment,
            firstMomentCorrection,
            secondMomentCorrection
         );
         this.updateParameters(
            this.network.hidden1Biases,
            this.hidden1BiasGradients,
            this.hidden1BiasFirstMoment,
            this.hidden1BiasSecondMoment,
            firstMomentCorrection,
            secondMomentCorrection
         );
         this.updateParameters(
            this.network.hidden2Weights,
            this.hidden2WeightGradients,
            this.hidden2WeightFirstMoment,
            this.hidden2WeightSecondMoment,
            firstMomentCorrection,
            secondMomentCorrection
         );
         this.updateParameters(
            this.network.hidden2Biases,
            this.hidden2BiasGradients,
            this.hidden2BiasFirstMoment,
            this.hidden2BiasSecondMoment,
            firstMomentCorrection,
            secondMomentCorrection
         );
         this.updateParameters(
            this.network.outputWeights,
            this.outputWeightGradients,
            this.outputWeightFirstMoment,
            this.outputWeightSecondMoment,
            firstMomentCorrection,
            secondMomentCorrection
         );
         this.updateParameters(
            this.network.outputBiases,
            this.outputBiasGradients,
            this.outputBiasFirstMoment,
            this.outputBiasSecondMoment,
            firstMomentCorrection,
            secondMomentCorrection
         );
      }

      AdamOptimizer(RotationNeuralNetwork network, double learningRate) {
         this.beta1 = DEFAULT_BETA1;
         this.beta2 = DEFAULT_BETA2;
         this.epsilon = DEFAULT_EPSILON;
         this.steps = 0;
         this.hidden1WeightGradients = new double[24][7];
         this.hidden1BiasGradients = new double[24];
         this.hidden2WeightGradients = new double[24][24];
         this.hidden2BiasGradients = new double[24];
         this.outputWeightGradients = new double[2][24];
         this.outputBiasGradients = new double[2];
         this.hidden1WeightFirstMoment = new double[24][7];
         this.hidden1WeightSecondMoment = new double[24][7];
         this.hidden1BiasFirstMoment = new double[24];
         this.hidden1BiasSecondMoment = new double[24];
         this.hidden2WeightFirstMoment = new double[24][24];
         this.hidden2WeightSecondMoment = new double[24][24];
         this.hidden2BiasFirstMoment = new double[24];
         this.hidden2BiasSecondMoment = new double[24];
         this.outputWeightFirstMoment = new double[2][24];
         this.outputWeightSecondMoment = new double[2][24];
         this.outputBiasFirstMoment = new double[2];
         this.outputBiasSecondMoment = new double[2];
         this.network = network;
         this.learningRate = learningRate;
      }

      private void updateParameters(
         double[] parameters,
         double[] gradients,
         double[] firstMoments,
         double[] secondMoments,
         double firstMomentCorrection,
         double secondMomentCorrection
      ) {
         for (int index = 0; index < parameters.length; index++) {
            firstMoments[index] = FIRST_MOMENT_DECAY * firstMoments[index]
               + FIRST_MOMENT_GRADIENT_WEIGHT * gradients[index];
            secondMoments[index] = SECOND_MOMENT_DECAY * secondMoments[index]
               + SECOND_MOMENT_GRADIENT_WEIGHT * gradients[index] * gradients[index];
            double correctedFirstMoment = firstMoments[index] / firstMomentCorrection;
            double correctedSecondMoment = secondMoments[index] / secondMomentCorrection;
            parameters[index] -= this.learningRate
               * correctedFirstMoment
               / (Math.sqrt(correctedSecondMoment) + UPDATE_EPSILON);
         }
      }
   }
}
