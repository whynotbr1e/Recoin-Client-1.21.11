package ru.recoin.mixins.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.util.Identifier;

@Mixin(RenderLayers.class)
public class RenderTypesMixin {
	@Unique
	private static final Map<Identifier, RenderLayer> zakoopt$cutoutNoCull = new ConcurrentHashMap<>();
	@Unique
	private static final Map<Identifier, RenderLayer> zakoopt$translucent = new ConcurrentHashMap<>();

	@WrapOperation(method = "entityCutoutNoCull(Lnet/minecraft/util/Identifier;Z)Lnet/minecraft/client/render/RenderLayer;",
			at = @At(value = "INVOKE", target = "Ljava/util/function/BiFunction;apply(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
	private static Object zakoopt$cutoutNoCull(BiFunction<Object, Object, Object> memo, Object id, Object flag, Operation<Object> original) {
		return zakoopt$lookup(zakoopt$cutoutNoCull, memo, id, flag, original);
	}

	@WrapOperation(method = "entityTranslucent(Lnet/minecraft/util/Identifier;Z)Lnet/minecraft/client/render/RenderLayer;",
			at = @At(value = "INVOKE", target = "Ljava/util/function/BiFunction;apply(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
	private static Object zakoopt$translucent(BiFunction<Object, Object, Object> memo, Object id, Object flag, Operation<Object> original) {
		return zakoopt$lookup(zakoopt$translucent, memo, id, flag, original);
	}

	@Unique
	private static Object zakoopt$lookup(Map<Identifier, RenderLayer> cache, BiFunction<Object, Object, Object> memo, Object id, Object flag, Operation<Object> original) {
		if (!(Boolean) flag || !Features.LOOKUP_CACHES.on) {
			return original.call(memo, id, flag);
		}
		RenderLayer type = cache.get(id);
		if (type == null) {
			type = (RenderLayer) original.call(memo, id, flag);
			cache.put((Identifier) id, type);
		}
		return type;
	}
}
