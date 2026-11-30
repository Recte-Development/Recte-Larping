package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.CrystalViewRenderer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Crystal View pops the crystal an explosion went off at; the handler returns here on the client thread only. */
@Mixin(ClientPacketListener.class)
public abstract class CrystalExplosionMixin {
    @Inject(method = "handleExplosion", at = @At("RETURN"))
    private void recte$chams$explosion(ClientboundExplodePacket packet, CallbackInfo ci) {
        CrystalViewRenderer.explosion(packet.center());
    }
}
