package ru.recoin.mixins;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.ShaderLoader;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import java.nio.file.Path;
import java.util.Set;

@Mixin(ShaderLoader.class)
public abstract class ShaderLoaderMixin {
    private static final String MOD_ID = "insidethesystem";
    private static final String ASSET_NAMESPACE = "minecraft";
    private static final Set<String> PROTECTED_MENU_SHADERS = Set.of(
            "shaders/core/recoin_menu_background.vsh",
            "shaders/core/recoin_menu_background.fsh",
            "shaders/core/nebula_sky.fsh",
            "shaders/core/recoin_menu_glow.vsh",
            "shaders/core/recoin_menu_glow.fsh",
            "shaders/core/recoin_menu_logo.fsh"
    );

    @ModifyArgs(
            method = "prepare",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gl/ShaderLoader;loadShaderSource(Lnet/minecraft/util/Identifier;Lnet/minecraft/resource/Resource;Lcom/mojang/blaze3d/shaders/ShaderType;Ljava/util/Map;Lcom/google/common/collect/ImmutableMap$Builder;)V"
            )
    )
    private void recoin$keepBundledMenuBackgroundShader(Args args) {
        Identifier id = args.get(0);
        if (!ASSET_NAMESPACE.equals(id.getNamespace()) || !PROTECTED_MENU_SHADERS.contains(id.getPath())) {
            return;
        }

        FabricLoader.getInstance().getModContainer(MOD_ID)
                .flatMap(container -> container.findPath("assets/" + id.getNamespace() + "/" + id.getPath()))
                .ifPresent(path -> replaceResource(args, path));
    }

    private static void replaceResource(Args args, Path bundledShader) {
        Resource selectedResource = args.get(1);
        args.set(1, new Resource(selectedResource.getPack(), InputSupplier.create(bundledShader)));
    }
}
