package cc.recte.forge.platform;

import cc.recte.Recte;
import net.minecraft.client.renderer.OpenGlHelper;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/**
 * Blurs a box of the bound framebuffer into a texture: the box and a margin for the blur's reach are copied once,
 * halved while the blur is wide enough not to need the detail, and blurred there in two separable Gaussian passes.
 * All of it is raw GL inside an attribute push and pop, so GlStateManager's cache stays true. The textures,
 * framebuffers and shader are made on first use and follow the window's size.
 */
final class FrameBlur {
    private static final int LEVELS = 3;
    private static final int FRAMEBUFFER_BINDING = 0x8CA6;
    private static final String VERTEX_SHADER = "#version 120\n"
            + "varying vec2 texCoord;\n"
            + "void main() {\n"
            + "    gl_Position = gl_Vertex;\n"
            + "    texCoord = gl_MultiTexCoord0.st;\n"
            + "}\n";
    /** Bounds holds the texture coordinates of the copied area's outermost texel centers, which no tap reads past. */
    private static final String FRAGMENT_SHADER = "#version 120\n"
            + "uniform sampler2D Source;\n"
            + "uniform vec2 Step;\n"
            + "uniform vec4 Bounds;\n"
            + "uniform int Taps;\n"
            + "uniform float Offsets[" + BlurKernel.MAX_TAPS + "];\n"
            + "uniform float Weights[" + BlurKernel.MAX_TAPS + "];\n"
            + "varying vec2 texCoord;\n"
            + "vec4 tap(vec2 uv) {\n"
            + "    return texture2D(Source, clamp(uv, Bounds.xy, Bounds.zw));\n"
            + "}\n"
            + "void main() {\n"
            + "    vec4 sum = tap(texCoord) * Weights[0];\n"
            + "    for (int i = 1; i < " + BlurKernel.MAX_TAPS + "; i++) {\n"
            + "        if (i >= Taps) {\n"
            + "            break;\n"
            + "        }\n"
            + "        vec2 offset = Step * Offsets[i];\n"
            + "        sum += (tap(texCoord + offset) + tap(texCoord - offset)) * Weights[i];\n"
            + "    }\n"
            + "    gl_FragColor = vec4(sum.rgb, 1.0);\n"
            + "}\n";

    private final BlurKernel kernel = new BlurKernel();
    private final FloatBuffer offsets = BufferUtils.createFloatBuffer(BlurKernel.MAX_TAPS);
    private final FloatBuffer weights = BufferUtils.createFloatBuffer(BlurKernel.MAX_TAPS);
    /** Per level, the copy or halving target and the target of the first pass. */
    private final Target[] blurred = new Target[LEVELS];
    private final Target[] crossways = new Target[LEVELS];
    private int windowWidth;
    private int windowHeight;
    /** 0 until built, -1 once building failed or the GPU lacks shaders or framebuffers. */
    private int program;
    private int stepUniform;
    private int boundsUniform;
    private int tapsUniform;
    private int offsetsUniform;
    private int weightsUniform;

    /**
     * Blurs around the box, given in framebuffer pixels from the top left of a window of the given size, and
     * returns the texture holding the result, or 0 when this GPU cannot blur. {@code mapping} receives where the
     * texture holds each GUI pixel at the scale factor: u = mapping[0] x + mapping[1], v = mapping[2] y + mapping[3].
     */
    int blur(int left, int top, int right, int bottom, int windowWidth, int windowHeight, int scaleFactor,
             float sigma, float[] mapping) {
        if (!buildProgram()) {
            return 0;
        }
        int level = sigma < 2 ? 0 : sigma < 4 ? 1 : 2;
        int downscale = 1 << level;
        kernel.set(sigma / downscale);
        int margin = (int) Math.ceil(3 * sigma) + downscale;
        int copyLeft = Math.max(0, left - margin);
        int copyRight = Math.min(windowWidth, right + margin);
        // GL counts rows from the bottom.
        int copyBottom = Math.max(0, windowHeight - bottom - margin);
        int copyTop = Math.min(windowHeight, windowHeight - top + margin);
        if (copyRight <= copyLeft || copyTop <= copyBottom) {
            return 0;
        }
        resize(windowWidth, windowHeight);
        int previousFramebuffer = GL11.glGetInteger(FRAMEBUFFER_BINDING);
        int previousUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_VIEWPORT_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glColorMask(true, true, true, true);
            for (int made = 0; made <= level; made++) {
                target(blurred, made);
            }
            target(crossways, level);
            // Making a target binds its framebuffer, so the copy reads from the caller's again.
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFramebuffer);
            int width = copyRight - copyLeft;
            int height = copyTop - copyBottom;
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, blurred[0].texture);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, copyLeft, copyBottom, width, height);
            GL20.glUseProgram(program);
            for (int halving = 1; halving <= level; halving++) {
                int sourceWidth = width;
                int sourceHeight = height;
                width = (width + 1) / 2;
                height = (height + 1) / 2;
                pass(blurred[halving - 1], sourceWidth, sourceHeight, blurred[halving], width, height, 0, 0, false);
            }
            pass(blurred[level], width, height, crossways[level], width, height, 1, 0, true);
            pass(crossways[level], width, height, blurred[level], width, height, 0, 1, true);
            Target result = blurred[level];
            float texels = (float) downscale;
            mapping[0] = scaleFactor / (texels * result.width);
            mapping[1] = -copyLeft / (texels * result.width);
            mapping[2] = -scaleFactor / (texels * result.height);
            mapping[3] = (windowHeight - copyBottom) / (texels * result.height);
            return result.texture;
        } finally {
            GL20.glUseProgram(0);
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, previousFramebuffer);
            GL11.glPopAttrib();
            GL13.glActiveTexture(previousUnit);
        }
    }

    /**
     * Draws the source's lower-left area into the target's lower-left area, blurring along the step (in texels of
     * the source) or, without the blur, as a plain copy, which halves the image when the target is half the size:
     * linear filtering then averages each 2x2 block.
     */
    private void pass(Target source, int sourceWidth, int sourceHeight, Target target, int width, int height,
                      int stepX, int stepY, boolean blur) {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target.framebuffer);
        GL11.glViewport(0, 0, width, height);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, source.texture);
        GL20.glUniform2f(stepUniform, stepX / (float) source.width, stepY / (float) source.height);
        GL20.glUniform4f(boundsUniform, 0.5f / source.width, 0.5f / source.height,
                (sourceWidth - 0.5f) / source.width, (sourceHeight - 0.5f) / source.height);
        GL20.glUniform1i(tapsUniform, blur ? kernel.taps : 1);
        weights.clear();
        weights.put(kernel.weights);
        if (!blur) {
            weights.put(0, 1);
        }
        weights.flip();
        offsets.clear();
        offsets.put(kernel.offsets);
        offsets.flip();
        GL20.glUniform1(offsetsUniform, offsets);
        GL20.glUniform1(weightsUniform, weights);
        float u = sourceWidth / (float) source.width;
        float v = sourceHeight / (float) source.height;
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(-1, -1);
        GL11.glTexCoord2f(u, 0);
        GL11.glVertex2f(1, -1);
        GL11.glTexCoord2f(u, v);
        GL11.glVertex2f(1, 1);
        GL11.glTexCoord2f(0, v);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
    }

    /** Drops the targets when the window changes size; {@link #target} makes them again at the new size. */
    private void resize(int width, int height) {
        if (width == windowWidth && height == windowHeight) {
            return;
        }
        for (Target[] targets : new Target[][] {blurred, crossways}) {
            for (int level = 0; level < LEVELS; level++) {
                if (targets[level] != null) {
                    targets[level].delete();
                    targets[level] = null;
                }
            }
        }
        windowWidth = width;
        windowHeight = height;
    }

    private Target target(Target[] targets, int level) {
        if (targets[level] == null) {
            targets[level] = new Target((windowWidth + (1 << level) - 1) >> level,
                    (windowHeight + (1 << level) - 1) >> level);
        }
        return targets[level];
    }

    private boolean buildProgram() {
        if (program != 0) {
            return program > 0;
        }
        program = -1;
        if (!GLContext.getCapabilities().OpenGL20 || !OpenGlHelper.framebufferSupported) {
            LogManager.getLogger(Recte.NAME).warn("Blur needs OpenGL 2.0 and framebuffers; panels stay unblurred");
            return false;
        }
        int vertex = compile(GL20.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
        if (vertex != 0 && fragment != 0) {
            int linked = GL20.glCreateProgram();
            GL20.glAttachShader(linked, vertex);
            GL20.glAttachShader(linked, fragment);
            GL20.glLinkProgram(linked);
            if (GL20.glGetProgrami(linked, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
                program = linked;
            } else {
                LogManager.getLogger(Recte.NAME).error("Blur shader did not link, panels stay unblurred: {}",
                        GL20.glGetProgramInfoLog(linked, 4096));
                GL20.glDeleteProgram(linked);
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (program < 0) {
            return false;
        }
        stepUniform = GL20.glGetUniformLocation(program, "Step");
        boundsUniform = GL20.glGetUniformLocation(program, "Bounds");
        tapsUniform = GL20.glGetUniformLocation(program, "Taps");
        offsetsUniform = GL20.glGetUniformLocation(program, "Offsets");
        weightsUniform = GL20.glGetUniformLocation(program, "Weights");
        GL20.glUseProgram(program);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "Source"), 0);
        GL20.glUseProgram(0);
        return true;
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
            return shader;
        }
        LogManager.getLogger(Recte.NAME).error("Blur shader did not compile, panels stay unblurred: {}",
                GL20.glGetShaderInfoLog(shader, 4096));
        GL20.glDeleteShader(shader);
        return 0;
    }

    /** A linearly filtered texture with a framebuffer drawing into it. */
    private static final class Target {
        final int width;
        final int height;
        final int texture;
        final int framebuffer;

        Target(int width, int height) {
            this.width = width;
            this.height = height;
            texture = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA,
                    GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            framebuffer = OpenGlHelper.glGenFramebuffers();
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, framebuffer);
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0,
                    GL11.GL_TEXTURE_2D, texture, 0);
            int status = OpenGlHelper.glCheckFramebufferStatus(OpenGlHelper.GL_FRAMEBUFFER);
            if (status != OpenGlHelper.GL_FRAMEBUFFER_COMPLETE) {
                throw new IllegalStateException("Blur framebuffer of " + width + "x" + height
                        + " is incomplete, status " + status);
            }
        }

        void delete() {
            OpenGlHelper.glDeleteFramebuffers(framebuffer);
            GL11.glDeleteTextures(texture);
        }
    }
}
