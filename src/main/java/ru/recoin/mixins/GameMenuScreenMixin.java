package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.misc.PvPSafe;

@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {
    @Unique
    private boolean recoin$reconnect;

    protected GameMenuScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "initWidgets", at = @At("TAIL"))
    private void recoin$addReconnectButton(CallbackInfo ci) {
        if (ru.recoin.implement.features.modules.misc.SelfDestruct.isLocked()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        ServerInfo serverEntry = client.getCurrentServerEntry();
        if (serverEntry == null) return;

        ClickableWidget disconnectWidget = null;
        for (var child : children()) {
            if (child instanceof ClickableWidget widget
                    && widget.getMessage().getString().equals(Text.translatable("menu.disconnect").getString())) {
                disconnectWidget = widget;
                break;
            }
        }

        if (disconnectWidget != null) {
            int buttonWidth = disconnectWidget.getWidth();
            int buttonHeight = 20;
            int buttonX = disconnectWidget.getX();
            int buttonY = disconnectWidget.getY() + disconnectWidget.getHeight() + 4;

            ButtonWidget reconnectBtn = ButtonWidget.builder(Text.literal("Переподключиться"), button -> {
                if (PvPSafe.getInstance().shouldDisableDisconnectButton() && !this.recoin$reconnect) {
                    button.setMessage(Text.literal("Переподключиться").formatted(Formatting.RED));
                    this.recoin$reconnect = true;
                    return;
                }
                try {
                    if (client.world != null) {
                        client.world.disconnect(Text.literal("Disconnecting"));
                    }
                    if (client.getNetworkHandler() != null && client.getNetworkHandler().getConnection() != null) {
                        client.getNetworkHandler().getConnection().disconnect(Text.literal("Disconnecting"));
                    }
                    client.disconnect(new TitleScreen(), false);
                    ConnectScreen.connect(new TitleScreen(), client, ServerAddress.parse(serverEntry.address), serverEntry, false, null);
                } catch (Exception ignored) {
                }
            }).dimensions(buttonX, buttonY, buttonWidth, buttonHeight).build();

            addDrawableChild(reconnectBtn);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void recoin$disableDisconnectButton(DrawContext context, int mouseX, int mouseY,
                                                float delta, CallbackInfo ci) {
        boolean blocked = PvPSafe.getInstance().shouldDisableDisconnectButton();
        children().forEach(child -> {
            if (child instanceof ClickableWidget widget) {
                String text = widget.getMessage().getString();
                if (text.equals(Text.translatable("menu.disconnect").getString())
                        || text.equals("Переподключиться")) {
                    widget.active = !blocked;
                }
            }
        });
    }
}
