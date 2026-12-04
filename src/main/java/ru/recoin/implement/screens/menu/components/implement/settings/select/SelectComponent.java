package ru.recoin.implement.screens.menu.components.implement.settings.select;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.core.Main;
import ru.recoin.implement.features.modules.render.Hud;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.implement.screens.menu.components.implement.settings.AbstractSettingComponent;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.MathHelper;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

public class SelectComponent extends AbstractSettingComponent {
    private static final float PILL_HEIGHT = 18;
    private static final float MIN_PILL_WIDTH = 92;
    private static final float MAX_PILL_WIDTH = 148;
    private static final float CARET_AREA = 13;
    private static final float ROW_HEIGHT = 18;

    private final List<SelectedButton> selectedButtons = new ArrayList<>();

    private final SelectSetting setting;
    private boolean open;

    private float pillX, pillY, pillWidth;
    private float dropdownListX, dropDownListY, dropDownListWidth, dropDownListHeight;
    private double scroll;
    private double smoothScroll;

    private final Animation alphaAnimation = new DecelerateAnimation()
            .setMs(300).setValue(1);

    public SelectComponent(SelectSetting setting) {
        super(setting);
        this.setting = setting;

        alphaAnimation.setDirection(Direction.BACKWARDS);

        for (String s : setting.getList()) {
            selectedButtons.add(new SelectedButton(setting, s));
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrices = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        height = 30;
        int accent = Hud.getInstance().colorSetting.getColor();

        String selectedName = ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent
                .optionName(setting.getName(), setting.getSelected());
        float selectedWidth = Fonts.getMenuSize(10, INTER_SEMI).getStringWidth(selectedName) + 22 + CARET_AREA;
        pillWidth = MathHelper.clamp(selectedWidth, MIN_PILL_WIDTH, Math.min(MAX_PILL_WIDTH, width * 0.48F));
        pillX = x + width - 8 - pillWidth;
        pillY = y + 6;
        String shown = StringUtil.ellipsize(selectedName, pillWidth - 14 - CARET_AREA, 10);

        float widest = pillWidth;
        for (String value : setting.getList()) {
            widest = Math.max(widest, Fonts.getMenuSize(10, INTER_SEMI).getStringWidth(
                    ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.optionName(setting.getName(), value)) + 22);
        }
        dropDownListWidth = MathHelper.clamp(widest, MIN_PILL_WIDTH, Math.min(168, width - 32));
        dropdownListX = pillX + pillWidth - dropDownListWidth;
        dropDownListHeight = Math.min(setting.getList().size() * ROW_HEIGHT, 104);
        float belowY = pillY + PILL_HEIGHT + 3;
        float aboveY = pillY - dropDownListHeight - 3;
        dropDownListY = belowY + dropDownListHeight > mc.getWindow().getScaledHeight() - 44 && aboveY > 8 ? aboveY : belowY;

        alphaAnimation.setDirection(open ? Direction.FORWARDS : Direction.BACKWARDS);

        float descWidth = Math.max(20, pillX - (x + 20) - 6);
        String description = StringUtil.ellipsize(MenuDescriptionLocalizer.localize(setting.getDescription()), descWidth, 9);

        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrices, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), x + 20, y + 11, 0xFFE9EDF4);
        Fonts.getMenuSize(9).drawString(matrices, description, x + 20, y + 21, 0xFF5D6678);

        renderPill(matrices, shown, accent);
    }

    @Override
    public void renderOverlay(DrawContext context, int mouseX, int mouseY, float delta) {
        if (!alphaAnimation.isFinished(Direction.BACKWARDS)) {
            renderSelectList(context, mouseX, mouseY, delta);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (MathUtil.isHovered(mouseX, mouseY, pillX, pillY, pillWidth, PILL_HEIGHT)) {
                open = !open;
            } else if (open && !isHoveredList(mouseX, mouseY)) {
                open = false;
            }

            if (open) {
                selectedButtons.forEach(selectedButton -> selectedButton.mouseClicked(mouseX, mouseY, button));
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isHover(double mouseX, double mouseY) {
        return open && isHoveredList(mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        if (open && isHoveredList(mouseX, mouseY)) {
            scroll += amount * 18;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, amount);
    }

    private void renderPill(MatrixStack matrices, String shown, int accent) {
        rectangle.render(ShapeProperties.create(matrices, pillX, pillY, pillWidth, PILL_HEIGHT)
                .round(5.5F)
                .thickness(1)
                .outlineColor(open ? ColorUtil.multAlpha(accent, 0.75F) : 0x14FFFFFF)
                .color(0xFF121823)
                .build());

        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrices.peek().getPositionMatrix(), pillX + 8, pillY, pillWidth - CARET_AREA - 8, PILL_HEIGHT);
        Fonts.getMenuSize(10, INTER_SEMI).drawString(matrices, shown, pillX + 8, pillY + 6.0F, 0xFFE9EDF4);
        scissor.pop();

        drawCaret(matrices, pillX + pillWidth - 14F, pillY + 3.5F, accent);
    }

    private void drawCaret(MatrixStack matrices, float cx, float ty, int accent) {
        float anim = alphaAnimation.getOutput().floatValue();
        int color = ColorUtil.overCol(0xFF8D92A4, ColorUtil.multAlpha(accent, 0.95F), anim);
        Fonts.getMenuSize(23, Fonts.Type.COMBINED_ICONS).drawString(matrices, "\uE07F", cx, ty, ColorUtil.multAlpha(color, 1.0F - anim));
        Fonts.getMenuSize(23, Fonts.Type.COMBINED_ICONS).drawString(matrices, "\uE080", cx, ty, ColorUtil.multAlpha(color, anim));
    }

    private void renderSelectList(DrawContext context, int mouseX, int mouseY, float delta) {
        float opacity = alphaAnimation.getOutput().floatValue();
        float contentHeight = selectedButtons.size() * ROW_HEIGHT;
        float maxScroll = Math.max(0, contentHeight - dropDownListHeight);
        scroll = MathHelper.clamp(scroll, -maxScroll, 0);
        smoothScroll = MathUtil.interpolateSmooth(2.6D, smoothScroll, scroll);

        MatrixStack matrices = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        rectangle.render(ShapeProperties.create(matrices, dropdownListX, dropDownListY, dropDownListWidth, dropDownListHeight)
                .round(6)
                .thickness(1.15F)
                .softness(1.2F)
                .outlineColor(ColorUtil.multAlpha(0xFF334052, opacity * 0.74F))
                .color(ColorUtil.multAlpha(0xFF111822, opacity * 0.82F))
                .build());

        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrices.peek().getPositionMatrix(), dropdownListX, dropDownListY + 1, dropDownListWidth, dropDownListHeight - 2);
        float offset = dropDownListY + (float) smoothScroll;
        for (SelectedButton button : selectedButtons) {
            button.x = dropdownListX;
            button.y = offset;
            button.width = dropDownListWidth;
            button.height = ROW_HEIGHT;

            button.setAlpha(opacity);

            if (offset + ROW_HEIGHT >= dropDownListY && offset <= dropDownListY + dropDownListHeight) {
                button.render(context, mouseX, mouseY, delta);
            }
            offset += ROW_HEIGHT;
        }
        scissor.pop();

        if (contentHeight > dropDownListHeight) {
            float thumbH = MathHelper.clamp(dropDownListHeight / contentHeight * dropDownListHeight, 18.0F, dropDownListHeight);
            float progress = MathHelper.clamp((float) (-smoothScroll / Math.max(1.0F, maxScroll)), 0.0F, 1.0F);
            float thumbY = dropDownListY + (dropDownListHeight - thumbH) * progress;
            rectangle.render(ShapeProperties.create(matrices, dropdownListX + dropDownListWidth - 4, dropDownListY + 4, 2, dropDownListHeight - 8)
                    .round(1)
                    .color(ColorUtil.multAlpha(0xFF2A3242, opacity))
                    .build());
            rectangle.render(ShapeProperties.create(matrices, dropdownListX + dropDownListWidth - 4.5F, thumbY + 2, 3, thumbH - 4)
                    .round(1.5F)
                    .color(ColorUtil.multAlpha(Hud.getInstance().colorSetting.getColor(), 0.72F * opacity))
                    .build());
        }
    }

    private boolean isHoveredList(double mouseX, double mouseY) {
        return MathUtil.isHovered(mouseX, mouseY, dropdownListX, dropDownListY, dropDownListWidth, dropDownListHeight)
                || MathUtil.isHovered(mouseX, mouseY, pillX, pillY, pillWidth, PILL_HEIGHT);
    }
}
