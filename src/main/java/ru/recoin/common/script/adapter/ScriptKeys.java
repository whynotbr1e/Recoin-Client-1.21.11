package ru.recoin.common.script.adapter;

import hex.script.api.Control;
import hex.script.api.Keys;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.PlayerInput;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.types.Priority;
import ru.recoin.common.util.other.StringUtil;
import ru.recoin.implement.events.player.InputEvent;

import java.util.Locale;

public final class ScriptKeys {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private final Keys keys = new Keys(this::state, this::cursor, this::grab, ScriptKeys::name, ScriptKeys::code);
    private final Control control = new Control(this::flag, this::jump, this::value, this::motion);
    private Boolean sneak;
    private Boolean sprint;
    private boolean jump;
    private boolean motion;
    private double motionX;
    private double motionY;
    private double motionZ;

    public Keys keys() {
        return keys;
    }

    public Control control() {
        return control;
    }

    public static String name(int key) {
        if (key < 0) return "";
        return StringUtil.getBindName(key);
    }

    public static int code(String name) {
        if (name == null || name.isEmpty()) return -1;
        String wanted = name.trim().toLowerCase(Locale.ROOT);
        if (wanted.startsWith("key.keyboard.")) wanted = wanted.substring("key.keyboard.".length()).replace('.', ' ');
        for (Int2ObjectMap.Entry<InputUtil.Key> entry : InputUtil.Type.KEYSYM.map.int2ObjectEntrySet()) {
            if (StringUtil.getBindName(entry.getIntKey()).toLowerCase(Locale.ROOT).equals(wanted)) return entry.getIntKey();
        }
        try {
            return InputUtil.fromTranslationKey("key.keyboard." + wanted.replace(' ', '.')).getCode();
        } catch (Throwable e) {
            return -1;
        }
    }

    private boolean state(int query, int key) {
        return switch (query) {
            case 1 -> mc.getWindow() != null && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
            case 2 -> mc.mouse.isCursorLocked();
            case 3 -> mc.currentScreen != null;
            default -> mc.getWindow() != null && key >= 0 && InputUtil.isKeyPressed(mc.getWindow(), key);
        };
    }

    private float cursor(int query) {
        return (float) (query == 1 ? mc.mouse.getY() : mc.mouse.getX());
    }

    private void grab(boolean lock) {
        if (lock) mc.mouse.lockCursor();
        else mc.mouse.unlockCursor();
    }

    private boolean flag(int query, boolean value, boolean write) {
        if (mc.player == null) return false;
        boolean sneaking = query == 1;
        if (!write) return sneaking ? mc.player.isSneaking() : mc.player.isSprinting();
        if (sneaking) sneak = value;
        else sprint = value;
        return value;
    }

    private boolean jump() {
        if (mc.player == null || !mc.player.isOnGround()) return false;
        jump = true;
        return true;
    }

    private void motion(double x, double y, double z) {
        motionX = x;
        motionY = y;
        motionZ = z;
        motion = true;
    }

    private double value(int query, double value, boolean write) {
        return switch (query) {
            case 1 -> sensitivity(value, write);
            case 2 -> mc.getWindow() == null ? 1.0 : mc.getWindow().getScaleFactor();
            default -> perspective(value, write);
        };
    }

    private double perspective(double value, boolean write) {
        if (mc.options == null) return 0.0;
        if (write) {
            mc.options.setPerspective(switch ((int) value) {
                case 1 -> Perspective.THIRD_PERSON_BACK;
                case 2 -> Perspective.THIRD_PERSON_FRONT;
                default -> Perspective.FIRST_PERSON;
            });
        }
        return switch (mc.options.getPerspective()) {
            case THIRD_PERSON_BACK -> 1.0;
            case THIRD_PERSON_FRONT -> 2.0;
            default -> 0.0;
        };
    }

    private double sensitivity(double value, boolean write) {
        if (mc.options == null) return 0.5;
        if (write) mc.options.getMouseSensitivity().setValue(Math.max(0.0, Math.min(1.0, value)));
        return mc.options.getMouseSensitivity().getValue();
    }

    @EventHandler(Priority.LOWEST)
    public void onInput(InputEvent event) {
        PlayerInput input = event.getInput();
        if (sneak != null || sprint != null || jump) {
            event.setInput(new PlayerInput(input.forward(), input.backward(), input.left(), input.right(),
                    jump || input.jump(), sneak != null ? sneak : input.sneak(), sprint != null ? sprint : input.sprint()));
            sneak = null;
            sprint = null;
            jump = false;
        }
        if (motion) {
            motion = false;
            if (mc.player != null) mc.player.setVelocity(motionX, motionY, motionZ);
        }
    }
}
