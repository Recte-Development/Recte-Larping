package cc.recte.module.impl.effect.finisher;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SahurModelTest {
    @Test
    void theBundledModelStandsAboutHalfABlockTall() {
        SahurModel model = SahurModel.get();

        assertNotNull(model);
        assertEquals(5400, model.colors.length);
        assertEquals(0.6f, model.height, 0.02f);
    }

    @Test
    void itsFacesWindCounterClockwiseFromOutside() {
        SahurModel model = SahurModel.get();

        assertTrue(signedVolume(model.vertices, model.colors.length) > 0.5 * boundingVolume(model.vertices));
    }

    @Test
    void splittingOpensNoHoles() {
        SahurModel model = SahurModel.get();
        Map<String, Integer> modelEdges = edgeUses(model.vertices, model.colors.length, null, 0);
        for (SahurModel.Split split : new SahurModel.Split[] {SahurModel.batArm(), SahurModel.limbs()}) {
            for (int part = 0; part <= 4; part++) {
                Map<String, Integer> edges = edgeUses(split.vertices, split.colors.length, split.parts, part);
                for (Map.Entry<String, Integer> edge : edges.entrySet()) {
                    if (edge.getValue() == 1) {
                        Integer before = modelEdges.get(edge.getKey());
                        assertTrue(before != null && before == 1, "part " + part + " is open at " + edge.getKey());
                    }
                }
            }
        }
    }

    @Test
    void theDancingSplitLeavesTheBatOut() {
        assertTrue(batVertices(SahurModel.batArm()) > 20);
        assertEquals(0, batVertices(SahurModel.limbs()));
    }

    @Test
    void rejectsMeshesThatAreNotSah1() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(0x53414832);
        out.writeInt(3);

        assertThrows(IOException.class, () -> SahurModel.read(new ByteArrayInputStream(bytes.toByteArray())));
    }

    @Test
    void rejectsMeshesCutShort() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(0x53414831);
        out.writeInt(3);
        out.writeFloat(0f);

        assertThrows(IOException.class, () -> SahurModel.read(new ByteArrayInputStream(bytes.toByteArray())));
    }

    /** Vertices of the bat's lower half, which hangs in front of the right foot. */
    private static int batVertices(SahurModel.Split split) {
        int count = 0;
        for (int v = 0; v < split.colors.length; v++) {
            float x = split.vertices[v * 5];
            float y = split.vertices[v * 5 + 1];
            float z = split.vertices[v * 5 + 2];
            if (x < -0.06f && y < -0.15f && z > 0.05f) {
                count++;
            }
        }
        return count;
    }

    /** How many triangles of the part use each edge, by its two end positions; every part when parts is null. */
    private static Map<String, Integer> edgeUses(float[] vertices, int count, int[] parts, int part) {
        Map<String, Integer> uses = new HashMap<String, Integer>();
        for (int first = 0; first < count; first += 3) {
            if (parts != null && parts[first] != part) {
                continue;
            }
            for (int corner = 0; corner < 3; corner++) {
                String a = position(vertices, first + corner);
                String b = position(vertices, first + (corner + 1) % 3);
                if (!a.equals(b)) {
                    String key = a.compareTo(b) < 0 ? a + " " + b : b + " " + a;
                    Integer before = uses.get(key);
                    uses.put(key, before == null ? 1 : before + 1);
                }
            }
        }
        return uses;
    }

    private static String position(float[] vertices, int vertex) {
        return Math.round(vertices[vertex * 5] * 1e6) + "," + Math.round(vertices[vertex * 5 + 1] * 1e6) + ","
                + Math.round(vertices[vertex * 5 + 2] * 1e6);
    }

    private static double signedVolume(float[] v, int count) {
        double volume = 0;
        for (int a = 0; a < count * 5; a += 15) {
            int b = a + 5;
            int c = a + 10;
            volume += v[a] * (v[b + 1] * v[c + 2] - v[b + 2] * v[c + 1])
                    - v[a + 1] * (v[b] * v[c + 2] - v[b + 2] * v[c])
                    + v[a + 2] * (v[b] * v[c + 1] - v[b + 1] * v[c]);
        }
        return volume / 6;
    }

    /** A loose scale for the volume: the model's bounding box over eight, near what a figure fills of it. */
    private static double boundingVolume(float[] v) {
        float[] low = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
        float[] high = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < v.length; i += 5) {
            for (int axis = 0; axis < 3; axis++) {
                low[axis] = Math.min(low[axis], v[i + axis]);
                high[axis] = Math.max(high[axis], v[i + axis]);
            }
        }
        return (high[0] - low[0]) * (high[1] - low[1]) * (high[2] - low[2]) / 8;
    }
}
