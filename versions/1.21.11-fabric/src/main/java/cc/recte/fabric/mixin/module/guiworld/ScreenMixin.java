package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.guiworld.GuiWarps;
import cc.recte.fabric.guiworld.MenuView;
import cc.recte.fabric.guiworld.WarpedScreen;
import cc.recte.module.impl.GuiAnimation;
import cc.recte.module.impl.Ui3d;
import cc.recte.module.impl.guiworld.Homography;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Container screens: GUI Animation grows them in from 86% around the center, leaving the darkened backdrop full
 * size, and 3D UI draws them through its turned-menu homography, with its own backdrop and the subtitles flat
 * beside it. The mouse coordinates the screen gets go through the same transforms backwards.
 */
@Mixin(Screen.class)
public abstract class ScreenMixin implements WarpedScreen {
    @Shadow
    @Final
    protected Minecraft minecraft;
    @Shadow
    public int width;
    @Shadow
    public int height;
    @Unique
    private long recte$guiworld$openedAt;
    @Unique
    private float recte$guiworld$scale = 1f;
    @Unique
    private boolean recte$guiworld$scaling;
    @Unique
    private Homography recte$guiworld$warp;
    /** What the turned screen drew last frame, without its entrance scale; null to use the container's box. */
    @Unique
    private double[] recte$guiworld$drawn;

    @Override
    public Homography recte$guiworld$warp() {
        return recte$guiworld$warp;
    }

    @Override
    public float recte$guiworld$scale() {
        return recte$guiworld$scale;
    }

    @Inject(method = "init(II)V", at = @At("TAIL"))
    private void recte$guiworld$opened(int width, int height, CallbackInfo ci) {
        recte$guiworld$openedAt = System.nanoTime();
        recte$guiworld$scale = 1f;
    }

    @WrapMethod(method = "renderWithTooltipAndSubtitles")
    private void recte$guiworld$draw(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                     Operation<Void> original) {
        Screen screen = (Screen) (Object) this;
        boolean container = screen instanceof AbstractContainerScreen;
        Ui3d ui = Ui3d.active();
        Homography warp = null;
        if (ui != null && container) {
            AbstractContainerScreenAccessor box = (AbstractContainerScreenAccessor) screen;
            double[] own = {box.recte$guiworld$left(), box.recte$guiworld$top(),
                    box.recte$guiworld$left() + box.recte$guiworld$imageWidth(),
                    box.recte$guiworld$top() + box.recte$guiworld$imageHeight()};
            boolean open = MenuView.isViewAvailable() && MenuView.isMenu(ui, screen);
            warp = ui.warp(open, recte$guiworld$drawn, own, width, height);
        }
        recte$guiworld$warp = warp;
        GuiAnimation animation = GuiAnimation.active();
        float scale = container && animation != null && animation.animatesContainers()
                ? animation.containerScale(recte$guiworld$openedAt, System.nanoTime()) : 1f;
        recte$guiworld$scale = scale;
        if (warp == null && scale == 1f) {
            original.call(graphics, mouseX, mouseY, partialTick);
            return;
        }
        int x = mouseX;
        int y = mouseY;
        if (warp != null) {
            minecraft.gui.renderDeferredSubtitles();
            float backdrop = ui.backdropOpacity(true);
            if (backdrop > 0.01f) {
                graphics.fillGradient(0, 0, width, height, Ui3d.backdropTop(backdrop), Ui3d.backdropBottom(backdrop));
            }
            double[] onScreen = warp.inverse(mouseX, mouseY);
            x = (int) Math.floor(onScreen[0]);
            y = (int) Math.floor(onScreen[1]);
            GuiWarps.begin(graphics, warp, true);
        }
        Matrix3x2fStack pose = graphics.pose();
        try {
            if (scale != 1f) {
                pose.pushMatrix();
                pose.translate(width / 2f, height / 2f);
                pose.scale(scale, scale);
                pose.translate(-width / 2f, -height / 2f);
                x = (int) Math.round(GuiAnimation.towardCenter(x, width / 2.0, scale));
                y = (int) Math.round(GuiAnimation.towardCenter(y, height / 2.0, scale));
            }
            recte$guiworld$scaling = scale != 1f;
            original.call(graphics, x, y, partialTick);
        } finally {
            recte$guiworld$scaling = false;
            if (scale != 1f) {
                pose.popMatrix();
            }
            if (warp != null) {
                double[] drawn = GuiWarps.end(graphics);
                if (drawn != null) {
                    recte$guiworld$drawn = unscaled(drawn, scale);
                }
            }
        }
    }

    /** Tooltips come and go, so the menu is fitted to what the screen draws before them. */
    @Inject(method = "renderWithTooltipAndSubtitles", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;renderDeferredElements()V"))
    private void recte$guiworld$stopMeasuring(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                              CallbackInfo ci) {
        GuiWarps.stopMeasuring();
    }

    @Unique
    private double[] unscaled(double[] bounds, float scale) {
        double centerX = width / 2.0;
        double centerY = height / 2.0;
        return new double[]{centerX + (bounds[0] - centerX) / scale, centerY + (bounds[1] - centerY) / scale,
                centerX + (bounds[2] - centerX) / scale, centerY + (bounds[3] - centerY) / scale};
    }

    @Inject(method = "renderBackground", at = @At("HEAD"))
    private void recte$guiworld$unscaleBackdrop(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                                CallbackInfo ci) {
        if (recte$guiworld$scaling) {
            Matrix3x2fStack pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(width / 2f, height / 2f);
            pose.scale(1f / recte$guiworld$scale, 1f / recte$guiworld$scale);
            pose.translate(-width / 2f, -height / 2f);
        }
    }

    @Inject(method = "renderBackground", at = @At("RETURN"))
    private void recte$guiworld$rescale(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                        CallbackInfo ci) {
        if (recte$guiworld$scaling) {
            graphics.pose().popMatrix();
        }
    }

    /** The turned menu brings its own backdrop, drawn flat behind it. */
    @Inject(method = "renderTransparentBackground", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$skipBackdrop(GuiGraphics graphics, CallbackInfo ci) {
        if (recte$guiworld$warp != null) {
            ci.cancel();
        }
    }
}
