package cc.recte.fabric.mixin.module.misc;

import cc.recte.module.impl.SmoothCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * SmoothCamera: replaces the eye position the camera is placed at with the smoothed pivot, before third person
 * pulls the camera back from it, so the pull back still stops at walls.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Vec3 position;

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V", shift = At.Shift.AFTER),
            @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(Lnet/minecraft/world/phys/Vec3;)V",
                    shift = At.Shift.AFTER)})
    private void recte$misc$smoothPivot(Level level, Entity entity, boolean detached, boolean mirrored,
                                        float partialTick, CallbackInfo ci) {
        SmoothCamera camera = SmoothCamera.active();
        if (camera == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !minecraft.player.isAlive()
                || entity instanceof LivingEntity && ((LivingEntity) entity).isSleeping()
                || minecraft.gameRenderer.isPanoramicMode()) {
            camera.reset();
            return;
        }
        if (camera.follow(level, entity, minecraft.options.getCameraType(), !detached, position.x, position.y,
                position.z)) {
            setPosition(camera.x(), camera.y(), camera.z());
        }
    }
}
