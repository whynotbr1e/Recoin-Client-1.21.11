package ru.recoin.implement.screens.mainmenu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

public class ReconnectScreen extends Screen implements ru.recoin.implement.screens.RecoinScreen {
    private final ServerInfo serverInfo;
    private final long targetTime;
    private boolean connecting;

    public ReconnectScreen(ServerInfo serverInfo, long delayMs) {
        super(Text.literal("Reconnecting"));
        this.serverInfo = serverInfo;
        this.targetTime = System.currentTimeMillis() + delayMs;
    }

    @Override
    protected void init() {
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.cancel"), button -> {
            connecting = true;
            if (client != null) {
                client.setScreen(new TitleScreen());
            }
        }).dimensions(width / 2 - 100, height / 2 + 20, 200, 20).build());
    }

    @Override
    public void tick() {
        if (!connecting && client != null && System.currentTimeMillis() >= targetTime) {
            connecting = true;
            ConnectScreen.connect(new TitleScreen(), client, ServerAddress.parse(serverInfo.address), serverInfo, false, null);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        long remaining = Math.max(0, targetTime - System.currentTimeMillis());
        String fmt = ru.recoin.implement.screens.menu.MenuDescriptionLocalizer.isRussian()
                ? "Переподключение через %.1f сек..."
                : "Reconnecting in %.1f sec...";
        String text = String.format(fmt, remaining / 1000.0F);
        context.drawCenteredTextWithShadow(textRenderer, text, width / 2, height / 2 - 10, 0xFFFFFF);
    }
}
