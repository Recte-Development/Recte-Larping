package cc.recte.module.impl.overlay;

import cc.recte.platform.ItemView;

import java.util.List;

/** The player's armor in a row or column, each piece with a durability bar and label, and a low-health warning. */
public final class ArmorPanel {
    private static final int ITEM = 21;
    private static final int WARNING_ICON = 17;
    private static final float LABEL_SIZE = 10.4f;
    private static final int BROKEN = 0xFFFF5656;
    private static final int WHOLE = 0xFF79DEA0;
    private static final int BAR_TRACK = 0x70000000;
    private static final int WARNING_RGB = 0xFF5656;

    public enum Durability {
        OFF("Off"),
        PERCENT("Percent"),
        REMAINING("Remaining");

        private final String label;

        Durability(String label) {
            this.label = label;
        }

        public static Durability byLabel(String label) {
            for (Durability durability : values()) {
                if (durability.label.equals(label)) {
                    return durability;
                }
            }
            throw new IllegalArgumentException("Unknown armor durability " + label);
        }
    }

    /** The low-health warning: off, room kept but hidden, pulsing while health is low, or steady in the editor. */
    public enum Warning {
        OFF,
        HIDDEN,
        PULSING,
        STEADY
    }

    public static final class Look {
        final boolean vertical;
        final int spacing;
        final Durability durability;
        final boolean bars;
        final boolean background;

        public Look(boolean vertical, int spacing, Durability durability, boolean bars, boolean background) {
            this.vertical = vertical;
            this.spacing = spacing;
            this.durability = durability;
            this.bars = bars;
            this.background = background;
        }
    }

    private ArmorPanel() {
    }

    /** Items in slot order, null for a slot kept blank. */
    public static void draw(HudCanvas canvas, List<ItemView> items, Look look, Warning warning) {
        int slotWidth = look.durability == Durability.REMAINING ? 46 : 26;
        int slotHeight = look.durability != Durability.OFF ? 37 : 27;
        if (look.vertical && look.durability != Durability.OFF) {
            slotWidth += 38;
            slotHeight = 26;
        }
        int count = Math.max(1, items.size());
        int width = 6 + (look.vertical ? slotWidth : count * (slotWidth + look.spacing) - look.spacing);
        int height = 6 + (look.vertical ? count * (slotHeight + look.spacing) - look.spacing : slotHeight);
        if (warning != Warning.OFF) {
            if (look.vertical) {
                height += look.spacing + WARNING_ICON + 4;
                width = 6 + Math.max(slotWidth, WARNING_ICON + 4);
            } else {
                width += look.spacing + WARNING_ICON + 4;
            }
        }
        canvas.place(HudElement.ARMOR, width, height);
        boolean anyItem = false;
        for (ItemView item : items) {
            anyItem |= item != null;
        }
        boolean warningShown = warning == Warning.PULSING || warning == Warning.STEADY;
        if (look.background && (anyItem || warningShown)) {
            canvas.panel(0, 0, width, height, 6, HudCanvas.TILE);
        }
        for (int i = 0; i < items.size(); i++) {
            ItemView item = items.get(i);
            if (item == null) {
                continue;
            }
            float cellX = 3 + (look.vertical ? 0 : i * (slotWidth + look.spacing));
            float cellY = 3 + (look.vertical ? i * (slotHeight + look.spacing) : 0);
            canvas.item(item, cellX + (look.vertical ? 0 : (slotWidth - ITEM) / 2f), cellY, ITEM);
            if (item.maxDamage() > 0) {
                drawDurability(canvas, item, look, cellX, cellY, slotWidth);
            }
        }
        if (warningShown) {
            float alpha = 1;
            if (warning == Warning.PULSING) {
                double phase = canvas.seconds() % 1;
                alpha = (float) (0.8 + 0.2 * Math.cos(2 * Math.PI * phase));
            }
            float iconX = 5 + (look.vertical ? 0 : count * (slotWidth + look.spacing));
            float iconY = 5 + (look.vertical ? count * (slotHeight + look.spacing) : 0);
            HudIcons.triangleAlert(canvas, iconX, iconY, WARNING_ICON, Colors.withAlpha(0xFF000000 | WARNING_RGB, alpha));
        }
    }

    private static void drawDurability(HudCanvas canvas, ItemView item, Look look, float cellX, float cellY,
                                       int slotWidth) {
        int remaining = Math.max(0, item.maxDamage() - item.damage());
        float share = remaining / (float) Math.max(1, item.maxDamage());
        int color = Colors.lerp(BROKEN, WHOLE, share);
        if (look.bars) {
            canvas.rect(cellX + 2, cellY + 23, slotWidth - 4, 2, BAR_TRACK);
            canvas.rect(cellX + 2, cellY + 23, Math.round((slotWidth - 4) * share), 2, color);
        }
        if (look.durability == Durability.OFF) {
            return;
        }
        String label = look.durability == Durability.PERCENT ? (int) Math.ceil(share * 100) + "%"
                : String.valueOf(remaining);
        if (look.vertical) {
            canvas.textFromTop(label, cellX + 28, cellY + 7, LABEL_SIZE, color);
        } else {
            float labelX = cellX + (slotWidth - canvas.textWidth(label, LABEL_SIZE)) / 2f;
            canvas.textFromTop(label, labelX, cellY + 28, LABEL_SIZE, color);
        }
    }
}
