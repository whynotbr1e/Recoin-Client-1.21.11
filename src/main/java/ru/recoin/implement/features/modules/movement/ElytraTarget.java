package ru.recoin.implement.features.modules.movement;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BindSetting;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.keyboard.KeyEvent;

public class ElytraTarget extends Module {
    public final ValueSetting findRange = new ValueSetting("Find Range", "Target search range while gliding")
            .setValue(32F).range(6F, 64F);
    public final ValueSetting forwardLead = new ValueSetting("Forward Lead", "Target prediction lead")
            .setValue(3F).range(0F, 6F);
    private final BindSetting toggleLead = new BindSetting("Toggle Lead", "Toggles target prediction");
    public final BooleanSetting overtake = new BooleanSetting("Элитра перегон", "Опережать быструю цель").setValue(false);
    public final ValueSetting predictionSpeedThreshold = new ValueSetting("Предиктить от бпс", "Минимальная скорость цели для опережения")
            .setValue(15F).range(10F, 30F).step(1F);
    private boolean predictionEnabled = true;

    public ElytraTarget() {
        super("Elytra Target", "Elytra Target", ModuleCategory.COMBAT);
        setup(findRange, forwardLead, toggleLead, overtake, predictionSpeedThreshold);
    }

    public static ElytraTarget getInstance() {
        return Instance.get(ElytraTarget.class);
    }

    public float getPredictionTicks() {
        return isState() && predictionEnabled ? forwardLead.getValue() : 0F;
    }

    @EventHandler
    public void onKey(KeyEvent event) {
        if (isState() && event.isKeyDown(toggleLead.getKey())) predictionEnabled = !predictionEnabled;
    }
}
