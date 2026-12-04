package ru.recoin.implement.screens.menu.components.implement.settings.multiselect;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.system.animation.Animation;
import ru.recoin.api.system.animation.Direction;
import ru.recoin.api.system.animation.implement.DecelerateAnimation;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.common.util.render.ScissorManager;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.api.system.shape.ShapeProperties;
import ru.recoin.common.util.math.MathUtil;
import ru.recoin.core.Main;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.implement.screens.menu.components.implement.settings.AbstractSettingComponent;

import java.util.ArrayList;
import java.util.List;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

public class MultiSelectComponent extends AbstractSettingComponent {
    private static final float ROW_HEIGHT = 18;

    private final List<MultiSelectedButton> multiSelectedButtons = new ArrayList<>();

    private final MultiSelectSetting setting;
    private boolean open;

    private float dropdownListX,
            dropDownListY,
            dropDownListWidth,
            dropDownListHeight;

    private final Animation alphaAnimation = new DecelerateAnimation().setMs(300).setValue(1);

    public MultiSelectComponent(MultiSelectSetting setting) {
        super(setting);
        this.setting = setting;

        alphaAnimation.setDirection(Direction.BACKWARDS);

        for (String s : setting.getList()) {
            multiSelectedButtons.add(new MultiSelectedButton(setting, s));
        }
    }

    
    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrices = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());

        String description = StringUtil.ellipsize(MenuDescriptionLocalizer.localize(setting.getDescription()), width - 144, 10);
        height = 34;

        List<String> fullSettingsList = setting.getList();

        this.dropdownListX = x + width - 112;
        this.dropDownListY = y + 26;
        this.dropDownListWidth = 102;
        this.dropDownListHeight = fullSettingsList.size() * ROW_HEIGHT;
        height = 34;

        alphaAnimation.setDirection(open ? Direction.FORWARDS : Direction.BACKWARDS);

        renderSelected(matrices);

        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrices, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), x + 20, y + 11, 0xFFE9EDF4);
        Fonts.getMenuSize(9).drawString(matrices, description, x + 20, y + 21, 0xFF5D6678);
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
            if (MathUtil.isHovered(mouseX, mouseY, dropdownListX, y + 9, dropDownListWidth, 16)) {
                open = !open;
            } else if (open && !isHoveredList(mouseX, mouseY)) {
                open = false;
            }

            if (open) {
                multiSelectedButtons.forEach(selectedButton -> selectedButton.mouseClicked(mouseX, mouseY, button));
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }


    @Override
    public boolean isHover(double mouseX, double mouseY) {
        return open && isHoveredList(mouseX, mouseY);
    }

    
    private void renderSelected(MatrixStack matrix) {
        FontRenderer font = Fonts.getMenuSize(11);
        int x1 = (int) (dropdownListX + 6);
        float fieldY = y + 9;

        rectangle.render(ShapeProperties.create(matrix, dropdownListX, fieldY, dropDownListWidth, 16)
                .round(5)
                .thickness(1)
                .softness(0.5F)
                .outlineColor(0xAA2B303A)
                .color(0xCC141A24)
                .build());

        String selectedText = setting.getSelected().stream()
                .map(ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent::optionName)
                .collect(java.util.stream.Collectors.joining(", "));
        String selectedName = StringUtil.ellipsize(selectedText, dropDownListWidth - 27, 10);

        float offset = dropDownListWidth - 24;

        ScissorManager scissor = Main.getInstance().getScissorManager();
        scissor.push(matrix.peek().getPositionMatrix(), dropdownListX + 6, fieldY, dropDownListWidth - 22, 20);
        font.drawString(matrix, selectedName, x1, fieldY + 4.6, ColorUtil.getText());
        scissor.pop();

        float caretAnim = alphaAnimation.getOutput().floatValue();
        FontRenderer caret = Fonts.getMenuSize(23, Fonts.Type.COMBINED_ICONS);
        float caretX = dropdownListX + dropDownListWidth - 12, caretY = fieldY + 2;
        caret.drawString(matrix, "\uE07F", caretX, caretY, ColorUtil.multAlpha(0xFF8D92A4, 1.0F - caretAnim));
        caret.drawString(matrix, "\uE080", caretX, caretY, ColorUtil.multAlpha(0xFF8D92A4, caretAnim));
    }

    
    private void renderSelectList(DrawContext context, int mouseX, int mouseY, float delta) {
        float opacity = alphaAnimation.getOutput().floatValue();

        rectangle.render(ShapeProperties.create(ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices()), dropdownListX, dropDownListY, dropDownListWidth, dropDownListHeight)
                .round(6)
                .thickness(1.15F)
                .softness(1.2F)
                .outlineColor(ColorUtil.multAlpha(0xFF334052, opacity * 0.74F))
                .color(ColorUtil.multAlpha(0xFF111822, opacity * 0.82F))
                .build());

        float offset = dropDownListY;
        for (MultiSelectedButton button : multiSelectedButtons) {
            button.x = dropdownListX;
            button.y = offset;
            button.width = dropDownListWidth;
            button.height = ROW_HEIGHT;

            button.setAlpha(opacity);

            button.render(context, mouseX, mouseY, delta);
            offset += ROW_HEIGHT;
        }
    }

    
    private boolean isHoveredList(double mouseX, double mouseY) {
        return MathUtil.isHovered(mouseX, mouseY, dropdownListX, y + 9, dropDownListWidth, dropDownListHeight + 17);
    }
}
