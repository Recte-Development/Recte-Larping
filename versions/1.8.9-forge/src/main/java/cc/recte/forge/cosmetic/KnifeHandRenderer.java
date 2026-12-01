package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.SwordSkins;
import cc.recte.module.impl.cosmetic.HeldItem;
import cc.recte.module.impl.cosmetic.KnifeFrame;
import cc.recte.module.impl.cosmetic.KnifeView;
import cc.recte.module.impl.cosmetic.LitQuadSink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Draws Sword Skins in the first-person hand pass, in place of vanilla's arm and held sword. 1.8.9 has no off hand
 * and no left-handed option, so the skin is always the right main hand's.
 */
public final class KnifeHandRenderer {
    private static final ResourceLocation GLINT = new ResourceLocation("textures/misc/enchanted_item_glint.png");
    /** Vanilla's item glint tint. */
    private static final int GLINT_COLOR = 0xFF8040CC;
    /** Lightmap coordinates: 16 per light level. The finish is lit at least at block light 11. */
    private static final float MIN_FINISH_LIGHT = 11 * 16;
    private static final float FULL_BRIGHT = 240;
    /** The lean vanilla gives the first-person arm model, in radians. */
    private static final float ARM_LEAN = 0.1f;
    private static final KnifeView VIEW = new KnifeView();
    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);
    private static final Map<String, ResourceLocation> TEXTURES = new HashMap<String, ResourceLocation>();

    private KnifeHandRenderer() {
    }

    /**
     * The sword skin for the held stack this frame, or null when vanilla should draw it. Swing and equip are the
     * attack and lowering progress vanilla's renderItemInFirstPerson works out.
     */
    public static KnifeFrame frame(AbstractClientPlayer player, float swing, ItemStack stack, float equip,
                                   float partialTicks) {
        if (player != Minecraft.getMinecraft().thePlayer) {
            return null;
        }
        SwordSkins skins = Recte.modules().get(SwordSkins.class);
        if (!skins.isEnabled()) {
            return null;
        }
        HeldItem drawn = ForgeKnifeGame.describe(stack);
        if (!drawn.isSword()) {
            return null;
        }
        KnifeView view = VIEW;
        view.slimArms = "slim".equals(player.getSkinType());
        // This version's slim arm model hangs from half a pixel lower than the wide one.
        view.armPivotY = view.slimArms ? 2.5f : 2;
        view.drawn = drawn;
        view.held = ForgeKnifeGame.describe(player.getHeldItem());
        view.attack = swing;
        view.equip = equip;
        view.partialTick = partialTicks;
        view.invisible = player.isInvisible();
        view.usingItem = player.isUsingItem();
        view.usingThisHand = player.isUsingItem();
        view.windowFocused = Display.isActive();
        view.swinging = player.isSwingInProgress;
        view.swingIndex = player.swingProgressInt;
        view.walkPosition = player.limbSwing - player.limbSwingAmount * (1 - partialTicks);
        view.walkSpeed = player.prevLimbSwingAmount + (player.limbSwingAmount - player.prevLimbSwingAmount)
                * partialTicks;
        view.grounded = player.onGround && !player.isRiding() && !player.isInWater();
        view.foil = stack.hasEffect();
        view.player = player;
        view.level = player.worldObj;
        return skins.firstPerson(view);
    }

    /** Draws the frame with the current model-view matrix as the hand's starting pose. */
    public static void draw(KnifeFrame frame, AbstractClientPlayer player) {
        Minecraft minecraft = Minecraft.getMinecraft();
        float[] armTransform = frame.arm();
        if (armTransform != null) {
            GlStateManager.pushMatrix();
            multiply(armTransform);
            minecraft.getTextureManager().bindTexture(player.getLocationSkin());
            GlStateManager.color(1, 1, 1);
            GlStateManager.disableCull();
            RenderPlayer renderer =
                    (RenderPlayer) minecraft.getRenderManager().<AbstractClientPlayer>getEntityRenderObject(player);
            drawRightArm(renderer.getMainModel(), player);
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }
        float lightX = OpenGlHelper.lastBrightnessX;
        float lightY = OpenGlHelper.lastBrightnessY;
        ResourceLocation texture = texture(frame.texture());
        // The hand pass scales x and y unevenly, so lit normals need renormalizing.
        GlStateManager.enableNormalize();
        GlStateManager.color(1, 1, 1, 1);
        for (int i = 0; i < frame.parts(); i++) {
            int part = i;
            GlStateManager.pushMatrix();
            multiply(frame.part(i));
            if (frame.isSilicone()) {
                float[] camera = GlQuads.viewer();
                translucent(texture, sink -> frame.emitSilicone(part, camera, sink));
            } else if (frame.isFinished(i)) {
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, Math.max(lightX, MIN_FINISH_LIGHT),
                        lightY);
                solid(texture(KnifeFrame.layerTexture(0)), sink -> frame.emitLayer(part, 0, sink));
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, FULL_BRIGHT, FULL_BRIGHT);
                glowing(texture(KnifeFrame.layerTexture(1)), sink -> frame.emitLayer(part, 1, sink));
                glowing(texture(KnifeFrame.layerTexture(2)), sink -> frame.emitLayer(part, 2, sink));
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
            } else {
                solid(texture, sink -> frame.emit(part, sink));
            }
            if (frame.glint()) {
                glint(sink -> frame.emitGlint(part, sink));
            }
            GlStateManager.popMatrix();
        }
        GlStateManager.disableNormalize();
    }

    /**
     * The arm as 1.9 and later draw it in first person: leaned out, otherwise unposed. RenderPlayer.renderRightArm
     * would raise it as if holding an item, since the player holds the sword.
     */
    private static void drawRightArm(ModelPlayer model, AbstractClientPlayer player) {
        ModelRenderer arm = model.bipedRightArm;
        arm.showModel = true;
        arm.rotateAngleX = 0;
        arm.rotateAngleY = 0;
        arm.rotateAngleZ = ARM_LEAN;
        arm.rotationPointX = -5;
        arm.rotationPointZ = 0;
        ModelBase.copyModelAngles(arm, model.bipedRightArmwear);
        model.bipedRightArmwear.showModel = player.isWearing(EnumPlayerModelParts.RIGHT_SLEEVE);
        arm.render(0.0625f);
        model.bipedRightArmwear.render(0.0625f);
    }

    /** Opaque and lit like a held item, back faces culled. */
    private static void solid(ResourceLocation texture, Consumer<LitQuadSink> geometry) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        quads(geometry, false);
    }

    /** Full bright and alpha blended without writing depth, as vanilla draws glowing eyes. */
    private static void glowing(ResourceLocation texture, Consumer<LitQuadSink> geometry) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ZERO);
        GlStateManager.depthMask(false);
        quads(geometry, false);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableLighting();
    }

    /** Lit and alpha blended over what is behind it, both faces drawn. */
    private static void translucent(ResourceLocation texture, Consumer<LitQuadSink> geometry) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                GL11.GL_ZERO);
        GlStateManager.disableCull();
        quads(geometry, false);
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
    }

    /** Vanilla's item glint pass: added where the part already drew, in two layers scrolling apart. */
    private static void glint(Consumer<LitQuadSink> geometry) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(GLINT);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_EQUAL);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        for (int layer = 0; layer < 2; layer++) {
            long period = layer == 0 ? 3000 : 4873;
            float scroll = Minecraft.getSystemTime() % period / (float) period / 8;
            GlStateManager.pushMatrix();
            GlStateManager.scale(8, 8, 8);
            GlStateManager.translate(layer == 0 ? scroll : -scroll, 0, 0);
            GlStateManager.rotate(layer == 0 ? -50 : 10, 0, 0, 1);
            quads(geometry, true);
            GlStateManager.popMatrix();
        }
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
    }

    /** One batch of quads; the glint pass takes its tint instead of the vertex colors and needs no normals. */
    private static void quads(Consumer<LitQuadSink> geometry, boolean glint) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        if (glint) {
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            geometry.accept((x, y, z, u, v, argb, nx, ny, nz) -> buffer.pos(x, y, z).tex(u, v)
                    .color(GLINT_COLOR >> 16 & 0xFF, GLINT_COLOR >> 8 & 0xFF, GLINT_COLOR & 0xFF, 0xFF).endVertex());
        } else {
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR_NORMAL);
            geometry.accept((x, y, z, u, v, argb, nx, ny, nz) -> buffer.pos(x, y, z).tex(u, v)
                    .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).normal(nx, ny, nz)
                    .endVertex());
        }
        tessellator.draw();
    }

    private static void multiply(float[] columnMajor) {
        MATRIX.clear();
        MATRIX.put(columnMajor);
        MATRIX.flip();
        GlStateManager.multMatrix(MATRIX);
    }

    private static ResourceLocation texture(String name) {
        ResourceLocation location = TEXTURES.get(name);
        if (location == null) {
            location = new ResourceLocation(Recte.MOD_ID, name);
            TEXTURES.put(name, location);
        }
        return location;
    }
}
