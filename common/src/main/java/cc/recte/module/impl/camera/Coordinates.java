package cc.recte.module.impl.camera;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Block coordinates as players type them, distances as labels show them, and the layout math markers share. */
public final class Coordinates {
    /** Markers farther than this are drawn this far away along the same line of sight, so they look the same. */
    public static final double MAX_SCALE_DISTANCE = 64;
    public static final String FORMAT_HINT = "Enter coordinates as X Y Z or X Z";
    private static final float LABEL_GAP = 2;
    private static final Pattern NUMBER = Pattern.compile("[+-]?(\\d+(\\.\\d*)?|\\.\\d+)");
    private static final Pattern BRACKETS = Pattern.compile("^[(\\[]+|[)\\]]+$");
    private static final Pattern SEPARATORS = Pattern.compile("[\\s,;]+");

    private Coordinates() {
    }

    /**
     * Reads "X Y Z", or "X Z" keeping the Y of {@code relative}, separated by spaces, commas or semicolons and
     * optionally in brackets. A value starting with "~" is relative to {@code relative}, and "~" alone keeps that
     * coordinate; blank text is {@code relative} itself. Decimals round down to the block. Throws
     * IllegalArgumentException with a message for the player.
     */
    public static BlockPos parse(String text, BlockPos relative) {
        String trimmed = text == null ? "" : BRACKETS.matcher(text.trim()).replaceAll("").trim();
        if (trimmed.isEmpty()) {
            return relative;
        }
        String[] parts = SEPARATORS.split(trimmed);
        if (parts.length != 2 && parts.length != 3) {
            throw new IllegalArgumentException(FORMAT_HINT);
        }
        int x = component(parts[0], relative.x, Waypoint.HORIZONTAL_LIMIT);
        int y = parts.length == 3 ? component(parts[1], relative.y, Waypoint.VERTICAL_LIMIT) : relative.y;
        int z = component(parts[parts.length - 1], relative.z, Waypoint.HORIZONTAL_LIMIT);
        return new BlockPos(x, y, z);
    }

    private static int component(String part, int base, int limit) {
        boolean relative = part.startsWith("~");
        String number = relative ? part.substring(1) : part;
        if (relative && number.isEmpty()) {
            return base;
        }
        if (!NUMBER.matcher(number).matches()) {
            throw new IllegalArgumentException(FORMAT_HINT);
        }
        double value = Double.parseDouble(number) + (relative ? base : 0);
        if (Math.abs(value) > limit) {
            throw new IllegalArgumentException("Those coordinates are outside the world");
        }
        return (int) Math.floor(value);
    }

    public static String format(BlockPos position) {
        return position.x + " " + position.y + " " + position.z;
    }

    /** Whole meters below 999.5 blocks, kilometers with one decimal beyond. */
    public static String formatDistance(double blocks) {
        return blocks < 999.5 ? Math.round(blocks) + "m" : String.format(Locale.ROOT, "%.1fkm", blocks / 1000);
    }

    /** 1 within {@link #MAX_SCALE_DISTANCE}; beyond it, the factor that brings the distance back to it. */
    public static double distanceScale(double distance) {
        return distance > MAX_SCALE_DISTANCE ? MAX_SCALE_DISTANCE / distance : 1;
    }

    public static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    /**
     * Finds where a label centered at (x, y) with the given half size stays clear of the labels already placed,
     * moving it up past each one it would overlap, then records it. Boxes are left, top, right, bottom. Returns
     * the label's center y.
     */
    public static float placeLabel(List<float[]> placed, float x, float y, float halfWidth, float halfHeight) {
        float centerY = y;
        boolean moved = true;
        while (moved) {
            moved = false;
            for (float[] box : placed) {
                if (x - halfWidth < box[2] && x + halfWidth > box[0]
                        && centerY - halfHeight < box[3] && centerY + halfHeight > box[1]) {
                    centerY = box[1] - halfHeight - LABEL_GAP;
                    moved = true;
                }
            }
        }
        placed.add(new float[] {x - halfWidth, centerY - halfHeight, x + halfWidth, centerY + halfHeight});
        return centerY;
    }

    public static final class BlockPos {
        public final int x;
        public final int y;
        public final int z;

        public BlockPos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        /** The block containing a point, as the game floors entity positions. */
        public static BlockPos containing(double x, double y, double z) {
            return new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof BlockPos)) {
                return false;
            }
            BlockPos position = (BlockPos) other;
            return x == position.x && y == position.y && z == position.z;
        }

        @Override
        public int hashCode() {
            return (x * 31 + y) * 31 + z;
        }

        @Override
        public String toString() {
            return format(this);
        }
    }
}
