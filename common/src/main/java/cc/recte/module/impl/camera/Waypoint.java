package cc.recte.module.impl.camera;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** A saved spot in one dimension of a world or server. Immutable; the color is always opaque ARGB. */
public final class Waypoint {
    public static final int MAX_NAME = 32;
    public static final int HORIZONTAL_LIMIT = 30_000_000;
    public static final int VERTICAL_LIMIT = 4096;
    private static final char SECTION_SIGN = '§';

    private final String id;
    private final String name;
    private final int x;
    private final int y;
    private final int z;
    private final String dimension;
    private final int color;
    private final boolean visible;

    /**
     * Throws IllegalArgumentException for a blank id or dimension, a name that is blank or that {@link #cleanName}
     * would change, and a position outside the world's limits.
     */
    public Waypoint(String id, String name, int x, int y, int z, String dimension, int color, boolean visible) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Waypoint without an id");
        }
        if (name == null || name.isEmpty() || !name.equals(cleanName(name))) {
            throw new IllegalArgumentException("Invalid waypoint name");
        }
        if (Math.abs(x) > HORIZONTAL_LIMIT || Math.abs(z) > HORIZONTAL_LIMIT || Math.abs(y) > VERTICAL_LIMIT) {
            throw new IllegalArgumentException("Waypoint outside the world");
        }
        if (dimension == null || dimension.trim().isEmpty()) {
            throw new IllegalArgumentException("Waypoint without a dimension");
        }
        this.id = id;
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension;
        this.color = color | 0xFF000000;
        this.visible = visible;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    /** A dimension id such as "minecraft:overworld". */
    public String dimension() {
        return dimension;
    }

    public int color() {
        return color;
    }

    public boolean visible() {
        return visible;
    }

    public Coordinates.BlockPos position() {
        return new Coordinates.BlockPos(x, y, z);
    }

    public Waypoint withVisible(boolean shown) {
        return new Waypoint(id, name, x, y, z, dimension, color, shown);
    }

    /** The same waypoint with a new name, position and color; the dimension and visibility stay. */
    public Waypoint edited(String newName, Coordinates.BlockPos newPosition, int newColor) {
        return new Waypoint(id, newName, newPosition.x, newPosition.y, newPosition.z, dimension, newColor, visible);
    }

    /**
     * Drops control characters and the section sign (Minecraft's formatting code prefix), keeps at most
     * {@link #MAX_NAME} characters, and trims the ends. Null becomes empty.
     */
    public static String cleanName(String name) {
        if (name == null) {
            return "";
        }
        StringBuilder clean = new StringBuilder();
        name.codePoints()
                .filter(codePoint -> !Character.isISOControl(codePoint) && codePoint != SECTION_SIGN)
                .forEach(codePoint -> {
                    if (clean.length() + Character.charCount(codePoint) <= MAX_NAME) {
                        clean.appendCodePoint(codePoint);
                    }
                });
        return clean.toString().trim();
    }

    /** "Waypoint N", N one more than the count, raised past names already taken. */
    public static String defaultName(Collection<Waypoint> existing) {
        Set<String> taken = new HashSet<String>();
        for (Waypoint waypoint : existing) {
            taken.add(waypoint.name);
        }
        int number = existing.size() + 1;
        while (taken.contains("Waypoint " + number)) {
            number++;
        }
        return "Waypoint " + number;
    }

    /** "Overworld", "Nether" and "The End"; other dimensions by their id's path, capitalized, underscores as spaces. */
    public static String dimensionLabel(String dimension) {
        switch (dimension) {
            case "minecraft:overworld":
                return "Overworld";
            case "minecraft:the_nether":
                return "Nether";
            case "minecraft:the_end":
                return "The End";
            default:
                String path = dimension.substring(dimension.indexOf(':') + 1).replace('_', ' ');
                return path.isEmpty() ? dimension : path.substring(0, 1).toUpperCase(Locale.ROOT) + path.substring(1);
        }
    }
}
