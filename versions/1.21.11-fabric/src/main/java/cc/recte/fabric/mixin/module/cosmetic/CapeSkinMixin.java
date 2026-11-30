package cc.recte.fabric.mixin.module.cosmetic;

import cc.recte.fabric.cosmetic.CapeDownloads;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class CapeSkinMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void recte$cosmetics$wearSelectedCape(CallbackInfoReturnable<PlayerSkin> cir) {
        ClientAsset.Texture cape = CapeDownloads.capeFor((AbstractClientPlayer) (Object) this);
        if (cape != null) {
            PlayerSkin skin = cir.getReturnValue();
            // With no elytra texture, vanilla draws the elytra with the cape.
            cir.setReturnValue(new PlayerSkin(skin.body(), cape, null, skin.model(), skin.secure()));
        }
    }
}
