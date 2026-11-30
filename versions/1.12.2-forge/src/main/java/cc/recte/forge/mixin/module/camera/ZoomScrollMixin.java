package cc.recte.forge.mixin.module.camera;

import cc.recte.module.impl.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Zoom's Scroll Zoom: a wheel movement the zoom takes reads as none, so the hotbar and the spectator menu stay put.
 * LWJGL 2 reports 120 per notch on Windows and other amounts elsewhere; vanilla scrolls one slot per event, and so
 * does this, one notch per event.
 */
@Mixin(Minecraft.class)
public abstract class ZoomScrollMixin {
    @Shadow
    public GuiScreen currentScreen;

    @Redirect(method = "runTickMouse", at = @At(value = "INVOKE", target = "Lorg/lwjgl/input/Mouse;getEventDWheel()I",
            remap = false))
    private int recte$camera$zoomWheel() {
        int wheel = Mouse.getEventDWheel();
        return wheel != 0 && currentScreen == null && Zoom.scroll(Math.signum(wheel)) ? 0 : wheel;
    }
}
