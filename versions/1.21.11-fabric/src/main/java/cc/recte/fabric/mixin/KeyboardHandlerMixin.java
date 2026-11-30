package cc.recte.fabric.mixin;

import cc.recte.Recte;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    // Where vanilla presses its own keybinds, so a key an F3 combination took, such as B in F3+B, is left out.
    @Inject(method = "keyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V"))
    private void recte$keyPressed(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (action == InputConstants.PRESS && minecraft.screen == null && minecraft.getOverlay() == null) {
            Recte.onKey(event.key(), true);
        }
    }

    @Inject(method = "keyPress", at = @At("HEAD"))
    private void recte$keyReleased(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (action == InputConstants.RELEASE && window == minecraft.getWindow().handle()
                && minecraft.screen == null && minecraft.getOverlay() == null) {
            Recte.onKey(event.key(), false);
        }
    }
}
