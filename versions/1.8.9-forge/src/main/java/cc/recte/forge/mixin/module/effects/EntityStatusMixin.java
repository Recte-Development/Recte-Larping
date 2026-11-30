package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.ForgeEffectWorld;
import cc.recte.module.impl.effect.CombatEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.play.server.S19PacketEntityStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public abstract class EntityStatusMixin {
    private static final byte recte$effects$DEATH = 3;

    @Inject(method = "handleEntityStatus", at = @At("TAIL"))
    private void recte$effects$observeDeath(S19PacketEntityStatus packet, CallbackInfo ci) {
        Entity entity = packet.getEntity(Minecraft.getMinecraft().theWorld);
        if (entity instanceof EntityOtherPlayerMP && packet.getOpCode() == recte$effects$DEATH) {
            ForgeEffectWorld.INSTANCE.onCombat(CombatEvent.Kind.DIED, entity.getEntityId());
        }
    }
}
