package cc.recte.module.impl.player;

import cc.recte.module.impl.ViewModel;
import cc.recte.platform.FontRole;
import cc.recte.platform.Renderer;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;

import java.util.Locale;

/**
 * ViewModel's hand placement in chat, as the reference client has it: drag a hand to move it, scroll over the
 * selected hand to resize it, right-click a hand to reset its size and position. Each version's chat mixins pass the
 * chat screen's mouse events, in GUI pixels, and paint it under the chat; the first-person hand mixins fill
 * {@link #bounds()}.
 */
public final class ChatHandEditor {
    private static final FontRole FONT = FontRole.MEDIUM;
    private static final String HINT = "Drag to move, scroll to resize, right-click to reset";
    private static final int SELECTED_OUTLINE = Colors.withAlpha(Theme.accent(), 0.95);
    private static final int HOVERED_OUTLINE = 0xC8FFFFFF;
    private static final int OUTLINE = 0x60FFFFFF;
    private static final int SELECTED_LABEL = 0xFFFFFFFF;
    private static final int HOVERED_LABEL = 0xB0FFFFFF;
    private static final int HINT_COLOR = 0x9AFFFFFF;

    private enum Hand {
        MAIN("Main hand", false),
        OFF("Offhand", true);

        final String label;
        final boolean offhand;

        Hand(String label, boolean offhand) {
            this.label = label;
            this.offhand = offhand;
        }
    }

    private final ViewModel viewModel;
    private final HandBounds bounds;
    private Hand selected;
    private Hand dragged;
    /** The dragged hand's bounds when the drag started, which convert the drag from pixels. */
    private HandBounds.Rect dragStart;
    private float pressX;
    private float pressY;
    private double startX;
    private double startY;
    /** Scrolling not yet applied, less than a notch. */
    private float scrolled;

    public ChatHandEditor(ViewModel viewModel, HandBounds bounds) {
        this.viewModel = viewModel;
        this.bounds = bounds;
    }

    public HandBounds bounds() {
        return bounds;
    }

    public boolean isDragging() {
        return dragged != null;
    }

    /** Left-click picks a hand up, right-click resets it. Returns whether the chat should ignore the click. */
    public boolean mouseClicked(float x, float y, int button) {
        if (dragged != null) {
            return true;
        }
        Hand hand = handAt(x, y);
        if (hand == null) {
            clearSelection();
            return false;
        }
        if (button == 0) {
            selected = dragged = hand;
            dragStart = bounds.get(hand.offhand);
            pressX = x;
            pressY = y;
            startX = viewModel.offsetX(hand.offhand);
            startY = viewModel.offsetY(hand.offhand);
            return true;
        }
        if (button == 1) {
            selected = hand;
            viewModel.resetPlacement(hand.offhand);
            return true;
        }
        return false;
    }

    public boolean mouseDragged(float x, float y, int button) {
        if (dragged == null || button != 0) {
            return false;
        }
        // X moves a hand outward, which is to the left on the left of the screen.
        double sideways = (x - pressX) * dragStart.unitsPerPixelX * (dragStart.leftArm ? -1 : 1);
        double up = (pressY - y) * dragStart.unitsPerPixelY;
        viewModel.setOffset(dragged.offhand, startX + sideways, startY + up);
        return true;
    }

    public boolean mouseReleased(int button) {
        if (dragged == null || button != 0) {
            return false;
        }
        dragged = null;
        dragStart = null;
        return true;
    }

    /** Resizes the selected hand while the pointer is over it; the amount is in wheel notches. */
    public boolean mouseScrolled(float x, float y, float amount) {
        if (selected == null || !isOver(selected, x, y)) {
            return false;
        }
        scrolled += amount;
        int notches = (int) scrolled;
        if (notches != 0) {
            scrolled -= notches;
            viewModel.resize(selected.offhand, notches);
        }
        return true;
    }

    public void clearSelection() {
        selected = null;
        dragged = null;
        dragStart = null;
        scrolled = 0;
    }

    /**
     * Outlines each hand on screen, and labels the selected hand and the one under the pointer, unless the pointer is
     * over the chat's own input, suggestions or clickable text.
     */
    public void paint(Renderer renderer, float mouseX, float mouseY, boolean overChat) {
        Hand hovered = overChat || dragged != null ? null : handAt(mouseX, mouseY);
        for (Hand hand : Hand.values()) {
            HandBounds.Rect rect = bounds.get(hand.offhand);
            if (rect == null) {
                continue;
            }
            int outline = hand == selected ? SELECTED_OUTLINE : hand == hovered ? HOVERED_OUTLINE : OUTLINE;
            renderer.roundedOutline(rect.left, rect.top, rect.width, rect.height, Theme.RADIUS_CONTROL, 1, outline);
            if (hand != selected && hand != hovered) {
                continue;
            }
            // Above the hand while there is room, below it near the top of the screen.
            boolean above = rect.top > 16;
            float x = Math.max(2, rect.left);
            float labelY = above ? rect.top - 13 : rect.top + rect.height + 3;
            String label = hand.label + " " + String.format(Locale.ROOT, "%.2fx", viewModel.scale(hand.offhand));
            text(renderer, label, x, labelY, 10, hand == selected ? SELECTED_LABEL : HOVERED_LABEL);
            if (hand == selected && dragged == null) {
                text(renderer, HINT, x, above ? labelY - 11 : labelY + 11, 9, HINT_COLOR);
            }
        }
    }

    /** The selected hand if the point is over it, else the first hand under the point. */
    private Hand handAt(float x, float y) {
        if (selected != null && isOver(selected, x, y)) {
            return selected;
        }
        for (Hand hand : Hand.values()) {
            if (isOver(hand, x, y)) {
                return hand;
            }
        }
        return null;
    }

    private boolean isOver(Hand hand, float x, float y) {
        HandBounds.Rect rect = bounds.get(hand.offhand);
        return rect != null && rect.contains(x, y);
    }

    /** Text with its top left at the point, at a size in GUI pixels. */
    private static void text(Renderer renderer, String text, float x, float y, float size, int argb) {
        float scale = size / FONT.size();
        renderer.pushTransform();
        renderer.scale(scale, scale);
        renderer.text(FONT, text, x / scale, y / scale, argb, false);
        renderer.popTransform();
    }
}
