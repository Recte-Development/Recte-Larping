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

    @Inject(method = "keyPress", at = @At("HEAD"))
    private void recte$keyPress(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (window == minecraft.getWindow().handle() && action != InputConstants.REPEAT
                && minecraft.screen == null && minecraft.getOverlay() == null) {
            Recte.onKey(event.key(), action == InputConstants.PRESS);
        }
    }
}
