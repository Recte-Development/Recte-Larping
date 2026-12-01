package cc.recte.module.impl.guiworld;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PanelRendererTest {
    private static final Fonts FONTS = new Fonts() {
        @Override
        public float width(FontRole font, String text) {
            return 6f * text.length();
        }

        @Override
        public float lineHeight(FontRole font) {
            return 10f;
        }
    };

    @Test
    void fadesColorsByThePanelsOpacity() {
        Recording target = new Recording();
        PanelRenderer panel = new PanelRenderer(target, FONTS, null, 480, 270, 0.5);
        panel.rect(0, 0, 10, 10, 0xFF102030);
        panel.text(FontRole.UI_BODY, "hi", 0, 0, 0xFFFFFFFF, false);

        assertEquals("rect 0x7F102030", target.calls.get(0));
        assertEquals("text 0x7FFFFFFF", target.calls.get(1));
    }

    @Test
    void boundsFollowTheTransformAndStopAtClips() {
        PanelRenderer panel = new PanelRenderer(new Recording(), FONTS, null, 480, 270, 1.0);
        assertNull(panel.bounds());

        panel.pushTransform();
        panel.translate(100, 50);
        panel.scale(2, 2);
        panel.roundedRect(0, 0, 20, 10, 4, 0xFFFFFFFF);
        panel.popTransform();
        assertArrayEquals(new float[]{100, 50, 140, 70}, panel.bounds(), 1.0E-4f);

        panel.pushClip(0, 0, 50, 300);
        panel.rect(30, 200, 100, 20, 0xFFFFFFFF);
        panel.popClip();
        assertArrayEquals(new float[]{30, 50, 140, 220}, panel.bounds(), 1.0E-4f);
    }

    @Test
    void invisibleAndEmptyDrawsDoNotCount() {
        PanelRenderer panel = new PanelRenderer(new Recording(), FONTS, null, 480, 270, 1.0);
        panel.rect(0, 0, 10, 10, 0x00FFFFFF);
        panel.rect(5, 5, 0, 10, 0xFFFFFFFF);
        panel.pushClip(0, 0, 5, 5);
        panel.rect(20, 20, 5, 5, 0xFFFFFFFF);
        panel.popClip();

        assertNull(panel.bounds());
    }

    @Test
    void aClipperGetsTheNestedClipsAndTheTargetOnlyTheScreen() {
        Recording target = new Recording();
        List<String> clips = new ArrayList<String>();
        PanelRenderer.Clipper clipper = new PanelRenderer.Clipper() {
            @Override
            public void clip(float left, float top, float right, float bottom) {
                clips.add(left + "," + top + "," + right + "," + bottom);
            }

            @Override
            public void unclip() {
                clips.add("none");
            }
        };
        PanelRenderer panel = new PanelRenderer(target, FONTS, clipper, 480, 270, 1.0);
        panel.pushClip(10, 10, 100, 100);
        panel.pushClip(50, 0, 100, 40);
        panel.popClip();
        panel.popClip();

        assertEquals("[10.0,10.0,110.0,110.0, 50.0,10.0,110.0,40.0, 10.0,10.0,110.0,110.0, none]", clips.toString());
        assertEquals("clip 0.0,0.0,480.0,270.0", target.calls.get(0));
        assertEquals("clip 0.0,0.0,480.0,270.0", target.calls.get(1));
    }

    @Test
    void neverBlurs() {
        Recording target = new Recording();
        new PanelRenderer(target, FONTS, null, 480, 270, 1.0).blurBehind(0, 0, 480, 270, 0, 8);

        assertEquals(0, target.calls.size());
    }

    private static final class Recording implements Renderer {
        final List<String> calls = new ArrayList<String>();

        private static String hex(int argb) {
            return String.format("0x%08X", argb);
        }

        @Override
        public void rect(float x, float y, float width, float height, int argb) {
            calls.add("rect " + hex(argb));
        }

        @Override
        public void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
            calls.add("vertical " + hex(topArgb) + " " + hex(bottomArgb));
        }

        @Override
        public void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb) {
            calls.add("horizontal " + hex(leftArgb) + " " + hex(rightArgb));
        }

        @Override
        public void roundedRect(float x, float y, float width, float height, float radius, int argb) {
            calls.add("rounded " + hex(argb));
        }

        @Override
        public void roundedOutline(float x, float y, float width, float height, float radius, float thickness,
                                   int argb) {
            calls.add("outline " + hex(argb));
        }

        @Override
        public void circle(float centerX, float centerY, float radius, int argb) {
            calls.add("circle " + hex(argb));
        }

        @Override
        public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
            calls.add("texture " + hex(tintArgb));
        }

        @Override
        public void texture(Texture texture, float x, float y, float width, float height, float u0, float v0,
                            float u1, float v1, int tintArgb) {
            calls.add("texture " + hex(tintArgb));
        }

        @Override
        public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
            calls.add("text " + hex(argb));
        }

        @Override
        public void pushClip(float x, float y, float width, float height) {
            calls.add("clip " + x + "," + y + "," + (x + width) + "," + (y + height));
        }

        @Override
        public void popClip() {
            calls.add("unclip");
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
        }

        @Override
        public void popTransform() {
        }
    }
}
