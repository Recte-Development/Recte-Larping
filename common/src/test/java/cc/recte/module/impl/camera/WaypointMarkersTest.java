package cc.recte.module.impl.camera;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaypointMarkersTest {
    private static final String OVERWORLD = "minecraft:overworld";

    @Test
    void onlyShownWaypointsOfTheDimensionAreInViewNearestFirst() {
        Waypoint far = waypoint("far", 50, 70, 0, 0xFF0000FF);
        Waypoint near = waypoint("near", 5, 70, 0, 0xFF0000FF);
        Waypoint hidden = waypoint("hidden", 1, 70, 0, 0xFF0000FF).withVisible(false);
        Waypoint nether = new Waypoint("nether", "nether", 2, 70, 0, "minecraft:the_nether", 0, true);

        List<Waypoint> inView = WaypointMarkers.inView(Arrays.asList(far, hidden, near, nether), OVERWORLD, frame());

        assertEquals(Arrays.asList(near, far), inView);
    }

    @Test
    void atMostSixtyFourWaypointsAreInView() {
        List<Waypoint> many = new ArrayList<Waypoint>();
        for (int i = 70; i > 0; i--) {
            many.add(waypoint("w" + i, i, 70, 0, 0));
        }

        List<Waypoint> inView = WaypointMarkers.inView(many, OVERWORLD, frame());

        assertEquals(64, inView.size());
        assertEquals("w1", inView.get(0).name());
        assertEquals("w64", inView.get(63).name());
    }

    @Test
    void aNearWaypointGetsAFullHeightBeamAndABox() {
        Recorder sink = new Recorder();
        WaypointMarkers.emit(Collections.singletonList(waypoint("a", 10, 70, 0, 0xFF7CC4FF)), frame(), true,
                false, sink);

        assertEquals(Arrays.asList(
                "line 10.50 -64.00 0.50 to 10.50 320.00 0.50 D87CC4FF 2.5",
                "box 10 70 0 D87CC4FF 1.5 1E7CC4FF"), sink.calls);
    }

    @Test
    void aFarBeamIsDrawnAtSixtyFourBlocksAlongTheSameLineOfSight() {
        Recorder sink = new Recorder();
        WaypointMarkers.emit(Collections.singletonList(waypoint("a", 128, 70, 0, 0xFFFFFFFF)), frame(), true,
                false, sink);

        assertEquals(Collections.singletonList("line 64.50 3.25 0.50 to 64.50 195.25 0.50 D8FFFFFF 2.5"),
                sink.calls);
    }

    @Test
    void tracersRunFromJustAheadOfTheEye() {
        Recorder sink = new Recorder();
        WaypointMarkers.emit(Arrays.asList(waypoint("near", 0, 70, -10, 0xFF102030),
                waypoint("far", 0, 70, -200, 0xFF102030)), frame(), false, true, sink);

        assertEquals(Arrays.asList(
                "line 0.50 70.50 0.00 to 0.50 70.50 -9.50 B2102030 1.5",
                "line 0.50 70.50 0.00 to 0.50 70.50 -63.50 B2102030 1.5"), sink.calls);
    }

    @Test
    void markersFadeOutWithinSevenBlocks() {
        Recorder sink = new Recorder();
        WaypointMarkers.emit(Arrays.asList(waypoint("here", 0, 70, 0, 0xFFFFFFFF),
                waypoint("close", 4, 70, 0, 0xFFFFFFFF)), frame(), true, false, sink);

        assertEquals("box 0 70 0 00FFFFFF 1.5 1EFFFFFF", sink.calls.get(1));
        assertEquals("box 4 70 0 6CFFFFFF 1.5 1EFFFFFF", sink.calls.get(3));
    }

    /** The eye at the middle of block 0 70 0, looking north, in a world from y -64 to 320. */
    private static CameraFrame frame() {
        CameraFrame frame = new CameraFrame();
        frame.cameraX = 0.5;
        frame.cameraY = 70.5;
        frame.cameraZ = 0.5;
        frame.forwardZ = -1;
        frame.minY = -64;
        frame.maxY = 320;
        return frame;
    }

    private static Waypoint waypoint(String name, int x, int y, int z, int color) {
        return new Waypoint(name, name, x, y, z, OVERWORLD, color, true);
    }

    private static final class Recorder implements WaypointMarkers.Sink {
        final List<String> calls = new ArrayList<String>();

        @Override
        public void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width) {
            calls.add(String.format(Locale.ROOT, "line %.2f %.2f %.2f to %.2f %.2f %.2f %08X %.1f", x1, y1, z1, x2,
                    y2, z2, argb, width));
        }

        @Override
        public void box(int x, int y, int z, int strokeArgb, float strokeWidth, int fillArgb) {
            calls.add(String.format(Locale.ROOT, "box %d %d %d %08X %.1f %08X", x, y, z, strokeArgb, strokeWidth,
                    fillArgb));
        }
    }
}
