package cc.recte.module.impl.overlay;

import cc.recte.platform.Renderer;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;

/**
 * A crosshair shape rasterized per screen pixel, so its edges stay anti-aliased at any angle and pixel-sharp when
 * upright. The Renderer can neither rotate nor take uploaded textures, so the coverage is drawn as runs of equal alpha
 * along each pixel row. Shapes are in GUI pixels around the crosshair center; straight edges snap to screen pixels.
 */
public final class CrosshairMask {
    /** Mask pixels per GUI pixel at most; larger GUI scales give each mask pixel several screen pixels. */
    private static final int MAX_DENSITY = 4;
    private static final int MARGIN = 2;

    private final CrosshairStyle style;
    private final int size;
    private final int thickness;
    private final boolean outline;
    private final int guiScale;
    /** Screen pixels per mask pixel. */
    private final int pixelSpan;
    /** Mask pixels per GUI pixel. */
    private final double density;
    /** Width and height of the mask; odd when the shape is centered on a pixel rather than between pixels. */
    private final int extent;
    private final Area fill;
    /** The fill grown by the outline width, or null without an outline. */
    private final Area grown;
    private final BufferedImage fillImage;
    private final BufferedImage grownImage;
    private final Runs fillRuns = new Runs();
    private final Runs outlineRuns = new Runs();
    private double rasterizedAngle = Double.NaN;

    public CrosshairMask(CrosshairStyle style, int size, int thickness, boolean outline, int guiScale) {
        this.style = style;
        this.size = size;
        this.thickness = thickness;
        this.outline = outline;
        this.guiScale = guiScale;
        pixelSpan = (guiScale + MAX_DENSITY - 1) / MAX_DENSITY;
        density = (double) guiScale / pixelSpan;
        long strokePixels = Math.max(1, Math.round(thickness * density));
        double stroke = strokePixels / density;
        boolean onPixel = style == CrosshairStyle.CROSS && strokePixels % 2 == 1;
        double outlineWidth = outline ? Math.min(1, Math.max(1, Math.round(0.65 * density)) / density) : 0;
        double reach = Math.max(size + stroke / 2, size / 2.0 + stroke) + outlineWidth;
        extent = 2 * ((int) Math.ceil(reach * density) + MARGIN) + (onPixel ? 1 : 0);
        fill = shape(stroke, onPixel ? 0.5 : 0);
        fillImage = new BufferedImage(extent, extent, BufferedImage.TYPE_INT_ARGB);
        if (outline) {
            grown = new Area(fill);
            BasicStroke contour = new BasicStroke((float) (2 * outlineWidth), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
            grown.add(new Area(contour.createStrokedShape(fill)));
            grownImage = new BufferedImage(extent, extent, BufferedImage.TYPE_INT_ARGB);
        } else {
            grown = null;
            grownImage = null;
        }
    }

    public boolean matches(CrosshairStyle style, int size, int thickness, boolean outline, int guiScale) {
        return this.style == style && this.size == size && this.thickness == thickness && this.outline == outline
                && this.guiScale == guiScale;
    }

    /**
     * Draws the shape turned by the angle (radians, clockwise on screen) around the GUI point, outline first in
     * black. Both take the color's alpha.
     */
    public void draw(Renderer renderer, float centerX, float centerY, double angle, int argb) {
        int alpha = argb >>> 24;
        if (alpha == 0) {
            return;
        }
        if (angle != rasterizedAngle) {
            rasterize(angle);
            rasterizedAngle = angle;
        }
        double centerOffset = (extent & 1) * 0.5;
        int originX = (int) Math.round(centerX * density - centerOffset) - extent / 2;
        int originY = (int) Math.round(centerY * density - centerOffset) - extent / 2;
        renderer.pushTransform();
        renderer.scale(1f / guiScale, 1f / guiScale);
        drawRuns(renderer, outlineRuns, originX, originY, alpha, 0);
        drawRuns(renderer, fillRuns, originX, originY, alpha, argb & 0xFFFFFF);
        renderer.popTransform();
    }

    private void drawRuns(Renderer renderer, Runs runs, int originX, int originY, int alpha, int rgb) {
        int[] data = runs.data;
        for (int i = 0; i < runs.length; i += Runs.STRIDE) {
            int runAlpha = (alpha * data[i + 3] + 127) / 255;
            if (runAlpha == 0) {
                continue;
            }
            renderer.rect((originX + data[i + 1]) * pixelSpan, (originY + data[i]) * pixelSpan,
                    data[i + 2] * pixelSpan, pixelSpan, runAlpha << 24 | rgb);
        }
    }

    private void rasterize(double angle) {
        int[] fillPixels = paint(fillImage, fill, angle);
        if (grown == null) {
            fillRuns.collect(fillPixels, null, extent);
            return;
        }
        int[] grownPixels = paint(grownImage, grown, angle);
        fillRuns.collect(fillPixels, null, extent);
        outlineRuns.collect(grownPixels, fillPixels, extent);
    }

    private int[] paint(BufferedImage image, Shape shape, double angle) {
        int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        Arrays.fill(pixels, 0);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // Without PURE, Java2D nudges edges toward pixel centers and the snapped geometry blurs.
            graphics.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graphics.translate(extent / 2.0, extent / 2.0);
            graphics.rotate(angle);
            graphics.scale(density, density);
            graphics.setColor(Color.WHITE);
            graphics.fill(shape);
        } finally {
            graphics.dispose();
        }
        return pixels;
    }

    private Area shape(double stroke, double centerOffset) {
        switch (style) {
            case CROSS:
                return cross(stroke, centerOffset);
            case DOT:
                double radius = Math.max(1, size / 3.0);
                return new Area(new Ellipse2D.Double(-radius, -radius, 2 * radius, 2 * radius));
            case HEART:
                return fit(heart(), size);
            case STAR:
                return fit(star(), size);
            case CROWN:
                return fit(crown(), size);
            default:
                throw new IllegalArgumentException("No shape for crosshair style " + style);
        }
    }

    /** Four arms around an open center. Arm ends land on screen pixel edges. */
    private Area cross(double stroke, double centerOffset) {
        double gap = snap(Math.max(1, size * 0.3), centerOffset);
        double arm = snap(size, centerOffset);
        double half = stroke / 2;
        Area cross = new Area(new Rectangle2D.Double(-arm, -half, arm - gap, stroke));
        cross.add(new Area(new Rectangle2D.Double(gap, -half, arm - gap, stroke)));
        cross.add(new Area(new Rectangle2D.Double(-half, gap, stroke, arm - gap)));
        cross.add(new Area(new Rectangle2D.Double(-half, -arm, stroke, arm - gap)));
        return cross;
    }

    private double snap(double length, double centerOffset) {
        return (Math.round(length * density - centerOffset) + centerOffset) / density;
    }

    /** Centers the outline on its bounds and scales it so its farthest point is the given radius away. */
    private static Area fit(Shape outline, double radius) {
        Rectangle2D bounds = outline.getBounds2D();
        Area area = new Area(outline);
        area.transform(AffineTransform.getTranslateInstance(-bounds.getCenterX(), -bounds.getCenterY()));
        double farthest = 0;
        double[] point = new double[6];
        for (PathIterator it = area.getPathIterator(null, 0.001); !it.isDone(); it.next()) {
            if (it.currentSegment(point) != PathIterator.SEG_CLOSE) {
                farthest = Math.max(farthest, Math.hypot(point[0], point[1]));
            }
        }
        area.transform(AffineTransform.getScaleInstance(radius / farthest, radius / farthest));
        return area;
    }

    /** The classic parametric heart, point down. */
    private static Shape heart() {
        Path2D.Double path = new Path2D.Double();
        int points = 160;
        for (int i = 0; i < points; i++) {
            double t = i * 2 * Math.PI / points;
            double sin = Math.sin(t);
            double x = 16 * sin * sin * sin;
            double y = -(13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t));
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }

    /** Five points up, inner corners at 0.46 of the outer radius. */
    private static Shape star() {
        Path2D.Double path = new Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            double radius = i % 2 == 0 ? 1 : 0.46;
            double x = Math.cos(angle) * radius;
            double y = Math.sin(angle) * radius;
            if (i == 0) {
                path.moveTo(x, y);
            } else {
                path.lineTo(x, y);
            }
        }
        path.closePath();
        return path;
    }

    /** Three spikes with round jewels on a separate band. */
    private static Shape crown() {
        Path2D.Double spikes = new Path2D.Double();
        spikes.moveTo(-0.9, 0.45);
        spikes.lineTo(-0.9, -0.4);
        spikes.lineTo(-0.45, 0.05);
        spikes.lineTo(0, -0.62);
        spikes.lineTo(0.45, 0.05);
        spikes.lineTo(0.9, -0.4);
        spikes.lineTo(0.9, 0.45);
        spikes.closePath();
        Area crown = new Area(spikes);
        crown.add(new Area(new Rectangle2D.Double(-0.9, 0.55, 1.8, 0.32)));
        double[][] jewels = {{-0.9, -0.5}, {0, -0.72}, {0.9, -0.5}};
        for (double[] jewel : jewels) {
            crown.add(new Area(new Ellipse2D.Double(jewel[0] - 0.14, jewel[1] - 0.14, 0.28, 0.28)));
        }
        return crown;
    }

    /** Row-major runs of equal coverage: row, first column, length, coverage (1..255). */
    private static final class Runs {
        static final int STRIDE = 4;

        int[] data = new int[256 * STRIDE];
        int length;

        /** Coverage is the alpha of each pixel, minus the alpha of the same pixel in {@code under} when given. */
        void collect(int[] pixels, int[] under, int extent) {
            length = 0;
            for (int row = 0; row < extent; row++) {
                int start = 0;
                int value = 0;
                for (int column = 0; column <= extent; column++) {
                    int coverage = 0;
                    if (column < extent) {
                        int index = row * extent + column;
                        coverage = (pixels[index] >>> 24) - (under == null ? 0 : under[index] >>> 24);
                        coverage = Math.max(0, coverage);
                    }
                    if (coverage != value) {
                        if (value > 0) {
                            add(row, start, column - start, value);
                        }
                        start = column;
                        value = coverage;
                    }
                }
            }
        }

        private void add(int row, int column, int count, int coverage) {
            if (length + STRIDE > data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[length] = row;
            data[length + 1] = column;
            data[length + 2] = count;
            data[length + 3] = coverage;
            length += STRIDE;
        }
    }
}
