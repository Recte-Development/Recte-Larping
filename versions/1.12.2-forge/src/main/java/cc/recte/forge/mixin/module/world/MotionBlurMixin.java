package cc.recte.forge.mixin.module.world;

import cc.recte.Recte;
import cc.recte.module.impl.MotionBlur;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.FullscreenQuad;
import cc.recte.module.impl.world.MotionBlurShaders;
import cc.recte.module.impl.world.WorldShaders;
import cc.recte.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/**
 * Draws Motion Blur over the finished world and hand, before the GUI. The depth buffer then holds only the hand,
 * drawn after its own depth clear, which keeps the hand sharp.
 */
@Mixin(EntityRenderer.class)
public abstract class MotionBlurMixin {
    @Shadow
    private Minecraft mc;

    @Unique
    private final float[] recte$world$uniforms = new float[24];
    @Unique
    private final FloatBuffer recte$world$reproject = BufferUtils.createFloatBuffer(16);
    @Unique
    private final FloatBuffer recte$world$worldProjection = BufferUtils.createFloatBuffer(16);
    /** Programs for streaks, accumulate and present; 0 until built, -1 once building failed. */
    @Unique
    private final int[] recte$world$programs = new int[3];
    @Unique
    private float recte$world$tanHalfFov;
    @Unique
    private int recte$world$frameCopy;
    @Unique
    private int recte$world$depthCopy;
    @Unique
    private int recte$world$copyWidth;
    @Unique
    private int recte$world$copyHeight;
    @Unique
    private Framebuffer recte$world$history;
    @Unique
    private Framebuffer recte$world$previousHistory;
    @Unique
    private boolean recte$world$historyValid;

    /** The world's field of view, read while the terrain projection is set. */
    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=prepareterrain"))
    private void recte$world$readFov(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        if (EnabledModules.get(MotionBlur.class) == null) {
            return;
        }
        recte$world$worldProjection.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, recte$world$worldProjection);
        recte$world$tanHalfFov = 1 / recte$world$worldProjection.get(5);
    }

    @Inject(method = "updateCameraAndRender", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=gui"))
    private void recte$world$motionBlur(float partialTicks, long nanoTime, CallbackInfo ci) {
        MotionBlur blur = EnabledModules.get(MotionBlur.class);
        Entity view = mc.getRenderViewEntity();
        if (blur == null || !Services.get(WorldShaders.class).supported()) {
            recte$world$closeHistory();
            return;
        }
        if (view == null || recte$world$tanHalfFov <= 0) {
            blur.reset();
            return;
        }
        float yaw = view.prevRotationYaw + (view.rotationYaw - view.prevRotationYaw) * partialTicks;
        float pitch = view.prevRotationPitch + (view.rotationPitch - view.prevRotationPitch) * partialTicks;
        if (mc.gameSettings.thirdPersonView == 2) {
            // The front view looks back at the player.
            yaw += 180;
            pitch = -pitch;
        }
        MotionBlur.Pass pass = blur.frame(yaw, pitch, view, System.nanoTime());
        if (pass == MotionBlur.Pass.NONE || pass == MotionBlur.Pass.ACCUMULATE && !OpenGlHelper.isFramebufferEnabled()) {
            return;
        }
        int width = mc.getFramebuffer().framebufferWidth;
        int height = mc.getFramebuffer().framebufferHeight;
        if (pass == MotionBlur.Pass.STREAKS) {
            recte$world$closeHistory();
        } else if (recte$world$ensureHistory(width, height) || blur.restarted()) {
            recte$world$historyValid = false;
        }
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT | GL11.GL_VIEWPORT_BIT);
        recte$world$copyFrame(width, height);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_FOG);
        if (pass == MotionBlur.Pass.STREAKS) {
            if (recte$world$blurProgram(0, MotionBlurShaders.LEGACY_STREAKS)) {
                blur.uniforms(recte$world$uniforms, recte$world$tanHalfFov, width, height, false);
                recte$world$draw(recte$world$programs[0], recte$world$frameCopy, 0);
            }
        } else if (recte$world$blurProgram(1, MotionBlurShaders.LEGACY_ACCUMULATE)
                && recte$world$blurProgram(2, MotionBlurShaders.LEGACY_PRESENT)) {
            blur.uniforms(recte$world$uniforms, recte$world$tanHalfFov, width, height, recte$world$historyValid);
            Framebuffer written = recte$world$previousHistory;
            written.bindFramebuffer(true);
            recte$world$draw(recte$world$programs[1], recte$world$frameCopy, recte$world$history.framebufferTexture);
            recte$world$previousHistory = recte$world$history;
            recte$world$history = written;
            recte$world$historyValid = true;
            mc.getFramebuffer().bindFramebuffer(true);
            recte$world$draw(recte$world$programs[2], 0, recte$world$history.framebufferTexture);
        }
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
    }

    /** Copies the frame's color and depth (the hand mask) out of the bound framebuffer. */
    @Unique
    private void recte$world$copyFrame(int width, int height) {
        if (recte$world$frameCopy == 0) {
            recte$world$frameCopy = GL11.glGenTextures();
            recte$world$depthCopy = GL11.glGenTextures();
        }
        if (width != recte$world$copyWidth || height != recte$world$copyHeight) {
            recte$world$allocate(recte$world$frameCopy, GL11.GL_LINEAR, GL11.GL_RGBA8, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE,
                    width, height);
            recte$world$allocate(recte$world$depthCopy, GL11.GL_NEAREST, GL14.GL_DEPTH_COMPONENT24,
                    GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, width, height);
            recte$world$copyWidth = width;
            recte$world$copyHeight = height;
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, recte$world$frameCopy);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, recte$world$depthCopy);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
    }

    @Unique
    private static void recte$world$allocate(int texture, int filter, int internalFormat, int format, int type,
                                             int width, int height) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0, format, type, (ByteBuffer) null);
    }

    /**
     * Returns true when the history framebuffers were created anew, so they hold no previous frame. Creating them
     * binds the default framebuffer, so the main one is bound again after.
     */
    @Unique
    private boolean recte$world$ensureHistory(int width, int height) {
        if (recte$world$history != null && recte$world$history.framebufferWidth == width
                && recte$world$history.framebufferHeight == height) {
            return false;
        }
        recte$world$closeHistory();
        recte$world$history = new Framebuffer(width, height, false);
        recte$world$previousHistory = new Framebuffer(width, height, false);
        mc.getFramebuffer().bindFramebuffer(true);
        return true;
    }

    /** Deleting a framebuffer binds the default one, so the main one is bound again after. */
    @Unique
    private void recte$world$closeHistory() {
        recte$world$historyValid = false;
        if (recte$world$history != null) {
            recte$world$history.deleteFramebuffer();
            recte$world$previousHistory.deleteFramebuffer();
            recte$world$history = null;
            recte$world$previousHistory = null;
            mc.getFramebuffer().bindFramebuffer(true);
        }
    }

    /** Draws a full-screen quad with Source on unit 0, History on unit 1 and the depth copy on unit 2. */
    @Unique
    private void recte$world$draw(int program, int source, int history) {
        GL20.glUseProgram(program);
        float[] u = recte$world$uniforms;
        recte$world$reproject.clear();
        recte$world$reproject.put(u, 0, 16).flip();
        GL20.glUniformMatrix4(GL20.glGetUniformLocation(program, "Reproject"), false, recte$world$reproject);
        GL20.glUniform4f(GL20.glGetUniformLocation(program, "Lens"), u[16], u[17], u[18], u[19]);
        GL20.glUniform4f(GL20.glGetUniformLocation(program, "Pixel"), u[20], u[21], u[22], u[23]);
        GL13.glActiveTexture(GL13.GL_TEXTURE2);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, recte$world$depthCopy);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, history);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, source);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
    }

    @Unique
    private boolean recte$world$blurProgram(int index, String fragmentSource) {
        if (recte$world$programs[index] != 0) {
            return recte$world$programs[index] > 0;
        }
        recte$world$programs[index] = -1;
        int vertex = recte$world$compileShader(GL20.GL_VERTEX_SHADER, FullscreenQuad.LEGACY_VERTEX);
        int fragment = recte$world$compileShader(GL20.GL_FRAGMENT_SHADER, fragmentSource);
        if (vertex != 0 && fragment != 0) {
            int program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
                recte$world$programs[index] = program;
                GL20.glUseProgram(program);
                GL20.glUniform1i(GL20.glGetUniformLocation(program, "Source"), 0);
                GL20.glUniform1i(GL20.glGetUniformLocation(program, "History"), 1);
                GL20.glUniform1i(GL20.glGetUniformLocation(program, "Depth"), 2);
            } else {
                LogManager.getLogger(Recte.NAME).error("Motion Blur shader did not link, Motion Blur stays off: {}",
                        GL20.glGetProgramInfoLog(program, 4096));
                GL20.glDeleteProgram(program);
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        return recte$world$programs[index] > 0;
    }

    @Unique
    private static int recte$world$compileShader(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
            return shader;
        }
        LogManager.getLogger(Recte.NAME).error("Motion Blur shader did not compile, Motion Blur stays off: {}",
                GL20.glGetShaderInfoLog(shader, 4096));
        GL20.glDeleteShader(shader);
        return 0;
    }
}
