package cc.recte.module.impl.effect;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MeshTest {
    private static final float EPSILON = 1e-5f;

    private final EffectFrame frame = new EffectFrame();
    private final Mesh mesh = new Mesh();

    @BeforeEach
    void lookDownNegativeZ() {
        frame.rightX = 1f;
        frame.upY = 1f;
        frame.cameraZ = 10;
        mesh.begin(frame);
    }

    @Test
    void spriteFacesTheCameraAroundItsCenter() {
        mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.GLOW, 1, 2, 3, 1f, 0f, 0xFFFFFFFF);

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ADDITIVE);
        assertEquals(4, buffer.vertexCount());
        assertVertex(buffer, 0, 0, 1, 3);
        assertVertex(buffer, 1, 2, 1, 3);
        assertVertex(buffer, 2, 2, 3, 3);
        assertVertex(buffer, 3, 0, 3, 3);
        assertEquals(Sprite.GLOW.u0, buffer.u(0), EPSILON);
        assertEquals(Sprite.GLOW.v1, buffer.v(0), EPSILON);
        assertEquals(Sprite.GLOW.v0, buffer.v(3), EPSILON);
    }

    @Test
    void positiveRotationTurnsTheSpriteCounterClockwise() {
        mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.GLOW, 0, 0, 0, 1f, (float) (Math.PI / 2), 0xFFFFFFFF);

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ADDITIVE);
        // The texture's top edge (v0) now faces the screen's left.
        assertVertex(buffer, 2, -1, 1, 0);
        assertVertex(buffer, 3, -1, -1, 0);
    }

    @Test
    void stretchLengthensTheSpriteAlongItsOwnXAxis() {
        mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.SPARK, 0, 0, 0, 1f, 0f, 3f, 0xFFFFFFFF);

        assertVertex(mesh.buffer(Mesh.Layer.ADDITIVE), 1, 3, -1, 0);
    }

    @Test
    void screenAngleMeasuresFromTheScreensRight() {
        assertEquals(Math.PI / 2, mesh.screenAngle(0f, 2f, 0f), EPSILON);
        assertEquals(0f, mesh.screenAngle(1f, 0f, -5f), EPSILON);
    }

    @Test
    void storesCoordinatesRelativeToTheFrameOrigin() {
        frame.originX = 100;
        frame.originY = 64;
        frame.originZ = -50;
        mesh.begin(frame);

        mesh.plane(Mesh.Layer.ALPHA, Sprite.DISC, 101, 65, -49, 0f, 0f, 0f, 0f, 0f, 0f, 0xFF000000);

        assertVertex(mesh.buffer(Mesh.Layer.ALPHA), 0, 1, 1, 1);
    }

    @Test
    void skipsFullyTransparentGeometry() {
        mesh.sprite(Mesh.Layer.ADDITIVE, Sprite.GLOW, 0, 0, 0, 1f, 0f, 0x00FFFFFF);
        mesh.line(Mesh.Layer.ADDITIVE, Sprite.BAND, 0, 0, 0, 1, 0, 0, 0.1f, 0.1f, 0x00FFFFFF, 0x00FFFFFF);

        assertEquals(0, mesh.buffer(Mesh.Layer.ADDITIVE).vertexCount());
    }

    @Test
    void lineWidensPerpendicularToItsDirectionAndTheView() {
        mesh.line(Mesh.Layer.ALPHA, Sprite.BAND, 0, 0, 0, 2, 0, 0, 0.5f, 0.1f, 0xFFFFFFFF, 0x80FFFFFF);

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ALPHA);
        assertEquals(4, buffer.vertexCount());
        assertVertex(buffer, 0, 0, 0.25f, 0);
        assertVertex(buffer, 1, 2, 0.05f, 0);
        assertVertex(buffer, 2, 2, -0.05f, 0);
        assertVertex(buffer, 3, 0, -0.25f, 0);
        assertEquals(0x80FFFFFF, buffer.color(1));
    }

    @Test
    void lineAimedAtTheCameraFallsBackToTheScreenAxis() {
        mesh.line(Mesh.Layer.ALPHA, Sprite.BAND, 0, 0, 0, 0, 0, 1, 1f, 1f, 0xFFFFFFFF, 0xFFFFFFFF);

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ALPHA);
        assertVertex(buffer, 0, -0.5f, 0, 0);
        assertVertex(buffer, 3, 0.5f, 0, 0);
    }

    @Test
    void ribbonJoinsSegmentsAtSharedEdges() {
        mesh.ribbonPoint(0, 0, 0, 0.2f, 0xFFFFFFFF);
        mesh.ribbonPoint(1, 0, 0, 0.2f, 0xFFFFFFFF);
        mesh.ribbonPoint(2, 0, 0, 0.4f, 0xFFFFFFFF);
        mesh.ribbonEnd(Mesh.Layer.ADDITIVE, Sprite.BAND);

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ADDITIVE);
        assertEquals(8, buffer.vertexCount());
        assertVertex(buffer, 1, 1, 0.1f, 0);
        assertVertex(buffer, 4, 1, 0.1f, 0);
        assertVertex(buffer, 6, 2, -0.2f, 0);
        assertEquals(Sprite.BAND.u1, buffer.u(6), EPSILON);
    }

    @Test
    void ribbonLayersReuseThePointsWithScaledWidthAlphaAndWhite() {
        mesh.ribbonPoint(0, 0, 0, 0.2f, 0xFF102030);
        mesh.ribbonPoint(1, 0, 0, 0.2f, 0xFF102030);
        mesh.ribbonDraw(Mesh.Layer.ADDITIVE, Sprite.WHITE, 2f, 0.5f, 1f);
        mesh.ribbonDraw(Mesh.Layer.ALPHA, Sprite.WHITE, 1f, 1f, 0f);
        mesh.ribbonClear();
        mesh.ribbonEnd(Mesh.Layer.ALPHA, Sprite.WHITE);

        Mesh.Buffer wide = mesh.buffer(Mesh.Layer.ADDITIVE);
        assertVertex(wide, 1, 1, 0.2f, 0);
        assertEquals(0x7FFFFFFF, wide.color(1));
        assertEquals(4, mesh.buffer(Mesh.Layer.ALPHA).vertexCount());
        assertEquals(0xFF102030, mesh.buffer(Mesh.Layer.ALPHA).color(1));
    }

    @Test
    void flatRibbonLiesInItsPlane() {
        mesh.ribbonPoint(0, 0, 0, 0.5f, 0xFFFFFFFF);
        mesh.ribbonPoint(1, 0, 0, 0.5f, 0xFFFFFFFF);
        mesh.ribbonDrawFlat(Mesh.Layer.ADDITIVE, Sprite.BAND, 0f, 1f, 0f, 1f, 1f, 0f);

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ADDITIVE);
        assertVertex(buffer, 1, 1, 0, -0.25f);
        assertVertex(buffer, 2, 1, 0, 0.25f);
    }

    @Test
    void ribbonNeedsTwoPointsAndStartsOverAfterEachEnd() {
        mesh.ribbonPoint(0, 0, 0, 0.2f, 0xFFFFFFFF);
        mesh.ribbonEnd(Mesh.Layer.ADDITIVE, Sprite.BAND);
        mesh.ribbonPoint(5, 0, 0, 0.2f, 0xFFFFFFFF);
        mesh.ribbonEnd(Mesh.Layer.ADDITIVE, Sprite.BAND);

        assertEquals(0, mesh.buffer(Mesh.Layer.ADDITIVE).vertexCount());
    }

    @Test
    void arcPlacesTheBandAroundTheRadius() {
        mesh.arc(Mesh.Layer.ADDITIVE, Sprite.BAND, 0, 0, 0, 1, 0, 0, 0, 0, 1, 1f, 0.2f,
                0f, (float) (Math.PI * 2), 4, 0xFFFFFFFF);

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ADDITIVE);
        assertEquals(16, buffer.vertexCount());
        assertVertex(buffer, 0, 0.9f, 0, 0);
        assertVertex(buffer, 1, 0, 0, 0.9f);
        assertVertex(buffer, 2, 0, 0, 1.1f);
        assertVertex(buffer, 3, 1.1f, 0, 0);
    }

    @Test
    void discFadesFromItsCenterToTheRim() {
        mesh.disc(Mesh.Layer.ADDITIVE, 0, 0, 0, 1, 0, 0, 0, 0, 1, 2f, 4, 0xFF336699);

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ADDITIVE);
        assertEquals(16, buffer.vertexCount());
        assertEquals(0xFF336699, buffer.color(0));
        assertEquals(0x00336699, buffer.color(1));
        assertVertex(buffer, 1, 2, 0, 0);
        assertVertex(buffer, 2, 0, 0, 2);
    }

    @Test
    void buffersGrowPastTheirFirstCapacity() {
        for (int i = 0; i < 600; i++) {
            mesh.sprite(Mesh.Layer.ALPHA, Sprite.GLOW, i, 0, 0, 0.5f, 0f, 0xFFFFFFFF);
        }

        Mesh.Buffer buffer = mesh.buffer(Mesh.Layer.ALPHA);
        assertEquals(2400, buffer.vertexCount());
        assertVertex(buffer, 2399, 598.5f, 0.5f, 0);
    }

    private static void assertVertex(Mesh.Buffer buffer, int vertex, float x, float y, float z) {
        assertEquals(x, buffer.x(vertex), EPSILON, "x of vertex " + vertex);
        assertEquals(y, buffer.y(vertex), EPSILON, "y of vertex " + vertex);
        assertEquals(z, buffer.z(vertex), EPSILON, "z of vertex " + vertex);
    }
}
