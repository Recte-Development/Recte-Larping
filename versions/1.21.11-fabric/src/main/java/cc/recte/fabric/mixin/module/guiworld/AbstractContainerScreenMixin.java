package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** GUI Animation's Items: the hovered slot's item grows a little, and shrinks back once the pointer leaves. */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
    @Shadow
    protected @Nullable Slot hoveredSlot;
    @Unique
    private boolean recte$guiworld$slotScaled;

    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void recte$guiworld$growSlot(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        GuiAnimation animation = GuiAnimation.active();
        recte$guiworld$slotScaled = animation != null && animation.animatesItems();
        if (!recte$guiworld$slotScaled) {
            return;
        }
        float scale = animation.slotScale(slot, slot == hoveredSlot && slot.isActive(), System.nanoTime());
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(slot.x + 8f, slot.y + 8f);
        pose.scale(scale, scale);
        pose.translate(-slot.x - 8f, -slot.y - 8f);
    }

    @Inject(method = "renderSlot", at = @At("RETURN"))
    private void recte$guiworld$endSlot(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        if (recte$guiworld$slotScaled) {
            graphics.pose().popMatrix();
            recte$guiworld$slotScaled = false;
        }
    }
}
