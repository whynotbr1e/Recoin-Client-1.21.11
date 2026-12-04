package ru.recoin.api.mods.zakoopt.entity;

import com.mojang.blaze3d.textures.GpuTexture;
import lombok.experimental.UtilityClass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.Sprite;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL43C;
import org.lwjgl.opengl.GL;
import ru.recoin.api.mods.zakoopt.MixinPlugin;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

@UtilityClass
public class SkinAtlas {
	public final Identifier ID = Identifier.of("zakoopt", "skin_atlas");
	private final int SIZE = 1024;
	private final int SKIN = 64;
	private final int PER_ROW = SIZE / SKIN;
	private final Map<Identifier, Slot> SLOTS = new LinkedHashMap<>(64, 0.75f, true);
	private final ArrayDeque<Integer> FREE = new ArrayDeque<>();
	private AtlasTexture texture;
	private NativeImage placeholder;
	private long frame;
	private Boolean supported;

	private final class Slot {
		final int index;
		final Sprite sprite;
		GpuTexture source;
		long lastFrame;

		Slot(int index, Sprite sprite) {
			this.index = index;
			this.sprite = sprite;
		}
	}

	public void endFrame() {
		frame++;
	}

	public Sprite sprite(Identifier skin) {
		GpuTexture source = MinecraftClient.getInstance().getTextureManager().getTexture(skin).getGlTexture();
		if (!(source instanceof GlTexture src) || source.getWidth(0) != SKIN || source.getHeight(0) != SKIN || source.isClosed()) {
			return null;
		}
		if (supported == null) {
			supported = !MixinPlugin.VULKAN && (GL.getCapabilities().OpenGL43 || GL.getCapabilities().GL_ARB_copy_image);
		}
		if (!supported) {
			return null;
		}
		if (texture == null) {
			texture = new AtlasTexture("zakoopt skin atlas", SIZE);
			MinecraftClient.getInstance().getTextureManager().registerTexture(ID, texture);
			placeholder = new NativeImage(1, 1, false);
			for (int i = 0; i < PER_ROW * PER_ROW; i++) {
				FREE.add(i);
			}
		}
		Slot slot = SLOTS.get(skin);
		if (slot == null) {
			slot = allocate(skin);
			if (slot == null) {
				return null;
			}
		}
		if (slot.source != source) {
			int x = slot.index % PER_ROW * SKIN, y = slot.index / PER_ROW * SKIN;
			GL43C.glCopyImageSubData(src.getGlId(), GL11C.GL_TEXTURE_2D, 0, 0, 0, 0,
					((GlTexture) texture.getGlTexture()).getGlId(), GL11C.GL_TEXTURE_2D, 0, x, y, 0, SKIN, SKIN, 1);
			slot.source = source;
		}
		slot.lastFrame = frame;
		return slot.sprite;
	}

	private Slot allocate(Identifier skin) {
		Integer index = FREE.poll();
		if (index == null) {
			Iterator<Map.Entry<Identifier, Slot>> eldest = SLOTS.entrySet().iterator();
			Slot victim = eldest.next().getValue();
			if (victim.lastFrame == frame) {
				return null;
			}
			eldest.remove();
			index = victim.index;
		}
		int x = index % PER_ROW * SKIN, y = index / PER_ROW * SKIN;
		Slot slot = new Slot(index, new AtlasSprite(ID, AtlasSprite.contents(skin, SKIN, placeholder), SIZE, x, y));
		SLOTS.put(skin, slot);
		return slot;
	}
}
