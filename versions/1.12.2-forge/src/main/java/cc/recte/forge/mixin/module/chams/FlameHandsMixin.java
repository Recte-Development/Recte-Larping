package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.FlameHandsRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Flame Hands where each first-person hand is drawn: a held item, an empty main arm or an arm holding a map, and
 * each arm of a map held in both hands. A priority below the default puts the item hook ahead of ViewModel's item
 * pose at the same call, so the flames sit in the item's frame before it is turned.
 */
@Mixin(value = ItemRenderer.class, priority = 900)
public abstract class FlameHandsMixin {
    private static final String recte$chams$RENDER_HAND =
            "renderItemInFirstPerson(Lnet/minecraft/client/entity/AbstractClientPlayer;"
                    + "FFLnet/minecraft/util/EnumHand;FLnet/minecraft/item/ItemStack;F)V";

    @Inject(method = "renderItemInFirstPerson(F)V", at = @At("HEAD"))
    private void recte$chams$beginFlames(float partialTicks, CallbackInfo ci) {
        FlameHandsRenderer.begin(partialTicks);
    }

    @Inject(method = recte$chams$RENDER_HAND, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;renderItemSide(Lnet/minecraft/entity/EntityLivingBase;"
                    + "Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/client/renderer/block/model/ItemCameraTransforms$TransformType;Z)V"))
    private void recte$chams$itemFlames(AbstractClientPlayer player, float partialTicks, float pitch, EnumHand hand,
                                        float swingProgress, ItemStack stack, float equipProgress, CallbackInfo ci) {
        boolean mainHand = hand == EnumHand.MAIN_HAND;
        EnumHandSide side = mainHand ? player.getPrimaryHand() : player.getPrimaryHand().opposite();
        FlameHandsRenderer.emit(side == EnumHandSide.LEFT, mainHand, true);
    }

    @Inject(method = "renderArmFirstPerson", at = @At("RETURN"))
    private void recte$chams$armFlames(float equipProgress, float swingProgress, EnumHandSide side, CallbackInfo ci) {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        boolean mainArm = side == player.getPrimaryHand();
        ItemStack held = mainArm ? player.getHeldItemMainhand() : player.getHeldItemOffhand();
        FlameHandsRenderer.emitFromFist(side == EnumHandSide.LEFT, mainArm, !held.isEmpty());
    }

    @Inject(method = "renderArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GlStateManager;popMatrix()V"))
    private void recte$chams$mapArmFlames(EnumHandSide side, CallbackInfo ci) {
        FlameHandsRenderer.emitFromFist(side == EnumHandSide.LEFT,
                side == Minecraft.getMinecraft().player.getPrimaryHand(), true);
    }

    @Inject(method = "renderItemInFirstPerson(F)V", at = @At("RETURN"))
    private void recte$chams$drawFlames(float partialTicks, CallbackInfo ci) {
        FlameHandsRenderer.draw();
    }
}
