package ru.recoin.common.util.bot;

import ru.recoin.api.event.EventHandler;
import ru.recoin.api.event.events.Event;
import ru.recoin.api.event.events.EventStoppable;
import ru.recoin.common.util.logger.LoggerUtil;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

final class BotEventBus {
    private final List<Object> listeners = new CopyOnWriteArrayList<>();
    private final Map<Class<?>, List<Handler>> cache = new ConcurrentHashMap<>();

    void register(Object listener) {
        if (!listeners.contains(listener)) listeners.add(listener);
        cache.clear();
    }

    void unregister(Object listener) {
        listeners.remove(listener);
        cache.clear();
    }

    void dispatch(Event event) {
        List<Handler> handlers = cache.computeIfAbsent(event.getClass(), this::resolve);
        boolean stoppable = event instanceof EventStoppable;
        for (Handler handler : handlers) {
            try {
                handler.method().invoke(handler.target(), event);
            } catch (InvocationTargetException error) {
                LoggerUtil.error("[Bots] " + handler.method().getName() + " failed on " + event, error.getCause());
            } catch (Throwable error) {
                LoggerUtil.error("[Bots] " + handler.method().getName() + " failed on " + event, error);
            }
            if (stoppable && ((EventStoppable) event).isStopped()) break;
        }
    }

    private List<Handler> resolve(Class<?> type) {
        List<Handler> handlers = new ArrayList<>();
        for (Object listener : listeners) {
            for (Method method : listener.getClass().getDeclaredMethods()) {
                EventHandler annotation = method.getAnnotation(EventHandler.class);
                if (annotation == null || method.getParameterCount() != 1 || method.getParameterTypes()[0] != type) continue;
                method.setAccessible(true);
                handlers.add(new Handler(listener, method, annotation.value()));
            }
        }
        handlers.sort(Comparator.comparingInt(Handler::priority));
        return handlers;
    }

    private record Handler(Object target, Method method, byte priority) {
    }
}
