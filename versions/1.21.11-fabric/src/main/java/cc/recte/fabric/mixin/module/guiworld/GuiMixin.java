package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.fabric.guiworld.MenuView;
import cc.recte.module.impl.GuiAnimation;
import cc.recte.module.impl.Ui3d;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D UI's Show HUD off hides the HUD behind a 3D menu; GUI Animation keeps the player list up as it slides away. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void recte$guiworld$hideHud(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        Ui3d ui = Ui3d.active();
        if (ui != null && ui.hidesHud(MenuView.isMenuOpen(ui))) {
            ci.cancel();
        }
    }

    @ModifyExpressionValue(method = "renderTabList",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
    private boolean recte$guiworld$keepSliding(boolean down) {
        GuiAnimation animation = GuiAnimation.active();
        if (animation == null || !animation.animatesPlayerList()) {
            return down;
        }
        return down || animation.playerListProgress(down) > 0.001f;
    }
}
