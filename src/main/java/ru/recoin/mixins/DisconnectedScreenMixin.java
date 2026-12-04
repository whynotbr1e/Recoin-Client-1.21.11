package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.common.util.world.ServerUtil;
import ru.recoin.implement.features.modules.misc.SelfDestruct;

@Mixin(DisconnectedScreen.class)
public abstract class DisconnectedScreenMixin extends Screen {
    @Unique
    private ButtonWidget recoin$reconnectButton;

    protected DisconnectedScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/DisconnectedScreen;refreshWidgetPositions()V", shift = At.Shift.BEFORE))
    private void recoin$addReconnectButton(CallbackInfo ci) {
        if (SelfDestruct.isLocked()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        ServerInfo server = ServerUtil.lastAttemptedServerInfo != null
                ? ServerUtil.lastAttemptedServerInfo
                : client.getCurrentServerEntry() != null ? client.getCurrentServerEntry() : ServerUtil.lastServerInfo;
        if (server != null) {
            this.recoin$reconnectButton = addDrawableChild(ButtonWidget.builder(Text.literal("Переподключиться"), btn -> {
                ConnectScreen.connect(new TitleScreen(), client, ServerAddress.parse(server.address), server, false, null);
            }).dimensions(width / 2 - 100, height / 2 + 30, 200, 20).build());
        }
    }

    @Inject(method = "refreshWidgetPositions", at = @At("TAIL"))
    private void recoin$adjustReconnectButtonPosition(CallbackInfo ci) {
        if (this.recoin$reconnectButton != null) {
            int x = width / 2 - 100;
            int maxY = children().stream()
                    .filter(child -> child instanceof ClickableWidget && child != this.recoin$reconnectButton)
                    .map(child -> ((ClickableWidget) child).getY() + ((ClickableWidget) child).getHeight())
                    .max(Integer::compareTo)
                    .orElse(height / 2);
            this.recoin$reconnectButton.setX(x);
            this.recoin$reconnectButton.setY(maxY + 6);
        }
    }
}
