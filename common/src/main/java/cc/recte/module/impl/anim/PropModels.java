package cc.recte.module.impl.anim;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The bundled prop meshes under {@code assets/recte/emotes/props/}, read on first use. A mesh that fails to load is
 * logged once and its prop is left out, so the held items stay visible in its place.
 */
public final class PropModels {
    public static final String PICKAXE = "diamond_pickaxe";
    /** The mining chips' coins, by chip kind. */
    private static final String[] COINS = {"bitcoin", "solana", "ethereum", "litecoin", "monero"};
    private static final int COIN_MAGIC = 0x42544331;
    private static final Logger LOGGER = LogManager.getLogger(PropModels.class);
    private static final Map<String, PropMesh> MESHES = new HashMap<String, PropMesh>();
    private static final Map<String, float[]> QUADS = new HashMap<String, float[]>();
    private static final Set<String> BROKEN = new HashSet<String>();
    private static Coin coin;

    private PropModels() {
    }

    /** The mesh in {@code props/<id>/mesh.bin}, or null if it does not load. */
    public static synchronized PropMesh mesh(String id) {
        PropMesh mesh = MESHES.get(id);
        if (mesh != null || BROKEN.contains(id)) {
            return mesh;
        }
        String path = "/assets/recte/emotes/props/" + id + "/mesh.bin";
        try (InputStream in = PropModels.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Missing " + path);
            }
            mesh = PropMesh.read(in);
            MESHES.put(id, mesh);
        } catch (IOException e) {
            BROKEN.add(id);
            LOGGER.warn("Prop mesh " + path + " does not load; the emote plays without it", e);
        }
        return mesh;
    }

    /** A one-part mesh as lit quads ({@link Rifle#quads}), or null if it does not load. */
    public static synchronized float[] quads(String id) {
        float[] quads = QUADS.get(id);
        if (quads != null || BROKEN.contains(id)) {
            return quads;
        }
        PropMesh mesh = mesh(id);
        if (mesh == null) {
            return null;
        }
        try {
            quads = Rifle.quads(mesh);
            QUADS.put(id, quads);
        } catch (IllegalArgumentException e) {
            BROKEN.add(id);
            LOGGER.warn("Prop mesh " + id + " cannot be drawn as quads", e);
        }
        return quads;
    }

    /** A world prop's mesh: its body or rock first, then its wheels or base. Null if it does not load. */
    public static synchronized PropMesh worldMesh(EmoteProp prop) {
        PropMesh mesh = mesh(prop.id());
        if (mesh != null && mesh.parts().size() != 2 && BROKEN.add(prop.id() + "/parts")) {
            LOGGER.warn("Prop mesh {} has {} parts; a world prop needs a body and a wheel or base part", prop.id(),
                    mesh.parts().size());
        }
        return mesh == null || mesh.parts().size() != 2 ? null : mesh;
    }

    /** The texture of a mining chip's coin. */
    public static String coinTexture(int kind) {
        return "emotes/props/coins/" + COINS[kind] + ".png";
    }

    /** The coin all chips share, or null if it does not load. */
    public static synchronized Coin coin() {
        if (coin != null || BROKEN.contains("coins")) {
            return coin;
        }
        String path = "/assets/recte/emotes/props/coins/mesh.bin";
        try (InputStream in = PropModels.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Missing " + path);
            }
            coin = Coin.read(new DataInputStream(in));
        } catch (IOException e) {
            BROKEN.add("coins");
            LOGGER.warn("Coin mesh " + path + " does not load; Crypto Mining throws no coins", e);
        }
        return coin;
    }

    /**
     * A coin in the "BTC1" format: triangles of vertices that carry position (within half a block of the centre),
     * uv and an opaque ARGB colour each.
     */
    public static final class Coin {
        private final float[] vertices;
        private final int[] colors;

        private Coin(float[] vertices, int[] colors) {
            this.vertices = vertices;
            this.colors = colors;
        }

        static Coin read(DataInputStream in) throws IOException {
            try {
                if (in.readInt() != COIN_MAGIC) {
                    throw new IOException("Not a BTC1 coin mesh");
                }
                int count = in.readInt();
                if (count < 3 || count > 3072 || count % 3 != 0) {
                    throw new IOException("Coin mesh has " + count + " vertices");
                }
                float[] vertices = new float[count * 5];
                int[] colors = new int[count];
                for (int i = 0; i < count; i++) {
                    for (int component = 0; component < 5; component++) {
                        float value = in.readFloat();
                        boolean position = component < 3;
                        if (!(position ? Math.abs(value) <= 0.5f : value >= 0f && value <= 1f)) {
                            throw new IOException("Coin vertex " + i + " is out of range: " + value);
                        }
                        vertices[i * 5 + component] = value;
                    }
                    colors[i] = in.readInt();
                    if (colors[i] >>> 24 != 255) {
                        throw new IOException("Coin vertex " + i + " is not opaque");
                    }
                }
                if (in.read() != -1) {
                    throw new IOException("Coin mesh has data after its last vertex");
                }
                return new Coin(vertices, colors);
            } catch (EOFException e) {
                throw new IOException("Coin mesh ends early", e);
            }
        }

        /** Triangles: x, y, z, u, v per vertex. */
        public float[] vertices() {
            return vertices;
        }

        public int[] colors() {
            return colors;
        }
    }
}
