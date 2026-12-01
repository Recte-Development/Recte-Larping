package cc.recte.forge.mixin.module.guiworld;

import cc.recte.forge.mixin.module.misc.MinecraftTimerAccessor;
import cc.recte.module.impl.GuiAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiNewChat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GUI Animation's Chat Messages: new lines slide in from the left and fade up while the chat is closed. Its
 * priority applies it before Custom Chat, which replaces the same text call: these changes reach Custom Chat's.
 */
@Mixin(value = GuiNewChat.class, priority = 900)
public abstract class GuiNewChatMixin {
    @Shadow
    @Final
    private Minecraft mc;
    @Unique
    private int recte$guiworld$tick;
    /** How far the line being drawn has eased in, or 1 while lines draw as vanilla's. */
    @Unique
    private float recte$guiworld$entry = 1f;

    @Inject(method = "drawChat", at = @At("HEAD"))
    private void recte$guiworld$noteTick(int updateCounter, CallbackInfo ci) {
        recte$guiworld$tick = updateCounter;
        recte$guiworld$entry = 1f;
    }

    @Redirect(method = "drawChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/ChatLine;getUpdatedCounter()I"))
    private int recte$guiworld$noteLine(ChatLine line) {
        int arrived = line.getUpdatedCounter();
        GuiAnimation animation = GuiAnimation.active();
        if (animation == null || !animation.animatesChat() || mc.currentScreen instanceof GuiChat) {
            recte$guiworld$entry = 1f;
        } else {
            float partialTicks = ((MinecraftTimerAccessor) mc).recte$misc$timer().renderPartialTicks;
            recte$guiworld$entry = GuiAnimation.chatEntry(recte$guiworld$tick - arrived + partialTicks);
        }
        return arrived;
    }

    @ModifyArg(method = "drawChat", index = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"))
    private float recte$guiworld$slide(float x) {
        return x + GuiAnimation.chatSlide(recte$guiworld$entry);
    }

    /** Alpha under 4 would draw opaque, as the font renderer reads it, so a faded line stops just above. */
    @ModifyArg(method = "drawChat", index = 3, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/FontRenderer;drawStringWithShadow(Ljava/lang/String;FFI)I"))
    private int recte$guiworld$fade(int color) {
        if (recte$guiworld$entry >= 1f) {
            return color;
        }
        int alpha = Math.max(4, Math.round((color >>> 24) * recte$guiworld$entry));
        return alpha << 24 | color & 0xFFFFFF;
    }
}
