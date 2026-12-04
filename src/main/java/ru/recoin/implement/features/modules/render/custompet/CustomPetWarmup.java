package ru.recoin.implement.features.modules.render.custompet;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.ReloadableTexture;
import net.minecraft.client.texture.ResourceTexture;
import net.minecraft.util.Identifier;
import ru.recoin.api.mods.geckolib.cache.GeckoLibResources;

public final class CustomPetWarmup {
    private static final Identifier TEXTURE = Identifier.of((String)"minecraft", (String)"textures/entity/frog/custom_pet.png");
    private static final Identifier MODEL = Identifier.of((String)"minecraft", (String)"frog/custom_pet");

    private CustomPetWarmup() {
    }

    public static void warmup() {
        MinecraftClient minecraftClient = MinecraftClient.getInstance();
        if (minecraftClient == null) {
            return;
        }
        try {
            if (minecraftClient.getTextureManager() != null) {
                minecraftClient.getTextureManager().registerTexture(TEXTURE, (ReloadableTexture)new ResourceTexture(TEXTURE));
            }
        }
        catch (Throwable ignored) {
        }
        try {
            GeckoLibResources.getBakedModels().getModel(MODEL);
        }
        catch (Throwable ignored) {
        }
    }
}

