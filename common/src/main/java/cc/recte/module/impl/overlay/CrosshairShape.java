package cc.recte.module.impl.overlay;

import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A crosshair style's outline in GUI pixels around its center, rasterized upright at a screen pixel density into
 * a fill layer and an outline layer. Straight edges of line styles snap to screen pixels, so they stay sharp.
 */
public final class CrosshairShape {
    private static final double MIN_SCALE = 0.5;
    private static final double MAX_SCALE = 8;
    /** Outline width in screen pixels before rounding; at most one GUI pixel. */
    private static final double OUTLINE_PIXELS = 0.65;
    /** A drawn cell is Size / 7 GUI pixels, so the 15-cell drawing spans about twice the radius. */
    private static final double SIZE_PER_CELL = 7;
    /** Scanlines sampled per pixel row; coverage along a scanline is exact. */
    private static final int SUBSAMPLES = 8;
    private static final String SIXTY_SEVEN_FONT = "/assets/recte/fonts/semibold.ttf";
    private static Shape sixtySevenGlyph;

    private final Geometry geometry;
    private final double thickness;
    private final double outlineWidth;
    private final double cellSize;
    /** Odd pixel widths center the shape on a pixel rather than between pixels. */
    private final boolean halfPixelOffset;
    private final Area area;

    public CrosshairShape(Geometry geometry) {
        this.geometry = geometry;
        double scale = geometry.scale;
        long thicknessPixels = Math.max(1, Math.round(geometry.thickness * scale));
        thickness = scale >= 1 ? thicknessPixels / scale : geometry.thickness;
        outlineWidth = geometry.outline ? Math.min(1, Math.max(1, Math.round(OUTLINE_PIXELS * scale)) / scale) : 0;
        double cell = geometry.size / SIZE_PER_CELL;
        long cellPixels = (long) Math.floor(cell * scale + 1e-9);
        cellSize = scale >= 1 && cellPixels >= 1 ? cellPixels / scale : cell;
        halfPixelOffset = geometry.style.hasLineWidth() && thicknessPixels % 2 == 1
                || geometry.style == CrosshairStyle.DRAW_YOUR_OWN && scale >= 1 && cellPixels % 2 == 1;
        area = shape();
    }

    /** Screen pixels per GUI pixel to rasterize at: the drawn density in eighths, from half a pixel to eight. */
    public static double clampScale(double pixelsPerGuiPixel) {
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, Math.round(pixelsPerGuiPixel * 8) / 8.0));
    }

    /** GUI pixels from the center to past the shape's edge, outline included: the room a style needs. */
    public static int extent(CrosshairStyle style, int size, int thickness, boolean outline) {
        double reach = style == CrosshairStyle.DRAW_YOUR_OWN
                ? (DrawingGrid.SIZE / 2.0) * size / SIZE_PER_CELL * Math.sqrt(2)
                : Math.max(size + thickness / 2.0, size / 2.0 + thickness);
        return (int) Math.ceil(reach + (outline ? 1 : 0) + 1);
    }

    public boolean contains(double x, double y) {
        return area.contains(x, y);
    }

    /** The shape at its scale: fill coverage in the top half, the outline ring beneath it in the bottom half. */
    public Raster render() {
        double scale = geometry.scale;
        double reach = (geometry.style == CrosshairStyle.DRAW_YOUR_OWN
                ? DrawingGrid.SIZE * cellSize / 2
                : Math.max(geometry.size + thickness / 2, geometry.size / 2.0 + thickness)) + outlineWidth;
        int width = 2 * ((int) Math.ceil(reach * scale) + 2) + (halfPixelOffset ? 1 : 0);
        float[] fill = coverage(area, width, width);
        float[] grown = fill;
        if (outlineWidth > 0) {
            Area withOutline = new Area(area);
            BasicStroke contour = new BasicStroke((float) (2 * outlineWidth), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
            withOutline.add(new Area(contour.createStrokedShape(area)));
            grown = coverage(withOutline, width, width);
        }
        int layer = width * width;
        int[] pixels = new int[2 * layer];
        for (int i = 0; i < layer; i++) {
            int fillAlpha = alpha(fill[i]);
            int grownAlpha = Math.max(fillAlpha, alpha(grown[i]));
            pixels[i] = fillAlpha << 24 | 0xFFFFFF;
            pixels[layer + i] = grownAlpha - fillAlpha << 24 | 0xFFFFFF;
        }
        return new Raster(width, width, scale, pixels);
    }

    private static int alpha(float coverage) {
        return Math.round(Math.max(0f, Math.min(1f, coverage)) * 255f);
    }

    private Area shape() {
        double size = geometry.size;
        switch (geometry.style) {
            case STAR_OF_DAVID:
                return starOfDavid(size);
            case SIXTY_SEVEN:
                return fit(sixtySevenGlyph(), size);
            case DRAW_YOUR_OWN:
                return drawing();
            case CROSS:
                return cross(size);
            case DOT:
                return circle(Math.max(1, size / 3));
            case HEART:
                return fit(heart(), size);
            case STAR:
                return fit(star(), size);
            case CROWN:
                return fit(crown(), size);
            default:
                throw new IllegalArgumentException("No outline for crosshair style " + geometry.style);
        }
    }

    /** Two stroked triangles; their inner radius snaps down to whole screen pixels. */
    private Area starOfDavid(double size) {
        double inner = Math.max(size - thickness, size / 2) / 2;
        double snapped = Math.floor(inner * geometry.scale) / geometry.scale;
        double radius = geometry.scale >= 1 && snapped > 0 ? snapped : inner;
        double tip = 2 * radius;
        double halfBase = tip * Math.sqrt(3) / 2;
        Path2D.Double triangles = new Path2D.Double();
        triangles.moveTo(0, -tip);
        triangles.lineTo(halfBase, radius);
        triangles.lineTo(-halfBase, radius);
        triangles.closePath();
        triangles.moveTo(0, tip);
        triangles.lineTo(-halfBase, -radius);
        triangles.lineTo(halfBase, -radius);
        triangles.closePath();
        BasicStroke stroke = new BasicStroke((float) thickness, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f);
        return new Area(stroke.createStrokedShape(triangles));
    }

    /** Four arms around an open center; arm ends land on screen pixel edges. */
    private Area cross(double size) {
        double gap = snapToPixel(Math.max(1, size * 0.3));
        double arm = snapToPixel(size);
        double half = thickness / 2;
        Area cross = new Area(new Rectangle2D.Double(-arm, -half, arm - gap, thickness));
        cross.add(new Area(new Rectangle2D.Double(gap, -half, arm - gap, thickness)));
        cross.add(new Area(new Rectangle2D.Double(-half, gap, thickness, arm - gap)));
        cross.add(new Area(new Rectangle2D.Double(-half, -arm, thickness, arm - gap)));
        return cross;
    }

    /** The drawing's set cells as rectangles, merged along each row. */
    private Area drawing() {
        Area cells = new Area();
        double origin = -DrawingGrid.SIZE * cellSize / 2;
        for (int row = 0; row < DrawingGrid.SIZE; row++) {
            for (int column = 0; column < DrawingGrid.SIZE; column++) {
                if (!geometry.drawing.isSet(column, row)) {
                    continue;
                }
                int last = column;
                while (last + 1 < DrawingGrid.SIZE && geometry.drawing.isSet(last + 1, row)) {
                    last++;
                }
                cells.add(new Area(new Rectangle2D.Double(origin + column * cellSize, origin + row * cellSize,
                        (last - column + 1) * cellSize, cellSize)));
                column = last;
            }
        }
        return cells;
    }

    private double snapToPixel(double length) {
        if (geometry.scale < 1) {
            return length;
        }
        double offset = halfPixelOffset ? 0.5 : 0;
        return (Math.round(length * geometry.scale - offset) + offset) / geometry.scale;
    }

    private static Area circle(double radius) {
        return new Area(new Ellipse2D.Double(-radius, -radius, 2 * radius, 2 * radius));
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

    private static Path2D.Double polygon(double... points) {
        Path2D.Double path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.closePath();
        return path;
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
        double[] points = new double[20];
        for (int i = 0; i < 10; i++) {
            double angle = -Math.PI / 2 + i * Math.PI / 5;
            double radius = i % 2 == 0 ? 1 : 0.46;
            points[2 * i] = Math.cos(angle) * radius;
            points[2 * i + 1] = Math.sin(angle) * radius;
        }
        return polygon(points);
    }

    /** Three spikes with round jewels on a separate band. */
    private static Shape crown() {
        Area crown = new Area(polygon(-0.9, 0.45, -0.9, -0.4, -0.45, 0.05, 0, -0.62, 0.45, 0.05, 0.9, -0.4, 0.9, 0.45));
        crown.add(new Area(new Rectangle2D.Double(-0.9, 0.55, 1.8, 0.32)));
        double[][] jewels = {{-0.9, -0.5}, {0, -0.72}, {0.9, -0.5}};
        for (double[] jewel : jewels) {
            crown.add(new Area(new Ellipse2D.Double(jewel[0] - 0.14, jewel[1] - 0.14, 0.28, 0.28)));
        }
        return crown;
    }

    /** The digits "67" set in Inter SemiBold. */
    private static synchronized Shape sixtySevenGlyph() {
        if (sixtySevenGlyph != null) {
            return sixtySevenGlyph;
        }
        try (InputStream in = CrosshairShape.class.getResourceAsStream(SIXTY_SEVEN_FONT)) {
            if (in == null) {
                throw new IllegalStateException("Font not found on the classpath: " + SIXTY_SEVEN_FONT);
            }
            Font font = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(100f);
            sixtySevenGlyph = font.createGlyphVector(new FontRenderContext(null, true, true), "67").getOutline();
            return sixtySevenGlyph;
        } catch (IOException | FontFormatException e) {
            throw new IllegalStateException("Cannot read font " + SIXTY_SEVEN_FONT, e);
        }
    }

    /** Coverage, 0 to 1, of each pixel of a width x height grid centered on the shape's center. */
    private float[] coverage(Area shape, int width, int height) {
        AffineTransform toPixels = new AffineTransform();
        toPixels.translate(width / 2.0, height / 2.0);
        toPixels.scale(geometry.scale, geometry.scale);
        PathIterator path = shape.getPathIterator(toPixels, 0.02);
        boolean evenOdd = path.getWindingRule() == PathIterator.WIND_EVEN_ODD;
        List<double[]> edges = new ArrayList<double[]>();
        double[] point = new double[6];
        double startX = 0;
        double startY = 0;
        double lastX = 0;
        double lastY = 0;
        for (; !path.isDone(); path.next()) {
            switch (path.currentSegment(point)) {
                case PathIterator.SEG_MOVETO:
                    startX = lastX = point[0];
                    startY = lastY = point[1];
                    break;
                case PathIterator.SEG_LINETO:
                    addEdge(edges, lastX, lastY, point[0], point[1]);
                    lastX = point[0];
                    lastY = point[1];
                    break;
                case PathIterator.SEG_CLOSE:
                    addEdge(edges, lastX, lastY, startX, startY);
                    lastX = startX;
                    lastY = startY;
                    break;
                default:
                    throw new IllegalStateException("A flattened path holds only lines");
            }
        }
        float[] coverage = new float[width * height];
        final double[] crossings = new double[edges.size()];
        int[] directions = new int[edges.size()];
        Integer[] order = new Integer[edges.size()];
        for (int sample = 0; sample < height * SUBSAMPLES; sample++) {
            double y = (sample + 0.5) / SUBSAMPLES;
            int count = 0;
            for (double[] edge : edges) {
                if (y >= edge[1] && y < edge[3]) {
                    crossings[count] = edge[0] + (y - edge[1]) / (edge[3] - edge[1]) * (edge[2] - edge[0]);
                    directions[count] = (int) edge[4];
                    order[count] = count;
                    count++;
                }
            }
            if (count < 2) {
                continue;
            }
            Arrays.sort(order, 0, count, (a, b) -> Double.compare(crossings[a], crossings[b]));
            int winding = 0;
            int rowStart = sample / SUBSAMPLES * width;
            for (int i = 0; i < count - 1; i++) {
                winding += directions[order[i]];
                if (evenOdd ? (winding & 1) != 0 : winding != 0) {
                    addSpan(coverage, rowStart, width, crossings[order[i]], crossings[order[i + 1]]);
                }
            }
        }
        return coverage;
    }

    /** Stores an edge top to bottom with +1 for a downward original direction, -1 for upward; drops flat ones. */
    private static void addEdge(List<double[]> edges, double x0, double y0, double x1, double y1) {
        if (y0 == y1) {
            return;
        }
        edges.add(y0 < y1 ? new double[] {x0, y0, x1, y1, 1} : new double[] {x1, y1, x0, y0, -1});
    }

    /** Adds one scanline's share of coverage to the pixels a span crosses, partial at both ends. */
    private static void addSpan(float[] coverage, int rowStart, int width, double from, double to) {
        from = Math.max(0, from);
        to = Math.min(width, to);
        if (to <= from) {
            return;
        }
        int last = Math.min(width - 1, (int) Math.ceil(to) - 1);
        for (int pixel = (int) from; pixel <= last; pixel++) {
            coverage[rowStart + pixel] += (float) (Math.min(to, pixel + 1) - Math.max(from, pixel)) / SUBSAMPLES;
        }
    }

    /** What a shape is drawn from; equal geometries rasterize identically. */
    public static final class Geometry {
        final CrosshairStyle style;
        final int size;
        final int thickness;
        final boolean outline;
        final double scale;
        /** Only for Draw Your Own. */
        final DrawingGrid drawing;

        public Geometry(CrosshairStyle style, int size, int thickness, boolean outline, double scale,
                        DrawingGrid drawing) {
            if (style == CrosshairStyle.IMAGE) {
                throw new IllegalArgumentException("The image style is a picture, not an outline");
            }
            if (style == CrosshairStyle.DRAW_YOUR_OWN && drawing == null) {
                throw new IllegalArgumentException("Draw Your Own needs a drawing");
            }
            this.style = style;
            this.size = size;
            this.thickness = thickness;
            this.outline = outline;
            this.scale = scale;
            this.drawing = style == CrosshairStyle.DRAW_YOUR_OWN ? drawing : null;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Geometry)) {
                return false;
            }
            Geometry that = (Geometry) other;
            return style == that.style && size == that.size && thickness == that.thickness && outline == that.outline
                    && scale == that.scale && (drawing == null ? that.drawing == null : drawing.equals(that.drawing));
        }

        @Override
        public int hashCode() {
            int hash = style.hashCode();
            hash = 31 * hash + size;
            hash = 31 * hash + thickness;
            hash = 31 * hash + (outline ? 1 : 0);
            hash = 31 * hash + Double.valueOf(scale).hashCode();
            return 31 * hash + (drawing == null ? 0 : drawing.hashCode());
        }
    }

    /** A rendered shape: width x height pixels per layer, fill then outline, white with coverage as alpha. */
    public static final class Raster {
        public final int width;
        public final int height;
        public final double scale;
        public final int[] pixels;

        Raster(int width, int height, double scale, int[] pixels) {
            this.width = width;
            this.height = height;
            this.scale = scale;
            this.pixels = pixels;
        }
    }
}
