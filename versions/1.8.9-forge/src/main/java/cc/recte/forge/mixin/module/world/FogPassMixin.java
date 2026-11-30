package cc.recte.forge.mixin.module.world;

import cc.recte.Recte;
import cc.recte.module.impl.Fog;
import cc.recte.module.impl.world.DistanceFogShaders;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.FullscreenQuad;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumSkyBlock;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.util.vector.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/**
 * Draws the Fog module's pass right after translucent terrain, from the final depth: translucent terrain does not
 * write depth here, so water and glass take the fog of what is behind them. Clouds drawn before terrain are told
 * apart from it by a depth copy taken before terrain, and keep only the sky band.
 */
@Mixin(EntityRenderer.class)
public abstract class FogPassMixin {
    @Shadow
    private Minecraft mc;
    @Shadow
    private float fogColorRed;
    @Shadow
    private float fogColorGreen;
    @Shadow
    private float fogColorBlue;

    @Unique
    private final FloatBuffer recte$matrixBuffer = BufferUtils.createFloatBuffer(16);
    @Unique
    private final Matrix4f recte$projection = new Matrix4f();
    @Unique
    private final Matrix4f recte$modelView = new Matrix4f();
    @Unique
    private final Matrix4f recte$inverseViewProjection = new Matrix4f();
    @Unique
    private final Matrix4f recte$toEye = new Matrix4f();
    @Unique
    private final float[] recte$parameters = new float[16];
    /** 0 until built, -1 once building failed. */
    @Unique
    private int recte$program;
    @Unique
    private int recte$inverseViewProjectionUniform;
    @Unique
    private int recte$cameraUniform;
    @Unique
    private int recte$rangeUniform;
    @Unique
    private int recte$tintUniform;
    @Unique
    private int recte$sunUniform;
    @Unique
    private int recte$skyDepth;
    @Unique
    private int recte$sceneDepth;
    @Unique
    private int recte$depthWidth;
    @Unique
    private int recte$depthHeight;
    @Unique
    private boolean recte$fogging;
    @Unique
    private float recte$density;
    @Unique
    private boolean recte$shaderPackChecked;
    @Unique
    private Field recte$shaderPackLoaded;

    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=prepareterrain"))
    private void recte$copySkyDepth(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        recte$fogging = recte$startFog(partialTicks);
        if (recte$fogging) {
            recte$copyDepth(true);
        }
    }

    @Inject(method = "renderWorldPass",
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lnet/minecraft/util/EnumWorldBlockLayer;TRANSLUCENT:Lnet/minecraft/util/EnumWorldBlockLayer;")),
            at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/client/renderer/RenderGlobal;renderBlockLayer(Lnet/minecraft/util/EnumWorldBlockLayer;DILnet/minecraft/entity/Entity;)I"))
    private void recte$drawFog(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        Fog fog = EnabledModules.get(Fog.class);
        if (!recte$fogging || fog == null || !recte$buildProgram()) {
            return;
        }
        recte$copyDepth(false);
        // The modelview frame is centred on the view entity's feet; the shader wants positions around the eye.
        Vec3 eye = ActiveRenderInfo.getPosition();
        if (!recte$loadInverseViewProjection(eye)) {
            return;
        }
        WorldClient world = mc.theWorld;
        // Only surface worlds have a sun for the fog to glow toward.
        float sunAngle = world.provider.isSurfaceWorld() ? world.getCelestialAngleRadians(partialTicks) : (float) Math.PI;
        Vec3 camera = ActiveRenderInfo.projectViewFromEntity(mc.getRenderViewEntity(), partialTicks);
        float[] p = recte$parameters;
        fog.passParameters(p, (float) (camera.yCoord - world.getSeaLevel()), fogColorRed, fogColorGreen, fogColorBlue,
                sunAngle, world.getRainStrength(partialTicks), recte$density, false);

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, recte$skyDepth);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, recte$sceneDepth);
        GL20.glUseProgram(recte$program);
        GL20.glUniformMatrix4(recte$inverseViewProjectionUniform, false, recte$matrixBuffer);
        GL20.glUniform4f(recte$cameraUniform, p[0], p[1], p[2], p[3]);
        GL20.glUniform4f(recte$rangeUniform, p[4], p[5], p[6], p[7]);
        GL20.glUniform4f(recte$tintUniform, p[8], p[9], p[10], p[11]);
        GL20.glUniform4f(recte$sunUniform, p[12], p[13], p[14], p[15]);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1, -1);
        GL11.glVertex2f(1, -1);
        GL11.glVertex2f(1, 1);
        GL11.glVertex2f(-1, 1);
        GL11.glEnd();
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
    }

    @ModifyArg(method = "setupFog", at = @At(value = "INVOKE", ordinal = 2,
            target = "Lnet/minecraft/client/renderer/GlStateManager;setFogEnd(F)V"))
    private float recte$clearSky(float skyFogEnd) {
        Fog fog = EnabledModules.get(Fog.class);
        boolean clears = fog != null && fog.clearsSky() && mc.theWorld != null
                && fog.appliesTo(mc.theWorld.provider.isSurfaceWorld());
        return clears ? Math.max(skyFogEnd, Fog.CLEAR_SKY_END) : skyFogEnd;
    }

    @Unique
    private boolean recte$startFog(float partialTicks) {
        Fog fog = EnabledModules.get(Fog.class);
        WorldClient world = mc.theWorld;
        Entity entity = mc.getRenderViewEntity();
        if (fog == null || world == null || entity == null || !fog.appliesTo(world.provider.isSurfaceWorld())
                || recte$shaderPackLoaded()) {
            return false;
        }
        Material fluid = ActiveRenderInfo.getBlockAtEntityViewpoint(world, entity, partialTicks).getMaterial();
        if (fluid == Material.water || fluid == Material.lava) {
            return false;
        }
        BlockPos camera = new BlockPos(ActiveRenderInfo.projectViewFromEntity(entity, partialTicks));
        int skyLight = world.isBlockLoaded(camera) ? world.getLightFor(EnumSkyBlock.SKY, camera) : -1;
        recte$density = fog.updateFade(skyLight, System.nanoTime());
        return recte$density > 0.001f;
    }

    /** Copies the bound framebuffer's depth into one of the two depth textures, sized to the framebuffer. */
    @Unique
    private void recte$copyDepth(boolean sky) {
        Framebuffer framebuffer = mc.getFramebuffer();
        int width = framebuffer.framebufferWidth;
        int height = framebuffer.framebufferHeight;
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT);
        if (recte$skyDepth == 0) {
            recte$skyDepth = GL11.glGenTextures();
            recte$sceneDepth = GL11.glGenTextures();
        }
        if (width != recte$depthWidth || height != recte$depthHeight) {
            recte$allocateDepth(recte$skyDepth, width, height);
            recte$allocateDepth(recte$sceneDepth, width, height);
            recte$depthWidth = width;
            recte$depthHeight = height;
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, sky ? recte$skyDepth : recte$sceneDepth);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        GL11.glPopAttrib();
    }

    @Unique
    private static void recte$allocateDepth(int texture, int width, int height) {
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, width, height, 0,
                GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, (ByteBuffer) null);
    }

    /** Leaves inverse(projection * modelview), shifted to the eye, in the matrix buffer; false if singular. */
    @Unique
    private boolean recte$loadInverseViewProjection(Vec3 eye) {
        recte$matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, recte$matrixBuffer);
        recte$projection.load(recte$matrixBuffer);
        recte$matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, recte$matrixBuffer);
        recte$modelView.load(recte$matrixBuffer);
        Matrix4f.mul(recte$projection, recte$modelView, recte$inverseViewProjection);
        if (Matrix4f.invert(recte$inverseViewProjection, recte$inverseViewProjection) == null) {
            return false;
        }
        recte$toEye.setIdentity();
        recte$toEye.m30 = (float) -eye.xCoord;
        recte$toEye.m31 = (float) -eye.yCoord;
        recte$toEye.m32 = (float) -eye.zCoord;
        Matrix4f.mul(recte$toEye, recte$inverseViewProjection, recte$inverseViewProjection);
        recte$matrixBuffer.clear();
        recte$inverseViewProjection.store(recte$matrixBuffer);
        recte$matrixBuffer.flip();
        return true;
    }

    @Unique
    private boolean recte$buildProgram() {
        if (recte$program != 0) {
            return recte$program > 0;
        }
        recte$program = -1;
        int vertex = recte$compile(GL20.GL_VERTEX_SHADER, FullscreenQuad.LEGACY_VERTEX);
        int fragment = recte$compile(GL20.GL_FRAGMENT_SHADER, DistanceFogShaders.LEGACY_FRAGMENT);
        if (vertex != 0 && fragment != 0) {
            int program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
                recte$program = program;
            } else {
                LogManager.getLogger(Recte.NAME).error("Fog shader did not link, Fog stays off: {}",
                        GL20.glGetProgramInfoLog(program, 4096));
                GL20.glDeleteProgram(program);
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (recte$program < 0) {
            return false;
        }
        recte$inverseViewProjectionUniform = GL20.glGetUniformLocation(recte$program, "InverseViewProjection");
        recte$cameraUniform = GL20.glGetUniformLocation(recte$program, "Camera");
        recte$rangeUniform = GL20.glGetUniformLocation(recte$program, "Range");
        recte$tintUniform = GL20.glGetUniformLocation(recte$program, "Tint");
        recte$sunUniform = GL20.glGetUniformLocation(recte$program, "Sun");
        GL20.glUseProgram(recte$program);
        GL20.glUniform1i(GL20.glGetUniformLocation(recte$program, "Depth"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(recte$program, "SkyDepth"), 1);
        GL20.glUseProgram(0);
        return true;
    }

    @Unique
    private static int recte$compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_TRUE) {
            return shader;
        }
        LogManager.getLogger(Recte.NAME).error("Fog shader did not compile, Fog stays off: {}",
                GL20.glGetShaderInfoLog(shader, 4096));
        GL20.glDeleteShader(shader);
        return 0;
    }

    /** An OptiFine shader pack replaces the world pipeline, so the fog stays out of its way. */
    @Unique
    private boolean recte$shaderPackLoaded() {
        if (!recte$shaderPackChecked) {
            recte$shaderPackChecked = true;
            try {
                recte$shaderPackLoaded = Class.forName("shadersmod.client.Shaders").getField("shaderPackLoaded");
            } catch (ReflectiveOperationException e) {
                recte$shaderPackLoaded = null;
            }
        }
        try {
            return recte$shaderPackLoaded != null && recte$shaderPackLoaded.getBoolean(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("OptiFine's shaderPackLoaded flag is not readable", e);
        }
    }
}
