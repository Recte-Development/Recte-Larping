package cc.recte.forge.mixin.module.anim;

import cc.recte.forge.anim.LimbPart;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ModelRenderer.class)
public abstract class ModelRendererMixin implements LimbPart {
    @Shadow
    private int textureOffsetX;
    @Shadow
    private int textureOffsetY;
    @Unique
    private boolean recte$skipsBox;

    @Override
    public int recte$textureU() {
        return textureOffsetX;
    }

    @Override
    public int recte$textureV() {
        return textureOffsetY;
    }

    @Override
    public void recte$skipBox(boolean skip) {
        recte$skipsBox = skip;
    }

    /** The compiled box; children draw after it either way. */
    @Redirect(method = "render(F)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;callList(I)V"))
    private void recte$drawBox(int list) {
        if (!recte$skipsBox) {
            GlStateManager.callList(list);
        }
    }
}
