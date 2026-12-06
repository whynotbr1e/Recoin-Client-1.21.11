package celestial.mixin;

import celestial.CelestialClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {
    protected ChatScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void celestial$dragStart(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if (CelestialClient.INSTANCE != null && CelestialClient.INSTANCE.hudManager.mouseClicked(mouseX, mouseY, button)) {
            cir.setReturnValue(true);
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (CelestialClient.INSTANCE != null) {
            CelestialClient.INSTANCE.hudManager.mouseDragged(mouseX, mouseY);
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (CelestialClient.INSTANCE != null) {
            CelestialClient.INSTANCE.hudManager.mouseReleased();
            CelestialClient.INSTANCE.configManager.save("default", false);
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
