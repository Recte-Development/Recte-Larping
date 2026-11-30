package cc.recte.module.impl.sky;

import cc.recte.module.impl.sky.SkyShaders.Dialect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyShadersTest {
    @ParameterizedTest
    @EnumSource(SkyStyle.class)
    void everyStyleAssemblesInBothDialects(SkyStyle style) throws IOException {
        for (Dialect dialect : Dialect.values()) {
            String vertex = SkyShaders.vertex(style, dialect);
            String fragment = SkyShaders.fragment(style, dialect);
            String version = dialect == Dialect.CORE ? "#version 330\n" : "#version 120\n#define RECTE_LEGACY\n";

            assertTrue(vertex.startsWith(version), vertex);
            assertTrue(fragment.startsWith(version), fragment);
            assertTrue(vertex.contains("void main()"));
            assertTrue(fragment.contains("void main()"));
            assertFalse(fragment.contains("#moj_import"));
            for (String field : style.layout().fields()) {
                assertTrue(fragment.contains(field + ";"), field + " missing from " + style);
            }
        }
    }

    @Test
    void coreDeclaresTheUniformBlockAndLegacyPlainUniforms() throws IOException {
        String core = SkyShaders.fragment(SkyStyle.WORLD_ISRAEL_FLAG, Dialect.CORE);
        String legacy = SkyShaders.fragment(SkyStyle.WORLD_ISRAEL_FLAG, Dialect.LEGACY);

        assertTrue(core.contains("layout(std140) uniform SkyPalette {\n    vec4 FlagParameters;\n};\n"));
        assertTrue(core.contains("out vec4 fragColor;"));
        assertTrue(legacy.contains("uniform vec4 FlagParameters;\n"));
        assertTrue(legacy.contains("#define fragColor gl_FragColor"));
        assertFalse(legacy.contains("layout("));
    }

    @Test
    void worldVerticesReadVanillaMatricesAndShaderVerticesThePalette() throws IOException {
        assertTrue(SkyShaders.vertex(SkyStyle.WORLD_OCEAN, Dialect.CORE).contains("uniform DynamicTransforms"));
        assertTrue(SkyShaders.vertex(SkyStyle.WORLD_OCEAN, Dialect.LEGACY)
                .contains("#define ProjMat gl_ProjectionMatrix"));
        assertTrue(SkyShaders.vertex(SkyStyle.CHRISTMAS, Dialect.LEGACY).contains("uniform vec4 SkyCamera;"));
    }

    @Test
    void cubeHasTwoTrianglesOnEachOfItsSixFaces() {
        float[] cube = SkyShaders.CUBE;
        assertEquals(36 * 3, cube.length);
        Set<String> faces = new HashSet<String>();
        for (int triangle = 0; triangle < 12; triangle++) {
            int base = triangle * 9;
            for (int axis = 0; axis < 3; axis++) {
                float first = cube[base + axis];
                if (first == cube[base + 3 + axis] && first == cube[base + 6 + axis]) {
                    faces.add(axis + ":" + first);
                }
            }
            for (int i = 0; i < 9; i++) {
                assertEquals(1, Math.abs(cube[base + i]));
            }
        }
        assertEquals(6, faces.size());
    }
}
