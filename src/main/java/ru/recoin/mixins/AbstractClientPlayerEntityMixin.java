package ru.recoin.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.api.accessor.IWaveyCapeState;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.common.util.render.WaveyCapeRenderer;

@Mixin(AbstractClientPlayerEntity.class)
public class AbstractClientPlayerEntityMixin implements IWaveyCapeState {
    private static final AssetInfo.TextureAssetInfo RECOIN_CAPE =
            new AssetInfo.TextureAssetInfo(Identifier.of("minecraft", "capes/recoin"));
    @Unique private WaveyCapeRenderer.Simulation recoin$capeSimulation;

    @Override
    public WaveyCapeRenderer.Simulation recoin$getCapeSimulation() {
        return recoin$capeSimulation;
    }

    @Override
    public void recoin$setCapeSimulation(WaveyCapeRenderer.Simulation simulation) {
        recoin$capeSimulation = simulation;
    }

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void recoin$exposeCapeToRenderMods(CallbackInfoReturnable<SkinTextures> cir) {
        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;
        MinecraftClient client = MinecraftClient.getInstance();
        if ((client.player == null || !player.getUuid().equals(client.player.getUuid()))
                && !FriendUtils.isFriend(player)) {
            return;
        }

        SkinTextures skin = cir.getReturnValue();
        if (skin != null) {
            cir.setReturnValue(new SkinTextures(
                    skin.body(), RECOIN_CAPE, RECOIN_CAPE, skin.model(), skin.secure()));
        }
    }
}
