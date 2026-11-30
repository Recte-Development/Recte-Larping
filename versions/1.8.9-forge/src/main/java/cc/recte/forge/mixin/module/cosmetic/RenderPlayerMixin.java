package cc.recte.forge.mixin.module.cosmetic;

import cc.recte.forge.cosmetic.BodyShapes;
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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPlayer.class)
public abstract class RenderPlayerMixin {
    /** Boobs and Butt adds its parts to this renderer's models the first time a player shows them. */
    @Unique
    private boolean recte$cosmetics$shapesInstalled;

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

    /** The model and every layer draw this player between here and the return. */
    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("HEAD"))
    private void recte$cosmetics$beginShapes(AbstractClientPlayer player, double x, double y, double z,
                                             float entityYaw, float partialTicks, CallbackInfo ci) {
        if (BodyShapes.begin(player, partialTicks) && !recte$cosmetics$shapesInstalled) {
            BodyShapes.install((RenderPlayer) (Object) this);
            recte$cosmetics$shapesInstalled = true;
        }
    }

    @Inject(method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V", at = @At("RETURN"))
    private void recte$cosmetics$endShapes(AbstractClientPlayer player, double x, double y, double z,
                                           float entityYaw, float partialTicks, CallbackInfo ci) {
        BodyShapes.end();
    }
}
