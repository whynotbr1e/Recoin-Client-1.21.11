package ru.recoin.implement.features.modules.combat.killaura.rotation.angle;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Replays the complete angle calculation using inputs captured from the running Celestial client. */
public final class SpookyTimeCelestialReplayChecks {
    private static String raw(String line, String key) {
        var match = Pattern.compile("\"" + key + "\":(\\[[^\\]]*\\]|\"[^\"]*\"|[^,}]+)").matcher(line);
        if (!match.find()) throw new IllegalArgumentException(key);
        return match.group(1);
    }

    private static float[] pair(String line, String key) {
        String text = raw(line, key);
        String[] parts = text.substring(1, text.length() - 1).split(",");
        return new float[]{Float.parseFloat(parts[0]), Float.parseFloat(parts[1])};
    }

    public static void main(String[] args) throws Exception {
        String input = null;
        int exact = 0, mismatch = 0, acquisition = 0, forced = 0;
        double largestError = 0;
        List<String> examples = new ArrayList<>();
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            if (raw(line, "event").equals("\"smooth.in\"")) input = line;
            if (!raw(line, "event").equals("\"smooth.out\"") || input == null) continue;
            String[] state = raw(input, "state").replace("[", "").replace("]", "").split(",");
            boolean force = Boolean.parseBoolean(state[0]);
            // The port is an aiming mode: the original attack-only FORCE pass is deliberately excluded.
            if (force) { forced++; continue; }
            if (Float.parseFloat(state[1]) < 1.0F) { acquisition++; continue; }
            float[] from = pair(input, "serverAngles");
            float[] target = pair(input, "arg");
            float cameraYaw = pair(input, "playerAngles")[0];
            float cooldown = Float.parseFloat(raw(input, "cooldown1"));
            double speed = Double.parseDouble(raw(input, "attackSpeed"));
            float[] actual = new SpookyTimeCelestialMath().step(from[0], from[1], target[0], target[1], cooldown, speed, cameraYaw);
            float[] expected = pair(line, "result");
            boolean equal = true;
            for (int axis = 0; axis < 2; axis++) {
                if (Float.floatToIntBits(actual[axis]) != Float.floatToIntBits(expected[axis])) equal = false;
                largestError = Math.max(largestError, Math.abs(actual[axis] - expected[axis]));
            }
            if (equal) exact++;
            else {
                mismatch++;
                if (examples.size() < 5) examples.add("ns=" + raw(input, "ns") + " expected=" + Arrays.toString(expected) + " actual=" + Arrays.toString(actual));
            }
        }
        System.out.println("Live aiming replay: " + exact + " exact, " + mismatch + " mismatched; " + acquisition + " random acquisition samples and " + forced + " attack-only FORCE samples excluded; largest error=" + largestError);
        for (String example : examples) System.out.println(example);
        if (mismatch != 0 || exact == 0) throw new AssertionError("Live rotation replay failed");
    }
}
