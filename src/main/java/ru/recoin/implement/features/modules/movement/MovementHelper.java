package ru.recoin.implement.features.modules.movement;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.InputEvent;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MovementHelper extends Module {
    public static MovementHelper getInstance() {
        return Instance.get(MovementHelper.class);
    }

    BooleanSetting actions = new BooleanSetting("Actions", "Действие у края блока").setValue(true);
    SelectSetting action = new SelectSetting("Action", "Что делать у края").value("Jump", "Sneak").selected("Jump")
            .visible(actions::isValue);
    ValueSetting factor = new ValueSetting("Factor", "Насколько близко к краю прыгать").setValue(0.01F).range(0.001F, 0.3F).step(0.001F)
            .visible(() -> actions.isValue() && action.isSelected("Jump"));

    public MovementHelper() {
        super("MovementHelper", "Movement Helper", ModuleCategory.MOVEMENT);
        setup(actions, action, factor);
    }

    @EventHandler
    public void onInput(InputEvent e) {
        if (mc.player == null || mc.world == null) return;
        if (!actions.isValue() || !mc.player.isOnGround()) return;

        if (action.isSelected("Jump") && !isGroundBelow(factor.getValue())) {
            e.setJumping(true);
            return;
        }

        if (action.isSelected("Sneak") && mc.world.getBlockState(mc.player.getBlockPos().down()).isAir()) {
            PlayerInput input = e.getInput();
            e.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), input.jump(), true, input.sprint()));
        }
    }

    public static boolean isGroundBelow(float distance) {
        if (mc.player.getY() < 0.0D) return false;
        Box box = mc.player.getBoundingBox().offset(0.0D, -distance, 0.0D);
        return mc.world.getBlockCollisions(mc.player, box).iterator().hasNext();
    }
}
