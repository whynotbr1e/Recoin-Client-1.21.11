package ru.recoin.mixins.zakoopt.gl;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.util.BufferAllocator;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import ru.recoin.api.mods.zakoopt.gl.RawBuffer;

@Mixin(BufferBuilder.class)
public class BufferBuilderRawMixin implements RawBuffer {
	@Shadow
	private int vertexCount;
	@Shadow
	@Final
	private int vertexSizeByte;
	@Shadow
	private long vertexPointer;
	@Shadow
	@Final
	private BufferAllocator allocator;
	@Shadow
	private int currentMask;
	@Shadow
	@Final
	private VertexFormat vertexFormat;

	@Override
	public boolean zakoopt$accepts(VertexFormat format) {
		return format == this.vertexFormat;
	}

	@Override
	public void zakoopt$push(long src, int count) {
		int length = count * vertexSizeByte;
		long dst = allocator.allocate(length);
		MemoryUtil.memCopy(src, dst, length);
		vertexCount += count;
		vertexPointer = dst + length - vertexSizeByte;
		currentMask = 0;
	}
}
