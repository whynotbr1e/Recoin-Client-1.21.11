package ru.recoin.api.mods.zakoopt.particle;

import ru.recoin.api.mods.zakoopt.feature.Features;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import lombok.experimental.UtilityClass;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.BillboardParticleSubmittable;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.command.LayeredCustomCommandRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.ColorHelper;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import ru.recoin.mixins.zakoopt.particle.QuadParticleRenderStateAccessor;
import ru.recoin.mixins.zakoopt.particle.QuadParticleStorageInvoker;

@UtilityClass
public class ParallelParticleVertices {
	private final int BLOCK = 256;
	private final VertexFormat FORMAT = VertexFormats.POSITION_TEXTURE_COLOR_LIGHT;
	private final int STRIDE = FORMAT.getVertexSize();
	private final int POS = FORMAT.getOffset(VertexFormatElement.POSITION);
	private final int UV = FORMAT.getOffset(VertexFormatElement.UV0);
	private final int COLOR = FORMAT.getOffset(VertexFormatElement.COLOR);
	private final int LIGHT = FORMAT.getOffset(VertexFormatElement.UV2);
	private final boolean LITTLE_ENDIAN = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN;

	public BillboardParticleSubmittable.Buffers prepare(BillboardParticleSubmittable state, LayeredCustomCommandRenderer.VerticesCache cache) {
		QuadParticleRenderStateAccessor acc = (QuadParticleRenderStateAccessor) state;
		int particles = acc.zakoopt$particleCount();
		if (particles < 1024 || !LITTLE_ENDIAN || !Features.PARALLEL_PARTICLES.vertices) {
			return null;
		}
		Map<BillboardParticle.RenderType, BillboardParticleSubmittable.Layer> layers = new HashMap<>();
		List<Block> blocks = new ArrayList<>();
		int vertex = 0;
		for (Map.Entry<BillboardParticle.RenderType, Object> e : acc.zakoopt$particles().entrySet()) {
			QuadParticleStorageInvoker storage = (QuadParticleStorageInvoker) e.getValue();
			int count = storage.zakoopt$count();
			if (count > 0) {
				layers.put(e.getKey(), new BillboardParticleSubmittable.Layer(vertex, count * 6));
				for (int from = 0; from < count; from += BLOCK) {
					blocks.add(new Block(storage.zakoopt$floats(), storage.zakoopt$ints(), from, Math.min(count, from + BLOCK), vertex + from * 4));
				}
			}
			vertex += count * 4;
		}
		try (BufferAllocator bytes = BufferAllocator.fixedSized(vertex * STRIDE)) {
			long base = bytes.allocate(vertex * STRIDE);
			Throwable error = Workers.run(blocks.size(), b -> write(blocks.get(b), base));
			if (error != null) {
				throw new RuntimeException("zakoopt parallel particle vertices", error);
			}
			BufferAllocator.CloseableBuffer result = bytes.getAllocated();
			if (result == null) {
				return null;
			}
			try (result) {
				cache.write(result.getBuffer());
			}
			int indexCount = particles * 6;
			RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS).getIndexBuffer(indexCount);
			GpuBufferSlice transforms = ParticleTransforms.write();
			return new BillboardParticleSubmittable.Buffers(indexCount, transforms, layers);
		}
	}

	private record Block(float[] floats, int[] ints, int from, int to, int firstVertex) {
	}

	private void write(Block block, long base) {
		float[] f = block.floats;
		int[] in = block.ints;
		long ptr = base + (long) block.firstVertex * STRIDE;
		for (int p = block.from; p < block.to; p++) {
			int o = p * 12;
			float x = f[o], y = f[o + 1], z = f[o + 2];
			float qx = f[o + 3], qy = f[o + 4], qz = f[o + 5], qw = f[o + 6];
			float size = f[o + 7], u0 = f[o + 8], u1 = f[o + 9], v0 = f[o + 10], v1 = f[o + 11];
			int color = ColorHelper.toAbgr(in[p * 2]);
			int light = in[p * 2 + 1];
			ptr = vertex(ptr, qx, qy, qz, qw, 1.0F, -1.0F, size, x, y, z, u1, v1, color, light);
			ptr = vertex(ptr, qx, qy, qz, qw, 1.0F, 1.0F, size, x, y, z, u1, v0, color, light);
			ptr = vertex(ptr, qx, qy, qz, qw, -1.0F, 1.0F, size, x, y, z, u0, v0, color, light);
			ptr = vertex(ptr, qx, qy, qz, qw, -1.0F, -1.0F, size, x, y, z, u0, v1, color, light);
		}
	}

	private long vertex(long ptr, float qx, float qy, float qz, float qw, float vx, float vy, float size,
							   float x, float y, float z, float u, float v, int color, int light) {
		float tx = 2.0F * (-qz * vy);
		float ty = 2.0F * (qz * vx);
		float tz = 2.0F * (qx * vy - qy * vx);
		float rx = vx + qw * tx + (qy * tz - qz * ty);
		float ry = vy + qw * ty + (qz * tx - qx * tz);
		float rz = qw * tz + (qx * ty - qy * tx);
		MemoryUtil.memPutFloat(ptr + POS, rx * size + x);
		MemoryUtil.memPutFloat(ptr + POS + 4, ry * size + y);
		MemoryUtil.memPutFloat(ptr + POS + 8, rz * size + z);
		MemoryUtil.memPutFloat(ptr + UV, u);
		MemoryUtil.memPutFloat(ptr + UV + 4, v);
		MemoryUtil.memPutInt(ptr + COLOR, color);
		MemoryUtil.memPutInt(ptr + LIGHT, light);
		return ptr + STRIDE;
	}
}
