package cc.recte.fabric.mixin.module.chams;

import cc.recte.fabric.chams.FlameHandsRenderer;
import cc.recte.fabric.chams.HandPass;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hand Chams, EchoHand and Flame Hands around the first-person hand pass, which renderLevel draws right after
 * clearing the depth buffer.
 */
@Mixin(GameRenderer.class)
public abstract class HandPassMixin {
    private static final String recte$chams$RENDER_HANDS =
            "Lnet/minecraft/client/renderer/GameRenderer;renderItemInHand(FZLorg/joml/Matrix4f;)V";

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    public abstract boolean isPanoramicMode();

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = recte$chams$RENDER_HANDS))
    private void recte$chams$beginHands(DeltaTracker deltaTracker, CallbackInfo ci) {
        // The conditions under which renderItemInHand draws the hands.
        boolean sleeping = minecraft.getCameraEntity() instanceof LivingEntity
                && ((LivingEntity) minecraft.getCameraEntity()).isSleeping();
        if (!isPanoramicMode() && minecraft.options.getCameraType().isFirstPerson() && !sleeping
                && !minecraft.options.hideGui && minecraft.gameMode.getPlayerMode() != GameType.SPECTATOR) {
            HandPass.begin();
            FlameHandsRenderer.begin();
        }
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = recte$chams$RENDER_HANDS,
            shift = At.Shift.AFTER))
    private void recte$chams$endHands(DeltaTracker deltaTracker, CallbackInfo ci) {
        HandPass.end();
    }
}
