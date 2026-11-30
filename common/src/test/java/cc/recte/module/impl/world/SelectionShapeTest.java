package cc.recte.module.impl.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class SelectionShapeTest {
    @Test
    void storesEdgesAndBoxesRelativeToTheBoxBounds() {
        SelectionShape.Builder builder = new SelectionShape.Builder();
        builder.edge(0, 0, 0, 1, 0, 0);
        builder.edge(0, 0.5, 0, 0, 0.5, 1);
        builder.box(0, 0, 0, 1, 0.5, 1);

        SelectionShape slab = builder.build();

        assertNotNull(slab);
        assertArrayEquals(new double[]{0, 0, 0, 1, 0.5, 1}, slab.bounds(), 1e-9);
        assertArrayEquals(new double[]{0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 1, 1}, slab.edges(), 1e-9);
        assertArrayEquals(new double[]{0, 0, 0, 1, 1, 1}, slab.boxes(), 1e-9);
    }

    @Test
    void boundsCoverEveryBox() {
        SelectionShape.Builder builder = new SelectionShape.Builder();
        builder.edge(0, 0, 0, 1, 0, 0);
        builder.box(0, 0, 0, 1, 0.5, 1);
        builder.box(0, 0.5, 0.5, 1, 1, 1);

        assertArrayEquals(new double[]{0, 0, 0, 1, 1, 1}, builder.build().bounds(), 1e-9);
    }

    @Test
    void flatAxisSitsInTheMiddle() {
        SelectionShape.Builder builder = new SelectionShape.Builder();
        builder.edge(0, 0.25, 0, 1, 0.25, 0);
        builder.box(0, 0.25, 0, 1, 0.25, 1);

        assertEquals(0.5, builder.build().edges()[1], 1e-9);
    }

    @Test
    void rejectsEmptyShapes() {
        assertNull(new SelectionShape.Builder().build());
    }

    @Test
    void rejectsShapesPastTheEdgeLimit() {
        SelectionShape.Builder builder = new SelectionShape.Builder();
        for (int i = 0; i <= SelectionShape.MAX_EDGES; i++) {
            builder.edge(0, 0, 0, 1, 0, 0);
        }

        assertNull(builder.build());
    }

    @Test
    void rejectsShapesPastTheBoxLimit() {
        SelectionShape.Builder builder = new SelectionShape.Builder();
        builder.edge(0, 0, 0, 1, 0, 0);
        for (int i = 0; i <= SelectionShape.MAX_BOXES; i++) {
            builder.box(0, 0, 0, 1, 1, 1);
        }

        assertNull(builder.build());
    }

    @Test
    void singleBoxHasTwelveEdgesOverItsBounds() {
        SelectionShape box = SelectionShape.box(2, 3, 4, 3, 4, 5);

        assertArrayEquals(new double[]{2, 3, 4, 3, 4, 5}, box.bounds(), 1e-9);
        assertEquals(12 * 6, box.edges().length);
        assertArrayEquals(new double[]{0, 0, 0, 1, 1, 1}, box.boxes(), 1e-9);
    }
}
