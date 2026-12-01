package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** GUI Animation's Chat Messages: new lines slide in from the left and fade up while the chat is closed. */
@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$1")
public abstract class ChatLineMixin {
    @WrapOperation(method = "accept", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent$ChatGraphicsAccess;handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z"))
    private boolean recte$guiworld$easeIn(ChatComponent.ChatGraphicsAccess access, int y, float opacity,
                                          FormattedCharSequence text, Operation<Boolean> original,
                                          @Local(argsOnly = true) GuiMessage.Line line) {
        GuiAnimation animation = GuiAnimation.active();
        Minecraft minecraft = Minecraft.getInstance();
        if (animation == null || !animation.animatesChat() || minecraft.screen instanceof ChatScreen) {
            return original.call(access, y, opacity, text);
        }
        float entry = GuiAnimation.chatEntry(minecraft.gui.getGuiTicks() - line.addedTime()
                + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        float slide = GuiAnimation.chatSlide(entry);
        access.updatePose(pose -> pose.translate(slide, 0));
        try {
            return original.call(access, y, opacity * entry, text);
        } finally {
            access.updatePose(pose -> pose.translate(-slide, 0));
        }
    }
}
