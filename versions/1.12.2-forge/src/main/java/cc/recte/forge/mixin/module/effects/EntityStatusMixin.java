package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.ForgeEffectWorld;
import cc.recte.module.impl.effect.CombatEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.play.server.SPacketEntityStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public abstract class EntityStatusMixin {
    private static final byte DEATH = 3;
    private static final byte TOTEM = 35;

    @Inject(method = "handleEntityStatus", at = @At("TAIL"))
    private void recte$observeDeathAndTotem(SPacketEntityStatus packet, CallbackInfo ci) {
        Entity entity = packet.getEntity(Minecraft.getMinecraft().world);
        if (!(entity instanceof EntityOtherPlayerMP)) {
            return;
        }
        if (packet.getOpCode() == DEATH) {
            ForgeEffectWorld.INSTANCE.onCombat(CombatEvent.Kind.DIED, entity.getEntityId());
        } else if (packet.getOpCode() == TOTEM) {
            ForgeEffectWorld.INSTANCE.onCombat(CombatEvent.Kind.TOTEM, entity.getEntityId());
        }
    }
}
