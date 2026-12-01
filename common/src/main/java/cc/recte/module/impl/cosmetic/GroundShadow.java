package cc.recte.module.impl.cosmetic;

/**
 * The soft shadow a hovering pet casts: a dark ring on the ground with a mostly clear middle, its alpha rising from
 * nothing to a peak at the radius and falling away again over the width on each side.
 */
final class GroundShadow {
    private static final float[] WEIGHTS = {0, 0.22f, 1, 0.22f, 0};
    private static final int SEGMENTS = 64;
    /** How far below a pet its shadow can land; it fades out over this drop. */
    static final double REACH = 4.5;

    private GroundShadow() {
    }

    /** The shadow's alpha for a pet this far above it, before any fade-in of the pet itself. */
    static float alpha(double height) {
        double fall = Math.max(0, 1 - height / REACH);
        return (float) (fall * fall * 0.4);
    }

    /** Untextured quads in the XZ plane at y, camera-relative. */
    static void emit(QuadSink sink, float x, float y, float z, float radius, float width, float alpha) {
        float[] edges = {radius - width, radius - width / 2, radius, radius + width / 2, radius + width};
        int color = Argb.withAlpha(0, (int) (Math.min(1f, alpha) * 255));
        for (int band = 0; band < 4; band++) {
            float inner = Math.max(0, edges[band]);
            float outer = Math.max(0, edges[band + 1]);
            int innerColor = Argb.scaleAlpha(color, WEIGHTS[band]);
            int outerColor = Argb.scaleAlpha(color, WEIGHTS[band + 1]);
            for (int j = 0; j < SEGMENTS; j++) {
                double from = j * Math.PI / 32;
                double to = (j + 1) * Math.PI / 32;
                float cosFrom = (float) Math.cos(from);
                float sinFrom = (float) Math.sin(from);
                float cosTo = (float) Math.cos(to);
                float sinTo = (float) Math.sin(to);
                sink.vertex(x + cosFrom * inner, y, z + sinFrom * inner, 0, 0, innerColor);
                sink.vertex(x + cosTo * inner, y, z + sinTo * inner, 0, 0, innerColor);
                sink.vertex(x + cosTo * outer, y, z + sinTo * outer, 0, 0, outerColor);
                sink.vertex(x + cosFrom * outer, y, z + sinFrom * outer, 0, 0, outerColor);
            }
        }
    }
}
