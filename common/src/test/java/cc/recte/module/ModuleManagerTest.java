package cc.recte.module;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ModuleManagerTest {
    private final ModuleManager manager = new ModuleManager();

    @Test
    void rejectsANameThatDiffersOnlyInCase() {
        Zoom zoom = new Zoom();
        manager.register(zoom);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> manager.register(new Named("ZOOM", Category.COSMETICS)));

        assertEquals("Duplicate module ZOOM", error.getMessage());
        assertEquals(Arrays.<Module>asList(zoom), manager.all());
        assertSame(zoom, manager.byName("ZOOM"));
    }

    @Test
    void findsModulesByNameIgnoringCaseAndByClass() {
        Zoom zoom = new Zoom();
        Capes capes = new Capes();
        manager.register(zoom);
        manager.register(capes);

        assertSame(zoom, manager.byName("zOOM"));
        assertNull(manager.byName("Freelook"));
        assertSame(capes, manager.get(Capes.class));
        assertThrows(IllegalArgumentException.class, () -> manager.get(Named.class));
    }

    @Test
    void listsModulesInRegistrationOrderAndByCategory() {
        Capes capes = new Capes();
        Zoom zoom = new Zoom();
        Named wings = new Named("Wings", Category.COSMETICS);
        manager.register(capes);
        manager.register(zoom);
        manager.register(wings);

        assertEquals(Arrays.asList(capes, zoom, wings), manager.all());
        assertEquals(Arrays.<Module>asList(capes, wings), manager.byCategory(Category.COSMETICS));
    }

    private static final class Zoom extends Module {
        Zoom() {
            super("Zoom", "", Category.VISUALS);
        }
    }

    private static final class Capes extends Module {
        Capes() {
            super("Capes", "", Category.COSMETICS);
        }
    }

    private static final class Named extends Module {
        Named(String name, Category category) {
            super(name, "", category);
        }
    }
}
