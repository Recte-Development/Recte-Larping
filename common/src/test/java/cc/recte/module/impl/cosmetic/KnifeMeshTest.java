package cc.recte.module.impl.cosmetic;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnifeMeshTest {
    @Test
    void readsTheShippedWatchAndSharesItsCaseWithTheSlimStrap() throws IOException {
        KnifeMesh watch = KnifeMesh.parse(shipped("dress_watch.bin"));
        KnifeMesh slim = KnifeMesh.parse(shipped("dress_watch_slim.bin")).sharing(watch, "case");

        assertEquals(Arrays.asList("body", "case"), names(watch));
        assertEquals(16792 + 8704, watch.vertexCount());
        assertEquals(1, watch.scale);
        assertNull(watch.armFit);
        assertArrayEquals(Knm1.REST, watch.root.idle[0]);
        assertEquals(Arrays.asList("body", "case"), names(slim));
        assertEquals(15752, slim.parts.get(0).vertices.length / 8);
        assertEquals(watch.parts.get(1), slim.parts.get(1));
    }

    @Test
    void readsTheShippedLedgerAndSiliconeCase() throws IOException {
        KnifeMesh ledger = KnifeMesh.parse(shipped("ledger_nano_s.bin"));
        KnifeMesh silicone = KnifeMesh.parse(shipped("purple_silicone.bin"));

        assertEquals(Arrays.asList("body", "swivel"), names(ledger));
        assertEquals(22600 + 4732, ledger.vertexCount());
        KnifeMesh.Part swivel = ledger.parts.get(1);
        assertArrayEquals(new float[] {0.00229f, 0.30066f, 0}, new float[] {swivel.pivotX, swivel.pivotY,
                swivel.pivotZ}, 1e-6f);
        assertEquals(Arrays.asList("body"), names(silicone));
        assertEquals(8000, silicone.vertexCount());
    }

    @Test
    void sharingNeedsTheOwnersPartAndRefusesADuplicate() throws IOException {
        KnifeMesh watch = KnifeMesh.parse(shipped("dress_watch.bin"));
        KnifeMesh slim = KnifeMesh.parse(shipped("dress_watch_slim.bin"));

        assertEquals("Missing owner of shared knife part case",
                assertThrows(IOException.class, () -> slim.sharing(null, "case")).getMessage());
        assertEquals("Missing shared knife part swivel",
                assertThrows(IOException.class, () -> slim.sharing(watch, "swivel")).getMessage());
        assertEquals("Duplicate shared knife part case",
                assertThrows(IOException.class, () -> watch.sharing(watch, "case")).getMessage());
    }

    @Test
    void readsAKnifeWithItsArmClearanceTrack() throws IOException {
        JsonObject header = Knm1.header(3, 0.6f, "body", "blade");
        header.add("arm_fit", Knm1.motion());

        KnifeMesh knife = KnifeMesh.parse(Knm1.file(header));

        assertEquals(Arrays.asList("body", "blade"), names(knife));
        assertTrue(knife.parts.get(1).tint);
        assertEquals(0.6f, knife.scale);
        assertEquals(1, knife.armFit.idle.length);
    }

    static Stream<Object[]> brokenFiles() {
        List<Object[]> cases = new ArrayList<Object[]>();
        cases.add(broken("Invalid knife metadata length", null, bytes -> {
            bytes[5] = 0;
            bytes[6] = 0;
            bytes[7] = 1;
        }));
        cases.add(broken("Invalid knife mesh header", null, bytes -> bytes[0] = 'X'));
        cases.add(broken("Unsupported mesh version", header -> header.addProperty("version", 5), null));
        cases.add(broken("Invalid or duplicate knife part: case", header -> Knm1.part(header, 0)
                .addProperty("name", "case"), null));
        cases.add(broken("Invalid pivot", header -> Knm1.part(header, 0).add("pivot", Knm1.array(0, 0)), null));
        cases.add(broken("Invalid quad count", header -> Knm1.part(header, 0).addProperty("vertices", 24), null));
        cases.add(broken("Invalid pivot coordinate", header -> Knm1.part(header, 1)
                .add("pivot", Knm1.array(0, 2.5f, 0)), null));
        cases.add(new Object[] {"Incomplete knife assembly", Knm1.file(Knm1.header(3, 0.6f, "body"))});
        cases.add(broken("Invalid source scale", header -> header.addProperty("scale", 0.05f), null));
        cases.add(broken("Invalid track length", header -> header.getAsJsonObject("root")
                .add("equip", Knm1.track(Knm1.REST)), null));
        cases.add(broken("Invalid transform", header -> header.getAsJsonObject("arm")
                .add("idle", Knm1.track(new float[] {0, 0, 0, 0, 0, 1})), null));
        cases.add(broken("Invalid transform value", header -> header.getAsJsonObject("arm")
                .add("idle", Knm1.track(new float[] {5, 0, 0, 0, 0, 0, 1})), null));
        cases.add(broken("Invalid rotation", header -> header.getAsJsonObject("root")
                .add("idle", Knm1.track(new float[] {0, 0, 0, 0, 0, 0, 0.9f})), null));
        cases.add(broken("Invalid native arm clearance offset", header -> {
            JsonObject fit = Knm1.motion();
            fit.add("idle", Knm1.track(new float[] {0.3f, 0, 0, 0, 0, 0, 1}));
            header.add("arm_fit", fit);
        }, null));
        cases.add(broken("Invalid native arm clearance offset", header -> {
            JsonObject fit = Knm1.motion();
            fit.add("idle", Knm1.track(new float[] {0, 0, 0, 0, 0, 0.6f, 0.8f}));
            header.add("arm_fit", fit);
        }, null));
        cases.add(broken("Malformed knife mesh: no tint", header -> Knm1.part(header, 0).remove("tint"), null));
        cases.add(broken("Malformed knife mesh", header -> Knm1.part(header, 0).addProperty("vertices", "many"),
                null));
        return cases.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenFiles")
    void rejectsBrokenFilesNamingTheRule(String message, byte[] file) {
        assertEquals(message, assertThrows(IOException.class, () -> KnifeMesh.parse(file)).getMessage());
    }

    @Test
    void rejectsVerticesOutsideTheModelBoxAndTrailingBytes() {
        byte[] far = Knm1.file(Knm1.header(3, 0.6f, "body", "blade"));
        int firstX = far.length - 2 * 32 * 4;
        far[firstX] = 0x40;
        far[firstX + 1] = (byte) 0xA0;
        assertEquals("Invalid vertex", assertThrows(IOException.class, () -> KnifeMesh.parse(far)).getMessage());
        assertEquals("Unexpected knife mesh trailer", assertThrows(IOException.class,
                () -> KnifeMesh.parse(Knm1.file(Knm1.header(3, 0.6f, "body", "blade"), (byte) 0))).getMessage());
        byte[] whole = Knm1.file(Knm1.header(3, 0.6f, "body", "blade"));
        assertThrows(IOException.class, () -> KnifeMesh.parse(Arrays.copyOf(whole, whole.length - 4)));
        assertThrows(IOException.class, () -> KnifeMesh.parse(Arrays.copyOf(whole, 20)));
    }

    @Test
    void projectsTheFinishOverThePartsLongerSide() throws IOException {
        KnifeMesh knife = KnifeMesh.parse(Knm1.file(Knm1.header(3, 0.6f, "body", "blade")));

        assertArrayEquals(new float[] {0, 0, 0.5f, 0, 0.5f, 1, 0, 1}, knife.parts.get(1).finishUv, 1e-6f);
    }

    @Test
    void shadesOnlyTheFinishedPartFromItsAlbedo() throws IOException {
        KnifeMesh knife = KnifeMesh.parse(Knm1.file(Knm1.header(3, 0.6f, "body", "blade")));
        // A 2x2 albedo: the vertices at v = 1 sample the black bottom row, those at v = 0 the white top row.
        int[] albedo = {0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000, 0xFF000000};

        KnifeMesh shaded = knife.shaded(2, 2, albedo);

        assertSame(knife.parts.get(0), shaded.parts.get(0));
        int dark = Math.round(255 * 0.84f);
        assertArrayEquals(new int[] {grey(dark), grey(dark), grey(255), grey(255)}, shaded.parts.get(1).finishColor);
    }

    @Test
    void mirroringReversesTheCornersToKeepTheWinding() throws IOException {
        KnifeMesh knife = KnifeMesh.parse(Knm1.file(Knm1.header(3, 0.6f, "body", "blade")));
        List<float[]> right = new ArrayList<float[]>();
        List<float[]> left = new ArrayList<float[]>();

        knife.parts.get(0).emit((x, y, z, u, v, argb, nx, ny, nz) -> right.add(new float[] {x, y, u, v}), 1);
        knife.parts.get(0).emit((x, y, z, u, v, argb, nx, ny, nz) -> left.add(new float[] {x, y, u, v}), -1);

        assertArrayEquals(new float[] {0.1f, 0, 1, 1}, right.get(1), 1e-6f);
        assertArrayEquals(new float[] {0, 0.2f, 0, 0}, left.get(1), 1e-6f);
        assertArrayEquals(new float[] {-0.1f, 0.2f, 1, 0}, left.get(2), 1e-6f);
    }

    private static Object[] broken(String message, Consumer<JsonObject> header, Consumer<byte[]> bytes) {
        JsonObject json = Knm1.header(3, 0.6f, "body", "blade");
        if (header != null) {
            header.accept(json);
        }
        byte[] file = Knm1.file(json);
        if (bytes != null) {
            bytes.accept(file);
        }
        return new Object[] {message, file};
    }

    private static int grey(int k) {
        return 0xFF000000 | k << 16 | k << 8 | k;
    }

    private static List<String> names(KnifeMesh mesh) {
        List<String> names = new ArrayList<String>();
        for (KnifeMesh.Part part : mesh.parts) {
            names.add(part.name);
        }
        return names;
    }

    static byte[] shipped(String file) throws IOException {
        InputStream in = KnifeMeshTest.class.getResourceAsStream("/assets/recte/cosmetics/knives/" + file);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] chunk = new byte[65536];
            for (int read; (read = in.read(chunk)) != -1; ) {
                bytes.write(chunk, 0, read);
            }
            return bytes.toByteArray();
        } finally {
            in.close();
        }
    }
}
