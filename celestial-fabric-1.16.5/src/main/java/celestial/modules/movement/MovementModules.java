package celestial.modules.movement;

import celestial.core.Category;
import celestial.core.Module;
import celestial.core.Setting;
import celestial.event.EventTarget;
import celestial.event.Events;
import net.minecraft.entity.effect.StatusEffects;

public final class MovementModules {
    private MovementModules() {}

    public static final class AutoSprint extends Module {
        public final Setting.Bool ignoreHunger = add(new Setting.Bool("Игнорировать голод", false));
        public final Setting.Bool keepInAir = add(new Setting.Bool("В воздухе", true));

        public AutoSprint() {
            super("Auto Sprint", "Автоматически включает спринт", Category.MOVEMENT);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || mc.currentScreen != null) return;
            boolean okFood = ignoreHunger.is() || mc.player.getHungerManager().getFoodLevel() > 6;
            if (mc.player.input.movementForward > 0 && !mc.player.horizontalCollision
                    && !mc.player.isSneaking() && okFood
                    && !mc.player.hasStatusEffect(StatusEffects.BLINDNESS)
                    && (keepInAir.is() || mc.player.isOnGround())) {
                mc.player.setSprinting(true);
            }
        }
    }

    public static final class NoSlow extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Funtime", "Funtime", "Matrix", "Vanilla"));

        public NoSlow() {
            super("No Slow", "Убирает замедление при использовании предмета", Category.MOVEMENT);
        }

        @Override
        public String getSuffix() {
            return mode.get();
        }

        @EventTarget
        public void onSlowdown(Events.Slowdown event) {
            event.cancel();
        }
    }

    public static final class Strafe extends Module {
        public Strafe() {
            super("Strafe", "Позволяет не замедляться при движении в стороны", Category.MOVEMENT);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || mc.player.isSneaking() || mc.player.isTouchingWater()) return;
            float forward = mc.player.input.movementForward;
            float sideways = mc.player.input.movementSideways;
            if (forward == 0 && sideways == 0) return;
            double speed = Math.hypot(mc.player.getVelocity().x, mc.player.getVelocity().z);
            float yaw = mc.player.yaw;
            if (forward < 0) yaw += 180f;
            float strafeFactor = forward < 0 ? -0.5f : (forward > 0 ? 0.5f : 1f);
            if (sideways > 0) yaw -= 90f * strafeFactor;
            if (sideways < 0) yaw += 90f * strafeFactor;
            double rad = Math.toRadians(yaw);
            mc.player.setVelocity(-Math.sin(rad) * speed, mc.player.getVelocity().y, Math.cos(rad) * speed);
        }
    }

    public static final class Speed extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Vanilla", "Vanilla", "Funtime", "Matrix"));
        public final Setting.Number factor = add(new Setting.Number("Скорость", 1.2, 1.0, 2.5, 0.05));

        public Speed() {
            super("Speed", "Увеличивает скорость игрока", Category.MOVEMENT);
        }

        @Override
        public String getSuffix() {
            return mode.get();
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || !mc.player.isOnGround()) return;
            if (mc.player.input.movementForward != 0 || mc.player.input.movementSideways != 0) {
                double m = factor.getDouble();
                mc.player.setVelocity(mc.player.getVelocity().x * m, mc.player.getVelocity().y, mc.player.getVelocity().z * m);
            }
        }
    }

    public static final class Flight extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Vanilla", "Vanilla", "Glide"));
        public final Setting.Number speed = add(new Setting.Number("Скорость", 1.0, 0.2, 3.0, 0.1));

        public Flight() {
            super("Flight", "Позволяет летать без креатив режима", Category.MOVEMENT);
        }

        @Override
        protected void onDisable() {
            if (!nullCheck() && !mc.player.isCreative() && !mc.player.isSpectator()) {
                mc.player.abilities.flying = false;
            }
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck()) return;
            if (mode.is("Glide")) {
                if (!mc.player.isOnGround() && mc.player.getVelocity().y < -0.05) {
                    mc.player.setVelocity(mc.player.getVelocity().x, -0.05, mc.player.getVelocity().z);
                }
            } else {
                mc.player.abilities.flying = true;
                mc.player.abilities.setFlySpeed(speed.getFloat() * 0.05f);
            }
        }
    }

    public static final class Spider extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Grim", "Grim", "Matrix", "Vanilla"));

        public Spider() {
            super("Spider", "Позволяет взбираться по стенам", Category.MOVEMENT);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || !mc.player.horizontalCollision) return;
            mc.player.setVelocity(mc.player.getVelocity().x, 0.24, mc.player.getVelocity().z);
        }
    }

    public static final class Timer extends Module {
        public final Setting.Number speed = add(new Setting.Number("Скорость", 1.2, 0.2, 3.0, 0.05));
        public final Setting.Bool smart = add(new Setting.Bool("Умный режим", false));

        public Timer() {
            super("Timer", "Ускоряет время игры", Category.MOVEMENT);
        }

        @Override
        public String getSuffix() {
            return speed.formatted() + "x";
        }

        public float getTimerMultiplier() {
            return isEnabled() ? speed.getFloat() : 1.0f;
        }
    }

    public static final class WaterSpeed extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Funtime", "Funtime", "Vanilla"));
        public final Setting.Number boost = add(new Setting.Number("Множитель", 1.15, 1.0, 1.8, 0.05));

        public WaterSpeed() {
            super("Water Speed", "Увеличивает скорость в воде", Category.MOVEMENT);
        }

        @EventTarget
        public void onTick(Events.Tick event) {
            if (nullCheck() || !mc.player.isTouchingWater()) return;
            double b = boost.getDouble();
            mc.player.setVelocity(mc.player.getVelocity().x * b, mc.player.getVelocity().y, mc.player.getVelocity().z * b);
        }
    }

    public static final class SuperFirework extends Module {
        public final Setting.Number speedXZ = add(new Setting.Number("Скорость по XZ", 1.5, 1.0, 2.5, 0.05));
        public final Setting.Number speedY = add(new Setting.Number("Скорость по Y", 1.2, 1.0, 2.0, 0.05));

        public SuperFirework() {
            super("Super Firework", "Увеличивает скорость при использовании фейерверка", Category.MOVEMENT);
        }
    }

    public static final class BlocksLift extends Module {
        public final Setting.Mode mode = add(new Setting.Mode("Режим", "Packet", "Packet", "Motion"));

        public BlocksLift() {
            super("Blocks Lift", "Позволяет подниматься в блоках", Category.MOVEMENT);
        }
    }
}
