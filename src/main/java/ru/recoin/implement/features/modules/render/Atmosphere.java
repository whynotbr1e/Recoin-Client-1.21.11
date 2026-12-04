package ru.recoin.implement.features.modules.render;

import org.joml.Matrix4f;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.pipeline.AtmospherePipeline;
import ru.recoin.implement.features.modules.render.atmosphere.SystemAtmosphereSettings;

public final class Atmosphere extends Module {
    private static final AtmospherePipeline PIPELINE = new AtmospherePipeline();
    private final SystemAtmosphereSettings original = new SystemAtmosphereSettings();
    public final SelectSetting mode = original.modeSetting();

    public Atmosphere() {
        super("Atmosphere", "Atmosphere", ModuleCategory.RENDER);
        setup(original.roots());
    }

    public static Atmosphere getInstance() {
        return Instance.get(Atmosphere.class);
    }

    public boolean hasSnowCover() {
        return original.kind() == 1;
    }

    public boolean forcesNight() {
        return isState() && (original.kind() == 6 && original.flag(0x4040)
                || original.kind() == 8 && original.auroraNight.isValue());
    }

    @Override
    public void activate() {
        PIPELINE.reset();
    }

    @Override
    public void deactivate() {
        PIPELINE.close();
    }

    public static void render(Matrix4f projection) {
        Atmosphere module = getInstance();
        if (module == null || !module.isState() || projection == null || mc.world == null
                || mc.player == null || mc.gameRenderer.isRenderingPanorama()) return;
        PIPELINE.draw(module.original, projection);
    }

    public static void closeGraphics() {
        PIPELINE.close();
    }

    public static void captureTerrainDepth() {
        Atmosphere module = getInstance();
        if (module != null && module.isState() && module.hasSnowCover()) PIPELINE.captureTerrainDepth();
    }
}
