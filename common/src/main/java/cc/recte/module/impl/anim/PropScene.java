package cc.recte.module.impl.anim;

import cc.recte.module.impl.effect.Mesh;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What emote props add to the world this frame, in blocks relative to the camera, for the versions to draw after
 * the world's opaque pass. Four kinds of geometry, each with its own render state:
 * <ul>
 *     <li>solid: textured triangles coloured per vertex (texture times colour, no lighting), depth tested and
 *     written, back faces culled; one list per texture path under assets/recte;</li>
 *     <li>shapes: untextured translucent quads, depth tested, both sides drawn;</li>
 *     <li>sprites: translucent quads textured from the effects atlas, depth tested but not written, both sides
 *     drawn;</li>
 *     <li>glows: the same, blended additively.</li>
 * </ul>
 */
public final class PropScene {
    /** Sprites come from the effect atlas, which has the spark and smoke cells props use. */
    public static final String SPRITE_ATLAS = Mesh.ATLAS;

    private final Map<String, Vertices> solid = new LinkedHashMap<String, Vertices>();
    private final Vertices shapes = new Vertices();
    private final Vertices sprites = new Vertices();
    private final Vertices glows = new Vertices();

    public void clear() {
        for (Vertices vertices : solid.values()) {
            vertices.clear();
        }
        shapes.clear();
        sprites.clear();
        glows.clear();
    }

    /** The triangle list for a texture, made on first use. */
    public Vertices solid(String texture) {
        Vertices vertices = solid.get(texture);
        if (vertices == null) {
            vertices = new Vertices();
            solid.put(texture, vertices);
        }
        return vertices;
    }

    /** Texture path to its triangles; lists can be empty. */
    public Collection<Map.Entry<String, Vertices>> solids() {
        return solid.entrySet();
    }

    public Vertices shapes() {
        return shapes;
    }

    public Vertices sprites() {
        return sprites;
    }

    public Vertices glows() {
        return glows;
    }

    public boolean isEmpty() {
        if (shapes.count > 0 || sprites.count > 0 || glows.count > 0) {
            return false;
        }
        for (Vertices vertices : solid.values()) {
            if (vertices.count > 0) {
                return false;
            }
        }
        return true;
    }

    /** A growable vertex list: position, uv (0 for shapes) and ARGB colour. */
    public static final class Vertices {
        private float[] floats = new float[5 * 256];
        private int[] colors = new int[256];
        private int count;

        void add(float x, float y, float z, float u, float v, int argb) {
            if (count == colors.length) {
                floats = Arrays.copyOf(floats, floats.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
            }
            int at = count * 5;
            floats[at] = x;
            floats[at + 1] = y;
            floats[at + 2] = z;
            floats[at + 3] = u;
            floats[at + 4] = v;
            colors[count++] = argb;
        }

        void clear() {
            count = 0;
        }

        public int count() {
            return count;
        }

        public float x(int i) {
            return floats[i * 5];
        }

        public float y(int i) {
            return floats[i * 5 + 1];
        }

        public float z(int i) {
            return floats[i * 5 + 2];
        }

        public float u(int i) {
            return floats[i * 5 + 3];
        }

        public float v(int i) {
            return floats[i * 5 + 4];
        }

        public int color(int i) {
            return colors[i];
        }
    }
}
