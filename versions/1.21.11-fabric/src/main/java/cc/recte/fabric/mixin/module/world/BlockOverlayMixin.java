package cc.recte.fabric.mixin.module.world;

import cc.recte.Recte;
import cc.recte.fabric.world.OverlayBloom;
import cc.recte.module.impl.BlockOverlay;
import cc.recte.module.impl.world.EnabledModules;
import cc.recte.module.impl.world.SelectionShape;
import cc.recte.module.impl.world.WorldShaders;
import cc.recte.platform.Services;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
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
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the Block Overlay in place of the vanilla block outline, in the same pass vanilla would draw the outline
 * of that block, depth tested against the world, and its bloom at the end of the main frame pass
 * ({@code method_62214}, which {@code addMainPass} schedules).
 */
@Mixin(LevelRenderer.class)
public abstract class BlockOverlayMixin {
    @Unique
    private static final RenderType recte$world$EDGES = recte$world$renderType("block_overlay_edges",
            BlendFunction.LIGHTNING, false);
    @Unique
    private static final RenderType recte$world$FILL = recte$world$renderType("block_overlay_fill",
            BlendFunction.TRANSLUCENT, true);

    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    private ClientLevel level;
    @Shadow
    @Final
    private LevelRenderState levelRenderState;
    @Unique
    private VoxelShape recte$world$shape;
    @Unique
    private SelectionShape recte$world$selection;
    @Unique
    private boolean recte$world$overlayVisible;
    @Unique
    private boolean recte$world$overlayTranslucent;
    @Unique
    private boolean recte$world$keepsVanillaOutline;

    @Inject(method = "extractBlockOutline", at = @At("RETURN"))
    private void recte$world$updateOverlay(Camera camera, LevelRenderState state, CallbackInfo ci) {
        recte$world$overlayVisible = false;
        recte$world$keepsVanillaOutline = false;
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        if (overlay == null) {
            return;
        }
        LocalPlayer player = minecraft.player;
        boolean active = minecraft.screen == null && !minecraft.options.hideGui && minecraft.isWindowActive()
                && player != null && player.isAlive();
        Vec3 eye = camera.position();
        if (!overlay.beginFrame(level, player, eye.x, eye.y, eye.z, active)) {
            recte$world$keepsVanillaOutline = true;
            return;
        }
        BlockOutlineRenderState outline = state.blockOutlineRenderState;
        if (outline == null) {
            recte$world$overlayVisible = overlay.update(null, 0, 0, 0, System.nanoTime() / 1e9);
            recte$world$overlayTranslucent = false;
            return;
        }
        SelectionShape selection = recte$world$selection(outline.shape());
        if (selection == null) {
            recte$world$keepsVanillaOutline = true;
            overlay.clear();
            return;
        }
        BlockPos pos = outline.pos();
        recte$world$overlayVisible = overlay.update(selection, pos.getX(), pos.getY(), pos.getZ(),
                System.nanoTime() / 1e9);
        recte$world$overlayTranslucent = outline.isTranslucent();
    }

    @Inject(method = "renderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void recte$world$drawOverlay(MultiBufferSource.BufferSource buffers, PoseStack poseStack,
                                         boolean translucentPass, LevelRenderState state, CallbackInfo ci) {
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        if (overlay == null || recte$world$keepsVanillaOutline) {
            return;
        }
        ci.cancel();
        if (!recte$world$overlayVisible || translucentPass != recte$world$overlayTranslucent) {
            return;
        }
        Vec3 camera = state.cameraRenderState.pos;
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer edges = buffers.getBuffer(recte$world$EDGES);
        overlay.emitEdges((x, y, z, argb) -> edges.addVertex(pose, (float) (x - camera.x), (float) (y - camera.y),
                (float) (z - camera.z)).setColor(argb), camera.x, camera.y, camera.z);
        VertexConsumer fill = buffers.getBuffer(recte$world$FILL);
        overlay.emitFill((x, y, z, argb) -> fill.addVertex(pose, (float) (x - camera.x), (float) (y - camera.y),
                (float) (z - camera.z)).setColor(argb));
    }

    /** After the last batch of the pass, which holds a translucent block's overlay. */
    @Inject(method = "method_62214", at = @At(value = "INVOKE:LAST", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V"))
    private void recte$world$drawBloom(CallbackInfo ci) {
        BlockOverlay overlay = EnabledModules.get(BlockOverlay.class);
        if (overlay != null && recte$world$overlayVisible && overlay.glows()
                && !Services.get(WorldShaders.class).shaderPackActive()) {
            OverlayBloom.draw(overlay, levelRenderState.cameraRenderState.pos);
        }
    }

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void recte$world$releaseBloom(ClientLevel newLevel, CallbackInfo ci) {
        if (newLevel == null) {
            OverlayBloom.release();
        }
    }

    /** Builds the overlay geometry once per voxel shape; block states share their shape instances. */
    @Unique
    private SelectionShape recte$world$selection(VoxelShape shape) {
        if (shape != recte$world$shape) {
            SelectionShape.Builder builder = new SelectionShape.Builder();
            shape.forAllEdges(builder::edge);
            shape.forAllBoxes(builder::box);
            recte$world$selection = builder.build();
            recte$world$shape = shape;
        }
        return recte$world$selection;
    }

    @Unique
    private static RenderType recte$world$renderType(String name, BlendFunction blend, boolean cull) {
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
