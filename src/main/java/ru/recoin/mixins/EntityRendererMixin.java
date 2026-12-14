package ru.recoin.mixins;

import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.Frustum;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.recoin.implement.features.modules.combat.BackTrack;
import ru.recoin.implement.features.modules.render.EntityESP;
import ru.recoin.implement.features.modules.render.PlayerGlass;
import ru.recoin.implement.features.modules.render.ShaderESP;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Shadow protected abstract Box getBoundingBox(Entity entity);

    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true, require = 0)
    private void recoin$neverCullShaderEsp(Entity entity, Frustum frustum, double x, double y, double z,
                                            CallbackInfoReturnable<Boolean> cir) {
        ShaderESP shader = ShaderESP.getInstance();
        PlayerGlass glass = PlayerGlass.getInstance();
        if ((shader != null && shader.shouldHighlight(entity) || glass != null && glass.shouldGlass(entity))
                && frustum.isVisible(getBoundingBox(entity).expand(0.5D))) {
            cir.setReturnValue(true);
        }
    }

    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean recoin$hideServerNametag(boolean visible, Entity entity, Frustum frustum, double x, double y, double z) {
        if (!visible || !(entity instanceof DisplayEntity.TextDisplayEntity display)) return visible;
        EntityESP esp = EntityESP.getInstance();
        return esp == null || !esp.replacesServerTag(display, display.getText(), display.getY());
    }

    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "hasLabel", at = @At("RETURN"), require = 0)
    private boolean recoin$hasLabelForArrows(boolean original, Entity entity, double squaredDistanceToCamera) {
        if (!original && entity instanceof net.minecraft.entity.projectile.PersistentProjectileEntity) {
            ru.recoin.implement.features.modules.render.EntityESP esp = ru.recoin.implement.features.modules.render.EntityESP.getInstance();
            if (esp != null && esp.isState() && esp.entityType.isSelected("Item")) {
                return true;
            }
        }
        return original;
    }

    @Inject(
            method = "updateRenderState(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/entity/state/EntityRenderState;F)V",
            at = @At("TAIL"),
            require = 0
    )
    private void recoin$shaderEspOutline(Entity entity, EntityRenderState state, float tickDelta, CallbackInfo ci) {
        if (state.displayName != null && entity instanceof ArmorStandEntity stand
                && (stand.isInvisible() || stand.isMarker())) {
            EntityESP esp = EntityESP.getInstance();
            double labelY = stand.getY() + (state.nameLabelPos == null ? stand.getHeight() : state.nameLabelPos.y);
            if (esp != null && esp.replacesServerTag(stand, state.displayName, labelY)) {
                state.displayName = null;
                state.nameLabelPos = null;
            }
        }
        ShaderESP shader = ShaderESP.getInstance();
        if (shader != null && shader.shouldHighlight(entity)) {
            state.outlineColor = shader.getOutlineColor(entity);
        }
        PlayerGlass glass = PlayerGlass.getInstance();
        if (glass != null && glass.shouldGlass(entity)) {
            state.outlineColor = glass.getMarkerColor();
        }
        if (entity instanceof net.minecraft.entity.projectile.PersistentProjectileEntity) {
            ru.recoin.implement.features.modules.render.EntityESP esp = ru.recoin.implement.features.modules.render.EntityESP.getInstance();
            if (esp != null && esp.isState() && esp.entityType.isSelected("Item")) {
                if (state.nameLabelPos == null) {
                    state.nameLabelPos = new net.minecraft.util.math.Vec3d(0.0, 0.35, 0.0);
                }
                if (state.displayName == null) {
                    state.displayName = entity.getDisplayName();
                }
            }
        }
    }

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/Entity;Lnet/minecraft/client/render/entity/state/EntityRenderState;F)V",
            at = @At("TAIL"))
    private void recoin$backTrackModelOffset(Entity entity, EntityRenderState state, float tickDelta, CallbackInfo ci) {
        if (!(entity instanceof net.minecraft.entity.LivingEntity)) return;
        BackTrack backTrack = BackTrack.getInstance();
        if (backTrack == null || !backTrack.isState()) return;
        var offset = backTrack.smoothModelOffset(entity, state.x, state.y, state.z);
        state.x += offset.x;
        state.z += offset.z;
    }
}
