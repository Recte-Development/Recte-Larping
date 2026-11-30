package cc.recte.gui.menu;

import cc.recte.font.FontAtlas;
import cc.recte.gui.render.Canvas;
import cc.recte.platform.FontRole;
import cc.recte.platform.Renderer;
import cc.recte.platform.Services;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Draws the goo under menu labels through this version's {@link GooDrawer}, or where it cannot, the reference's
 * fallback: a soft glow in each letter's shape, brighter the nearer the pointer is to that letter.
 */
final class GooPainter {
    private static final Logger LOGGER = LogManager.getLogger(GooPainter.class);
    private static final int CACHED_LABELS = 24;
    /** How far past the droplet the quad reaches, in units besides the droplet's own radius. */
    private static final float DROP_MARGIN_UNITS = 5f + 5.2f;
    /** Render thread only: label fields by font and text, least recently drawn first. */
    private static final Map<String, Label> LABELS = new LinkedHashMap<String, Label>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Label> eldest) {
            if (size() <= CACHED_LABELS) {
                return false;
            }
            eldest.getValue().release();
            return true;
        }
    };

    private final Textures textures;
    private final GooDrawer drawer;
    private Renderer renderer;

    /** {@code drawer} is null where the version has none, and every label gets the glow. */
    GooPainter(Textures textures, GooDrawer drawer) {
        this.textures = textures;
        this.drawer = drawer;
    }

    /** This version's drawer, or null after logging that there is none. */
    static GooDrawer versionDrawer() {
        try {
            return Services.get(GooDrawer.class);
        } catch (IllegalStateException e) {
            LOGGER.warn("No goo drawer on this version; menu labels glow instead", e);
            return null;
        }
    }

    /** Takes the frame's renderer; call before the labels draw. */
    void begin(Renderer frame) {
        renderer = frame;
    }

    /**
     * Draws the goo of {@code text} at line top left ({@code textX}, {@code textY}), {@code unit} GUI pixels to the
     * reference unit. The pointer is (-1, -1) while inactive.
     */
    void paint(Canvas canvas, FontRole font, String text, float textX, float textY, float unit, GooState state,
               float focus, float clock, float mouseX, float mouseY) {
        float near = (float) state.near();
        float strength = (float) state.drop();
        if (Math.max(near, focus) <= 0.004f || text.trim().isEmpty()) {
            return;
        }
        Label label = label(font, text, unit);
        GooField field = label.field;
        float perUnit = GooField.TEXELS_PER_UNIT;
        float origin = GooField.ORIGIN_UNITS;
        float dropX = (state.pointerX() - textX) / unit;
        float dropY = (state.pointerY() - textY) / unit;
        float left = origin;
        float top = origin;
        float right = origin + field.width() / perUnit;
        float bottom = origin + field.height() / perUnit;
        if (strength > 0f) {
            float reach = 4.6f * strength + DROP_MARGIN_UNITS;
            left = Math.min(left, dropX - reach);
            top = Math.min(top, dropY - reach);
            right = Math.max(right, dropX + reach);
            bottom = Math.max(bottom, dropY + reach);
        }
        Goo goo = new Goo(field, textX + left * unit, textY + top * unit, textX + right * unit, textY + bottom * unit,
                (left - origin) * perUnit, (top - origin) * perUnit, (right - origin) * perUnit,
                (bottom - origin) * perUnit, (dropX - origin) * perUnit, (dropY - origin) * perUnit, near, strength,
                focus, clock, Theme.accent() | 0xFF000000);
        if (drawer != null && renderer != null && drawer.draw(renderer, goo)) {
            return;
        }
        glow(canvas, font, text, label, textX, textY, unit, focus, mouseX, mouseY);
    }

    /**
     * Each letter's glow at {@code max(0.8 * focus, nearness)} of the accent, the nearness measured from the
     * letter's middle, 4.6 units below the line top. The glow covers the whole label; each letter draws the
     * columns over its advance, the outermost ones out to the field's edges.
     */
    private void glow(Canvas canvas, FontRole font, String text, Label label, float textX, float textY, float unit,
                      float focus, float mouseX, float mouseY) {
        Texture texture = label.glow(textures);
        float pixelsPerTexel = unit / GooField.TEXELS_PER_UNIT;
        float fieldLeft = textX + GooField.ORIGIN_UNITS * unit;
        float fieldTop = textY + GooField.ORIGIN_UNITS * unit;
        float fieldWidth = label.field.width() * pixelsPerTexel;
        float fieldHeight = label.field.height() * pixelsPerTexel;
        float letterY = textY + 4.6f * unit;
        boolean pointerActive = mouseX >= 0f && mouseY >= 0f;
        float pen = textX;
        for (int i = 0; i < text.length(); ) {
            int end = text.offsetByCodePoints(i, 1);
            String letter = text.substring(i, end);
            float advance = canvas.width(font, letter);
            double nearness = pointerActive
                    ? GooState.nearness(Math.hypot(mouseX - (pen + advance / 2f), mouseY - letterY)) : 0.0;
            double strength = Math.max(0.8 * focus, nearness);
            if (strength > 0.01 && !letter.trim().isEmpty()) {
                float columnLeft = i == 0 ? fieldLeft : pen;
                float columnRight = end == text.length() ? fieldLeft + fieldWidth : pen + advance;
                canvas.texture(texture, columnLeft, fieldTop, columnRight - columnLeft, fieldHeight,
                        (columnLeft - fieldLeft) / fieldWidth, 0f, (columnRight - fieldLeft) / fieldWidth, 1f,
                        Colors.withAlpha(Theme.accent(), strength));
            }
            pen += advance;
            i = end;
        }
    }

    private static Label label(FontRole font, String text, float unit) {
        String key = font.name() + "\n" + text;
        Label label = LABELS.get(key);
        if (label == null) {
            label = new Label(GooField.of(FontAtlas.of(font), text, unit));
            LABELS.put(key, label);
        }
        return label;
    }

    /** A label's field and, once the fallback needed it, its glow uploaded as a texture. */
    private static final class Label {
        final GooField field;
        private Textures uploader;
        private Texture glow;

        Label(GooField field) {
            this.field = field;
        }

        Texture glow(Textures textures) {
            if (glow == null) {
                glow = textures.create(field.width(), field.height(), field.glow());
                uploader = textures;
            }
            return glow;
        }

        void release() {
            if (glow != null) {
                uploader.release(glow);
                glow = null;
            }
        }
    }
}
