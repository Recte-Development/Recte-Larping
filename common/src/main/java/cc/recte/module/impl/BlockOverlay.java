package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.overlay.Accent;
import cc.recte.module.impl.world.SelectionGlide;
import cc.recte.module.impl.world.SelectionShape;
import cc.recte.module.impl.world.WorldShaders;
import cc.recte.platform.Services;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * Replaces the outline of the block the player already targets with glowing edges and an optional fill that glide
 * between targets. Versions draw what {@link #emitEdges} and {@link #emitFill} produce with depth testing, so the
 * overlay never shows through other blocks, and blur what {@link #emitGlow} produces into a bloom over the scene.
 */
public final class BlockOverlay extends Module {
    /** How far the drawn box sits outside the shape, as vanilla's outline does, so it does not fight the faces. */
    private static final double INFLATE = 0.002;
    /** A camera that moves further than this between frames, in blocks, has teleported: the box starts over. */
    private static final double TELEPORT_DISTANCE = 8;

    private final NumberSetting transition = add(new NumberSetting("Transition",
            "Time to glide to another block, in milliseconds; 0 is instant", 240, 0, 300, 10));
    private final ModeSetting colorMode = add(new ModeSetting("Color Mode",
            "Use your interface accent or a custom color", "Theme", "Theme", "Custom"));
    private final ColorSetting color = add(new ColorSetting("Color", "Custom highlight color", 0xFFEAEAEA));
    private final NumberSetting outlineOpacity = add(new NumberSetting("Outline Opacity",
            "Outline visibility", 0.85, 0.1, 1, 0.05).displayAsPercent());
    private final NumberSetting outlineThickness = add(new NumberSetting("Outline Thickness",
            "Stroke width in blocks", 0.015, 0.005, 0.05, 0.005));
    private final BooleanSetting fill = add(new BooleanSetting("Fill", "Subtle tint over the selected shape", true));
    private final NumberSetting fillOpacity = add(new NumberSetting("Fill Opacity",
            "Keep the block texture visible", 0.15, 0.01, 0.3, 0.01).displayAsPercent());
    private final NumberSetting glow = add(new NumberSetting("Glow",
            "Soft edge halo and shared quality-controlled bloom", 1.5, 0, 1.5, 0.05).displayAsPercent());

    private final SelectionGlide glide = new SelectionGlide();
    private final double[] targetBox = new double[6];
    private final double[] drawn = new double[6];
    private SelectionShape shape;
    private Object frameLevel;
    private Object framePlayer;
    private boolean hasCamera;
    private double cameraX;
    private double cameraY;
    private double cameraZ;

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

    @Override
    public String status() {
        if (!isEnabled() || glow.get() <= 0) {
            return "";
        }
        WorldShaders shaders = Services.get(WorldShaders.class);
        if (!shaders.supported()) {
            return "No bloom: this graphics driver cannot run shaders";
        }
        return shaders.shaderPackActive() ? "Bloom paused while a shader pack is in use" : "";
    }

    /**
     * Forgets the current box so the next target fades in where it is, for example when a shape keeps the vanilla
     * outline.
     */
    public void clear() {
        glide.reset();
        shape = null;
        frameLevel = null;
        framePlayer = null;
        hasCamera = false;
    }

    /**
     * Starts a frame and returns whether the overlay replaces the vanilla outline in it. It does not while
     * {@code active} is false (a screen open, the HUD hidden, the window unfocused, or no living player); then it
     * forgets its box. A new level, a new player entity (a respawn) or a teleport of the camera forgets it too.
     * Level and player are compared by identity.
     */
    public boolean beginFrame(Object level, Object player, double cameraX, double cameraY, double cameraZ,
                              boolean active) {
        if (!active) {
            clear();
            return false;
        }
        double dx = cameraX - this.cameraX;
        double dy = cameraY - this.cameraY;
        double dz = cameraZ - this.cameraZ;
        boolean teleported = hasCamera && dx * dx + dy * dy + dz * dz > TELEPORT_DISTANCE * TELEPORT_DISTANCE;
        if (level != frameLevel || player != framePlayer || teleported) {
            clear();
            frameLevel = level;
            framePlayer = player;
        }
        hasCamera = true;
        this.cameraX = cameraX;
        this.cameraY = cameraY;
        this.cameraZ = cameraZ;
        return true;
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
        for (int edge = 0; edge < shape.edges().length; edge += 6) {
            if (haloAmount > 0) {
                edgeRibbon(out, edge, width * 3, halo, cameraX, cameraY, cameraZ);
                edgeRibbon(out, edge, width * 5, outerHalo, cameraX, cameraY, cameraZ);
            }
            edgeRibbon(out, edge, width, core, cameraX, cameraY, cameraZ);
        }
    }

    /** Whether the bloom pass has a glow to draw; call after {@link #update} returned true. */
    public boolean glows() {
        return glow.get() > 0 && glide.alpha() > 0.001;
    }

    /**
     * Writes the source of the bloom: one wide ribbon per edge, as {@link #emitEdges} does, for additive blending
     * into a cleared target that versions blur and add over the scene. Call when {@link #glows} returned true.
     */
    public void emitGlow(QuadConsumer out, double cameraX, double cameraY, double cameraZ) {
        int source = withAlpha(color(), glide.alpha() * outlineOpacity.get() * glow.get() * 0.25);
        double width = outlineThickness.get() * 3;
        for (int edge = 0; edge < shape.edges().length; edge += 6) {
            edgeRibbon(out, edge, width, source, cameraX, cameraY, cameraZ);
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
        return colorMode.is("Custom") ? color.argb() : Accent.PRIMARY;
    }

    /** The ribbon along the edge whose six coordinates start at {@code edge} in the shape's edge list. */
    private void edgeRibbon(QuadConsumer out, int edge, double width, int argb, double cameraX, double cameraY,
                            double cameraZ) {
        double[] edges = shape.edges();
        ribbon(out, lerp(drawn[0], drawn[3], edges[edge]), lerp(drawn[1], drawn[4], edges[edge + 1]),
                lerp(drawn[2], drawn[5], edges[edge + 2]), lerp(drawn[0], drawn[3], edges[edge + 3]),
                lerp(drawn[1], drawn[4], edges[edge + 4]), lerp(drawn[2], drawn[5], edges[edge + 5]), width, argb,
                cameraX, cameraY, cameraZ);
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
