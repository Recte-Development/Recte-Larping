package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import cc.recte.module.impl.guiworld.TextFade;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GUI Animation's Chat Messages, for typed chat: characters typed into the chat box rise into place and fade up.
 * While any is still moving, the text is drawn a character at a time inside the box.
 */
@Mixin(EditBox.class)
public abstract class EditBoxMixin {
    @Shadow
    private String value;
    @Shadow
    private int textX;
    @Unique
    private final TextFade recte$guiworld$fade = new TextFade();
    /** Where in the value the text being drawn starts. */
    @Unique
    private int recte$guiworld$drawnFrom;

    @Shadow
    public abstract int getInnerWidth();

    @Inject(method = "renderWidget", at = @At("HEAD"))
    private void recte$guiworld$noteTyping(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                           CallbackInfo ci) {
        GuiAnimation animation = GuiAnimation.active();
        boolean animate = animation != null && animation.animatesChat()
                && Minecraft.getInstance().screen instanceof ChatScreen;
        recte$guiworld$fade.update(value, System.nanoTime(), animate);
    }

    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/EditBox;applyFormat(Ljava/lang/String;I)Lnet/minecraft/util/FormattedCharSequence;"))
    private FormattedCharSequence recte$guiworld$noteStart(EditBox box, String text, int start,
                                                           Operation<FormattedCharSequence> original) {
        recte$guiworld$drawnFrom = start;
        return original.call(box, text, start);
    }

    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V"))
    private void recte$guiworld$easeText(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y,
                                         int color, boolean shadow, Operation<Void> original) {
        TextFade fade = recte$guiworld$fade;
        if (!fade.isAnimating()) {
            original.call(graphics, font, text, x, y, color, shadow);
            return;
        }
        EditBox box = (EditBox) (Object) this;
        int[] index = {recte$guiworld$drawnFrom};
        float[] pen = {0f};
        Matrix3x2fStack pose = graphics.pose();
        graphics.enableScissor(textX, box.getY(), textX + getInnerWidth(), box.getY() + box.getHeight());
        try {
            text.accept((position, style, codePoint) -> {
                int at = index[0];
                index[0] += Character.charCount(codePoint);
                FormattedCharSequence character = FormattedCharSequence.codepoint(codePoint, style);
                pose.pushMatrix();
                pose.translate(pen[0], (float) fade.offset(at));
                try {
                    original.call(graphics, font, character, x, y, fade.fade(color, at), shadow);
                } finally {
                    pose.popMatrix();
                }
                pen[0] += font.width(character);
                return true;
            });
        } finally {
            graphics.disableScissor();
        }
    }
}
