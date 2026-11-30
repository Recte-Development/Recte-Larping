package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.player.DroppedItem;
import cc.recte.module.impl.player.DroppedItemMotion;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.block.model.ItemTransformVec3f;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderEntityItem.class)
public abstract class RenderEntityItemMixin extends Render<EntityItem> {
    @Shadow
    @Final
    private RenderItem itemRenderer;

    protected RenderEntityItemMixin(RenderManager renderManager) {
        super(renderManager);
    }

    @Shadow
    protected abstract int func_177078_a(ItemStack stack);

    /**
     * Draws every copy of the stack in Item Physic's pose and returns 0, so doRender's own loop draws nothing. This
     * method places the item for that loop, and doRender's state setup and the shadow around it stay vanilla.
     */
    @Inject(method = "func_177077_a", at = @At("HEAD"), cancellable = true)
    private void recte$drawWithPhysics(EntityItem entity, double x, double y, double z, float partialTicks,
                                       IBakedModel model, CallbackInfoReturnable<Integer> cir) {
        ItemPhysic physic = ItemPhysic.enabled();
        ItemStack stack = entity.getEntityItem();
        if (physic == null || stack.getItem() == null) {
            return;
        }
        boolean blockModel = model.isGui3d();
        ItemTransformVec3f ground = model.getItemCameraTransforms().getTransform(TransformType.GROUND);
        // RenderItem draws models at half size, and doRender halves block models again.
        float size = blockModel ? 0.25f : 0.5f;
        DroppedItemMotion motion = ((DroppedItem) entity).recte$motion();
        motion.update(entity.getAge() + partialTicks, entity.onGround, entity.isInWater(), physic.facesCamera(),
                blockModel ? size * ground.scale.z : size / 16 * ground.scale.z, size * ground.scale.y,
                entity.hoverStart);
        // In the front third-person view the camera faces the player, so its pitch is the player's reversed.
        float cameraPitch = (renderManager.options.thirdPersonView == 2 ? -1 : 1) * renderManager.playerViewX;
        int copies = func_177078_a(stack);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        for (int i = 0; i < copies; i++) {
            GlStateManager.pushMatrix();
            GlStateManager.translate((float) x, (float) y, (float) z);
            GlStateManager.multMatrix(motion.copy(i, renderManager.playerViewY, cameraPitch).buffer());
            if (blockModel) {
                GlStateManager.scale(0.5F, 0.5F, 0.5F);
            }
            // The pose centres the model itself, so cancel the ground transform's offset.
            GlStateManager.translate(-ground.translation.x, -ground.translation.y, -ground.translation.z);
            itemRenderer.renderItem(stack, ForgeHooksClient.handleCameraTransforms(model, TransformType.GROUND));
            GlStateManager.popMatrix();
        }
        cir.setReturnValue(0);
    }
}
