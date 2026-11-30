package cc.recte.module.impl.sky;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The {@code SkyPalette} block each kind of sky program reads: vec4 fields in std140 order, so the same floats
 * fill a uniform buffer on 1.21.11 and one uniform per field under GLSL 1.20.
 */
public enum SkyLayout {
    NEBULA("Zenith", "Horizon", "Parameters", "Nebula", "Motion", "Flow", "CloudTint"),
    CAUSTICS("Zenith", "Horizon", "Motion", "Stars", "Primary", "Secondary", "Effect"),
    FLAG("FlagParameters"),
    SHADER("SkyTimeResolution", "SkyColorAlpha", "SkyMotion", "SkyCamera");

    /** Floats in the largest layout, the size every palette array needs. */
    public static final int MAX_FLOATS = 28;

    private final List<String> fields;

    SkyLayout(String... fields) {
        this.fields = Collections.unmodifiableList(Arrays.asList(fields));
    }

    public List<String> fields() {
        return fields;
    }

    public int floats() {
        return fields.size() * 4;
    }
}
