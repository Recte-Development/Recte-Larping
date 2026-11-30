package cc.recte.fabric.mixin.module.effects;

import cc.recte.fabric.effects.FabricEffectWorld;
import cc.recte.module.impl.effect.CombatEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Damage, death and totem news about other players, for KillFX to tell your kills from everyone else's. */
@Mixin(ClientPacketListener.class)
public abstract class CombatMixin {
    @Inject(method = "handleDamageEvent", at = @At("TAIL"))
    private void recte$effects$observeDamage(ClientboundDamageEventPacket packet, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        Entity victim = mc.level.getEntity(packet.entityId());
        if (victim instanceof AbstractClientPlayer && victim != mc.player) {
            boolean ours = packet.sourceCauseId() == mc.player.getId();
            FabricEffectWorld.INSTANCE.onCombat(
                    ours ? CombatEvent.Kind.HURT_BY_PLAYER : CombatEvent.Kind.HURT_BY_OTHER, victim.getId());
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("TAIL"))
    private void recte$effects$observeDeathAndTotem(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        Entity entity = packet.getEntity(mc.level);
        if (!(entity instanceof AbstractClientPlayer) || entity == mc.player) {
            return;
        }
        if (packet.getEventId() == EntityEvent.DEATH) {
            FabricEffectWorld.INSTANCE.onCombat(CombatEvent.Kind.DIED, entity.getId());
        } else if (packet.getEventId() == EntityEvent.PROTECTED_FROM_DEATH) {
            FabricEffectWorld.INSTANCE.onCombat(CombatEvent.Kind.TOTEM, entity.getId());
        }
    }
}
