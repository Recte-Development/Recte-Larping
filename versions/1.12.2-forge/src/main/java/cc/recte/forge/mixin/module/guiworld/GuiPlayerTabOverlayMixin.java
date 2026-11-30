package cc.recte.forge.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GUI Animation's Player List: the list slides down from above the screen and back up. */
@Mixin(GuiPlayerTabOverlay.class)
public abstract class GuiPlayerTabOverlayMixin {
    @Unique
    private boolean recte$guiworld$sliding;

    @Inject(method = "renderPlayerlist", at = @At("HEAD"))
    private void recte$guiworld$slide(int width, Scoreboard scoreboard, ScoreObjective objective, CallbackInfo ci) {
        GuiAnimation animation = GuiAnimation.active();
        recte$guiworld$sliding = animation != null && animation.animatesPlayerList();
        if (recte$guiworld$sliding) {
            Minecraft minecraft = Minecraft.getMinecraft();
            float shown = animation.playerListProgress(minecraft.gameSettings.keyBindPlayerList.isKeyDown());
            GlStateManager.pushMatrix();
            GlStateManager.translate(0, -new ScaledResolution(minecraft).getScaledHeight() * (1f - shown), 0);
        }
    }

    @Inject(method = "renderPlayerlist", at = @At("RETURN"))
    private void recte$guiworld$endSlide(int width, Scoreboard scoreboard, ScoreObjective objective,
                                         CallbackInfo ci) {
        if (recte$guiworld$sliding) {
            GlStateManager.popMatrix();
            recte$guiworld$sliding = false;
        }
    }
}
