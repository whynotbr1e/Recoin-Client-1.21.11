package ru.recoin.api.mods.zakoopt.block;

import ru.recoin.api.mods.zakoopt.feature.Features;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.experimental.UtilityClass;
import net.fabricmc.fabric.api.renderer.v1.render.RenderLayerHelper;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.render.block.MovingBlockRenderState;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.client.render.model.SimpleBlockStateModel;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ru.recoin.api.mods.zakoopt.gl.RawVertices;

@UtilityClass
public class MovingBlockCache {
	private final Map<Key, Entry> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Key, MovingBlockCache.Entry> eldest) {
			if (size() <= 1024) {
				return false;
			}
			free(eldest.getValue());
			return true;
		}
	};

	@AllArgsConstructor
	@EqualsAndHashCode
	private static final class Key {
		BlockState state;
		int tint;
	}

	private record Layer(RenderLayer type, ByteBuffer vertices, int count) {
	}

	private record Entry(BlockStateModel model, Layer[] layers) {
	}

	private final Key LOOKUP = new Key(null, 0);
	private final Vector3f TMP = new Vector3f();

	public void render(List<OrderedRenderCommandQueueImpl.MovingBlockCommand> submits, VertexConsumerProvider.Immediate buffers, BlockRenderManager dispatcher) {
		if (!Features.MOVING_BLOCK_CACHE.on || submits.isEmpty()) {
			return;
		}
		submits.removeIf(submit -> {
			MovingBlockRenderState state = submit.movingBlockRenderState();
			BlockStateModel model = dispatcher.getModel(state.blockState);
			if (!(model instanceof SimpleBlockStateModel)) {
				return false;
			}
			LOOKUP.state = state.blockState;
			LOOKUP.tint = MinecraftClient.getInstance().getBlockColors().getColor(state.blockState, state, state.entityBlockPos, 0);
			Entry entry = CACHE.get(LOOKUP);
			if (entry == null || entry.model != model) {
				Entry replacement = capture(state, model, dispatcher);
				CACHE.put(new Key(LOOKUP.state, LOOKUP.tint), replacement);
				if (entry != null) free(entry);
				entry = replacement;
			}
			Layer[] layers = entry.layers;
			for (Layer layer : layers) {
				if (!RawVertices.accepts(buffers.getBuffer(layer.type), layer.type.getVertexFormat())) {
					return false;
				}
			}
			int light = WorldRenderer.getLightmapCoordinates(WorldRenderer.BrightnessGetter.DEFAULT, state, state.blockState, state.entityBlockPos);
			for (Layer layer : layers) {
				emit(layer, submit.matricesEntry(), light, buffers.getBuffer(layer.type));
			}
			return true;
		});
	}

	public void clear() {
		CACHE.values().forEach(MovingBlockCache::free);
		CACHE.clear();
		LOOKUP.state = null;
	}

	private void free(Entry entry) {
		for (Layer layer : entry.layers) {
			MemoryUtil.memFree(layer.vertices);
		}
	}

	private Entry capture(MovingBlockRenderState state, BlockStateModel model, BlockRenderManager dispatcher) {
		Map<RenderLayer, BufferAllocator> bytes = new LinkedHashMap<>();
		Map<RenderLayer, BufferBuilder> builders = new LinkedHashMap<>();
		VertexConsumerProvider source = type -> builders.computeIfAbsent(type, t -> {
			BufferAllocator b = new BufferAllocator(1024);
			bytes.put(t, b);
			return new BufferBuilder(b, t.getDrawMode(), t.getVertexFormat());
		});
		List<Layer> layers = new ArrayList<>();
		try {
			dispatcher.getModelRenderer().render(state, model, state.blockState, state.entityBlockPos, new MatrixStack(),
					RenderLayerHelper.movingDelegate(source), false, state.blockState.getRenderingSeed(state.fallingBlockPos), OverlayTexture.DEFAULT_UV);
			for (var batch : builders.entrySet()) {
				try (BuiltBuffer mesh = batch.getValue().endNullable()) {
					if (mesh == null) continue;
					ByteBuffer src = mesh.getBuffer();
					ByteBuffer copy = MemoryUtil.memAlloc(src.remaining());
					try {
						MemoryUtil.memCopy(src, copy);
						layers.add(new Layer(batch.getKey(), copy, mesh.getDrawParameters().vertexCount()));
					} catch (RuntimeException | Error failure) {
						MemoryUtil.memFree(copy);
						throw failure;
					}
				}
			}
			return new Entry(model, layers.toArray(new Layer[0]));
		} catch (RuntimeException | Error failure) {
			for (Layer layer : layers) MemoryUtil.memFree(layer.vertices);
			throw failure;
		} finally {
			bytes.values().forEach(BufferAllocator::close);
		}
	}

	private void emit(Layer layer, Matrix4f pose, int light, VertexConsumer target) {
		VertexFormat format = layer.type.getVertexFormat();
		int stride = format.getVertexSize();
		int pos = format.getOffset(VertexFormatElement.POSITION);
		int uv2 = format.contains(VertexFormatElement.UV2) ? format.getOffset(VertexFormatElement.UV2) : -1;
		int size = layer.count * stride;
		Vector3f tmp = TMP;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			long dst = stack.nmalloc(16, size);
			MemoryUtil.memCopy(MemoryUtil.memAddress(layer.vertices), dst, size);
			for (long v = dst, end = dst + size; v < end; v += stride) {
				pose.transformPosition(MemoryUtil.memGetFloat(v + pos), MemoryUtil.memGetFloat(v + pos + 4), MemoryUtil.memGetFloat(v + pos + 8), tmp);
				MemoryUtil.memPutFloat(v + pos, tmp.x);
				MemoryUtil.memPutFloat(v + pos + 4, tmp.y);
				MemoryUtil.memPutFloat(v + pos + 8, tmp.z);
				if (uv2 >= 0) {
					MemoryUtil.memPutInt(v + uv2, light);
				}
			}
			RawVertices.push(target, stack, dst, layer.count, format);
		}
	}
}
