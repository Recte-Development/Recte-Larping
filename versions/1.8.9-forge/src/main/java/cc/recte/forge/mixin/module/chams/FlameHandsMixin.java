package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.FlameHandsRenderer;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Flame Hands where each first-person hand is drawn. 1.8.9 has no offhand and no left-handed option, so the main
 * hand is always the right arm; only a map is held in both. A priority below the default puts the item hook ahead
 * of ViewModel's item pose at the same call, so the flames sit in the item's frame before it is turned.
 */
@Mixin(value = ItemRenderer.class, priority = 900)
public abstract class FlameHandsMixin {
    @Shadow
    private ItemStack itemToRender;

    @Inject(method = "renderItemInFirstPerson", at = @At("HEAD"))
    private void recte$chams$beginFlames(float partialTicks, CallbackInfo ci) {
        FlameHandsRenderer.begin(partialTicks);
    }

    @Inject(method = "renderItemInFirstPerson", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItem(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;)V"))
    private void recte$chams$itemFlames(float partialTicks, CallbackInfo ci) {
        // A map's arms emit on their own, below.
        if (!(itemToRender.getItem() instanceof ItemMap)) {
            FlameHandsRenderer.emit(false, true, true);
        }
    }

    @Inject(method = "renderPlayerArm", at = @At("RETURN"))
    private void recte$chams$armFlames(AbstractClientPlayer player, float equipProgress, float swingProgress,
                                       CallbackInfo ci) {
        FlameHandsRenderer.emitFromFist(false, true, false);
    }

    @Inject(method = "renderRightArm(Lnet/minecraft/client/renderer/entity/RenderPlayer;)V", at = @At(
            value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;popMatrix()V"))
    private void recte$chams$rightMapArmFlames(RenderPlayer renderer, CallbackInfo ci) {
        FlameHandsRenderer.emitFromFist(false, true, true);
    }

    @Inject(method = "renderLeftArm(Lnet/minecraft/client/renderer/entity/RenderPlayer;)V", at = @At(
            value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;popMatrix()V"))
    private void recte$chams$leftMapArmFlames(RenderPlayer renderer, CallbackInfo ci) {
        FlameHandsRenderer.emitFromFist(true, false, true);
    }

    @Inject(method = "renderItemInFirstPerson", at = @At("RETURN"))
    private void recte$chams$drawFlames(float partialTicks, CallbackInfo ci) {
        FlameHandsRenderer.draw();
    }
}
