package cc.recte.forge.terrain;

import cc.recte.module.impl.terrain.GlslSources;
import cc.recte.module.impl.terrain.MaterialBlock;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A GLSL 1.20 program from Recte's terrain shader sources, with its uniform locations. */
final class LegacyProgram {
    private static final FloatBuffer VALUES = BufferUtils.createFloatBuffer(MaterialBlock.FLOATS);
    private final int id;
    private final String name;
    private final Map<String, Integer> locations = new HashMap<String, Integer>();
    private final int[] materialLocations = new int[MaterialBlock.MEMBERS.length];

    private LegacyProgram(int id, String name) {
        this.id = id;
        this.name = name;
        for (int i = 0; i < materialLocations.length; i++) {
            materialLocations[i] = GL20.glGetUniformLocation(id, MaterialBlock.MEMBERS[i]);
        }
    }

    /**
     * Compiles and links a program; {@code vertex} and {@code fragment} are paths under assets/recte/terrain/, or a
     * vertex source of its own when it starts with "#version". Throws with the driver's log when it does not build.
     */
    static LegacyProgram build(String vertex, String fragment, List<String> defines) throws IOException {
        String vertexSource = vertex.startsWith("#version") ? vertex
                : GlslSources.load("assets/recte/terrain/" + vertex, defines, GlslSources.classpath());
        String fragmentSource = GlslSources.load("assets/recte/terrain/" + fragment, defines, GlslSources.classpath());
        int vertexShader = compile(GL20.GL_VERTEX_SHADER, vertexSource, fragment);
        int fragmentShader;
        try {
            fragmentShader = compile(GL20.GL_FRAGMENT_SHADER, fragmentSource, fragment);
        } catch (IllegalStateException e) {
            GL20.glDeleteShader(vertexShader);
            throw e;
        }
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertexShader);
        GL20.glAttachShader(program, fragmentShader);
        GL20.glLinkProgram(program);
        GL20.glDeleteShader(vertexShader);
        GL20.glDeleteShader(fragmentShader);
        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetProgramInfoLog(program, 8192);
            GL20.glDeleteProgram(program);
            throw new IllegalStateException("Terrain program " + fragment + " " + defines + " did not link: " + log);
        }
        return new LegacyProgram(program, fragment + " " + defines);
    }

    private static int compile(int type, String source, String name) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetShaderInfoLog(shader, 8192);
            GL20.glDeleteShader(shader);
            throw new IllegalStateException("Terrain shader for " + name + " did not compile: " + log);
        }
        return shader;
    }

    void use() {
        GL20.glUseProgram(id);
    }

    /** Sets every RecteMaterial member the program uses; the program must be in use. */
    void setMaterial(float[] values) {
        VALUES.clear();
        VALUES.put(values);
        int offset = 0;
        for (int i = 0; i < materialLocations.length; i++) {
            int floats = MaterialBlock.MEMBER_VEC4S[i] * 4;
            if (materialLocations[i] >= 0) {
                VALUES.limit(offset + floats).position(offset);
                if (floats == 16) {
                    GL20.glUniformMatrix4(materialLocations[i], false, VALUES);
                } else {
                    GL20.glUniform4(materialLocations[i], VALUES);
                }
                VALUES.limit(VALUES.capacity());
            }
            offset += floats;
        }
    }

    int location(String uniform) {
        Integer location = locations.get(uniform);
        if (location == null) {
            location = GL20.glGetUniformLocation(id, uniform);
            locations.put(uniform, location);
        }
        return location;
    }

    void setInt(String uniform, int value) {
        GL20.glUniform1i(location(uniform), value);
    }

    void setFloat(String uniform, float value) {
        GL20.glUniform1f(location(uniform), value);
    }

    void setVec2(String uniform, float x, float y) {
        GL20.glUniform2f(location(uniform), x, y);
    }

    void setVec3(String uniform, float x, float y, float z) {
        GL20.glUniform3f(location(uniform), x, y, z);
    }

    /** A column-major 3x3 matrix in the first nine floats of the buffer. */
    void setMat3(String uniform, FloatBuffer matrix) {
        GL20.glUniformMatrix3(location(uniform), false, matrix);
    }

    void delete() {
        GL20.glDeleteProgram(id);
    }

    @Override
    public String toString() {
        return name;
    }
}
