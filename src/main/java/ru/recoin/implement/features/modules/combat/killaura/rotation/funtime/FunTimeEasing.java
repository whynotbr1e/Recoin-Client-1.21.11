package ru.recoin.implement.features.modules.combat.killaura.rotation.funtime;

enum FunTimeEasing {
    IN_SINE, OUT_SINE, IN_OUT_SINE,
    IN_QUAD, OUT_QUAD, IN_OUT_QUAD,
    IN_CUBIC, OUT_CUBIC, IN_OUT_CUBIC,
    IN_QUART, OUT_QUART, IN_OUT_QUART,
    IN_QUINT, OUT_QUINT, IN_OUT_QUINT,
    IN_EXPO, OUT_EXPO, IN_OUT_EXPO,
    IN_CIRC, OUT_CIRC, IN_OUT_CIRC,
    IN_BACK, OUT_BACK, IN_OUT_BACK,
    IN_ELASTIC, OUT_ELASTIC, IN_OUT_ELASTIC,
    IN_BOUNCE, OUT_BOUNCE, IN_OUT_BOUNCE;

    double apply(double progress) {
        double value = Math.clamp(progress, 0.0, 1.0);
        if (value == 0.0 || value == 1.0) return value;
        int family = ordinal() / 3;
        return switch (ordinal() % 3) {
            case 0 -> easeIn(family, value);
            case 1 -> 1.0 - easeIn(family, 1.0 - value);
            default -> value < 0.5 ? easeIn(family, value * 2.0) * 0.5
                    : 1.0 - easeIn(family, 2.0 - value * 2.0) * 0.5;
        };
    }

    private static double easeIn(int family, double value) {
        return switch (family) {
            case 0 -> 1.0 - Math.cos(value * Math.PI * 0.5);
            case 1, 2, 3, 4 -> Math.pow(value, family + 1);
            case 5 -> Math.pow(2.0, 10.0 * value - 10.0);
            case 6 -> 1.0 - Math.sqrt(Math.max(0.0, 1.0 - value * value));
            case 7 -> 2.70158 * value * value * value - 1.70158 * value * value;
            case 8 -> -Math.pow(2.0, 10.0 * value - 10.0)
                    * Math.sin((10.0 * value - 10.75) * 2.0 * Math.PI / 3.0);
            default -> 1.0 - bounceOut(1.0 - value);
        };
    }

    private static double bounceOut(double value) {
        if (value < 4.0 / 11.0) return 7.5625 * value * value;
        if (value < 8.0 / 11.0) {
            value -= 6.0 / 11.0;
            return 7.5625 * value * value + 0.75;
        }
        if (value < 10.0 / 11.0) {
            value -= 9.0 / 11.0;
            return 7.5625 * value * value + 0.9375;
        }
        value -= 10.5 / 11.0;
        return 7.5625 * value * value + 0.984375;
    }
}
