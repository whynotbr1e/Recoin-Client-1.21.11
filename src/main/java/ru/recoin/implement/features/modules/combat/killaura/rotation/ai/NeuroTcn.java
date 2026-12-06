package ru.recoin.implement.features.modules.combat.killaura.rotation.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

final class NeuroTcn {
    private static final int KERNEL = 3;
    private final Layer[] layers = new Layer[2];

    NeuroTcn(JsonArray json, int inputs, int hidden) {
        if (json.size() != layers.length) throw new IllegalArgumentException("Ожидалось два слоя TCN");
        for (int i = 0; i < layers.length; i++) {
            JsonObject layer = json.get(i).getAsJsonObject();
            int dilation = i + 1;
            if (layer.get("dilation").getAsInt() != dilation) {
                throw new IllegalArgumentException("Неверная дилатация TCN");
            }
            int channels = i == 0 ? inputs : hidden;
            layers[i] = new Layer(dilation, channels,
                    NeuroModel.weights(layer.getAsJsonArray("w"), hidden, channels * KERNEL),
                    NeuroModel.biases(layer.getAsJsonArray("b"), hidden));
        }
    }

    History[] state() {
        return new History[]{new History(layers[0]), new History(layers[1])};
    }

    float[] forward(float[] input, History[] history) {
        return layers[1].forward(layers[0].forward(input, history[0]), history[1]);
    }

    private record Layer(int dilation, int inputs, float[][] weights, float[] biases) {
        float[] forward(float[] input, History history) {
            float[][] rows = history.rows;
            int current = history.next;
            System.arraycopy(input, 0, rows[current], 0, inputs);
            for (int channel = 0; channel < weights.length; channel++) {
                float sum = biases[channel];
                for (int k = 0; k < KERNEL; k++) {
                    int row = (current + rows.length - (KERNEL - 1 - k) * dilation) % rows.length;
                    for (int j = 0; j < inputs; j++) {
                        sum += weights[channel][j * KERNEL + k] * rows[row][j];
                    }
                }
                history.output[channel] = Math.max(0, sum);
            }
            history.next = (current + 1) % rows.length;
            return history.output;
        }
    }

    static final class History {
        private final float[][] rows;
        private final float[] output;
        private int next;

        private History(Layer layer) {
            rows = new float[(KERNEL - 1) * layer.dilation + 1][layer.inputs];
            output = new float[layer.biases.length];
        }
    }
}
