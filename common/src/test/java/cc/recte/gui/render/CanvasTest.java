package cc.recte.gui.render;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CanvasTest {
    private final List<String> calls = new ArrayList<String>();
    private final Canvas canvas = new Canvas(new Recorder(), new Fonts() {
        @Override
        public float width(FontRole font, String text) {
            return 0f;
        }

        @Override
        public float lineHeight(FontRole font) {
            return 0f;
        }
    });

    @Test
    void clipsFollowTranslationAndScale() {
        canvas.pushTransform();
        canvas.translate(10f, 20f);
        canvas.scale(2f, 3f);
        canvas.pushClip(1f, 1f, 4f, 5f);

        assertEquals("clip 12.0 23.0 8.0 15.0", calls.get(calls.size() - 1));
    }

    @Test
    void refusesToClipInsideARotationUntilItIsPopped() {
        canvas.pushTransform();
        canvas.translate(5f, 5f);
        canvas.rotate(0.5f);
        assertThrows(IllegalStateException.class, () -> canvas.pushClip(0f, 0f, 1f, 1f));

        canvas.popTransform();
        canvas.pushClip(0f, 0f, 1f, 1f);
        assertEquals("clip 0.0 0.0 1.0 1.0", calls.get(calls.size() - 1));
    }

    @Test
    void forwardsRotationToTheRenderer() {
        canvas.rotate(1.25f);

        assertEquals("rotate 1.25", calls.get(calls.size() - 1));
    }

    @Test
    void wrapsWordsAndKeepsLineBreaks() {
        Canvas fiveWide = new Canvas(new Recorder(), new Fonts() {
            @Override
            public float width(FontRole font, String text) {
                return text.length() * 5f;
            }

            @Override
            public float lineHeight(FontRole font) {
                return 10f;
            }
        });

        assertEquals(Arrays.asList("one two", "three"), fiveWide.wrap(FontRole.UI_BODY, "one two three", 40f));
        assertEquals(Arrays.asList("Put a PNG here.", "No images yet"),
                fiveWide.wrap(FontRole.UI_BODY, "Put a PNG here.\nNo images yet", 1000f));
    }

    private final class Recorder implements Renderer {
        @Override
        public void rect(float x, float y, float width, float height, int argb) {
        }

        @Override
        public void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
        }

        @Override
        public void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb) {
        }

        @Override
        public void roundedRect(float x, float y, float width, float height, float radius, int argb) {
        }

        @Override
        public void roundedOutline(float x, float y, float width, float height, float radius, float thickness,
                                   int argb) {
        }

        @Override
        public void circle(float centerX, float centerY, float radius, int argb) {
        }

        @Override
        public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        }

        @Override
        public void texture(Texture texture, float x, float y, float width, float height,
                            float u0, float v0, float u1, float v1, int tintArgb) {
        }

        @Override
        public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        }

        @Override
        public void pushClip(float x, float y, float width, float height) {
            calls.add("clip " + x + " " + y + " " + width + " " + height);
        }

        @Override
        public void popClip() {
        }

        @Override
        public void pushTransform() {
        }

        @Override
        public void translate(float x, float y) {
        }

        @Override
        public void scale(float x, float y) {
        }

        @Override
        public void rotate(float radians) {
            calls.add("rotate " + radians);
        }

        @Override
        public void popTransform() {
        }
    }
}
