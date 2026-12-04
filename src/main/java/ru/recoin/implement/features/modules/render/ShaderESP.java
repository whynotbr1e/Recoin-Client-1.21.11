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
    private final BooleanSetting fill = new BooleanSetting("Заливка", "Свечение внутри силуэта модели")
            .setValue(true);
    private final ValueSetting intensity = new ValueSetting("Glow Intensity", "Brightness of the shader glow")
            .setValue(1.15F).range(0.35F, 2.0F).step(0.05F);
    private final ValueSetting radius = new ValueSetting("Glow Radius", "Framebuffer glow radius in pixels")
            .setValue(5.0F).range(1.0F, 12.0F).step(0.5F);
    private final SelectSetting glowResolution = new SelectSetting("Разрешение свечения", "Чёткость и нагрузка размытия, контур модели сохраняет полное разрешение")
            .value("Половинное", "Четверть", "Полное").selected("Половинное");
    private final MultiSelectSetting targets = new MultiSelectSetting("Targets", "Entities highlighted by Shader ESP")
            .value("Self", "Players", "Naked Players", "Mobs", "Animals", "Items")
            .selected("Players");

    public ShaderESP() {
        super("ShaderESP", "Shader ESP", ModuleCategory.RENDER);
        color.visible(this::isCustomColor);
        setup(targets, colorMode, color, fill, radius, intensity, glowResolution);
    }

    public static ShaderESP getInstance() {
        return Instance.get(ShaderESP.class);
    }

    public boolean shouldHighlight(Entity entity) {
        if (!isState() || entity == null) return false;
        if (entity == mc.player) return targets.isSelected("Self");
        if (entity instanceof PlayerEntity player) {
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
    public float getGlowIntensity() { return intensity.getValue(); }

    public int getGlowDivisor() {
        if (glowResolution.isSelected("Полное")) return 1;
        return glowResolution.isSelected("Четверть") ? 4 : 2;
    }

    public boolean isCustomColor() { return colorMode.isSelected("Custom"); }
    public int getGlowColor() { return color.getColor(); }
    public boolean isFillEnabled() { return fill.isValue(); }

    public int getOutlineColor(Entity entity) {
        return FriendUtils.isFriend(entity)
                ? ShaderEspOutlinePipeline.FRIEND_MARKER : ShaderEspOutlinePipeline.TEXTURE_MARKER;
    }
}
