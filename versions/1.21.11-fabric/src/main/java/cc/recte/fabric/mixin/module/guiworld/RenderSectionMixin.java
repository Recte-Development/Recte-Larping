package cc.recte.fabric.mixin.module.guiworld;

import cc.recte.module.impl.GuiAnimation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * GUI Animation with Native Chunks off: a newly uploaded chunk section fades in over Duration along the chosen
 * curve, instead of vanilla's linear fade over its own fade-in option.
 */
@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection")
public abstract class RenderSectionMixin {
    @Shadow
    private long uploadedTime;

    @ModifyReturnValue(method = "getVisibility", at = @At("RETURN"))
    private float recte$guiworld$fadeIn(float visibility, long now) {
        GuiAnimation animation = GuiAnimation.active();
        return animation != null && animation.animatesChunks() ? animation.chunkVisibility(now - uploadedTime)
                : visibility;
    }
}
