package cc.recte.platform;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ServicesTest {
    @Test
    void findsTheImplementationNamedInMetaInfServices() {
        Greeter greeter = Services.get(Greeter.class);
        assertEquals("hello", greeter.greet());
        assertSame(greeter, Services.get(Greeter.class));
    }

    @Test
    void failsForAnInterfaceThisVersionDoesNotImplement() {
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> Services.get(Missing.class));
        assertEquals("This version has no implementation of " + Missing.class.getName(), error.getMessage());
    }

    public interface Greeter {
        String greet();
    }

    public static final class EnglishGreeter implements Greeter {
        @Override
        public String greet() {
            return "hello";
        }
    }

    interface Missing {
    }
}
