package ru.recoin.mixins.zakoopt.gl;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.raphimc.immediatelyfast.feature.core.BatchableBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

@Mixin(value = BatchableBufferSource.class, remap = false)
public class BatchableBufferSourceSetPoolMixin {
	@Unique
	private final ArrayDeque<Set<?>> zakoopt$free = new ArrayDeque<>();
	@Unique
	private Set<?> zakoopt$drawn;

	@WrapOperation(method = "drawDirect", at = @At(value = "INVOKE", target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object zakoopt$keepSet(Map<?, ?> map, Object key, Operation<Object> original) {
		zakoopt$recycle();
		Object set = original.call(map, key);
		if (Features.FEWER_ALLOCATIONS.on && set instanceof Set<?> s) {
			zakoopt$drawn = s;
		}
		return set;
	}

	@WrapOperation(method = {"getBuffer", "method_73477"}, at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
	private Object zakoopt$reuseSet(Map<Object, Object> map, Object key, Function<Object, Object> make, Operation<Object> original) {
		zakoopt$recycle();
		if (zakoopt$free.isEmpty()) {
			return original.call(map, key, make);
		}
		Object set = map.get(key);
		if (set == null) {
			set = zakoopt$free.pop();
			map.put(key, set);
		}
		return set;
	}

	@Unique
	private void zakoopt$recycle() {
		if (zakoopt$drawn != null) {
			zakoopt$drawn.clear();
			zakoopt$free.push(zakoopt$drawn);
			zakoopt$drawn = null;
		}
	}
}
