package cc.recte.fabric.mixin;

import cc.recte.Recte;
import cc.recte.fabric.platform.GuiGraphicsRenderer;
import cc.recte.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the Recte loading screen instead of the Mojang logo, progress bar and background, on vanilla's timing:
 * reloads fade in over the current screen for half a second; once loading has finished the layer stays a second,
 * then fades out over the next screen for a second. Unlike vanilla, the screen underneath is drawn for the whole
 * of a reload and from the moment startup loading finishes, because the loading screen does not cover reloads and
 * fades out by itself once loading is done.
 */
@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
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
    @Shadow
    private long fadeInStart;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recte$render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ci.cancel();
        long now = Util.getMillis();
        if (fadeIn && fadeInStart == -1L) {
            fadeInStart = now;
        }
        boolean loaded = fadeOutStart > -1L;
        float fadeOutSeconds = loaded ? (now - fadeOutStart) / 1000.0F : -1.0F;
        float fadeInProgress = fadeInStart > -1L ? (now - fadeInStart) / 500.0F : -1.0F;
        float alpha;
        if (loaded) {
            recte$renderScreenBelow(graphics, 0, 0, partialTick);
            alpha = 1.0F - Mth.clamp(fadeOutSeconds - 1.0F, 0.0F, 1.0F);
        } else if (fadeIn) {
            recte$renderScreenBelow(graphics, mouseX, mouseY, partialTick);
            alpha = Mth.clamp(fadeInProgress, 0.0F, 1.0F);
        } else {
            alpha = 1.0F;
        }
        graphics.nextStratum();

        currentProgress = Mth.clamp(currentProgress * 0.95F + reload.getActualProgress() * 0.05F, 0.0F, 1.0F);
        Platform platform = Recte.platform();
        GuiGraphicsRenderer renderer = new GuiGraphicsRenderer(graphics, alpha);
        // The smoothed progress only creeps toward 1; the loading screen needs exactly 1 to know loading is done.
        Recte.renderLoadingScreen(renderer, platform.fonts(), platform.textures().get("textures/logo.png"),
                graphics.guiWidth(), graphics.guiHeight(), loaded ? 1.0F : currentProgress);
        renderer.flush();
        if (fadeOutSeconds >= 2.0F) {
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
