package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.CosmeticHatsLayer;
import cc.recte.fabric.cosmetic.CosmeticKorbloxLayer;
import cc.recte.fabric.cosmetic.OwnedPlayerModel;
import cc.recte.module.impl.HeadlessKorblox;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides the head (the hat layer is its child) under Headless Korblox or a hooded hat, and spiked legs (the pants
 * are theirs) for Headless Korblox. Vanilla resets every part's visibility each pose except the head's, and one
 * model serves every player of a renderer, so the head this hid comes back at the start of the next pose.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin implements OwnedPlayerModel {
    @Unique
    private boolean recte$cosmetics$owned;
    @Unique
    private boolean recte$cosmetics$headHidden;

    @Override
    public void recte$cosmetics$markOwned() {
        recte$cosmetics$owned = true;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("HEAD"))
    private void recte$cosmetics$restoreHead(AvatarRenderState state, CallbackInfo ci) {
        if (recte$cosmetics$headHidden) {
            ((PlayerModel) (Object) this).head.visible = true;
            recte$cosmetics$headHidden = false;
        }
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
    private void recte$cosmetics$hideParts(AvatarRenderState state, CallbackInfo ci) {
        Entity entity = CosmeticKorbloxLayer.entity(state);
        if (entity == null) {
            return;
        }
        PlayerModel model = (PlayerModel) (Object) this;
        if (recte$cosmetics$owned && model.head.visible
                && (CosmeticKorbloxLayer.headLevel(entity) != HeadlessKorblox.HEAD_SHOWN
                || CosmeticHatsLayer.hidesHead(entity))) {
            model.head.visible = false;
            recte$cosmetics$headHidden = true;
        }
        // Armor models hide the spiked leg too, so leggings and boots do not float around the spike.
        if (CosmeticKorbloxLayer.spikesRightLeg(entity)) {
            model.rightLeg.visible = false;
        }
        if (CosmeticKorbloxLayer.spikesLeftLeg(entity)) {
            model.leftLeg.visible = false;
        }
    }
}
