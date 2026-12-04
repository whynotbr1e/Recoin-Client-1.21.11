package ru.recoin.common;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.implement.features.modules.render.Hud;

import java.util.Arrays;
import java.util.stream.Stream;

public interface QuickLogger {
    static Text getPrefix() {
        int start = 0xFF6C8CFF;
        try {
            start = Hud.getInstance().themeGradientStart();
        } catch (Throwable ignored) {
        }
        int end = darkenColor(start, 0.45F);

        String prefix = "Recoin 1.21.11";
        MutableText text = Text.empty();
        for (int i = 0; i < prefix.length(); i++) {
            float progress = prefix.length() <= 1 ? 0.0F : (float) i / (prefix.length() - 1);
            int color = interpolateColor(start, end, progress);
            text.append(Text.literal(String.valueOf(prefix.charAt(i)))
                    .styled(style -> style.withColor(color).withBold(true)));
        }
        return text.append(Text.literal(" \u00BB ").formatted(Formatting.DARK_GRAY));
    }

    static Text clientMessage(Text message) {
        return Text.empty()
                .append(getPrefix())
                .append(message);
    }

    private static int interpolateColor(int from, int to, float progress) {
        int fromRed = (from >> 16) & 0xFF;
        int fromGreen = (from >> 8) & 0xFF;
        int fromBlue = from & 0xFF;
        int red = Math.round(fromRed + (((to >> 16) & 0xFF) - fromRed) * progress);
        int green = Math.round(fromGreen + (((to >> 8) & 0xFF) - fromGreen) * progress);
        int blue = Math.round(fromBlue + ((to & 0xFF) - fromBlue) * progress);
        return (red << 16) | (green << 8) | blue;
    }

    private static int darkenColor(int color, float brightness) {
        int red = Math.round(((color >> 16) & 0xFF) * brightness);
        int green = Math.round(((color >> 8) & 0xFF) * brightness);
        int blue = Math.round((color & 0xFF) * brightness);
        return (red << 16) | (green << 8) | blue;
    }

    default void logDirect(Text... components) {
        MutableText message = Text.literal("");
        Arrays.asList(components).forEach(message::append);
        Text component = clientMessage(message);
        if (MinecraftClient.getInstance().player != null) {
            MinecraftClient.getInstance().inGameHud.getChatHud().addMessage(component);
        }
    }

    default void logDirect(String message, Formatting color) {
        Stream.of(message.split("\n")).forEach(line -> {
            MutableText component = Text.literal(line.replace("\t", "    "));
            component.setStyle(component.getStyle().withColor(color));
            logDirect(component);
        });
    }

    default void logDirect(String message) {
        logDirect(message, Formatting.GRAY);
    }
}
