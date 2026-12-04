package ru.recoin.implement.screens.menu.components.implement.settings;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import ru.recoin.api.feature.module.setting.implement.GroupSetting;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.screens.menu.MenuDescriptionLocalizer;
import ru.recoin.implement.screens.menu.components.implement.other.CheckComponent;
import ru.recoin.implement.screens.menu.components.implement.other.SettingComponent;
import ru.recoin.implement.screens.menu.components.implement.window.AbstractWindow;
import ru.recoin.implement.screens.menu.components.implement.window.implement.settings.group.GroupWindow;

import static ru.recoin.api.system.font.Fonts.Type.INTER_SEMI;

public class GroupComponent extends AbstractSettingComponent {
    private final CheckComponent checkComponent = new CheckComponent();
    private final SettingComponent settingComponent = new SettingComponent();

    private final GroupSetting setting;

    public GroupComponent(GroupSetting setting) {
        super(setting);
        this.setting = setting;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MatrixStack matrix = ru.recoin.common.util.render.MatrixStackCompat.from(context.getMatrices());
        String description = StringUtil.ellipsize(MenuDescriptionLocalizer.localize(setting.getDescription()), width - 76, 10);
        height = 34;

        Fonts.getMenuSize(11, INTER_SEMI).drawString(matrix, ru.recoin.implement.screens.menu.components.implement.other.DropdownMenuComponent.settingName(setting.getName()), x + 20, y + 11, 0xFFE9EDF4);
        Fonts.getMenuSize(9).drawString(matrix, description, x + 20, y + 21, 0xFF5D6678);

        if (setting.isCheckbox()) {
            ((CheckComponent) checkComponent.position(x + width - 34, y + 11))
                    .setRunnable(() -> setting.setValue(!setting.isValue()))
                    .setState(setting.isValue())
                    .render(context, mouseX, mouseY, delta);
        }

        ((SettingComponent) settingComponent.position(x + width - (setting.isCheckbox() ? 51 : 34), y + 13.5F))
                .setRunnable(() -> spawnWindow(mouseX, mouseY))
                .render(context, mouseX, mouseY, delta);
    }
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (setting.isCheckbox()) {
            checkComponent.mouseClicked(mouseX, mouseY, button);
        }
        settingComponent.mouseClicked(mouseX, mouseY, button);
        return super.mouseClicked(mouseX, mouseY, button);
    }


    private void spawnWindow(int mouseX, int mouseY) {
        AbstractWindow existingWindow = null;

        for (AbstractWindow window : windowManager.getWindows()) {
            if (window instanceof GroupWindow && ((GroupWindow) window).getSetting() == setting) {
                existingWindow = window;
                break;
            }
        }

        if (existingWindow != null) {
            windowManager.delete(existingWindow);
        } else {
            float windowWidth = 210;
            float windowHeight = 23;
            float windowX = Math.min(mouseX + 5, mc.getWindow().getScaledWidth() - windowWidth - 8);
            float windowY = Math.min(mouseY + 5, mc.getWindow().getScaledHeight() - 220);
            AbstractWindow groupWindow = new GroupWindow(setting)
                    .position(Math.max(8, windowX), Math.max(8, windowY))
                    .size(windowWidth, windowHeight)
                    .draggable(false);

            windowManager.add(groupWindow);
        }
    }
}


