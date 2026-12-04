package ru.recoin.common.script;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ScriptJar {
    public static final String CODE = "java/";
    public static final String MIXIN = "mixin/";
    public static final String RESOURCES = "resources/";
    private static final long MAX_ENTRY = 32L * 1024L * 1024L;
    private static final Pattern PACKAGE = Pattern.compile("^\\s*package\\s+([\\w.]+)\\s*;", Pattern.MULTILINE);

    private final String id;
    private final File file;
    private final Map<String, String> sources = new LinkedHashMap<>();
    private final Map<String, byte[]> resources = new LinkedHashMap<>();
    private final Set<String> classes = new LinkedHashSet<>();
    private boolean mixins;

    private ScriptJar(String id, File file) {
        this.id = id;
        this.file = file;
    }

    public static List<File> list(File directory) {
        File[] files = directory.listFiles();
        if (files == null) return List.of();
        List<File> result = new ArrayList<>();
        for (File file : files) {
            String name = file.getName().toLowerCase();
            if (file.isFile() && (name.endsWith(".jar") || name.endsWith(".java"))) result.add(file);
        }
        result.sort(Comparator.comparing(File::getName));
        return result;
    }

    public static ScriptJar read(File file, List<String> errors) {
        if (file.getName().toLowerCase().endsWith(".java")) return source(file, errors);
        ScriptJar jar = new ScriptJar(idOf(file), file);
        try (JarFile archive = new JarFile(file)) {
            for (JarEntry entry : archive.stream().toList()) {
                jar.accept(archive, entry, errors);
            }
        } catch (IOException e) {
            errors.add(file.getName() + ": не читается — " + e.getMessage());
            return null;
        }
        if (jar.sources.isEmpty()) {
            errors.add(file.getName() + ": нет исходников в " + CODE);
            return null;
        }
        if (jar.mixins) errors.add(file.getName() + ": миксины скриптов не поддерживаются, папка " + MIXIN + " пропущена");
        return jar;
    }

    private static ScriptJar source(File file, List<String> errors) {
        if (file.length() > MAX_ENTRY) {
            errors.add(file.getName() + ": слишком большой файл");
            return null;
        }
        String content;
        try {
            content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            errors.add(file.getName() + ": не читается — " + e.getMessage());
            return null;
        }
        Matcher matcher = PACKAGE.matcher(content);
        String folder = matcher.find() ? matcher.group(1).replace('.', '/') + "/" : "";
        ScriptJar jar = new ScriptJar(idOf(file), file);
        jar.sources.put(folder + file.getName(), content);
        return jar;
    }

    private static String idOf(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) name = name.substring(0, dot);
        StringBuilder builder = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = Character.toLowerCase(name.charAt(i));
            builder.append(Character.isLetterOrDigit(c) || c == '_' ? c : '_');
        }
        return builder.isEmpty() ? "script" : builder.toString();
    }

    private void accept(JarFile archive, JarEntry entry, List<String> errors) {
        if (entry.isDirectory()) return;
        String name = entry.getName().replace('\\', '/');
        boolean code = name.startsWith(CODE) && name.endsWith(".java");
        if (name.startsWith(MIXIN)) {
            mixins = true;
            return;
        }
        if (!code && !name.startsWith(RESOURCES)) return;
        if (entry.getSize() > MAX_ENTRY) {
            errors.add(file.getName() + ": слишком большой файл " + name);
            return;
        }
        byte[] bytes;
        try (InputStream input = archive.getInputStream(entry)) {
            bytes = input.readAllBytes();
        } catch (IOException e) {
            errors.add(file.getName() + ": не читается " + name + " — " + e.getMessage());
            return;
        }
        if (code) sources.put(name.substring(CODE.length()), new String(bytes, StandardCharsets.UTF_8));
        else resources.put(name.substring(RESOURCES.length()), bytes);
    }

    public String id() {
        return id;
    }

    public File file() {
        return file;
    }

    public Map<String, String> sources() {
        return sources;
    }

    public Set<String> classes() {
        return classes;
    }

    public boolean hasResource(String path) {
        return resources.containsKey(path);
    }

    public byte[] resource(String path) {
        byte[] bytes = resources.get(path);
        return bytes == null ? null : bytes.clone();
    }

    public Set<String> resourceNames() {
        return resources.keySet();
    }

    public List<String> list(String directory) {
        String prefix = directory == null || directory.isEmpty() ? "" : trim(directory) + "/";
        List<String> result = new ArrayList<>();
        for (String name : resources.keySet()) {
            if (!name.startsWith(prefix)) continue;
            String rest = name.substring(prefix.length());
            if (!rest.isEmpty() && rest.indexOf('/') < 0) result.add(rest);
        }
        return result;
    }

    public static String trim(String path) {
        String result = path.replace('\\', '/');
        while (result.startsWith("/")) result = result.substring(1);
        while (result.endsWith("/")) result = result.substring(0, result.length() - 1);
        return result;
    }

    public void clear() {
        sources.clear();
        resources.clear();
        classes.clear();
    }
}
