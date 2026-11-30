package cc.recte.forge.mixin.module.anim;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Vanilla's first-person setup, for drawing Yart's prop in its place. */
@Mixin(ItemRenderer.class)
public interface FirstPersonInvoker {
    @Invoker("rotateArroundXAndY")
    void recte$anim$rotateArroundXAndY(float pitch, float yaw);

    @Invoker("setLightMapFromPlayer")
    void recte$anim$setLightMapFromPlayer(AbstractClientPlayer player);

    @Invoker("rotateWithPlayerRotations")
    void recte$anim$rotateWithPlayerRotations(EntityPlayerSP player, float partialTicks);
}
