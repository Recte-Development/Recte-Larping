package cc.recte.forge.cosmetic;

import cc.recte.Recte;
import cc.recte.module.impl.PlayerModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

/**
 * The local player's body while Player Model shows a character in its place: the body's boxes, armor, cape and this
 * slice's layers are left out, the character is drawn at its feet in the world pass, and held items move to the
 * character's hands. Posed at the start of each world pass, before anything draws.
 */
public final class CharacterView {
    private static final ResourceLocation SAHUR = new ResourceLocation(Recte.MOD_ID, "cosmetics/pets/sahur/albedo.png");
    private static boolean replacing;

    private CharacterView() {
    }

    static void pose(float partialTicks) {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.thePlayer;
        PlayerModel model = Recte.modules().get(PlayerModel.class);
        replacing = player != null && model.shows(minecraft.gameSettings.thirdPersonView == 0);
        if (!replacing) {
            return;
        }
        float position = player.limbSwing - player.limbSwingAmount * (1 - partialTicks);
        float speed = player.isRiding() ? 0
                : player.prevLimbSwingAmount + (player.limbSwingAmount - player.prevLimbSwingAmount) * partialTicks;
        model.pose(position, Math.min(1, speed), player.isSneaking());
    }

    /** Whether the character stands in for this entity's body this frame. */
    public static boolean replaces(Entity entity) {
        return replacing && entity == Minecraft.getMinecraft().thePlayer
                && Recte.modules().get(PlayerModel.class).isPosed();
    }

    /**
     * Puts the item's grip on the character's right hand, in place of the arm transform: the layer frame is the
     * body's, which has the character's yaw. Undoes the grip offset the layer applies after it. The local player is
     * not lowered while sneaking on this version, so there is nothing to make up for that.
     */
    public static void toRightHand() {
        float[] hand = Recte.modules().get(PlayerModel.class).hand(true);
        float k = 0.9375f;
        GlStateManager.translate(hand[0] / k, 1.5078125f - hand[1] / k, -hand[2] / k);
        GlStateManager.translate(0.0625F, -0.4375F, -0.0625F);
    }

    /** The character for this frame, relative to the camera, if it took the player's place. */
    static void draw(double cameraX, double cameraY, double cameraZ, float partialTicks) {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.thePlayer;
        if (player == null || !replaces(player)) {
            return;
        }
        PlayerModel model = Recte.modules().get(PlayerModel.class);
        double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks - cameraX;
        double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks - cameraY;
        double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks - cameraZ;
        float yaw = player.prevRenderYawOffset
                + MathHelper.wrapAngleTo180_float(player.renderYawOffset - player.prevRenderYawOffset) * partialTicks;
        GlQuads.drawTextured(SAHUR, sink -> model.emit(sink, x, y, z, yaw));
        // Layers leave culling off; the world pass keeps it on.
        GlStateManager.enableCull();
        String timing = model.takeTiming();
        if (timing != null) {
            minecraft.ingameGUI.setRecordPlaying(timing, false);
        }
    }
}
