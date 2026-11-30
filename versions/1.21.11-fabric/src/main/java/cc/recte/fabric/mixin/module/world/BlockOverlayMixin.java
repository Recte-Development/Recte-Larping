package cc.recte.fabric.mixin.module.world;

import cc.recte.Recte;
import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.SelectionShape;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the Block Overlay in place of the vanilla block outline, in the same pass vanilla would draw the outline
 * of that block, depth tested against the world.
 */
@Mixin(LevelRenderer.class)
public abstract class BlockOverlayMixin {
    @Unique
    private static final RenderType recte$EDGES = recte$renderType("block_overlay_edges", BlendFunction.LIGHTNING, false);
    @Unique
    private static final RenderType recte$FILL = recte$renderType("block_overlay_fill", BlendFunction.TRANSLUCENT, true);

    @Shadow
    private ClientLevel level;
    @Unique
    private ClientLevel recte$overlayLevel;
    @Unique
    private VoxelShape recte$shape;
    @Unique
    private SelectionShape recte$selection;
    @Unique
    private boolean recte$overlayVisible;
    @Unique
    private boolean recte$overlayTranslucent;
    @Unique
    private boolean recte$keepsVanillaOutline;

    @Inject(method = "extractBlockOutline", at = @At("RETURN"))
    private void recte$updateOverlay(Camera camera, LevelRenderState state, CallbackInfo ci) {
        recte$overlayVisible = false;
        recte$keepsVanillaOutline = false;
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        if (overlay == null) {
            return;
        }
        if (level != recte$overlayLevel) {
            recte$overlayLevel = level;
            overlay.clear();
        }
        BlockOutlineRenderState outline = state.blockOutlineRenderState;
        if (outline == null) {
            recte$overlayVisible = overlay.update(null, 0, 0, 0, System.nanoTime() / 1e9);
            recte$overlayTranslucent = false;
            return;
        }
        SelectionShape selection = recte$selection(outline.shape());
        if (selection == null) {
            recte$keepsVanillaOutline = true;
            overlay.clear();
            return;
        }
        BlockPos pos = outline.pos();
        recte$overlayVisible = overlay.update(selection, pos.getX(), pos.getY(), pos.getZ(), System.nanoTime() / 1e9);
        recte$overlayTranslucent = outline.isTranslucent();
    }

    @Inject(method = "renderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void recte$drawOverlay(MultiBufferSource.BufferSource buffers, PoseStack poseStack, boolean translucentPass,
                                   LevelRenderState state, CallbackInfo ci) {
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        if (overlay == null || recte$keepsVanillaOutline) {
            return;
        }
        ci.cancel();
        if (!recte$overlayVisible || translucentPass != recte$overlayTranslucent) {
            return;
        }
        Vec3 camera = state.cameraRenderState.pos;
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer edges = buffers.getBuffer(recte$EDGES);
        overlay.emitEdges((x, y, z, argb) -> edges.addVertex(pose, (float) (x - camera.x), (float) (y - camera.y),
                (float) (z - camera.z)).setColor(argb), camera.x, camera.y, camera.z);
        VertexConsumer fill = buffers.getBuffer(recte$FILL);
        overlay.emitFill((x, y, z, argb) -> fill.addVertex(pose, (float) (x - camera.x), (float) (y - camera.y),
                (float) (z - camera.z)).setColor(argb));
    }

    /** Builds the overlay geometry once per voxel shape; block states share their shape instances. */
    @Unique
    private SelectionShape recte$selection(VoxelShape shape) {
        if (shape != recte$shape) {
            SelectionShape.Builder builder = new SelectionShape.Builder();
            shape.forAllEdges(builder::edge);
            shape.forAllBoxes(builder::box);
            recte$selection = builder.build();
            recte$shape = shape;
        }
        return recte$selection;
    }

    @Unique
    private static RenderType recte$renderType(String name, BlendFunction blend, boolean cull) {
        RenderPipeline pipeline = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "pipeline/" + name))
                .withBlend(blend)
                .withCull(cull)
                .build();
        return RenderType.create(Recte.MOD_ID + "_" + name, RenderSetup.builder(pipeline)
                .sortOnUpload()
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                .createRenderSetup());
    }
}
