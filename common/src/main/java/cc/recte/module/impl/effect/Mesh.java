package cc.recte.module.impl.effect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One frame of effect geometry: textured, vertex-colored quads that all sample {@link #ATLAS}, grouped by
 * {@link Layer}. Methods take world coordinates; the mesh stores them relative to the frame origin as floats.
 * Versions draw every layer in declaration order with depth writes and culling off, except on solid layers.
 */
public final class Mesh {
    /** The effect atlas, under {@code assets/recte/}. Linear filtering, clamped (see its .mcmeta). */
    public static final String ATLAS = "effects/atlas.png";

    public enum Layer {
        /** Closed models, blended as {@link #ALPHA}: they hide what is behind them, their own far side included. */
        MODEL(false, true, true),
        /** Blended over the scene: src alpha, one minus src alpha. */
        ALPHA(false, true, false),
        /** Light added to the scene: src alpha, one. */
        ADDITIVE(true, true, false),
        ALPHA_THROUGH_WALLS(false, false, false),
        ADDITIVE_THROUGH_WALLS(true, false, false);

        public final boolean additive;
        public final boolean depthTested;
        /** Writes depth and culls faces wound clockwise on screen. */
        public final boolean solid;

        Layer(boolean additive, boolean depthTested, boolean solid) {
            this.additive = additive;
            this.depthTested = depthTested;
            this.solid = solid;
        }
    }

    private final Buffer[] buffers = new Buffer[Layer.values().length];
    private double originX, originY, originZ;
    private float cameraX, cameraY, cameraZ;
    private float rightX, rightY, rightZ;
    private float upX, upY, upZ;

    private float[] ribbonPoints = new float[3 * 64];
    private float[] ribbonWidths = new float[64];
    private int[] ribbonColors = new int[64];
    private int ribbonLength;
    private final float[] side = new float[3];
    private final List<PartDraw> parts = new ArrayList<PartDraw>();
    private int partCount;

    public Mesh() {
        for (int i = 0; i < buffers.length; i++) {
            buffers[i] = new Buffer();
        }
    }

    /** Empties the mesh and takes the origin and camera of the new frame. */
    public void begin(EffectFrame frame) {
        for (Buffer buffer : buffers) {
            buffer.vertices = 0;
        }
        ribbonLength = 0;
        partCount = 0;
        originX = frame.originX;
        originY = frame.originY;
        originZ = frame.originZ;
        cameraX = (float) (frame.cameraX - originX);
        cameraY = (float) (frame.cameraY - originY);
        cameraZ = (float) (frame.cameraZ - originZ);
        rightX = frame.rightX;
        rightY = frame.rightY;
        rightZ = frame.rightZ;
        upX = frame.upX;
        upY = frame.upY;
        upZ = frame.upZ;
    }

    public Buffer buffer(Layer layer) {
        return buffers[layer.ordinal()];
    }

    /** Screen angle of a world direction, counter-clockwise from the screen's right, for aligning sprites. */
    public float screenAngle(float dx, float dy, float dz) {
        return (float) Math.atan2(dx * upX + dy * upY + dz * upZ, dx * rightX + dy * rightY + dz * rightZ);
    }

    /** A sprite parallel to the screen, {@code halfSize} blocks from center to edge, turned counter-clockwise. */
    public void sprite(Layer layer, Sprite sprite, double x, double y, double z, float halfSize, float rotation,
                       int argb) {
        sprite(layer, sprite, x, y, z, halfSize, rotation, 1f, argb);
    }

    /** As {@link #sprite(Layer, Sprite, double, double, double, float, float, int)}, stretched along its own x axis. */
    public void sprite(Layer layer, Sprite sprite, double x, double y, double z, float halfSize, float rotation,
                       float stretch, int argb) {
        if (invisible(argb) || halfSize <= 0f) {
            return;
        }
        float cos = (float) Math.cos(rotation);
        float sin = (float) Math.sin(rotation);
        float along = halfSize * stretch;
        float ax = (rightX * cos + upX * sin) * along;
        float ay = (rightY * cos + upY * sin) * along;
        float az = (rightZ * cos + upZ * sin) * along;
        float bx = (upX * cos - rightX * sin) * halfSize;
        float by = (upY * cos - rightY * sin) * halfSize;
        float bz = (upZ * cos - rightZ * sin) * halfSize;
        float cx = (float) (x - originX);
        float cy = (float) (y - originY);
        float cz = (float) (z - originZ);
        Buffer buffer = buffer(layer);
        buffer.add(cx - ax - bx, cy - ay - by, cz - az - bz, sprite.u0, sprite.v1, argb);
        buffer.add(cx + ax - bx, cy + ay - by, cz + az - bz, sprite.u1, sprite.v1, argb);
        buffer.add(cx + ax + bx, cy + ay + by, cz + az + bz, sprite.u1, sprite.v0, argb);
        buffer.add(cx - ax + bx, cy - ay + by, cz - az + bz, sprite.u0, sprite.v0, argb);
    }

    /**
     * A camera-facing strip from one point to another, as wide as {@code width0} at the start and {@code width1}
     * at the end. The sprite's u axis runs along the strip.
     */
    public void line(Layer layer, Sprite sprite, double x0, double y0, double z0, double x1, double y1, double z1,
                     float width0, float width1, int argb0, int argb1) {
        if (invisible(argb0) && invisible(argb1)) {
            return;
        }
        float ax = (float) (x0 - originX);
        float ay = (float) (y0 - originY);
        float az = (float) (z0 - originZ);
        float bx = (float) (x1 - originX);
        float by = (float) (y1 - originY);
        float bz = (float) (z1 - originZ);
        facingSide(bx - ax, by - ay, bz - az, (ax + bx) * 0.5f, (ay + by) * 0.5f, (az + bz) * 0.5f);
        float sx = side[0];
        float sy = side[1];
        float sz = side[2];
        float h0 = width0 * 0.5f;
        float h1 = width1 * 0.5f;
        Buffer buffer = buffer(layer);
        buffer.add(ax - sx * h0, ay - sy * h0, az - sz * h0, sprite.u0, sprite.v1, argb0);
        buffer.add(bx - sx * h1, by - sy * h1, bz - sz * h1, sprite.u1, sprite.v1, argb1);
        buffer.add(bx + sx * h1, by + sy * h1, bz + sz * h1, sprite.u1, sprite.v0, argb1);
        buffer.add(ax + sx * h0, ay + sy * h0, az + sz * h0, sprite.u0, sprite.v0, argb0);
    }

    /** A quad centered on a point and spanned by two half-axes in world space, for decals and flat shapes. */
    public void plane(Layer layer, Sprite sprite, double x, double y, double z,
                      float ax, float ay, float az, float bx, float by, float bz, int argb) {
        if (invisible(argb)) {
            return;
        }
        float cx = (float) (x - originX);
        float cy = (float) (y - originY);
        float cz = (float) (z - originZ);
        Buffer buffer = buffer(layer);
        buffer.add(cx - ax - bx, cy - ay - by, cz - az - bz, sprite.u0, sprite.v1, argb);
        buffer.add(cx + ax - bx, cy + ay - by, cz + az - bz, sprite.u1, sprite.v1, argb);
        buffer.add(cx + ax + bx, cy + ay + by, cz + az + bz, sprite.u1, sprite.v0, argb);
        buffer.add(cx - ax + bx, cy - ay + by, cz - az + bz, sprite.u0, sprite.v0, argb);
    }

    /**
     * An arc of a band around a center, in the plane of the unit vectors a and b, from angle {@code start} to
     * {@code end} radians (0 is along a, positive turns toward b). The sprite's v axis runs across the band.
     */
    public void arc(Layer layer, Sprite sprite, double x, double y, double z,
                    float ax, float ay, float az, float bx, float by, float bz,
                    float radius, float width, float start, float end, int segments, int argb) {
        if (invisible(argb) || radius + width * 0.5f <= 0f || segments < 1) {
            return;
        }
        float cx = (float) (x - originX);
        float cy = (float) (y - originY);
        float cz = (float) (z - originZ);
        float inner = Math.max(0f, radius - width * 0.5f);
        float outer = radius + width * 0.5f;
        float u = sprite.centerU();
        Buffer buffer = buffer(layer);
        float step = (end - start) / segments;
        float prevCos = (float) Math.cos(start);
        float prevSin = (float) Math.sin(start);
        for (int i = 1; i <= segments; i++) {
            float angle = start + step * i;
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            float dx0 = ax * prevCos + bx * prevSin;
            float dy0 = ay * prevCos + by * prevSin;
            float dz0 = az * prevCos + bz * prevSin;
            float dx1 = ax * cos + bx * sin;
            float dy1 = ay * cos + by * sin;
            float dz1 = az * cos + bz * sin;
            buffer.add(cx + dx0 * inner, cy + dy0 * inner, cz + dz0 * inner, u, sprite.v1, argb);
            buffer.add(cx + dx1 * inner, cy + dy1 * inner, cz + dz1 * inner, u, sprite.v1, argb);
            buffer.add(cx + dx1 * outer, cy + dy1 * outer, cz + dz1 * outer, u, sprite.v0, argb);
            buffer.add(cx + dx0 * outer, cy + dy0 * outer, cz + dz0 * outer, u, sprite.v0, argb);
            prevCos = cos;
            prevSin = sin;
        }
    }

    /** A flat disc in the plane of a and b, the color at its center fading to transparent at the rim. */
    public void disc(Layer layer, double x, double y, double z,
                     float ax, float ay, float az, float bx, float by, float bz,
                     float radius, int segments, int centerArgb) {
        if (invisible(centerArgb) || radius <= 0f || segments < 3) {
            return;
        }
        float cx = (float) (x - originX);
        float cy = (float) (y - originY);
        float cz = (float) (z - originZ);
        int rim = centerArgb & 0x00FFFFFF;
        float u = Sprite.WHITE.centerU();
        float v = Sprite.WHITE.centerV();
        Buffer buffer = buffer(layer);
        float prevX = cx + ax * radius;
        float prevY = cy + ay * radius;
        float prevZ = cz + az * radius;
        for (int i = 1; i <= segments; i++) {
            double angle = Math.PI * 2 * i / segments;
            float cos = (float) Math.cos(angle) * radius;
            float sin = (float) Math.sin(angle) * radius;
            float nx = cx + ax * cos + bx * sin;
            float ny = cy + ay * cos + by * sin;
            float nz = cz + az * cos + bz * sin;
            buffer.add(cx, cy, cz, u, v, centerArgb);
            buffer.add(prevX, prevY, prevZ, u, v, rim);
            buffer.add(nx, ny, nz, u, v, rim);
            buffer.add(cx, cy, cz, u, v, centerArgb);
            prevX = nx;
            prevY = ny;
            prevZ = nz;
        }
    }

    /** A flat-colored quad through four corners in order, each with its own color. */
    public void quad(Layer layer, double x0, double y0, double z0, int argb0, double x1, double y1, double z1, int argb1,
                     double x2, double y2, double z2, int argb2, double x3, double y3, double z3, int argb3) {
        if (invisible(argb0) && invisible(argb1) && invisible(argb2) && invisible(argb3)) {
            return;
        }
        float u = Sprite.WHITE.centerU();
        float v = Sprite.WHITE.centerV();
        Buffer buffer = buffer(layer);
        buffer.add((float) (x0 - originX), (float) (y0 - originY), (float) (z0 - originZ), u, v, argb0);
        buffer.add((float) (x1 - originX), (float) (y1 - originY), (float) (z1 - originZ), u, v, argb1);
        buffer.add((float) (x2 - originX), (float) (y2 - originY), (float) (z2 - originZ), u, v, argb2);
        buffer.add((float) (x3 - originX), (float) (y3 - originY), (float) (z3 - originZ), u, v, argb3);
    }

    /** A quad through four corners in order, each with its own atlas coordinates, in one color. */
    public void texturedQuad(Layer layer, double x0, double y0, double z0, float u0, float v0,
                             double x1, double y1, double z1, float u1, float v1,
                             double x2, double y2, double z2, float u2, float v2,
                             double x3, double y3, double z3, float u3, float v3, int argb) {
        if (invisible(argb)) {
            return;
        }
        Buffer buffer = buffer(layer);
        buffer.add((float) (x0 - originX), (float) (y0 - originY), (float) (z0 - originZ), u0, v0, argb);
        buffer.add((float) (x1 - originX), (float) (y1 - originY), (float) (z1 - originZ), u1, v1, argb);
        buffer.add((float) (x2 - originX), (float) (y2 - originY), (float) (z2 - originZ), u2, v2, argb);
        buffer.add((float) (x3 - originX), (float) (y3 - originY), (float) (z3 - originZ), u3, v3, argb);
    }

    /** A flat-colored triangle, drawn as a quad with a repeated corner. */
    public void triangle(Layer layer, double x0, double y0, double z0, double x1, double y1, double z1,
                         double x2, double y2, double z2, int argb) {
        quad(layer, x0, y0, z0, argb, x1, y1, z1, argb, x2, y2, z2, argb, x2, y2, z2, argb);
    }

    /**
     * Triangles of a textured model, each drawn as a quad with a repeated corner: one vertex per color, three per
     * triangle, given in {@code vertices} as x, y, z offsets from the anchor and u, v across the sprite. Every
     * color's alpha is scaled by {@code alpha}.
     */
    public void triangles(Layer layer, Sprite sprite, double anchorX, double anchorY, double anchorZ,
                          float[] vertices, int[] colors, float alpha) {
        if (alpha <= 0f) {
            return;
        }
        float ax = (float) (anchorX - originX);
        float ay = (float) (anchorY - originY);
        float az = (float) (anchorZ - originZ);
        Buffer buffer = buffer(layer);
        for (int first = 0; first + 2 < colors.length; first += 3) {
            for (int corner = 0; corner < 4; corner++) {
                int vertex = first + Math.min(corner, 2);
                int at = vertex * 5;
                buffer.add(ax + vertices[at], ay + vertices[at + 1], az + vertices[at + 2],
                        sprite.u(vertices[at + 3]), sprite.v(vertices[at + 4]),
                        Colors.scaleAlpha(colors[vertex], alpha));
            }
        }
    }

    /**
     * A body part of a player model, drawn by the version with the avatar's skin after the quads: see
     * {@link PartDraw}. Skipped when invisible or scaled to nothing.
     */
    public void part(Avatar avatar, BodyPart part, double x, double y, double z, float yaw,
                     float rotX, float rotY, float rotZ, float scale, int argb) {
        part(avatar, part, x, y, z, yaw, rotX, rotY, rotZ, scale, 1f, 1f, 1f, argb);
    }

    /**
     * As {@link #part(Avatar, BodyPart, double, double, double, float, float, float, float, float, int)}, also
     * stretched along the box's own width, height and depth.
     */
    public void part(Avatar avatar, BodyPart part, double x, double y, double z, float yaw,
                     float rotX, float rotY, float rotZ, float scale, float stretchX, float stretchY, float stretchZ,
                     int argb) {
        if (invisible(argb) || scale <= 0.001f) {
            return;
        }
        if (partCount == parts.size()) {
            parts.add(new PartDraw());
        }
        PartDraw draw = parts.get(partCount++);
        draw.avatar = avatar;
        draw.part = part;
        draw.x = (float) (x - originX);
        draw.y = (float) (y - originY);
        draw.z = (float) (z - originZ);
        draw.yaw = yaw;
        draw.rotX = rotX;
        draw.rotY = rotY;
        draw.rotZ = rotZ;
        draw.scale = scale;
        draw.stretchX = stretchX;
        draw.stretchY = stretchY;
        draw.stretchZ = stretchZ;
        draw.argb = argb;
    }

    public int partCount() {
        return partCount;
    }

    public PartDraw part(int index) {
        return parts.get(index);
    }

    /** Adds a point to the ribbon being built. */
    public void ribbonPoint(double x, double y, double z, float width, int argb) {
        if (ribbonLength == ribbonWidths.length) {
            ribbonPoints = Arrays.copyOf(ribbonPoints, ribbonPoints.length * 2);
            ribbonWidths = Arrays.copyOf(ribbonWidths, ribbonWidths.length * 2);
            ribbonColors = Arrays.copyOf(ribbonColors, ribbonColors.length * 2);
        }
        ribbonPoints[ribbonLength * 3] = (float) (x - originX);
        ribbonPoints[ribbonLength * 3 + 1] = (float) (y - originY);
        ribbonPoints[ribbonLength * 3 + 2] = (float) (z - originZ);
        ribbonWidths[ribbonLength] = width;
        ribbonColors[ribbonLength] = argb;
        ribbonLength++;
    }

    /** Draws the ribbon's points as one camera-facing strip and forgets them. */
    public void ribbonEnd(Layer layer, Sprite sprite) {
        ribbonDraw(layer, sprite, 1f, 1f, 0f);
        ribbonClear();
    }

    /**
     * Draws the points added since the last {@link #ribbonClear} as one camera-facing strip, keeping them for
     * another layer. Widths are scaled, alphas scaled, and colors moved toward white by {@code whiten}; the
     * sprite's u axis spreads from the first point to the last.
     */
    public void ribbonDraw(Layer layer, Sprite sprite, float widthScale, float alphaScale, float whiten) {
        drawRibbon(layer, sprite, widthScale, alphaScale, whiten, false, 0f, 0f, 0f);
    }

    /** As {@link #ribbonDraw}, but lying flat in the plane with the given unit normal instead of facing the camera. */
    public void ribbonDrawFlat(Layer layer, Sprite sprite, float normalX, float normalY, float normalZ,
                               float widthScale, float alphaScale, float whiten) {
        drawRibbon(layer, sprite, widthScale, alphaScale, whiten, true, normalX, normalY, normalZ);
    }

    public void ribbonClear() {
        ribbonLength = 0;
    }

    private void drawRibbon(Layer layer, Sprite sprite, float widthScale, float alphaScale, float whiten,
                            boolean flat, float normalX, float normalY, float normalZ) {
        int count = ribbonLength;
        if (count < 2) {
            return;
        }
        Buffer buffer = buffer(layer);
        float[] p = ribbonPoints;
        float prevSideX = 0f;
        float prevSideY = 0f;
        float prevSideZ = 0f;
        float prevU = sprite.u0;
        int prevColor = 0;
        for (int i = 0; i < count; i++) {
            int before = Math.max(0, i - 1) * 3;
            int after = Math.min(count - 1, i + 1) * 3;
            float tx = p[after] - p[before];
            float ty = p[after + 1] - p[before + 1];
            float tz = p[after + 2] - p[before + 2];
            if (flat) {
                flatSide(tx, ty, tz, normalX, normalY, normalZ, prevSideX, prevSideY, prevSideZ);
            } else {
                facingSide(tx, ty, tz, p[i * 3], p[i * 3 + 1], p[i * 3 + 2]);
            }
            float half = ribbonWidths[i] * widthScale * 0.5f;
            float sx = side[0];
            float sy = side[1];
            float sz = side[2];
            if (i > 0 && sx * prevSideX + sy * prevSideY + sz * prevSideZ < 0f) {
                sx = -sx;
                sy = -sy;
                sz = -sz;
            }
            int color = ribbonColors[i];
            if (whiten > 0f) {
                color = Colors.whiten(color, whiten);
            }
            if (alphaScale != 1f) {
                color = Colors.scaleAlpha(color, alphaScale);
            }
            float u = sprite.u0 + (sprite.u1 - sprite.u0) * i / (count - 1);
            if (i > 0 && !(invisible(prevColor) && invisible(color))) {
                int a = (i - 1) * 3;
                int b = i * 3;
                float prevHalf = ribbonWidths[i - 1] * widthScale * 0.5f;
                buffer.add(p[a] - prevSideX * prevHalf, p[a + 1] - prevSideY * prevHalf, p[a + 2] - prevSideZ * prevHalf,
                        prevU, sprite.v1, prevColor);
                buffer.add(p[b] - sx * half, p[b + 1] - sy * half, p[b + 2] - sz * half, u, sprite.v1, color);
                buffer.add(p[b] + sx * half, p[b + 1] + sy * half, p[b + 2] + sz * half, u, sprite.v0, color);
                buffer.add(p[a] + prevSideX * prevHalf, p[a + 1] + prevSideY * prevHalf, p[a + 2] + prevSideZ * prevHalf,
                        prevU, sprite.v0, prevColor);
            }
            prevSideX = sx;
            prevSideY = sy;
            prevSideZ = sz;
            prevU = u;
            prevColor = color;
        }
    }

    /**
     * Unit vector across a strip running along (dx, dy, dz) at point (px, py, pz), perpendicular to the strip and
     * to the line of sight, so the strip faces the camera. Falls back to the screen's right axis when the strip
     * points at the camera.
     */
    private void facingSide(float dx, float dy, float dz, float px, float py, float pz) {
        float vx = cameraX - px;
        float vy = cameraY - py;
        float vz = cameraZ - pz;
        setUnitOr(dy * vz - dz * vy, dz * vx - dx * vz, dx * vy - dy * vx, rightX, rightY, rightZ);
    }

    /**
     * Unit vector across a strip lying in the plane with the given normal. A zero tangent keeps the last vector,
     * or takes any in-plane one at the first point.
     */
    private void flatSide(float dx, float dy, float dz, float nx, float ny, float nz,
                          float lastX, float lastY, float lastZ) {
        if (lastX == 0f && lastY == 0f && lastZ == 0f) {
            setUnitOr(ny, -nx, 0f, 1f, 0f, 0f);
            lastX = side[0];
            lastY = side[1];
            lastZ = side[2];
        }
        setUnitOr(dy * nz - dz * ny, dz * nx - dx * nz, dx * ny - dy * nx, lastX, lastY, lastZ);
    }

    private void setUnitOr(float x, float y, float z, float fallbackX, float fallbackY, float fallbackZ) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        if (length < 1e-6f) {
            side[0] = fallbackX;
            side[1] = fallbackY;
            side[2] = fallbackZ;
        } else {
            side[0] = x / length;
            side[1] = y / length;
            side[2] = z / length;
        }
    }

    private static boolean invisible(int argb) {
        return (argb >>> 24) == 0;
    }

    /**
     * One player model part to draw. Versions draw it fullbright and translucent, tinted by {@link #argb}, with
     * this transform: translate to (x, y, z), rotate about Y by pi minus {@link #yaw}, then about X, Y and Z by
     * the part rotations, scale by (-0.9375, -0.9375, 0.9375) times {@link #scale} and the stretch, translate by
     * minus the part's box center over 16 ({@link BodyPart#boxX}, {@link BodyPart#boxY}), and render the part and,
     * if the avatar shows it, its outer layer, both in their rest pose. Angles are radians.
     */
    public static final class PartDraw {
        public Avatar avatar;
        public BodyPart part;
        /** The box center, relative to the frame origin. */
        public float x, y, z;
        public float yaw;
        public float rotX, rotY, rotZ;
        public float scale;
        /** Extra scale along the box's own width, height and depth; 1 for its true shape. */
        public float stretchX, stretchY, stretchZ;
        public int argb;
    }

    /** Vertices of one layer, four per quad: camera-relative position, atlas UV and ARGB color. */
    public static final class Buffer {
        private float[] positions = new float[3 * 1024];
        private float[] uvs = new float[2 * 1024];
        private int[] colors = new int[1024];
        private int vertices;

        public int vertexCount() {
            return vertices;
        }

        public float x(int vertex) {
            return positions[vertex * 3];
        }

        public float y(int vertex) {
            return positions[vertex * 3 + 1];
        }

        public float z(int vertex) {
            return positions[vertex * 3 + 2];
        }

        public float u(int vertex) {
            return uvs[vertex * 2];
        }

        public float v(int vertex) {
            return uvs[vertex * 2 + 1];
        }

        public int color(int vertex) {
            return colors[vertex];
        }

        void add(float x, float y, float z, float u, float v, int argb) {
            if (vertices == colors.length) {
                positions = Arrays.copyOf(positions, positions.length * 2);
                uvs = Arrays.copyOf(uvs, uvs.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }
            positions[vertices * 3] = x;
            positions[vertices * 3 + 1] = y;
            positions[vertices * 3 + 2] = z;
            uvs[vertices * 2] = u;
            uvs[vertices * 2 + 1] = v;
            colors[vertices] = argb;
            vertices++;
        }
    }
}
