package cc.recte.forge.gui;

import cc.recte.Recte;
import cc.recte.forge.platform.GuiRenderer;
import cc.recte.gui.menu.Goo;
import cc.recte.gui.menu.GooDrawer;
import cc.recte.gui.menu.GooField;
import cc.recte.gui.menu.GooShaders;
import cc.recte.platform.Renderer;
import net.minecraft.client.renderer.OpenGlHelper;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

import java.nio.IntBuffer;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The menu labels' goo on 1.8.9 and 1.12.2: a GLSL 1.20 program drawn straight through GL between the GUI
 * renderer's batches, with one texture per label field. GL state goes back as it was, so the game's cached state
 * stays true.
 */
public final class LegacyGooDrawer implements GooDrawer {
    private static final int CACHED_FIELDS = 24;

    /** Render thread only, least recently drawn first. */
    private final Map<GooField, Integer> textures = new LinkedHashMap<GooField, Integer>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<GooField, Integer> eldest) {
            if (size() <= CACHED_FIELDS) {
                return false;
            }
            GL11.glDeleteTextures(eldest.getValue());
            return true;
        }
    };
    /** 0 until built, -1 once building failed. */
    private int program;
    private int fieldUniform;
    private int fieldSizeUniform;
    private int dropUniform;
    private int amountsUniform;
    private int clockUniform;
    private int accentUniform;

    /** False where shaders are unsupported, the program does not build, or the frame is not the GUI renderer's. */
    @Override
    public boolean draw(Renderer renderer, Goo goo) {
        if (!(renderer instanceof GuiRenderer) || !OpenGlHelper.shadersSupported || !buildProgram()) {
            return false;
        }
        ((GuiRenderer) renderer).flush();
        int texture = texture(goo.field);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
        // Whichever unit is active; the attribute stack puts its binding back.
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) - GL13.GL_TEXTURE0;
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL20.glUseProgram(program);
        GL20.glUniform1i(fieldUniform, unit);
        GL20.glUniform2f(fieldSizeUniform, goo.field.width(), goo.field.height());
        GL20.glUniform2f(dropUniform, goo.dropX, goo.dropY);
        GL20.glUniform3f(amountsUniform, goo.near, goo.strength, goo.focus);
        GL20.glUniform1f(clockUniform, goo.clock);
        GL20.glUniform4f(accentUniform, (goo.argb >>> 16 & 0xFF) / 255f, (goo.argb >>> 8 & 0xFF) / 255f,
                (goo.argb & 0xFF) / 255f, (goo.argb >>> 24) / 255f);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(goo.texelLeft, goo.texelTop);
        GL11.glVertex2f(goo.left, goo.top);
        GL11.glTexCoord2f(goo.texelLeft, goo.texelBottom);
        GL11.glVertex2f(goo.left, goo.bottom);
        GL11.glTexCoord2f(goo.texelRight, goo.texelBottom);
        GL11.glVertex2f(goo.right, goo.bottom);
        GL11.glTexCoord2f(goo.texelRight, goo.texelTop);
        GL11.glVertex2f(goo.right, goo.top);
        GL11.glEnd();
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
        return true;
    }

    private boolean buildProgram() {
        if (program != 0) {
            return program > 0;
        }
        program = -1;
        int vertex = compile(GL20.GL_VERTEX_SHADER, GooShaders.LEGACY_VERTEX);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, GooShaders.LEGACY_FRAGMENT);
        if (vertex != 0 && fragment != 0) {
            int linked = GL20.glCreateProgram();
            GL20.glAttachShader(linked, vertex);
            GL20.glAttachShader(linked, fragment);
            GL20.glLinkProgram(linked);
            if (GL20.glGetProgrami(linked, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
                program = linked;
            } else {
                LogManager.getLogger(Recte.NAME).error("Menu goo shader did not link, labels glow instead: {}",
                        GL20.glGetProgramInfoLog(linked, 4096));
                GL20.glDeleteProgram(linked);
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (program < 0) {
            return false;
        }
        fieldUniform = GL20.glGetUniformLocation(program, "Field");
        fieldSizeUniform = GL20.glGetUniformLocation(program, "FieldSize");
        dropUniform = GL20.glGetUniformLocation(program, "Drop");
        amountsUniform = GL20.glGetUniformLocation(program, "Amounts");
        clockUniform = GL20.glGetUniformLocation(program, "Clock");
        accentUniform = GL20.glGetUniformLocation(program, "Accent");
        return true;
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
            return shader;
        }
        LogManager.getLogger(Recte.NAME).error("Menu goo shader did not compile, labels glow instead: {}",
                GL20.glGetShaderInfoLog(shader, 4096));
        GL20.glDeleteShader(shader);
        return 0;
    }

    /** Uploads the field once: one level, linear filtering, clamped at its edges. */
    private int texture(GooField field) {
        Integer cached = textures.get(field);
        if (cached != null) {
            return cached;
        }
        int texture = GL11.glGenTextures();
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT);
        GL11.glPushClientAttrib(GL11.GL_CLIENT_PIXEL_STORE_BIT);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        IntBuffer pixels = BufferUtils.createIntBuffer(field.width() * field.height());
        pixels.put(field.encoded()).flip();
        // Packed BGRA in reverse order reads each int as ARGB on any byte order.
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, field.width(), field.height(), 0, GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        GL11.glPopClientAttrib();
        GL11.glPopAttrib();
        textures.put(field, texture);
        return texture;
    }
}
