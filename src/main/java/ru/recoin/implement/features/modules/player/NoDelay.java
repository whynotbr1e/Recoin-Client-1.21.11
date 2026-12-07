package ru.recoin.implement.features.modules.player;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.Instance;
import ru.recoin.core.Main;
import ru.recoin.implement.events.player.TickEvent;

public final class NoDelay extends Module {
    private final MultiSelectSetting actions = new MultiSelectSetting("Actions", "Actions with configurable delays")
            .value("Jump", "Right Click", "Experience").selected("Jump", "Right Click", "Experience");
    private final ValueSetting jumpDelay = new ValueSetting("Jump Delay", "Jump interval in milliseconds")
            .range(0, 1000).step(10).setValue(0).visible(() -> actions.isSelected("Jump"));
    private final ValueSetting useDelay = new ValueSetting("Right Click Delay", "Right-click interval in milliseconds")
            .range(0, 1000).step(10).setValue(0).visible(() -> actions.isSelected("Right Click"));
    private final ValueSetting experienceDelay = new ValueSetting("Experience Delay", "Experience bottle interval in milliseconds")
            .range(0, 1000).step(10).setValue(0).visible(() -> actions.isSelected("Experience"));
    private final Delay jump = new Delay();
    private final Delay use = new Delay();
    private final Delay experience = new Delay();
    private ClientPlayerEntity player;
    private ClientWorld world;

    public NoDelay() {
        super("NoDelay", "No Delay", ModuleCategory.PLAYER);
        setup(actions, jumpDelay, useDelay, experienceDelay);
    }

    public static NoDelay getInstance() {
        Main main = Main.getInstance();
        return main == null || main.getModuleProvider() == null ? null : Instance.get(NoDelay.class);
    }

    public boolean inGame() {
        syncWorld();
        return isState() && mc.player != null && mc.world != null && mc.currentScreen == null
                && mc.getOverlay() == null && !mc.isPaused() && mc.isWindowFocused();
    }

    public boolean controlsJump() {
        return actions.isSelected("Jump") && inGame();
    }

    public boolean jumpReady() {
        return jump.ready(jumpDelay.getInt());
    }

    public void recordJump() {
        jump.record();
    }

    public boolean controlsUse(boolean bottle) {
        return actions.isSelected(bottle ? "Experience" : "Right Click");
    }

    public boolean controlsAnyUse() {
        return controlsUse(false) || controlsUse(true);
    }

    public boolean useReady(boolean bottle) {
        return bottle ? experience.ready(experienceDelay.getInt()) : use.ready(useDelay.getInt());
    }

    public void recordUse(boolean bottle) {
        (bottle ? experience : use).record();
    }

    @EventHandler
    public void onTick(TickEvent event) {
        syncWorld();
    }

    private void syncWorld() {
        if (player == mc.player && world == mc.world) return;
        reset();
        player = mc.player;
        world = mc.world;
    }

    private void reset() {
        jump.recorded = false;
        use.recorded = false;
        experience.recorded = false;
        player = null;
        world = null;
    }

    @Override
    public void deactivate() {
        reset();
        super.deactivate();
    }

    private static final class Delay {
        private long last;
        private boolean recorded;

        private boolean ready(int millis) {
            return !recorded || System.nanoTime() - last >= millis * 1_000_000L;
        }

        private void record() {
            last = System.nanoTime();
            recorded = true;
        }
    }
}
