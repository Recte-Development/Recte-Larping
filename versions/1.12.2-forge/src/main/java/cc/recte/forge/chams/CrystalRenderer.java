package cc.recte.forge.chams;

import cc.recte.module.impl.CrystalChams;
import cc.recte.module.impl.chams.ColorBuffer;
import cc.recte.module.impl.chams.ScreenShader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderCrystal;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

import java.nio.ByteBuffer;

/**
 * Crystal Chams on 1.12.2: the vanilla crystal model drawn scaled, re-timed and recolored, or skipped for a custom
 * model, which {@link #drawModels} draws with the world's translucent effects.
 */
public final class CrystalRenderer {
    private static final int ATTRIBUTES = GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
            | GL11.GL_TEXTURE_BIT | GL11.GL_VIEWPORT_BIT;
    private static final ColorBuffer QUADS = new ColorBuffer();
    private static final ColorBuffer CORES = new ColorBuffer();
    private static final float[] PARAMETERS = new float[4];
    /** The cores over a copy of the frame's depth, and the two half-size steps of their blur. */
    private static Framebuffer glow;
    private static Framebuffer across;
    private static Framebuffer down;
    private static int glowDepth;

    private CrystalRenderer() {
    }

    /** In place of the vanilla model's render call; the outline pass of glowing crystals keeps vanilla's colors. */
    public static void drawVanilla(ModelBase model, Entity crystal, float limbSwing, float spin, float bob,
                                   float headYaw, float headPitch, float scale, boolean outlinePass) {
        if (CrystalViewRenderer.hidesModel(crystal)) {
            return;
        }
        CrystalChams chams = CrystalChams.enabled();
        if (chams == null) {
            model.render(crystal, limbSwing, spin, bob, headYaw, headPitch, scale);
            return;
        }
        if (chams.replacesModel()
                && Minecraft.getMinecraft().player.getDistanceSq(crystal) <= CrystalChams.RANGE_SQ) {
            return;
        }
        GlStateManager.pushMatrix();
        float size = chams.scale();
        GlStateManager.scale(size, size, size);
        boolean recolor = chams.recolorsVanilla() && !outlinePass;
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        float lightX = OpenGlHelper.lastBrightnessX;
        float lightY = OpenGlHelper.lastBrightnessY;
        if (recolor) {
            int tint = chams.tint(crystal.posX, crystal.posZ);
            GlStateManager.color((tint >> 16 & 0xFF) / 255f, (tint >> 8 & 0xFF) / 255f, (tint & 0xFF) / 255f,
                    (tint >>> 24) / 255f);
            if (chams.translucent()) {
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                        GL11.GL_ZERO);
                // The cutout test would drop faint crystals entirely.
                GlStateManager.alphaFunc(GL11.GL_GREATER, 0.003921569F);
            }
            if (chams.glows()) {
                GlStateManager.disableLighting();
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240, 240);
            }
        }
        model.render(crystal, limbSwing, spin * chams.spinScale(), bob * chams.bounceScale(), headYaw, headPitch,
                scale);
        if (recolor) {
            GlStateManager.color(1, 1, 1, 1);
            if (chams.translucent()) {
                GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
                if (!blend) {
                    GlStateManager.disableBlend();
                }
            }
            if (chams.glows()) {
                if (lighting) {
                    GlStateManager.enableLighting();
                }
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            }
        }
        GlStateManager.popMatrix();
    }

    /** Whether the crystal's model has its base. */
    public static boolean showsBottom(EntityEnderCrystal crystal) {
        CrystalChams chams = CrystalChams.enabled();
        Boolean showsBase = chams == null ? null : chams.showsBase();
        return showsBase == null ? crystal.shouldShowBottom() : showsBase;
    }

    /** With the world's translucent effects, before the hand: the custom models near the player. */
    public static void drawModels(float partialTicks) {
        CrystalChams chams = CrystalChams.enabled();
        Minecraft mc = Minecraft.getMinecraft();
        if (chams == null || !chams.replacesModel() || mc.world == null) {
            releaseGlow();
            return;
        }
        RenderManager view = mc.getRenderManager();
        QUADS.clear();
        CORES.clear();
        int drawn = 0;
        for (Entity entity : mc.world.loadedEntityList) {
            if (!(entity instanceof EntityEnderCrystal)
                    || mc.player.getDistanceSq(entity) > CrystalChams.RANGE_SQ) {
                continue;
            }
            if (drawn++ == CrystalChams.MAX_CRYSTALS) {
                break;
            }
            double x = entity.prevPosX + (entity.posX - entity.prevPosX) * partialTicks;
            double y = entity.prevPosY + (entity.posY - entity.prevPosY) * partialTicks;
            double z = entity.prevPosZ + (entity.posZ - entity.prevPosZ) * partialTicks;
            EntityEnderCrystal crystal = (EntityEnderCrystal) entity;
            float age = crystal.innerRotation + partialTicks;
            chams.drawModel(QUADS, x, y, z, view.viewerPosX, view.viewerPosY, view.viewerPosZ, age,
                    crystal.shouldShowBottom(), false);
            chams.drawModel(CORES, x, y, z, view.viewerPosX, view.viewerPosY, view.viewerPosZ, age,
                    crystal.shouldShowBottom(), true);
        }
        if (QUADS.vertexCount() > 0) {
            QUADS.sortBackToFront();
            ChamsGl.drawColorQuads(QUADS);
        }
        ScreenPrograms.Program blur = ScreenPrograms.get(ScreenShader.BLOOM_BLUR);
        ScreenPrograms.Program bloom = ScreenPrograms.get(ScreenShader.BLOOM);
        if (CORES.vertexCount() > 0 && OpenGlHelper.shadersSupported && OpenGlHelper.isFramebufferEnabled()
                && blur != null && bloom != null) {
            drawGlow(mc.getFramebuffer(), blur, bloom);
        } else {
            releaseGlow();
        }
    }

    /**
     * The luminous cores, as the reference's bloom has them: drawn over a copy of the frame's depth, blurred at half
     * size across and then down, and added onto the frame.
     */
    private static void drawGlow(Framebuffer main, ScreenPrograms.Program blur, ScreenPrograms.Program bloom) {
        GL11.glPushAttrib(ATTRIBUTES);
        resizeGlow(main);
        main.bindFramebuffer(false);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, glowDepth);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, main.framebufferWidth, main.framebufferHeight);
        glow.bindFramebuffer(false);
        GL11.glClearColor(0, 0, 0, 0);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        ChamsGl.drawColorQuads(CORES);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_BLEND);
        across.bindFramebuffer(true);
        ScreenPrograms.draw(blur, ScreenShader.blurStep(PARAMETERS, true, across.framebufferWidth,
                across.framebufferHeight), glow.framebufferTexture);
        down.bindFramebuffer(true);
        ScreenPrograms.draw(blur, ScreenShader.blurStep(PARAMETERS, false, down.framebufferWidth,
                down.framebufferHeight), across.framebufferTexture);
        main.bindFramebuffer(true);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        ScreenPrograms.draw(bloom, ScreenShader.bloomStrength(PARAMETERS), down.framebufferTexture);
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
    }

    /** Matches the glow's targets to the frame. Creating framebuffers binds the default one. */
    private static void resizeGlow(Framebuffer main) {
        if (glow != null && glow.framebufferWidth == main.framebufferWidth
                && glow.framebufferHeight == main.framebufferHeight) {
            return;
        }
        releaseGlow();
        int width = main.framebufferWidth;
        int height = main.framebufferHeight;
        glowDepth = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, glowDepth);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, width, height, 0,
                GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, (ByteBuffer) null);
        glow = new Framebuffer(width, height, false);
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, glow.framebufferObject);
        OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, glowDepth, 0);
        across = new Framebuffer(Math.max(1, width / 2), Math.max(1, height / 2), false);
        across.setFramebufferFilter(GL11.GL_LINEAR);
        down = new Framebuffer(Math.max(1, width / 2), Math.max(1, height / 2), false);
        down.setFramebufferFilter(GL11.GL_LINEAR);
    }

    /** Deleting framebuffers binds the default one, so the frame's is bound again after. */
    private static void releaseGlow() {
        if (glow == null) {
            return;
        }
        glow.deleteFramebuffer();
        across.deleteFramebuffer();
        down.deleteFramebuffer();
        glow = across = down = null;
        GL11.glDeleteTextures(glowDepth);
        glowDepth = 0;
        Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(true);
    }
}
