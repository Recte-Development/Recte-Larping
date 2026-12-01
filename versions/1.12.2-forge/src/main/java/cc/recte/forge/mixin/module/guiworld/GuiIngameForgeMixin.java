package cc.recte.forge.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.GuiIngameForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** GUI Animation's Player List: the list keeps drawing while it slides away after its key is let go. */
@Mixin(value = GuiIngameForge.class, remap = false)
public abstract class GuiIngameForgeMixin {
    @Redirect(method = "renderPlayerList(II)V", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/settings/KeyBinding;isKeyDown()Z"))
    private boolean recte$guiworld$keepSliding(KeyBinding key) {
        boolean down = key.isKeyDown();
        GuiAnimation animation = GuiAnimation.active();
        if (animation == null || !animation.animatesPlayerList()) {
            return down;
        }
        return down || animation.playerListProgress(down) > 0.001f;
    }
}
