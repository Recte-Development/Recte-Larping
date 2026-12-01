package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.CapeDownloads;
import cc.recte.fabric.cosmetic.SkinUploads;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class CapeSkinMixin {
    /**
     * Skin Changer's body texture and arms, then the Capes cape, in one callback: a RETURN callback that sets the value
     * returns at once and skips the callbacks after it.
     */
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void recte$cosmetics$wearChosenSkinAndCape(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
        PlayerSkin original = cir.getReturnValue();
        PlayerSkin skin = SkinUploads.skinFor(player, original);
        ClientAsset.Texture cape = CapeDownloads.capeFor(player);
        if (cape != null) {
            // With no elytra texture, vanilla draws the elytra with the cape.
            skin = new PlayerSkin(skin.body(), cape, null, skin.model(), skin.secure());
        }
        if (skin != original) {
            cir.setReturnValue(skin);
        }
    }
}
