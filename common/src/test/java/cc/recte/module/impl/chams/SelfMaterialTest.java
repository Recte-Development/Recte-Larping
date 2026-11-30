package cc.recte.module.impl.chams;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SelfMaterialTest {
    @ParameterizedTest
    @EnumSource(SelfMaterial.class)
    void everyMaterialBuildsInBothDialects(SelfMaterial material) {
        for (boolean core : new boolean[] {true, false}) {
            String vertex = material.vertex(core);
            String fragment = material.fragment(core);

            String version = core ? "#version 330\n" : "#version 120\n";
            assertTrue(vertex.startsWith(version) && fragment.startsWith(version));
            assertTrue(vertex.contains("void main()") && fragment.contains("void main()"));
            assertTrue(fragment.contains("uniform sampler2D Sampler0;"));
        }
    }

    @Test
    void addsTheStylesDefinesAfterTheHeader() {
        String fragment = SelfMaterial.CAMO.fragment(true);

        assertTrue(fragment.contains("#define CHAMS_STYLE\n#define STYLE_CAMO\n"));
        assertTrue(fragment.indexOf("#define STYLE_CAMO") < fragment.indexOf("void main()"));
        assertTrue(SelfMaterial.SILHOUETTE.fragment(false).contains("#define DEPTH_BIAS\n"));
    }

    @Test
    void legacyTakesTheMaterialFromUniformsAndTintsOnlyWhereItShould() {
        String hologram = SelfMaterial.HOLOGRAM.vertex(false);
        String rainbow = SelfMaterial.RAINBOW.vertex(false);

        assertTrue(hologram.contains("uniform vec4 SelfColor;\nuniform vec4 SelfSecondary;\n"));
        assertTrue(hologram.contains("mix(gl_Color.rgb, SelfColor.rgb, 0.85)"));
        assertFalse(rainbow.contains("gl_Color"));
    }

    @Test
    void sortsMaterialsIntoKinds() {
        assertTrue(SelfMaterial.GLASS_MASK.isGlass());
        assertFalse(SelfMaterial.GLASS_MASK.isChams());
        assertTrue(SelfMaterial.GHOST.isChams());
        assertFalse(SelfMaterial.RAINBOW.isGlass() || SelfMaterial.RAINBOW.isChams());
    }
}
