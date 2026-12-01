package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.forge.mixin.module.cosmetic.ModelDragonAccessor;
import cc.recte.module.impl.Wings;
import cc.recte.module.impl.cosmetic.Argb;
import cc.recte.module.impl.cosmetic.DragonWings;
import cc.recte.module.impl.cosmetic.LuminousWings;
import cc.recte.module.impl.cosmetic.WingMotion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelDragon;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.item.EntityFireworkRocket;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Draws the Wings module's wings on players, attached to the model's body. */
public final class CosmeticWingsLayer implements LayerRenderer<AbstractClientPlayer> {
    private static final ResourceLocation DRAGON_TEXTURE = new ResourceLocation(DragonWings.TEXTURE);
    private static ModelRenderer dragonWing;
    private final RenderPlayer renderer;

    public CosmeticWingsLayer(RenderPlayer renderer) {
        this.renderer = renderer;
    }

    /** True while this player's wings take the place of the elytra they wear. */
    public static boolean replacesElytra(AbstractClientPlayer player) {
        return wearsElytra(player) && shows(Recte.modules().get(Wings.class), player);
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTicks,
                              float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        Wings wings = Recte.modules().get(Wings.class);
        if (!shows(wings, player)) {
            return;
        }
        double dx = player.posX - player.prevPosX;
        double dy = player.posY - player.prevPosY;
        double dz = player.posZ - player.prevPosZ;
        boolean flying = player.isElytraFlying();
        WingMotion motion = wings.motion(player.getEntityId());
        motion.update(ageInTicks, player.isSneaking(), limbSwingAmount, flying,
                player.getTicksElytraFlying() + partialTicks,
                !player.onGround && !player.isRiding() && !player.isOnLadder() && !flying,
                player.prevPosX + dx * partialTicks, player.prevPosY + dy * partialTicks,
                player.prevPosZ + dz * partialTicks, dy, Math.sqrt(dx * dx + dy * dy + dz * dz), boosted(player));

        GlStateManager.pushMatrix();
        if (player.isSneaking()) {
            // The model shifts itself down while sneaking; layers repeat that before following a part.
            GlStateManager.translate(0, 0.2F, 0);
        }
        ModelParts.follow(renderer.getMainModel().bipedBody, scale);
        if (wings.isDragon()) {
            renderDragon(wings.dragon(motion, player.getEntityId(), player.isSneaking()), wings.dragonColor(), scale);
        } else {
            LuminousWings.Frame frame = wings.luminous(motion, partialTicks, player.isSneaking());
            float[] viewer = GlQuads.viewer();
            draw(frame, LuminousWings.Pass.HALO, viewer);
            draw(frame, LuminousWings.Pass.SURFACE, viewer);
            draw(frame, LuminousWings.Pass.DETAIL, viewer);
            if (frame.glows()) {
                draw(frame, LuminousWings.Pass.GLOW, viewer);
            }
        }
        GlStateManager.popMatrix();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }

    private static boolean shows(Wings wings, AbstractClientPlayer player) {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!wings.isEnabled() || minecraft.player == null || !player.isEntityAlive() || player.isInvisible()
                || CharacterView.replaces(player)
                || player.isSpectator() || player.isPlayerSleeping() || player.isInWater()) {
            return false;
        }
        return wings.shows(player == minecraft.player, player.getName(), wearsElytra(player), player.getDistanceSq(minecraft.player));
    }

    private static boolean wearsElytra(AbstractClientPlayer player) {
        return player.getItemStackFromSlot(EntityEquipmentSlot.CHEST).getItem() == Items.ELYTRA;
    }

    /** A firework rocket is attached to the gliding player. */
    private static boolean boosted(AbstractClientPlayer player) {
        return player.isElytraFlying() && !player.world.getEntitiesWithinAABB(EntityFireworkRocket.class,
                player.getEntityBoundingBox().grow(1.5),
                rocket -> rocket != null && rocket.isEntityAlive() && rocket.isAttachedToEntity()).isEmpty();
    }

    private static void draw(LuminousWings.Frame frame, LuminousWings.Pass pass, float[] viewer) {
        GlQuads.draw(pass.blend(), sink -> frame.emit(pass, sink, viewer[0], viewer[1], viewer[2]));
    }

    /** The dragon model has only its right wing; the left one is the same part mirrored. */
    private static void renderDragon(DragonWings.Pose pose, int color, float scale) {
        if (dragonWing == null) {
            dragonWing = ((ModelDragonAccessor) new ModelDragon(0)).recte$cosmetics$wing();
            dragonWing.setRotationPoint(0, 0, 0);
        }
        ModelRenderer tip = dragonWing.childModels.get(0);
        dragonWing.rotateAngleX = pose.wingX;
        dragonWing.rotateAngleY = -pose.wingY;
        dragonWing.rotateAngleZ = -pose.wingZ;
        tip.rotateAngleZ = -pose.tipZ;

        boolean translucent = Argb.alpha(color) < 255;
        Minecraft.getMinecraft().getTextureManager().bindTexture(DRAGON_TEXTURE);
        GlStateManager.color((color >> 16 & 0xFF) / 255f, (color >> 8 & 0xFF) / 255f, (color & 0xFF) / 255f,
                Argb.alpha(color) / 255f);
        if (translucent) {
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE,
                    GL11.GL_ZERO);
        }
        for (int side = -1; side <= 1; side += 2) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(side * pose.hingeX, pose.hingeY, pose.hingeZ);
            GlStateManager.scale(pose.scale, pose.scale, pose.scale);
            if (side > 0) {
                GlStateManager.scale(-1, 1, 1);
            }
            dragonWing.render(scale);
            GlStateManager.popMatrix();
        }
        if (translucent) {
            GlStateManager.disableBlend();
        }
        GlStateManager.color(1, 1, 1, 1);
    }
}
