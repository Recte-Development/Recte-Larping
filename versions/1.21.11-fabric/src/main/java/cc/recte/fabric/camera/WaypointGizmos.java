package cc.recte.fabric.camera;

import cc.recte.module.impl.Waypoints;
import cc.recte.module.impl.camera.CameraFrame;
import cc.recte.module.impl.camera.WaypointMarkers;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

/**
 * Hands Waypoints the frame's camera while the level renderer collects gizmos, and adds the markers it emits as
 * gizmos drawn on top of everything, as the reference does.
 */
public final class WaypointGizmos implements WaypointMarkers.Sink {
    private static final WaypointGizmos INSTANCE = new WaypointGizmos();

    private final CameraFrame frame = new CameraFrame();
    private final Matrix4f viewProjection = new Matrix4f();

    private WaypointGizmos() {
    }

    /** The model-view holds only the camera's rotation: the level renderer draws relative to the camera. */
    public static void render(Waypoints waypoints, ClientLevel level, Camera camera, Matrix4f modelView,
                              Matrix4f projection) {
        CameraFrame frame = INSTANCE.frame;
        Vec3 eye = camera.position();
        frame.originX = eye.x;
        frame.originY = eye.y;
        frame.originZ = eye.z;
        frame.cameraX = eye.x;
        frame.cameraY = eye.y;
        frame.cameraZ = eye.z;
        Vector3fc forward = camera.forwardVector();
        frame.forwardX = forward.x();
        frame.forwardY = forward.y();
        frame.forwardZ = forward.z();
        INSTANCE.viewProjection.set(projection).mul(modelView).get(frame.viewProjection);
        frame.minY = level.getMinY();
        frame.maxY = level.getMaxY() + 1;
        waypoints.renderWorld(frame, INSTANCE);
    }

    @Override
    public void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width) {
        Gizmos.line(new Vec3(x1, y1, z1), new Vec3(x2, y2, z2), argb, width).setAlwaysOnTop();
    }

    @Override
    public void box(int x, int y, int z, int strokeArgb, float strokeWidth, int fillArgb) {
        Gizmos.cuboid(new AABB(x, y, z, x + 1, y + 1, z + 1), GizmoStyle.strokeAndFill(strokeArgb, strokeWidth, fillArgb))
                .setAlwaysOnTop();
    }
}
