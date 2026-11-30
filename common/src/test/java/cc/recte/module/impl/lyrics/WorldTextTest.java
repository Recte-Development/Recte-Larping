package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldTextTest {
    private static final int WHITE = 0xFFFFFFFF;

    @Test
    void newLinesAlternateSidesAheadOfTheCamera() {
        LyricTrail trail = new LyricTrail();
        LyricsFrame camera = camera();

        trail.show(Collections.singletonList("first"), 0);
        LyricTrail.Frame first = only(trail.frames(camera, 1, 0.65, 0.05, text -> 100));
        trail.show(Collections.singletonList("second"), 1);
        List<LyricTrail.Frame> both = trail.frames(camera, 1, 0.65, 0.05, text -> 100);

        assertTrue(first.x > 0, "x " + first.x);
        assertEquals(-8, first.z, 1e-9);
        assertEquals(2, both.size());
        assertEquals("first", both.get(0).text);
        assertTrue(both.get(1).x < 0, "x " + both.get(1).x);
    }

    @Test
    void aWallAheadBringsTheNextLineCloser() {
        LyricTrail trail = new LyricTrail();
        trail.setMaxDistance(2);

        trail.show(Collections.singletonList("close"), 0);

        assertEquals(-2, only(trail.frames(camera(), 1, 0.65, 0.05, text -> 100)).z, 1e-9);
    }

    @Test
    void eachLetterGetsAShadowAndTheGlowAddsHaloCopies() {
        WorldText text = new WorldText();
        List<LyricTrail.Frame> frames = Collections.singletonList(ahead("abc", 1, 1));

        TextMesh plain = text.layout(frames, camera(), WorldText.Motion.FADE, WHITE, 0, 0.75, 0, false, true);
        assertEquals(6 * 4, plain.buffer(TextMesh.Layer.TEXT).vertexCount());
        assertEquals(0, plain.buffer(TextMesh.Layer.GLOW).vertexCount());
        assertTrue(plain.throughWalls());

        TextMesh glowing = text.layout(frames, camera(), WorldText.Motion.FADE, WHITE, 0, 0.75, 0, true, false);
        assertEquals(3 * 16 * 4, glowing.buffer(TextMesh.Layer.GLOW).vertexCount());
    }

    @Test
    void poppingLettersStartInvisibleAndEndOpaque() {
        WorldText text = new WorldText();

        TextMesh entering = text.layout(Collections.singletonList(ahead("abc", 1, 0)), camera(), WorldText.Motion.POP,
                WHITE, 0, 0.75, 0, false, true);
        assertTrue(entering.isEmpty());

        TextMesh sung = text.layout(Collections.singletonList(ahead("abc", 1, 5)), camera(), WorldText.Motion.POP,
                WHITE, 0, 0.75, 0, false, true);
        TextMesh.Buffer quads = sung.buffer(TextMesh.Layer.TEXT);
        assertEquals(WHITE, quads.color(quads.vertexCount() - 1));
    }

    @Test
    void fadingLinesTakeTheirOpacityIntoTheTint() {
        TextMesh mesh = new WorldText().layout(Collections.singletonList(ahead("a", 0.5, 1)), camera(),
                WorldText.Motion.FADE, WHITE, 0, 0.75, 0, false, true);

        TextMesh.Buffer quads = mesh.buffer(TextMesh.Layer.TEXT);
        assertEquals(0x7FFFFFFF, quads.color(quads.vertexCount() - 1));
    }

    @Test
    void linesBehindTheCameraAreSkipped() {
        LyricTrail.Frame behind = new LyricTrail.Frame("abc", 0, 0, 8, 1, 1, new Quat(0, 0, 0, 1), 1, 0);

        assertTrue(new WorldText().layout(Collections.singletonList(behind), camera(), WorldText.Motion.FADE, WHITE, 0,
                0.75, 0, false, true).isEmpty());
    }

    /** Looking down -Z with a 70 degree vertical and 16:9 horizontal field of view. */
    private static LyricsFrame camera() {
        LyricsFrame camera = new LyricsFrame();
        camera.tanHalfFovY = Math.tan(Math.toRadians(35));
        camera.tanHalfFovX = camera.tanHalfFovY * 16 / 9;
        return camera;
    }

    private static LyricTrail.Frame ahead(String text, double opacity, double age) {
        return new LyricTrail.Frame(text, 0, 0, -8, 1, opacity, new Quat(0, 0, 0, 1), age, 0);
    }

    private static LyricTrail.Frame only(List<LyricTrail.Frame> frames) {
        assertEquals(1, frames.size());
        return frames.get(0);
    }
}
