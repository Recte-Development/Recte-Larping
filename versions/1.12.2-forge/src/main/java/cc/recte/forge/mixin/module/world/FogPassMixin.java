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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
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
    private final FloatBuffer recte$world$matrixBuffer = BufferUtils.createFloatBuffer(16);
    @Unique
    private final Matrix4f recte$world$projection = new Matrix4f();
    @Unique
    private final Matrix4f recte$world$modelView = new Matrix4f();
    @Unique
    private final Matrix4f recte$world$inverseViewProjection = new Matrix4f();
    @Unique
    private final Matrix4f recte$world$toEye = new Matrix4f();
    @Unique
    private final float[] recte$world$parameters = new float[16];
    /** 0 until built, -1 once building failed. */
    @Unique
    private int recte$world$program;
    @Unique
    private int recte$world$inverseViewProjectionUniform;
    @Unique
    private int recte$world$cameraUniform;
    @Unique
    private int recte$world$rangeUniform;
    @Unique
    private int recte$world$tintUniform;
    @Unique
    private int recte$world$sunUniform;
    @Unique
    private int recte$world$skyDepth;
    @Unique
    private int recte$world$sceneDepth;
    @Unique
    private int recte$world$depthWidth;
    @Unique
    private int recte$world$depthHeight;
    @Unique
    private boolean recte$world$fogging;
    @Unique
    private float recte$world$density;
    @Unique
    private boolean recte$world$shaderPackChecked;
    @Unique
    private Field recte$world$shaderPackLoaded;

    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE_STRING",
            target = "Lnet/minecraft/profiler/Profiler;endStartSection(Ljava/lang/String;)V", args = "ldc=prepareterrain"))
    private void recte$world$copySkyDepth(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        recte$world$fogging = recte$world$startFog(partialTicks);
        if (recte$world$fogging) {
            recte$world$copyDepth(true);
        }
    }

    @Inject(method = "renderWorldPass",
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lnet/minecraft/util/BlockRenderLayer;TRANSLUCENT:Lnet/minecraft/util/BlockRenderLayer;")),
            at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/client/renderer/RenderGlobal;renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I"))
    private void recte$world$drawFog(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        Fog fog = EnabledModules.get(Fog.class);
        if (!recte$world$fogging || fog == null || !recte$world$buildProgram()) {
            return;
        }
        recte$world$copyDepth(false);
        // The modelview frame is centred on the view entity's feet; the shader wants positions around the eye.
        Vec3d eye = ActiveRenderInfo.getCameraPosition();
        if (!recte$world$loadInverseViewProjection(eye)) {
            return;
        }
        WorldClient world = mc.world;
        // Only surface worlds have a sun for the fog to glow toward.
        float sunAngle = world.provider.isSurfaceWorld() ? world.getCelestialAngleRadians(partialTicks) : (float) Math.PI;
        Vec3d camera = ActiveRenderInfo.projectViewFromEntity(mc.getRenderViewEntity(), partialTicks);
        float[] p = recte$world$parameters;
        fog.passParameters(p, (float) (camera.y - world.getSeaLevel()), fogColorRed, fogColorGreen, fogColorBlue,
                sunAngle, world.getRainStrength(partialTicks), recte$world$density, false);

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, recte$world$skyDepth);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, recte$world$sceneDepth);
        GL20.glUseProgram(recte$world$program);
        GL20.glUniformMatrix4(recte$world$inverseViewProjectionUniform, false, recte$world$matrixBuffer);
        GL20.glUniform4f(recte$world$cameraUniform, p[0], p[1], p[2], p[3]);
        GL20.glUniform4f(recte$world$rangeUniform, p[4], p[5], p[6], p[7]);
        GL20.glUniform4f(recte$world$tintUniform, p[8], p[9], p[10], p[11]);
        GL20.glUniform4f(recte$world$sunUniform, p[12], p[13], p[14], p[15]);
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
    private float recte$world$clearSky(float skyFogEnd) {
        Fog fog = EnabledModules.get(Fog.class);
        boolean clears = fog != null && fog.clearsSky() && mc.world != null
                && fog.appliesTo(mc.world.provider.isSurfaceWorld());
        return clears ? Math.max(skyFogEnd, Fog.CLEAR_SKY_END) : skyFogEnd;
    }

    @Unique
    private boolean recte$world$startFog(float partialTicks) {
        Fog fog = EnabledModules.get(Fog.class);
        WorldClient world = mc.world;
        Entity entity = mc.getRenderViewEntity();
        if (fog == null || world == null || entity == null || !fog.appliesTo(world.provider.isSurfaceWorld())
                || recte$world$shaderPackLoaded()) {
            return false;
        }
        Material fluid = ActiveRenderInfo.getBlockStateAtEntityViewpoint(world, entity, partialTicks).getMaterial();
        if (fluid == Material.WATER || fluid == Material.LAVA) {
            return false;
        }
        BlockPos camera = new BlockPos(ActiveRenderInfo.projectViewFromEntity(entity, partialTicks));
        int skyLight = world.isBlockLoaded(camera) ? world.getLightFor(EnumSkyBlock.SKY, camera) : -1;
        recte$world$density = fog.updateFade(skyLight, System.nanoTime());
        return recte$world$density > 0.001f;
    }

    /** Copies the bound framebuffer's depth into one of the two depth textures, sized to the framebuffer. */
    @Unique
    private void recte$world$copyDepth(boolean sky) {
        Framebuffer framebuffer = mc.getFramebuffer();
        int width = framebuffer.framebufferWidth;
        int height = framebuffer.framebufferHeight;
        GL11.glPushAttrib(GL11.GL_TEXTURE_BIT);
        if (recte$world$skyDepth == 0) {
            recte$world$skyDepth = GL11.glGenTextures();
            recte$world$sceneDepth = GL11.glGenTextures();
        }
        if (width != recte$world$depthWidth || height != recte$world$depthHeight) {
            recte$world$allocateDepth(recte$world$skyDepth, width, height);
            recte$world$allocateDepth(recte$world$sceneDepth, width, height);
            recte$world$depthWidth = width;
            recte$world$depthHeight = height;
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, sky ? recte$world$skyDepth : recte$world$sceneDepth);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
        GL11.glPopAttrib();
    }

    @Unique
    private static void recte$world$allocateDepth(int texture, int width, int height) {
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
    private boolean recte$world$loadInverseViewProjection(Vec3d eye) {
        recte$world$matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, recte$world$matrixBuffer);
        recte$world$projection.load(recte$world$matrixBuffer);
        recte$world$matrixBuffer.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, recte$world$matrixBuffer);
        recte$world$modelView.load(recte$world$matrixBuffer);
        Matrix4f.mul(recte$world$projection, recte$world$modelView, recte$world$inverseViewProjection);
        if (Matrix4f.invert(recte$world$inverseViewProjection, recte$world$inverseViewProjection) == null) {
            return false;
        }
        recte$world$toEye.setIdentity();
        recte$world$toEye.m30 = (float) -eye.x;
        recte$world$toEye.m31 = (float) -eye.y;
        recte$world$toEye.m32 = (float) -eye.z;
        Matrix4f.mul(recte$world$toEye, recte$world$inverseViewProjection, recte$world$inverseViewProjection);
        recte$world$matrixBuffer.clear();
        recte$world$inverseViewProjection.store(recte$world$matrixBuffer);
        recte$world$matrixBuffer.flip();
        return true;
    }

    @Unique
    private boolean recte$world$buildProgram() {
        if (recte$world$program != 0) {
            return recte$world$program > 0;
        }
        recte$world$program = -1;
        int vertex = recte$world$compile(GL20.GL_VERTEX_SHADER, FullscreenQuad.LEGACY_VERTEX);
        int fragment = recte$world$compile(GL20.GL_FRAGMENT_SHADER, DistanceFogShaders.LEGACY_FRAGMENT);
        if (vertex != 0 && fragment != 0) {
            int program = GL20.glCreateProgram();
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_TRUE) {
                recte$world$program = program;
            } else {
                LogManager.getLogger(Recte.NAME).error("Fog shader did not link, Fog stays off: {}",
                        GL20.glGetProgramInfoLog(program, 4096));
                GL20.glDeleteProgram(program);
            }
        }
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);
        if (recte$world$program < 0) {
            return false;
        }
        recte$world$inverseViewProjectionUniform = GL20.glGetUniformLocation(recte$world$program,
                "InverseViewProjection");
        recte$world$cameraUniform = GL20.glGetUniformLocation(recte$world$program, "Camera");
        recte$world$rangeUniform = GL20.glGetUniformLocation(recte$world$program, "Range");
        recte$world$tintUniform = GL20.glGetUniformLocation(recte$world$program, "Tint");
        recte$world$sunUniform = GL20.glGetUniformLocation(recte$world$program, "Sun");
        GL20.glUseProgram(recte$world$program);
        GL20.glUniform1i(GL20.glGetUniformLocation(recte$world$program, "Depth"), 0);
        GL20.glUniform1i(GL20.glGetUniformLocation(recte$world$program, "SkyDepth"), 1);
        GL20.glUseProgram(0);
        return true;
    }

    @Unique
    private static int recte$world$compile(int type, String source) {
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
    private boolean recte$world$shaderPackLoaded() {
        if (!recte$world$shaderPackChecked) {
            recte$world$shaderPackChecked = true;
            try {
                recte$world$shaderPackLoaded = Class.forName("net.optifine.shaders.Shaders")
                        .getField("shaderPackLoaded");
            } catch (ReflectiveOperationException e) {
                recte$world$shaderPackLoaded = null;
            }
        }
        try {
            return recte$world$shaderPackLoaded != null && recte$world$shaderPackLoaded.getBoolean(null);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("OptiFine's shaderPackLoaded flag is not readable", e);
        }
    }
}
