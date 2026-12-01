package cc.recte.forge.mixin.module.world2;

import cc.recte.Recte;
import cc.recte.module.impl.WorldColor;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.FullscreenQuad;
import cc.recte.module.impl.world2.WorldColorShaders;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;

/** Draws WorldColor's grade over the finished world and hand, after vanilla's own shader effects, before the GUI. */
@Mixin(EntityRenderer.class)
public abstract class WorldColorPassMixin {
    @Shadow
    @Final
    private Minecraft mc;

    @Unique
    private final float[] recte$world2$grade = new float[16];
    /** 0 until built, -1 once building failed. */
    @Unique
    private int recte$world2$program;
    @Unique
    private int recte$world2$controlsUniform;
    @Unique
    private int recte$world2$tintUniform;
    @Unique
    private int recte$world2$shadowsUniform;
    @Unique
    private int recte$world2$highlightsUniform;
    @Unique
    private int recte$world2$frameCopy;
    @Unique
    private int recte$world2$copyWidth;
    @Unique
    private int recte$world2$copyHeight;

    @Inject(method = "updateCameraAndRender", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=gui"))
    private void recte$world2$grade(float partialTicks, long nanoTime, CallbackInfo ci) {
        WorldColor color = EnabledModules.get(WorldColor.class);
        if (color == null) {
            recte$world2$deleteFrameCopy();
            return;
        }
        if (!recte$world2$buildProgram(color)) {
            return;
        }
        Framebuffer framebuffer = mc.getFramebuffer();
        float[] g = recte$world2$grade;
        color.gradeUniforms(g);
        // Set through the state manager before the push, so the pop leaves its cache right.
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        recte$world2$copyFrame(framebuffer.framebufferWidth, framebuffer.framebufferHeight);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_FOG);
        GL20.glUseProgram(recte$world2$program);
        GL20.glUniform4f(recte$world2$controlsUniform, g[0], g[1], g[2], g[3]);
        GL20.glUniform4f(recte$world2$tintUniform, g[4], g[5], g[6], g[7]);
        GL20.glUniform4f(recte$world2$shadowsUniform, g[8], g[9], g[10], g[11]);
        GL20.glUniform4f(recte$world2$highlightsUniform, g[12], g[13], g[14], g[15]);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
    }

    /** Copies the bound framebuffer's color into the texture the grade samples, bound on unit 0. */
    @Unique
    private void recte$world2$copyFrame(int width, int height) {
        if (recte$world2$frameCopy == 0) {
            recte$world2$frameCopy = GL11.glGenTextures();
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, recte$world2$frameCopy);
        if (width != recte$world2$copyWidth || height != recte$world2$copyHeight) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA,
                    GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            recte$world2$copyWidth = width;
            recte$world2$copyHeight = height;
        }
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
    }

    @Unique
    private void recte$world2$deleteFrameCopy() {
        if (recte$world2$frameCopy != 0) {
            GL11.glDeleteTextures(recte$world2$frameCopy);
            recte$world2$frameCopy = 0;
            recte$world2$copyWidth = 0;
            recte$world2$copyHeight = 0;
        }
    }

    /** Builds the grade program on first use; a version without shaders or a failed build leaves it off. */
    @Unique
    private boolean recte$world2$buildProgram(WorldColor color) {
        if (recte$world2$program != 0) {
            return recte$world2$program > 0;
        }
        recte$world2$program = -1;
        if (!OpenGlHelper.shadersSupported) {
            color.setGradeProblem(WorldColor.NO_SHADERS);
            return false;
        }
        int vertex = recte$world2$compile(GL20.GL_VERTEX_SHADER, FullscreenQuad.LEGACY_VERTEX);
        int fragment = recte$world2$compile(GL20.GL_FRAGMENT_SHADER, WorldColorShaders.LEGACY_GRADE);
        if (vertex != 0 && fragment != 0) {
            int program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
                recte$world2$program = program;
            } else {
                LogManager.getLogger(Recte.NAME).error("WorldColor grade shader did not link: {}",
                        GL20.glGetProgramInfoLog(program, 4096));
                GL20.glDeleteProgram(program);
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (recte$world2$program < 0) {
            color.setGradeProblem(WorldColor.GRADE_FAILED);
            return false;
        }
        int program = recte$world2$program;
        recte$world2$controlsUniform = GL20.glGetUniformLocation(program, "Controls");
        recte$world2$tintUniform = GL20.glGetUniformLocation(program, "Tint");
        recte$world2$shadowsUniform = GL20.glGetUniformLocation(program, "Shadows");
        recte$world2$highlightsUniform = GL20.glGetUniformLocation(program, "Highlights");
        GL20.glUseProgram(program);
        GL20.glUniform1i(GL20.glGetUniformLocation(program, "Source"), 0);
        GL20.glUseProgram(0);
        return true;
    }

    @Unique
    private static int recte$world2$compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
            return shader;
        }
        LogManager.getLogger(Recte.NAME).error("WorldColor grade shader did not compile: {}",
                GL20.glGetShaderInfoLog(shader, 4096));
        GL20.glDeleteShader(shader);
        return 0;
    }
}
