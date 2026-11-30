package cc.recte.fabric.mixin.module.overlay;

import cc.recte.module.impl.overlay.VanillaCrosshair;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Reports the crosshair sprite to the overlay modules, and skips it while CustomCrosshair replaces it. The attack
 * indicator below it and the debug crosshair stay vanilla.
 */
@Mixin(Gui.class)
public abstract class CrosshairMixin {
    @WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private boolean recte$overlay$reportCrosshair(GuiGraphics graphics, RenderPipeline pipeline, Identifier sprite,
                                          int x, int y, int width, int height) {
        return VanillaCrosshair.report(x + width / 2f, y + height / 2f, Minecraft.getInstance().getWindow().getGuiScale());
    }
}
