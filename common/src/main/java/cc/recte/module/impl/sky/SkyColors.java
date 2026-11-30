package cc.recte.module.impl.sky;

/** Color math for the sky palettes and the fog color each sky asks for. Colors are ARGB; results are opaque. */
public final class SkyColors {
    private SkyColors() {
    }

    /**
     * Mixes each channel toward the color's luma by {@code saturation} (0 is grey, 1 unchanged, above 1 richer),
     * then scales by {@code brightness}, clamping to a byte.
     */
    public static int adjust(int argb, float saturation, float brightness) {
        float red = argb >> 16 & 0xFF;
        float green = argb >> 8 & 0xFF;
        float blue = argb & 0xFF;
        float luma = red * 0.2126f + green * 0.7152f + blue * 0.0722f;
        return 0xFF000000 | toByte((luma + (red - luma) * saturation) * brightness) << 16
                | toByte((luma + (green - luma) * saturation) * brightness) << 8
                | toByte((luma + (blue - luma) * saturation) * brightness);
    }

    private static int toByte(float value) {
        return (int) Math.max(0f, Math.min(255f, value));
    }

    /**
     * The color a shader style shows at the horizon, so terrain fog can blend into it: worked out from each
     * program's own horizon terms. {@code argb} is the style's tint and {@code intensity} its Intensity setting.
     */
    public static int shaderHorizon(SkyStyle style, int argb, float intensity) {
        Rgb tint = new Rgb((argb >> 16 & 0xFF) / 255.0, (argb >> 8 & 0xFF) / 255.0, (argb & 0xFF) / 255.0);
        double strength = intensity * 100.0;
        Rgb horizon;
        switch (style) {
            case CAUSTIC:
                horizon = tint.times(0.25);
                break;
            case NEBULA:
                horizon = tint.times(0.5 * strength + 0.1);
                break;
            case AURORA:
                horizon = new Rgb(0.0186, 0.028, 0.059).plus(tint, 0.044 * strength);
                break;
            case STARFALL:
                horizon = new Rgb(0.0109, 0.0163, 0.0388).plus(tint, 0.0157 * strength).tanh();
                break;
            case BLACK_HOLE:
                horizon = new Rgb(0.006, 0.006, 0.01);
                break;
            case PLASMA:
                horizon = tint.times(0.65 * strength);
                break;
            case VORONOI:
                horizon = tint.times(0.3 * strength);
                break;
            case CORE_CAUSTIC:
                horizon = coreCaustic(tint.atLeast(0.05));
                break;
            case CORE_NEBULA:
                horizon = coreNebula(tint.atLeast(0.05));
                break;
            case SUNSET:
                horizon = sunset(tint.atLeast(0.05));
                break;
            case THUNDERSTORM:
                horizon = thunderstorm(tint.atLeast(0.05));
                break;
            case CHRISTMAS:
                horizon = christmas(tint.atLeast(0.05));
                break;
            case VOLCANO:
                horizon = volcano();
                break;
            case SANDSTORM:
                horizon = sandstorm(tint.atLeast(0.05));
                break;
            case WATER:
            default:
                horizon = tint.times(0.2);
                break;
        }
        return horizon.argb();
    }

    private static Rgb coreCaustic(Rgb accent) {
        Rgb hot = accent.lerp(new Rgb(1, 1, 1), 0.55);
        return accent.times(0.46275).plus(hot, 0.018).toneMapped(0.55);
    }

    private static Rgb coreNebula(Rgb accent) {
        Rgb deep = accent.times(0.16).plus(new Rgb(0.004, 0.003, 0.014), 1);
        Rgb horizon = deep.lerp(accent.times(0.55), 0.55);
        Rgb warm = accent.lerp(new Rgb(1, 0.54, 0.2), 0.42);
        Rgb cool = accent.lerp(new Rgb(0.16, 0.52, 1), 0.45);
        horizon = horizon.plus(cool.lerp(warm, 0.5), 0.42);
        horizon = horizon.plus(deep.times(2).lerp(warm, 0.55), 0.35);
        return horizon.toneMapped(0.45);
    }

    private static Rgb thunderstorm(Rgb accent) {
        Rgb haze = new Rgb(0.064, 0.071, 0.088);
        return haze.lerp(haze.times(new Rgb(0.55, 0.55, 0.55).plus(accent, 0.9)), 0.34).exposed(1.15);
    }

    private static Rgb christmas(Rgb accent) {
        Rgb haze = new Rgb(0.2, 0.15, 0.3);
        return haze.lerp(haze.times(new Rgb(0.6, 0.6, 0.6).plus(accent, 0.8)), 0.14).exposed(1.25);
    }

    private static Rgb volcano() {
        return new Rgb(0.2, 0.062, 0.03).times(0.44000000000000006).plus(new Rgb(1, 0.33, 0.06), 0.008).exposed(1.2);
    }

    private static Rgb sandstorm(Rgb accent) {
        return tintedDust(new Rgb(0.66, 0.4, 0.18).times(0.85), accent).exposed(1.25);
    }

    /** Pulls the dust toward the accent's hue at the dust's own luma; near-white accents leave it alone. */
    private static Rgb tintedDust(Rgb dust, Rgb accent) {
        double max = Math.max(accent.red, Math.max(accent.green, accent.blue));
        double saturation = (max - Math.min(accent.red, Math.min(accent.green, accent.blue))) / Math.max(max, 1.0E-4);
        Rgb hue = accent.times(1.0 / Math.max(accent.luma(), 0.2));
        double dustLuma = dust.luma();
        double bright = Math.max(0, Math.min(1, (dustLuma - 0.9) / 0.9));
        double amount = 0.85 * saturation * (1.0 - bright * bright * (3.0 - 2.0 * bright));
        return dust.lerp(hue.times(dustLuma), amount);
    }

    private static Rgb sunset(Rgb accent) {
        Rgb sky = new Rgb(1, 0.62, 0.25).times(new Rgb(0.835, 0.835, 0.835).plus(accent, 0.264));
        sky = sky.plus(new Rgb(1, 0.65, 0.25), 0.075);
        sky = sky.plus(new Rgb(1, 0.85, 0.4), 0.068);
        sky = sky.plus(new Rgb(1, 0.9, 0.7), 0.0175);
        sky = sky.plus(new Rgb(1, 0.65, 0.3), 0.014);
        sky = sky.plus(new Rgb(1, 0.72, 0.38), 0.077);
        Rgb haze = new Rgb(0.45, 0.05, 0.1).lerp(new Rgb(1, 0.62, 0.25), 0.6);
        sky = sky.lerp(sky.times(0.85).plus(haze, 0.25), 0.55);
        return sky.toneMapped(0.45);
    }

    private static final class Rgb {
        final double red;
        final double green;
        final double blue;

        Rgb(double red, double green, double blue) {
            this.red = red;
            this.green = green;
            this.blue = blue;
        }

        Rgb times(double factor) {
            return new Rgb(red * factor, green * factor, blue * factor);
        }

        Rgb times(Rgb other) {
            return new Rgb(red * other.red, green * other.green, blue * other.blue);
        }

        Rgb plus(Rgb other, double factor) {
            return new Rgb(red + other.red * factor, green + other.green * factor, blue + other.blue * factor);
        }

        Rgb lerp(Rgb other, double t) {
            return new Rgb(red + (other.red - red) * t, green + (other.green - green) * t, blue + (other.blue - blue) * t);
        }

        Rgb atLeast(double floor) {
            return new Rgb(Math.max(red, floor), Math.max(green, floor), Math.max(blue, floor));
        }

        Rgb tanh() {
            return new Rgb(Math.tanh(red), Math.tanh(green), Math.tanh(blue));
        }

        /** The shaders' final {@code 1 - exp(-color * exposure)}. */
        Rgb exposed(double exposure) {
            return new Rgb(1 - Math.exp(-red * exposure), 1 - Math.exp(-green * exposure), 1 - Math.exp(-blue * exposure));
        }

        /** The shaders' final {@code pow(color / (1 + color * k), 0.92)}. */
        Rgb toneMapped(double k) {
            return new Rgb(toneMapped(red, k), toneMapped(green, k), toneMapped(blue, k));
        }

        private static double toneMapped(double channel, double k) {
            return Math.pow(Math.max(0.0, channel / (1.0 + channel * k)), 0.92);
        }

        double luma() {
            return red * 0.2126 + green * 0.7152 + blue * 0.0722;
        }

        int argb() {
            return 0xFF000000 | channel(red) << 16 | channel(green) << 8 | channel(blue);
        }

        private static int channel(double value) {
            return (int) Math.round(Math.max(0, Math.min(1, value)) * 255.0);
        }
    }
}
