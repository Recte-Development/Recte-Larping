package cc.recte.forge.chams;

import cc.recte.module.impl.CrystalChams;
import cc.recte.module.impl.chams.ColorBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderCrystal;
import org.lwjgl.opengl.GL11;

/**
 * Crystal Chams on 1.12.2: the vanilla crystal model drawn scaled, re-timed and recolored, or skipped for a custom
 * model, which {@link #drawModels} draws with the world's translucent effects.
 */
public final class CrystalRenderer {
    private static final ColorBuffer QUADS = new ColorBuffer();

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
            return;
        }
        RenderManager view = mc.getRenderManager();
        QUADS.clear();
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
            chams.drawModel(QUADS, x, y, z, view.viewerPosX, view.viewerPosY, view.viewerPosZ,
                    ((EntityEnderCrystal) entity).innerRotation + partialTicks,
                    ((EntityEnderCrystal) entity).shouldShowBottom(), false);
        }
        if (QUADS.vertexCount() == 0) {
            return;
        }
        QUADS.sortBackToFront();
        ChamsGl.drawColorQuads(QUADS);
    }
}
