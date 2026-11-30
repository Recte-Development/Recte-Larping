package cc.recte.forge.mixin.module.effects;

import cc.recte.forge.effects.ForgeEffectWorld;
import cc.recte.module.impl.effect.CombatEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerControllerMP.class)
public abstract class AttackMixin {
    /** 1.8.9 does not say who hurt an entity, so the local player's own attacks stand for its hits. */
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void recte$claimHit(EntityPlayer player, Entity target, CallbackInfo ci) {
        if (player == Minecraft.getMinecraft().thePlayer && target instanceof EntityOtherPlayerMP) {
            ForgeEffectWorld.INSTANCE.onCombat(CombatEvent.Kind.HURT_BY_PLAYER, target.getEntityId());
        }
    }
}
