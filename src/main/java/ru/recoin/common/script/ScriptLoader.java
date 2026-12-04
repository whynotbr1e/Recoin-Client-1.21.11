package ru.recoin.common.script;

import hex.script.api.Script;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ScriptLoader {
    private final File root = ScriptPaths.root();
    private final List<String> errors = new ArrayList<>();
    private final ScriptCompiler compiler = new ScriptCompiler(root);
    private ScriptClassLoader loader;
    private long loadedStamp;
    private long lastStamp;
    private long lastCheck;
    private int jars;
    private int sources;
    private int classes;

    public File root() {
        return root;
    }

    public List<String> errors() {
        return errors;
    }

    public int jars() {
        return jars;
    }

    public int sources() {
        return sources;
    }

    public int classes() {
        return classes;
    }

    List<LoadedScript> load() {
        errors.clear();
        if (!root.exists()) root.mkdirs();
        close();
        List<File> files = ScriptJar.list(root);
        loadedStamp = stamp(files);
        lastStamp = loadedStamp;
        List<ScriptJar> read = read(files);
        jars = read.size();
        sources = 0;
        for (ScriptJar jar : read) sources += jar.sources().size();
        ScriptContext.jars(read);
        compiler.compile(read);
        errors.addAll(compiler.errors());
        Set<String> names = compiler.classes().keySet();
        classes = names.size();
        if (names.isEmpty()) return List.of();
        loader = new ScriptClassLoader(ScriptLoader.class.getClassLoader(), new HashSet<>(names), compiler::bytes);
        List<LoadedScript> result = new ArrayList<>();
        for (ScriptJar jar : read) {
            List<String> sorted = new ArrayList<>(jar.classes());
            sorted.sort(String::compareTo);
            for (String name : sorted) {
                Script script = instantiate(name);
                if (script == null) continue;
                ScriptContext.bind(script, jar);
                result.add(new LoadedScript(script, jar));
            }
        }
        return result;
    }

    private List<ScriptJar> read(List<File> files) {
        List<ScriptJar> result = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (File file : files) {
            ScriptJar jar = ScriptJar.read(file, errors);
            if (jar == null) continue;
            if (!ids.add(jar.id())) {
                errors.add(file.getName() + ": имя " + jar.id() + " уже занято");
                jar.clear();
                continue;
            }
            result.add(jar);
        }
        return result;
    }

    private Script instantiate(String name) {
        Class<?> type;
        try {
            type = Class.forName(name, false, loader);
        } catch (Throwable e) {
            errors.add(name + ": не загружается — " + describe(e));
            return null;
        }
        if (!Script.class.isAssignableFrom(type)) {
            Class<?> parent = type.getSuperclass();
            if (parent != null && parent.getName().equals(Script.class.getName())) {
                errors.add(name + ": SDK загружен дважды — " + Script.class.getName() + " приехал не из клиента");
            }
            return null;
        }
        if (Modifier.isAbstract(type.getModifiers())) return null;
        try {
            Constructor<?> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return (Script) constructor.newInstance();
        } catch (NoSuchMethodException e) {
            errors.add(name + ": нужен конструктор без аргументов");
        } catch (Throwable e) {
            errors.add(name + ": упал конструктор — " + describe(e));
        }
        return null;
    }

    void close() {
        ScriptContext.clear();
        if (loader != null) {
            try {
                loader.close();
            } catch (IOException ignored) {
            }
            loader = null;
        }
    }

    boolean changed() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < 1000L) return false;
        lastCheck = now;
        long stamp = stamp(ScriptJar.list(root));
        boolean settled = stamp == lastStamp;
        lastStamp = stamp;
        return settled && stamp != loadedStamp;
    }

    private long stamp(List<File> files) {
        long hash = 1125899906842597L;
        for (File file : files) {
            hash = hash * 31L + file.getName().hashCode();
            hash = hash * 31L + file.lastModified();
            hash = hash * 31L + file.length();
        }
        return hash;
    }

    private String describe(Throwable error) {
        Throwable cause = error.getCause() == null ? error : error.getCause();
        String message = cause.getMessage();
        return cause.getClass().getSimpleName() + (message == null ? "" : ": " + message);
    }
}
