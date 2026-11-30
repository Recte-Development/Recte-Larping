package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.ItemPhysic;
import cc.recte.module.impl.player.DroppedItem;
import cc.recte.module.impl.player.DroppedItemMotion;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.vecmath.Matrix4f;

@Mixin(RenderEntityItem.class)
public abstract class RenderEntityItemMixin extends Render<EntityItem> {
    @Shadow
    @Final
    private RenderItem itemRenderer;

    protected RenderEntityItemMixin(RenderManager renderManager) {
        super(renderManager);
    }

    @Shadow
    protected abstract int getModelCount(ItemStack stack);

    /**
     * Draws every copy of the stack in Item Physic's pose and returns 0, so doRender's own loop draws nothing. This
     * method places the item for that loop, and doRender's state setup and the shadow around it stay vanilla.
     */
    @Inject(method = "transformModelCount", at = @At("HEAD"), cancellable = true)
    private void recte$player$drawWithPhysics(EntityItem entity, double x, double y, double z, float partialTicks,
                                              IBakedModel model, CallbackInfoReturnable<Integer> cir) {
        ItemPhysic physic = ItemPhysic.enabled();
        ItemStack stack = entity.getItem();
        if (physic == null || stack.isEmpty()) {
            return;
        }
        boolean blockModel = model.isGui3d();
        // The model's ground transform as translation, rotation and scale; null when it changes nothing.
        Matrix4f ground = model.handlePerspective(TransformType.GROUND).getRight();
        float depth = ground == null ? 1 : recte$player$axisLength(ground.m02, ground.m12, ground.m22);
        float height = ground == null ? 1 : recte$player$axisLength(ground.m01, ground.m11, ground.m21);
        DroppedItemMotion motion = ((DroppedItem) entity).recte$player$motion();
        motion.update(entity.getAge() + partialTicks, entity.onGround, entity.isInWater(), physic.facesCamera(),
                blockModel ? depth : depth / 16, height, entity.hoverStart);
        // In the front third-person view the camera faces the player, so its pitch is the player's reversed.
        float cameraPitch = (renderManager.options.thirdPersonView == 2 ? -1 : 1) * renderManager.playerViewX;
        // doRender switches outline mode on only after this method; glowing items need it for these draws.
        if (renderOutlines) {
            GlStateManager.enableColorMaterial();
            GlStateManager.enableOutlineMode(getTeamColor(entity));
        }
        int copies = getModelCount(stack);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        for (int i = 0; i < copies; i++) {
            GlStateManager.pushMatrix();
            GlStateManager.translate((float) x, (float) y, (float) z);
            GlStateManager.multMatrix(motion.copy(i, renderManager.playerViewY, cameraPitch).buffer());
            if (ground != null) {
                // The pose centres the model itself, so cancel the ground transform's offset.
                GlStateManager.translate(-ground.m03, -ground.m13, -ground.m23);
            }
            itemRenderer.renderItem(stack, ForgeHooksClient.handleCameraTransforms(model, TransformType.GROUND, false));
            GlStateManager.popMatrix();
        }
        if (renderOutlines) {
            GlStateManager.disableOutlineMode();
            GlStateManager.disableColorMaterial();
        }
        cir.setReturnValue(0);
    }

    @Unique
    private static float recte$player$axisLength(float x, float y, float z) {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }
}
