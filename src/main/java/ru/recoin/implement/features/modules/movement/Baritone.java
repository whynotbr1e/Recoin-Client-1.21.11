package ru.recoin.implement.features.modules.movement;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.navigation.FreeLookStorage;
import ru.recoin.common.navigation.NavigationManager;
import ru.recoin.implement.events.keyboard.MouseRotationEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;

public class Baritone extends Module {
    public static Baritone INSTANCE;

    public final BooleanSetting freeLook = new BooleanSetting("FreeLook", "Серверные повороты со свободным обзором").setValue(true);
    public final BooleanSetting renderPath = new BooleanSetting("Отрисовка пути", "Показывать путь").setValue(true);
    public final ValueSetting blockReach = new ValueSetting("Дистанция копания", "Дистанция копания").setValue(3.6F).range(1.5F, 6.0F).step(0.1F);
    public final BooleanSetting sprint = new BooleanSetting("Спринт", "Бег во время движения").setValue(true);
    public final BooleanSetting autoJump = new BooleanSetting("Автопрыжок", "Прыгать на блоки").setValue(true);
    public final BooleanSetting elytra = new BooleanSetting("Элитры", "Лететь на элитрах на дальние расстояния").setValue(true);
    public final BooleanSetting elytraAutoEquip = new BooleanSetting("Авто-надевание", "Надевать элитры из инвентаря").setValue(true)
            .visible(elytra::isValue);
    public final ValueSetting elytraMinDist = new ValueSetting("Мин. дистанция", "Минимальная дистанция для полёта").setValue(60.0F).range(20.0F, 500.0F).step(10.0F)
            .visible(elytra::isValue);
    public final ValueSetting flightAltitude = new ValueSetting("Высота полёта", "Высота полёта").setValue(130.0F).range(60.0F, 200.0F).step(5.0F)
            .visible(elytra::isValue);
    public final BooleanSetting autoFireworks = new BooleanSetting("Авто-фейерверки", "Использовать фейерверки").setValue(true)
            .visible(elytra::isValue);
    public final ValueSetting fireworkInterval = new ValueSetting("Кулдаун ракет", "Задержка между фейерверками").setValue(2000.0F).range(800.0F, 5000.0F).step(100.0F)
            .visible(elytra::isValue);
    public final BooleanSetting autoLand = new BooleanSetting("Авто-посадка", "Приземляться у цели").setValue(true)
            .visible(elytra::isValue);

    public Baritone() {
        super("Baritone", ModuleCategory.MOVEMENT);
        INSTANCE = this;
        setup(freeLook, renderPath, blockReach, sprint, autoJump, elytra, elytraAutoEquip, elytraMinDist, flightAltitude, autoFireworks, fireworkInterval, autoLand);
    }

    public static Baritone getInstance() {
        return INSTANCE;
    }

    @Override
    public void activate() {
        NavigationManager.init();
    }

    @Override
    public void deactivate() {
        NavigationManager.getInstance().stopTask();
    }

    @EventHandler
    public void onTick(TickEvent e) {
        NavigationManager.getInstance().getPathRenderer().setEnabled(renderPath.isValue());
    }

    @EventHandler
    public void onInput(InputEvent e) {
        NavigationManager manager = NavigationManager.getInstance();
        if (manager.getCurrentTask() == null) return;
        e.setInput(manager.applyInput(e.getInput()));
        e.setServerRelative(true);
    }

    @EventHandler
    public void onMouseRotation(MouseRotationEvent e) {
        if (e.isCancelled() || !FreeLookStorage.isActive()) return;
        FreeLookStorage.rotateTowards(e.getCursorDeltaX(), e.getCursorDeltaY());
        e.cancel();
    }
}
