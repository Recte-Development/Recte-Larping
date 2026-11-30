package cc.recte.module.impl.anim;

import cc.recte.Recte;
import cc.recte.gui.UiScreen;
import cc.recte.gui.anim.Animation;
import cc.recte.gui.anim.Easing;
import cc.recte.gui.widget.KeybindButton;
import cc.recte.module.impl.Emotes;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The emote wheel, open while the wheel key is held: eight wedges around a hub. Releasing the key or left-clicking
 * plays the emote under the pointer; over the hub it stops the playing emote. Escape and the other buttons close
 * it without a change.
 */
public final class EmoteWheel extends UiScreen {
    /** Slot at each place clockwise from the top: Slot 1 on top, Slot 5 top right, Slot 2 right and so on. */
    private static final int[] SLOT_AT_PLACE = {0, 4, 1, 5, 2, 6, 3, 7};
    private static final int OPEN_MS = 420;
    private static final int HOVER_MS = 160;
    private static final float HUB_RADIUS = 48f;
    /** The pointer picks no wedge closer to the center than this, in wheel pixels. */
    private static final float DEAD_ZONE = 54f;
    private static final FontRole NAME_FONT = FontRole.SEMIBOLD;
    private static final FontRole CAPTION_FONT = FontRole.UI_BODY;
    private static final Logger LOGGER = LogManager.getLogger(EmoteWheel.class);

    private static Texture wedges;
    private static int wedgeDensity;
    private static boolean wedgesUnavailable;

    private final Emotes emotes;
    private final Animation open = new Animation(0.0);
    private final Animation[] hover = new Animation[8];
    private final Animation[] dim = new Animation[8];
    private final Animation selection = new Animation(0.0);
    private int hovered = -1;
    private double pointerAngle = Double.NaN;
    private double selectionAngle = Double.NaN;
    private long lastFrameNanos;
    private float scale = 1f;
    private boolean drawsWedges;
    private boolean closed;

    /** The window glass color without its opacity, as the click GUI's current look has it. */
    private static int surface() {
        return Colors.withAlpha(Theme.WINDOW, 1.0);
    }

    public EmoteWheel(Emotes emotes) {
        this.emotes = emotes;
        for (int slot = 0; slot < 8; slot++) {
            hover[slot] = new Animation(0.0);
            dim[slot] = new Animation(0.0);
        }
        open.animateTo(1.0, OPEN_MS, Easing.LINEAR);
    }

    /** The wheel place under a point relative to the center, 0 on top and clockwise; -1 inside the dead zone. */
    static int placeAt(double dx, double dy, double deadZone) {
        if (dx * dx + dy * dy < deadZone * deadZone) {
            return -1;
        }
        return Math.floorMod((int) Math.round(Math.atan2(dx, -dy) / (Math.PI / 4)), 8);
    }

    private static int placeOf(int slot) {
        for (int place = 0; place < 8; place++) {
            if (SLOT_AT_PLACE[place] == slot) {
                return place;
            }
        }
        throw new IllegalArgumentException("No wheel place for slot " + slot);
    }

    @Override
    public void render(Renderer renderer, float mouseX, float mouseY, float partialTicks) {
        if (closed) {
            return;
        }
        Platform platform = Recte.platform();
        if (!emotes.isEnabled() || !platform.screens().isInWorld()) {
            close();
            return;
        }
        if (!platform.input().isKeyDown(emotes.wheelKey())) {
            commit();
            return;
        }
        drawsWedges = prepareWedges(platform);
        double progress = open.value();
        scale = Math.min(1f, (Math.min(width, height) - 24) / 328f);
        point(mouseX, mouseY);
        followSelection();

        renderer.rect(0, 0, width, height,
                Colors.withAlpha(0xFF000000, 0.28 * Easing.QUAD_OUT.apply(phase(progress, 0.0, 0.5))));
        renderer.pushTransform();
        renderer.translate(width / 2f, height / 2f);
        renderer.scale(scale, scale);
        for (int place = 0; place < 8; place++) {
            drawSlot(renderer, platform, place, progress);
        }
        drawSelection(renderer, progress);
        drawHub(renderer, platform.fonts(), progress);
        renderer.popTransform();

        double hint = Easing.CUBIC_OUT.apply(phase(progress, 0.45, 0.4));
        String text = "Release " + KeybindButton.keyName(emotes.wheelKey()) + "  ·  Esc to cancel";
        Fonts fonts = platform.fonts();
        renderer.text(FontRole.REGULAR, text, width / 2f - fonts.width(FontRole.REGULAR, text) / 2f,
                height / 2f + Math.round(154 * scale) + Math.round((1 - hint) * 6),
                Colors.multiplyAlpha(Theme.TEXT_SECONDARY, hint), false);
    }

    /** Progress through a stage that starts at {@code start} of the open animation and lasts {@code length}. */
    private static double phase(double progress, double start, double length) {
        return Math.max(0.0, Math.min(1.0, (progress - start) / length));
    }

    private void point(float mouseX, float mouseY) {
        double dx = mouseX - width / 2.0;
        double dy = mouseY - height / 2.0;
        int place = placeAt(dx, dy, DEAD_ZONE * scale);
        hovered = place < 0 ? -1 : SLOT_AT_PLACE[place];
        pointerAngle = place < 0 ? Double.NaN : Math.atan2(dy, dx);
    }

    /** The selection band glides to the hovered wedge, closing most of the gap every 45 milliseconds. */
    private void followSelection() {
        long now = System.nanoTime();
        double seconds = lastFrameNanos == 0 ? 0.0 : Math.min(0.1, (now - lastFrameNanos) / 1.0E9);
        lastFrameNanos = now;
        selection.animateTo(hovered >= 0 ? 1.0 : 0.0, HOVER_MS);
        if (hovered < 0) {
            return;
        }
        double target = placeOf(hovered) * (Math.PI / 4);
        if (Double.isNaN(selectionAngle) || selection.value() <= 0.02) {
            selectionAngle = target;
            return;
        }
        double gap = Math.IEEEremainder(target - selectionAngle, 2 * Math.PI);
        selectionAngle = Math.abs(gap) < 1.0E-4 ? target : selectionAngle + gap * (1 - Math.exp(-seconds / 0.045));
    }

    private void drawSlot(Renderer renderer, Platform platform, int place, double progress) {
        int slot = SLOT_AT_PLACE[place];
        String name = emotes.slot(slot);
        boolean empty = EmoteCatalog.EMPTY.equals(name);
        EmoteCatalog.Emote emote = EmoteCatalog.byName(name);
        boolean playing = emotes.isPlaying() && name.equals(emotes.playing());
        double hovering = hover[slot].animateTo(slot == hovered ? 1.0 : 0.0, HOVER_MS);
        double dimmed = dim[slot].animateTo(hovered >= 0 && slot != hovered ? 1.0 : 0.0, HOVER_MS);

        // Wedges arrive one after another, sliding out, turning in and growing.
        double arrival = phase(progress, 0.06 + place * 0.045, 0.5);
        double overshoot = Easing.BACK_OUT.apply(arrival);
        double angle = place * (Math.PI / 4) - (1 - Easing.CUBIC_OUT.apply(arrival)) * 0.5;
        double offset = hovering * 7 - (1 - overshoot) * 36;
        double size = 0.7 + 0.3 * overshoot;
        float alpha = (float) Math.min(1.0, arrival * 3);
        int fill = Colors.lerp(Colors.withAlpha(surface(), empty ? 0.7 : 0.92 - 0.08 * dimmed),
                Colors.withAlpha(Colors.lerp(surface(), Theme.accent(), 0.3), 0.96), empty ? hovering * 0.4 : hovering);
        int rim = Colors.lerp(Colors.withAlpha(Theme.accent(), 0.09),
                empty ? Colors.withAlpha(Theme.accent(), 0.3) : Theme.accent(),
                Math.max(hovering, playing ? 0.7 : 0.0));
        drawWedge(renderer, angle, offset, size, Colors.multiplyAlpha(fill, alpha), Colors.multiplyAlpha(rim, alpha));

        double radius = WheelWedge.ICON_RADIUS + offset;
        double iconArrival = phase(progress, 0.06 + place * 0.045 + 0.1, 0.4);
        float iconSize = (float) ((0.4 + 0.6 * Easing.BACK_OUT.apply(iconArrival)) * (1 + 0.1 * hovering));
        float iconAlpha = alpha * (float) Math.min(1.0, iconArrival * 3);
        renderer.pushTransform();
        renderer.translate(Math.round(Math.sin(angle) * radius), Math.round(-Math.cos(angle) * radius));
        renderer.scale(iconSize, iconSize);
        Texture icon = emote == null || emotes.slotProblem(slot) != null ? null
                : emote.icon(platform.textures());
        if (icon == null) {
            int color = Colors.lerp(Colors.lerp(Theme.TEXT_MUTED, Theme.TEXT_SECONDARY, hovering), surface(),
                    0.25 * dimmed);
            color = Colors.multiplyAlpha(color, iconAlpha);
            if (emote == null) {
                renderer.rect(-5, -9, 11, 1, color);
                renderer.rect(0, -14, 1, 11, color);
            }
            String label = emote == null ? EmoteCatalog.EMPTY : emote.name();
            renderer.text(FontRole.UI_HELP, label, -platform.fonts().width(FontRole.UI_HELP, label) / 2f,
                    emote == null ? 4 : -4, color, false);
        } else {
            int tint = Colors.lerp(Colors.lerp(0xFFEDEDED, 0xFFFFFFFF, hovering), 0xFFA6A6A6, dimmed);
            renderer.texture(icon, -25, -25, 50, 50, Colors.multiplyAlpha(tint, iconAlpha));
        }
        renderer.popTransform();
    }

    private void drawWedge(Renderer renderer, double angle, double offset, double size, int fill, int rim) {
        if (!drawsWedges) {
            double radius = WheelWedge.ICON_RADIUS + offset;
            renderer.circle((float) (Math.sin(angle) * radius), (float) (-Math.cos(angle) * radius),
                    Math.round(18 * size), fill);
            return;
        }
        renderer.pushTransform();
        placeWedge(renderer, angle, offset, size);
        drawMask(renderer, WheelWedge.FILL, fill);
        if (Colors.alpha(rim) > 0) {
            drawMask(renderer, WheelWedge.RIM, rim);
        }
        renderer.popTransform();
    }

    /** Turns the upright wedge to its angle, pushes it out by the offset and scales it around the icon circle. */
    private static void placeWedge(Renderer renderer, double angle, double offset, double size) {
        renderer.rotate((float) angle);
        renderer.translate(0f, (float) -(offset + WheelWedge.ICON_RADIUS));
        renderer.scale((float) size, (float) size);
        renderer.translate(0f, WheelWedge.ICON_RADIUS);
    }

    private static void drawMask(Renderer renderer, int layer, int argb) {
        renderer.texture(wedges, WheelWedge.LEFT, WheelWedge.TOP, WheelWedge.WIDTH, WheelWedge.HEIGHT,
                0f, layer / (float) WheelWedge.LAYERS, 1f, (layer + 1) / (float) WheelWedge.LAYERS, argb);
    }

    /** The outer band of the hovered wedge, which glides between wedges as the pointer moves. */
    private void drawSelection(Renderer renderer, double progress) {
        double shown = selection.value();
        if (!drawsWedges || Double.isNaN(selectionAngle) || shown <= 0) {
            return;
        }
        boolean empty = hovered >= 0 && EmoteCatalog.EMPTY.equals(emotes.slot(hovered));
        double arrived = hovered < 0 ? 1.0 : phase(progress, 0.06 + placeOf(hovered) * 0.045, 0.5);
        renderer.pushTransform();
        placeWedge(renderer, selectionAngle, 7 * shown, 1.0);
        drawMask(renderer, WheelWedge.SELECTION,
                Colors.withAlpha(empty ? Theme.TEXT_MUTED : Theme.accent(), shown * arrived));
        renderer.popTransform();
    }

    private void drawHub(Renderer renderer, Fonts fonts, double progress) {
        double arrival = phase(progress, 0.0, 0.4);
        float size = (float) (0.55 + 0.45 * Easing.BACK_OUT.apply(arrival));
        float alpha = (float) Math.min(1.0, arrival * 2.5);
        renderer.pushTransform();
        renderer.scale(size, size);
        renderer.circle(0f, 0f, HUB_RADIUS, Colors.multiplyAlpha(Colors.withAlpha(surface(), 0.9), alpha));
        renderer.roundedOutline(-HUB_RADIUS, -HUB_RADIUS, 2 * HUB_RADIUS, 2 * HUB_RADIUS, HUB_RADIUS, 1f,
                Colors.multiplyAlpha(Colors.withAlpha(Theme.accent(), 0.12), alpha));

        String title;
        String caption;
        int titleColor;
        if (hovered >= 0) {
            title = emotes.slot(hovered);
            boolean empty = EmoteCatalog.EMPTY.equals(title);
            boolean unavailable = emotes.slotProblem(hovered) != null;
            caption = empty ? "No emote" : unavailable ? "Unavailable"
                    : title.equals(emotes.playing()) ? "Replay" : "Play";
            titleColor = empty || unavailable ? Theme.TEXT_MUTED : Theme.accent();
        } else {
            title = emotes.isPlaying() ? "Stop" : "Cancel";
            caption = emotes.isPlaying() ? emotes.playing() : "Emotes";
            titleColor = Theme.TEXT_SECONDARY;
        }
        List<String> lines = twoLines(fonts, title, 84f);
        float y = -(lines.size() * 12 + 11) / 2f;
        for (String line : lines) {
            renderer.text(NAME_FONT, line, -fonts.width(NAME_FONT, line) / 2f, y,
                    Colors.multiplyAlpha(titleColor, alpha), false);
            y += 12;
        }
        caption = ellipsize(fonts, CAPTION_FONT, caption, 78f);
        renderer.text(CAPTION_FONT, caption, -fonts.width(CAPTION_FONT, caption) / 2f, y + 2,
                Colors.multiplyAlpha(Theme.TEXT_SECONDARY, alpha), false);
        if (!Double.isNaN(pointerAngle)) {
            renderer.circle(Math.round(Math.cos(pointerAngle) * 51), Math.round(Math.sin(pointerAngle) * 51), 2f,
                    Colors.multiplyAlpha(Theme.accent(), alpha));
        }
        renderer.popTransform();
    }

    /** The text on one line, or split at a space onto two that both fit, or shortened with "...". */
    private static List<String> twoLines(Fonts fonts, String text, float maxWidth) {
        if (fonts.width(NAME_FONT, text) <= maxWidth) {
            return Collections.singletonList(text);
        }
        for (int space = text.indexOf(' '); space >= 0; space = text.indexOf(' ', space + 1)) {
            String first = text.substring(0, space);
            String second = text.substring(space + 1);
            if (fonts.width(NAME_FONT, first) <= maxWidth && fonts.width(NAME_FONT, second) <= maxWidth) {
                return Arrays.asList(first, second);
            }
        }
        return Collections.singletonList(ellipsize(fonts, NAME_FONT, text, maxWidth));
    }

    private static String ellipsize(Fonts fonts, FontRole font, String text, float maxWidth) {
        if (fonts.width(font, text) <= maxWidth) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && fonts.width(font, cut + "...") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut.trim() + "...";
    }

    /**
     * Makes the wedge masks for the current GUI scale, the first time it is seen. If the texture cannot be made,
     * the wheel draws plain round slot markers instead.
     */
    private static boolean prepareWedges(Platform platform) {
        if (wedgesUnavailable) {
            return false;
        }
        int density = Math.max(1, Math.min(6, (int) Math.ceil(platform.guiScale())));
        if (wedges != null && wedgeDensity == density) {
            return true;
        }
        try {
            Texture made = platform.textures().create(WheelWedge.WIDTH * density,
                    WheelWedge.HEIGHT * density * WheelWedge.LAYERS, WheelWedge.pixels(density));
            if (wedges != null) {
                platform.textures().release(wedges);
            }
            wedges = made;
            wedgeDensity = density;
            return true;
        } catch (RuntimeException e) {
            wedgesUnavailable = true;
            LOGGER.warn("Emote wheel draws plain slot markers", e);
            return false;
        }
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        point(mouseX, mouseY);
        if (button == 0) {
            commit();
        } else {
            close();
        }
        return true;
    }

    /** Plays the hovered emote, or stops the playing one from the hub, and closes the wheel. */
    private void commit() {
        if (closed) {
            return;
        }
        if (hovered >= 0 && !EmoteCatalog.EMPTY.equals(emotes.slot(hovered))) {
            emotes.play(hovered);
        } else if (hovered < 0 && emotes.isPlaying()) {
            emotes.stop("stopped from the wheel");
        }
        close();
    }

    /** Once only: a frame or click can still arrive while the platform swaps the screen out. */
    private void close() {
        if (!closed) {
            closed = true;
            Recte.platform().screens().close();
        }
    }

    @Override
    public void removed() {
        emotes.wheelClosed();
    }
}
