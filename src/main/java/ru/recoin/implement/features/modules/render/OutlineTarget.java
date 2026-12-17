package ru.recoin.implement.features.modules.render;

import net.minecraft.entity.Entity;

/** Reuse the current entity's selection across culling, isGlowing and render-state preparation. */
public enum OutlineTarget {
    NONE, GLASS, SHADER;

    private static Thread collectingThread;
    private static ShaderESP shader;
    private static int mask;
    private static PlayerGlass glass;
    private static Entity lastEntity;
    private static OutlineTarget lastTarget;

    public static void beginPass() {
        collectingThread = Thread.currentThread();
        shader = ShaderESP.getInstance();
        glass = PlayerGlass.getInstance();
        mask = shader == null ? 0 : shader.targetMask();
        if (mask == 0) shader = null;
        if (glass != null && !glass.isState()) glass = null;
        lastEntity = null;
    }

    public static void endPass() {
        lastEntity = null;
        shader = null;
        glass = null;
        collectingThread = null;
    }

    public static OutlineTarget of(Entity entity) {
        if (Thread.currentThread() != collectingThread) {
            return select(entity, ShaderESP.getInstance(), PlayerGlass.getInstance());
        }
        if (glass == null && shader == null) return NONE;
        if (entity != lastEntity) {
            lastTarget = glass != null && glass.shouldGlass(entity) ? GLASS
                    : shader != null && shader.shouldHighlight(entity, mask) ? SHADER : NONE;
            lastEntity = entity;
        }
        return lastTarget;
    }

    private static OutlineTarget select(Entity entity, ShaderESP shader, PlayerGlass glass) {
        if (glass != null && glass.shouldGlass(entity)) return GLASS;
        return shader != null && shader.shouldHighlight(entity) ? SHADER : NONE;
    }
}
