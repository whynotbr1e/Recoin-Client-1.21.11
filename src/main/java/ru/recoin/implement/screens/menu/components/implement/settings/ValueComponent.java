package ru.recoin.implement.screens.menu.components.implement.settings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

public class ValueComponent extends AbstractSettingComponent {
    private static final double SLIDER_LERP_SMOOTH = 2.6D;
    private static final float LABEL_X = 20;
    private static final float EDGE_PAD = 8;
    private static final float TRACK_HEIGHT = 2.5F;
    private static final float THUMB_DIAMETER = 8;

    private final ValueSetting setting;

    private boolean dragging;
    private double animation;
    private float sliderX, sliderCenterY, sliderWidth;

    public ValueComponent(ValueSetting setting) {
        super(setting);
        this.setting = setting;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        height = 38;
        int accent = Hud.getInstance().colorSetting.getColor();

        sliderX = x + LABEL_X;
        sliderWidth = Math.max(40, x + width - EDGE_PAD - sliderX);
        sliderCenterY = y + 31;

        String value = StringUtil.ellipsize(String.valueOf(setting.getValue()), 40, 11);
        float valueWidth = Fonts.getMenuSize(11, INTER_SEMI).getStringWidth(value);
        float valueX = x + width - EDGE_PAD - valueWidth;

        float descWidth = Math.max(20, valueX - (x + LABEL_X) - 6);
        String description = StringUtil.ellipsize(MenuDescriptionLocalizer.localize(setting.getDescription()), descWidth, 9);

        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), x + LABEL_X, y + 11, 0xFFE9EDF4);
        Fonts.getMenuSize(9).drawString(matrix, description, x + LABEL_X, y + 21, 0xFF5D6678);
        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, value, valueX, y + 11,
                ColorUtil.multAlpha(accent, 0.95F));

        if (dragging) {
            applyDrag(mouseX);
        }
        drawSlider(matrix, accent);
    }

    private void drawSlider(MatrixStack matrix, int accent) {
        float range = setting.getMax() - setting.getMin();
        float percent = range == 0 ? 0 : MathHelper.clamp((setting.getValue() - setting.getMin()) / range, 0F, 1F);
        animation = MathUtil.interpolateSmooth(SLIDER_LERP_SMOOTH, animation, sliderWidth * percent);
        float fillWidth = MathHelper.clamp((float) animation, 0F, sliderWidth);

        float trackY = sliderCenterY - TRACK_HEIGHT / 2F;
        rectangle.render(ShapeProperties.create(matrix, sliderX, trackY, sliderWidth, TRACK_HEIGHT)
                .round(TRACK_HEIGHT / 2F)
                .color(0xFF2A3242)
                .build());
        rectangle.render(ShapeProperties.create(matrix, sliderX, trackY, fillWidth, TRACK_HEIGHT)
                .round(TRACK_HEIGHT / 2F)
                .color(ColorUtil.multBright(accent, 0.82F), accent, ColorUtil.multBright(accent, 0.82F), accent)
                .build());

        float thumbX = sliderX + fillWidth;
        rectangle.render(ShapeProperties.create(matrix, thumbX - 5, sliderCenterY - 5, 10, 10)
                .round(5)
                .color(ColorUtil.multAlpha(accent, 0.16F))
                .build());
        rectangle.render(ShapeProperties.create(matrix, thumbX - THUMB_DIAMETER / 2F, sliderCenterY - THUMB_DIAMETER / 2F, THUMB_DIAMETER, THUMB_DIAMETER)
                .round(THUMB_DIAMETER / 2F)
                .color(0xFFFFFFFF)
                .build());
    }

    private void applyDrag(double mouseX) {
        float difference = MathHelper.clamp((float) mouseX - sliderX, 0F, sliderWidth);
        BigDecimal bd = BigDecimal.valueOf((difference / sliderWidth) * (setting.getMax() - setting.getMin()) + setting.getMin())
                .setScale(2, RoundingMode.HALF_UP);
        float value = difference == 0 ? setting.getMin() : bd.floatValue();
        if (setting.isInteger()) value = (int) value;
        setting.setValue(value);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean hoveredSlider = MathUtil.isHovered(mouseX, mouseY, sliderX - 3, sliderCenterY - 6, sliderWidth + 6, 12);
        if (hoveredSlider && button == 0) {
            dragging = true;
            applyDrag(mouseX);
        }
        if (hoveredSlider && button == 2) {
            setting.setValue(setting.getDefaultValue());
            dragging = false;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
