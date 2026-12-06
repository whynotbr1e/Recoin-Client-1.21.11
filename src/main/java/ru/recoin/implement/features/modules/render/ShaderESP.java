package ru.recoin.implement.features.modules.render;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.render.pipeline.ShaderEspOutlinePipeline;
import ru.recoin.common.util.other.Instance;

public final class ShaderESP extends Module {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private final ColorSetting color = new ColorSetting("Glow Color", "Цвет свечения модели")
            .setColor(0xFF709CFF);
    private final SelectSetting colorMode = new SelectSetting("Color Mode", "Цвет текстуры модели или свой цвет")
            .value("Texture", "Custom").selected("Texture");
    private final BooleanSetting glow = new BooleanSetting("Свечение", "Мягкий ореол вокруг модели")
            .setValue(true);
    private final BooleanSetting outline = new BooleanSetting("Контур", "Чёткая линия по краю силуэта")
            .setValue(true);
    private final BooleanSetting fill = new BooleanSetting("Заливка", "Подсветка внутри силуэта модели");
    private final ValueSetting fillOpacity = new ValueSetting("Прозрачность заливки (%)", "Плотность подсветки внутри силуэта")
            .setValue(35).range(5, 100).step(5).visible(fill::isValue);
    private final ValueSetting brightness = new ValueSetting("Яркость (%)", "Общая яркость эффекта")
            .setValue(100).range(30, 300).step(10);
    private final BooleanSetting shimmer = new BooleanSetting("Перелив", "Бегущий блик на контуре и свечении")
            .setValue(true);
    private final ValueSetting intensity = new ValueSetting("Glow Intensity", "Brightness of the shader glow")
            .setValue(1.8F).range(0.2F, 3.0F).step(0.05F).visible(glow::isValue);
    private final ValueSetting radius = new ValueSetting("Glow Radius", "Framebuffer glow radius in pixels")
            .setValue(16.0F).range(1.0F, 40.0F).step(0.5F).visible(glow::isValue);
    private final SelectSetting glowResolution = new SelectSetting("Разрешение свечения", "Чёткость и нагрузка размытия, контур модели сохраняет полное разрешение")
            .value("Половинное", "Четверть", "Полное").selected("Половинное").visible(glow::isValue);
    private final MultiSelectSetting targets = new MultiSelectSetting("Targets", "Entities highlighted by Shader ESP")
            .value("Self", "Players", "Naked Players", "Mobs", "Animals", "Items")
            .selected("Players");

    public ShaderESP() {
        super("ShaderESP", "Shader ESP", ModuleCategory.RENDER);
        color.visible(this::isCustomColor);
        setup(targets, colorMode, color, glow, radius, intensity, glowResolution, outline, fill, fillOpacity, brightness, shimmer);
    }

    public static ShaderESP getInstance() {
        return Instance.get(ShaderESP.class);
    }

    public boolean shouldHighlight(Entity entity) {
        if (!isState() || entity == null || !entity.isAlive()
                || !(glow.isValue() || outline.isValue() || fill.isValue())) return false;
        if (entity == mc.player) return targets.isSelected("Self");
        if (entity instanceof PlayerEntity player) {
            if (player.isSpectator()) return false;
            if (targets.isSelected("Players")) return true;
            if (!targets.isSelected("Naked Players")) return false;
            return isNaked(player);
        }
        if (entity instanceof ItemEntity) return targets.isSelected("Items");
        if (entity instanceof AnimalEntity) return targets.isSelected("Animals");
        if (entity instanceof MobEntity) return targets.isSelected("Mobs");
        return false;
    }

    private boolean isNaked(PlayerEntity player) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!player.getEquippedStack(slot).isEmpty()) return false;
        }
        return true;
    }

    public float getGlowRadius() { return radius.getValue(); }
    public float getGlowIntensity() { return glow.isValue() ? intensity.getValue() : 0.0F; }
    public boolean hasOutline() { return outline.isValue(); }
    public float getFillOpacity() { return fill.isValue() ? fillOpacity.getValue() / 100.0F : 0.0F; }
    public float getBrightness() { return brightness.getValue() / 100.0F; }
    public boolean hasShimmer() { return shimmer.isValue(); }

    public int getGlowDivisor() {
        if (glowResolution.isSelected("Полное")) return 1;
        return glowResolution.isSelected("Четверть") ? 4 : 2;
    }

    public boolean isCustomColor() { return colorMode.isSelected("Custom"); }
    public int getGlowColor() { return color.getColor(); }

    public int getOutlineColor(Entity entity) {
        return FriendUtils.isFriend(entity)
                ? ShaderEspOutlinePipeline.FRIEND_MARKER : ShaderEspOutlinePipeline.TEXTURE_MARKER;
    }
}
