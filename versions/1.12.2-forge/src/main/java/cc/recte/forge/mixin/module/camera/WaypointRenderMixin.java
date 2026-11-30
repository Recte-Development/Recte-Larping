package cc.recte.forge.mixin.module.camera;

import cc.recte.forge.camera.WaypointRenderer;
import cc.recte.module.impl.Waypoints;
import net.minecraft.client.renderer.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class WaypointRenderMixin {
    /** Where Forge posts RenderWorldLastEvent: the world and translucent blocks are drawn, the hand is not. */
    @Inject(method = "renderWorldPass", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraftforge/client/ForgeHooksClient;dispatchRenderLast(Lnet/minecraft/client/renderer/RenderGlobal;F)V"))
    private void recte$camera$renderWaypoints(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        Waypoints waypoints = Waypoints.active();
        if (waypoints != null) {
            WaypointRenderer.render(waypoints);
        }
    }
}
