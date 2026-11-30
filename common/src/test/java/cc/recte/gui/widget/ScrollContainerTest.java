package cc.recte.gui.widget;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScrollContainerTest {
    @ParameterizedTest(name = "offset {0}, view {1}, content {2} -> {3}")
    @CsvSource({
            "50, 100, 300, 50",
            "-20, 100, 300, 0",
            "250, 100, 300, 200",
            "40, 100, 80, 0",
            "40, 100, 100, 0",
            "0, 0, 0, 0",
    })
    void keepsTheOffsetWithinTheContent(float offset, float view, float content, float expected) {
        assertEquals(expected, ScrollContainer.clamp(offset, view, content), 0f);
    }

    @Test
    void scrollsOneStepPerNotchOnlyUnderThePointer() {
        ScrollContainer scroll = new ScrollContainer(27);
        scroll.setBounds(10, 20, 100, 100);
        scroll.setContentHeight(400);

        assertTrue(scroll.mouseScrolled(50, 50, -2f));
        assertEquals(54f, scroll.target(), 0f);
        assertTrue(scroll.mouseScrolled(50, 50, 1f));
        assertEquals(27f, scroll.target(), 0f);
        assertFalse(scroll.mouseScrolled(5, 50, -1f));
        assertEquals(27f, scroll.target(), 0f);
    }

    @Test
    void stopsAtEitherEnd() {
        ScrollContainer scroll = new ScrollContainer(27);
        scroll.setBounds(0, 0, 100, 100);
        scroll.setContentHeight(150);

        scroll.mouseScrolled(10, 10, -10f);
        assertEquals(50f, scroll.target(), 0f);
        scroll.mouseScrolled(10, 10, 10f);
        assertEquals(0f, scroll.target(), 0f);
    }

    @Test
    void shrinkingContentPullsTheOffsetBack() {
        ScrollContainer scroll = new ScrollContainer(27);
        scroll.setBounds(0, 0, 100, 100);
        scroll.setContentHeight(500);
        scroll.scrollTo(400);

        scroll.setContentHeight(160);

        assertEquals(60f, scroll.target(), 0f);
    }
}
