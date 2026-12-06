package ru.recoin.implement.features.modules.combat.killaura.rotation.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ThreadLocalRandom;

final class NeuroModel {
    private final int hidden;
    private final int mix;
    private final int freezeCut;
    private final float[] limits;
    private final float[] error;
    private final float[][] wi;
    private final float[][] wh;
    private final float[] bi;
    private final float[] bh;
    private final float[][] outputWeights;
    private final float[] outputBias;

    private NeuroModel(JsonObject json) {
        if (!"gru".equals(json.get("kind").getAsString()) || json.get("features").getAsInt() != 17
                || !"deg".equals(json.get("units").getAsString())) {
            throw new IllegalArgumentException("Неподдерживаемый формат нейро-модели");
        }
        hidden = json.get("hidden").getAsInt();
        mix = json.get("mix").getAsInt();
        freezeCut = json.has("freezeCut") ? json.get("freezeCut").getAsInt() : 12;
        limits = vector(json.getAsJsonArray("limits"));
        error = json.has("error") ? vector(json.getAsJsonArray("error")) : new float[0];
        JsonObject gru = json.getAsJsonObject("gru");
        wi = matrix(gru.getAsJsonArray("wi"));
        wh = matrix(gru.getAsJsonArray("wh"));
        bi = vector(gru.getAsJsonArray("bi"));
        bh = vector(gru.getAsJsonArray("bh"));
        JsonObject out = json.getAsJsonObject("out");
        outputWeights = matrix(out.getAsJsonArray("w"));
        outputBias = vector(out.getAsJsonArray("b"));
        if (hidden < 1 || mix < 1 || limits.length != 2 || wi.length != hidden * 3
                || wh.length != hidden * 3 || bi.length != hidden * 3 || bh.length != hidden * 3
                || outputWeights.length != mix * 6 + 1 || outputBias.length != mix * 6 + 1) {
            throw new IllegalArgumentException("Повреждённые размеры нейро-модели");
        }
        for (float[] row : wi) if (row.length != 17) throw new IllegalArgumentException("Неверный размер входа GRU");
        for (float[] row : wh) if (row.length != hidden) throw new IllegalArgumentException("Неверный размер состояния GRU");
        for (float[] row : outputWeights) if (row.length != hidden) throw new IllegalArgumentException("Неверный размер выхода GRU");
    }

    static NeuroModel load(Path path) throws Exception {
        if (Files.isRegularFile(path)) return new NeuroModel(JsonParser.parseString(Files.readString(path)).getAsJsonObject());
        if (!"default.json".equals(path.getFileName().toString())) return null;
        try (InputStream stream = NeuroModel.class.getClassLoader().getResourceAsStream("assets/minecraft/neuro/default.json")) {
            if (stream == null) return null;
            return new NeuroModel(JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject());
        }
    }

    int freezeCut() { return freezeCut; }
    float[] state() { return new float[hidden]; }

    float[] forward(float[] input, float[] state) {
        float[] a = new float[hidden * 3];
        float[] b = new float[hidden * 3];
        for (int i = 0; i < a.length; i++) {
            float x = bi[i];
            float h = bh[i];
            for (int j = 0; j < 17; j++) x += wi[i][j] * input[j];
            for (int j = 0; j < hidden; j++) h += wh[i][j] * state[j];
            a[i] = x;
            b[i] = h;
        }
        for (int i = 0; i < hidden; i++) {
            float reset = sigmoid(a[i] + b[i]);
            float update = sigmoid(a[hidden + i] + b[hidden + i]);
            float candidate = (float) Math.tanh(a[hidden * 2 + i] + reset * b[hidden * 2 + i]);
            state[i] = (1.0f - update) * candidate + update * state[i];
        }
        float[] output = new float[outputWeights.length];
        for (int i = 0; i < output.length; i++) {
            float sum = outputBias[i];
            for (int j = 0; j < hidden; j++) sum += outputWeights[i][j] * state[j];
            output[i] = sum;
        }
        return output;
    }

    int sampleMix(float[] output) {
        float max = output[1];
        for (int i = 1; i < mix; i++) max = Math.max(max, output[1 + 6 * i]);
        float total = 0;
        for (int i = 0; i < mix; i++) total += (float) Math.exp(output[1 + 6 * i] - max);
        float value = ThreadLocalRandom.current().nextFloat() * total;
        for (int i = 0; i < mix; i++) {
            value -= (float) Math.exp(output[1 + 6 * i] - max);
            if (value <= 0) return i;
        }
        return mix - 1;
    }

    float error(float quantile) {
        if (error.length == 0) return 0;
        float position = Math.max(0, Math.min(1, quantile)) * (error.length - 1);
        int index = (int) position;
        if (index >= error.length - 1) return error[error.length - 1];
        return error[index] + (error[index + 1] - error[index]) * (position - index);
    }

    float sample(float mean, float logScale, boolean yaw, float gaussian, float temperature) {
        float scale = (float) Math.exp(Math.max(-4, Math.min(1.5f, logScale)));
        float latent = Math.max(-8, Math.min(8, mean + temperature * scale * gaussian));
        float limit = limits[yaw ? 0 : 1];
        return Math.max(-limit, Math.min(limit, (float) Math.sinh(latent)));
    }

    static float sigmoid(float value) { return 1.0f / (1.0f + (float) Math.exp(-value)); }

    private static float[] vector(JsonArray json) {
        float[] result = new float[json.size()];
        for (int i = 0; i < result.length; i++) result[i] = json.get(i).getAsFloat();
        return result;
    }

    private static float[][] matrix(JsonArray json) {
        float[][] result = new float[json.size()][];
        for (int i = 0; i < result.length; i++) result[i] = vector(json.get(i).getAsJsonArray());
        return result;
    }
}
