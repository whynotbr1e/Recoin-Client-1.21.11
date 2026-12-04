package ru.recoin.mixins;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class RecoinMixinPlugin implements IMixinConfigPlugin {
    private boolean sodium;

    @Override
    public void onLoad(String mixinPackage) {
        sodium = FabricLoader.getInstance().isModLoaded("sodium");
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return switch (mixinClassName) {
            case "ru.recoin.mixins.ChunkRiseWorldRendererMixin" -> !sodium;
            case "ru.recoin.mixins.ChunkRiseShaderLoaderMixin",
                    "ru.recoin.mixins.ChunkRiseShaderInterfaceMixin",
                    "ru.recoin.mixins.ChunkRiseRegionManagerMixin" -> sodium;
            default -> true;
        };
    }

    @Override
    public String getRefMapperConfig() { return null; }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() { return null; }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
