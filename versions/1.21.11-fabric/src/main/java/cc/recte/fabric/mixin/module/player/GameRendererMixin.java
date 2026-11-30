package cc.recte.fabric.mixin.module.player;

import cc.recte.module.impl.ViewModel;
import cc.recte.module.impl.player.ChatHandEditor;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    // Ordinal 1 is the field of view the hands are projected with, ordinal 0 the world's.
    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;getFov(Lnet/minecraft/client/Camera;FZ)F",
            ordinal = 1))
    private float recte$player$beginHandBounds(float fov) {
        ChatHandEditor editor = ViewModel.chatEditor();
        if (editor != null) {
            Window window = minecraft.getWindow();
            float yScale = (float) (1 / Math.tan(Math.toRadians(fov) / 2));
            editor.bounds().beginFrame(yScale * window.getHeight() / window.getWidth(), yScale,
                    window.getGuiScaledWidth(), window.getGuiScaledHeight());
        }
        return fov;
    }
}
