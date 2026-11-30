package cc.recte.module.impl.misc;

import cc.recte.module.impl.CustomChat;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom Chat's backgrounds for one chat draw. The version reports every line background vanilla would draw, top to
 * bottom and in the chat's own units, instead of drawing it, then calls {@link #paint} before the text is drawn and
 * {@link #finish} when the chat draw ends.
 */
public final class ChatFrame {
    private static final float VISIBLE = 0.003f;

    private final CustomChat chat;
    private final PanelTop panelTop;
    private final float unitsPerGuiPixel;
    private final float pixelsPerUnit;
    private final boolean restyled;
    private final String background;
    private final float opacity;
    private final boolean accentBar;

    private float panelLeft = Float.MAX_VALUE;
    private float panelRight = -Float.MAX_VALUE;
    private float panelTopEdge = Float.MAX_VALUE;
    private float panelBottom = -Float.MAX_VALUE;
    private float panelFade;
    private final List<Strip> strips = new ArrayList<Strip>();
    private final List<Message> messages = new ArrayList<Message>();

    public ChatFrame(CustomChat chat, PanelTop panelTop, float unitsPerGuiPixel, float pixelsPerUnit) {
        this.chat = chat;
        this.panelTop = panelTop;
        this.unitsPerGuiPixel = unitsPerGuiPixel;
        this.pixelsPerUnit = pixelsPerUnit;
        this.restyled = chat.restyles();
        this.background = chat.background();
        this.opacity = Math.max(0, Math.min(1, chat.backgroundOpacity()));
        this.accentBar = chat.accentBar();
    }

    /**
     * One line background: (x0, top)-(x1, bottom), where a bubble around the line's text ends, vanilla's fade for
     * the line from 0 to 1, the line's age in ticks for the entry animation, and whether the line is the first of its
     * message.
     */
    public void line(float x0, float top, float x1, float bottom, float bubbleRight, float fade, float ageTicks,
                     boolean firstOfMessage) {
        float visibleFade = Math.max(0, Math.min(1, fade));
        float progress = chat.entryProgress(ageTicks);
        float slide = chat.entrySlide(progress);
        float alpha = visibleFade * chat.entryOpacity(progress);
        if (!restyled) {
            if (!background.equals("None")) {
                strip(x0 + slide, top, x1 + slide, bottom, opacity * alpha, CustomChat.SURFACE);
            }
            if (accentBar) {
                strip(x0 + slide, top, x0 + slide + 1, bottom, 220 / 255f * alpha, CustomChat.ACCENT);
            }
            return;
        }
        if (background.equals("Panel")) {
            panelLeft = Math.min(panelLeft, x0);
            panelRight = Math.max(panelRight, x1);
            panelTopEdge = Math.min(panelTopEdge, top);
            panelBottom = Math.max(panelBottom, bottom);
            panelFade = Math.max(panelFade, visibleFade);
        }
        if (background.equals("Panel") || background.equals("Bubbles") || accentBar) {
            Message message = firstOfMessage || messages.isEmpty() ? null : messages.get(messages.size() - 1);
            if (message == null) {
                message = new Message(x0, top, bottom, slide);
                messages.add(message);
            }
            message.top = Math.min(message.top, top);
            message.bottom = Math.max(message.bottom, bottom);
            message.right = Math.min(x1, Math.max(message.right, bubbleRight));
            message.alpha = Math.max(message.alpha, alpha);
        }
        if (background.equals("Lines")) {
            strip(x0 + slide, top, x1 + slide, bottom, opacity * alpha, CustomChat.SURFACE);
        }
    }

    private void strip(float x0, float top, float x1, float bottom, float alpha, int rgb) {
        int argb = withAlpha(rgb, alpha);
        if (argb >>> 24 != 0) {
            strips.add(new Strip(x0, top, x1, bottom, argb));
        }
    }

    /** Draws the backgrounds collected so far. */
    public void paint(ChatCanvas canvas) {
        float radius = chat.cornerRadius() * unitsPerGuiPixel;
        if (background.equals("Panel") && panelRight > panelLeft && panelBottom > panelTopEdge
                && panelFade > VISIBLE) {
            float top = panelTop.ease(panelTopEdge, chat.animates());
            float width = panelRight - panelLeft;
            float height = panelBottom - top;
            fillRounded(canvas, panelLeft, top, width, height, radius, withAlpha(CustomChat.SURFACE, opacity * panelFade));
            if (chat.border()) {
                int rim = withAlpha(lerp(CustomChat.STRONG_BORDER, CustomChat.ACCENT, 0.15f), 0.8f * panelFade);
                outlineRounded(canvas, panelLeft, top, width, height, radius, 1 / pixelsPerUnit, rim);
            }
        } else if (!background.equals("Panel")) {
            panelTop.forget();
        }
        for (Strip strip : strips) {
            canvas.quad(null, strip.x0, strip.top, strip.x1, strip.bottom, 0, 0, 0, 0, strip.argb);
        }
        for (Message message : messages) {
            float x = message.left + message.slide;
            float width = message.right - message.left;
            float height = message.bottom - message.top;
            if (background.equals("Bubbles") && width > 0 && height > 1) {
                fillRounded(canvas, x, message.top + 0.5f, width, height - 1, Math.min(radius, (height - 1) / 2),
                        withAlpha(CustomChat.SURFACE, opacity * message.alpha));
            }
            if (accentBar && height > 2) {
                fillRounded(canvas, x + unitsPerGuiPixel, message.top + 1, 1.5f * unitsPerGuiPixel, height - 2,
                        0.75f * unitsPerGuiPixel, withAlpha(CustomChat.ACCENT, 0.9f * message.alpha));
            }
        }
    }

    /** Ends the draw; with nothing visible, the panel's eased top starts over next time. */
    public void finish() {
        if (panelFade <= VISIBLE && messages.isEmpty()) {
            panelTop.forget();
        }
    }

    private void fillRounded(ChatCanvas canvas, float x, float y, float width, float height, float radius, int argb) {
        float r = Math.max(0, Math.min(radius, Math.min(width, height) / 2));
        int pixels = Math.round(r * pixelsPerUnit);
        if (pixels < 1) {
            canvas.quad(null, x, y, x + width, y + height, 0, 0, 0, 0, argb);
            return;
        }
        CornerMask mask = CornerMask.disc(pixels);
        float left = x + r;
        float right = x + width - r;
        float top = y + r;
        float bottom = y + height - r;
        corners(canvas, mask, x, y, x + width, y + height, left, top, right, bottom, argb);
        canvas.quad(null, left, y, right, top, 0, 0, 0, 0, argb);
        canvas.quad(null, x, top, x + width, bottom, 0, 0, 0, 0, argb);
        canvas.quad(null, left, bottom, right, y + height, 0, 0, 0, 0, argb);
    }

    private void outlineRounded(ChatCanvas canvas, float x, float y, float width, float height, float radius,
                                float thickness, int argb) {
        float r = Math.max(thickness, Math.min(radius, Math.min(width, height) / 2));
        CornerMask mask = CornerMask.ring(Math.round(r * pixelsPerUnit), Math.round(thickness * pixelsPerUnit));
        float left = x + r;
        float right = x + width - r;
        float top = y + r;
        float bottom = y + height - r;
        corners(canvas, mask, x, y, x + width, y + height, left, top, right, bottom, argb);
        canvas.quad(null, left, y, right, y + thickness, 0, 0, 0, 0, argb);
        canvas.quad(null, left, y + height - thickness, right, y + height, 0, 0, 0, 0, argb);
        canvas.quad(null, x, top, x + thickness, bottom, 0, 0, 0, 0, argb);
        canvas.quad(null, x + width - thickness, top, x + width, bottom, 0, 0, 0, 0, argb);
    }

    /** The mask is the top left corner; the others mirror it. */
    private static void corners(ChatCanvas canvas, CornerMask mask, float x0, float y0, float x1, float y1,
                                float left, float top, float right, float bottom, int argb) {
        canvas.quad(mask, x0, y0, left, top, 0, 0, 1, 1, argb);
        canvas.quad(mask, right, y0, x1, top, 1, 0, 0, 1, argb);
        canvas.quad(mask, x0, bottom, left, y1, 0, 1, 1, 0, argb);
        canvas.quad(mask, right, bottom, x1, y1, 1, 1, 0, 0, argb);
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
        return a << 24 | rgb & 0xFFFFFF;
    }

    private static int lerp(int from, int to, float t) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int a = from >>> shift & 0xFF;
            int b = to >>> shift & 0xFF;
            result |= Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }

    /** A rectangle behind one line, or an accent strip beside it. */
    private static final class Strip {
        final float x0;
        final float top;
        final float x1;
        final float bottom;
        final int argb;

        Strip(float x0, float top, float x1, float bottom, int argb) {
            this.x0 = x0;
            this.top = top;
            this.x1 = x1;
            this.bottom = bottom;
            this.argb = argb;
        }
    }

    /** The lines of one message, for its bubble and accent bar. */
    private static final class Message {
        final float left;
        final float slide;
        float top;
        float bottom;
        float right;
        float alpha;

        Message(float left, float top, float bottom, float slide) {
            this.left = left;
            this.top = top;
            this.bottom = bottom;
            this.right = left;
            this.slide = slide;
        }
    }

    /** The panel's top edge, eased toward where the lines put it so new lines do not make it jump. */
    public static final class PanelTop {
        private float value = Float.NaN;
        private long lastNanos;

        float ease(float target, boolean animate) {
            long now = System.nanoTime();
            float seconds = lastNanos == 0 ? 0 : Math.min(0.1f, (now - lastNanos) / 1.0E9f);
            lastNanos = now;
            if (Float.isNaN(value) || !animate) {
                value = target;
            } else {
                value += (target - value) * (1 - (float) Math.exp(-seconds * 14));
            }
            return value;
        }

        public void forget() {
            value = Float.NaN;
            lastNanos = 0;
        }
    }
}
