package cc.recte.module.impl.anim;

import java.util.Arrays;

/**
 * AK Spray's rifle: the mesh as lit quads, where it sits in the hand or on the back, and the muzzle flashes,
 * tracers and ejected shells of its bursts. Quads are four vertices of {@link #STRIDE} floats (x, y, z, u, v and
 * the normal), in blocks.
 */
public final class Rifle {
    public static final int STRIDE = 8;
    /** Shots happen on a 32-step grid of the loop, one every 2 steps, at most 12 per loop. */
    private static final int SHOT_STEPS = 32;
    private static final int SHOT_INTERVAL = 2;
    private static final int MAX_SHOTS = 12;
    private static final float MUZZLE_Y = -0.11886f;
    private static final float MUZZLE_Z = -0.77511f;
    private static final float TRACER_SPEED = 4.5f;
    private static final float TRACER_DELAY = 1.6f;
    private static final float TRACER_LENGTH = 14f;
    private static final float SHELL_LIFETIME = 7f;
    private static final float[] SIGHT = sightRotation();

    private Rifle() {
    }

    /** The mesh's one part as quads, joining each triangle with the next where they share an edge. */
    public static float[] quads(PropMesh mesh) {
        if (mesh.parts().size() != 1) {
            throw new IllegalArgumentException("The rifle mesh has " + mesh.parts().size() + " parts, not 1");
        }
        float[] triangles = mesh.parts().get(0).vertices();
        int stride = PropMesh.Part.STRIDE;
        int triangleFloats = 3 * stride;
        int count = triangles.length / triangleFloats;
        float[] quads = new float[count * 4 * STRIDE];
        int written = 0;
        for (int t = 0; t < count; t++) {
            int a = t * triangleFloats;
            int[] corners = null;
            if (t + 1 < count) {
                int b = a + triangleFloats;
                if (samePosition(triangles, a, b) && samePosition(triangles, a + 2 * stride, b + stride)) {
                    corners = new int[]{a, a + stride, a + 2 * stride, b + 2 * stride};
                } else if (samePosition(triangles, a, b) && samePosition(triangles, a + stride, b + 2 * stride)) {
                    corners = new int[]{b, b + stride, b + 2 * stride, a + 2 * stride};
                }
            }
            if (corners == null) {
                corners = new int[]{a, a + stride, a + 2 * stride, a + 2 * stride};
            } else {
                t++;
            }
            float[] normal = normal(triangles, corners[0], corners[1], corners[2]);
            for (int corner : corners) {
                System.arraycopy(triangles, corner, quads, written, 5);
                System.arraycopy(normal, 0, quads, written + 5, 3);
                written += STRIDE;
            }
        }
        return Arrays.copyOf(quads, written);
    }

    private static boolean samePosition(float[] vertices, int a, int b) {
        return vertices[a] == vertices[b] && vertices[a + 1] == vertices[b + 1] && vertices[a + 2] == vertices[b + 2];
    }

    private static float[] normal(float[] vertices, int a, int b, int c) {
        float abX = vertices[b] - vertices[a];
        float abY = vertices[b + 1] - vertices[a + 1];
        float abZ = vertices[b + 2] - vertices[a + 2];
        float acX = vertices[c] - vertices[a];
        float acY = vertices[c + 1] - vertices[a + 1];
        float acZ = vertices[c + 2] - vertices[a + 2];
        return unitOrDown(abY * acZ - abZ * acY, abZ * acX - abX * acZ, abX * acY - abY * acX);
    }

    private static float[] unitOrDown(float x, float y, float z) {
        float lengthSquared = x * x + y * y + z * z;
        if (lengthSquared < 1.0E-20f) {
            return new float[]{0f, -1f, 0f};
        }
        float length = (float) Math.sqrt(lengthSquared);
        return new float[]{x / length, y / length, z / length};
    }

    /**
     * From the right hand's pivot when held (rotated by the prop channel), else from the body, slung across the
     * back at a fixed angle.
     */
    public static void place(PropPose pose, boolean held, float pitch, float yaw, float roll, float scale) {
        if (held) {
            pose.translate(-0.0625f, 0.5f, -0.09375f);
            pose.rotateZyx(roll, yaw, pitch);
        } else {
            pose.translate(-0.125f, 0.075f, 0.20625f);
            pose.rotate(SIGHT[0], SIGHT[1], SIGHT[2], SIGHT[3]);
        }
        pose.scale(scale, scale, scale);
    }

    /** Barrel along -z with the sights tipped up by 0.64 radians: the matrix columns (0,0,1), (-c,s,0), (-s,-c,0). */
    private static float[] sightRotation() {
        float s = (float) Math.sin(0.64);
        float c = (float) Math.cos(0.64);
        return Affine.fromMatrix(0f, -c, -s, 0f, s, -c, 1f, 0f, 0f);
    }

    /** The burst shot that fired {@code back} shots before the latest one in this loop, or -1. */
    static int shot(float cycle, int back) {
        if (!(cycle >= 0f)) {
            return -1;
        }
        int shot = (int) Math.floor(cycle * SHOT_STEPS / SHOT_INTERVAL) - back;
        return shot >= 0 && shot < MAX_SHOTS ? shot : -1;
    }

    /** Steps since the shot fired. */
    static float sinceShot(float cycle, int shot) {
        return cycle * SHOT_STEPS - shot * SHOT_INTERVAL;
    }

    /** The muzzle flash of the latest shot and the tracers of the last two; drawn fullbright. */
    public static float[] muzzle(float cycle) {
        QuadList quads = new QuadList();
        int shot = shot(cycle, 0);
        if (shot >= 0) {
            float age = sinceShot(cycle, shot);
            if (age < 1f) {
                float fade = (float) Math.sqrt(1f - age);
                float length = 0.3f * fade;
                float width = 0.085f * fade;
                float front = MUZZLE_Z - 0.01f;
                float tip = front - length;
                quads.twoSided(
                        new float[]{-width, MUZZLE_Y, front, 0.5f, 0f},
                        new float[]{width, MUZZLE_Y, front, 0.5f, 1f},
                        new float[]{width, MUZZLE_Y, tip, 1f, 1f},
                        new float[]{-width, MUZZLE_Y, tip, 1f, 0f});
                quads.twoSided(
                        new float[]{0f, MUZZLE_Y - width, front, 0.5f, 0f},
                        new float[]{0f, MUZZLE_Y + width, front, 0.5f, 1f},
                        new float[]{0f, MUZZLE_Y + width, tip, 1f, 1f},
                        new float[]{0f, MUZZLE_Y - width, tip, 1f, 0f});
                double spin = shot * 1.1;
                float star = width * 1.5f;
                float c = (float) Math.cos(spin) * star;
                float s = (float) Math.sin(spin) * star;
                float face = front - 0.02f;
                quads.twoSided(
                        new float[]{-c + s, MUZZLE_Y - s - c, face, 0.5f, 0f},
                        new float[]{c + s, MUZZLE_Y + s - c, face, 1f, 0f},
                        new float[]{c - s, MUZZLE_Y + s + c, face, 1f, 1f},
                        new float[]{-c - s, MUZZLE_Y - s + c, face, 0.5f, 1f});
            }
        }
        for (int back = 0; back < 2; back++) {
            int tracer = shot(cycle, back);
            if (tracer < 0) {
                continue;
            }
            float head = sinceShot(cycle, tracer) * TRACER_SPEED;
            float tail = Math.max(0f, head - TRACER_DELAY);
            if (tail >= TRACER_LENGTH) {
                continue;
            }
            float[] direction = unitOrDown((float) Math.sin(tracer * 2.39) * 0.022f,
                    (float) Math.sin(tracer * 1.71 + 1.0) * 0.018f, -1f);
            float half = 0.018f;
            float v = 0.15625f;
            float uTail = 0.015625f;
            float uHead = 0.484375f;
            float[] from = along(direction, tail);
            float[] to = along(direction, Math.min(head, TRACER_LENGTH));
            quads.twoSided(
                    new float[]{from[0] - half, from[1], from[2], uTail, v},
                    new float[]{from[0] + half, from[1], from[2], uTail, v},
                    new float[]{to[0] + half, to[1], to[2], uHead, v},
                    new float[]{to[0] - half, to[1], to[2], uHead, v});
            quads.twoSided(
                    new float[]{from[0], from[1] - half, from[2], uTail, v},
                    new float[]{from[0], from[1] + half, from[2], uTail, v},
                    new float[]{to[0], to[1] + half, to[2], uHead, v},
                    new float[]{to[0], to[1] - half, to[2], uHead, v});
        }
        return quads.toArray();
    }

    private static float[] along(float[] direction, float distance) {
        return new float[]{direction[0] * distance, MUZZLE_Y + direction[1] * distance,
                MUZZLE_Z + direction[2] * distance};
    }

    /**
     * Brass from the last four shots, thrown right and falling along {@code down}, the world's down in the rifle's
     * space. Lit like the rifle.
     */
    public static float[] shells(float cycle, float downX, float downY, float downZ) {
        QuadList quads = new QuadList();
        for (int back = 0; back < 4; back++) {
            int shell = shot(cycle, back);
            if (shell < 0) {
                continue;
            }
            float age = sinceShot(cycle, shell);
            if (age >= SHELL_LIFETIME) {
                continue;
            }
            float wobble = (float) Math.sin(shell * 3.7) * 0.008f;
            float fall = 0.0175f * age * age;
            float x = -0.04688f + (-0.055f + wobble) * age + downX * fall;
            float y = -0.11886f - 0.045f * age + downY * fall;
            float z = -0.19011f + 0.012f * age + downZ * fall;
            float[] spin = Affine.xyz(age * 0.9f + shell, age * 1.3f, shell * 0.7f);
            box(quads, x, y, z, spin, 0.011f, 0.011f, 0.028f, 0.28125f);
        }
        return quads.toArray();
    }

    /** A box of half sizes hx, hy, hz; its sides sample the brass texel row at v, the ends a lighter texel. */
    private static void box(QuadList quads, float x, float y, float z, float[] rotation, float hx, float hy,
                            float hz, float v) {
        float[][] faces = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        float[] half = {hx, hy, hz};
        float[][] square = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (float[] face : faces) {
            int axis = face[0] != 0 ? 0 : face[1] != 0 ? 1 : 2;
            int first = (axis + 1) % 3;
            int second = (axis + 2) % 3;
            float side = face[axis];
            float u = (axis == 2 ? 1.5f : 0.5f) * 0.03125f;
            float[][] corners = new float[4][];
            for (int i = 0; i < 4; i++) {
                float[] corner = square[side > 0 ? i : 3 - i];
                float[] local = new float[3];
                local[axis] = side * half[axis];
                local[first] = corner[0] * half[first];
                local[second] = corner[1] * half[second];
                float[] turned = Affine.rotate(rotation, local[0], local[1], local[2]);
                corners[i] = new float[]{turned[0] + x, turned[1] + y, turned[2] + z, u, v};
            }
            quads.add(corners, Affine.rotate(rotation, face[0], face[1], face[2]));
        }
    }

    /** Collects quads of {@link #STRIDE} floats per vertex. */
    static final class QuadList {
        private float[] vertices = new float[512];
        private int size;

        /** Both windings, so the quad shows from either side; each gets its own normal. */
        void twoSided(float[] a, float[] b, float[] c, float[] d) {
            add(new float[][]{a, b, c, d}, null);
            add(new float[][]{d, c, b, a}, null);
        }

        /** Corners of five floats (position and uv); the normal comes from the first three when null. */
        void add(float[][] corners, float[] normal) {
            if (normal == null) {
                float abX = corners[1][0] - corners[0][0];
                float abY = corners[1][1] - corners[0][1];
                float abZ = corners[1][2] - corners[0][2];
                float acX = corners[2][0] - corners[0][0];
                float acY = corners[2][1] - corners[0][1];
                float acZ = corners[2][2] - corners[0][2];
                normal = unitOrDown(abY * acZ - abZ * acY, abZ * acX - abX * acZ, abX * acY - abY * acX);
            }
            if (size + 4 * STRIDE > vertices.length) {
                vertices = Arrays.copyOf(vertices, vertices.length * 2);
            }
            for (float[] corner : corners) {
                System.arraycopy(corner, 0, vertices, size, 5);
                vertices[size + 5] = normal[0];
                vertices[size + 6] = normal[1];
                vertices[size + 7] = normal[2];
                size += STRIDE;
            }
        }

        float[] toArray() {
            return Arrays.copyOf(vertices, size);
        }
    }
}
