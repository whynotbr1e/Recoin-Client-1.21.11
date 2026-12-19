package ru.recoin.mixins;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.MappableRingBuffer;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.List;
import java.util.Map;

@Mixin(GuiRenderer.class)
public class GuiRendererRingPoolMixin {
    @Unique
    private static final int RECOIN$MAX_RING_SETS = 64;

    @Shadow
    @Final
    @Mutable
    private Map<VertexFormat, MappableRingBuffer> bufferByVertexFormat;

    @Unique
    private final List<Map<VertexFormat, MappableRingBuffer>> recoin$ringSets = new ArrayList<>();
    @Unique
    private int recoin$ringSetIndex;

    @Inject(method = "render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("HEAD"))
    private void recoin$selectRingSet(GpuBufferSlice fogBuffer, CallbackInfo ci) {
        int index = recoin$ringSetIndex;
        recoin$ringSetIndex = (index + 1) % RECOIN$MAX_RING_SETS;
        if (index == recoin$ringSets.size()) {
            // Each pass owns its map, including any buffers resized by GuiRenderer.
            recoin$ringSets.add(index == 0 ? bufferByVertexFormat : new Object2ObjectOpenHashMap<>());
        }
        bufferByVertexFormat = recoin$ringSets.get(index);
    }

    @Inject(method = "incrementFrame", at = @At("HEAD"))
    private void recoin$resetRingSets(CallbackInfo ci) {
        recoin$ringSetIndex = 0;
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void recoin$closeRingSets(CallbackInfo ci) {
        for (Map<VertexFormat, MappableRingBuffer> set : recoin$ringSets) {
            for (MappableRingBuffer ring : set.values()) {
                ring.close();
            }
            set.clear();
        }
        recoin$ringSets.clear();
        recoin$ringSetIndex = 0;
    }
}
