package cc.recte.forge.world;

import cc.recte.Recte;
import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.world.BloomShaders;
import cc.recte.module.impl.world.FullscreenQuad;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Block Overlay's bloom: the glow ribbons go into a framebuffer the size of the main one that shares its depth
 * buffer, so walls hide them, and {@link BloomShaders}' passes blur it and add it over the main framebuffer. The
 * programs are GLSL 1.20 run through GL20, so callers check {@code WorldShaders.supported()} first.
 */
public final class OverlayBloom {
    private static Framebuffer glow;
    /** Per blur level, the horizontal pass's framebuffer and then the vertical pass's, which holds the level. */
    private static final Framebuffer[][] levels = new Framebuffer[BloomShaders.LEVELS][2];
    /** 0 until built, -1 once building failed. */
    private static int blurProgram;
    private static int compositeProgram;
    private static int stepUniform;

    private OverlayBloom() {
    }

    /**
     * Draws the bloom of the overlay's current box while the world's matrices are set. vertices places world
     * positions in the current modelview frame; the eye position, in world coordinates, orients the ribbons.
     */
    public static void draw(BlockOverlay overlay, BlockOverlay.QuadConsumer vertices, double eyeX, double eyeY,
                            double eyeZ) {
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer main = mc.getFramebuffer();
        if (!OpenGlHelper.isFramebufferEnabled() || !buildPrograms()) {
            return;
        }
        int width = main.framebufferWidth;
        int height = main.framebufferHeight;
        // Creating framebuffers goes through GlStateManager and binds the default one, so it happens before the
        // state below is pushed, and the main one is bound again after.
        if (resize(width, height)) {
            main.bindFramebuffer(false);
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_VIEWPORT_BIT);
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, glow.framebufferObject);
        OpenGlHelper.glFramebufferRenderbuffer(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_DEPTH_ATTACHMENT,
                OpenGlHelper.GL_RENDERBUFFER, main.depthBuffer);
        GL11.glClearColor(0, 0, 0, 0);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        overlay.emitGlow(vertices, eyeX, eyeY, eyeZ);
        tessellator.draw();

        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        int source = glow.framebufferTexture;
        for (Framebuffer[] level : levels) {
            GL11.glDisable(GL11.GL_BLEND);
            blur(level[0], source, 1f / level[0].framebufferWidth, 0);
            blur(level[1], level[0].framebufferTexture, 0, 1f / level[1].framebufferHeight);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, main.framebufferObject);
            GL11.glViewport(0, 0, width, height);
            GL20.glUseProgram(compositeProgram);
            quad(level[1].framebufferTexture);
            source = level[1].framebufferTexture;
        }
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
    }

    /** Deleting a framebuffer binds the default one, so callers bind the main one again after. */
    public static void release() {
        if (glow == null) {
            return;
        }
        glow.deleteFramebuffer();
        glow = null;
        for (Framebuffer[] level : levels) {
            level[0].deleteFramebuffer();
            level[1].deleteFramebuffer();
            level[0] = null;
            level[1] = null;
        }
    }

    /** Returns true when the framebuffers were created anew, which leaves the default framebuffer bound. */
    private static boolean resize(int width, int height) {
        if (glow != null && glow.framebufferWidth == width && glow.framebufferHeight == height) {
            return false;
        }
        release();
        glow = new Framebuffer(width, height, false);
        for (int i = 0; i < levels.length; i++) {
            int divisor = BloomShaders.DOWNSAMPLE << i;
            for (int pass = 0; pass < 2; pass++) {
                levels[i][pass] = new Framebuffer(Math.max(1, width / divisor), Math.max(1, height / divisor), false);
                levels[i][pass].setFramebufferFilter(GL11.GL_LINEAR);
            }
        }
        glow.setFramebufferFilter(GL11.GL_LINEAR);
        return true;
    }

    /** One blur pass into target; the step is one target texel along the blur axis, in texture coordinates. */
    private static void blur(Framebuffer target, int source, float stepX, float stepY) {
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, target.framebufferObject);
        GL11.glViewport(0, 0, target.framebufferWidth, target.framebufferHeight);
        GL20.glUseProgram(blurProgram);
        GL20.glUniform2f(stepUniform, stepX, stepY);
        quad(source);
    }

    private static void quad(int texture) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
    }

    private static boolean buildPrograms() {
        if (blurProgram != 0) {
            return blurProgram > 0;
        }
        blurProgram = link(BloomShaders.LEGACY_BLUR);
        compositeProgram = link(BloomShaders.LEGACY_COMPOSITE);
        if (blurProgram < 0 || compositeProgram < 0) {
            blurProgram = -1;
            return false;
        }
        stepUniform = GL20.glGetUniformLocation(blurProgram, "Step");
        return true;
    }

    /** The linked program with Source on texture unit 0, or -1 after logging why it did not build. */
    private static int link(String fragmentSource) {
        int vertex = compile(GL20.GL_VERTEX_SHADER, FullscreenQuad.LEGACY_VERTEX);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, fragmentSource);
        int program = -1;
        if (vertex != 0 && fragment != 0) {
            int linked = GL20.glCreateProgram();
            GL20.glAttachShader(linked, vertex);
            GL20.glAttachShader(linked, fragment);
            GL20.glLinkProgram(linked);
            if (GL20.glGetProgrami(linked, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
                program = linked;
                GL20.glUseProgram(program);
                GL20.glUniform1i(GL20.glGetUniformLocation(program, "Source"), 0);
                GL20.glUseProgram(0);
            } else {
                LogManager.getLogger(Recte.NAME).error("Block Overlay bloom shader did not link, bloom stays off: {}",
                        GL20.glGetProgramInfoLog(linked, 4096));
                GL20.glDeleteProgram(linked);
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        return program;
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
            return shader;
        }
        LogManager.getLogger(Recte.NAME).error("Block Overlay bloom shader did not compile, bloom stays off: {}",
                GL20.glGetShaderInfoLog(shader, 4096));
        GL20.glDeleteShader(shader);
        return 0;
    }
}
