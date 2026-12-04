package ru.recoin.implement.features.modules.movement;

import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.feature.module.Module;
import ru.recoin.api.feature.module.ModuleCategory;
import ru.recoin.api.feature.module.setting.implement.BooleanSetting;
import ru.recoin.api.feature.module.setting.implement.SelectSetting;
import ru.recoin.api.feature.module.setting.implement.ValueSetting;
import ru.recoin.common.util.entity.MovingUtil;
import ru.recoin.common.util.other.Instance;
import ru.recoin.implement.events.player.TickEvent;

public class LongJump extends Module {
    private final SelectSetting mode = new SelectSetting("Режим", "Увеличивает дальность прыжка")
            .value("Обычный", "Незаметный").selected("Обычный");
    private final BooleanSetting useTimer = new BooleanSetting("Использовать таймер", "").setValue(false)
            .visible(() -> mode.isSelected("Обычный"));
    private final ValueSetting timerSpeed = new ValueSetting("Скорость таймера", "").setValue(1.0F).range(0.5F, 3.0F).step(0.1F)
            .visible(() -> mode.isSelected("Обычный") && useTimer.isValue());
    private final BooleanSetting disableAfterJump = new BooleanSetting("Отключать после прыжка", "").setValue(true)
            .visible(() -> mode.isSelected("Обычный"));
    private final BooleanSetting infiniteDistance = new BooleanSetting("Бесконечная дистанция", "").setValue(false)
            .visible(() -> mode.isSelected("Обычный"));
    private final ValueSetting maxDistance = new ValueSetting("Макс. дистанция", "").setValue(10.0F).range(5.0F, 40.0F).step(1.0F)
            .visible(() -> mode.isSelected("Обычный") && !infiniteDistance.isValue());
    private final ValueSetting speed = new ValueSetting("Скорость", "").setValue(1.35F).range(0.1F, 10.0F)
            .visible(() -> mode.isSelected("Обычный"));
    private final ValueSetting subtleSpeed = new ValueSetting("Скорость (Незаметный)", "").setValue(0.45F).range(0.1F, 2.0F).step(0.01F)
            .visible(() -> mode.isSelected("Незаметный"));
    private final BooleanSetting boostY = new BooleanSetting("Буст по Y", "").setValue(false)
            .visible(() -> mode.isSelected("Обычный"));
    private final ValueSetting yBoost = new ValueSetting("Сила буста Y", "").setValue(0.5F).range(0.1F, 2.0F).step(0.1F)
            .visible(() -> mode.isSelected("Обычный") && boostY.isValue());
    private transient int stage;
    private transient double movementSpeed;
    private transient double lastDistance;
    private transient Vec3d start = Vec3d.ZERO;
    private transient boolean subtleJump;
    private transient boolean timedDisable;
    private transient long jumpTime;
    private transient float timerRate = 1.0F;

    public LongJump() {
        super("LongJump", ModuleCategory.MOVEMENT);
        speed.setStep(0.1F);
        setup(mode, useTimer, timerSpeed, disableAfterJump, infiniteDistance, maxDistance, speed, subtleSpeed, boostY, yBoost);
    }

    public static float getTimerRate() {
        LongJump module = Instance.get(LongJump.class);
        return module != null && module.isState() && mc.player != null && mc.world != null ? module.timerRate : 1.0F;
    }

    @EventHandler
    public void onTick(TickEvent event) {
        if (mc.player == null || mc.world == null) return;
        double dx = mc.player.getX() - mc.player.lastX;
        double dz = mc.player.getZ() - mc.player.lastZ;
        lastDistance = Math.sqrt(dx * dx + dz * dz);
        if (mode.isSelected("Незаметный")) tickSubtle();
        else tickNormal();
    }

    private void tickNormal() {
        if (!infiniteDistance.isValue() && mc.player.getEntityPos().squaredDistanceTo(start) > maxDistance.getValue() * maxDistance.getValue()) {
            setState(false);
            return;
        }
        if (!MovingUtil.hasPlayerMovement()) {
            stage = 0;
            movementSpeed = 0.0;
            return;
        }
        if (useTimer.isValue()) timerRate = timerSpeed.getValue();
        switch (stage) {
            case 0 -> {
                movementSpeed = speed.getValue() * 0.2873;
                stage = 1;
            }
            case 1 -> {
                Vec3d velocity = mc.player.getVelocity();
                mc.player.setVelocity(velocity.x, 0.42 + jumpBoost() + (boostY.isValue() ? yBoost.getValue() : 0.0), velocity.z);
                movementSpeed *= 2.149;
                if (disableAfterJump.isValue() && !timedDisable) {
                    jumpTime = System.currentTimeMillis();
                    timedDisable = true;
                }
                stage = 2;
            }
            case 2 -> {
                movementSpeed = lastDistance - 0.66 * (lastDistance - 0.2873);
                if (mc.player.getVelocity().y < 0.0) stage = 3;
            }
            case 3 -> {
                movementSpeed = Math.max(0.2873, movementSpeed);
                if (mc.player.isOnGround()) {
                    if (disableAfterJump.isValue()) setState(false);
                    stage = 0;
                }
            }
        }
        setHorizontalSpeed(movementSpeed);
        if (isState() && timedDisable && jumpTime > 0L && System.currentTimeMillis() - jumpTime >= 10L) setState(false);
    }

    private void tickSubtle() {
        if (mc.player.isOnGround() && mc.options.jumpKey.isPressed()) {
            mc.player.jump();
            subtleJump = true;
            stage = 1;
        }
        if (!subtleJump) return;
        switch (stage) {
            case 1 -> {
                setHorizontalSpeed(subtleSpeed.getValue() * 0.2873);
                Vec3d velocity = mc.player.getVelocity();
                mc.player.setVelocity(velocity.x, 0.4 + jumpBoost(), velocity.z);
                stage = 2;
            }
            case 2 -> {
                if (mc.player.getVelocity().y < 0.0) stage = 3;
            }
            case 3 -> {
                if (mc.player.isOnGround()) {
                    subtleJump = false;
                    stage = 0;
                    if (disableAfterJump.isValue()) setState(false);
                }
            }
        }
    }

    private float jumpBoost() {
        return mc.player.hasStatusEffect(StatusEffects.JUMP_BOOST) ? 0.2F : 0.0F;
    }

    private void setHorizontalSpeed(double value) {
        if (MovingUtil.hasPlayerMovement()) MovingUtil.setVelocity(value);
    }

    @Override
    public void activate() {
        reset();
        if (mc.player != null) start = mc.player.getEntityPos();
        jumpTime = 0L;
        super.activate();
    }

    @Override
    public void deactivate() {
        reset();
        super.deactivate();
    }

    private void reset() {
        timerRate = 1.0F;
        stage = 0;
        movementSpeed = 0.0;
        lastDistance = 0.0;
        subtleJump = false;
        timedDisable = false;
    }
}
