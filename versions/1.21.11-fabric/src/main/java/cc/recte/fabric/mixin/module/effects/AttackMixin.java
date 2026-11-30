package cc.recte.fabric.mixin.module.effects;

import cc.recte.Recte;
import cc.recte.fabric.effects.FabricEffectWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Passes the local player's attacks to Recte, which hands them to hit effects and sounds. */
@Mixin(MultiPlayerGameMode.class)
public abstract class AttackMixin {
    @Inject(method = "attack", at = @At("HEAD"))
    private void recte$effects$onAttack(Player player, Entity target, CallbackInfo ci) {
        if (player != Minecraft.getInstance().player) {
            return;
        }
        AABB box = target.getBoundingBox();
        Vec3 center = box.getCenter();
        Recte.onAttack(target instanceof Player, center.x, center.y, center.z);
        if (target instanceof LivingEntity) {
            FabricEffectWorld.INSTANCE.onHit(target.getId(), target instanceof Player, box.minX, box.minY, box.minZ,
                    box.maxX, box.maxY, box.maxZ);
        }
    }
}
