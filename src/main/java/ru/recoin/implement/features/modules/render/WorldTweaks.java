package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.NonFinal;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import net.minecraft.client.gl.Framebuffer;
import ru.recoin.common.util.render.LegacyRenderSystem;
import ru.recoin.common.util.render.pipeline.AuroraSkyPipeline;
import ru.recoin.common.util.render.pipeline.SkyShaderPipeline;
import ru.recoin.common.util.render.pipeline.StardustSkyPipeline;
import ru.recoin.common.util.render.pipeline.NebulaSkyPipeline;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.common.util.render.pipeline.AtmospherePipeline;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import ru.recoin.common.util.render.pipeline.FogBlurPipeline;
import ru.recoin.implement.events.player.GlobalTickEvent;
import java.awt.Color;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class WorldTweaks extends Module {
    private float fixedSkyFov = -1.0F;
    private int cachedSecondarySource = Integer.MIN_VALUE;
    private int cachedSecondaryPreset = -1;
    private int cachedSecondaryColor;
    public static WorldTweaks getInstance() {
        return Instance.get(WorldTweaks.class);
    }

    public final MultiSelectSetting modeSetting = new MultiSelectSetting("World Setting", "Allows you to customize world")
            .value("Time", "Fog", "Fog Blur", "Sky Shader", "Aurora Sky");
    private final transient FogBlurPipeline fogBlur = new FogBlurPipeline();
    public final ValueSetting fogBlurStrength = new ValueSetting("Fog Blur Strength", "Distance blur radius")
            .setValue(6.0F).range(1.0F, 16.0F).step(0.5F).visible(() -> modeSetting.isSelected("Fog Blur"));

    public final SelectSetting skyShader = new SelectSetting("Sky Shader", "Animated custom sky palette")
            .value("Black Hole", "Aurora", "Stardust", "Deep Space", "Nebula", "Summer", "Horizon",
                    "Synthwave", "Gas Giant", "Rift", "Blood Moon", "Crimson", "Cosmic")
            .visible(() -> modeSetting.isSelected("Sky Shader"));

    public final SelectSetting skyColorMode = new SelectSetting("Sky Color", "Use theme or a custom shader tint")
            .value("Theme", "Custom").selected("Theme")
            .visible(() -> modeSetting.isSelected("Sky Shader"));

    public final ColorSetting skyColor = new ColorSetting("Custom Sky Color", "Custom shader tint")
            .setColor(0xFF7C72FF)
            .visible(() -> modeSetting.isSelected("Sky Shader") && skyColorMode.isSelected("Custom"));

    public final ValueSetting starDensity = new ValueSetting("Star Density", "Number of rendered stars")
            .setValue(1880.0F).range(220.0F, 3600.0F).step(20.0F)
            .visible(this::usesStardustSky);
    public final ValueSetting skyBrightness = new ValueSetting("Sky Brightness", "Sky brightness")
            .setValue(1.55F).range(0.2F, 2.75F).step(0.05F)
            .visible(this::usesStardustSky);
    public final SelectSetting skyTime = new SelectSetting("Sky Time", "Forced sky time")
            .value("Day", "Sunset", "Dawn", "Night", "Midnight", "Noon").selected("Night")
            .visible(this::usesStardustSky);

    public final ValueSetting timeSetting = new ValueSetting("Time", "Sets the value of the time")
            .setValue(12).range(0, 24).visible(() -> modeSetting.isSelected("Time"));

    public final ValueSetting distanceSetting = new ValueSetting("Fog Distance", "Distance at which fog reaches full strength")
            .setValue(100).range(20, 200).visible(() -> modeSetting.isSelected("Fog") || modeSetting.isSelected("Fog Blur"));

    private final SelectSetting auroraColors = new SelectSetting("Цвета сияния", "Цвета сияния: тема клиента или свои")
            .value("Тема", "Свои").selected("Тема").visible(() -> modeSetting.isSelected("Aurora Sky"));
    private final ColorSetting auroraLowColor = new ColorSetting("Нижний цвет сияния", "Цвет у основания занавесей")
            .setColor(0xFF3DFFB0).visible(() -> modeSetting.isSelected("Aurora Sky") && auroraColors.isSelected("Свои"));
    private final ColorSetting auroraHighColor = new ColorSetting("Верхний цвет сияния", "Цвет на верхушках занавесей")
            .setColor(0xFF9D5CFF).visible(() -> modeSetting.isSelected("Aurora Sky") && auroraColors.isSelected("Свои"));
    private final ValueSetting auroraIntensity = new ValueSetting("Яркость сияния", "Насколько ярко светит сияние")
            .setValue(1.0F).range(0.2F, 3.0F).step(0.05F).visible(() -> modeSetting.isSelected("Aurora Sky"));
    private final ValueSetting auroraSpeed = new ValueSetting("Скорость сияния", "Как быстро колышутся занавеси")
            .setValue(1.0F).range(0.1F, 4.0F).step(0.05F).visible(() -> modeSetting.isSelected("Aurora Sky"));
    private final ValueSetting auroraHeight = new ValueSetting("Высота сияния", "Высота занавесей над горизонтом")
            .setValue(0.8F).range(0.3F, 2.0F).step(0.05F).visible(() -> modeSetting.isSelected("Aurora Sky"));
    private final SelectSetting auroraQuality = new SelectSetting("Качество сияния", "Больше слоёв - глубже складки, но дороже для FPS")
            .value("Низкое", "Среднее", "Высокое").selected("Среднее").visible(() -> modeSetting.isSelected("Aurora Sky"));
    private final BooleanSetting auroraOnlyNight = new BooleanSetting("Сияние только ночью", "Днём сияние гаснет")
            .setValue(true).visible(() -> modeSetting.isSelected("Aurora Sky"));
    private final BooleanSetting auroraHorizonGlow = new BooleanSetting("Свечение горизонта", "Мягкая подсветка у горизонта")
            .setValue(true).visible(() -> modeSetting.isSelected("Aurora Sky"));
    private float auroraVisibility;

    public WorldTweaks() {
        super("WorldTweaks", "World Tweaks", ModuleCategory.RENDER);
        setup(modeSetting, timeSetting, distanceSetting, fogBlurStrength, skyShader, skyColorMode, skyColor,
                starDensity, skyBrightness, skyTime, auroraColors, auroraLowColor, auroraHighColor, auroraIntensity,
                auroraSpeed, auroraHeight, auroraQuality, auroraOnlyNight, auroraHorizonGlow);
    }

    private static final AtmospherePipeline FOG_PIPELINE = new AtmospherePipeline();
    private final Matrix4f fogInverseProjection = new Matrix4f();
    private final Matrix4f fogRotation = new Matrix4f();
    private final Vector3f fogCamera = new Vector3f();
    private final long fogStart = System.currentTimeMillis();

    public static void renderFog(Matrix4f projection) {
        WorldTweaks module = getInstance();
        if (module == null || !module.customFogEnabled() || projection == null || mc.world == null
                || mc.gameRenderer == null || mc.gameRenderer.isRenderingPanorama()) return;
        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null) return;
        module.fogInverseProjection.set(projection).invert();
        module.fogRotation.rotation(camera.getRotation());
        Vec3d position = camera.getCameraPos();
        module.fogCamera.set((float) position.x, (float) position.y, (float) position.z);
        double day = MathHelper.fractionalPart(mc.world.getTimeOfDay() / 24000.0D - 0.25D);
        double skyAngle = (day * 2.0D + (0.5D - Math.cos(day * Math.PI) / 2.0D)) / 3.0D;
        float sunAngle = (float) (Math.PI / 2.0D - skyAngle * Math.PI * 2.0D);
        float density = 100.0F / module.distanceSetting.getValue();
        float time = (System.currentTimeMillis() - module.fogStart) / 1000.0F;
        int color = ColorUtil.overCol(ColorUtil.getClientColor(), 0xFFC8CCD4, 0.55F);
        FOG_PIPELINE.drawFog(projection, module.fogRotation, module.fogCamera, time, density, color, sunAngle);
    }

    public boolean customSkyEnabled() {
        return isState() && modeSetting.isSelected("Sky Shader");
    }

    public int skyShaderMode() {
        if (skyShader.isSelected("Aurora")) return 1;
        if (skyShader.isSelected("Deep Space")) return 3;
        if (skyShader.isSelected("Summer")) return 7;
        if (skyShader.isSelected("Horizon")) return 9;
        if (skyShader.isSelected("Synthwave")) return 11;
        if (skyShader.isSelected("Gas Giant")) return 12;
        if (skyShader.isSelected("Rift")) return 13;
        if (skyShader.isSelected("Blood Moon")) return 14;
        if (skyShader.isSelected("Crimson")) return 15;
        if (skyShader.isSelected("Cosmic")) return 16;
        return 0;
    }

    public boolean customFogEnabled() {
        Atmosphere atmosphere = Atmosphere.getInstance();
        return isState() && modeSetting.isSelected("Fog") && !modeSetting.isSelected("Fog Blur")
                && (atmosphere == null || !atmosphere.isState());
    }

    public boolean fogBlurEnabled() {
        return isState() && modeSetting.isSelected("Fog Blur");
    }

    public void renderFogBlur(Matrix4f projection) {
        if (fogBlurEnabled() && mc.world != null && mc.player != null && !mc.gameRenderer.isRenderingPanorama()) {
            fogBlur.draw(projection, distanceSetting.getValue(), fogBlurStrength.getValue());
        } else {
            fogBlur.close();
        }
    }

    @EventHandler
    public void onGlobalTick(GlobalTickEvent event) {
        if (mc.world == null || !fogBlurEnabled()) fogBlur.close();
    }

    public int fogColor() {
        return ColorUtil.getClientColor();
    }

    public int shaderColor() {
        return skyColorMode.isSelected("Custom") ? skyColor.getColor() : ColorUtil.getClientColor();
    }

    public float skyProjectionFov() {
        return mc.options != null ? mc.options.getFov().getValue() : 70.0F;
    }

    public boolean usesStardustSky() {
        return customSkyEnabled() && (skyShader.isSelected("Aurora") || skyShader.isSelected("Stardust"));
    }

    public boolean usesNebulaSky() {
        return customSkyEnabled() && skyShader.isSelected("Nebula");
    }

    public int stardustPreset() { return skyShader.isSelected("Stardust") ? 1 : 0; }
    public float stardustIntensity() { return Math.min(skyBrightness.getValue() * 0.74F, 1.65F); }
    public float stardustTime() {
        float ticks = switch (skyTime.getSelected()) {
            case "Day" -> 1000.0F; case "Sunset" -> 12000.0F; case "Dawn" -> 23000.0F;
            case "Midnight" -> 18000.0F; case "Noon" -> 6000.0F; default -> 14000.0F;
        };
        return ticks / 24000.0F;
    }
    public int stardustPrimaryColor() { return shaderColor() & 0x00FFFFFF; }
    public int stardustSecondaryColor() {
        int rgb = stardustPrimaryColor();
        int preset = stardustPreset();
        if (rgb == cachedSecondarySource && preset == cachedSecondaryPreset) return cachedSecondaryColor;
        float[] hsb = Color.RGBtoHSB(rgb >>> 16 & 255, rgb >>> 8 & 255, rgb & 255, null);
        float shift = preset == 1 ? .34F : .32F;
        float saturation = preset == 1 ? .68F : .74F;
        float value = preset == 1 ? 1.08F : .92F;
        cachedSecondarySource = rgb;
        cachedSecondaryPreset = preset;
        cachedSecondaryColor = Color.HSBtoRGB(hsb[0] + shift - (float)Math.floor(hsb[0] + shift),
                Math.min(1.0F, saturation + hsb[1] * .2F), Math.min(1.0F, value + hsb[2] * .1F)) & 0x00FFFFFF;
        return cachedSecondaryColor;
    }

    public boolean auroraEnabled() {
        return isState() && modeSetting.isSelected("Aurora Sky");
    }

    public void renderAurora(Framebuffer target, Camera camera) {
        if (mc.world == null || camera == null || !mc.world.getDimension().hasSkyLight()) return;
        float wanted = auroraTargetVisibility();
        auroraVisibility += (wanted - auroraVisibility) * 0.04F;
        if (auroraVisibility < 0.002F) return;

        int low = auroraColors.isSelected("Свои") ? auroraLowColor.getColor() : ColorUtil.getClientColor();
        int high = auroraColors.isSelected("Свои") ? auroraHighColor.getColor() : ColorUtil.fade(180);
        int slices = switch (auroraQuality.getSelected()) {
            case "Низкое" -> 24;
            case "Высокое" -> 50;
            default -> 36;
        };
        float fov = LegacyRenderSystem.getLastFov();
        if (fov <= 0.0F) fov = mc.options.getFov().getValue().floatValue();
        AuroraSkyPipeline.getInstance().draw(target, camera.getYaw(), camera.getPitch(), fov, low, high,
                auroraIntensity.getValue() * MusicPulse.auroraBoost(), auroraHeight.getValue(), auroraSpeed.getValue(), slices, auroraVisibility,
                auroraHorizonGlow.isValue() ? 1.0F : 0.0F);
    }

    private float auroraTargetVisibility() {
        float night = 1.0F;
        if (auroraOnlyNight.isValue()) {
            float time = Math.floorMod(mc.world.getTimeOfDay(), 24000L);
            if (time < 12000.0F) night = 0.0F;
            else if (time < 13800.0F) night = (time - 12000.0F) / 1800.0F;
            else if (time > 22200.0F) night = 1.0F - (time - 22200.0F) / 1800.0F;
        }
        float weather = 1.0F - mc.world.getRainGradient(1.0F) * 0.75F;
        return MathHelper.clamp(night * weather, 0.0F, 1.0F);
    }

    @Override
    public void activate() {
        fixedSkyFov = mc.options != null ? mc.options.getFov().getValue() : 70.0F;
        auroraVisibility = 0.0F;
    }

    @Override
    public void deactivate() {
        super.deactivate();
        fixedSkyFov = -1.0F;
    }

    @Override
    public void clearWorldState() {
        fogBlur.close();
        FOG_PIPELINE.close();
        AuroraSkyPipeline.getInstance().close();
        SkyShaderPipeline.getInstance().close();
        StardustSkyPipeline.getInstance().close();
        NebulaSkyPipeline.getInstance().close();
    }
}
