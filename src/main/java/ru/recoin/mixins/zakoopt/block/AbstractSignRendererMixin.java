package ru.recoin.mixins.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.BlockState;
import net.minecraft.block.WoodType;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.block.entity.AbstractSignBlockEntityRenderer;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteHolder;
import net.minecraft.client.util.SpriteIdentifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;

@Mixin(AbstractSignBlockEntityRenderer.class)
public abstract class AbstractSignRendererMixin {
	@Unique
	private final Map<BlockState, Model.SinglePartModel> zakoopt$models = new IdentityHashMap<>();
	@Unique
	private final Map<WoodType, SpriteIdentifier> zakoopt$materials = new IdentityHashMap<>();
	@Unique
	private final Map<SpriteIdentifier, RenderLayer> zakoopt$renderTypes = new IdentityHashMap<>();
	@Unique
	private final Map<SpriteIdentifier, Sprite> zakoopt$sprites = new IdentityHashMap<>();

	@WrapOperation(method = "render(Lnet/minecraft/client/render/block/entity/state/SignBlockEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/AbstractSignBlockEntityRenderer;getModel(Lnet/minecraft/block/BlockState;Lnet/minecraft/block/WoodType;)Lnet/minecraft/client/model/Model$SinglePartModel;"))
	private Model.SinglePartModel zakoopt$model(AbstractSignBlockEntityRenderer renderer, BlockState state, WoodType wood, Operation<Model.SinglePartModel> original) {
		if (!Features.SIGN_CACHE.on) {
			return original.call(renderer, state, wood);
		}
		return zakoopt$models.computeIfAbsent(state, s -> original.call(renderer, s, wood));
	}

	@WrapOperation(method = "renderSign", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/block/entity/AbstractSignBlockEntityRenderer;getTextureId(Lnet/minecraft/block/WoodType;)Lnet/minecraft/client/util/SpriteIdentifier;"))
	private SpriteIdentifier zakoopt$material(AbstractSignBlockEntityRenderer renderer, WoodType wood, Operation<SpriteIdentifier> original) {
		if (!Features.SIGN_CACHE.on) {
			return original.call(renderer, wood);
		}
		return zakoopt$materials.computeIfAbsent(wood, w -> original.call(renderer, w));
	}

	@WrapOperation(method = "renderSign", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/SpriteIdentifier;getRenderLayer(Ljava/util/function/Function;)Lnet/minecraft/client/render/RenderLayer;"))
	private RenderLayer zakoopt$renderType(SpriteIdentifier material, Function<?, ?> factory, Operation<RenderLayer> original) {
		if (!Features.SIGN_CACHE.on) {
			return original.call(material, factory);
		}
		return zakoopt$renderTypes.computeIfAbsent(material, m -> original.call(m, factory));
	}

	@WrapOperation(method = "renderSign", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/texture/SpriteHolder;getSprite(Lnet/minecraft/client/util/SpriteIdentifier;)Lnet/minecraft/client/texture/Sprite;"))
	private Sprite zakoopt$sprite(SpriteHolder materials, SpriteIdentifier material, Operation<Sprite> original) {
		if (!Features.SIGN_CACHE.on) {
			return original.call(materials, material);
		}
		return zakoopt$sprites.computeIfAbsent(material, m -> original.call(materials, m));
	}
}
