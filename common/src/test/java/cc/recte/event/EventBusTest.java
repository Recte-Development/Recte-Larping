package cc.recte.event;

import cc.recte.platform.Keys;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EventBusTest {
    private final EventBus bus = new EventBus();

    @Test
    void deliversToListenersOfTheEventClassInSubscriptionOrder() {
        List<String> received = new ArrayList<String>();
        bus.subscribe(KeyEvent.class, event -> received.add("first " + Keys.name(event.key())));
        bus.subscribe(KeyEvent.class, event -> received.add("second " + Keys.name(event.key())));
        bus.subscribe(TickEvent.class, event -> received.add("tick"));

        bus.post(new KeyEvent(Keys.A, true));

        assertEquals(Arrays.asList("first A", "second A"), received);
    }

    @Test
    void stopsDeliveringAfterUnsubscribe() {
        AtomicInteger ticks = new AtomicInteger();
        Consumer<TickEvent> listener = event -> ticks.incrementAndGet();
        bus.subscribe(TickEvent.class, listener);

        bus.post(new TickEvent());
        bus.unsubscribe(TickEvent.class, listener);
        bus.post(new TickEvent());

        assertEquals(1, ticks.get());
    }

    @Test
    void aListenerMayUnsubscribeItselfDuringDelivery() {
        List<String> received = new ArrayList<String>();
        bus.subscribe(TickEvent.class, new Consumer<TickEvent>() {
            @Override
            public void accept(TickEvent event) {
                received.add("once");
                bus.unsubscribe(TickEvent.class, this);
            }
        });
        bus.subscribe(TickEvent.class, event -> received.add("always"));

        bus.post(new TickEvent());
        bus.post(new TickEvent());

        assertEquals(Arrays.asList("once", "always", "always"), received);
    }

    @Test
    void listenerExceptionsReachThePoster() {
        IllegalStateException failure = new IllegalStateException("listener failed");
        bus.subscribe(TickEvent.class, event -> {
            throw failure;
        });

        assertSame(failure, assertThrows(IllegalStateException.class, () -> bus.post(new TickEvent())));
    }
}
