package ru.recoin.mixins.zakoopt.entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.Map;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;

@Mixin(ModelCommandRenderer.Commands.class)
public interface ModelStorageAccessor {
	@Accessor("opaqueModelCommands")
	Map<RenderLayer, List<OrderedRenderCommandQueueImpl.ModelCommand<?>>> zakoopt$opaque();

	@Accessor("blendedModelCommands")
	List<OrderedRenderCommandQueueImpl.BlendedModelCommand<?>> zakoopt$translucent();
}
