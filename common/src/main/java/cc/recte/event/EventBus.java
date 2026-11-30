package cc.recte.event;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Delivers each posted event to the listeners subscribed to its exact class, in subscription order, on the posting
 * thread. Listener exceptions propagate to the caller of {@link #post}.
 */
public final class EventBus {
    // Copy-on-write lists, so a listener may subscribe or unsubscribe while an event is being delivered.
    private final Map<Class<?>, List<Subscription<?>>> subscriptions = new HashMap<Class<?>, List<Subscription<?>>>();

    public <E> void subscribe(Class<E> type, Consumer<? super E> listener) {
        subscriptions.computeIfAbsent(type, key -> new CopyOnWriteArrayList<Subscription<?>>())
                .add(new Subscription<E>(type, listener));
    }

    /** Removes every subscription of the listener to that type. */
    public void unsubscribe(Class<?> type, Consumer<?> listener) {
        List<Subscription<?>> list = subscriptions.get(type);
        if (list != null) {
            list.removeIf(subscription -> subscription.listener == listener);
        }
    }

    public void post(Object event) {
        List<Subscription<?>> list = subscriptions.get(event.getClass());
        if (list == null) {
            return;
        }
        for (Subscription<?> subscription : list) {
            subscription.deliver(event);
        }
    }

    private static final class Subscription<E> {
        private final Class<E> type;
        private final Consumer<? super E> listener;

        Subscription(Class<E> type, Consumer<? super E> listener) {
            this.type = type;
            this.listener = listener;
        }

        void deliver(Object event) {
            listener.accept(type.cast(event));
        }
    }
}
