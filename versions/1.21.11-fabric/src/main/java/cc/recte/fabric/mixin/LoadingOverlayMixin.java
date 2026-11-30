package cc.recte.fabric.mixin;

import cc.recte.Recte;
import cc.recte.fabric.platform.GuiGraphicsRenderer;
import cc.recte.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces vanilla's loading overlay as the reference does. At startup it shows the Recte loading screen, which
 * fades itself out over the next screen once loading is done; the overlay goes when that screen draws nothing more.
 * Every later overlay, for resource reloads, shows nothing over the current screen and goes as soon as loading is
 * done, so the game is held up only as long as the reload.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
    /** Set once the startup loading screen has faded out. */
    @Unique
    private static boolean recte$startupShown;

    @Shadow
    @Final
    private Minecraft minecraft;
    @Shadow
    @Final
    private ReloadInstance reload;
    @Shadow
    @Final
    private boolean fadeIn;
    @Shadow
    private float currentProgress;
    @Shadow
    private long fadeOutStart;
    @Unique
    private boolean recte$forReload;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void recte$classify(CallbackInfo ci) {
        // Vanilla fades in every overlay except the startup one and those reloading after a failed load.
        recte$forReload = fadeIn || recte$startupShown;
    }

    @Inject(method = "isReadyToFadeOut", at = @At("HEAD"), cancellable = true)
    private void recte$readyWhenLoaded(CallbackInfoReturnable<Boolean> cir) {
        if (recte$forReload) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void recte$removeWhenLoaded(CallbackInfo ci) {
        if (recte$forReload && fadeOutStart > -1L && minecraft.getOverlay() == (Object) this) {
            minecraft.setOverlay(null);
        }
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recte$render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ci.cancel();
        if (recte$forReload) {
            recte$renderScreenBelow(graphics, mouseX, mouseY, partialTick);
            return;
        }
        boolean loaded = fadeOutStart > -1L;
        if (loaded) {
            // The cursor is kept off the screen, so nothing under the fading loading screen looks hovered.
            recte$renderScreenBelow(graphics, -1, -1, partialTick);
        }
        graphics.nextStratum();

        currentProgress = Mth.clamp(currentProgress * 0.95F + reload.getActualProgress() * 0.05F, 0.0F, 1.0F);
        Platform platform = Recte.platform();
        GuiGraphicsRenderer renderer = new GuiGraphicsRenderer(graphics);
        // The smoothed progress only creeps toward 1; the loading screen needs exactly 1 to know loading is done.
        Recte.renderLoadingScreen(renderer, platform.fonts(), platform.textures().get("textures/logo.png"),
                graphics.guiWidth(), graphics.guiHeight(), loaded ? 1.0F : currentProgress);
        renderer.flush();
        // While fading out the loading screen draws less each frame, and nothing once it is done.
        if (loaded && renderer.isBlank()) {
            recte$startupShown = true;
            minecraft.setOverlay(null);
        }
    }

    @Unique
    private void recte$renderScreenBelow(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (minecraft.screen != null) {
            minecraft.screen.renderWithTooltipAndSubtitles(graphics, mouseX, mouseY, partialTick);
        } else {
            minecraft.gui.renderDeferredSubtitles();
        }
    }
}
