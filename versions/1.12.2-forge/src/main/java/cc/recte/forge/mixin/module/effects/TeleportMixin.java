package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.ForgeEffectWorld;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.SPacketPlayerPosLook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public abstract class TeleportMixin {
    @Inject(method = "handlePlayerPosLook", at = @At("TAIL"))
    private void recte$effects$observeTeleport(SPacketPlayerPosLook packet, CallbackInfo ci) {
        ForgeEffectWorld.INSTANCE.onTeleport();
    }
}
