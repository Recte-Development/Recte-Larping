package cc.recte.module.impl.cosmetic;

/** Maps the viewer into a model's frame, for geometry that faces the camera on the OpenGL 2 versions. */
public final class EyeSpace {
    /** Far enough along the view axis that an orthographic view's rays are parallel for cosmetic sizes. */
    private static final float ORTHOGRAPHIC_VIEWER_DISTANCE = 10000;

    private EyeSpace() {
    }

    /**
     * The viewer's position in the frame of a model-view matrix, given in OpenGL's column-major order. A perspective
     * camera sits at the eye-space origin; an orthographic one (the GUI) looks along -z from far away.
     */
    public static float[] viewerIn(float[] modelView, boolean orthographic) {
        float a = modelView[0];
        float b = modelView[4];
        float c = modelView[8];
        float d = modelView[1];
        float e = modelView[5];
        float f = modelView[9];
        float g = modelView[2];
        float h = modelView[6];
        float i = modelView[10];
        float x = -modelView[12];
        float y = -modelView[13];
        float z = (orthographic ? ORTHOGRAPHIC_VIEWER_DISTANCE : 0) - modelView[14];
        // Inverse of the upper 3x3 by cofactors, applied to the eye point minus the translation.
        float determinant = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g);
        return new float[] {
                ((e * i - f * h) * x + (c * h - b * i) * y + (b * f - c * e) * z) / determinant,
                ((f * g - d * i) * x + (a * i - c * g) * y + (c * d - a * f) * z) / determinant,
                ((d * h - e * g) * x + (b * g - a * h) * y + (a * e - b * d) * z) / determinant};
    }
}
