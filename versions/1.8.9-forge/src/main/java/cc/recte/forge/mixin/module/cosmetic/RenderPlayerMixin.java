package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.CharacterView;
import cc.recte.forge.cosmetic.CosmeticHatsLayer;
import cc.recte.forge.cosmetic.CosmeticKorbloxLayer;
import cc.recte.forge.cosmetic.CosmeticWingsLayer;
import cc.recte.module.impl.HeadlessKorblox;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPlayer.class)
public abstract class RenderPlayerMixin {
    @Inject(method = "<init>(Lnet/minecraft/client/renderer/entity/RenderManager;Z)V", at = @At("RETURN"))
    private void recte$cosmetics$addCosmeticLayers(RenderManager renderManager, boolean smallArms, CallbackInfo ci) {
        RenderPlayer renderer = (RenderPlayer) (Object) this;
        renderer.addLayer(new CosmeticWingsLayer(renderer));
        renderer.addLayer(new CosmeticHatsLayer(renderer));
        renderer.addLayer(new CosmeticKorbloxLayer(renderer));
    }

    /** Runs after vanilla made every part visible for this player, before each render of the model. */
    @Inject(method = "setModelVisibilities(Lnet/minecraft/client/entity/AbstractClientPlayer;)V", at = @At("TAIL"))
    private void recte$cosmetics$hideKorbloxParts(AbstractClientPlayer player, CallbackInfo ci) {
        ModelPlayer model = ((RenderPlayer) (Object) this).getMainModel();
        if (CosmeticKorbloxLayer.headLevel(player) != HeadlessKorblox.HEAD_SHOWN
                || CosmeticHatsLayer.hidesHead(player)) {
            model.bipedHead.showModel = false;
            model.bipedHeadwear.showModel = false;
        }
        if (CharacterView.replaces(player)) {
            // Despite its name, false hides every box.
            model.setInvisible(false);
            return;
        }
        if (CosmeticKorbloxLayer.spikesRightLeg(player)) {
            model.bipedRightLeg.showModel = false;
            model.bipedRightLegwear.showModel = false;
        }
        if (CosmeticKorbloxLayer.spikesLeftLeg(player)) {
            model.bipedLeftLeg.showModel = false;
            model.bipedLeftLegwear.showModel = false;
        }
    }
}
