package cc.recte.fabric.mixin.module.misc;

import cc.recte.fabric.misc.ChatRendering;
import cc.recte.module.impl.CustomChat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom Chat: new lines slide and fade in, and the restyled chat's text can be Inter. */
@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$1")
public abstract class ChatLineConsumerMixin {
    @WrapOperation(method = "accept", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z"))
    private boolean recte$misc$drawLine(ChatComponent.ChatGraphicsAccess access, int y, float opacity,
                                        FormattedCharSequence text, Operation<Boolean> original,
                                        @Local(argsOnly = true) GuiMessage.Line line) {
        CustomChat chat = CustomChat.active();
        if (chat == null) {
            return original.call(access, y, opacity, text);
        }
        Minecraft minecraft = Minecraft.getInstance();
        float progress = chat.entryProgress(minecraft.gui.getGuiTicks() - line.addedTime()
                + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        float slide = chat.entrySlide(progress);
        float shown = opacity * chat.entryOpacity(progress);
        if (slide != 0) {
            access.updatePose(pose -> pose.translate(slide, 0));
        }
        try {
            if (chat.drawsInter()) {
                return ChatRendering.drawLine(access, y, shown, text,
                        (partY, partOpacity, part) -> original.call(access, partY, partOpacity, part));
            }
            return original.call(access, y, shown, text);
        } finally {
            if (slide != 0) {
                access.updatePose(pose -> pose.translate(-slide, 0));
            }
        }
    }

    /** The icon of a modified or unsigned message goes after the line's text, which Inter makes narrower. */
    @WrapOperation(method = "accept", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/GuiMessage$Line;getTagIconLeft(Lnet/minecraft/client/gui/Font;)I"))
    private int recte$misc$tagIconLeft(GuiMessage.Line line, Font font, Operation<Integer> original) {
        CustomChat chat = CustomChat.active();
        if (chat == null || !chat.drawsInter()) {
            return original.call(line, font);
        }
        return (int) Math.ceil(ChatRendering.width(line.content())) + 4;
    }
}
