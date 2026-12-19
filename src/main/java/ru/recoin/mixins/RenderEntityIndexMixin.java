package ru.recoin.mixins;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.world.entity.EntityIndex;
import net.minecraft.world.entity.EntityLike;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.implement.features.modules.render.RenderEntityIndex;

@Mixin(EntityIndex.class)
abstract class RenderEntityIndexMixin implements RenderEntityIndex.Source {
    @Shadow @Final private Int2ObjectMap<EntityLike> idToEntity;
    @Unique private int recoin$knownSize;
    @Unique private RenderEntityIndex recoin$snapshot;

    @Override
    public RenderEntityIndex recoin$snapshot() {
        if (recoin$snapshot == null) {
            recoin$knownSize = idToEntity.size();
            recoin$snapshot = new RenderEntityIndex(idToEntity.values());
        }
        return recoin$snapshot;
    }

    @Inject(method = "add", at = @At("RETURN"))
    private void recoin$added(EntityLike entity, CallbackInfo ci) {
        if (recoin$snapshot == null) return;
        // An existing ID is replaced in-place rather than appended. Rebuild on
        // this rare path and on rejected duplicate UUIDs to preserve vanilla order.
        if (idToEntity.size() != recoin$knownSize + 1 || idToEntity.get(entity.getId()) != entity) {
            recoin$snapshot = null;
            return;
        }
        recoin$knownSize++;
        recoin$snapshot.added(entity);
    }

    @Inject(method = "remove", at = @At("RETURN"))
    private void recoin$removed(EntityLike entity, CallbackInfo ci) {
        if (recoin$snapshot == null) return;
        recoin$knownSize = idToEntity.size();
        recoin$snapshot.removed(entity.getId());
    }
}
