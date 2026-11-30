package cc.recte.forge.chams;

import cc.recte.module.impl.EchoHand;
import cc.recte.module.impl.HandChams;
import cc.recte.module.impl.chams.ScreenShader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

import java.nio.ByteBuffer;
import java.util.function.Consumer;

/**
 * Hand Chams and EchoHand around the first-person hand pass. {@link #begin} copies the frame before the hands are
 * drawn; {@link #end} finds the hands from what changed and from the depth buffer, which is cleared right before
 * the pass, then draws Hand Chams and after it EchoHand over the frame, as the reference client orders them.
 */
public final class HandPass {
    private static final String NO_SHADERS = "Needs OpenGL shaders, which this graphics driver does not offer";
    private static final String NO_FRAMEBUFFERS = "Needs framebuffers, which are turned off in the video settings";
    private static final String SHADER_FAILED = "Its shaders did not build on this graphics driver; see the log";
    private static final int ATTRIBUTES = GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
            | GL11.GL_TEXTURE_BIT | GL11.GL_VIEWPORT_BIT;

    private static final float[] PARAMETERS = new float[24];
    private static int width;
    private static int height;
    /** Copies of the frame before and after the hand pass, and of the hand pass's depth. */
    private static int before;
    private static int after;
    private static int depth;
    private static Framebuffer mask;
    private static Framebuffer edge;
    private static Framebuffer ping;
    private static Framebuffer pong;
    private static Framebuffer history;
    private static Framebuffer next;
    private static boolean chamsCaptured;
    private static boolean echoCaptured;

    private HandPass() {
    }

    /** Right before the hands are drawn, with the main framebuffer bound. */
    public static void begin() {
        chamsCaptured = false;
        echoCaptured = false;
        Minecraft mc = Minecraft.getMinecraft();
        HandChams chams = HandChams.enabled();
        EchoHand echo = EchoHand.enabled();
        String problem = !OpenGlHelper.shadersSupported ? NO_SHADERS
                : !OpenGlHelper.isFramebufferEnabled() ? NO_FRAMEBUFFERS : "";
        boolean drawChams = chams != null && ready(chams::unavailable, problem, ScreenShader.HAND_MASK,
                ScreenShader.EDGE, ScreenShader.BLUR, ScreenShader.COMPOSITE);
        boolean holdsItem = !mc.player.getHeldItemMainhand().isEmpty() || !mc.player.getHeldItemOffhand().isEmpty();
        boolean drawEcho = echo != null && echo.draws(holdsItem) && ready(echo::unavailable, problem, echo.shader());
        Framebuffer main = mc.getFramebuffer();
        if (main.framebufferWidth != width || main.framebufferHeight != height) {
            releaseChams();
            releaseEcho();
            releaseCopies();
            width = main.framebufferWidth;
            height = main.framebufferHeight;
        }
        if (!drawChams) {
            releaseChams();
        } else if (mask == null) {
            mask = target();
            edge = target();
            ping = target();
            pong = target();
        }
        if (!drawEcho) {
            releaseEcho();
        } else if (history == null) {
            history = target();
            next = target();
        }
        if (!drawChams && !drawEcho) {
            releaseCopies();
            return;
        }
        // Creating framebuffers binds the default one.
        main.bindFramebuffer(true);
        GL11.glPushAttrib(ATTRIBUTES);
        if (before == 0) {
            before = texture(GL11.GL_LINEAR, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE);
            after = texture(GL11.GL_LINEAR, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE);
            depth = texture(GL11.GL_NEAREST, GL14.GL_DEPTH_COMPONENT24, GL11.GL_DEPTH_COMPONENT,
                    GL11.GL_UNSIGNED_INT);
        }
        copy(before);
        GL11.glPopAttrib();
        chamsCaptured = drawChams;
        echoCaptured = drawEcho;
    }

    /** Right after the hands are drawn, with the main framebuffer still bound. */
    public static void end(float partialTicks) {
        if (!chamsCaptured && !echoCaptured) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer main = mc.getFramebuffer();
        GL11.glPushAttrib(ATTRIBUTES);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_LIGHTING);
        copy(after);
        copy(depth);
        if (chamsCaptured) {
            drawChams(HandChams.enabled(), main);
            // EchoHand traces the hands as drawn, outline included.
            copy(after);
        }
        if (echoCaptured) {
            drawEcho(EchoHand.enabled(), main, mc.player, partialTicks);
        }
        chamsCaptured = false;
        echoCaptured = false;
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
    }

    /** Reports the problem, or else a shader that does not build, to the module; true if there is neither. */
    private static boolean ready(Consumer<String> status, String problem, ScreenShader... shaders) {
        for (int i = 0; problem.isEmpty() && i < shaders.length; i++) {
            if (ScreenPrograms.get(shaders[i]) == null) {
                problem = SHADER_FAILED;
            }
        }
        status.accept(problem);
        return problem.isEmpty();
    }

    private static void drawChams(HandChams chams, Framebuffer main) {
        ScreenPrograms.Program blur = ScreenPrograms.get(ScreenShader.BLUR);
        chams.advance(System.nanoTime());
        GL11.glDisable(GL11.GL_BLEND);
        mask.bindFramebuffer(true);
        ScreenPrograms.draw(ScreenPrograms.get(ScreenShader.HAND_MASK), PARAMETERS, before, after, depth);
        edge.bindFramebuffer(true);
        ScreenPrograms.draw(ScreenPrograms.get(ScreenShader.EDGE), chams.parameters(PARAMETERS, width, height, 0, 0),
                mask.framebufferTexture);
        int glow = edge.framebufferTexture;
        if (chams.glows()) {
            ping.bindFramebuffer(true);
            ScreenPrograms.draw(blur, chams.parameters(PARAMETERS, width, height, 1, 0), edge.framebufferTexture);
            pong.bindFramebuffer(true);
            ScreenPrograms.draw(blur, chams.parameters(PARAMETERS, width, height, 0, 1), ping.framebufferTexture);
            glow = pong.framebufferTexture;
        }
        main.bindFramebuffer(true);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ONE_MINUS_SRC_ALPHA);
        ScreenPrograms.draw(ScreenPrograms.get(ScreenShader.COMPOSITE),
                chams.parameters(PARAMETERS, width, height, 0, 0), edge.framebufferTexture, glow);
    }

    private static void drawEcho(EchoHand echo, Framebuffer main, EntityPlayerSP player, float partialTicks) {
        ScreenPrograms.Program program = ScreenPrograms.get(echo.shader());
        float yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
        float pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
        boolean restart = echo.beginFrame(System.nanoTime(), player.world, player, player.posX, player.posY,
                player.posZ, yaw, pitch);
        GL11.glDisable(GL11.GL_BLEND);
        if (restart) {
            GL11.glClearColor(0, 0, 0, 0);
            history.bindFramebuffer(true);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            next.bindFramebuffer(true);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        }
        next.bindFramebuffer(true);
        ScreenPrograms.draw(program, echo.parameters(PARAMETERS, width, height, false),
                after, before, history.framebufferTexture, depth);
        Framebuffer written = next;
        next = history;
        history = written;
        main.bindFramebuffer(true);
        GL11.glEnable(GL11.GL_BLEND);
        if (echo.isFlame()) {
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        } else {
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        }
        ScreenPrograms.draw(program, echo.parameters(PARAMETERS, width, height, true),
                after, before, history.framebufferTexture, depth);
    }

    /** Copies the bound framebuffer's color into a color texture, or its depth into the depth texture. */
    private static void copy(int texture) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
    }

    private static int texture(int filter, int internalFormat, int format, int type) {
        int texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, type, (ByteBuffer) null);
        return texture;
    }

    private static Framebuffer target() {
        Framebuffer target = new Framebuffer(width, height, false);
        target.setFramebufferFilter(GL11.GL_LINEAR);
        return target;
    }

    /** Deleting framebuffers binds the default one, so the main one is bound again after. */
    private static void releaseChams() {
        if (mask != null) {
            mask.deleteFramebuffer();
            edge.deleteFramebuffer();
            ping.deleteFramebuffer();
            pong.deleteFramebuffer();
            mask = edge = ping = pong = null;
            Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
        }
    }

    private static void releaseEcho() {
        if (history != null) {
            history.deleteFramebuffer();
            next.deleteFramebuffer();
            history = next = null;
            Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
        }
    }

    private static void releaseCopies() {
        if (before != 0) {
            GL11.glDeleteTextures(before);
            GL11.glDeleteTextures(after);
            GL11.glDeleteTextures(depth);
            before = after = depth = 0;
        }
    }
}
