package ru.recoin.implement.screens.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.setting.Setting;
import ru.recoin.api.feature.module.setting.implement.*;
import ru.recoin.common.util.bot.BotPreferences;

import java.util.List;
import java.util.Locale;

public final class WardenSettingsScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen {
    private final Screen parent;
    private final Module module;
    private final String owner;
    private int page;

    public WardenSettingsScreen(Screen parent, Module module, String owner) {
        super(Text.literal(module.getName() + " · " + owner));
        this.parent = parent;
        this.module = module;
        this.owner = owner;
    }

    @Override
    protected void init() {
        List<Setting> visible = module.settings().stream().filter(Setting::isVisible).filter(value -> !value.isInternal()).toList();
        List<Setting> settings = new java.util.ArrayList<>();
        List<String> options = new java.util.ArrayList<>();
        for (Setting setting : visible) {
            if (setting instanceof MultiSelectSetting multi && multi.getList() != null) {
                for (String option : multi.getList()) {
                    settings.add(setting);
                    options.add(option);
                }
            } else {
                settings.add(setting);
                options.add(null);
            }
        }
        page = Math.max(0, Math.min(page, Math.max(0, (settings.size() - 1) / 7)));
        int x = width / 2 - 200, y = Math.max(38, height / 2 - 118);
        for (int row = 0; row < 7 && page * 7 + row < settings.size(); row++) {
            Setting setting = settings.get(page * 7 + row);
            String option = options.get(page * 7 + row);
            int top = y + row * 26;
            if (setting instanceof MultiSelectSetting multi && option != null) {
                boolean on = multi.isSelected(option);
                addDrawableChild(ButtonWidget.builder(Text.literal((on ? "[✓] " : "[ ] ") + multi.getName() + ": " + option), button -> {
                    if (multi.getSelected().contains(option)) multi.getSelected().remove(option);
                    else multi.getSelected().add(option);
                    rebuild();
                }).dimensions(x, top, 400, 22).tooltip(Tooltip.of(Text.literal(setting.getDescription()))).build());
            } else if (setting instanceof ValueSetting number) {
                ButtonWidget minus = ButtonWidget.builder(Text.literal("−"), button -> { number.setValue(number.getValue() - (number.getStep() > 0 ? number.getStep() : 1)); rebuild(); }).dimensions(x, top, 24, 22).build();
                addDrawableChild(minus);
                addDrawableChild(ButtonWidget.builder(Text.literal(number.getName() + ": " + String.format(Locale.ROOT, "%s", number.getValue())), button -> { number.setValue(number.getDefaultValue()); rebuild(); })
                        .dimensions(x + 28, top, 344, 22).tooltip(Tooltip.of(Text.literal(setting.getDescription()))).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("+"), button -> { number.setValue(number.getValue() + (number.getStep() > 0 ? number.getStep() : 1)); rebuild(); }).dimensions(x + 376, top, 24, 22).build());
            } else if (setting instanceof TextSetting text) {
                TextFieldWidget field = new TextFieldWidget(textRenderer, x, top, 400, 22, Text.literal(text.getName()));
                field.setMaxLength(text.getMax() > 0 ? text.getMax() : 256);
                field.setText(text.getText() == null ? "" : text.getText());
                field.setPlaceholder(Text.literal(text.getName()));
                field.setTooltip(Tooltip.of(Text.literal(text.getName() + ": " + text.getDescription())));
                field.setChangedListener(text::setText);
                addDrawableChild(field);
            } else {
                String label = setting.getName();
                if (setting instanceof BooleanSetting value) label = (value.isValue() ? "[✓] " : "[ ] ") + label;
                else if (setting instanceof SelectSetting value) label += ": " + value.getSelected();
                addDrawableChild(ButtonWidget.builder(Text.literal(label), button -> {
                    if (setting instanceof BooleanSetting value) { value.setValue(!value.isValue()); rebuild(); }
                    else if (setting instanceof SelectSetting value) { value.selected(value.getList().get((value.getList().indexOf(value.getSelected()) + 1) % value.getList().size())); rebuild(); }
                    else if (setting instanceof ButtonSetting value && value.getRunnable() != null) value.getRunnable().run();
                }).dimensions(x, top, 400, 22).tooltip(Tooltip.of(Text.literal(setting.getDescription()))).build());
            }
        }
        int footer = y + Math.min(7, settings.size()) * 26 + 8;
        if (settings.size() > 7) {
            addDrawableChild(ButtonWidget.builder(Text.literal("←"), button -> { page--; rebuild(); }).dimensions(x, footer, 36, 22).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("→"), button -> { page++; rebuild(); }).dimensions(x + 40, footer, 36, 22).build());
        }
        int offset = settings.size() > 7 ? 82 : 0;
        addDrawableChild(ButtonWidget.builder(Text.literal(MenuKit.tr("Сохранить и закрыть", "Save and close")), button -> close()).dimensions(x + offset, footer, 400 - offset, 22).build());
    }

    private void rebuild() { clearChildren(); init(); }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xF015181E);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, Math.max(18, height / 2 - 143), 0xFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() { BotPreferences.saveModule(owner, module); client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return false; }
}
