package cc.recte.forge.mixin.module.overlay;

import cc.recte.module.impl.overlay.VanillaCrosshair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.ScaledResolution;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Reports the crosshair sprite to the overlay modules, and skips it while CustomCrosshair replaces it. The attack
 * indicator below it and the debug crosshair stay vanilla.
 */
@Mixin(GuiIngame.class)
public abstract class CrosshairMixin {
    @Redirect(method = "renderAttackIndicator", require = 1, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/GuiIngame;drawTexturedModalRect(IIIIII)V"))
    private void recte$overlay$reportCrosshair(GuiIngame gui, int x, int y, int u, int v, int width, int height) {
        // The crosshair glyph is 15 pixels wide in its 16-pixel cell, so its center is 7.5 in.
        int guiScale = new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
        if (VanillaCrosshair.report(x + 7.5f, y + 7.5f, guiScale)) {
            gui.drawTexturedModalRect(x, y, u, v, width, height);
        }
    }
}
