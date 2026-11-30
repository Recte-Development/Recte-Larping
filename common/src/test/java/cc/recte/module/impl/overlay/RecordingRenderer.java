package cc.recte.module.impl.overlay;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.ItemView;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Records draw calls with the scale in effect when they were made. */
public final class RecordingRenderer implements Renderer {
    /** Every character is 9 units wide at the 9-unit em of the HUD font, and lines are 11 units tall. */
    public static final Fonts FONTS = new Fonts() {
        @Override
        public float width(FontRole font, String text) {
            return text.length() * font.size();
        }

        @Override
        public float lineHeight(FontRole font) {
            return 11;
        }
    };

    public final List<Call> calls = new ArrayList<Call>();
    private final Deque<Float> savedScales = new ArrayDeque<Float>();
    private float scale = 1;

    public static final class Call {
        public final String method;
        public final float x;
        public final float y;
        public final float width;
        public final float height;
        public final int argb;
        public final String text;
        /** The renderer's scale when the call was made. */
        public final float scale;

        Call(String method, float x, float y, float width, float height, int argb, String text, float scale) {
            this.method = method;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.argb = argb;
            this.text = text;
            this.scale = scale;
        }
    }

    public List<Call> calls(String method) {
        List<Call> matching = new ArrayList<Call>();
        for (Call call : calls) {
            if (call.method.equals(method)) {
                matching.add(call);
            }
        }
        return matching;
    }

    public List<Call> texts(String text) {
        List<Call> matching = new ArrayList<Call>();
        for (Call call : calls("text")) {
            if (call.text.equals(text)) {
                matching.add(call);
            }
        }
        return matching;
    }

    private void record(String method, float x, float y, float width, float height, int argb, String text) {
        calls.add(new Call(method, x, y, width, height, argb, text, scale));
    }

    @Override
    public void rect(float x, float y, float width, float height, int argb) {
        record("rect", x, y, width, height, argb, null);
    }

    @Override
    public void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
        record("verticalGradient", x, y, width, height, topArgb, null);
    }

    @Override
    public void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb) {
        record("horizontalGradient", x, y, width, height, leftArgb, null);
    }

    @Override
    public void roundedRect(float x, float y, float width, float height, float radius, int argb) {
        record("roundedRect", x, y, width, height, argb, null);
    }

    @Override
    public void roundedOutline(float x, float y, float width, float height, float radius, float thickness, int argb) {
        record("roundedOutline", x, y, width, height, argb, String.valueOf(thickness));
    }

    @Override
    public void circle(float centerX, float centerY, float radius, int argb) {
        record("circle", centerX, centerY, radius, radius, argb, null);
    }

    @Override
    public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        record("texture", x, y, width, height, tintArgb, null);
    }

    /** Recorded with the item's id as text. */
    @Override
    public void item(ItemView item, float x, float y, float size) {
        record("item", x, y, size, size, 0, item.id());
    }

    /** Recorded with the region as text, for example "0.0 0.5 1.0 1.0". */
    @Override
    public void texture(Texture texture, float x, float y, float width, float height,
                        float u0, float v0, float u1, float v1, int tintArgb) {
        record("texture", x, y, width, height, tintArgb, u0 + " " + v0 + " " + u1 + " " + v1);
    }

    @Override
    public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        record("text", x, y, 0, 0, argb, text);
    }

    @Override
    public void pushClip(float x, float y, float width, float height) {
        record("pushClip", x, y, width, height, 0, null);
    }

    @Override
    public void popClip() {
        record("popClip", 0, 0, 0, 0, 0, null);
    }

    @Override
    public void pushTransform() {
        savedScales.push(scale);
    }

    /** Recorded as a call with the offset in x and y. */
    @Override
    public void translate(float x, float y) {
        record("translate", x, y, 0, 0, 0, null);
    }

    @Override
    public void scale(float x, float y) {
        if (x != y) {
            throw new UnsupportedOperationException("The overlay scales uniformly");
        }
        scale *= x;
    }

    /** Recorded as a call with the angle in x. */
    @Override
    public void rotate(float radians) {
        record("rotate", radians, 0, 0, 0, 0, null);
    }

    @Override
    public void popTransform() {
        scale = savedScales.pop();
    }
}
