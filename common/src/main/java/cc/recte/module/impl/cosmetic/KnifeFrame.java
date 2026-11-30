package cc.recte.module.impl.cosmetic;

/**
 * One hand's sword skin for this frame, for the version to draw in place of vanilla's arm and item. Transforms are
 * 16 column-major floats relative to the pose vanilla's hand renderer starts the hand from. Draw the arm model
 * under {@link #arm}, then every part under its {@link #part} transform: tinted knife parts in the three finish
 * layers, the silicone case translucent, everything else with {@link #texture}; then the glint pass if
 * {@link #glint} holds. Reused for the hand's next frame.
 */
public final class KnifeFrame {
    private final float[] arm = new float[16];
    private boolean drawsArm;
    private float[][] parts = new float[0][];
    private int[] mirrors = new int[0];
    private KnifeMesh mesh;
    private KnifeModel model;
    private KnifeFinish finish;
    private double time;
    private boolean glint;
    private float[] bend;

    /** The texture {@code recte:<name>} of a finish layer, 0 to 2. */
    public static String layerTexture(int layer) {
        return "dynamic/knife_" + KnifeFinish.LAYERS[layer];
    }

    /** The texture {@code recte:<name>} of a model's own parts. */
    static String texture(KnifeModel model) {
        return "dynamic/knife_" + model.assetId();
    }

    void begin(KnifeMesh mesh, KnifeModel model, KnifeFinish finish, double time, boolean glint, float[] bend) {
        this.mesh = mesh;
        this.model = model;
        this.finish = finish;
        this.time = time;
        this.glint = glint;
        this.bend = bend;
        int count = mesh.parts.size();
        if (parts.length != count) {
            parts = new float[count][16];
            mirrors = new int[count];
        }
    }

    /** Null to leave the arm out, for an invisible player. */
    void arm(Affine transform) {
        drawsArm = transform != null;
        if (drawsArm) {
            transform.columnMajor(arm);
        }
    }

    void part(int i, Affine transform, int mirror) {
        transform.columnMajor(parts[i]);
        mirrors[i] = mirror;
    }

    /** Where the arm model is drawn, with its own pivot and lean, or null for an invisible player. */
    public float[] arm() {
        return drawsArm ? arm : null;
    }

    public int parts() {
        return parts.length;
    }

    public float[] part(int i) {
        return parts[i];
    }

    public KnifeModel model() {
        return model;
    }

    public String texture() {
        return texture(model);
    }

    /** The part is a knife's blade, drawn as the finish's three layers instead of with the texture. */
    public boolean isFinished(int part) {
        return model.isKnife() && mesh.parts.get(part).tint;
    }

    /** The silicone case: translucent, bent and rim lit, never glinting. */
    public boolean isSilicone() {
        return bend != null;
    }

    public boolean glint() {
        return glint;
    }

    public void emit(int part, LitQuadSink sink) {
        mesh.parts.get(part).emit(sink, mirrors[part]);
    }

    /** Layer 0 is lit and opaque, layers 1 and 2 full bright and alpha blended without writing depth. */
    public void emitLayer(int part, int layer, LitQuadSink sink) {
        finish.emitLayer(mesh.parts.get(part), layer, time, mirrors[part], sink);
    }

    /** The glint texture is mapped by the vertex position, with the glint's own texture scale and scroll. */
    public void emitGlint(int part, LitQuadSink sink) {
        mesh.parts.get(part).emitGlint(sink, mirrors[part]);
    }

    /** Camera is the viewer in the part's frame, or null to light the case head-on. */
    public void emitSilicone(int part, float[] camera, LitQuadSink sink) {
        SiliconeBend.emit(mesh.parts.get(part), bend, mirrors[part], camera, sink);
    }
}
