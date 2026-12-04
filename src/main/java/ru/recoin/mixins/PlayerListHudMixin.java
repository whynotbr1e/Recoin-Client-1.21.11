package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import net.minecraft.text.MutableText;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.misc.SelfDestruct;
import ru.recoin.api.repository.friend.FriendUtils;

import java.util.List;

@Mixin(PlayerListHud.class)
public abstract class PlayerListHudMixin {
    @Unique private static final String[] RECOIN_DIRECTIONS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V", ordinal = 2))
    private void recoin$highlightOwnRow(DrawContext context, int x1, int y1, int x2, int y2,
                                        int color, Operation<Void> original,
                                        @Local(ordinal = 0) List<PlayerListEntry> entries,
                                        @Local(index = 22) int entryIndex) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!SelfDestruct.isLocked() && client.player != null
                && entryIndex >= 0 && entryIndex < entries.size()
                && client.player.getUuid().equals(entries.get(entryIndex).getProfile().id())) {
            color = 0xB32D7FCC;
        }
        original.call(context, x1, y1, x2, y2, color);
    }

    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void recoin$decorateNearbyPlayer(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        if (SelfDestruct.isLocked()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        MutableText result = Text.empty();
        if (FriendUtils.isFriend(entry.getProfile().name())) result.append(Text.literal("Friend ").formatted(Formatting.GREEN));
        result.append(cir.getReturnValue().copy());
        PlayerEntity player = client.world.getPlayerByUuid(entry.getProfile().id());
        if (player != null && player != client.player && player.isAlive() && !player.isSpectator()) {
            double distanceSquared = player.squaredDistanceTo(client.player);
            if (distanceSquared <= 10_000.0D) {
                double dx = player.getX() - client.player.getX();
                double dz = player.getZ() - client.player.getZ();
                float targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                int index = Math.floorMod(Math.round(MathHelper.wrapDegrees(targetYaw - client.player.getYaw()) / 45.0F), 8);
                result.append(Text.literal("  Рядом " + RECOIN_DIRECTIONS[index] + " "
                        + Math.round(Math.sqrt(distanceSquared)) + "м").formatted(Formatting.YELLOW));
            }
        }
        cir.setReturnValue(result);
    }

}
