package cc.recte.forge.platform;

import cc.recte.platform.Texture;
import org.junit.jupiter.api.Test;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlRendererTest {
    private static final int WHITE = 0xFFFFFFFF;
    private static final float EPSILON = 1e-3f;

    @Test
    void rectIsTwoCounterClockwiseTrianglesOverItsCorners() {
        Recorder renderer = new Recorder();
        renderer.rect(10, 20, 30, 40, WHITE);
        renderer.flush();

        assertEquals(6, renderer.vertices.size());
        renderer.assertCounterClockwise();
        renderer.assertBounds(10, 20, 40, 60);
    }

    @Test
    void transformsComposeInTheOrderTheyAreApplied() {
        Recorder renderer = new Recorder();
        renderer.translate(100, 50);
        renderer.rotate((float) (Math.PI / 2));
        renderer.scale(2, 1);
        renderer.rect(0, 0, 10, 20, WHITE);
        renderer.flush();

        // Scaled to 20 x 20, turned a quarter clockwise on screen, then moved to (100, 50).
        renderer.assertCorners(new float[][] {{100, 50}, {100, 70}, {80, 50}, {80, 70}});
        renderer.assertCounterClockwise();
    }

    @Test
    void transformMatrixPutsLocalPointsWhereTheVerticesGoAndScalesDepthAlike() {
        Recorder renderer = new Recorder();
        renderer.translate(30, 40);
        renderer.rotate(0.7f);
        renderer.scale(3, -3);
        FloatBuffer matrix = FloatBuffer.allocate(16);
        renderer.transformMatrix(matrix, 5, 7, 0.5f, 100);
        renderer.rect(6, 8, 1, 1, WHITE);
        renderer.flush();

        // Column-major, as glMultMatrix reads it. The rect's first vertex is its bottom-left corner, (6, 9), which is
        // (2, 4) in the matrix's space: (5, 7) plus half of that.
        float[] corner = apply(matrix, 2, 4, 100);
        assertArrayEquals(renderer.vertices.get(0), new float[] {corner[0], corner[1]}, EPSILON);
        // Three times larger on screen, then half of that: depth also grows 1.5 times, around the pivot.
        assertEquals(100, corner[2], EPSILON);
        assertEquals(112, apply(matrix, 2, 4, 108)[2], EPSILON);
        assertArrayEquals(new float[] {0, 0, 0, 1}, new float[] {matrix.get(3), matrix.get(7), matrix.get(11),
                matrix.get(15)}, EPSILON);
    }

    @Test
    void screenBoundsCoverTheTransformedRectangleInWholeFramebufferPixels() {
        Recorder renderer = new Recorder();
        renderer.translate(30, 40);
        renderer.rotate(0.7f);
        renderer.scale(2, -1);
        int[] bounds = renderer.screenBounds(5, 7, 10, 4);
        renderer.rect(5, 7, 10, 4, WHITE);
        renderer.flush();

        // The recorder draws at scale factor 2.
        float[] drawn = renderer.bounds();
        assertArrayEquals(new int[] {(int) Math.floor(drawn[0] * 2), (int) Math.floor(drawn[1] * 2),
                (int) Math.ceil(drawn[2] * 2), (int) Math.ceil(drawn[3] * 2)}, bounds);
    }

    @Test
    void popTransformRestoresWhatPushSaved() {
        Recorder renderer = new Recorder();
        renderer.translate(3, 4);
        renderer.pushTransform();
        renderer.translate(50, 50);
        renderer.rotate(1);
        renderer.scale(5, 5);
        renderer.popTransform();
        renderer.rect(0, 0, 1, 1, WHITE);
        renderer.flush();

        renderer.assertBounds(3, 4, 4, 5);
    }

    @Test
    void mirroringTransformsStillEmitCounterClockwiseTriangles() {
        Recorder renderer = new Recorder();
        renderer.scale(-1, 1);
        renderer.rotate(0.3f);
        renderer.rect(0, 0, 10, 10, WHITE);
        renderer.roundedRect(0, 0, 10, 10, 4, WHITE);
        renderer.roundedOutline(0, 0, 10, 10, 4, 1, WHITE);
        renderer.circle(5, 5, 3, WHITE);
        renderer.flush();

        renderer.assertCounterClockwise();
    }

    @Test
    void roundedShapesStayCounterClockwiseUnderRotation() {
        Recorder renderer = new Recorder();
        renderer.translate(40, 40);
        renderer.rotate(2.5f);
        renderer.roundedRect(-10, -5, 20, 10, 3, WHITE);
        renderer.roundedOutline(-10, -5, 20, 10, 3, 0.25f, WHITE);
        renderer.flush();

        renderer.assertCounterClockwise();
    }

    @Test
    void edgeRampSpansOneFramebufferPixelWhateverTheScale() {
        // Scale factor 2: a framebuffer pixel is half a GUI pixel, so the ramp reaches a quarter outside the edge.
        Recorder renderer = new Recorder();
        renderer.scale(4, 4);
        renderer.roundedRect(0, 0, 10, 10, 0, WHITE);
        renderer.flush();

        renderer.assertBounds(-0.25f, -0.25f, 40.25f, 40.25f);
    }

    @Test
    void drawsShareABatchUntilTheTextureOrClipChanges() {
        Recorder renderer = new Recorder();
        Texture first = new FakeTexture(7);
        Texture second = new FakeTexture(9);
        renderer.rect(0, 0, 1, 1, WHITE);
        renderer.horizontalGradient(0, 0, 1, 1, WHITE, 0);
        renderer.pushTransform();
        renderer.rotate(1);
        renderer.roundedRect(0, 0, 4, 4, 1, WHITE);
        renderer.popTransform();
        renderer.texture(first, 0, 0, 1, 1, WHITE);
        renderer.texture(first, 2, 0, 1, 1, WHITE);
        renderer.texture(second, 0, 0, 1, 1, WHITE);
        renderer.rect(0, 0, 1, 1, WHITE);
        renderer.pushClip(0, 0, 5, 5);
        renderer.rect(0, 0, 1, 1, WHITE);
        renderer.popClip();
        renderer.finishFrame();

        assertEquals(Arrays.asList("colored", "texture 7", "texture 9", "colored", "colored"), renderer.batches);
        assertEquals(5, renderer.ended);
    }

    @Test
    void transparentDrawsAddNothing() {
        Recorder renderer = new Recorder();
        renderer.rect(0, 0, 10, 10, 0x00FFFFFF);
        renderer.roundedRect(0, 0, 10, 10, 2, 0);
        renderer.texture(new FakeTexture(1), 0, 0, 10, 10, 0x00FFFFFF);
        renderer.finishFrame();

        assertTrue(renderer.batches.isEmpty());
    }

    @Test
    void clipsIgnoreTheTransformAndIntersectWithTheEnclosingClip() {
        Recorder renderer = new Recorder();
        renderer.translate(50, 50);
        renderer.scale(3, 3);
        renderer.pushClip(10, 10, 20, 20);
        renderer.pushClip(20, 0, 100, 25);
        renderer.popClip();
        renderer.popClip();

        assertArrayEquals(new int[] {20, 20, 60, 60}, renderer.scissors.get(0));
        assertArrayEquals(new int[] {40, 20, 60, 50}, renderer.scissors.get(1));
        assertArrayEquals(new int[] {20, 20, 60, 60}, renderer.scissors.get(2));
        assertNull(renderer.scissors.get(3));
    }

    @Test
    void blurBehindShowsTheBlurWhereEachPixelOfTheRoundedRectWas() {
        Recorder renderer = new Recorder();
        renderer.blurTexture = 5;
        renderer.blurMapping = new float[] {0.01f, 0.5f, -0.02f, 0.9f};
        renderer.translate(10, 20);
        renderer.blurBehind(0, 0, 30, 40, 6, 9);

        // At scale factor 2 the rect covers framebuffer pixels 20-80 by 40-120, plus a pixel for the edge ramp.
        assertArrayEquals(new int[] {19, 39, 81, 121}, renderer.blurBox);
        assertEquals(6, renderer.blurSigma, EPSILON);
        assertEquals(Arrays.asList("texture 5"), renderer.batches);
        assertEquals(1, renderer.ended);
        renderer.assertCounterClockwise();
        for (int i = 0; i < renderer.vertices.size(); i++) {
            float[] vertex = renderer.vertices.get(i);
            float[] expected = {0.01f * vertex[0] + 0.5f, -0.02f * vertex[1] + 0.9f};
            assertArrayEquals(expected, renderer.uvs.get(i), EPSILON);
        }
    }

    @Test
    void blurBehindStopsAtTheClipAndDrawsNothingWhereItCannotBlur() {
        Recorder renderer = new Recorder();
        renderer.pushClip(0, 0, 10, 10);
        renderer.blurBehind(50, 50, 20, 20, 0, 4);
        assertNull(renderer.blurBox);

        renderer.blurBehind(5, 5, 20, 20, 0, 4);
        assertArrayEquals(new int[] {9, 9, 20, 20}, renderer.blurBox);
        assertTrue(renderer.vertices.isEmpty());
        renderer.popClip();
    }

    @Test
    void finishFrameTurnsALeftoverClipOffAndThrows() {
        Recorder renderer = new Recorder();
        renderer.pushClip(0, 0, 10, 10);

        assertThrows(IllegalStateException.class, renderer::finishFrame);
        assertNull(renderer.scissors.get(renderer.scissors.size() - 1));
    }

    private static float[] apply(FloatBuffer matrix, float x, float y, float z) {
        float[] point = new float[3];
        for (int row = 0; row < 3; row++) {
            point[row] = matrix.get(row) * x + matrix.get(4 + row) * y + matrix.get(8 + row) * z
                    + matrix.get(12 + row);
        }
        return point;
    }

    /** Records what reaches GL, at GUI scale 2. */
    private static final class Recorder extends GlRenderer {
        final List<float[]> vertices = new ArrayList<float[]>();
        final List<float[]> uvs = new ArrayList<float[]>();
        final List<String> batches = new ArrayList<String>();
        final List<int[]> scissors = new ArrayList<int[]>();
        int ended;
        /** What blurScreen returns, and what it was asked for; null while it was not called. */
        int blurTexture;
        float[] blurMapping = new float[4];
        int[] blurBox;
        float blurSigma;

        Recorder() {
            startFrame(2, 480);
        }

        @Override
        protected void beginColored() {
            batches.add("colored");
        }

        @Override
        protected void beginTextured(int texture) {
            batches.add("texture " + texture);
        }

        @Override
        protected void vertex(float x, float y, int argb) {
            vertices.add(new float[] {x, y});
        }

        @Override
        protected void vertex(float x, float y, float u, float v, int argb) {
            vertices.add(new float[] {x, y});
            uvs.add(new float[] {u, v});
        }

        @Override
        protected void endBatch() {
            ended++;
        }

        @Override
        protected void bindTexture(int texture) {
            throw new AssertionError("No uploads expected");
        }

        @Override
        protected void scissor(int[] clip) {
            scissors.add(clip);
        }

        @Override
        protected int blurScreen(int[] box, int scaleFactor, float sigma, float[] mapping) {
            blurBox = box.clone();
            blurSigma = sigma;
            System.arraycopy(blurMapping, 0, mapping, 0, 4);
            return blurTexture;
        }

        /** Counter-clockwise on screen, where y points down, means a negative cross product. */
        void assertCounterClockwise() {
            assertEquals(0, vertices.size() % 3);
            for (int i = 0; i < vertices.size(); i += 3) {
                float[] p0 = vertices.get(i);
                float[] p1 = vertices.get(i + 1);
                float[] p2 = vertices.get(i + 2);
                float cross = (p1[0] - p0[0]) * (p2[1] - p0[1]) - (p2[0] - p0[0]) * (p1[1] - p0[1]);
                assertTrue(cross <= EPSILON, "triangle " + i / 3 + " is clockwise on screen");
            }
        }

        void assertBounds(float minX, float minY, float maxX, float maxY) {
            assertArrayEquals(new float[] {minX, minY, maxX, maxY}, bounds(), EPSILON);
        }

        /** The smallest and largest x and y of the vertices. */
        float[] bounds() {
            float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            for (float[] vertex : vertices) {
                bounds[0] = Math.min(bounds[0], vertex[0]);
                bounds[1] = Math.min(bounds[1], vertex[1]);
                bounds[2] = Math.max(bounds[2], vertex[0]);
                bounds[3] = Math.max(bounds[3], vertex[1]);
            }
            return bounds;
        }

        /** Every vertex sits on one of the corners, and every corner is used. */
        void assertCorners(float[][] corners) {
            boolean[] used = new boolean[corners.length];
            for (float[] vertex : vertices) {
                boolean matched = false;
                for (int i = 0; i < corners.length; i++) {
                    if (Math.abs(vertex[0] - corners[i][0]) < EPSILON && Math.abs(vertex[1] - corners[i][1]) < EPSILON) {
                        used[i] = true;
                        matched = true;
                    }
                }
                assertTrue(matched, "vertex " + Arrays.toString(vertex) + " is not a corner");
            }
            for (int i = 0; i < corners.length; i++) {
                assertTrue(used[i], "corner " + Arrays.toString(corners[i]) + " is not drawn");
            }
        }
    }

    private static final class FakeTexture implements GlTexture {
        final int id;

        FakeTexture(int id) {
            this.id = id;
        }

        @Override
        public int glId() {
            return id;
        }

        @Override
        public int width() {
            return 1;
        }

        @Override
        public int height() {
            return 1;
        }
    }
}
