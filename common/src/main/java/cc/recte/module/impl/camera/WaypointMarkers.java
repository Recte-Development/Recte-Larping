package cc.recte.module.impl.camera;

import cc.recte.theme.Colors;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Picks the waypoints a frame shows and emits their world markers: a beam from the bottom of the world to the top,
 * a box around the block while it is near, and an optional tracer from the eye. Markers fade out as the camera
 * reaches them. Points past {@link Coordinates#MAX_SCALE_DISTANCE} move toward the eye along their line of sight,
 * so they stay inside the far plane and look the same.
 */
public final class WaypointMarkers {
    public static final int MAX_SHOWN = 64;
    private static final double BOX_DISTANCE = 64;
    private static final float BEAM_WIDTH = 2.5f;
    private static final float STROKE_WIDTH = 1.5f;
    private static final double MARKER_ALPHA = 0.85;
    private static final double BOX_FILL_ALPHA = 0.12;
    private static final double TRACER_ALPHA = 0.7;
    /** Tracers start this far ahead of the eye, a point that projects onto the center of the screen. */
    private static final double TRACER_START = 0.5;

    private WaypointMarkers() {
    }

    /** What a version draws markers with: over the world, ignoring depth; widths in framebuffer pixels. */
    public interface Sink {
        void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width);

        /** Outlines the block's edges and fills its faces. */
        void box(int x, int y, int z, int strokeArgb, float strokeWidth, int fillArgb);
    }

    /** The shown waypoints of the dimension, nearest to the eye first, at most {@link #MAX_SHOWN}. */
    public static List<Waypoint> inView(List<Waypoint> waypoints, String dimension, CameraFrame frame) {
        List<Waypoint> shown = new ArrayList<Waypoint>();
        for (Waypoint waypoint : waypoints) {
            if (waypoint.visible() && waypoint.dimension().equals(dimension)) {
                shown.add(waypoint);
            }
        }
        shown.sort(Comparator.comparingDouble(
                waypoint -> frame.distance(waypoint.x() + 0.5, waypoint.y() + 0.5, waypoint.z() + 0.5)));
        return shown.size() > MAX_SHOWN ? shown.subList(0, MAX_SHOWN) : shown;
    }

    public static void emit(List<Waypoint> shown, CameraFrame frame, boolean beams, boolean tracers, Sink sink) {
        double startX = frame.cameraX + frame.forwardX * TRACER_START;
        double startY = frame.cameraY + frame.forwardY * TRACER_START;
        double startZ = frame.cameraZ + frame.forwardZ * TRACER_START;
        for (Waypoint waypoint : shown) {
            double centerX = waypoint.x() + 0.5;
            double centerY = waypoint.y() + 0.5;
            double centerZ = waypoint.z() + 0.5;
            double distance = frame.distance(centerX, centerY, centerZ);
            int color = Colors.withAlpha(waypoint.color(), Math.max(0, Math.min(1, (distance - 1) / 6)) * MARKER_ALPHA);
            if (beams) {
                double scale = Coordinates.distanceScale(Math.hypot(centerX - frame.cameraX, centerZ - frame.cameraZ));
                double beamX = Coordinates.lerp(frame.cameraX, centerX, scale);
                double beamZ = Coordinates.lerp(frame.cameraZ, centerZ, scale);
                sink.line(beamX, Coordinates.lerp(frame.cameraY, frame.minY, scale), beamZ,
                        beamX, Coordinates.lerp(frame.cameraY, frame.maxY, scale), beamZ, color, BEAM_WIDTH);
                if (distance <= BOX_DISTANCE) {
                    sink.box(waypoint.x(), waypoint.y(), waypoint.z(), color, STROKE_WIDTH,
                            Colors.withAlpha(waypoint.color(), BOX_FILL_ALPHA));
                }
            }
            if (tracers) {
                double scale = Coordinates.distanceScale(distance);
                sink.line(startX, startY, startZ, Coordinates.lerp(frame.cameraX, centerX, scale),
                        Coordinates.lerp(frame.cameraY, centerY, scale), Coordinates.lerp(frame.cameraZ, centerZ, scale),
                        Colors.withAlpha(waypoint.color(), TRACER_ALPHA), STROKE_WIDTH);
            }
        }
    }
}
