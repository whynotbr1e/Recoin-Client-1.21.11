package ru.recoin.implement.features.modules.render;

import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ColorSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.core.Main;

public final class HitColor extends Module {
    private final BooleanSetting useCustomColor = new BooleanSetting("Свой цвет", "Использовать выбранный цвет вместо цвета темы")
            .setValue(false);
    private final ColorSetting color = new ColorSetting("Цвет удара", "Цвет подсветки при получении урона")
            .setColor(0xFFFF0000).visible(useCustomColor::isValue);
    private final SelectSetting paintMode = new SelectSetting("Режим покраски", "Оттенок текстуры или полная заливка")
            .value("Оттенок", "Полная").selected("Оттенок");
    private final ValueSetting transparency = new ValueSetting("Прозрачность", "Непрозрачность цвета удара")
            .setValue(100).range(0, 255).step(1).visible(() -> !paintMode.isSelected("Полная"));
    private final BooleanSetting colorArmor = new BooleanSetting("Красить броню", "Применять цвет удара к броне")
            .setValue(true);

    public HitColor() {
        super("HitColor", "Hit Color", ModuleCategory.RENDER);
        setup(useCustomColor, color, paintMode, transparency, colorArmor);
    }

    public static HitColor getInstance() {
        return Main.getInstance() == null || Main.getInstance().getModuleProvider() == null
                ? null : Instance.get(HitColor.class);
    }

    public int getColorValue() {
        int rgb = useCustomColor.isValue() ? color.getColor() : ColorUtil.getClientColor();
        int alpha = paintMode.isSelected("Полная") ? 255 : transparency.getInt();
        return (alpha << 24) | (rgb & 0x00FFFFFF);
    }

    public boolean shouldColorArmor(Object state) {
        return isState() && colorArmor.isValue()
                && state instanceof LivingEntityRenderState livingState && livingState.hurt;
    }
}
