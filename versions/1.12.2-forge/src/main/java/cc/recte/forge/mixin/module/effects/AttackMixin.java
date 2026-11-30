package cc.recte.forge.mixin.module.effects;

import cc.recte.Recte;
import cc.recte.forge.effects.ForgeEffectWorld;
import cc.recte.module.impl.effect.CombatEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Passes the local player's attacks to Recte, which hands them to hit effects and sounds. */
@Mixin(PlayerControllerMP.class)
public abstract class AttackMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void recte$effects$onAttack(EntityPlayer player, Entity target, CallbackInfo ci) {
        if (player != Minecraft.getMinecraft().player) {
            return;
        }
        AxisAlignedBB box = target.getEntityBoundingBox();
        Recte.onAttack(target instanceof EntityPlayer, (box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2,
                (box.minZ + box.maxZ) / 2);
        if (target instanceof EntityLivingBase) {
            ForgeEffectWorld.INSTANCE.onHit(target.getEntityId(), target instanceof EntityPlayer, box.minX, box.minY,
                    box.minZ, box.maxX, box.maxY, box.maxZ);
        }
        // 1.12.2 does not say who hurt an entity, so the local player's own attacks stand for its hits.
        if (target instanceof EntityOtherPlayerMP) {
            ForgeEffectWorld.INSTANCE.onCombat(CombatEvent.Kind.HURT_BY_PLAYER, target.getEntityId());
        }
    }
}
