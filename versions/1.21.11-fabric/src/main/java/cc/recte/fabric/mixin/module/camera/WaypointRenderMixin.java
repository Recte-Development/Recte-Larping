package cc.recte.fabric.mixin.module.camera;

import cc.recte.fabric.camera.WaypointGizmos;
import cc.recte.module.impl.Waypoints;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Waypoints adds its markers where the level renderer has the debug renderer add its gizmos, the point Fabric's
 * BEFORE_DEBUG_RENDER event marks, which the reference uses.
 */
@Mixin(LevelRenderer.class)
public abstract class WaypointRenderMixin {
    @Shadow
    private ClientLevel level;

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/debug/DebugRenderer;emitGizmos(Lnet/minecraft/client/renderer/culling/Frustum;DDDF)V"))
    private void recte$camera$renderWaypoints(GraphicsResourceAllocator allocator, DeltaTracker deltaTracker,
                                              boolean renderOutline, Camera camera, Matrix4f modelView,
                                              Matrix4f projection, Matrix4f cullingProjection, GpuBufferSlice fog,
                                              Vector4f fogColor, boolean renderSky, CallbackInfo ci) {
        Waypoints waypoints = Waypoints.active();
        if (waypoints != null) {
            WaypointGizmos.render(waypoints, level, camera, modelView, projection);
        }
    }
}
