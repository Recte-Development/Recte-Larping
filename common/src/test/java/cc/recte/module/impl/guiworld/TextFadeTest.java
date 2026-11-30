package cc.recte.module.impl.guiworld;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TextFadeTest {
    private static final long MS = 1_000_000L;

    @Test
    void onlyNewCharactersEaseIn() {
        TextFade fade = new TextFade();
        fade.update("hello", 0, true);
        fade.update("hello", 500 * MS, true);
        fade.update("help lo", 500 * MS, true);

        assertEquals(1.0, fade.progress(0));
        assertEquals(1.0, fade.progress(2));
        assertEquals(0.0, fade.progress(3));
        assertEquals(0.0, fade.progress(4));
        assertEquals(1.0, fade.progress(5));
        assertEquals(1.0, fade.progress(6));
        assertTrue(fade.isAnimating());
    }

    @Test
    void charactersSettleAfter180Milliseconds() {
        TextFade fade = new TextFade();
        fade.update("", 0, true);
        fade.update("a", 0, true);
        assertEquals(3.0, fade.offset(0), 1.0E-9);
        assertEquals(0x66FFFFFF, fade.fade(0xFFFFFFFF, 0));

        fade.update("a", 90 * MS, true);
        assertTrue(fade.offset(0) > 0 && fade.offset(0) < 3.0);

        fade.update("a", 180 * MS, true);
        assertEquals(0.0, fade.offset(0), 1.0E-9);
        assertFalse(fade.isAnimating());
    }

    @Test
    void zeroAlphaColorsCountAsOpaque() {
        TextFade fade = new TextFade();
        fade.update("x", 0, false);

        assertEquals(0xFFE0E0E0, fade.fade(0x00E0E0E0, 0));
    }

    @Test
    void turnedOffEverythingShowsSettled() {
        TextFade fade = new TextFade();
        fade.update("", 0, true);
        fade.update("abc", 0, true);
        fade.update("abcd", 10 * MS, false);

        assertFalse(fade.isAnimating());
        assertEquals(1.0, fade.progress(3));
    }

    @Test
    void surrogatePairsKeepTheirTimes() {
        TextFade fade = new TextFade();
        String face = new String(Character.toChars(0x1F600));
        fade.update(face, 0, false);
        fade.update(face + "b", 50 * MS, true);

        assertEquals(1.0, fade.progress(0));
        assertEquals(1.0, fade.progress(1));
        assertEquals(0.0, fade.progress(2));
    }
}
