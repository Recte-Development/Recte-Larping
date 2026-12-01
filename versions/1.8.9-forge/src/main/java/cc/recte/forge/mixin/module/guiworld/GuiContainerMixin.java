package cc.recte.forge.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GUI Animation's Items: the hovered slot's item grows a little, and shrinks back once the pointer leaves. Vanilla
 * marks the hovered slot only after drawing it, so the hover is tested here with the frame's mouse position.
 */
@Mixin(GuiContainer.class)
public abstract class GuiContainerMixin {
    @Unique
    private int recte$guiworld$mouseX;
    @Unique
    private int recte$guiworld$mouseY;
    @Unique
    private boolean recte$guiworld$slotScaled;

    @Shadow
    private boolean isMouseOverSlot(Slot slot, int mouseX, int mouseY) {
        throw new AssertionError();
    }

    @Inject(method = "drawScreen", at = @At("HEAD"))
    private void recte$guiworld$noteMouse(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        recte$guiworld$mouseX = mouseX;
        recte$guiworld$mouseY = mouseY;
    }

    @Inject(method = "drawSlot", at = @At("HEAD"))
    private void recte$guiworld$growSlot(Slot slot, CallbackInfo ci) {
        GuiAnimation animation = GuiAnimation.active();
        recte$guiworld$slotScaled = animation != null && animation.animatesItems();
        if (!recte$guiworld$slotScaled) {
            return;
        }
        boolean hovered = slot.canBeHovered()
                && isMouseOverSlot(slot, recte$guiworld$mouseX, recte$guiworld$mouseY);
        float scale = animation.slotScale(slot, hovered, System.nanoTime());
        GlStateManager.pushMatrix();
        GlStateManager.translate(slot.xDisplayPosition + 8f, slot.yDisplayPosition + 8f, 0);
        GlStateManager.scale(scale, scale, 1);
        GlStateManager.translate(-slot.xDisplayPosition - 8f, -slot.yDisplayPosition - 8f, 0);
    }

    @Inject(method = "drawSlot", at = @At("RETURN"))
    private void recte$guiworld$endSlot(Slot slot, CallbackInfo ci) {
        if (recte$guiworld$slotScaled) {
            GlStateManager.popMatrix();
            recte$guiworld$slotScaled = false;
        }
    }
}
