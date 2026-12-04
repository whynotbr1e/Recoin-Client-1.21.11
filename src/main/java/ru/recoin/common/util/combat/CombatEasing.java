package ru.recoin.common.util.combat;

@FunctionalInterface
public interface CombatEasing {
    CombatEasing LINEAR = t -> t;
    CombatEasing QUART_OUT = t -> 1.0D - Math.pow(1.0D - t, 4.0D);
    CombatEasing QUART_IN_OUT = t -> t < 0.5D ? Math.pow(2.0D, 3.0D) * Math.pow(t, 4.0D) : 1.0D - Math.pow(-2.0D * t + 2.0D, 4.0D) / 2.0D;
    CombatEasing CIRC_OUT = t -> Math.sqrt(1.0D - Math.pow(t - 1.0D, 2.0D));
    CombatEasing BOUNCE_OUT = t -> {
        if (t < 1.0D / 2.75D) return 7.5625D * t * t;
        if (t < 2.0D / 2.75D) return 7.5625D * Math.pow(t - 1.5D / 2.75D, 2.0D) + 0.75D;
        if (t < 2.5D / 2.75D) return 7.5625D * Math.pow(t - 2.25D / 2.75D, 2.0D) + 0.9375D;
        return 7.5625D * Math.pow(t - 2.625D / 2.75D, 2.0D) + 0.984375D;
    };
    CombatEasing BOUNCE_IN_OUT = t -> t < 0.5D
            ? (1.0D - BOUNCE_OUT.ease(1.0D - 2.0D * t)) / 2.0D
            : (1.0D + BOUNCE_OUT.ease(2.0D * t - 1.0D)) / 2.0D;

    double ease(double t);
}
