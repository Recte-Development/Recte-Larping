package cc.recte.module.impl.chams;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScreenShaderTest {
    @ParameterizedTest
    @EnumSource(ScreenShader.class)
    void everyShaderLoadsInBothDialects(ScreenShader shader) {
        String core = shader.source(true);
        String legacy = shader.source(false);

        assertTrue(core.startsWith("#version 330\n"));
        assertTrue(legacy.startsWith("#version 120\n"));
        assertTrue(core.contains("void main()") && legacy.contains("void main()"));
        for (String sampler : shader.samplers()) {
            assertTrue(core.contains("uniform sampler2D " + sampler + ";"), sampler);
        }
    }

    @Test
    void declaresParametersAsABlockOrAsUniforms() {
        String core = ScreenShader.EDGE.source(true);
        String legacy = ScreenShader.EDGE.source(false);

        assertTrue(core.contains("layout(std140) uniform ChamsParameters {\n    vec4 Shape;\n"));
        assertTrue(legacy.contains("uniform vec4 Shape;\nuniform vec4 Motion;\n"));
        assertEquals(24, ScreenShader.Parameters.CHAMS.floatCount());
    }

    @Test
    void putsColorsInVec4Order() {
        float[] out = new float[5];

        ScreenShader.putColor(out, 1, 0x80FF4000);

        assertEquals(1, out[1], 1e-6f);
        assertEquals(0x40 / 255f, out[2], 1e-6f);
        assertEquals(0, out[3], 1e-6f);
        assertEquals(0x80 / 255f, out[4], 1e-6f);
    }
}
