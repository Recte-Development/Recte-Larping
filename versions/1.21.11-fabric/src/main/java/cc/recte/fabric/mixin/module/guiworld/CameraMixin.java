package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.guiworld.MenuView;
import cc.recte.module.impl.GuiAnimation;
import cc.recte.module.impl.Ui3d;
import cc.recte.module.impl.guiworld.Pose;
import cc.recte.module.impl.guiworld.WorldView;
import cc.recte.platform.Services;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GUI Animation's Perspective Change eases the third person distance in and out; 3D UI then moves the finished
 * camera toward its shoulder pose. Both run after SmoothCamera has placed the pivot.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    private Vec3 position;
    @Shadow
    private float eyeHeight;
    @Shadow
    private float eyeHeightOld;
    @Shadow
    private boolean detached;
    /** The third person distance last asked for, which the first person ease-in pulls back from. */
    @Unique
    private float recte$guiworld$distance = 4.0f;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void move(float forward, float up, float right);

    @Shadow
    private float getMaxZoom(float distance) {
        throw new AssertionError();
    }

    @Shadow
    public abstract float yRot();

    @Shadow
    public abstract float xRot();

    @ModifyArg(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float recte$guiworld$easeDistance(float distance) {
        recte$guiworld$distance = distance;
        GuiAnimation animation = GuiAnimation.active();
        if (animation == null || !animation.easesPerspective()) {
            return distance;
        }
        int perspective = Minecraft.getInstance().options.getCameraType().ordinal();
        return distance * animation.perspectiveProgress(perspective, true);
    }

    @Inject(method = "setup", at = @At("TAIL"))
    private void recte$guiworld$place(Level level, Entity entity, boolean detached, boolean mirrored,
                                      float partialTick, CallbackInfo ci) {
        GuiAnimation animation = GuiAnimation.active();
        boolean sleeping = entity instanceof LivingEntity && ((LivingEntity) entity).isSleeping();
        if (animation != null && animation.easesPerspective() && !detached && !sleeping) {
            float back = animation.perspectiveProgress(GuiAnimation.FIRST_PERSON, false);
            if (back > 0.001f) {
                move(-getMaxZoom(recte$guiworld$distance * back), 0, 0);
            }
        }
        Ui3d ui = Ui3d.active();
        if (ui == null) {
            return;
        }
        Vec3 feet = entity.getPosition(partialTick);
        double scale = entity instanceof LivingEntity ? ((LivingEntity) entity).getScale() : 1.0;
        Pose pose = ui.cameraPose(MenuView.isMenuOpen(ui), new double[]{position.x, position.y, position.z}, yRot(),
                xRot(), new double[]{feet.x, feet.y, feet.z}, Mth.lerp(partialTick, eyeHeightOld, eyeHeight),
                entity.getBbHeight(), scale, entity.getViewYRot(partialTick), Services.get(WorldView.class));
        if (pose != null) {
            setRotation((float) pose.yaw, (float) pose.pitch);
            setPosition(pose.x, pose.y, pose.z);
            // Vanilla draws the camera entity whenever the camera is detached, also from inside its head.
            if (ui.hidesPlayer()) {
                detached = false;
            }
        }
    }
}
