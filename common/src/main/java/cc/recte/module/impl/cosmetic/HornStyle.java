package cc.recte.module.impl.cosmetic;

/**
 * The three colorings of the horns, which share one mesh and one source texture. The texture is recolored per
 * style: red texels take the horn color, orange ones the fire color, yellow ones the core color, keeping each
 * texel's brightness; greys and pale texels stay as they are. The ember color shades only the fire's outer flames.
 */
public enum HornStyle {
    FIERY("Horns", "Fiery Horns", "Wear the fiery horns", 0xFFFF1100, 0xFFFF5900, 0xFFFFF700, 0xFF400000),
    POISONED("Poisoned Horns", "Poisoned Horns", "Wear the toxic green horns", 0xFF1FD11A, 0xFF7CFF1F, 0xFFE8FF5C,
            0xFF0C3300),
    FROZEN("Frozen Horns", "Frozen Horns", "Wear the icy blue horns", 0xFF2A8CFF, 0xFF59C8FF, 0xFFE6FBFF,
            0xFF0A2A5C);

    public static final String MESH_PATH = "models/hats/horns.bin";
    public static final String TEXTURE_PATH = "models/hats/horns.png";
    public static final String FIRE_TEXTURE_PATH = "textures/particles/horn_fire.png";

    private final String toggle;
    private final String shown;
    private final String description;
    final int horn;
    final int fire;
    final int core;
    final int ember;

    HornStyle(String toggle, String shown, String description, int horn, int fire, int core, int ember) {
        this.toggle = toggle;
        this.shown = shown;
        this.description = description;
        this.horn = horn;
        this.fire = fire;
        this.core = core;
        this.ember = ember;
    }

    /** The toggle's config name. */
    public String toggle() {
        return toggle;
    }

    /** The toggle's label in the GUI. */
    public String shown() {
        return shown;
    }

    public String description() {
        return description;
    }

    public int hornColor() {
        return horn;
    }

    public int fireColor() {
        return fire;
    }

    public int coreColor() {
        return core;
    }

    /** The dark tone the outer flames cool to; not a setting. */
    public int emberColor() {
        return ember;
    }

    /** Recolors every texel of source into target, which may be the same array. */
    public static void recolor(int[] source, int[] target, int horn, int fire, int core) {
        for (int i = 0; i < source.length; i++) {
            target[i] = recolor(source[i], horn, fire, core);
        }
    }

    static int recolor(int pixel, int horn, int fire, int core) {
        float r = (pixel >> 16 & 0xFF) / 255f;
        float g = (pixel >> 8 & 0xFF) / 255f;
        float b = (pixel & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        if (max <= 0) {
            return pixel;
        }
        float saturation = (max - min) / max;
        float weight = smooth(0.34f, 0.55f, saturation);
        if (weight <= 0) {
            return pixel;
        }
        float d = Math.max(max - min, 1e-6f);
        float hue = 60 * (max == r ? ((g - b) / d % 6 + 6) % 6 : max == g ? (b - r) / d + 2 : (r - g) / d + 4);
        if (hue > 300) {
            hue -= 360;
        }
        float tip = smooth(9, 20, hue);
        float toCore = smooth(18, 60, hue);
        int out = pixel & 0xFF000000;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float hornChannel = (horn >> shift & 0xFF) / 255f;
            float fireChannel = fire >> shift & 0xFF;
            float target = (fireChannel + ((core >> shift & 0xFF) - fireChannel) * toCore) / 255;
            float mix = hornChannel + (target - hornChannel) * tip;
            float value = max * (1 - saturation + saturation * mix);
            float original = (pixel >> shift & 0xFF) / 255f;
            out |= Math.round(Math.max(0, Math.min(1, original + (value - original) * weight)) * 255) << shift;
        }
        return out;
    }

    private static float smooth(float edge0, float edge1, float x) {
        float t = Math.max(0, Math.min(1, (x - edge0) / (edge1 - edge0)));
        return t * t * (3 - 2 * t);
    }
}
