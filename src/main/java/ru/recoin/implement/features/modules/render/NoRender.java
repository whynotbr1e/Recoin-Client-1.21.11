package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;

@FieldDefaults(level = AccessLevel.PRIVATE,makeFinal = true)
public class NoRender extends Module {
    @lombok.experimental.NonFinal
    private static volatile NoRender instance;

    public static NoRender getInstance() {
        return instance;
    }

    public MultiSelectSetting modeSetting = new MultiSelectSetting("Elements", "Select elements to be ignored")
            .value("Fire", "Bad Effects", "Block Overlay", "Block Breaking Particles", "Glowing Players",
                    "Warden Darkness", "Scoreboard", "Vignette", "Boss Bar", "Wither Hearts", "Weather", "Walls",
                    "Sculk", "Sculk Sensors", "Sculk Particles", "Totem", "Signs", "Item Frames");
    @lombok.experimental.NonFinal transient int lastSculkMask;

    public NoRender() {
        super("NoRender","No Render",ModuleCategory.RENDER);
        setup(modeSetting);
        instance = this;
    }

    public boolean hidesSculk(net.minecraft.block.Block block) {
        if (!isState()) return false;
        if ((block == net.minecraft.block.Blocks.SCULK_SENSOR
                || block == net.minecraft.block.Blocks.CALIBRATED_SCULK_SENSOR) && modeSetting.isSelected("Sculk Sensors")) return true;
        return (block == net.minecraft.block.Blocks.SCULK
                || block == net.minecraft.block.Blocks.SCULK_VEIN || block == net.minecraft.block.Blocks.SCULK_CATALYST
                || block == net.minecraft.block.Blocks.SCULK_SHRIEKER) && modeSetting.isSelected("Sculk");
    }

    public boolean hidesSigns() {
        return isState() && modeSetting.isSelected("Signs");
    }

    public boolean hidesItemFrames() {
        return isState() && modeSetting.isSelected("Item Frames");
    }

    private int sculkMask() {
        return (modeSetting.isSelected("Sculk") ? 1 : 0) | (modeSetting.isSelected("Sculk Sensors") ? 2 : 0);
    }

    // Newly built meshes already use the current filters.
    public void onTerrainReset() {
        lastSculkMask = isState() ? sculkMask() : 0;
    }

    @ru.recoin.api.event.EventHandler
    public void onTick(ru.recoin.implement.events.player.TickEvent event) {
        int mask = sculkMask();
        if (mask != lastSculkMask) {
            lastSculkMask = mask;
            if (mc.world != null) mc.worldRenderer.reload();
        }
    }

    @Override
    public void activate() {
        super.activate();
        lastSculkMask = 0;
    }

    @Override
    public void deactivate() {
        super.deactivate();
        boolean needsRebuild = lastSculkMask != 0 || sculkMask() != 0;
        lastSculkMask = 0;
        if (needsRebuild && mc.world != null) mc.worldRenderer.reload();
    }

}
