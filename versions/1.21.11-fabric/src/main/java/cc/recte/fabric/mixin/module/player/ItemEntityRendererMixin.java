package cc.recte.fabric.mixin.module.player;

import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.player.DroppedItem;
import cc.recte.module.impl.player.DroppedItemMotion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    @Unique
    private static final RenderStateDataKey<DroppedItemMotion> recte$player$MOTION_KEY =
            RenderStateDataKey.create(() -> "recte:dropped_item_motion");

    @Unique
    private final Matrix4f recte$player$matrix = new Matrix4f();

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;"
            + "Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void recte$player$advanceMotion(ItemEntity entity, ItemEntityRenderState state, float partialTick,
                                            CallbackInfo ci) {
        ItemPhysic physic = ItemPhysic.enabled();
        if (physic == null || state.item.isEmpty()) {
            return;
        }
        AABB bounds = state.item.getModelBoundingBox();
        DroppedItemMotion motion = ((DroppedItem) entity).recte$player$motion();
        motion.update(entity.getAge() + partialTick, entity.onGround(), entity.isInWater(), physic.facesCamera(),
                (float) bounds.getZsize(), (float) bounds.getYsize(), entity.bobOffs);
        state.setData(recte$player$MOTION_KEY, motion);
    }

    @WrapOperation(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;"
            + "Lnet/minecraft/client/renderer/state/CameraRenderState;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/ItemEntityRenderer;submitMultipleFromCount("
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I"
                    + "Lnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;"
                    + "Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V"))
    private void recte$player$submitWithMotion(PoseStack poseStack, SubmitNodeCollector collector, int light,
                                               ItemClusterRenderState state, RandomSource random, AABB bounds,
                                               Operation<Void> original) {
        DroppedItemMotion motion = state.getData(recte$player$MOTION_KEY);
        if (motion == null) {
            original.call(poseStack, collector, light, state, random, bounds);
            return;
        }
        // Back to the entity's origin: vanilla pushed the pose just before, then bobbed and spun it.
        poseStack.popPose();
        poseStack.pushPose();
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 center = bounds.getCenter();
        for (int i = 0; i < state.count; i++) {
            poseStack.pushPose();
            poseStack.mulPose(recte$player$matrix.set(motion.copy(i, camera.yRot(), camera.xRot()).buffer()));
            poseStack.translate(-center.x, -center.y, -center.z);
            state.item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }
}
