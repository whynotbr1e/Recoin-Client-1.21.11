package ru.recoin.implement.features.modules.render;

import net.minecraft.entity.ItemEntity;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;

public final class ItemShader extends Module {
    // The blue channel identifies the rarity in the outline pass.
    private static final int MARKER = 0xFFFB05E0;
    private final SelectSetting style = new SelectSetting("Стиль", "Эффект выпавших предметов")
            .value("Neon", "Hologram", "Ghost").selected("Ghost");
    private final SelectSetting palette = new SelectSetting("Цвет", "Источник цвета подсветки")
            .value("Тема", "По редкости", "Свой").selected("Тема");
    private final ColorSetting tint = new ColorSetting("Свой цвет", "Цвет подсветки").setColor(0xFF91A9FF);
    private final ValueSetting distance = new ValueSetting("Дистанция", "Расстояние в блоках")
            .setValue(48).range(4, 128).step(1);
    private final BooleanSetting throughWalls = new BooleanSetting("Сквозь стены", "Показывать скрытые предметы").setValue(true);
    private final ValueSetting aura = new ValueSetting("Сила ауры", "Яркость ореола")
            .setValue(1.3F).range(0, 2).step(0.05F);
    private final ValueSetting speed = new ValueSetting("Скорость дымки", "Скорость движения дыма")
            .setValue(1).range(0, 3).step(0.05F).visible(() -> style.isSelected("Ghost"));
    private final ValueSetting glitch = new ValueSetting("Глитч", "Смещение полос голограммы")
            .setValue(0.5F).range(0, 1).step(0.05F).visible(this::hologram);
    private final BooleanSetting lines = new BooleanSetting("Скан-линии", "Горизонтальные линии голограммы")
            .setValue(true).visible(this::hologram);
    private final ValueSetting density = new ValueSetting("Плотность предмета", "Плотность окраски силуэта")
            .setValue(0.75F).range(0, 1).step(0.05F);

    public ItemShader() {
        super("ItemShader", "Item Shader", ModuleCategory.RENDER);
        tint.visible(() -> palette.isSelected("Свой"));
        setup(style, palette, tint, distance, throughWalls, aura, speed, glitch, lines, density);
    }

    public static ItemShader getInstance() { return Instance.get(ItemShader.class); }

    public boolean highlights(ItemEntity item) {
        float range = distance.getValue();
        return isState() && mc.player != null && item.isAlive() && mc.player.squaredDistanceTo(item) <= range * range
                && (throughWalls.isValue() || mc.player.canSee(item));
    }

    public static boolean isMarker(int color) { return (color & ~3) == MARKER; }

    public int marker(ItemEntity item) {
        return MARKER | switch (item.getStack().getRarity()) {
            case COMMON -> 0;
            case UNCOMMON -> 1;
            case RARE -> 2;
            case EPIC -> 3;
        };
    }

    private boolean hologram() { return style.isSelected("Hologram"); }
    public int mode() { return style.isSelected("Neon") ? 0 : hologram() ? 1 : 2; }
    public int color() { return palette.isSelected("Свой") ? tint.getColor() : ColorUtil.getClientColor(); }
    public boolean rarity() { return palette.isSelected("По редкости"); }
    public float intensity() { return aura.getValue(); }
    public float opacity() { return density.getValue(); }
    public float smokeSpeed() { return speed.getValue(); }
    public float distortion() { return glitch.getValue(); }
    public boolean scanLines() { return lines.isValue(); }
}
