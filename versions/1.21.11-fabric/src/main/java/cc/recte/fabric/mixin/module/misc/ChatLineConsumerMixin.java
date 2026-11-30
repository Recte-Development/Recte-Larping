package cc.recte.fabric.mixin.module.misc;

import cc.recte.module.impl.CustomChat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Custom Chat: new lines slide and fade in. */
@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$1")
public abstract class ChatLineConsumerMixin {
    @WrapOperation(method = "accept", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z"))
    private boolean recte$misc$animateEntry(ChatComponent.ChatGraphicsAccess access, int y, float opacity,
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
        if (slide == 0) {
            return original.call(access, y, shown, text);
        }
        access.updatePose(pose -> pose.translate(slide, 0));
        try {
            return original.call(access, y, shown, text);
        } finally {
            access.updatePose(pose -> pose.translate(-slide, 0));
        }
    }
}
