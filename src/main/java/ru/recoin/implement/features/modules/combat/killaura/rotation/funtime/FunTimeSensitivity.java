package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

import ru.recoin.common.QuickImports;

public final class FunTimeSensitivity implements QuickImports {
    private static double rawX = Double.NaN;
    private static double rawY = Double.NaN;
    private static double candidate;
    private static int samples;
    private static double observedScale;
    private static double sensitivity = Double.NaN;
    private static boolean scoped;
    private static int mismatches;

    private FunTimeSensitivity() {}

    public static void beginMouse(double x, double y) {
        rawX = x;
        rawY = y;
    }

    public static void endMouse() {
        rawX = rawY = Double.NaN;
    }

    public static void observeTurn(double x, double y) {
        if (Double.isNaN(rawX)) return;
        boolean horizontal = Math.abs(rawX) >= Math.abs(rawY);
        double raw = horizontal ? rawX : rawY;
        double turned = horizontal ? x : y;
        endMouse();
        if (Math.abs(raw) < 0.5 || Math.abs(turned) < 1e-9) return;
        double scale = Math.abs(turned / raw);
        if (observedScale > 0.0) mismatches = approximatelyEqual(scale, observedScale) ? 0 : mismatches + 1;
        if (candidate > 0.0 && approximatelyEqual(scale, candidate)) samples++;
        else {
            candidate = scale;
            samples = 1;
        }
        if (samples >= 3) {
            observedScale = candidate;
            sensitivity = mc.options.getMouseSensitivity().getValue();
            scoped = isScoped();
            mismatches = 0;
        }
    }

    private static boolean approximatelyEqual(double first, double second) {
        return Math.abs(first - second) <= Math.max(first, second) * 0.003;
    }

    private static boolean isScoped() {
        return mc.player != null && mc.options.getPerspective().isFirstPerson() && mc.player.isUsingSpyglass();
    }

    public static float step() {
        if (mc.options.smoothCameraEnabled) return 0.0F;
        double current = mc.options.getMouseSensitivity().getValue();
        boolean scope = isScoped();
        boolean calibrated = observedScale > 0.0 && mismatches < 2 && sensitivity == current && scoped == scope;
        double multiplier = current * 0.6 + 0.2;
        return (float) ((calibrated ? observedScale : multiplier * multiplier * multiplier * (scope ? 1.0 : 8.0)) * 0.15);
    }
}
