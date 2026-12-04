package ru.recoin.api.mods.zakoopt.text;

import ru.recoin.api.mods.zakoopt.feature.Features;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.OrderedText;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class StableText implements OrderedText {
	private static final Set<OrderedText> STABLE = Collections.newSetFromMap(new WeakHashMap<>());
	OrderedText text;

	public static OrderedText mark(OrderedText text) {
		StableText stable = new StableText(text);
		synchronized (STABLE) {
			STABLE.add(stable);
		}
		return stable;
	}

	public static boolean isStable(OrderedText text) {
		if (Features.MICRO_OPTS.stableResults) {
			return text instanceof StableText;
		}
		synchronized (STABLE) {
			return STABLE.contains(text);
		}
	}

	@Override
	public boolean accept(CharacterVisitor sink) {
		return text.accept(sink);
	}
}
