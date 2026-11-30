package cc.recte.fabric.mixin;

import cc.recte.Recte;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "onButton", at = @At("HEAD"))
    private void recte$onButton(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (window == minecraft.getWindow().handle() && minecraft.screen == null && minecraft.getOverlay() == null) {
            Recte.onMouseButton(button.button(), action == InputConstants.PRESS);
        }
    }
}
