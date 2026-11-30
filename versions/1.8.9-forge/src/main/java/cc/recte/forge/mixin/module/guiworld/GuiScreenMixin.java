package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.guiworld.WarpedScreen;
import cc.recte.module.impl.guiworld.Homography;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Container screens drawn grown in or turned aside: the screen remembers how it was drawn so mouse events land on
 * what it shows, and the darkened backdrop stays full size, or makes way for 3D UI's own.
 */
@Mixin(GuiScreen.class)
public abstract class GuiScreenMixin implements WarpedScreen {
    @Shadow
    public Minecraft mc;
    @Shadow
    public int width;
    @Shadow
    public int height;
    @Unique
    private long recte$guiworld$openedAt;
    @Unique
    private float recte$guiworld$scale = 1f;
    @Unique
    private Homography recte$guiworld$warp;
    /** The mouse y of the event being handled, mapped with its x. */
    @Unique
    private int recte$guiworld$mappedY;

    @Override
    public Homography recte$guiworld$warp() {
        return recte$guiworld$warp;
    }

    @Override
    public float recte$guiworld$scale() {
        return recte$guiworld$scale;
    }

    @Override
    public long recte$guiworld$openedAt() {
        return recte$guiworld$openedAt;
    }

    @Override
    public void recte$guiworld$drawnWith(Homography warp, float scale) {
        recte$guiworld$warp = warp;
        recte$guiworld$scale = scale;
    }

    @Inject(method = "setWorldAndResolution", at = @At("TAIL"))
    private void recte$guiworld$opened(Minecraft minecraft, int width, int height, CallbackInfo ci) {
        recte$guiworld$openedAt = System.nanoTime();
        recte$guiworld$scale = 1f;
    }

    @ModifyVariable(method = "handleMouseInput", at = @At(value = "STORE", ordinal = 0), ordinal = 0)
    private int recte$guiworld$mouseX(int x) {
        int y = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        recte$guiworld$mappedY = y;
        if (recte$guiworld$warp == null && recte$guiworld$scale == 1f) {
            return x;
        }
        double[] point = WarpedScreen.toScreen(this, width, height, x, y);
        recte$guiworld$mappedY = (int) Math.floor(point[1]);
        return (int) Math.floor(point[0]);
    }

    @ModifyVariable(method = "handleMouseInput", at = @At(value = "STORE", ordinal = 0), ordinal = 1)
    private int recte$guiworld$mouseY(int y) {
        return recte$guiworld$warp == null && recte$guiworld$scale == 1f ? y : recte$guiworld$mappedY;
    }

    /** The turned menu brings its own backdrop; a growing one keeps vanilla's at full size. */
    @Inject(method = "drawWorldBackground", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$backdrop(int tint, CallbackInfo ci) {
        if (recte$guiworld$warp != null && mc.theWorld != null) {
            ci.cancel();
            return;
        }
        if (recte$guiworld$scale != 1f) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(width / 2f, height / 2f, 0);
            GlStateManager.scale(1f / recte$guiworld$scale, 1f / recte$guiworld$scale, 1);
            GlStateManager.translate(-width / 2f, -height / 2f, 0);
        }
    }

    @Inject(method = "drawWorldBackground", at = @At("RETURN"))
    private void recte$guiworld$endBackdrop(int tint, CallbackInfo ci) {
        if (recte$guiworld$scale != 1f) {
            GlStateManager.popMatrix();
        }
    }
}
