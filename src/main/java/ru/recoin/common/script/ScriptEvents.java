package ru.recoin.common.script;

import hex.script.api.EventHandler;
import hex.script.api.ScriptEvent;
import hex.script.api.event.Event;
import hex.script.api.event.EventListener;
import ru.recoin.api.event.events.callables.EventCancellable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ScriptEvents {
    private static final String[] NAMES = {
            "attack", "chatReceive", "clickSlot", "death", "destroyBlock", "entityVelocity", "gameTick", "hotbarSelect", "input",
            "interactItem", "joinWorld", "jump", "key", "keyRelease", "motion", "mouse", "move", "newBlock", "packetReceive",
            "packetSend", "placeBlock", "postUpdate", "render3d", "sendMessage", "slotChange", "tick", "toggleModule", "update",
            "useItem", "useTotem"
    };

    private final Map<String, List<Named>> named = new ConcurrentHashMap<>();
    private final Map<Class<?>, List<Typed>> typed = new ConcurrentHashMap<>();
    private final ThreadLocal<Frames> frames = ThreadLocal.withInitial(Frames::new);

    boolean subscribe(Object owner, String name, EventHandler handler) {
        if (owner == null || handler == null || !known(name)) return false;
        named.computeIfAbsent(name, ignored -> new CopyOnWriteArrayList<>()).add(new Named(owner, handler));
        return true;
    }

    boolean subscribe(Object owner, Class<?> type, EventListener<?> listener) {
        if (owner == null || type == null || listener == null) return false;
        typed.computeIfAbsent(type, ignored -> new CopyOnWriteArrayList<>()).add(new Typed(owner, listener));
        return true;
    }

    void unsubscribe(Object owner, String name) {
        List<Named> list = named.get(name);
        if (list != null) list.removeIf(entry -> entry.owner == owner);
    }

    void unsubscribeAll(Object owner) {
        for (List<Named> list : named.values()) list.removeIf(entry -> entry.owner == owner);
        for (List<Typed> list : typed.values()) list.removeIf(entry -> entry.owner == owner);
    }

    String[] names() {
        return NAMES.clone();
    }

    boolean known(String name) {
        for (String value : NAMES) {
            if (value.equals(name)) return true;
        }
        return false;
    }

    public boolean listening(String name) {
        List<Named> list = named.get(name);
        return list != null && !list.isEmpty();
    }

    public boolean listening(Class<?> type) {
        List<Typed> list = typed.get(type);
        return list != null && !list.isEmpty();
    }

    public boolean fire(String name, Object payload, boolean cancellable) {
        return fire(name, null, payload, cancellable);
    }

    public boolean fire(String name, EventCancellable source, Object payload, boolean cancellable) {
        List<Named> list = named.get(name);
        if (list == null || list.isEmpty()) return false;
        Frames stack = frames.get();
        Frame frame = stack.push();
        try {
            frame.source = source;
            frame.event.set(name, payload, cancellable, frame.cancel, frame.cancelled);
            for (Named entry : list) {
                ScriptJar previous = ScriptContext.enter(entry.owner);
                try {
                    entry.handler.handle(frame.event);
                } catch (Throwable e) {
                    ScriptRuntime.INSTANCE.crash(entry.owner, e);
                    return frame.isCancelled();
                } finally {
                    ScriptContext.leave(previous);
                }
            }
            return frame.isCancelled();
        } finally {
            frame.event.clear();
            frame.source = null;
            frame.flag = false;
            stack.pop();
        }
    }

    @SuppressWarnings("unchecked")
    public boolean fire(Event event, boolean cancellable) {
        List<Typed> list = typed.get(event.getClass());
        if (list == null || list.isEmpty()) return false;
        Frames stack = frames.get();
        Frame frame = stack.push();
        try {
            event.bind(cancellable, frame.typedCancel, frame.typedCancelled);
            for (Typed entry : list) {
                ScriptJar previous = ScriptContext.enter(entry.owner);
                try {
                    ((EventListener<Event>) entry.listener).handle(event);
                } catch (Throwable e) {
                    ScriptRuntime.INSTANCE.crash(entry.owner, e);
                    return frame.isCancelled();
                } finally {
                    ScriptContext.leave(previous);
                }
            }
            return frame.isCancelled();
        } finally {
            event.release();
            frame.source = null;
            frame.flag = false;
            stack.pop();
        }
    }

    private record Named(Object owner, EventHandler handler) {
    }

    private record Typed(Object owner, EventListener<?> listener) {
    }

    private static final class Frames {
        private final List<Frame> frames = new ArrayList<>();
        private int depth;

        Frame push() {
            while (frames.size() <= depth) frames.add(new Frame());
            return frames.get(depth++);
        }

        void pop() {
            depth--;
        }
    }

    private static final class Frame {
        final ScriptEvent event = new ScriptEvent();
        final ScriptEvent.CancelOp cancel = this::doCancel;
        final ScriptEvent.CancelledOp cancelled = this::isCancelled;
        final Event.CancelOp typedCancel = this::doCancel;
        final Event.CancelledOp typedCancelled = this::isCancelled;
        EventCancellable source;
        boolean flag;

        boolean isCancelled() {
            return source == null ? flag : source.isCancelled();
        }

        void doCancel() {
            if (source == null) flag = true;
            else source.cancel();
        }
    }
}
