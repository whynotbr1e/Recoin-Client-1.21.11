package ru.recoin.common.util.render.effects;

import java.util.Arrays;
import java.util.stream.Stream;

public enum KillEffectStyle {
    LIGHTNING("Pulse Lightning", "lightning", 0.95F, 0xFFC693FF),
    IMPACT("Impact", "impact", 0.85F, 0xFFFF8BD8),
    SHOCKWAVE("Shockwave", "shockwave", 1.05F, 0xFFAA8CFF),
    INFERNO("Inferno", "inferno", 1.5F, 0xFFFF6022),
    SPIRIT("Spirit", "spirit", 1.8F, 0xFF9BDFFF),
    VORTEX("Vortex", "vortex", 1.3F, 0xFFBE79FF),
    BURN("Burn", "burn", 3.2F, 0xFFFF6D29),
    FREEZE("Freeze", "freeze", 3.0F, 0xFF8ACFFF),
    SINGULARITY("Singularity", "singularity", 2.8F, 0xFFCB76FF),
    SEVER("Sever", "", 1.7F, 0xFFFF4B69),
    PRISON("Prison Realm", "prison", 4.0F, 0xFFB486FF),
    SHAHED("Shahed", "shahed", KillEffectScenes.SHAHED_DURATION, 0xFFFFA85A);

    private final String label;
    final String shader;
    final float seconds;
    final int color;

    KillEffectStyle(String label, String shader, float seconds, int color) {
        this.label = label;
        this.shader = shader;
        this.seconds = seconds;
        this.color = color;
    }

    public static String[] choices(String... existing) {
        return Stream.concat(Arrays.stream(existing), Arrays.stream(values()).map(style -> style.label)).toArray(String[]::new);
    }

    public static KillEffectStyle fromLabel(String label) {
        for (KillEffectStyle style : values()) {
            if (style.label.equalsIgnoreCase(label)) return style;
        }
        return null;
    }

    boolean usesModel() {
        return this == BURN || this == FREEZE || this == SINGULARITY || this == SEVER || this == SHAHED;
    }
}
