package cc.recte.forge.mixin.module.chams;

import cc.recte.forge.chams.CrystalViewRenderer;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S27PacketExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crystal View pops the crystal an explosion went off at; the handler returns here on the client thread only. */
@Mixin(NetHandlerPlayClient.class)
public abstract class CrystalExplosionMixin {
    @Inject(method = "handleExplosion", at = @At("RETURN"))
    private void recte$chams$explosion(S27PacketExplosion packet, CallbackInfo ci) {
        CrystalViewRenderer.explosion(packet.getX(), packet.getY(), packet.getZ());
    }
}
