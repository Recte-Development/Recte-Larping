package cc.recte.module.impl.terrain;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlslSourcesTest {
    private final Map<String, String> files = new HashMap<String, String>();

    @Test
    void resolvesNamespacedAndRelativeImportsOnce() throws IOException {
        files.put("assets/recte/terrain/main.fsh", "#version 120\n#moj_import \"local.glsl\"\n"
                + "#moj_import <recte:terrain/noise.glsl>\nvoid main() {}\n");
        files.put("assets/recte/terrain/local.glsl", "#moj_import <recte:terrain/noise.glsl>\nfloat local;\n");
        files.put("assets/recte/shaders/include/terrain/noise.glsl", "float noise;\n");

        String source = GlslSources.load("assets/recte/terrain/main.fsh", Collections.<String>emptyList(),
                files::get);

        assertEquals("#version 120\nfloat noise;\n\nfloat local;\n\n\nvoid main() {}\n", source);
    }

    @Test
    void addsDefinesAfterTheVersionLine() throws IOException {
        files.put("a/main.vsh", "#version 120\nvoid main() {}\n");

        String source = GlslSources.load("a/main.vsh", Arrays.asList("RECTE_WATER", "LEVEL 2"), files::get);

        assertEquals("#version 120\n#define RECTE_WATER\n#define LEVEL 2\nvoid main() {}\n", source);
    }

    @Test
    void missingImportsNameTheFile() {
        files.put("a/main.vsh", "#version 120\n#moj_import <recte:gone.glsl>\n");

        IOException error = assertThrows(IOException.class,
                () -> GlslSources.load("a/main.vsh", Collections.<String>emptyList(), files::get));
        assertTrue(error.getMessage().contains("assets/recte/shaders/include/gone.glsl"));
    }

    @Test
    void everyShippedLegacyProgramResolves() throws IOException {
        for (String name : new String[]{"terrain.vsh", "terrain.fsh", "wet_reflection.fsh", "underwater.fsh",
                "droplet_surface.vsh", "droplet_surface.fsh", "droplet_composite.fsh", "snowflake.vsh",
                "snowflake.fsh"}) {
            String source = GlslSources.load("assets/recte/terrain/" + name, Collections.singletonList("RECTE_WATER"),
                    GlslSources.classpath());
            // Checkouts may turn the files' line endings into CRLF.
            assertTrue(source.matches("(?s)#version 120\\r?\\n#define RECTE_WATER\\n.*"), name);
            assertFalse(source.contains("#moj_import"), name);
        }
    }
}
