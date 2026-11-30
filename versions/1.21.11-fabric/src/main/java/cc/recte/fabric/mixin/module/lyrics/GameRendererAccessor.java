package cc.recte.fabric.mixin.module.lyrics;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The field of view the world is drawn with this frame, sprint and effects included, in degrees. */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Invoker("getFov")
    float recte$lyrics$fov(Camera camera, float partialTick, boolean useFovSetting);
}
