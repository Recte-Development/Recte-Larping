package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.guiworld.WarpedScreen;
import cc.recte.module.impl.WorldMenu;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * The pointer through GUI Animation's entrance scale and 3D UI's turned menu, so clicks land on what they show;
 * and in the world, the 3D Click UI takes clicks and scrolling aimed at its panel. Its priority puts the panel
 * ahead of Recte's own mouse hook, so a click the panel takes toggles no module bound to that button.
 */
@Mixin(value = MouseHandler.class, priority = 900)
public abstract class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Unique
    private boolean recte$guiworld$inWorld(long window) {
        return window == minecraft.getWindow().handle() && minecraft.screen == null && minecraft.getOverlay() == null;
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$panelButton(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        WorldMenu menu = WorldMenu.active();
        if (menu != null && recte$guiworld$inWorld(window)
                && menu.mouseButton(button.button(), action == InputConstants.PRESS)) {
            ci.cancel();
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$panelScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        WorldMenu menu = WorldMenu.active();
        if (menu == null || vertical == 0 || !recte$guiworld$inWorld(window)) {
            return;
        }
        double notches = minecraft.options.discreteMouseScroll().get() ? Math.signum(vertical) : vertical;
        if (menu.scroll(notches * minecraft.options.mouseWheelSensitivity().get())) {
            ci.cancel();
        }
    }

    @Unique
    private double[] recte$guiworld$onScreen(double x, double y) {
        Screen screen = minecraft.screen;
        return screen == null ? new double[]{x, y} : WarpedScreen.toScreen(screen, screen.width, screen.height, x, y);
    }

    @Unique
    private MouseButtonEvent recte$guiworld$onScreen(MouseButtonEvent event) {
        double[] point = recte$guiworld$onScreen(event.x(), event.y());
        return new MouseButtonEvent(point[0], point[1], event.buttonInfo());
    }

    @ModifyArgs(method = "onButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"))
    private void recte$guiworld$click(Args args) {
        args.set(0, recte$guiworld$onScreen((MouseButtonEvent) args.get(0)));
    }

    @ModifyArgs(method = "onButton", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
    private void recte$guiworld$release(Args args) {
        args.set(0, recte$guiworld$onScreen((MouseButtonEvent) args.get(0)));
    }

    @ModifyArgs(method = "handleAccumulatedMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseDragged(Lnet/minecraft/client/input/MouseButtonEvent;DD)Z"))
    private void recte$guiworld$drag(Args args) {
        MouseButtonEvent event = args.get(0);
        double dx = args.get(1);
        double dy = args.get(2);
        double[] from = recte$guiworld$onScreen(event.x() - dx, event.y() - dy);
        double[] to = recte$guiworld$onScreen(event.x(), event.y());
        args.set(0, new MouseButtonEvent(to[0], to[1], event.buttonInfo()));
        args.set(1, to[0] - from[0]);
        args.set(2, to[1] - from[1]);
    }

    @ModifyArgs(method = "handleAccumulatedMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseMoved(DD)V"))
    private void recte$guiworld$move(Args args) {
        double[] point = recte$guiworld$onScreen(args.<Double>get(0), args.<Double>get(1));
        args.set(0, point[0]);
        args.set(1, point[1]);
    }

    @ModifyArgs(method = "onScroll", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;mouseScrolled(DDDD)Z"))
    private void recte$guiworld$scroll(Args args) {
        double[] point = recte$guiworld$onScreen(args.<Double>get(0), args.<Double>get(1));
        args.set(0, point[0]);
        args.set(1, point[1]);
    }
}
