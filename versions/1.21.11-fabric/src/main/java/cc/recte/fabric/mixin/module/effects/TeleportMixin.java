package cc.recte.fabric.mixin.module.effects;

import cc.recte.fabric.effects.FabricEffectWorld;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class TeleportMixin {
    @Inject(method = "handleMovePlayer", at = @At("TAIL"))
    private void recte$effects$observeTeleport(ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
        FabricEffectWorld.INSTANCE.onTeleport();
    }
}
