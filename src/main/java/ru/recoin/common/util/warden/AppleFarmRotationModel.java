package ru.recoin.common.util.warden;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.LoggerFactory;
import java.util.random.RandomGenerator;

/** Predicts the next pair of angles for farm interactions. */
public final class AppleFarmRotationModel {
    private static final int MAGIC = 1314406734;
    static final int INPUTS = 6;
    static final int HIDDEN = 32;
    static final int OUTPUTS = 4;
    private static final float[] INPUT_SCALE = {0.033333335F, 0.033333335F, 0.1F, 0.1F, 0.1F, 0.1F};
    private final float[] inputWeights = new float[INPUTS * HIDDEN];
    private final float[] inputBias = new float[HIDDEN];
    private final float[] hiddenWeights = new float[HIDDEN * HIDDEN];
    private final float[] hiddenBias = new float[HIDDEN];
    private final float[] outputWeights = new float[HIDDEN * OUTPUTS];
    private final float[] outputBias = new float[OUTPUTS];

    AppleFarmRotationModel() {
    }

    private static final String RESOURCE = "/assets/recoin/applefarm/rotation-model.bin";

    private static final class BundledModel {
        private static final AppleFarmRotationModel INSTANCE = readBundledModel();
    }

    public static AppleFarmRotationModel bundled() {
        return BundledModel.INSTANCE;
    }

    public static AppleFarmRotationModel preferred(Path localPath) {
        if (Files.isRegularFile(localPath)) {
            try {
                return load(Files.newInputStream(localPath));
            } catch (IOException error) {
                LoggerFactory.getLogger(AppleFarmRotationModel.class).warn("Invalid local AppleFarm rotation model", error);
            }
        }
        return bundled();
    }

    private static AppleFarmRotationModel readBundledModel() {
        try (InputStream resource = AppleFarmRotationModel.class.getResourceAsStream(RESOURCE)) {
            if (resource == null) return null;
            return load(resource);
        } catch (IOException error) {
            LoggerFactory.getLogger(AppleFarmRotationModel.class).warn("Invalid AppleFarm rotation model", error);
            return null;
        }
    }

    static AppleFarmRotationModel load(InputStream source) throws IOException {
        try (DataInputStream input = new DataInputStream(new BufferedInputStream(source))) {
            if (input.readInt() != MAGIC) throw new IOException("Unknown AutoAppleFarm model signature");
            float loss = input.readFloat();
            int samples = input.readInt();
            if (!Float.isFinite(loss) || samples < 1) throw new IOException("Invalid AutoAppleFarm model metadata");

            AppleFarmRotationModel model = new AppleFarmRotationModel();
            for (float[] layer : model.parameters()) {
                for (int i = 0; i < layer.length; i++) {
                    float weight = input.readFloat();
                    if (!Float.isFinite(weight)) throw new IOException("Non-finite AutoAppleFarm model parameter");
                    layer[i] = weight;
                }
            }
            if (input.read() != -1) throw new IOException("Unexpected AppleFarm model length");
            return model;
        }
    }

    float[][] parameters() {
        return new float[][]{inputWeights, inputBias, hiddenWeights, hiddenBias, outputWeights, outputBias};
    }

    void write(OutputStream destination, float loss, int samples) throws IOException {
        DataOutputStream output = new DataOutputStream(destination);
        output.writeInt(MAGIC);
        output.writeFloat(loss);
        output.writeInt(samples);
        for (float[] layer : parameters()) {
            for (float weight : layer) output.writeFloat(weight);
        }
        output.flush();
    }

    public Step predict(float yawError, float pitchError, Step previous, Step beforePrevious,
                        RandomGenerator random) {
        float[] inputs = features(yawError, pitchError, previous, beforePrevious);
        float[] first = layer(inputs, inputWeights, inputBias, true);
        float[] second = layer(first, hiddenWeights, hiddenBias, true);
        float[] output = layer(second, outputWeights, outputBias, false);
        return new Step(sample(output[0], output[2], random), sample(output[1], output[3], random));
    }

    static float[] features(float yawError, float pitchError, Step previous, Step beforePrevious) {
        float[] inputs = {Math.clamp(yawError, -90.0F, 90.0F), pitchError, previous.yaw(), previous.pitch(),
                beforePrevious.yaw(), beforePrevious.pitch()};
        for (int i = 0; i < INPUTS; i++) inputs[i] *= INPUT_SCALE[i];
        return inputs;
    }

    static float[] layer(float[] input, float[] weights, float[] bias, boolean tanh) {
        float[] output = new float[bias.length];
        for (int i = 0; i < output.length; i++) {
            float value = bias[i];
            for (int j = 0; j < input.length; j++) value += weights[i * input.length + j] * input[j];
            output[i] = tanh ? (float) Math.tanh(value) : value;
        }
        return output;
    }

    private static float sample(float mean, float logDeviation, RandomGenerator random) {
        float deviation = (float) Math.exp(Math.clamp(logDeviation, -5.0F, 2.0F));
        return (mean + deviation * (float) random.nextGaussian() * 0.7F) * 10.0F;
    }

    public record Step(float yaw, float pitch) {
        public static final Step ZERO = new Step(0.0F, 0.0F);
    }
}
