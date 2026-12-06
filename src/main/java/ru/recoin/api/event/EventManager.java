package ru.recoin.api.event;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import ru.recoin.api.event.events.Event;
import ru.recoin.api.event.events.EventStoppable;
import ru.recoin.api.event.types.Priority;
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
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

public final class EventManager {
    private static final Map<Class<? extends Event>, List<MethodData>> REGISTRY_MAP = new HashMap<>();
    private static volatile Map<Class<? extends Event>, MethodData[]> CACHE_MAP = new HashMap<>();
    private static final MinecraftLogger MINECRAFT_LOGGER = new MinecraftLogger();
    private static final Map<Method, MethodHandle> INVOKER_FACTORIES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final ClassValue<List<Method>> HANDLERS = new ClassValue<>() {
        @Override
        protected List<Method> computeValue(Class<?> type) {
            return findHandlerCandidates(type);
        }
    };

    public EventManager() {}

    public static boolean hasSubscribers(Class<? extends Event> eventClass) {
        return CACHE_MAP.containsKey(eventClass);
    }

    private static synchronized void updateCache() {
        Map<Class<? extends Event>, MethodData[]> newCache = new HashMap<>();
        for (Map.Entry<Class<? extends Event>, List<MethodData>> entry : REGISTRY_MAP.entrySet()) {
            List<MethodData> list = entry.getValue();
            if (list != null && !list.isEmpty()) {
                newCache.put(entry.getKey(), list.toArray(new MethodData[0]));
            }
        }
        CACHE_MAP = newCache;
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

    public synchronized void register(Object object) {
        for (final Method method : HANDLERS.get(object.getClass())) {
            register(method, object);
        }
        updateCache();
    }

    public synchronized void register(Object object, Class<? extends Event> eventClass) {
        for (final Method method : HANDLERS.get(object.getClass())) {
            if (isMethodBad(method, eventClass)) {
                continue;
            }

            register(method, object);
        }
        updateCache();
    }

    public synchronized void unregister(Object object) {
        for (final List<MethodData> dataList : REGISTRY_MAP.values()) {
            for (final MethodData data : dataList) {
                if (data.source().equals(object)) {
                    dataList.remove(data);
                }
            }
        }

        cleanMap(true);
    }

    public synchronized void unregister(Object object, Class<? extends Event> eventClass) {
        if (REGISTRY_MAP.containsKey(eventClass)) {
            for (final MethodData data : REGISTRY_MAP.get(eventClass)) {
                if (data.source().equals(object)) {
                    REGISTRY_MAP.get(eventClass).remove(data);
                }
            }

            cleanMap(true);
        }
    }

    @FunctionalInterface
    public interface EventInvoker {
        void invoke(Event event) throws Throwable;
    }

    private void register(Method method, Object object) {
        Class<? extends Event> indexClass = (Class<? extends Event>) method.getParameterTypes()[0];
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

        if (REGISTRY_MAP.containsKey(indexClass)) {
            if (!REGISTRY_MAP.get(indexClass).contains(data)) {
                REGISTRY_MAP.get(indexClass).add(data);
                sortListValue(indexClass);
            }
        } else {
            REGISTRY_MAP.put(indexClass, new CopyOnWriteArrayList<MethodData>() {
                private static final long serialVersionUID = 666L;
                {
                    add(data);
                }
            });
        }
    }

    private static EventInvoker generatedInvoker(Method method, Object object) throws Throwable {
        MethodHandle factory = INVOKER_FACTORIES.get(method);
        if (factory == null) {
            Class<?> owner = method.getDeclaringClass();
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(owner, MethodHandles.lookup());
            MethodHandle target = lookup.unreflect(method);
            CallSite site = LambdaMetafactory.metafactory(lookup, "invoke",
                    Modifier.isStatic(method.getModifiers()) ? MethodType.methodType(EventInvoker.class)
                            : MethodType.methodType(EventInvoker.class, owner),
                    MethodType.methodType(void.class, Event.class),
                    target,
                    MethodType.methodType(void.class, method.getParameterTypes()[0]));
            factory = site.getTarget();
            INVOKER_FACTORIES.put(method, factory);
        }
        return Modifier.isStatic(method.getModifiers()) ? (EventInvoker) factory.invoke() : (EventInvoker) factory.invoke(object);
    }

    public synchronized void removeEntry(Class<? extends Event> indexClass) {
        Iterator<Map.Entry<Class<? extends Event>, List<MethodData>>> mapIterator = REGISTRY_MAP.entrySet().iterator();

        while (mapIterator.hasNext()) {
            if (mapIterator.next().getKey().equals(indexClass)) {
                mapIterator.remove();
                break;
            }
        }
        updateCache();
    }

    public static synchronized void cleanMap(boolean onlyEmptyEntries) {
        Iterator<Map.Entry<Class<? extends Event>, List<MethodData>>> mapIterator = REGISTRY_MAP.entrySet().iterator();

        while (mapIterator.hasNext()) {
            if (!onlyEmptyEntries || mapIterator.next().getValue().isEmpty()) {
                mapIterator.remove();
            }
        }
        updateCache();
    }

    private static void sortListValue(Class<? extends Event> indexClass) {
        List<MethodData> sortedList = new CopyOnWriteArrayList<MethodData>();

        for (final byte priority : Priority.VALUE_ARRAY) {
            for (final MethodData data : REGISTRY_MAP.get(indexClass)) {
                if (data.priority() == priority) {
                    sortedList.add(data);
                }
            }
        }

        REGISTRY_MAP.put(indexClass, sortedList);
    }

    private static boolean isMethodBad(Method method) {
        return method.getParameterCount() != 1 || !method.isAnnotationPresent(EventHandler.class);
    }

    private static boolean isMethodBad(Method method, Class<? extends Event> eventClass) {
        return isMethodBad(method) || !method.getParameterTypes()[0].equals(eventClass);
    }

    public static Event callEvent(final Event event) {
        if (ru.recoin.implement.features.modules.misc.Unhook.isHidden()) return event;
        if (ru.recoin.common.util.bot.BotSessions.dispatch(event)) return event;
        MethodData[] listeners = CACHE_MAP.get(event.getClass());

        if (listeners != null) {
            boolean stoppable = event instanceof EventStoppable;
            for (int i = 0; i < listeners.length; i++) {
                MethodData data = listeners[i];
                if (ru.recoin.implement.features.modules.misc.Unhook.isHidden()) break;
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
