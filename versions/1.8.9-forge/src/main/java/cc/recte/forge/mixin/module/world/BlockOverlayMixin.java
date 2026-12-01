package cc.recte.forge.mixin.module.world;

import cc.recte.forge.world.OverlayBloom;
import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.SelectionShape;
import cc.recte.module.impl.world.WorldShaders;
import cc.recte.platform.Services;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the Block Overlay and its bloom in place of the vanilla selection box, depth tested like it. Each frame
 * starts in setupTerrain, which also runs while vanilla skips the selection box, as with the HUD hidden.
 */
@Mixin(RenderGlobal.class)
public abstract class BlockOverlayMixin {
    @Shadow
    @Final
    private Minecraft mc;
    @Shadow
    private WorldClient theWorld;
    @Unique
    private boolean recte$world$overlayActive;

    @Inject(method = "setupTerrain", at = @At("HEAD"))
    private void recte$world$startOverlayFrame(Entity viewEntity, double partialTicks, ICamera camera,
                                               int frameCount, boolean playerSpectator, CallbackInfo ci) {
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        EntityPlayerSP player = mc.thePlayer;
        boolean active = mc.currentScreen == null && !mc.gameSettings.hideGUI && Display.isActive()
                && player != null && player.isEntityAlive();
        recte$world$overlayActive = overlay != null
                && overlay.beginFrame(theWorld, player, viewEntity.posX, viewEntity.posY, viewEntity.posZ, active);
    }

    @Inject(method = "drawSelectionBox", at = @At("HEAD"), cancellable = true)
    private void recte$world$drawOverlay(EntityPlayer player, MovingObjectPosition hit, int execute,
                                         float partialTicks, CallbackInfo ci) {
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        if (overlay == null || !recte$world$overlayActive || execute != 0) {
            return;
        }
        ci.cancel();
        if (!overlay.update(recte$world$selection(hit), 0, 0, 0, System.nanoTime() / 1e9)) {
            return;
        }
        // The modelview frame is centred on the player's feet, as for vanilla's box.
        double originX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
        double originY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks;
        double originZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;
        Vec3 eye = ActiveRenderInfo.getPosition();
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        BlockOverlay.QuadConsumer vertices = (x, y, z, argb) -> buffer.pos(x - originX, y - originY, z - originZ)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();

        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        overlay.emitEdges(vertices, originX + eye.xCoord, originY + eye.yCoord, originZ + eye.zCoord);
        tessellator.draw();
        GlStateManager.enableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        overlay.emitFill(vertices);
        tessellator.draw();
        WorldShaders shaders = Services.get(WorldShaders.class);
        if (overlay.glows() && shaders.supported() && !shaders.shaderPackActive()) {
            OverlayBloom.draw(overlay, vertices, originX + eye.xCoord, originY + eye.yCoord, originZ + eye.zCoord);
        }
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
    }

    @Inject(method = "setWorldAndLoadRenderers", at = @At("HEAD"))
    private void recte$world$releaseBloom(WorldClient newWorld, CallbackInfo ci) {
        if (newWorld == null) {
            OverlayBloom.release();
            mc.getFramebuffer().bindFramebuffer(true);
        }
    }

    /** The targeted block's selection box, as vanilla would outline it; null when no block is targeted. */
    @Unique
    private SelectionShape recte$world$selection(MovingObjectPosition hit) {
        if (hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return null;
        }
        BlockPos pos = hit.getBlockPos();
        Block block = theWorld.getBlockState(pos).getBlock();
        if (block.getMaterial() == Material.air || !theWorld.getWorldBorder().contains(pos)) {
            return null;
        }
        block.setBlockBoundsBasedOnState(theWorld, pos);
        AxisAlignedBB box = block.getSelectedBoundingBox(theWorld, pos);
        return SelectionShape.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }
}
