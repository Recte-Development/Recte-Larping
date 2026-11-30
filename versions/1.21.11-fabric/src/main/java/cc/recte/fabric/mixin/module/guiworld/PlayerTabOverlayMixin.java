package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GUI Animation's Player List: the list slides down from above the screen and back up. */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    @Unique
    private boolean recte$guiworld$sliding;

    @Inject(method = "render", at = @At("HEAD"))
    private void recte$guiworld$slide(GuiGraphics graphics, int width, Scoreboard scoreboard,
                                      @Nullable Objective objective, CallbackInfo ci) {
        GuiAnimation animation = GuiAnimation.active();
        recte$guiworld$sliding = animation != null && animation.animatesPlayerList();
        if (recte$guiworld$sliding) {
            float shown = animation.playerListProgress(Minecraft.getInstance().options.keyPlayerList.isDown());
            graphics.pose().pushMatrix();
            graphics.pose().translate(0f, -graphics.guiHeight() * (1f - shown));
        }
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void recte$guiworld$endSlide(GuiGraphics graphics, int width, Scoreboard scoreboard,
                                         @Nullable Objective objective, CallbackInfo ci) {
        if (recte$guiworld$sliding) {
            graphics.pose().popMatrix();
            recte$guiworld$sliding = false;
        }
    }
}
