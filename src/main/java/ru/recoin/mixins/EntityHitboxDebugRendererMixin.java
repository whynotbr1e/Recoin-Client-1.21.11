package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.debug.EntityHitboxDebugRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.implement.features.modules.combat.killaura.rotation.Angle;
import ru.recoin.implement.features.modules.combat.killaura.rotation.RotationController;

@Mixin(EntityHitboxDebugRenderer.class)
public abstract class EntityHitboxDebugRendererMixin {
    @WrapOperation(
            method = "drawHitbox",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;getRotationVec(F)Lnet/minecraft/util/math/Vec3d;"
            )
    )
    private Vec3d recoin$showSilentRotation(Entity entity, float tickDelta, Operation<Vec3d> original) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity == client.player) {
            Angle silent = RotationController.INSTANCE.getCurrentAngle();
            if (silent != null) return silent.toVector();
        }
        return original.call(entity, tickDelta);
    }
}
