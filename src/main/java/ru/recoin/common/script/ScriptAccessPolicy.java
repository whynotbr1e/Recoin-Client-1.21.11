package ru.recoin.common.script;

import lombok.experimental.UtilityClass;

import java.util.Map;
import java.util.Set;

@UtilityClass
public class ScriptAccessPolicy {
    private final String API = "hex/script/api/";
    private final String[] ALLOWED = {
            API, "org/joml/", "it/unimi/dsi/fastutil/", "java/lang/", "java/util/", "java/math/", "java/time/", "java/text/"
    };
    private final String[] DENIED = {
            "hex/", "net/minecraft/", "com/mojang/", "io/netty/", "java/io/", "java/nio/", "java/net/", "java/security/",
            "java/lang/reflect/", "java/lang/ref/", "java/lang/module/", "java/lang/annotation/", "java/util/concurrent/",
            "java/util/jar/", "java/util/zip/", "java/util/logging/", "java/util/prefs/", "java/util/spi/", "jdk/", "sun/", "com/sun/"
    };
    private final Set<String> DENIED_CLASSES = Set.of(
            "java/lang/ClassLoader", "java/lang/Module", "java/lang/ModuleLayer", "java/lang/Process", "java/lang/ProcessBuilder",
            "java/lang/ProcessHandle", "java/lang/Runtime", "java/lang/SecurityManager", "java/lang/Thread", "java/lang/ThreadGroup",
            "java/lang/ThreadLocal", "java/lang/InheritableThreadLocal", "java/util/ResourceBundle", "java/util/PropertyResourceBundle",
            "java/util/ListResourceBundle", "java/util/ServiceLoader"
    );
    private final Set<String> ALLOWED_CLASSES = Set.of(
            "java/lang/invoke/CallSite", "java/lang/invoke/ConstantBootstraps", "java/lang/invoke/LambdaMetafactory",
            "java/lang/invoke/MethodHandle", "java/lang/invoke/MethodHandles", "java/lang/invoke/MethodHandles$Lookup",
            "java/lang/invoke/MethodType", "java/lang/invoke/StringConcatFactory", "java/lang/invoke/SwitchBootstraps",
            "java/lang/runtime/ObjectMethods", "java/lang/runtime/SwitchBootstraps"
    );
    private final Set<String> BOOTSTRAPS = Set.of(
            "java/lang/invoke/LambdaMetafactory", "java/lang/invoke/StringConcatFactory", "java/lang/invoke/ConstantBootstraps",
            "java/lang/runtime/ObjectMethods", "java/lang/runtime/SwitchBootstraps"
    );
    private final Map<String, Set<String>> ONLY_MEMBERS = Map.of(
            "java/lang/System", Set.of("currentTimeMillis", "nanoTime", "arraycopy", "identityHashCode", "lineSeparator"),
            "java/lang/Class", Set.of("getName", "getSimpleName", "isInstance", "isAssignableFrom", "cast", "equals", "hashCode",
                    "toString", "isArray", "isEnum", "isInterface", "isPrimitive", "getSuperclass", "getComponentType", "descriptorString")
    );
    private final Map<String, Set<String>> DENIED_MEMBERS = Map.of("hex/script/api/Bridge", Set.of("install"));
    private final String[] NO_CALLS = {"java/lang/invoke/", "java/lang/runtime/"};

    public boolean api(String internal) {
        return internal != null && internal.startsWith(API);
    }

    public boolean bootstrap(String internal) {
        return BOOTSTRAPS.contains(internal);
    }

    public boolean allowed(String internal) {
        if (internal == null || internal.isEmpty()) return true;
        if (ALLOWED_CLASSES.contains(internal)) return true;
        if (DENIED_CLASSES.contains(internal)) return false;
        if (api(internal)) return true;
        return !starts(internal, DENIED) && starts(internal, ALLOWED);
    }

    public boolean allowed(String owner, String member) {
        if (!allowed(owner)) return false;
        if (starts(owner, NO_CALLS)) return false;
        Set<String> denied = DENIED_MEMBERS.get(owner);
        if (denied != null && denied.contains(member)) return false;
        Set<String> only = ONLY_MEMBERS.get(owner);
        return only == null || only.contains(member);
    }

    public String readable(String internal) {
        return internal.replace('/', '.');
    }

    private boolean starts(String value, String[] prefixes) {
        for (String prefix : prefixes) {
            if (value.startsWith(prefix)) return true;
        }
        return false;
    }
}
