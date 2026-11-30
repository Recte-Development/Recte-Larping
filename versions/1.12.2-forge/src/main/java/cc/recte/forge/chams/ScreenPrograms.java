package cc.recte.forge.chams;

import cc.recte.Recte;
import cc.recte.module.impl.chams.ScreenShader;
import cc.recte.module.impl.world.FullscreenQuad;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The legacy GLSL 120 programs of the {@link ScreenShader} passes, built on first use. Callers hold the GL state
 * themselves: these methods bind programs and textures with plain GL calls, so they belong between
 * {@code glPushAttrib} and {@code glPopAttrib}, away from GlStateManager's caches.
 */
final class ScreenPrograms {
    private static final Map<ScreenShader, Program> PROGRAMS = new EnumMap<ScreenShader, Program>(ScreenShader.class);

    private ScreenPrograms() {
    }

    /** The linked program, or null if it failed to build, which is logged once. */
    static Program get(ScreenShader shader) {
        if (!PROGRAMS.containsKey(shader)) {
            PROGRAMS.put(shader, build(shader));
        }
        return PROGRAMS.get(shader);
    }

    /** Draws a full-screen quad with the program, its parameters and textures on units 0, 1, ... in sampler order. */
    static void draw(Program program, float[] parameters, int... textures) {
        GL20.glUseProgram(program.id);
        for (int i = 0; i < program.parameterLocations.length; i++) {
            GL20.glUniform4f(program.parameterLocations[i], parameters[i * 4], parameters[i * 4 + 1],
                    parameters[i * 4 + 2], parameters[i * 4 + 3]);
        }
        for (int unit = textures.length - 1; unit >= 0; unit--) {
            GL13.glActiveTexture(GL13.GL_TEXTURE0 + unit);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textures[unit]);
        }
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
    }

    private static Program build(ScreenShader shader) {
        int vertex = compile(shader, GL20.GL_VERTEX_SHADER, FullscreenQuad.LEGACY_VERTEX);
        int fragment = compile(shader, GL20.GL_FRAGMENT_SHADER, shader.source(false));
        Program program = null;
        if (vertex != 0 && fragment != 0) {
            int id = GL20.glCreateProgram();
            GL20.glAttachShader(id, vertex);
            GL20.glAttachShader(id, fragment);
            GL20.glLinkProgram(id);
            if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
                program = new Program(id, shader);
            } else {
                LogManager.getLogger(Recte.NAME).error("The {} shader did not link: {}", shader,
                        GL20.glGetProgramInfoLog(id, 4096));
                GL20.glDeleteProgram(id);
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        return program;
    }

    private static int compile(ScreenShader shader, int type, String source) {
        int id = GL20.glCreateShader(type);
        GL20.glShaderSource(id, source);
        GL20.glCompileShader(id);
        if (GL20.glGetShaderi(id, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
            return id;
        }
        LogManager.getLogger(Recte.NAME).error("The {} shader did not compile: {}", shader,
                GL20.glGetShaderInfoLog(id, 4096));
        GL20.glDeleteShader(id);
        return 0;
    }

    static final class Program {
        final int id;
        final int[] parameterLocations;

        private Program(int id, ScreenShader shader) {
            this.id = id;
            GL20.glUseProgram(id);
            List<String> samplers = shader.samplers();
            for (int unit = 0; unit < samplers.size(); unit++) {
                GL20.glUniform1i(GL20.glGetUniformLocation(id, samplers.get(unit)), unit);
            }
            List<String> fields = shader.parameters() == null ? java.util.Collections.<String>emptyList()
                    : shader.parameters().fields;
            parameterLocations = new int[fields.size()];
            for (int i = 0; i < parameterLocations.length; i++) {
                parameterLocations[i] = GL20.glGetUniformLocation(id, fields.get(i));
            }
            GL20.glUseProgram(0);
        }
    }
}
