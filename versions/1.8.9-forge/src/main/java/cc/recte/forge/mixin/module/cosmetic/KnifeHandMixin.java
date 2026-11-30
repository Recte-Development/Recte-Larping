package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.KnifeHandRenderer;
import cc.recte.module.impl.cosmetic.KnifeFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A drawn sword skin replaces vanilla's held sword; the hand pass around it carries on as vanilla's. */
@Mixin(ItemRenderer.class)
public abstract class KnifeHandMixin {
    @Shadow
    private ItemStack itemToRender;
    @Shadow
    private float equippedProgress;
    @Shadow
    private float prevEquippedProgress;
    @Unique
    private boolean recte$cosmetics$skipsItem;

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"))
    private void recte$cosmetics$drawSwordSkin(float partialTicks, CallbackInfo ci) {
        AbstractClientPlayer player = Minecraft.getMinecraft().thePlayer;
        float equip = 1 - (prevEquippedProgress + (equippedProgress - prevEquippedProgress) * partialTicks);
        KnifeFrame frame = KnifeHandRenderer.frame(player, player.getSwingProgress(partialTicks), itemToRender, equip,
                partialTicks);
        if (frame == null) {
            return;
        }
        // renderItemInFirstPerson pushed the matrix once and then placed vanilla's item in it; the skin starts from
        // the pose before that, so the top matrix is replaced by a copy of the one below.
        GlStateManager.popMatrix();
        GlStateManager.pushMatrix();
        KnifeHandRenderer.draw(frame, player);
        recte$cosmetics$skipsItem = true;
    }

    @Inject(method = "renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;"
            + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V",
            at = @At("HEAD"), cancellable = true)
    private void recte$cosmetics$skipDrawnSword(CallbackInfo ci) {
        if (recte$cosmetics$skipsItem) {
            recte$cosmetics$skipsItem = false;
            ci.cancel();
        }
    }
}
