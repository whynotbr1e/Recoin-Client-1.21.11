package ru.recoin.common.script;

import hex.script.api.Hook;
import hex.script.api.HookHandler;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

final class ScriptHooks {
    private final Map<String, List<Entry>> hooks = new ConcurrentHashMap<>();

    void hook(Object owner, String name, HookHandler handler) {
        if (owner == null || name == null || handler == null) return;
        hooks.computeIfAbsent(name, ignored -> new CopyOnWriteArrayList<>()).add(new Entry(owner, handler));
    }

    Hook fire(String name, Object[] args) {
        List<Entry> entries = name == null ? null : hooks.get(name);
        if (entries == null || entries.isEmpty()) return Hook.NONE;
        Hook hook = new Hook(name, args);
        for (Entry entry : entries) {
            ScriptJar previous = ScriptContext.enter(entry.owner);
            try {
                entry.handler.handle(hook);
            } catch (Throwable e) {
                ScriptRuntime.INSTANCE.crash(entry.owner, e);
            } finally {
                ScriptContext.leave(previous);
            }
        }
        return hook;
    }

    boolean listening(String name) {
        List<Entry> entries = name == null ? null : hooks.get(name);
        return entries != null && !entries.isEmpty();
    }

    void remove(Object owner) {
        for (List<Entry> entries : hooks.values()) entries.removeIf(entry -> entry.owner == owner);
    }

    private record Entry(Object owner, HookHandler handler) {
    }
}
