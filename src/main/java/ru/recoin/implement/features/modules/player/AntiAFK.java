package ru.recoin.implement.features.modules.player;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.util.Hand;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.MultiSelectSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.other.StopWatch;
import ru.recoin.implement.events.packet.PacketEvent;
import ru.recoin.implement.events.player.InputEvent;
import ru.recoin.implement.events.player.TickEvent;

import java.util.concurrent.ThreadLocalRandom;

@FieldDefaults(level = AccessLevel.PRIVATE)
public class AntiAFK extends Module {
    SelectSetting mode = new SelectSetting("Режим использования", "Selects Anti AFK behavior")
            .value("Обычный", "FunTime").selected("Обычный");

    MultiSelectSetting actions = new MultiSelectSetting("Выполнять действия", "Actions to perform")
            .value("Прыжок", "Взмах", "Движение", "Поворот")
            .selected("Прыжок", "Взмах", "Движение")
            .visible(() -> mode.isSelected("Обычный"));

    BooleanSetting reactOnMessage = new BooleanSetting("Реагировать на недоступность", "React to AFK warning message")
            .setValue(false)
            .visible(() -> mode.isSelected("FunTime"));

    ValueSetting delay = new ValueSetting("Задержка", "Delay in seconds")
            .setValue(15)
            .range(5, 120)
            .visible(() -> mode.isSelected("Обычный"));

    BooleanSetting onlyIdle = new BooleanSetting("Только в AFK", "Works only when not pressing keys")
            .setValue(true)
            .visible(() -> mode.isSelected("Обычный"));

    StopWatch timer = new StopWatch();
    int moveTicks = 0;

    public AntiAFK() {
        super("AntiAFK", "Anti AFK", ModuleCategory.PLAYER);
        setup(mode, actions, reactOnMessage, delay, onlyIdle);
    }

    public static void wakeForInteraction() {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.currentScreen != null) return;
        if (client.player.isOnGround()) client.player.jump();
        client.player.swingHand(Hand.MAIN_HAND);
    }

    @Override
    public void activate() {
        timer.reset();
        moveTicks = 0;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;

        if (moveTicks > 0) {
            moveTicks--;
        }

        if (mode.isSelected("Обычный")) {
            if (onlyIdle.isValue() && isUserActive()) {
                timer.reset();
                return;
            }

            if (!timer.finished(delay.getInt() * 1000L)) {
                return;
            }

            if (actions.isSelected("Прыжок") && mc.player.isOnGround()) {
                mc.player.jump();
            }
            if (actions.isSelected("Взмах")) {
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            if (actions.isSelected("Движение")) {
                moveTicks = 8;
            }
            if (actions.isSelected("Поворот")) {
                rotate();
            }
            timer.reset();
        } else if (mode.isSelected("FunTime")) {
            if (!reactOnMessage.isValue() && mc.player.age % 600 == 0) {
                moveTicks = 8;
                if (mc.player.isOnGround()) mc.player.jump();
            }
        }
    }

    @EventHandler
    public void onInput(InputEvent event) {
        if (moveTicks > 0 && mc.player != null) {
            boolean forward = ThreadLocalRandom.current().nextBoolean();
            boolean backward = !forward && ThreadLocalRandom.current().nextBoolean();
            boolean left = ThreadLocalRandom.current().nextBoolean();
            boolean right = !left && ThreadLocalRandom.current().nextBoolean();
            event.setDirectional(forward, backward, left, right);
        }
    }

    @EventHandler
    public void onPacket(PacketEvent event) {
        if (!mode.isSelected("FunTime") || !reactOnMessage.isValue() || mc.player == null) return;

        if (event.getPacket() instanceof GameMessageS2CPacket packet) {
            String text = packet.content().getString();
            if (text.contains("Данная команда недоступна в режиме AFK")) {
                moveTicks = 12;
                if (mc.player.isOnGround()) mc.player.jump();
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        }
    }

    private void rotate() {
        float direction = ThreadLocalRandom.current().nextBoolean() ? 1.0F : -1.0F;
        float amount = (float) ThreadLocalRandom.current().nextDouble(1.5, 4.0);
        mc.player.setYaw(mc.player.getYaw() + direction * amount);
    }

    private boolean isUserActive() {
        return mc.options.forwardKey.isPressed()
                || mc.options.backKey.isPressed()
                || mc.options.leftKey.isPressed()
                || mc.options.rightKey.isPressed()
                || mc.options.jumpKey.isPressed()
                || mc.options.sneakKey.isPressed()
                || mc.options.attackKey.isPressed()
                || mc.options.useKey.isPressed();
    }
}
