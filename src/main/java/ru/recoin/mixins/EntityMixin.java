package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.recoin.api.accessor.IEntityTrails;
import ru.recoin.api.event.EventManager;
import ru.recoin.common.QuickImports;
import ru.recoin.implement.events.player.BoundingBoxControlEvent;
import ru.recoin.implement.events.player.PlayerVelocityStrafeEvent;
import ru.recoin.implement.features.modules.render.NoRender;
import ru.recoin.implement.features.modules.render.ShaderESP;
import ru.recoin.implement.features.modules.render.Trails;
import ru.recoin.implement.features.modules.movement.NoWeb;
import net.minecraft.block.Blocks;

import java.util.ArrayList;
import java.util.List;

@Mixin(Entity.class)
public abstract class EntityMixin implements QuickImports, IEntityTrails {
    @Inject(method = "changeLookDirection", at = @At("HEAD"))
    private void recoin$observeFunTimeMouse(double x, double y, CallbackInfo ci) {
        if ((Object) this == mc.player) {
            ru.recoin.implement.features.modules.combat.killaura.rotation.funtime.FunTimeSensitivity.observeTurn(x, y);
        }
    }

    @Shadow
    private Box boundingBox;

    @Unique
    private List<Trails.Trail> recoin$trails;

    @Inject(method = "pushAwayFrom", at = @At("HEAD"), cancellable = true)
    private void recoin$cancelFakePlayerPush(Entity entity, CallbackInfo ci) {
        if (entity != null && entity.getId() == 1337228) {
            ci.cancel();
        } else if (((Entity) (Object) this).getId() == 1337228) {
            ci.cancel();
        }
    }

    @Inject(method = "slowMovement", at = @At("HEAD"), cancellable = true, require = 0)
    private void recoin$noWebVanilla(BlockState state, Vec3d multiplier, CallbackInfo ci) {
        NoWeb noWeb = NoWeb.getInstance();
        if ((Object) this == mc.player && noWeb != null && noWeb.isVanilla() && state.isOf(Blocks.COBWEB)) {
            ci.cancel();
        }
    }

    @Override
    public List<Trails.Trail> getTrails() {
        if (recoin$trails == null) recoin$trails = new ArrayList<>();
        return recoin$trails;
    }

    @Redirect(
            method = "updateVelocity",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;movementInputToVelocity(Lnet/minecraft/util/math/Vec3d;FF)Lnet/minecraft/util/math/Vec3d;"
            ),
            require = 0
    )
    public Vec3d hookVelocity(Vec3d movementInput, float speed, float yaw) {
        Vec3d original = Entity.movementInputToVelocity(movementInput, speed, yaw);

        if ((Object) this == mc.player) {
            PlayerVelocityStrafeEvent event = new PlayerVelocityStrafeEvent(movementInput, speed, yaw, original);
            EventManager.callEvent(event);
            return event.getVelocity();
        }

        return original;
    }

    @ModifyReturnValue(method = "getBoundingBox", at = @At("RETURN"))
    private Box recoin$controlBoundingBox(Box original) {
        if (!EventManager.hasSubscribers(BoundingBoxControlEvent.class)) return original;
        BoundingBoxControlEvent event = new BoundingBoxControlEvent(boundingBox, (Entity) (Object) this);
        EventManager.callEvent(event);
        return event.getBox();
    }

    @ModifyReturnValue(method = "isGlowing", at = @At("RETURN"))
    private boolean recoin$disablePlayerGlow(boolean original) {
        ShaderESP shaderESP = ShaderESP.getInstance();
        ru.recoin.implement.features.modules.render.PlayerGlass playerGlass =
                ru.recoin.implement.features.modules.render.PlayerGlass.getInstance();
        if (shaderESP != null && shaderESP.shouldHighlight((Entity) (Object) this)
                || playerGlass != null && playerGlass.shouldGlass((Entity) (Object) this)) {
            return true;
        }
        NoRender noRender = NoRender.getInstance();

        if (noRender.isState()
                && noRender.modeSetting.isSelected("Glowing Players")
                && (Object) this instanceof PlayerEntity) {
            return false;
        }
        return original;
    }

    @ModifyExpressionValue(
            method = "move",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;isControlledByPlayer()Z"
            ),
            require = 0
    )
    public boolean isControlledByPlayerHook(boolean original) {
        if ((Object) this == mc.player) {
            return false;
        }

        return original;
    }
}
