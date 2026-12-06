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
    static final int LEGACY_FEATURES = 17;
    static final int FEATURES = 42;
    private final String kind;
    private final int features;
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
    private final NeuroTcn tcn;

    private NeuroModel(JsonObject json) {
        kind = json.get("kind").getAsString();
        features = json.get("features").getAsInt();
        boolean gruModel = "gru".equals(kind);
        if (!(gruModel && (features == LEGACY_FEATURES || features == FEATURES)
                || "tcn".equals(kind) && features == FEATURES)
                || !"deg".equals(json.get("units").getAsString())) {
            throw new IllegalArgumentException("Неподдерживаемый формат нейро-модели");
        }
        hidden = json.get("hidden").getAsInt();
        mix = json.get("mix").getAsInt();
        freezeCut = json.has("freezeCut") ? json.get("freezeCut").getAsInt() : 12;
        limits = vector(json.getAsJsonArray("limits"));
        error = json.has("error") ? vector(json.getAsJsonArray("error")) : new float[0];
        if (hidden < 1 || mix < 1 || freezeCut < 1 || limits.length != 2) {
            throw new IllegalArgumentException("Повреждённые размеры нейро-модели");
        }
        if (gruModel) {
            JsonObject gru = json.getAsJsonObject("gru");
            wi = weights(gru.getAsJsonArray("wi"), hidden * 3, features);
            wh = weights(gru.getAsJsonArray("wh"), hidden * 3, hidden);
            bi = biases(gru.getAsJsonArray("bi"), hidden * 3);
            bh = biases(gru.getAsJsonArray("bh"), hidden * 3);
            tcn = null;
        } else {
            wi = wh = null;
            bi = bh = null;
            tcn = new NeuroTcn(json.getAsJsonArray("tcn"), features, hidden);
        }
        JsonObject out = json.getAsJsonObject("out");
        outputWeights = weights(out.getAsJsonArray("w"), mix * 6 + 1, hidden);
        outputBias = biases(out.getAsJsonArray("b"), mix * 6 + 1);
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
    int features() { return features; }
    String kind() { return kind; }
    State state() { return new State(new float[hidden], tcn == null ? null : tcn.state()); }

    float[] forward(float[] input, State state) {
        float[] activation;
        if (tcn == null) {
            updateGru(input, state.gru);
            activation = state.gru;
        } else {
            activation = tcn.forward(input, state.tcn);
        }
        float[] output = new float[outputWeights.length];
        for (int i = 0; i < output.length; i++) {
            float sum = outputBias[i];
            for (int j = 0; j < hidden; j++) sum += outputWeights[i][j] * activation[j];
            output[i] = sum;
        }
        return output;
    }

    record State(float[] gru, NeuroTcn.History[] tcn) { }

    private void updateGru(float[] input, float[] state) {
        float[] a = new float[hidden * 3];
        float[] b = new float[hidden * 3];
        for (int i = 0; i < a.length; i++) {
            float x = bi[i];
            float h = bh[i];
            for (int j = 0; j < features; j++) x += wi[i][j] * input[j];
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
        for (int i = 0; i < result.length; i++) {
            result[i] = json.get(i).getAsFloat();
            if (!Float.isFinite(result[i])) throw new IllegalArgumentException("Некорректный коэффициент нейро-модели");
        }
        return result;
    }

    static float[] biases(JsonArray json, int size) {
        if (json.size() != size) throw new IllegalArgumentException("Неверный размер вектора нейро-модели");
        return vector(json);
    }

    static float[][] weights(JsonArray json, int rows, int columns) {
        if (json.size() != rows) throw new IllegalArgumentException("Неверный размер весов нейро-модели");
        float[][] result = new float[json.size()][];
        for (int i = 0; i < result.length; i++) result[i] = biases(json.get(i).getAsJsonArray(), columns);
        return result;
    }
}
