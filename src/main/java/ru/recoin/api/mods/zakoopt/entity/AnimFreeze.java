package ru.recoin.api.mods.zakoopt.entity;

import ru.recoin.api.mods.zakoopt.feature.Features;
import com.mojang.blaze3d.vertex.VertexFormat;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.experimental.UtilityClass;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.entity.Entity;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import ru.recoin.api.mods.zakoopt.gl.RawVertices;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@UtilityClass
public class AnimFreeze {
	public long frame;
	private BufferAllocator scratch;
	private ByteBuffer emitBuffer;

	public void clearBuffers() {
		if (scratch != null) {
			scratch.close();
			scratch = null;
		}
		if (emitBuffer != null) {
			MemoryUtil.memFree(emitBuffer);
			emitBuffer = null;
		}
	}

	@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
	public final class Holder {
		List<Capture> captures = new ArrayList<>(4);
	}

	@FieldDefaults(level = AccessLevel.PRIVATE)
	final class Capture {
		Object model;
		RenderLayer type;
		Sprite sprite;
		int ordinal;
		long usedFrame = -1;
		long tick = Long.MIN_VALUE;
		ByteBuffer data;
		int count;
		float x, y, z;
	}

	public boolean freezes(Object state, Matrix4f pose) {
		if (!Features.ENTITY_ANIM_FREEZE.on || !(state instanceof EntityRenderState s) || ((StateEntity) s).zakoopt$entity() == null) {
			return false;
		}
		float d = Features.ENTITY_ANIM_FREEZE.distance;
		return pose.m30() * pose.m30() + pose.m31() * pose.m31() + pose.m32() * pose.m32() > d * d;
	}

	public boolean render(Entity entity, Object model, RenderLayer type, Sprite sprite, Matrix4f pose,
								 VertexConsumer target, Consumer<VertexConsumer> draw) {
		float x = pose.m30(), y = pose.m31(), z = pose.m32();
		float d = Features.ENTITY_ANIM_FREEZE.distance;
		if (x * x + y * y + z * z <= d * d || !RawVertices.accepts(target, type.getVertexFormat())) {
			return false;
		}
		AnimHolder owner = (AnimHolder) entity;
		Holder holder = owner.zakoopt$anim();
		if (holder == null) {
			holder = new Holder();
			owner.zakoopt$anim(holder);
		}
		Capture capture = find(holder, model, type, sprite);
		long tick = entity.getEntityWorld().getTime();
		if (capture.tick != tick) {
			if (scratch == null) scratch = new BufferAllocator(16384);
			BufferBuilder builder = TypeBuilders.create(scratch, type);
			draw.accept(sprite == null ? builder : sprite.getTextureSpecificVertexConsumer(builder));
			capture.count = 0;
			try (BuiltBuffer mesh = builder.endNullable()) {
				if (mesh != null) {
					ByteBuffer src = mesh.getBuffer();
					int bytes = src.remaining();
					if (capture.data == null || capture.data.capacity() < bytes) {
						capture.data = ByteBuffer.allocateDirect(bytes * 2);
					}
					MemoryUtil.memCopy(MemoryUtil.memAddress(src), MemoryUtil.memAddress0(capture.data), bytes);
					capture.count = mesh.getDrawParameters().vertexCount();
				}
			}
			capture.tick = tick;
			capture.x = x;
			capture.y = y;
			capture.z = z;
		}
		if (capture.count > 0) {
			emit(capture, type.getVertexFormat(), x - capture.x, y - capture.y, z - capture.z, target);
		}
		return true;
	}

	private Capture find(Holder holder, Object model, RenderLayer type, Sprite sprite) {
		int ordinal = 0;
		for (Capture c : holder.captures) {
			if (c.model == model && c.type == type && c.sprite == sprite && c.usedFrame == frame) {
				ordinal++;
			}
		}
		for (Capture c : holder.captures) {
			if (c.model == model && c.type == type && c.sprite == sprite && c.ordinal == ordinal) {
				c.usedFrame = frame;
				return c;
			}
		}
		holder.captures.removeIf(old -> old.usedFrame < frame - 1);
		Capture c = new Capture();
		c.model = model;
		c.type = type;
		c.sprite = sprite;
		c.ordinal = ordinal;
		c.usedFrame = frame;
		holder.captures.add(c);
		return c;
	}

	private void emit(Capture capture, VertexFormat format, float dx, float dy, float dz, VertexConsumer target) {
		int stride = format.getVertexSize();
		int pos = TypeBuilders.positionOffset(format);
		int size = capture.count * stride;
		if (emitBuffer == null) {
			emitBuffer = MemoryUtil.memAlloc(Math.max(16384, size));
		} else if (emitBuffer.capacity() < size) {
			emitBuffer = MemoryUtil.memRealloc(emitBuffer, size * 2);
		}
		long dst = MemoryUtil.memAddress0(emitBuffer);
		MemoryUtil.memCopy(MemoryUtil.memAddress0(capture.data), dst, size);
		for (long v = dst + pos, end = dst + size; v < end; v += stride) {
			MemoryUtil.memPutFloat(v, MemoryUtil.memGetFloat(v) + dx);
			MemoryUtil.memPutFloat(v + 4, MemoryUtil.memGetFloat(v + 4) + dy);
			MemoryUtil.memPutFloat(v + 8, MemoryUtil.memGetFloat(v + 8) + dz);
		}
		try (MemoryStack stack = MemoryStack.stackPush()) {
			RawVertices.push(target, stack, dst, capture.count, format);
		}
	}
}
