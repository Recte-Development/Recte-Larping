package cc.recte.forge.mixin.module.overlay;

import cc.recte.module.impl.overlay.VanillaCrosshair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Reports the crosshair sprite to the overlay modules, and skips it while CustomCrosshair replaces it. */
@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class CrosshairMixin {
    @Redirect(method = "renderCrosshairs(II)V", require = 1, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraftforge/client/GuiIngameForge;drawTexturedModalRect(IIIIII)V"))
    private void recte$overlay$reportCrosshair(GuiIngameForge gui, int x, int y, int u, int v, int width, int height) {
        // The crosshair glyph is 15 pixels wide in its 16-pixel cell, so its center is 7.5 in.
        int guiScale = new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
        if (VanillaCrosshair.report(x + 7.5f, y + 7.5f, guiScale)) {
            gui.drawTexturedModalRect(x, y, u, v, width, height);
        }
    }
}
