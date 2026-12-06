package celestial.event;

import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class EventBus {
    private final Map<Class<?>, List<Listener>> listeners = new ConcurrentHashMap<>();

    public void register(Object target) {
        for (Method method : target.getClass().getDeclaredMethods()) {
            EventTarget annotation = method.getAnnotation(EventTarget.class);
            if (annotation == null || method.getParameterCount() != 1) continue;
            Class<?> paramType = method.getParameterTypes()[0];
            if (!Event.class.isAssignableFrom(paramType)) continue;
            method.setAccessible(true);
            List<Listener> list = listeners.computeIfAbsent(paramType, k -> new CopyOnWriteArrayList<>());
            boolean exists = false;
            for (Listener l : list) {
                if (l.target == target && l.method.equals(method)) {
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                list.add(new Listener(target, method, annotation.priority()));
                list.sort(Comparator.comparingInt(l -> -l.priority));
            }
        }
    }

    public void unregister(Object target) {
        for (List<Listener> list : listeners.values()) {
            list.removeIf(l -> l.target == target);
        }
    }

    public <T extends Event> T post(T event) {
        List<Listener> list = listeners.get(event.getClass());
        if (list == null || list.isEmpty()) return event;
        for (Listener listener : list) {
            try {
                listener.method.invoke(listener.target, event);
            } catch (Throwable ignored) {
            }
        }
        return event;
    }

    private static final class Listener {
        final Object target;
        final Method method;
        final int priority;

        Listener(Object target, Method method, int priority) {
            this.target = target;
            this.method = method;
            this.priority = priority;
        }
    }
}
