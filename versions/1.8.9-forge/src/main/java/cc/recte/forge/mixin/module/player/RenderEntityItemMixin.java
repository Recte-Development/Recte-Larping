package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.player.DroppedItem;
import cc.recte.module.impl.player.DroppedItemMotion;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Item Physic on 1.8.9. doRender's own loop still draws every copy of the stack, so the model keeps vanilla's ground
 * transform; these hooks only move the item to its pose. func_177077_a places the item for the loop and returns how
 * many copies it draws.
 */
@Mixin(RenderEntityItem.class)
public abstract class RenderEntityItemMixin extends Render<EntityItem> {
    private static final String recte$player$DO_RENDER = "doRender(Lnet/minecraft/entity/item/EntityItem;DDDFF)V";

    // The motion of the item doRender is drawing, while Item Physic poses it.
    @Unique
    private DroppedItemMotion recte$player$motion;
    @Unique
    private int recte$player$copy;

    protected RenderEntityItemMixin(RenderManager renderManager) {
        super(renderManager);
    }

    @Shadow
    protected abstract int func_177078_a(ItemStack stack);

    @Inject(method = "func_177077_a", at = @At("HEAD"), cancellable = true)
    private void recte$player$placeAtEntity(EntityItem entity, double x, double y, double z, float partialTicks,
                                            IBakedModel model, CallbackInfoReturnable<Integer> cir) {
        recte$player$motion = null;
        ItemPhysic physic = ItemPhysic.enabled();
        ItemStack stack = entity.getEntityItem();
        if (physic == null || stack.getItem() == null) {
            return;
        }
        boolean blockModel = model.isGui3d();
        // RenderItem draws models at half size and doRender halves block models again; vanilla 1.8.9 models define
        // no ground transform.
        float size = blockModel ? 0.25f : 0.5f;
        recte$player$motion = ((DroppedItem) entity).recte$player$motion();
        recte$player$motion.update(entity.getAge() + partialTicks, entity.onGround, entity.isInWater(),
                physic.facesCamera(), blockModel ? size : size / 16, size, entity.hoverStart);
        recte$player$copy = 0;
        GlStateManager.translate((float) x, (float) y, (float) z);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        cir.setReturnValue(func_177078_a(stack));
    }

    // Ordinal 1 is the push that opens each copy in doRender's loop.
    @Inject(method = recte$player$DO_RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", ordinal = 1, shift = At.Shift.AFTER))
    private void recte$player$poseCopy(EntityItem entity, double x, double y, double z, float entityYaw,
                                       float partialTicks, CallbackInfo ci) {
        if (recte$player$motion == null) {
            return;
        }
        // In the front third-person view the camera faces the player, so its pitch is the player's reversed.
        float cameraPitch = (renderManager.options.thirdPersonView == 2 ? -1 : 1) * renderManager.playerViewX;
        GlStateManager.multMatrix(
                recte$player$motion.copy(recte$player$copy++, renderManager.playerViewY, cameraPitch).buffer());
    }

    // The pose scatters the copies itself.
    @Redirect(method = recte$player$DO_RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;translate(FFF)V"))
    private void recte$player$scatterCopy(float x, float y, float z) {
        if (recte$player$motion == null) {
            GlStateManager.translate(x, y, z);
        }
    }
}
