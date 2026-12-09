package ru.recoin.common.util.mining;

import java.util.Arrays;
import java.util.Random;

public final class TrailingZeroGaussianNoise {
   private final double[] octaves;
   private final Random random;
   private double sum;
   private int sampleIndex;

   public TrailingZeroGaussianNoise(int octaveCount, long seed) {
      this.octaves = new double[Math.max(1, octaveCount)];
      this.random = new Random(seed);
   }

   public double nextSample() {
      this.sampleIndex++;
      int octaveIndex = Integer.numberOfTrailingZeros(this.sampleIndex) % this.octaves.length;
      this.sum = this.sum - this.octaves[octaveIndex];
      this.octaves[octaveIndex] = this.random.nextGaussian();
      this.sum = this.sum + this.octaves[octaveIndex];
      return this.sum / Math.sqrt(this.octaves.length);
   }

   public void reset() {
      Arrays.fill(this.octaves, 0.0);
      this.sum = 0.0;
      this.sampleIndex = 0;
   }
}
