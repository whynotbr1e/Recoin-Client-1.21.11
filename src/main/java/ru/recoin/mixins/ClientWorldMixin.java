package ru.recoin.mixins;

import net.minecraft.client.world.ClientWorld;
import ru.recoin.implement.features.modules.render.RenderEntityIndex;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.implement.events.player.EntitySpawnEvent;
import ru.recoin.implement.events.player.EntityRemovalEvent;
import ru.recoin.implement.events.render.WorldLoadEvent;
import ru.recoin.implement.features.modules.render.NoRender;

@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin implements QuickImports, RenderEntityIndex.Source {
    @org.spongepowered.asm.mixin.Shadow
    protected abstract net.minecraft.world.entity.EntityLookup<Entity> getEntityLookup();

    @Override
    public RenderEntityIndex recoin$snapshot() {
        var lookup = getEntityLookup();
        if (lookup instanceof SimpleEntityLookupAccessor accessor) {
            return ((RenderEntityIndex.Source) accessor.recoin$getIndex()).recoin$snapshot();
        }
        return new RenderEntityIndex(lookup.iterate());
    }

    @Inject(method = "removeEntity", at = @At("HEAD"))
    private void recoin$entityRemoval(int id, Entity.RemovalReason reason, CallbackInfo ci) {
        Entity entity = ((ClientWorld) (Object) this).getEntityById(id);
        if (entity != null) EventManager.callEvent(new EntityRemovalEvent(entity));
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    public void initHook(CallbackInfo info) {
        EventManager.callEvent(new WorldLoadEvent());
    }

    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    public void addEntityHook(Entity entity, CallbackInfo ci) {
        if (PlayerIntersectionUtil.nullCheck()) return;
        EntitySpawnEvent event = new EntitySpawnEvent(entity);
        EventManager.callEvent(event);
        if (event.isCancelled()) ci.cancel();
    }

    @Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true)
    private void recoin$cancelBlockBreakParticles(BlockPos pos, BlockState state, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isState() && noRender.modeSetting.isSelected("Block Breaking Particles")) {
            ci.cancel();
        }
    }

    @Inject(method = "spawnBlockBreakingParticle", at = @At("HEAD"), cancellable = true)
    private void recoin$cancelBlockBreakingParticle(BlockPos pos, Direction direction, CallbackInfo ci) {
        NoRender noRender = NoRender.getInstance();
        if (noRender != null && noRender.isState() && noRender.modeSetting.isSelected("Block Breaking Particles")) {
            ci.cancel();
        }
    }
}
