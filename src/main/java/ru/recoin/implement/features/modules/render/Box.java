package ru.recoin.implement.features.modules.render;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.render.WorldRenderEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Box extends Module {
    MultiSelectSetting targets = new MultiSelectSetting("Targets", "Entities highlighted by boxes")
            .value("Self", "Players", "Naked Players", "Mobs", "Animals", "Items")
            .selected("Players");

    public Box() {
        super("Box", "Box", ModuleCategory.RENDER);
        setup(targets);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        if (mc.world == null || mc.player == null) {
            return;
        }

        var camera = mc.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        Vector3f forward = camera.getRotation().transform(new Vector3f(0.0F, 0.0F, -1.0F));
        float tickDelta = mc.getRenderTickCounter().getTickProgress(false);
        int color = ColorUtil.replAlpha(ColorUtil.getClientColor(), 1.0F);
        boolean renderSelf = targets.isSelected("Self");
        boolean renderPlayers = targets.isSelected("Players");
        boolean renderNakedPlayers = targets.isSelected("Naked Players");
        boolean renderItems = targets.isSelected("Items");
        boolean renderAnimals = targets.isSelected("Animals");
        boolean renderMobs = targets.isSelected("Mobs");
        var frustum = Render3DUtil.getWorldFrustum();

        Iterable<? extends Entity> entities = renderItems || renderAnimals || renderMobs
                ? mc.world.getEntities() : mc.world.getPlayers();
        for (Entity entity : entities) {
            if (!shouldRender(entity, renderSelf, renderPlayers, renderNakedPlayers,
                    renderItems, renderAnimals, renderMobs)) {
                continue;
            }

            double ex = entity.getX();
            double ey = entity.getY();
            double ez = entity.getZ();
            double dx = MathHelper.lerp(tickDelta, entity.lastRenderX, ex) - ex;
            double dy = MathHelper.lerp(tickDelta, entity.lastRenderY, ey) - ey;
            double dz = MathHelper.lerp(tickDelta, entity.lastRenderZ, ez) - ez;

            net.minecraft.util.math.Box box = entity.getBoundingBox().offset(dx, dy, dz);
            double halfX = box.getLengthX() * 0.5D;
            double halfY = box.getLengthY() * 0.5D;
            double halfZ = box.getLengthZ() * 0.5D;
            double dot = (box.minX + halfX - camPos.x) * forward.x
                    + (box.minY + halfY - camPos.y) * forward.y
                    + (box.minZ + halfZ - camPos.z) * forward.z;
            double extent = halfX * Math.abs(forward.x) + halfY * Math.abs(forward.y) + halfZ * Math.abs(forward.z);
            if (entity != mc.player && (dot < -extent - 1.0D || frustum != null && !frustum.isVisible(box.expand(0.1D)))) continue;
            Render3DUtil.drawBox(box, color, 1.5F, true, true, false);
        }
    }

    private boolean shouldRender(Entity entity, boolean renderSelf, boolean renderPlayers,
                                 boolean renderNakedPlayers, boolean renderItems,
                                 boolean renderAnimals, boolean renderMobs) {
        if (entity.isRemoved() || !entity.isAlive()) return false;
        if (entity == mc.player) return renderSelf && !mc.options.getPerspective().isFirstPerson();
        if (entity instanceof PlayerEntity player) {
            if (player.isSpectator()) return false;
            if (!renderPlayers && !renderNakedPlayers) return false;
            if (renderPlayers && renderNakedPlayers) return true;
            boolean naked = player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
                    && player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
                    && player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
                    && player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
            return naked ? renderNakedPlayers : renderPlayers;
        }
        if (entity instanceof ItemEntity) return renderItems;
        if (entity instanceof AnimalEntity) return renderAnimals;
        return entity instanceof MobEntity && renderMobs;
    }
}
