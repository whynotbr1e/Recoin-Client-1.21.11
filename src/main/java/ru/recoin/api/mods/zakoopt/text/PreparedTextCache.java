package ru.recoin.api.mods.zakoopt.text;

import ru.recoin.api.mods.zakoopt.feature.Features;

import lombok.experimental.UtilityClass;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.OrderedText;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@UtilityClass
public class PreparedTextCache {
	private final TextRenderer.GlyphDrawable UNCACHEABLE = new TextRenderer.GlyphDrawable() {
		@Override
		public void draw(TextRenderer.GlyphDrawer visitor) {
		}

		@Override
		public net.minecraft.client.gui.ScreenRect getScreenRect() {
			return null;
		}
	};

	private final Map<Key, TextRenderer.GlyphDrawable> CACHE = new LinkedHashMap<>(512, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, TextRenderer.GlyphDrawable> eldest) {
			return size() > 2048;
		}
	};

	public boolean isStable(OrderedText text) {
		return StableText.isStable(text);
	}

	public boolean enabled() {
		return Features.PREPARED_TEXT_CACHE.on;
	}

	public Key key(OrderedText text, float x, float y, int color, boolean shadow, boolean includeEmpty, int background) {
		return new Key(text, x, y, color, shadow, includeEmpty, background);
	}

	public TextRenderer.GlyphDrawable get(Key key) {
		synchronized (CACHE) {
			TextRenderer.GlyphDrawable cached = CACHE.get(key);
			return cached == UNCACHEABLE ? null : cached;
		}
	}

	public boolean known(Key key) {
		synchronized (CACHE) {
			return CACHE.containsKey(key);
		}
	}

	public void put(Key key, TextRenderer.GlyphDrawable prepared) {
		boolean plain = key.text.accept((index, style, codePoint) -> !style.isObfuscated());
		synchronized (CACHE) {
			CACHE.put(key, plain ? prepared : UNCACHEABLE);
		}
	}

	public void clear() {
		synchronized (CACHE) {
			CACHE.clear();
		}
	}

	public record Key(OrderedText text, float x, float y, int color, boolean shadow, boolean includeEmpty, int background) {
		@Override
		public boolean equals(Object o) {
			return o instanceof Key k && k.text == text && k.x == x && k.y == y && k.color == color
					&& k.shadow == shadow && k.includeEmpty == includeEmpty && k.background == background;
		}

		@Override
		public int hashCode() {
			int h = System.identityHashCode(text);
			h = 31 * h + Float.floatToIntBits(x);
			h = 31 * h + Float.floatToIntBits(y);
			h = 31 * h + color;
			h = 31 * h + background;
			return 31 * h + (shadow ? 1 : 0) + (includeEmpty ? 2 : 0);
		}
	}
}
