package ru.recoin.common.util.other;

import lombok.experimental.UtilityClass;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.util.entity.PlayerIntersectionUtil;
import ru.recoin.core.client.UserProfile;

import java.util.Random;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static net.minecraft.client.util.InputUtil.Type.*;

@UtilityClass
public class StringUtil {
    private final int ELLIPSIZE_CACHE_LIMIT = 512;
    private final Map<EllipsizeKey, String> ELLIPSIZE_CACHE = new LinkedHashMap<>(ELLIPSIZE_CACHE_LIMIT, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<EllipsizeKey, String> eldest) {
            return size() > ELLIPSIZE_CACHE_LIMIT;
        }
    };

    public String randomString(int length) {
        return IntStream.range(0, length)
                .mapToObj(operand -> String.valueOf((char) new Random().nextInt('a', 'z' + 1)))
                .collect(Collectors.joining());
    }

    public String getBindName(int key) {
        if (key < 0) return "N/A";
        if (key == 0) return "N/A";

        String directName = getDirectKeyName(key);
        if (directName != null) return directName;

        String bind;
        try {
            bind = PlayerIntersectionUtil.getKeyType(key).createFromCode(key).getTranslationKey().replace("key.keyboard.", "")
                    .replace("key.mouse.", "M").replace(".", " ").toUpperCase();
        } catch (Exception e) {
            bind = "UNKNOWN";
        }

        if (bind.isEmpty() || bind.equals("UNKNOWN") || bind.equals("?") || bind.contains("UNKNOWN")) {
            String glfwName = key >= 8 ? GLFW.glfwGetKeyName(key, 0) : null;
            if (glfwName != null && !glfwName.isBlank()) {
                return glfwName.toUpperCase();
            }
            return key >= 8 ? "KEY " + key : "M" + key;
        }

        return switch (bind) {
            case "BACKSLASH" -> "\\";
            case "SLASH" -> "/";
            case "LEFT BRACKET" -> "LBR";
            case "RIGHT BRACKET" -> "RBR";
            case "SEMICOLON" -> ";";
            case "APOSTROPHE" -> "'";
            case "COMMA" -> ",";
            case "PERIOD" -> ".";
            case "MINUS" -> "-";
            case "EQUAL" -> "=";
            case "GRAVE ACCENT" -> "`";
            default -> bind;
        };
    }

    private String getDirectKeyName(int key) {
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) {
            return String.valueOf((char) ('A' + (key - GLFW.GLFW_KEY_A)));
        }
        if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
            return String.valueOf((char) ('0' + (key - GLFW.GLFW_KEY_0)));
        }
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F25) {
            return "F" + (1 + key - GLFW.GLFW_KEY_F1);
        }
        return switch (key) {
            case GLFW.GLFW_KEY_SPACE -> "SPACE";
            case GLFW.GLFW_KEY_APOSTROPHE -> "'";
            case GLFW.GLFW_KEY_COMMA -> ",";
            case GLFW.GLFW_KEY_MINUS -> "-";
            case GLFW.GLFW_KEY_PERIOD -> ".";
            case GLFW.GLFW_KEY_SLASH -> "/";
            case GLFW.GLFW_KEY_SEMICOLON -> ";";
            case GLFW.GLFW_KEY_EQUAL -> "=";
            case GLFW.GLFW_KEY_LEFT_BRACKET -> "LBR";
            case GLFW.GLFW_KEY_BACKSLASH -> "\\";
            case GLFW.GLFW_KEY_RIGHT_BRACKET -> "RBR";
            case GLFW.GLFW_KEY_GRAVE_ACCENT -> "`";
            case GLFW.GLFW_KEY_ESCAPE -> "ESC";
            case GLFW.GLFW_KEY_ENTER -> "ENTER";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            case GLFW.GLFW_KEY_BACKSPACE -> "BSP";
            case GLFW.GLFW_KEY_INSERT -> "INS";
            case GLFW.GLFW_KEY_DELETE -> "DEL";
            case GLFW.GLFW_KEY_RIGHT -> "RIGHT";
            case GLFW.GLFW_KEY_LEFT -> "LEFT";
            case GLFW.GLFW_KEY_DOWN -> "DOWN";
            case GLFW.GLFW_KEY_UP -> "UP";
            case GLFW.GLFW_KEY_PAGE_UP -> "PGUP";
            case GLFW.GLFW_KEY_PAGE_DOWN -> "PGDN";
            case GLFW.GLFW_KEY_HOME -> "HOME";
            case GLFW.GLFW_KEY_END -> "END";
            case GLFW.GLFW_KEY_CAPS_LOCK -> "CAPS";
            case GLFW.GLFW_KEY_SCROLL_LOCK -> "SCRL";
            case GLFW.GLFW_KEY_NUM_LOCK -> "NUM";
            case GLFW.GLFW_KEY_PRINT_SCREEN -> "PRT";
            case GLFW.GLFW_KEY_PAUSE -> "PAUSE";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LSHIFT";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "LCTRL";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LALT";
            case GLFW.GLFW_KEY_LEFT_SUPER -> "LSUPER";
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RSHIFT";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RCTRL";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RALT";
            case GLFW.GLFW_KEY_RIGHT_SUPER -> "RSUPER";
            case GLFW.GLFW_KEY_MENU -> "MENU";
            case GLFW.GLFW_KEY_KP_0 -> "NUM0";
            case GLFW.GLFW_KEY_KP_1 -> "NUM1";
            case GLFW.GLFW_KEY_KP_2 -> "NUM2";
            case GLFW.GLFW_KEY_KP_3 -> "NUM3";
            case GLFW.GLFW_KEY_KP_4 -> "NUM4";
            case GLFW.GLFW_KEY_KP_5 -> "NUM5";
            case GLFW.GLFW_KEY_KP_6 -> "NUM6";
            case GLFW.GLFW_KEY_KP_7 -> "NUM7";
            case GLFW.GLFW_KEY_KP_8 -> "NUM8";
            case GLFW.GLFW_KEY_KP_9 -> "NUM9";
            case GLFW.GLFW_KEY_KP_DECIMAL -> "NUM.";
            case GLFW.GLFW_KEY_KP_DIVIDE -> "NUM/";
            case GLFW.GLFW_KEY_KP_MULTIPLY -> "NUM*";
            case GLFW.GLFW_KEY_KP_SUBTRACT -> "NUM-";
            case GLFW.GLFW_KEY_KP_ADD -> "NUM+";
            case GLFW.GLFW_KEY_KP_ENTER -> "NUMENT";
            case GLFW.GLFW_KEY_KP_EQUAL -> "NUM=";
            default -> null;
        };
    }

    public String wrap(String input, int width, int size) {
        String[] words = input.split(" ");
        StringBuilder output = new StringBuilder();
        float lineWidth = 0;
        for (String word : words) {
            float wordWidth = Fonts.getSize(size).getStringWidth(word);
            if (lineWidth + wordWidth > width) {
                output.append("\n");
                lineWidth = 0;
            } else if (lineWidth > 0) {
                output.append(" ");
                lineWidth += Fonts.getSize(size).getStringWidth(" ");
            }
            output.append(word);
            lineWidth += wordWidth;
        }
        return output.toString();
    }

    public int lineCount(String text) {
        if (text == null || text.isEmpty()) {
            return 1;
        }
        return text.split("\n", -1).length;
    }

    public String ellipsize(String text, float width, int size) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        EllipsizeKey key = new EllipsizeKey(text, Float.floatToIntBits(width), size);
        String cached = ELLIPSIZE_CACHE.get(key);
        if (cached != null) {
            return cached;
        }

        FontRenderer font = Fonts.getMenuSize(size);
        if (font.getStringWidth(text) <= width) {
            ELLIPSIZE_CACHE.put(key, text);
            return text;
        }

        String ellipsis = "...";
        int best = 0;
        int left = 1;
        int right = text.length();
        while (left <= right) {
            int mid = (left + right) >>> 1;
            if (font.getStringWidth(text.substring(0, mid) + ellipsis) <= width) {
                best = mid;
                left = mid + 1;
            } else {
                right = mid - 1;
            }
        }
        String result = best == 0 ? ellipsis : text.substring(0, best) + ellipsis;
        ELLIPSIZE_CACHE.put(key, result);
        return result;
    }

    private record EllipsizeKey(String text, int widthBits, int size) {
    }

    public String getUserRole() {
        return switch (UserProfile.getRole().toUpperCase(java.util.Locale.ROOT)) {
            case "DEVELOPER" -> "DEVELOPER";
            case "ADMIN" -> "ADMIN";
            default -> "USER";
        };
    }

    public String getDuration(int time) {
        int mins = time / 60;
        int seconds = time % 60;
        return mins + ":" + (seconds < 10 ? "0" : "") + seconds;
    }
}
