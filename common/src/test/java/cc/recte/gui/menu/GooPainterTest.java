package cc.recte.gui.menu;

import cc.recte.font.FontAtlas;
import cc.recte.gui.render.Canvas;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GooPainterTest {
    private static final FontRole FONT = FontRole.MENU_PRIMARY;
    private static final float UNIT = FONT.size() / 8f;
    private static final String LABEL = "Singleplayer";

    private final List<Goo> drawn = new ArrayList<Goo>();
    private int glowDraws;
    private int creates;

    @Test
    void keyboardFocusAloneDrawsTheGooWithNoDroplet() {
        GooPainter painter = painter(true);
        GooState state = new GooState();
        state.update(1L, false, false, -1f, -1f, 100f, 100f, 180f, 118f, false, Double.POSITIVE_INFINITY, UNIT);

        painter.paint(canvas(), FONT, LABEL, 100f, 100f, UNIT, state, 1f, 0f, -1f, -1f);

        assertEquals(1, drawn.size());
        Goo goo = drawn.get(0);
        assertEquals(1f, goo.focus, 0f);
        assertEquals(0f, goo.near, 0f);
        assertEquals(0f, goo.strength, 0f);
        assertEquals(100f + GooField.ORIGIN_UNITS * UNIT, goo.left, 1e-4f);
        assertEquals(0f, goo.texelLeft, 0f);
        assertEquals(goo.field.width(), goo.texelRight, 1e-3f);
    }

    @Test
    void drawsNothingWithoutThePointerOrFocus() {
        GooPainter painter = painter(true);

        painter.paint(canvas(), FONT, LABEL, 100f, 100f, UNIT, new GooState(), 0f, 0f, -1f, -1f);

        assertEquals(0, drawn.size());
        assertEquals(0, glowDraws);
    }

    @Test
    void theQuadReachesPastTheDropletBeyondTheField() {
        GooPainter painter = painter(true);
        GooState state = new GooState();
        // The pointer far right of the label, but still the nearest label's droplet at full strength.
        float pointerX = 100f + 60f * UNIT;
        state.update(1L, true, false, pointerX, 105f, 100f, 100f, pointerX + 1f, 118f, true, Double.POSITIVE_INFINITY,
                UNIT);

        painter.paint(canvas(), FONT, LABEL, 100f, 100f, UNIT, state, 0f, 0f, pointerX, 105f);

        Goo goo = drawn.get(0);
        assertEquals(1f, goo.strength, 1e-6f);
        assertEquals(pointerX + (4.6f + 5f + 5.2f) * UNIT, goo.right, 1e-3f);
        assertTrue(goo.texelRight > goo.field.width());
    }

    @Test
    void whereTheShaderCannotDrawTheLettersNearThePointerGlow() {
        GooPainter painter = painter(false);
        GooState state = new GooState();
        state.update(1L, true, false, 105f, 105f, 100f, 100f, 180f, 118f, true, Double.POSITIVE_INFINITY, UNIT);

        painter.paint(canvas(), FONT, LABEL, 100f, 100f, UNIT, state, 0f, 0f, 105f, 105f);
        int firstFrame = glowDraws;
        painter.paint(canvas(), FONT, LABEL, 100f, 100f, UNIT, state, 0f, 0f, 105f, 105f);

        assertTrue(firstFrame > 0 && firstFrame < LABEL.length());
        assertEquals(2 * firstFrame, glowDraws);
        assertEquals(1, creates);
    }

    private GooPainter painter(final boolean shaderWorks) {
        Textures textures = new Textures() {
            @Override
            public Texture get(String path) {
                throw new AssertionError("The goo loads no bundled textures");
            }

            @Override
            public Texture create(final int width, final int height, int[] argb) {
                creates++;
                return new Texture() {
                    @Override
                    public int width() {
                        return width;
                    }

                    @Override
                    public int height() {
                        return height;
                    }
                };
            }

            @Override
            public void release(Texture texture) {
            }
        };
        GooPainter painter = new GooPainter(textures, (renderer, goo) -> {
            drawn.add(goo);
            return shaderWorks;
        });
        painter.begin(recorder());
        return painter;
    }

    private Canvas canvas() {
        return new Canvas(recorder(), new Fonts() {
            @Override
            public float width(FontRole font, String text) {
                return FontAtlas.of(font).width(text);
            }

            @Override
            public float lineHeight(FontRole font) {
                return FontAtlas.of(font).lineHeight();
            }
        });
    }

    private Renderer recorder() {
        return new Renderer() {
            @Override
            public void rect(float x, float y, float width, float height, int argb) {
            }

            @Override
            public void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
            }

            @Override
            public void horizontalGradient(float x, float y, float width, float height, int leftArgb,
                                           int rightArgb) {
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
                glowDraws++;
            }

            @Override
            public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
            }

            @Override
            public void pushClip(float x, float y, float width, float height) {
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
            }

            @Override
            public void popTransform() {
            }
        };
    }
}
