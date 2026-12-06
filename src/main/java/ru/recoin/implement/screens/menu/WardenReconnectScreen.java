package ru.recoin.implement.screens.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import ru.recoin.common.util.warden.luxury.WardenSupport.WardenReconnect;

public final class WardenReconnectScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen {
    private final String name;
    private final long deadline;

    public WardenReconnectScreen(String name, long deadline) {
        super(Text.literal(MenuKit.tr("AutoWarden · Выход с лутом", "AutoWarden · Loot Disconnect")));
        this.name = name;
        this.deadline = deadline;
    }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.literal(MenuKit.tr("Отменить возврат", "Cancel reconnect")), button -> close())
                .dimensions(width / 2 - 100, height / 2 + 34, 200, 22).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xFF15181E);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, height / 2 - 35, 0xFFFFFF);
        long seconds = Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        String message = seconds > 0 ? name + MenuKit.tr(" вернётся через ", " reconnecting in ") + seconds + MenuKit.tr(" с", " s") : MenuKit.tr("Подключаю ", "Connecting ") + name + "…";
        context.drawCenteredTextWithShadow(textRenderer, message, width / 2, height / 2 - 8, 0xA7EACB);
        if (!WardenReconnect.hasPending(name)) {
            context.drawCenteredTextWithShadow(textRenderer, MenuKit.tr("Возврат остановлен", "Reconnect stopped"), width / 2, height / 2 + 9, 0xAAB2BF);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        ru.recoin.common.util.bot.BotPreferences.pauseReconnect(name, true);
        WardenReconnect.cancel(name);
        client.setScreen(new TitleScreen());
    }

    @Override
    public boolean shouldPause() { return false; }
}
