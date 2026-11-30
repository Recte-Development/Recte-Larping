package cc.recte.module.impl.cosmetic;

/**
 * The procedural pets, drawn into a {@link PetShapes} in the pet's frame. Every style draws its body in both passes
 * and its details (eyes, plates, spines) only in the main pass; the glow pass passes glow-tinted body and glow colors.
 */
final class PetModels {
    private static final int WHITE = 0xFFFFFFFF;

    private PetModels() {
    }

    /**
     * @param body the body color B
     * @param glow the glow color G
     * @param wings the Dragon's wing beat, -1..1
     * @param reaction how excited or hurt the pet is, which only the Ghost shows
     */
    static void draw(PetStyle style, PetShapes s, double time, boolean realism, PetFinish finish, int body, int glow,
            double wings, double gazeYaw, double gazePitch, double reaction, double speed) {
        boolean blink = Math.sin(time * 0.8) > 0.995;
        switch (style) {
            case JELLYFISH:
                jellyfish(s, time, realism, finish, body, glow, blink);
                break;
            case RUNE_ORB:
                runeOrb(s, time, realism, finish, body, glow, blink);
                break;
            case GHOST:
                ghost(s, time, body, glow, blink, reaction, speed);
                break;
            case BEE:
                bee(s, time, body);
                break;
            default:
                dragon(s, time, realism, finish, body, glow, blink, wings, gazeYaw, gazePitch);
                break;
        }
    }

    private static void dragon(PetShapes s, double time, boolean realism, PetFinish finish, int b, int g,
            boolean blink, double w, double gazeYaw, double gazePitch) {
        boolean main = !s.isGlowPass();
        int belly = Argb.mix(b, 0xFFFFD99A, 0.5f);
        int horn = Argb.mix(b, 0xFFF4E2BD, 0.65f);
        s.ellipsoid(0, -0.015 * w, 0, 0.085, 0.085, 0.13, b);
        s.ellipsoid(0, -0.01, -0.1, 0.07, 0.065, 0.08, b);
        if (main) {
            for (int i = 0; i < 5; i++) {
                s.ellipsoid(0, -0.06 + 0.004 * i, 0.08 - 0.042 * i, 0.05, 0.022, 0.028, belly);
            }
        }
        s.tube(0, 0.04, 0.1, 0, 0.15, 0.17, 0.05, 0.043, b);

        PetShapes head = s.child(0, 0.15, 0.17, new Affine().rotateY((float) -gazeYaw).rotateX((float) gazePitch));
        head.ellipsoid(0, 0, 0, 0.075, 0.068, 0.08, b);
        head.ellipsoid(0, -0.026, 0.06, 0.055, 0.032, 0.085, Argb.mix(b, belly, 0.25f));
        if (main) {
            head.eyes(0.042, 0.018, 0.078, 0.018, g, blink);
            for (int side = -1; side <= 1; side += 2) {
                head.tube(0.035 * side, 0.045, -0.01, 0.065 * side, 0.065, -0.11, 0.017, 0.002, horn);
                head.ellipsoid(0.018 * side, -0.003, 0.135, 0.006, 0.004, 0.005, 0xFF22222C);
                head.tri(0.035 * side, 0, -0.005, 0.11 * side, 0.022, -0.07, 0.065 * side, -0.04, -0.04,
                        PetFinish.mulAlpha(g, 0.8));
            }
            for (int side = -1; side <= 1; side += 2) {
                s.ellipsoid(0.06 * side, -0.06, 0.07, 0.02, 0.032, 0.022, belly);
                s.ellipsoid(0.055 * side, -0.07, -0.08, 0.028, 0.036, 0.035, belly);
                for (int k = -1; k <= 1; k++) {
                    double x = 0.055 * side + 0.011 * k;
                    s.tube(x, -0.1, -0.058, x, -0.106, -0.025, 0.006, 0.001, horn);
                }
            }
        }
        double[] bases = {0.35, -0.15, -0.75};
        double[] lengths = {0.2, 0.24, 0.2};
        int membrane = PetFinish.mulAlpha(Argb.mix(b, g, 0.3f), main ? 0.78 : 0.25);
        double a = 0.35 + 0.7 * w;
        for (int side = -1; side <= 1; side += 2) {
            double sx = 0.06 * side;
            double sy = 0.06;
            double sz = 0.05;
            double ex = sx + 0.13 * side * Math.cos(a);
            double ey = sy + 0.13 * Math.sin(a);
            double ez = sz - 0.03;
            double wx = sx + 0.24 * side * Math.cos(0.8 * a);
            double wy = sy + 0.24 * Math.sin(0.8 * a) + 0.02;
            double wz = sz - 0.02;
            double rootX = 0.07 * side;
            double rootY = 0;
            double rootZ = -0.08;
            s.tube(sx, sy, sz, ex, ey, ez, 0.016, 0.012, belly);
            s.tube(ex, ey, ez, wx, wy, wz, 0.012, 0.010, belly);
            double[] fingers = new double[9];
            for (int k = 0; k < 3; k++) {
                double angle = bases[k] + 0.25 * w;
                fingers[k * 3] = wx + side * lengths[k] * Math.cos(angle) * Math.cos(0.5 * a);
                fingers[k * 3 + 1] = wy + lengths[k] * Math.sin(0.5 * a) * 0.6 - 0.08 * k;
                fingers[k * 3 + 2] = wz + lengths[k] * Math.sin(angle) * 0.9;
                s.tube(wx, wy, wz, fingers[k * 3], fingers[k * 3 + 1], fingers[k * 3 + 2], 0.008, 0.003, belly);
            }
            s.tri(sx, sy, sz, wx, wy, wz, fingers[0], fingers[1], fingers[2], membrane);
            s.tri(wx, wy, wz, fingers[0], fingers[1], fingers[2], fingers[3], fingers[4], fingers[5], membrane);
            s.tri(wx, wy, wz, fingers[3], fingers[4], fingers[5], fingers[6], fingers[7], fingers[8], membrane);
            s.tri(wx, wy, wz, fingers[6], fingers[7], fingers[8], rootX, rootY, rootZ, membrane);
            s.tri(sx, sy, sz, wx, wy, wz, rootX, rootY, rootZ, membrane);
        }
        double px = 0;
        double py = -0.01;
        double pz = -0.1;
        for (int i = 1; i <= 12; i++) {
            double u = i / 12.0;
            double x = Math.sin(2.4 * time - 3 * u) * 0.08 * u;
            double y = -0.01 - 0.07 * u + 0.1 * u * u;
            double z = -0.15 - 0.32 * u;
            s.tube(px, py, pz, x, y, z, 0.045 * (1 - (u - 1 / 12.0) * 0.82), 0.045 * (1 - 0.82 * u), b);
            px = x;
            py = y;
            pz = z;
        }
        if (!main) {
            return;
        }
        s.ellipsoid(px, py, pz, 0.04, 0.02, 0.07, g);
        for (int k = 0; k <= 5; k++) {
            double v = k / 5.0;
            s.tri(-0.012, 0.08 - 0.03 * v, 0.08 - 0.2 * v, 0, 0.13 - 0.04 * v, 0.04 - 0.2 * v,
                    0.012, 0.08 - 0.03 * v, 0.08 - 0.2 * v, horn);
        }
        if (realism || finish == PetFinish.SCALES) {
            int ridge = Argb.mix(b, WHITE, 0.15f);
            for (int k = 0; k < 5; k++) {
                for (int side = -1; side <= 1; side += 2) {
                    s.ellipsoid(0.07 * side, 0.035, 0.075 - 0.04 * k, 0.013, 0.008, 0.014, ridge);
                }
            }
        }
        double puff = (time % 4) / 4;
        if (puff < 0.2) {
            head.ellipsoid(0, -0.02, 0.15 + 0.6 * puff, 0.025 + 0.1 * puff, 0.025 + 0.1 * puff, 0.05 + 0.2 * puff,
                    PetFinish.withAlpha(g, 1 - 5 * puff));
        }
    }

    private static void jellyfish(PetShapes s, double time, boolean realism, PetFinish finish, int b, int g,
            boolean blink) {
        boolean main = !s.isGlowPass();
        double pulse = Math.pow(Math.max(0, Math.sin(2.4 * time)), 3);
        double bell = 0.2 + 0.03 * pulse;
        double half = 0.15 - 0.03 * pulse;
        s.ellipsoid(0, -0.02, 0, 0.45 * bell, 0.5 * half, 0.45 * bell, g);
        if (main) {
            if (finish == PetFinish.CRYSTAL && !realism) {
                s.bipyramid(bell, half, 0.5 * half, 0.3 * time, PetFinish.mulAlpha(b, 0.65));
            } else {
                s.ellipsoid(0, 0, 0, bell, half, bell, PetFinish.mulAlpha(Argb.mix(b, WHITE, 0.35f), 0.47));
            }
            s.ring(0.9 * bell, 0.018, new Affine(), Argb.mix(b, WHITE, 0.5f));
            s.eyes(0.07, 0.01, 0.92 * bell, 0.02, g, blink);
        }
        for (int k = 0; k < 8; k++) {
            double angle = 0.3 * time + k * Math.PI / 4;
            double px = 0;
            double py = 0;
            double pz = 0;
            for (int j = 0; j <= 8; j++) {
                double t = j / 8.0;
                double radius = 0.75 * bell * (1 - 0.35 * t);
                double x = Math.cos(angle) * radius + Math.sin(2.2 * time - 4 * t + k) * 0.06 * t;
                double y = -0.5 * half - t * (0.38 + 0.08 * Math.sin(k));
                double z = Math.sin(angle) * radius + Math.cos(1.9 * time - 3.5 * t + k) * 0.05 * t;
                if (j >= 1) {
                    s.tube(px, py, pz, x, y, z, 0.012 * (1 - (t - 0.125) * 0.7), 0.012 * (1 - 0.7 * t),
                            PetFinish.mulAlpha(g, 0.9 * (1 - 0.6 * t)));
                }
                px = x;
                py = y;
                pz = z;
            }
        }
        if (main && realism) {
            int lobe = Argb.mix(b, WHITE, 0.5f);
            for (int k = 0; k < 4; k++) {
                double angle = 0.3 * time + k * Math.PI / 2;
                s.ellipsoid(Math.cos(angle) * 0.32 * bell, 0.05 * half, Math.sin(angle) * 0.32 * bell,
                        0.16 * bell, 0.18 * half, 0.09 * bell, lobe);
            }
        }
    }

    private static void runeOrb(PetShapes s, double time, boolean realism, PetFinish finish, int b, int g,
            boolean blink) {
        boolean main = !s.isGlowPass();
        double pulse = Math.pow(Math.max(0, Math.sin(2.6 * time)), 6);
        double m = 1 + 0.12 * pulse;
        s.bipyramid(0.13 * m, 0.042 * m, 0.042 * m, time * 0.9, Argb.mix(g, WHITE, (float) (0.3 + 0.3 * pulse)));
        if (main) {
            if (finish == PetFinish.CRYSTAL && !realism) {
                s.bipyramid(0.125, 0.13, 0.13, time * 0.9, PetFinish.mulAlpha(b, 0.65));
            } else if (finish == PetFinish.OBSIDIAN && !realism) {
                s.box(0, 0, 0, 0.11, 0.11, 0.11, PetFinish.mulAlpha(b, 0.9));
            } else {
                s.ellipsoid(0, 0, 0, 0.125, 0.125, 0.125, PetFinish.mulAlpha(b, 0.5));
            }
            s.eyes(0.042, 0.03, 0.112, 0.017, g, blink);
        }
        for (int i = 0; i < 2; i++) {
            Affine tilt = new Affine().rotateY((float) (time * (0.5 + 0.3 * i) + 1.7 * i))
                    .rotateX((float) (0.5 + 1.1 * i + 0.25 * Math.sin(0.4 * time + i)));
            s.ring(0.165 + 0.03 * i, 0.006, tilt, g);
        }
    }

    private static void ghost(PetShapes s, double time, int b, int g, boolean blink, double reaction, double speed) {
        boolean main = !s.isGlowPass();
        double lag = Math.min(0.12, speed * 0.03);
        int sheet = main ? PetFinish.mulAlpha(Argb.mix(b, WHITE, 0.35f), 0.88) : PetFinish.mulAlpha(g, 0.32);
        double[] p = new double[12];
        for (int row = 0; row < 18; row++) {
            for (int column = 0; column < 32; column++) {
                ghostSurface(column / 32.0, row / 18.0, time, lag, p, 0);
                ghostSurface(column / 32.0, (row + 1) / 18.0, time, lag, p, 1);
                ghostSurface((column + 1) / 32.0, (row + 1) / 18.0, time, lag, p, 2);
                ghostSurface((column + 1) / 32.0, row / 18.0, time, lag, p, 3);
                s.quad(p, sheet);
            }
        }
        if (!main) {
            return;
        }
        s.eyes(0.045, 0.07, 0.96 * GHOST_RADIUS, 0.018, WHITE, blink);
        s.ellipsoid(0, 0.015, 0.98 * GHOST_RADIUS, 0.014, reaction > 0 ? 0.022 : 0.01, 0.008, 0xFF242638);
        for (int side = -1; side <= 1; side += 2) {
            double a = 0.25 * Math.sin(3.2 * time + side) + (reaction > 0 ? 0.4 * Math.sin(14 * time) : 0);
            double ax = 1.05 * GHOST_RADIUS * side;
            double ay = -0.02;
            double az = 0.01;
            s.tube(ax, ay, az, ax + side * Math.cos(0.9 + a) * 0.065, ay - Math.sin(0.9 + a) * 0.065, az,
                    0.028, 0.025, sheet);
        }
    }

    private static final double GHOST_RADIUS = 0.135;

    /** The ghost's sheet: u around, v from the top of the dome to the hem, which sways and trails behind. */
    private static void ghostSurface(double u, double v, double time, double lag, double[] p, int corner) {
        double phi = Math.PI * 2 * u;
        double radius = v < 0.42 ? GHOST_RADIUS * Math.sqrt(Math.max(0, 1 - Math.pow(1 - v / 0.42, 2)))
                : GHOST_RADIUS * (1 + (v - 0.42) * 0.45);
        double skirt = Math.max(0, (v - 0.55) / 0.45);
        p[corner * 3] = Math.cos(phi) * radius + Math.sin(2 * time + 2.5 * v) * 0.02 * skirt;
        p[corner * 3 + 1] = 0.171 - 0.38 * v + Math.sin(6 * phi + 5 * time) * 0.022 * skirt * skirt * 2.5;
        p[corner * 3 + 2] = Math.sin(phi) * radius - lag * skirt * skirt;
    }

    private static void bee(PetShapes s, double time, int b) {
        s.ellipsoid(0, 0, 0, 0.1, 0.08, 0.15, b);
        if (s.isGlowPass()) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            s.ellipsoid(0, 0, -0.075 + 0.065 * i, 0.101, 0.081, 0.022, 0xFF342921);
        }
        s.ellipsoid(0, 0.015, 0.12, 0.07, 0.065, 0.065, 0xFFE5BC60);
        s.eyes(0.032, 0.03, 0.17, 0.015, WHITE, false);
        double flap = 0.05 * Math.sin(35 * time);
        for (int side = -1; side <= 1; side += 2) {
            s.tri(0.025 * side, 0.065, 0, 0.19 * side, 0.09 + flap, -0.045, 0.1 * side, 0.095 + flap, 0.065,
                    0xAADDEDEF);
            s.tube(0.035 * side, 0.07, 0.12, 0.055 * side, 0.12, 0.13, 0.004, 0.003, 0xFF332921);
        }
    }
}
