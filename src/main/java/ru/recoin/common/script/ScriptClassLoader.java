package ru.recoin.common.script;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public final class ScriptClassLoader extends URLClassLoader {
    static {
        registerAsParallelCapable();
    }

    private final Set<String> own;
    private final Function<String, byte[]> bytes;

    public ScriptClassLoader(ClassLoader parent, Set<String> own, Function<String, byte[]> bytes) {
        super("recoin-scripts", new URL[0], parent);
        this.own = own;
        this.bytes = bytes;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) loaded = locate(name);
            if (resolve) resolveClass(loaded);
            return loaded;
        }
    }

    private Class<?> locate(String name) throws ClassNotFoundException {
        String internal = name.replace('.', '/');
        if (ScriptAccessPolicy.api(internal)) return getParent().loadClass(name);
        if (own.contains(name)) return findClass(name);
        if (ScriptAccessPolicy.allowed(internal)) return getParent().loadClass(name);
        throw new ClassNotFoundException(name + " запрещён в скриптах");
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        byte[] data = bytes.apply(name);
        if (data == null) throw new ClassNotFoundException(name);
        List<String> problems = ScriptBytecodeVerifier.verify(name, data, own);
        if (!problems.isEmpty()) throw new ClassNotFoundException(String.join("; ", problems));
        return defineClass(name, data, 0, data.length);
    }

    @Override
    public URL getResource(String name) {
        return null;
    }

    @Override
    public Enumeration<URL> getResources(String name) {
        return Collections.emptyEnumeration();
    }
}
