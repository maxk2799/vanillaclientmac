package com.vanilla.event;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Simple type-indexed subscriber bus. Modules call subscribe(Class, lambda)
 * in their constructor; EventBus dispatches in registration order and respects
 * cancellation. Thread-safe because ASM-patched hooks can fire from the
 * netty I/O thread as well as the main tick thread.
 */
public final class EventBus {

    private final Map<Class<?>, List<Consumer<?>>> subs = new ConcurrentHashMap<>();

    public <E> void subscribe(Class<E> type, Consumer<E> handler) {
        subs.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>()).add(handler);
    }

    public <E> void unsubscribe(Class<E> type, Consumer<E> handler) {
        List<Consumer<?>> l = subs.get(type);
        if (l != null) l.remove(handler);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public void post(Object event) {
        List<Consumer<?>> l = subs.get(event.getClass());
        if (l == null) return;
        for (Consumer c : l) {
            try {
                c.accept(event);
                if (event instanceof Event ev && ev.isCancelled()) return;
            } catch (Throwable t) {
                System.err.println("[vanilla] handler err on " + event.getClass().getSimpleName() + ": " + t);
            }
        }
    }
}
