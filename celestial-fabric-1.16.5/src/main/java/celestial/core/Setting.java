package celestial.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.lwjgl.glfw.GLFW;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

public abstract class Setting<T> {
    public final String name;
    protected T value;
    private BooleanSupplier visible = () -> true;

    protected Setting(String name, T defaultValue) {
        this.name = name;
        this.value = defaultValue;
    }

    public T get() {
        return value;
    }

    public void set(T value) {
        this.value = value;
    }

    public Setting<T> visible(BooleanSupplier visible) {
        this.visible = visible;
        return this;
    }

    public boolean isVisible() {
        return visible.getAsBoolean();
    }

    public abstract JsonElement serialize();
    public abstract void deserialize(JsonElement element);

    public static final class Bool extends Setting<Boolean> {
        public final AnimValue anim;

        public Bool(String name, boolean defaultValue) {
            super(name, defaultValue);
            this.anim = new AnimValue(defaultValue ? 1f : 0f);
        }

        public boolean is() {
            return Boolean.TRUE.equals(value);
        }

        public void toggle() {
            set(!is());
        }

        @Override
        public void set(Boolean value) {
            super.set(value);
            anim.setTarget(Boolean.TRUE.equals(value) ? 1f : 0f);
        }

        @Override
        public JsonElement serialize() {
            return new JsonPrimitive(is());
        }

        @Override
        public void deserialize(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                set(element.getAsBoolean());
            }
        }
    }

    public static final class Number extends Setting<Double> {
        public final double min;
        public final double max;
        public final double step;

        public Number(String name, double defaultValue, double min, double max, double step) {
            super(name, defaultValue);
            this.min = min;
            this.max = max;
            this.step = step;
        }

        @Override
        public void set(Double v) {
            if (v == null) return;
            double clamped = Math.max(min, Math.min(max, v));
            if (step > 0) {
                clamped = Math.round(clamped / step) * step;
                clamped = Math.max(min, Math.min(max, clamped));
            }
            super.set(clamped);
        }

        public float getFloat() {
            return value.floatValue();
        }

        public int getInt() {
            return (int) Math.round(value);
        }

        public double getDouble() {
            return value;
        }

        public String formatted() {
            if (step >= 1.0) return Integer.toString(getInt());
            if (step >= 0.1) return String.format(java.util.Locale.US, "%.1f", value);
            return String.format(java.util.Locale.US, "%.2f", value);
        }

        @Override
        public JsonElement serialize() {
            return new JsonPrimitive(value);
        }

        @Override
        public void deserialize(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                set(element.getAsDouble());
            }
        }
    }

    public static final class Mode extends Setting<String> {
        public final List<String> modes;
        public boolean expanded;

        public Mode(String name, String defaultMode, String... modes) {
            super(name, defaultMode);
            this.modes = Arrays.asList(modes);
        }

        public boolean is(String mode) {
            return value != null && value.equalsIgnoreCase(mode);
        }

        public void cycle() {
            int idx = modes.indexOf(value);
            set(modes.get((idx + 1) % modes.size()));
        }

        @Override
        public void set(String v) {
            if (v != null && modes.contains(v)) {
                super.set(v);
            }
        }

        @Override
        public JsonElement serialize() {
            return new JsonPrimitive(value);
        }

        @Override
        public void deserialize(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                set(element.getAsString());
            }
        }
    }

    public static final class Multi extends Setting<Map<String, Boolean>> {
        public boolean expanded;

        public Multi(String name, String... options) {
            super(name, new LinkedHashMap<>());
            for (String opt : options) {
                value.put(opt, false);
            }
        }

        public Multi enable(String... options) {
            for (String opt : options) {
                if (value.containsKey(opt)) {
                    value.put(opt, true);
                }
            }
            return this;
        }

        public boolean is(String option) {
            return Boolean.TRUE.equals(value.get(option));
        }

        public void toggle(String option) {
            if (value.containsKey(option)) {
                value.put(option, !is(option));
            }
        }

        public int enabledCount() {
            int c = 0;
            for (Boolean b : value.values()) if (Boolean.TRUE.equals(b)) c++;
            return c;
        }

        @Override
        public JsonElement serialize() {
            JsonObject obj = new JsonObject();
            for (Map.Entry<String, Boolean> e : value.entrySet()) {
                obj.addProperty(e.getKey(), e.getValue());
            }
            return obj;
        }

        @Override
        public void deserialize(JsonElement element) {
            if (element != null && element.isJsonObject()) {
                JsonObject obj = element.getAsJsonObject();
                for (String key : value.keySet()) {
                    if (obj.has(key)) {
                        value.put(key, obj.get(key).getAsBoolean());
                    }
                }
            }
        }
    }

    public static final class Color extends Setting<Integer> {
        public Color(String name, int defaultArgb) {
            super(name, defaultArgb);
        }

        @Override
        public JsonElement serialize() {
            return new JsonPrimitive(value);
        }

        @Override
        public void deserialize(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                set(element.getAsInt());
            }
        }
    }

    public static final class Text extends Setting<String> {
        public Text(String name, String defaultValue) {
            super(name, defaultValue);
        }

        @Override
        public JsonElement serialize() {
            return new JsonPrimitive(value == null ? "" : value);
        }

        @Override
        public void deserialize(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                set(element.getAsString());
            }
        }
    }

    public static final class Bind extends Setting<Integer> {
        public boolean listening;

        public Bind(String name, int defaultKey) {
            super(name, defaultKey);
        }

        public String keyName() {
            return keyLabel(value == null ? GLFW.GLFW_KEY_UNKNOWN : value);
        }

        @Override
        public JsonElement serialize() {
            return new JsonPrimitive(value);
        }

        @Override
        public void deserialize(JsonElement element) {
            if (element != null && element.isJsonPrimitive()) {
                set(element.getAsInt());
            }
        }
    }

    public static final class Action extends Setting<Runnable> {
        public Action(String name, Runnable action) {
            super(name, action);
        }

        public void run() {
            if (value != null) value.run();
        }

        @Override
        public JsonElement serialize() {
            return new JsonPrimitive(true);
        }

        @Override
        public void deserialize(JsonElement element) {}
    }

    public static String keyLabel(int key) {
        if (key == GLFW.GLFW_KEY_UNKNOWN || key == 0) return "None";
        if (key < 0) return "M" + (-key);
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) return "RSHIFT";
        if (key == GLFW.GLFW_KEY_LEFT_SHIFT) return "LSHIFT";
        if (key == GLFW.GLFW_KEY_RIGHT_CONTROL) return "RCTRL";
        if (key == GLFW.GLFW_KEY_LEFT_CONTROL) return "LCTRL";
        if (key == GLFW.GLFW_KEY_LEFT_ALT) return "LALT";
        if (key == GLFW.GLFW_KEY_RIGHT_ALT) return "RALT";
        if (key == GLFW.GLFW_KEY_SPACE) return "SPACE";
        if (key == GLFW.GLFW_KEY_TAB) return "TAB";
        if (key == GLFW.GLFW_KEY_CAPS_LOCK) return "CAPS";
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null && !name.isEmpty()) return name.toUpperCase();
        return "KEY_" + key;
    }
}
