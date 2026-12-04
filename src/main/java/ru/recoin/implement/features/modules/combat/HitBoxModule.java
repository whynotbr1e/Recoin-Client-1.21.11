package ru.recoin.implement.features.modules.combat;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import ru.recoin.api.repository.friend.FriendUtils;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.api.event.EventHandler;
import ru.recoin.implement.events.player.BoundingBoxControlEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class HitBoxModule extends Module {
    MultiSelectSetting targets = new MultiSelectSetting("Targets", "Фильтр сущностей для расширения")
            .value("Players", "Mobs", "Animals")
            .selected("Players");

    ValueSetting xzExpandSetting = new ValueSetting("XZ Expand", "Allows the box to be extended in the XZ axis")
            .setValue(0.2F).range(0.0F, 3.0F).step(0.05F);

    ValueSetting yExpandSetting = new ValueSetting("Y Expand", "Allows the box to be extended in the Y axis")
            .setValue(0.0F).range(0.0F, 3.0F).step(0.05F);

    public HitBoxModule() {
        super("HitBox", ModuleCategory.COMBAT);
        setup(targets, xzExpandSetting, yExpandSetting);
    }

    private boolean isValidTarget(LivingEntity entity) {
        if (entity == null || entity == mc.player || FriendUtils.isFriend(entity)) return false;
        if (entity instanceof PlayerEntity) return targets.isSelected("Players");
        if (entity instanceof HostileEntity) return targets.isSelected("Mobs");
        if (entity instanceof AnimalEntity) return targets.isSelected("Animals");
        return false;
    }

    @EventHandler
    public void onBoundingBoxControl(BoundingBoxControlEvent event) {
        if (event.getEntity() instanceof LivingEntity living && isValidTarget(living)) {
            Box box = event.getBox();
            float xzExpand = xzExpandSetting.getValue();
            float yExpand = yExpandSetting.getValue();
            Box changedBox = new Box(
                    box.minX - xzExpand / 2.0F,
                    box.minY,
                    box.minZ - xzExpand / 2.0F,
                    box.maxX + xzExpand / 2.0F,
                    box.maxY + yExpand,
                    box.maxZ + xzExpand / 2.0F
            );
            event.setBox(changedBox);
        }
    }
}
