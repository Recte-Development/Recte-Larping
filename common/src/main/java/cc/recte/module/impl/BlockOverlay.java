package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.world.SelectionGlide;
import cc.recte.module.impl.world.SelectionShape;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * Replaces the outline of the block the player already targets with glowing edges and an optional fill that glide
 * between targets. Versions draw what {@link #emitEdges} and {@link #emitFill} produce with depth testing, so the
 * overlay never shows through other blocks.
 */
public final class BlockOverlay extends Module {
    /** Accent color of the default click GUI theme, which Color Mode "Theme" follows. */
    private static final int THEME_ACCENT = 0xFFEAEAEA;
    /** How far the drawn box sits outside the shape, as vanilla's outline does, so it does not fight the faces. */
    private static final double INFLATE = 0.002;

    private final NumberSetting transition = add(new NumberSetting("Transition",
            "Time to glide to another block, in milliseconds; 0 is instant", 240, 0, 300, 10));
    private final ModeSetting colorMode = add(new ModeSetting("Color Mode",
            "Use your interface accent or a custom color", "Theme", "Theme", "Custom"));
    private final ColorSetting color = add(new ColorSetting("Color", "Custom highlight color", 0xFFEAEAEA));
    private final NumberSetting outlineOpacity = add(new NumberSetting("Outline Opacity",
            "Outline visibility", 0.85, 0.1, 1, 0.05));
    private final NumberSetting outlineThickness = add(new NumberSetting("Outline Thickness",
            "Stroke width in blocks", 0.015, 0.005, 0.05, 0.005));
    private final BooleanSetting fill = add(new BooleanSetting("Fill", "Subtle tint over the selected shape", true));
    private final NumberSetting fillOpacity = add(new NumberSetting("Fill Opacity",
            "Keep the block texture visible", 0.15, 0.01, 0.3, 0.01));
    private final NumberSetting glow = add(new NumberSetting("Glow",
            "Soft edge halo around the outline", 1.5, 0, 1.5, 0.05));

    private final SelectionGlide glide = new SelectionGlide();
    private final double[] targetBox = new double[6];
    private final double[] drawn = new double[6];
    private SelectionShape shape;

    public BlockOverlay() {
        super("Block Overlay", "Highlight the block you aim at", Category.VISUALS);
        color.visibleWhen(() -> colorMode.is("Custom"));
        fillOpacity.visibleWhen(fill::isOn);
    }

    @Override
    protected void onEnable() {
        clear();
    }

    @Override
    protected void onDisable() {
        clear();
    }

    /**
     * Forgets the current box so the next target fades in where it is, for example when the world changes or the
     * target's shape is too complex and keeps the vanilla outline.
     */
    public void clear() {
        glide.reset();
        shape = null;
    }

    /**
     * Glides toward the targeted shape with its coordinates offset by (x, y, z), or fades out when target is null.
     * Returns whether there is anything to draw this frame.
     */
    public boolean update(SelectionShape target, double x, double y, double z, double nowSeconds) {
        double[] goal = null;
        if (target != null) {
            shape = target;
            double[] bounds = target.bounds();
            for (int i = 0; i < 6; i++) {
                targetBox[i] = bounds[i] + (i % 3 == 0 ? x : i % 3 == 1 ? y : z);
            }
            goal = targetBox;
        }
        double[] box = glide.update(goal, nowSeconds, transition.get() / 1000);
        if (box == null || shape == null || glide.alpha() <= 0.001) {
            return false;
        }
        for (int i = 0; i < 6; i++) {
            drawn[i] = i < 3 ? box[i] - INFLATE : box[i] + INFLATE;
        }
        return true;
    }

    /**
     * Writes the outline as camera-facing ribbons, four vertices per quad in world coordinates, for additive
     * blending. The camera position orients the ribbons. Call after {@link #update} returned true.
     */
    public void emitEdges(QuadConsumer out, double cameraX, double cameraY, double cameraZ) {
        double edgeAlpha = glide.alpha() * outlineOpacity.get();
        int core = withAlpha(color(), edgeAlpha);
        double haloAmount = glow.get();
        int halo = withAlpha(color(), edgeAlpha * haloAmount * 0.09);
        int outerHalo = withAlpha(halo, 0.35);
        double width = outlineThickness.get();
        double[] edges = shape.edges();
        for (int i = 0; i < edges.length; i += 6) {
            double ax = lerp(drawn[0], drawn[3], edges[i]);
            double ay = lerp(drawn[1], drawn[4], edges[i + 1]);
            double az = lerp(drawn[2], drawn[5], edges[i + 2]);
            double bx = lerp(drawn[0], drawn[3], edges[i + 3]);
            double by = lerp(drawn[1], drawn[4], edges[i + 4]);
            double bz = lerp(drawn[2], drawn[5], edges[i + 5]);
            if (haloAmount > 0) {
                ribbon(out, ax, ay, az, bx, by, bz, width * 3, halo, cameraX, cameraY, cameraZ);
                ribbon(out, ax, ay, az, bx, by, bz, width * 5, outerHalo, cameraX, cameraY, cameraZ);
            }
            ribbon(out, ax, ay, az, bx, by, bz, width, core, cameraX, cameraY, cameraZ);
        }
    }

    /**
     * Writes the fill as the outward faces of the shape's boxes, counter-clockwise seen from outside, for alpha
     * blending with back faces culled. Writes nothing while Fill is off.
     */
    public void emitFill(QuadConsumer out) {
        if (!fill.isOn()) {
            return;
        }
        int tint = withAlpha(color(), glide.alpha() * fillOpacity.get());
        double[] boxes = shape.boxes();
        for (int i = 0; i < boxes.length; i += 6) {
            double x0 = lerp(drawn[0], drawn[3], boxes[i]);
            double y0 = lerp(drawn[1], drawn[4], boxes[i + 1]);
            double z0 = lerp(drawn[2], drawn[5], boxes[i + 2]);
            double x1 = lerp(drawn[0], drawn[3], boxes[i + 3]);
            double y1 = lerp(drawn[1], drawn[4], boxes[i + 4]);
            double z1 = lerp(drawn[2], drawn[5], boxes[i + 5]);
            quad(out, tint, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
            quad(out, tint, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
            quad(out, tint, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
            quad(out, tint, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
            quad(out, tint, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
            quad(out, tint, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
        }
    }

    private int color() {
        return colorMode.is("Custom") ? color.argb() : THEME_ACCENT;
    }

    private static void ribbon(QuadConsumer out, double ax, double ay, double az, double bx, double by, double bz,
                               double width, int argb, double cameraX, double cameraY, double cameraZ) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double tx = cameraX - ax;
        double ty = cameraY - ay;
        double tz = cameraZ - az;
        // Perpendicular to the edge and to the view of it, so the ribbon faces the camera.
        double sx = dy * tz - dz * ty;
        double sy = dz * tx - dx * tz;
        double sz = dx * ty - dy * tx;
        double length = Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (length < 1e-8) {
            return;
        }
        double scale = width / (2 * length);
        sx *= scale;
        sy *= scale;
        sz *= scale;
        out.vertex(ax + sx, ay + sy, az + sz, argb);
        out.vertex(bx + sx, by + sy, bz + sz, argb);
        out.vertex(bx - sx, by - sy, bz - sz, argb);
        out.vertex(ax - sx, ay - sy, az - sz, argb);
    }

    private static void quad(QuadConsumer out, int argb, double x0, double y0, double z0, double x1, double y1,
                             double z1, double x2, double y2, double z2, double x3, double y3, double z3) {
        out.vertex(x0, y0, z0, argb);
        out.vertex(x1, y1, z1, argb);
        out.vertex(x2, y2, z2, argb);
        out.vertex(x3, y3, z3, argb);
    }

    private static int withAlpha(int argb, double factor) {
        int alpha = (int) Math.round((argb >>> 24) * Math.max(0, Math.min(1, factor)));
        return alpha << 24 | argb & 0xFFFFFF;
    }

    private static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    /** Receives overlay vertices, four per quad. */
    public interface QuadConsumer {
        void vertex(double x, double y, double z, int argb);
    }
}
