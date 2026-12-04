package ru.recoin.common.script.adapter;

import hex.script.api.Assets;
import hex.script.api.FontFace;
import hex.script.api.FontRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import ru.recoin.api.system.font.FontRenderer;
import ru.recoin.api.system.font.Fonts;
import ru.recoin.common.script.ScriptContext;
import ru.recoin.common.script.ScriptJar;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ScriptAssets {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final String NAMESPACE = "recoin_scripts";
    private static final Object MISSING = new Object();

    private final Map<String, Object> textures = new HashMap<>();
    private final Map<String, Fonts.Type> fonts = new LinkedHashMap<>();
    private final Map<String, String> fontErrors = new HashMap<>();
    private final Map<String, FontFace> faces = new HashMap<>();
    private final Assets assets = new Assets(this::exists, this::text, this::bytes, this::list);
    private final FontRegistry registry = new FontRegistry(this::fontNames, this::face, this::register, this::fontError);

    public ScriptAssets() {
        reset();
    }

    public Assets assets() {
        return assets;
    }

    public FontRegistry registry() {
        return registry;
    }

    public void reset() {
        for (Object value : textures.values()) {
            if (value instanceof Identifier id) {
                try {
                    mc.getTextureManager().destroyTexture(id);
                } catch (Throwable ignored) {
                }
            }
        }
        textures.clear();
        fonts.clear();
        fontErrors.clear();
        faces.clear();
        for (Fonts.Type type : Fonts.Type.values()) {
            String name = type.getType();
            if (name.contains("icons")) continue;
            fonts.put(name, type);
        }
        fonts.put("main", Fonts.Type.INTER_SEMI);
        fonts.put("medium", Fonts.Type.INTER_SEMI);
    }

    private ScriptJar jar(String path) {
        return path == null ? null : ScriptContext.resolve(ScriptJar.trim(path));
    }

    private boolean exists(String path) {
        ScriptJar jar = jar(path);
        return jar != null && jar.hasResource(ScriptJar.trim(path));
    }

    private byte[] bytes(String path) {
        ScriptJar jar = jar(path);
        return jar == null ? null : jar.resource(ScriptJar.trim(path));
    }

    private String text(String path) {
        byte[] data = bytes(path);
        return data == null ? null : new String(data, StandardCharsets.UTF_8);
    }

    private String[] list(String path) {
        ScriptJar jar = path == null || path.isEmpty() ? ScriptContext.current() : ScriptContext.resolve(ScriptJar.trim(path) + "/");
        if (jar == null) jar = ScriptContext.current();
        return jar == null ? new String[0] : jar.list(path).toArray(new String[0]);
    }

    public Identifier texture(String path) {
        if (path == null || path.isEmpty()) return null;
        if (path.indexOf(':') > 0) return Identifier.tryParse(path);
        String clean = ScriptJar.trim(path);
        ScriptJar jar = ScriptContext.resolve(clean);
        if (jar == null) return null;
        String key = jar.id() + "/" + clean;
        Object cached = textures.get(key);
        if (cached != null) return cached instanceof Identifier id ? id : null;
        byte[] data = jar.resource(clean);
        Identifier id = null;
        if (data != null) {
            try {
                NativeImage image = NativeImage.read(data);
                id = Identifier.of(NAMESPACE, sanitize(key));
                String label = key;
                mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> label, image));
            } catch (Throwable e) {
                id = null;
            }
        }
        textures.put(key, id == null ? MISSING : id);
        return id;
    }

    private String sanitize(String raw) {
        StringBuilder builder = new StringBuilder(raw.length());
        for (char c : raw.toLowerCase(Locale.ROOT).toCharArray()) {
            builder.append(Character.isLetterOrDigit(c) && c < 128 || c == '/' || c == '.' || c == '_' || c == '-' ? c : '_');
        }
        return builder.toString();
    }

    public FontRenderer font(String name, float size) {
        Fonts.Type type = name == null ? null : fonts.get(name.toLowerCase(Locale.ROOT));
        int pixels = Math.max(4, Math.min(64, Math.round(size)));
        return Fonts.getSize(pixels, type == null ? Fonts.Type.INTER_SEMI : type);
    }

    public String[] fontNames() {
        return fonts.keySet().toArray(new String[0]);
    }

    private FontFace face(String name) {
        if (name == null) return null;
        return faces.computeIfAbsent(name.toLowerCase(Locale.ROOT), key -> new FontFace(key, this::width, this::height, this::fontError));
    }

    private FontFace register(String name, String path) {
        if (name == null || name.isEmpty()) return null;
        String key = name.toLowerCase(Locale.ROOT);
        String target = path == null ? "" : ScriptJar.trim(path).toLowerCase(Locale.ROOT);
        int slash = target.lastIndexOf('/');
        if (slash >= 0) target = target.substring(slash + 1);
        int dot = target.lastIndexOf('.');
        if (dot > 0) target = target.substring(0, dot);
        Fonts.Type type = fonts.get(target);
        if (type == null) {
            for (Fonts.Type candidate : Fonts.Type.values()) {
                if (candidate.name().equalsIgnoreCase(target) || candidate.getType().replace('-', '_').equals(target)) type = candidate;
            }
        }
        if (type != null) {
            fonts.put(key, type);
            fontErrors.remove(key);
        } else {
            if (!fonts.containsKey(key)) fonts.put(key, Fonts.Type.INTER_SEMI);
            fontErrors.put(key, "свои шрифты из jar не поддерживаются, используется inter-semi");
        }
        return face(key);
    }

    private String fontError(String name) {
        if (name == null) return "нет имени";
        String key = name.toLowerCase(Locale.ROOT);
        if (!fonts.containsKey(key)) return "шрифт " + name + " не зарегистрирован";
        return fontErrors.get(key);
    }

    public float width(String name, String text, float size) {
        return text == null ? 0.0F : font(name, size).getStringWidth(text);
    }

    public float height(String name, float size) {
        return font(name, size).getStringHeight("Ag");
    }

    public List<String> textureKeys() {
        return new ArrayList<>(textures.keySet());
    }
}
