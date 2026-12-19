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
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.color.ColorUtil;
import ru.recoin.common.util.render.Render3DUtil;
import ru.recoin.implement.events.render.WorldRenderEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class Box extends Module {
    MultiSelectSetting targets = new MultiSelectSetting("Targets", "Entities highlighted by boxes")
            .value("Self", "Players", "Naked Players", "Mobs", "Animals", "Items")
            .selected("Players");

    ValueSetting opacity = new ValueSetting("Box Opacity", "Opacity of the outline and fill (0–100%)")
            .range(0, 100).setValue(100);
    transient Vector3f forward = new Vector3f();

    public Box() {
        super("Box", "Box", ModuleCategory.RENDER);
        setup(targets, opacity);
    }

    @EventHandler
    public void onWorldRender(WorldRenderEvent event) {
        int percent = opacity.getInt();
        if (percent <= 0 || mc.world == null || mc.player == null) return;

        boolean renderSelf = targets.isSelected("Self") && !mc.options.getPerspective().isFirstPerson();
        boolean renderPlayers = targets.isSelected("Players");
        boolean renderNakedPlayers = targets.isSelected("Naked Players");
        boolean renderItems = targets.isSelected("Items");
        boolean renderAnimals = targets.isSelected("Animals");
        boolean renderMobs = targets.isSelected("Mobs");
        boolean includeWorld = renderItems || renderAnimals || renderMobs;
        if (!includeWorld && !renderSelf && !renderPlayers && !renderNakedPlayers) return;

        var camera = mc.gameRenderer.getCamera();
        Vec3d camPos = camera.getCameraPos();
        camera.getRotation().transform(forward.set(0.0F, 0.0F, -1.0F));
        float absX = Math.abs(forward.x), absY = Math.abs(forward.y), absZ = Math.abs(forward.z);
        float tickDelta = mc.getRenderTickCounter().getTickProgress(false);
        int color = ColorUtil.replAlpha(ColorUtil.getClientColor(), percent / 100.0F);
        var frustum = Render3DUtil.getWorldFrustum();

        Iterable<? extends Entity> entities = includeWorld
                ? RenderEntityIndex.of(mc.world).select(renderItems, renderSelf || renderPlayers || renderNakedPlayers || renderAnimals || renderMobs)
                : mc.world.getPlayers();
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

            var bounds = entity.getBoundingBox();
            double minX = bounds.minX + dx, minY = bounds.minY + dy, minZ = bounds.minZ + dz;
            double maxX = bounds.maxX + dx, maxY = bounds.maxY + dy, maxZ = bounds.maxZ + dz;
            if (entity != mc.player) {
                double halfX = (maxX - minX) * 0.5D;
                double halfY = (maxY - minY) * 0.5D;
                double halfZ = (maxZ - minZ) * 0.5D;
                double dot = (minX + halfX - camPos.x) * forward.x
                        + (minY + halfY - camPos.y) * forward.y
                        + (minZ + halfZ - camPos.z) * forward.z;
                double extent = halfX * absX + halfY * absY + halfZ * absZ;
                if (dot < -extent - 1.0D) continue;
                if (frustum != null && !frustum.isVisible(new net.minecraft.util.math.Box(
                        minX - 0.1D, minY - 0.1D, minZ - 0.1D, maxX + 0.1D, maxY + 0.1D, maxZ + 0.1D))) continue;
            }
            Render3DUtil.drawBox(minX, minY, minZ, maxX, maxY, maxZ, color, 1.5F, true, true, false, 0.3F);
        }
    }

    private boolean shouldRender(Entity entity, boolean renderSelf, boolean renderPlayers,
                                 boolean renderNakedPlayers, boolean renderItems,
                                 boolean renderAnimals, boolean renderMobs) {
        if (entity.isRemoved() || !entity.isAlive()) return false;
        if (entity == mc.player) return renderSelf;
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
