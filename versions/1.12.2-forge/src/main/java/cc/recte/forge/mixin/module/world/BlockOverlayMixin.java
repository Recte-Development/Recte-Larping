package cc.recte.forge.mixin.module.world;

import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.SelectionShape;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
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
    private WorldClient world;
    @Unique
    private WorldClient recte$world$overlayWorld;

    @Inject(method = "drawSelectionBox", at = @At("HEAD"), cancellable = true)
    private void recte$world$drawOverlay(EntityPlayer player, RayTraceResult hit, int execute, float partialTicks,
                                         CallbackInfo ci) {
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        if (overlay == null || execute != 0) {
            return;
        }
        ci.cancel();
        if (world != recte$world$overlayWorld) {
            recte$world$overlayWorld = world;
            overlay.clear();
        }
        if (!overlay.update(recte$world$selection(hit), 0, 0, 0, System.nanoTime() / 1e9)) {
            return;
        }
        // The modelview frame is centred on the player's feet, as for vanilla's box.
        double originX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
        double originY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks;
        double originZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;
        Vec3d eye = ActiveRenderInfo.getCameraPosition();
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        BlockOverlay.QuadConsumer vertices = (x, y, z, argb) -> buffer.pos(x - originX, y - originY, z - originZ)
                .color(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24).endVertex();

        GlStateManager.disableTexture2D();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO);
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        overlay.emitEdges(vertices, originX + eye.x, originY + eye.y, originZ + eye.z);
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
    private SelectionShape recte$world$selection(RayTraceResult hit) {
        if (hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = hit.getBlockPos();
        IBlockState state = world.getBlockState(pos);
        if (state.getMaterial() == Material.AIR || !world.getWorldBorder().contains(pos)) {
            return null;
        }
        AxisAlignedBB box = state.getSelectedBoundingBox(world, pos);
        return SelectionShape.box(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }
}
