package cc.recte.fabric.mixin.module.camera;

import cc.recte.module.impl.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Zoom's Reduce Sensitivity on the mouse turn, and Scroll Zoom on the wheel. */
@Mixin(MouseHandler.class)
public abstract class ZoomMouseMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @ModifyArgs(method = "turnPlayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void recte$camera$zoomTurn(Args args) {
        double scale = Zoom.sensitivity();
        args.set(0, (Double) args.get(0) * scale);
        args.set(1, (Double) args.get(1) * scale);
    }

    /** A wheel movement the zoom takes skips vanilla's handling, so the hotbar and spectator menu stay put. */
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void recte$camera$zoomWheel(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (window != minecraft.getWindow().handle() || yOffset == 0 || minecraft.screen != null
                || minecraft.getOverlay() != null) {
            return;
        }
        double notches = (minecraft.options.discreteMouseScroll().get() ? Math.signum(yOffset) : yOffset)
                * minecraft.options.mouseWheelSensitivity().get();
        if (Zoom.scroll(notches)) {
            ci.cancel();
        }
    }
}
