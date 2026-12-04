package ru.recoin.mixins;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.MappableRingBuffer;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(GuiRenderer.class)
public class GuiRendererRingPoolMixin {
    @Unique
    private static final int RECOIN$MAX_RING_SETS = 64;

    @Shadow
    @Final
    private Map<VertexFormat, MappableRingBuffer> bufferByVertexFormat;

    @Unique
    private final List<Map<VertexFormat, MappableRingBuffer>> recoin$ringSets = new ArrayList<>();
    @Unique
    private int recoin$ringSetIndex;
    @Unique
    private Map<VertexFormat, MappableRingBuffer> recoin$activeRingSet;

    @Inject(method = "render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("HEAD"))
    private void recoin$selectRingSet(GpuBufferSlice fogBuffer, CallbackInfo ci) {
        recoin$storeActiveRingSet();
        int index = recoin$ringSetIndex;
        recoin$ringSetIndex = (index + 1) % RECOIN$MAX_RING_SETS;
        if (index == recoin$ringSets.size()) {
            recoin$ringSets.add(new HashMap<>());
        }
        recoin$activeRingSet = recoin$ringSets.get(index);
        bufferByVertexFormat.putAll(recoin$activeRingSet);
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", at = @At("RETURN"))
    private void recoin$storeRingSet(GpuBufferSlice fogBuffer, CallbackInfo ci) {
        recoin$storeActiveRingSet();
    }

    @Inject(method = "incrementFrame", at = @At("HEAD"))
    private void recoin$resetRingSets(CallbackInfo ci) {
        recoin$ringSetIndex = 0;
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void recoin$closeRingSets(CallbackInfo ci) {
        recoin$storeActiveRingSet();
        for (Map<VertexFormat, MappableRingBuffer> set : recoin$ringSets) {
            for (MappableRingBuffer ring : set.values()) {
                ring.close();
            }
        }
        recoin$ringSets.clear();
    }

    @Unique
    private void recoin$storeActiveRingSet() {
        if (recoin$activeRingSet == null) {
            return;
        }
        recoin$activeRingSet.clear();
        recoin$activeRingSet.putAll(bufferByVertexFormat);
        bufferByVertexFormat.clear();
        recoin$activeRingSet = null;
    }
}
