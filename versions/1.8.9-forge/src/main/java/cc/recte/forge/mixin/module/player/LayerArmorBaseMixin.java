package cc.recte.forge.mixin.module.player;

import cc.recte.module.impl.HideArmour;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayerArmorBase.class)
public abstract class LayerArmorBaseMixin {
    @Inject(method = "doRenderLayer", at = @At("HEAD"), cancellable = true)
    private void recte$player$hideArmour(EntityLivingBase entity, float limbSwing, float limbSwingAmount,
                                         float partialTicks, float ageInTicks, float netHeadYaw, float headPitch,
                                         float scale, CallbackInfo ci) {
        if (entity instanceof EntityPlayer && HideArmour.hides(entity == Minecraft.getMinecraft().thePlayer)) {
            ci.cancel();
        }
    }
}
