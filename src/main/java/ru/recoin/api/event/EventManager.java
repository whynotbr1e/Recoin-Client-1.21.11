package ru.recoin.api.event;

import net.minecraft.text.Text;
import ru.recoin.implement.events.player.BoundingBoxControlEvent;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.events.Event;
import ru.recoin.api.event.events.EventStoppable;
import ru.recoin.common.util.logger.LoggerUtil;
import ru.recoin.api.system.logger.implement.MinecraftLogger;
import ru.recoin.api.feature.module.exception.ModuleException;

import java.lang.invoke.CallSite;
import java.lang.invoke.LambdaMetafactory;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class EventManager {
    private static final Map<Class<? extends Event>, List<MethodData>> REGISTRY_MAP = new HashMap<>();
    private record Subscribers(Map<Class<? extends Event>, MethodData[]> byClass, MethodData[] boundingBox) {}
    private static volatile Subscribers subscribers = new Subscribers(new HashMap<>(), null);
    private static final MinecraftLogger MINECRAFT_LOGGER = new MinecraftLogger();
    private static final ClassValue<Map<Method, MethodHandle>> INVOKER_FACTORIES = new ClassValue<>() {
        @Override
        protected Map<Method, MethodHandle> computeValue(Class<?> owner) {
            return new HashMap<>();
        }
    };
    private static final ClassValue<List<Method>> HANDLERS = new ClassValue<>() {
        @Override
        protected List<Method> computeValue(Class<?> type) {
            return findHandlerCandidates(type);
        }
    };

    public EventManager() {}

    public static boolean hasSubscribers(Class<? extends Event> eventClass) {
        Subscribers current = subscribers;
        return eventClass == BoundingBoxControlEvent.class
                ? current.boundingBox != null : current.byClass.containsKey(eventClass);
    }

    private static synchronized void updateCache() {
        Map<Class<? extends Event>, MethodData[]> newCache = new HashMap<>();
        for (Map.Entry<Class<? extends Event>, List<MethodData>> entry : REGISTRY_MAP.entrySet()) {
            List<MethodData> list = entry.getValue();
            if (list != null && !list.isEmpty()) {
                newCache.put(entry.getKey(), list.toArray(new MethodData[0]));
            }
        }
        subscribers = new Subscribers(newCache, newCache.get(BoundingBoxControlEvent.class));
    }

    private static List<Method> findHandlerCandidates(Class<?> type) {
        List<Method> methods = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Class<?> current = type; current != null && current != Object.class
                && (current == type || !current.getName().startsWith("ru.recoin.api.")); current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (seen.add(method.getName() + java.util.Arrays.toString(method.getParameterTypes()))) methods.add(method);
            }
        }
        methods.removeIf(EventManager::isMethodBad);
        return List.copyOf(methods);
    }

    public void register(Object object) {
        registerHandlers(object, null);
    }

    public void register(Object object, Class<? extends Event> eventClass) {
        if (eventClass != null) registerHandlers(object, eventClass);
    }

    private static synchronized void registerHandlers(Object object, Class<? extends Event> filter) {
        for (Method method : HANDLERS.get(object.getClass())) {
            if (filter == null || method.getParameterTypes()[0] == filter) register(method, object);
        }
        updateCache();
    }

    public void unregister(Object object) {
        unregisterHandlers(object, null);
    }

    public void unregister(Object object, Class<? extends Event> eventClass) {
        if (eventClass != null) unregisterHandlers(object, eventClass);
    }

    private static synchronized void unregisterHandlers(Object object, Class<? extends Event> filter) {
        for (var entry : REGISTRY_MAP.entrySet()) {
            if (filter == null || entry.getKey() == filter) {
                entry.getValue().removeIf(data -> data.source().equals(object));
            }
        }
        cleanMap(true);
    }

    @FunctionalInterface
    public interface EventInvoker {
        void invoke(Event event) throws Throwable;
    }

    private static void register(Method method, Object object) {
        Class<? extends Event> indexClass = (Class<? extends Event>) method.getParameterTypes()[0];
        List<MethodData> listeners = REGISTRY_MAP.computeIfAbsent(indexClass, ignored -> new ArrayList<>());
        for (MethodData existing : listeners) {
            if (existing.source() == object && existing.target().equals(method)) return;
        }
        EventInvoker invoker;
        try {
            invoker = generatedInvoker(method, object);
        } catch (Throwable generated) {
            try {
                if (!method.isAccessible()) {
                    method.setAccessible(true);
                }
                MethodHandle raw = MethodHandles.lookup().unreflect(method).bindTo(object);
                MethodHandle adapted = raw.asType(MethodType.methodType(void.class, Event.class));
                invoker = adapted::invokeExact;
            } catch (Throwable t) {
                invoker = (Event e) -> method.invoke(object, e);
            }
        }

        final MethodData data = new MethodData(object, method, invoker, method.getAnnotation(EventHandler.class).value());

        int insertion = listeners.size();
        while (insertion > 0 && listeners.get(insertion - 1).priority() > data.priority()) insertion--;
        listeners.add(insertion, data);
    }

    private static EventInvoker generatedInvoker(Method method, Object object) throws Throwable {
        Class<?> owner = method.getDeclaringClass();
        Map<Method, MethodHandle> factories = INVOKER_FACTORIES.get(owner);
        MethodHandle factory = factories.get(method);
        if (factory == null) {
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(owner, MethodHandles.lookup());
            MethodHandle target = lookup.unreflect(method);
            CallSite site = LambdaMetafactory.metafactory(lookup, "invoke",
                    Modifier.isStatic(method.getModifiers()) ? MethodType.methodType(EventInvoker.class)
                            : MethodType.methodType(EventInvoker.class, owner),
                    MethodType.methodType(void.class, Event.class),
                    target,
                    MethodType.methodType(void.class, method.getParameterTypes()[0]));
            factory = site.getTarget();
            factories.put(method, factory);
        }
        return Modifier.isStatic(method.getModifiers()) ? (EventInvoker) factory.invoke() : (EventInvoker) factory.invoke(object);
    }

    public void removeEntry(Class<? extends Event> indexClass) {
        synchronized (EventManager.class) {
            REGISTRY_MAP.remove(indexClass);
            updateCache();
        }
    }

    public static synchronized void cleanMap(boolean onlyEmptyEntries) {
        if (onlyEmptyEntries) REGISTRY_MAP.values().removeIf(List::isEmpty);
        else REGISTRY_MAP.clear();
        updateCache();
    }

    private static boolean isMethodBad(Method method) {
        return method.getParameterCount() != 1 || !method.isAnnotationPresent(EventHandler.class);
    }

    public static Event callEvent(final Event event) {
        if (ru.recoin.common.util.bot.BotSessions.dispatch(event)) return event;
        Subscribers current = subscribers;
        MethodData[] listeners = event.getClass() == BoundingBoxControlEvent.class
                ? current.boundingBox : current.byClass.get(event.getClass());

        if (listeners != null) {
            boolean stoppable = event instanceof EventStoppable;
            for (int i = 0; i < listeners.length; i++) {
                MethodData data = listeners[i];
                try {
                    data.invoker().invoke(event);
                } catch (InvocationTargetException e) {
                    handleInvocationException(data, event, e.getCause());
                } catch (Throwable t) {
                    handleInvocationException(data, event, t);
                }

                if (stoppable && ((EventStoppable) event).isStopped()) {
                    break;
                }
            }
        }

        return event;
    }

    private static void handleInvocationException(MethodData data, Event argument, Throwable cause) {
        if (cause instanceof ModuleException moduleException) {
            MINECRAFT_LOGGER.minecraftLog(Text.literal("[" + moduleException.getModuleName() + "] " + Formatting.RED + moduleException.getMessage()));
        } else {
            LoggerUtil.error("Exception occurred within invoked method: " + data.target().getName() + ", Argument: " + argument, cause);
        }
    }

    private record MethodData(Object source, Method target, EventInvoker invoker, byte priority) {}
}
