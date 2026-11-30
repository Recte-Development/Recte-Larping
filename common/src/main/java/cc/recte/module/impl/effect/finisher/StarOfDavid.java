package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectSound;

/**
 * The body rises inside a double helix, then its six parts stretch into thin bars that become the edges of two
 * interlocking triangles hovering above the death spot, turned to face the viewer, before they fade.
 */
public final class StarOfDavid extends Finisher {
    public static final int PRIMARY = 0xFF7EAFFF;
    public static final int SECONDARY = 0xFFE9F6FF;
    private static final float ASSEMBLE = 0.85f;
    /** Corners' distance from the hexagram's center, in blocks. */
    private static final float RADIUS = 1.02f;
    /** The corners from the top clockwise, as seen by the viewer: across to the right, and up. */
    private static final float[] CORNER_ACROSS = new float[6];
    private static final float[] CORNER_UP = new float[6];
    /** The edge each part becomes: the head, body and right arm make the upward triangle. */
    private static final int[] EDGE_FROM = {0, 2, 4, 1, 3, 5};
    private static final int[] EDGE_TO = {2, 4, 0, 3, 5, 1};
    /** Each part's box in blocks before the model scale, as width, height and depth; slim arms are narrower. */
    private static final float[][] BOX = {{0.5f, 0.5f, 0.5f}, {0.5f, 0.75f, 0.25f}, {0.25f, 0.75f, 0.25f},
            {0.25f, 0.75f, 0.25f}, {0.25f, 0.75f, 0.25f}, {0.25f, 0.75f, 0.25f}};
    private static final float SLIM_ARM_WIDTH = 0.1875f;

    static {
        for (int k = 0; k < 6; k++) {
            double angle = k * Math.PI / 3 - HALF_PI;
            CORNER_ACROSS[k] = (float) Math.cos(angle);
            CORNER_UP[k] = (float) -Math.sin(angle);
        }
    }

    /** The plane the star lies in this frame: across, up and toward the viewer. */
    private float rightX, rightY, rightZ;
    private float upX, upY, upZ;
    private float normalX, normalY, normalZ;
    private double hoverX, hoverY, hoverZ;

    public StarOfDavid(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(1.85f, EffectSound.AMETHYST_RESONATE, 1.25f);
    }

    @Override
    public float duration() {
        return 4.6f;
    }

    @Override
    public EffectSound openingSound() {
        return EffectSound.AMETHYST_RESONATE;
    }

    @Override
    void paint(Paint p, float t) {
        float assembly = smooth((t - ASSEMBLE) / 1f);
        float alpha = smooth((4.6f - t) / 0.75f);
        float lift = 1.7f * smooth(t / ASSEMBLE);
        hoverX = originX;
        hoverY = originY + 2.75 + 0.045 * Math.sin(2.4 * Math.max(0f, t - 1.85f));
        hoverZ = originZ;
        face(p.frame);
        for (BodyPart part : BodyPart.values()) {
            drawPart(p, part, assembly, lift, alpha);
        }

        float opening = window(t, 0f, 1.55f) * p.fade;
        p.ring(originX, originY + 0.04, originZ, 0.65f + 0.2f * (float) Math.sin(3 * t), 0.025f,
                Colors.scaleAlpha(primary, opening));
        if (opening > 0f) {
            for (int strand = 0; strand < 2; strand++) {
                helixStrand(p, t, strand, lift, opening);
            }
        }
        float flare = window(t, 1.75f, 2.5f);
        float glow = assembly * alpha * p.fade * (0.6f + 0.12f * (float) Math.sin(4 * t) + 0.35f * flare);
        for (int i = 0; i < 6; i++) {
            drawEdge(p, i, t, assembly, flare, glow);
        }
        float halo = (0.6f * assembly + 0.4f * flare) * alpha * p.fade;
        p.ring(hoverX, hoverY, hoverZ, rightX, rightY, rightZ, upX, upY, upZ, 1.173f + 0.18f * flare, 0.018f,
                Colors.scaleAlpha(primary, 0.55f * halo));
        float tau = t - 3.8f;
        if (tau >= 0f) {
            float scatter = window(tau, 0f, 0.8f) * p.fade;
            for (int i = 0; i < 24; i++) {
                float angle = TWO_PI * random(700 + i);
                float r = 1.02f + tau * (0.4f + random(730 + i));
                float across = (float) Math.cos(angle) * r;
                float up = (float) Math.sin(angle) * r;
                p.spark(hoverX + rightX * across + upX * up, hoverY + rightY * across + upY * up,
                        hoverZ + rightZ * across + upZ * up, 0.025f, angle, Colors.scaleAlpha(secondary, scatter));
            }
        }
    }

    /**
     * Turns the star's plane toward the eye: its normal points from the hover point to the eye and its across axis
     * follows the screen's right as closely as the plane allows.
     */
    private void face(EffectFrame frame) {
        double nx = frame.cameraX - hoverX;
        double ny = frame.cameraY - hoverY;
        double nz = frame.cameraZ - hoverZ;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1e-5) {
            nx = frame.rightY * frame.upZ - frame.rightZ * frame.upY;
            ny = frame.rightZ * frame.upX - frame.rightX * frame.upZ;
            nz = frame.rightX * frame.upY - frame.rightY * frame.upX;
            length = Math.sqrt(nx * nx + ny * ny + nz * nz);
        }
        normalX = (float) (nx / length);
        normalY = (float) (ny / length);
        normalZ = (float) (nz / length);
        float along = frame.rightX * normalX + frame.rightY * normalY + frame.rightZ * normalZ;
        float rx = frame.rightX - normalX * along;
        float ry = frame.rightY - normalY * along;
        float rz = frame.rightZ - normalZ * along;
        float rightLength = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        if (rightLength < 1e-5f) {
            // The screen's right points along the normal: take the horizontal axis across the normal instead.
            rx = normalZ;
            ry = 0f;
            rz = -normalX;
            rightLength = Math.max(1e-5f, (float) Math.sqrt(rx * rx + rz * rz));
        }
        rightX = rx / rightLength;
        rightY = ry / rightLength;
        rightZ = rz / rightLength;
        upX = normalY * rightZ - normalZ * rightY;
        upY = normalZ * rightX - normalX * rightZ;
        upZ = normalX * rightY - normalY * rightX;
    }

    /**
     * A part rises with the body laid out in the star's plane, then slides to the middle of its edge, turning and
     * stretching into a bar as long as the edge. The two triangles sit just in front of and behind the plane.
     */
    private void drawPart(Paint p, BodyPart part, float assembly, float lift, float alpha) {
        int i = part.ordinal();
        float side = i < 3 ? 0.035f : -0.035f;
        float centerAcross = RADIUS * (CORNER_ACROSS[EDGE_FROM[i]] + CORNER_ACROSS[EDGE_TO[i]]) * 0.5f;
        float centerUp = RADIUS * (CORNER_UP[EDGE_FROM[i]] + CORNER_UP[EDGE_TO[i]]) * 0.5f;
        double startX = originX + rightX * lateral[i] + upX * (restY[i] - 1.05);
        double startY = originY + 1.05 + lift + rightY * lateral[i] + upY * (restY[i] - 1.05);
        double startZ = originZ + rightZ * lateral[i] + upZ * (restY[i] - 1.05);
        float bulge = (float) Math.sin(Math.PI * assembly) * 0.18f * (i < 3 ? 1f : -1f);
        double x = startX + (at(hoverX, rightX, upX, normalX, centerAcross, centerUp, side) - startX) * assembly
                + normalX * bulge;
        double y = startY + (at(hoverY, rightY, upY, normalY, centerAcross, centerUp, side) - startY) * assembly
                + normalY * bulge;
        double z = startZ + (at(hoverZ, rightZ, upZ, normalZ, centerAcross, centerUp, side) - startZ) * assembly
                + normalZ * bulge;

        float dAcross = CORNER_ACROSS[EDGE_TO[i]] - CORNER_ACROSS[EDGE_FROM[i]];
        float dUp = CORNER_UP[EDGE_TO[i]] - CORNER_UP[EDGE_FROM[i]];
        float edgeLength = RADIUS * (float) Math.sqrt(dAcross * dAcross + dUp * dUp);
        // The box's long axis points down the model, which faces the viewer; this turn lays it along the edge.
        float turn = (float) Math.atan2(-dAcross, -dUp) * assembly;
        float cos = (float) Math.cos(turn);
        float sin = (float) Math.sin(turn);
        // The part's orientation as columns: the box's x, y and z axes before the model scale flips x and y.
        float c0x = -cos * rightX + sin * upX;
        float c0y = -cos * rightY + sin * upY;
        float c0z = -cos * rightZ + sin * upZ;
        float c1x = sin * rightX + cos * upX;
        float c1y = sin * rightY + cos * upY;
        float c1z = sin * rightZ + cos * upZ;
        float rotY = (float) Math.asin(Math.max(-1f, Math.min(1f, -normalX)));
        float rotX;
        float rotZ;
        if (Math.abs(normalX) < 0.99999f) {
            rotX = (float) Math.atan2(normalY, -normalZ);
            rotZ = (float) Math.atan2(-c1x, c0x);
        } else {
            rotX = (float) Math.atan2(c1z, c1y);
            rotZ = 0f;
        }

        float[] box = BOX[i];
        float width = avatar.slim && (part == BodyPart.RIGHT_ARM || part == BodyPart.LEFT_ARM) ? SLIM_ARM_WIDTH
                : box[0];
        float thickness = part == BodyPart.BODY ? 0.22f : 0.18f;
        float stretchX = 1f + (thickness / (width * 0.9375f) - 1f) * assembly;
        float stretchY = 1f + (edgeLength / (box[1] * 0.9375f) - 1f) * assembly;
        float stretchZ = 1f + (0.14f / (box[2] * 0.9375f) - 1f) * assembly;
        // Yaw pi leaves the part rotations as the whole turn.
        p.mesh.part(avatar, part, x, y, z, (float) Math.PI, rotX, rotY, rotZ, 1f, stretchX, stretchY, stretchZ,
                Colors.scaleAlpha(Colors.WHITE, alpha * p.fade));
    }

    /**
     * An edge of light growing out from its middle, a star at its first corner and three motes running along it a
     * little in front of the plane.
     */
    private void drawEdge(Paint p, int i, float t, float assembly, float flare, float glow) {
        float side = i < 3 ? 0.035f : -0.035f;
        float fromAcross = RADIUS * CORNER_ACROSS[EDGE_FROM[i]];
        float fromUp = RADIUS * CORNER_UP[EDGE_FROM[i]];
        float toAcross = RADIUS * CORNER_ACROSS[EDGE_TO[i]];
        float toUp = RADIUS * CORNER_UP[EDGE_TO[i]];
        float midAcross = (fromAcross + toAcross) * 0.5f;
        float midUp = (fromUp + toUp) * 0.5f;
        float aAcross = midAcross + (fromAcross - midAcross) * assembly;
        float aUp = midUp + (fromUp - midUp) * assembly;
        float bAcross = midAcross + (toAcross - midAcross) * assembly;
        float bUp = midUp + (toUp - midUp) * assembly;
        double ax = at(hoverX, rightX, upX, normalX, aAcross, aUp, side);
        double ay = at(hoverY, rightY, upY, normalY, aAcross, aUp, side);
        double az = at(hoverZ, rightZ, upZ, normalZ, aAcross, aUp, side);
        double bx = at(hoverX, rightX, upX, normalX, bAcross, bUp, side);
        double by = at(hoverY, rightY, upY, normalY, bAcross, bUp, side);
        double bz = at(hoverZ, rightZ, upZ, normalZ, bAcross, bUp, side);
        p.beam(ax, ay, az, bx, by, bz, 0.065f, 0.065f, glow, glow);
        p.spark(at(hoverX, rightX, upX, normalX, fromAcross, fromUp, side),
                at(hoverY, rightY, upY, normalY, fromAcross, fromUp, side),
                at(hoverZ, rightZ, upZ, normalZ, fromAcross, fromUp, side),
                0.07f + 0.055f * flare, t + i, Colors.scaleAlpha(secondary, glow));
        for (int k = 0; k < 3; k++) {
            float f = (0.45f * t + 0.13f * i + k / 3f) % 1f;
            p.spark(ax + (bx - ax) * f + normalX * 0.13f, ay + (by - ay) * f + normalY * 0.13f,
                    az + (bz - az) * f + normalZ * 0.13f, 0.025f, 0f, Colors.scaleAlpha(secondary, 0.7f * glow));
        }
    }

    private void helixStrand(Paint p, float t, int strand, float lift, float alpha) {
        double lastX = 0;
        double lastY = 0;
        double lastZ = 0;
        float lastAlpha = 0f;
        for (int j = 0; j <= 30; j++) {
            float u = j / 30f;
            double angle = 3 * Math.PI * u + 4 * t + strand * Math.PI;
            double x = originX + 0.52 * Math.cos(angle);
            double y = originY + lift + 1.8 * u;
            double z = originZ + 0.52 * Math.sin(angle);
            float a = alpha * (float) Math.sin(Math.PI * u);
            if (j > 0) {
                p.beam(lastX, lastY, lastZ, x, y, z, 0.025f, 0.025f, lastAlpha, a);
            }
            lastX = x;
            lastY = y;
            lastZ = z;
            lastAlpha = a;
        }
    }

    /** One coordinate of the point {@code across} and {@code up} from the hover point, {@code depth} toward the eye. */
    private static double at(double hover, float right, float up, float normal, float across, float upward,
                             float depth) {
        return hover + right * across + up * upward + normal * depth;
    }
}
