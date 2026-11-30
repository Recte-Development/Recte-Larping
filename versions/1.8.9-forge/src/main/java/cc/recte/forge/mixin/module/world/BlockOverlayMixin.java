package cc.recte.forge.mixin.module.world;

import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.SelectionShape;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the Block Overlay in place of the vanilla selection box, depth tested like it. */
@Mixin(RenderGlobal.class)
public abstract class BlockOverlayMixin {
    @Shadow
    private WorldClient theWorld;
    @Unique
    private WorldClient recte$world$overlayWorld;

    @Inject(method = "drawSelectionBox", at = @At("HEAD"), cancellable = true)
    private void recte$world$drawOverlay(EntityPlayer player, MovingObjectPosition hit, int execute, float partialTicks,
                                         CallbackInfo ci) {
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        if (overlay == null || execute != 0) {
            return;
        }
        ci.cancel();
        if (theWorld != recte$world$overlayWorld) {
            recte$world$overlayWorld = theWorld;
            overlay.clear();
        }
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
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
        GlStateManager.enableTexture2D();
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
