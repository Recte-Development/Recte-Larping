package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.Recte;
import cc.recte.fabric.guiworld.GuiWarps;
import cc.recte.fabric.guiworld.MenuView;
import cc.recte.fabric.platform.GuiGraphicsRenderer;
import cc.recte.module.impl.GuiAnimation;
import cc.recte.module.impl.Ui3d;
import cc.recte.module.impl.WorldMenu;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 3D UI takes or hands back the third person view before the camera is placed; the 3D Click UI's panel is drawn
 * first in the GUI, under the HUD, as the reference draws it.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "updateCamera", at = @At("HEAD"))
    private void recte$guiworld$takeView(DeltaTracker deltaTracker, CallbackInfo ci) {
        int perspective = minecraft.options.getCameraType().ordinal();
        Ui3d ui = Ui3d.active();
        int switchTo = ui == null ? Ui3d.releaseInactive(perspective)
                : ui.updateCamera(MenuView.isViewAvailable(), MenuView.isMenuOpen(ui), perspective);
        if (switchTo != Ui3d.KEEP) {
            minecraft.options.setCameraType(CameraType.values()[switchTo]);
            GuiAnimation animation = GuiAnimation.active();
            if (animation != null) {
                animation.skipPerspectiveEase(switchTo);
            }
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V"))
    private void recte$guiworld$drawPanel(DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci,
                                          @Local GuiGraphics graphics) {
        WorldMenu menu = WorldMenu.active();
        WorldMenu.Frame frame = menu == null ? null : menu.prepare();
        if (frame == null) {
            return;
        }
        GuiWarps.begin(graphics, frame.projection, false);
        try {
            GuiGraphicsRenderer renderer = new GuiGraphicsRenderer(graphics);
            menu.draw(frame, renderer, Recte.platform().fonts(), null,
                    deltaTracker.getGameTimeDeltaPartialTick(false));
            renderer.flush();
        } finally {
            GuiWarps.end(graphics);
        }
    }
}
