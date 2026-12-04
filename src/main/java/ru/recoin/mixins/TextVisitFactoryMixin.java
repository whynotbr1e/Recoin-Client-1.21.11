package ru.recoin.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.text.CharacterVisitor;
import net.minecraft.text.Style;
import net.minecraft.text.TextVisitFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.recoin.api.event.EventManager;
import ru.recoin.implement.events.render.TextFactoryEvent;
import ru.recoin.implement.features.modules.player.NameProtect;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Mixin(value = {TextVisitFactory.class})
public class TextVisitFactoryMixin {
    private static final Charset WINDOWS_1251 = Charset.forName("windows-1251");
    private static final Pattern TOKEN = Pattern.compile("\\S+");
    private static final Map<String, String> REPAIR_CACHE = new ConcurrentHashMap<>();

    @WrapOperation(at = @At(value = "INVOKE", target = "Lnet/minecraft/text/TextVisitFactory;visitFormatted(Ljava/lang/String;ILnet/minecraft/text/Style;Lnet/minecraft/text/Style;Lnet/minecraft/text/CharacterVisitor;)Z", ordinal = 0), method = {"visitFormatted(Ljava/lang/String;ILnet/minecraft/text/Style;Lnet/minecraft/text/CharacterVisitor;)Z" })
    private static boolean wrapVisit(String text, int startIndex, Style startingStyle, Style resetStyle, CharacterVisitor visitor, Operation<Boolean> original) {
        String adjusted = adjustText(text);
        return original.call(adjusted, startIndex, startingStyle, resetStyle, NameProtect.hasNick(adjusted) ? NameProtect.nickVisitor(visitor) : visitor);
    }

    private static String adjustText(String text) {
        if (EventManager.hasSubscribers(TextFactoryEvent.class)) {
            TextFactoryEvent event = new TextFactoryEvent(text);
            EventManager.callEvent(event);
            text = event.getText();
        }
        return repairMixedMojibake(text);
    }

    private static String repairMixedMojibake(String text) {
        if (text == null || text.isEmpty() || mojibakeMarkers(text) < 2) return text;
        String cached = REPAIR_CACHE.get(text);
        if (cached != null) return cached;
        String repaired = repairTokens(text);
        if (REPAIR_CACHE.size() > 4096) REPAIR_CACHE.clear();
        REPAIR_CACHE.put(text, repaired);
        return repaired;
    }

    private static String repairTokens(String text) {
        Matcher matcher = TOKEN.matcher(text);
        StringBuilder result = new StringBuilder(text.length());
        while (matcher.find()) {
            String token = matcher.group();
            matcher.appendReplacement(result, Matcher.quoteReplacement(repairToken(token)));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String repairToken(String token) {
        if (mojibakeMarkers(token) < 2) return token;
        try {
            String decoded = new String(token.getBytes(WINDOWS_1251), StandardCharsets.UTF_8);
            if (decoded.indexOf('\uFFFD') < 0 && mojibakeMarkers(decoded) < mojibakeMarkers(token)) return decoded;
        } catch (Exception ignored) {
        }
        return token;
    }

    private static int mojibakeMarkers(String text) {
        int markers = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u0420' || c == '\u0421' || c == '\u00C2') markers++;
        }
        return markers;
    }
}
