package ru.recoin.api.mods.zakoopt.entity;

import lombok.experimental.UtilityClass;
import net.minecraft.client.render.OutlineVertexConsumerProvider;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import org.lwjgl.system.MemoryStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import ru.recoin.mixins.zakoopt.entity.ModelFeatureRendererInvoker;
import ru.recoin.mixins.zakoopt.entity.ModelStorageAccessor;

@UtilityClass
public class ParallelModelHook {
	private final List<ParallelModels.Job> JOBS = new ArrayList<>();

	public boolean render(ModelCommandRenderer renderer, ModelCommandRenderer.Commands storage, VertexConsumerProvider.Immediate buffers,
						  OutlineVertexConsumerProvider outline, VertexConsumerProvider.Immediate crumbling) {
		if (!ParallelModels.enabled()) {
			return false;
		}
		ModelStorageAccessor acc = (ModelStorageAccessor) storage;
		Map<RenderLayer, List<OrderedRenderCommandQueueImpl.ModelCommand<?>>> opaque = acc.zakoopt$opaque();
		List<OrderedRenderCommandQueueImpl.BlendedModelCommand<?>> translucent = acc.zakoopt$translucent();
		int submits = translucent.size();
		for (List<OrderedRenderCommandQueueImpl.ModelCommand<?>> list : opaque.values()) {
			submits += list.size();
		}
		if (submits < ParallelModels.MIN_SUBMITS) {
			return false;
		}
		translucent.sort(Comparator.comparingDouble(t -> -t.position().lengthSquared()));

		JOBS.clear();
		ParallelModels.begin(submits);
		try {
			for (Map.Entry<RenderLayer, List<OrderedRenderCommandQueueImpl.ModelCommand<?>>> e : opaque.entrySet()) {
				for (OrderedRenderCommandQueueImpl.ModelCommand<?> s : e.getValue()) {
					JOBS.add(add(s, e.getKey()));
				}
			}
			for (OrderedRenderCommandQueueImpl.BlendedModelCommand<?> t : translucent) {
				JOBS.add(add(t.model(), t.renderType()));
			}
		} finally {
			ParallelModels.end();
		}

		ModelFeatureRendererInvoker invoker = (ModelFeatureRendererInvoker) renderer;
		int k = 0;
		try (MemoryStack stack = MemoryStack.stackPush()) {
			for (Map.Entry<RenderLayer, List<OrderedRenderCommandQueueImpl.ModelCommand<?>>> e : opaque.entrySet()) {
				VertexConsumer consumer = buffers.getBuffer(e.getKey());
				for (OrderedRenderCommandQueueImpl.ModelCommand<?> s : e.getValue()) {
					emit(JOBS.get(k++), s, e.getKey(), consumer, stack, invoker, outline, crumbling);
				}
			}
			for (OrderedRenderCommandQueueImpl.BlendedModelCommand<?> t : translucent) {
				emit(JOBS.get(k++), t.model(), t.renderType(), buffers.getBuffer(t.renderType()), stack, invoker, outline, crumbling);
			}
		}
		return true;
	}

	private ParallelModels.Job add(OrderedRenderCommandQueueImpl.ModelCommand<?> s, RenderLayer type) {
		if (s.outlineColor() != 0 || s.crumblingOverlay() != null || type.getVertexFormat() != ParallelModels.FORMAT || AnimFreeze.freezes(s.state(), s.matricesEntry().getPositionMatrix())) {
			return null;
		}
		return ParallelModels.add(s.model(), s.state(), s.matricesEntry(), s.lightCoords(), s.overlayCoords(), s.tintedColor(), s.sprite());
	}

	private void emit(ParallelModels.Job job, OrderedRenderCommandQueueImpl.ModelCommand<?> s, RenderLayer type, VertexConsumer consumer, MemoryStack stack,
					  ModelFeatureRendererInvoker invoker, OutlineVertexConsumerProvider outline, VertexConsumerProvider.Immediate crumbling) {
		if (job == null || !ParallelModels.emit(job, consumer, stack)) {
			invoker.zakoopt$renderModel(s, type, consumer, outline, crumbling);
		}
	}
}
