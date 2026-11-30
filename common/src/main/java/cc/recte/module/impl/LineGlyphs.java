package cc.recte.module.impl;

import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectModule;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Easing;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.module.impl.effect.Sprite;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Glowing lines that grow block by block along the grid, turning at right angles, in front of you. Each glyph
 * takes a few steps, then fades out and a new one starts elsewhere.
 */
public final class LineGlyphs extends EffectModule {
    private static final float FADE_IN = 0.6f;
    private static final float FADE_OUT = 0.4f;
    private static final float MAX_AGE = 5f;
    private static final int SPAWNS_PER_TICK = 8;

    private final NumberSetting count = add(new NumberSetting("Count", "Active line glyphs", 70, 10, 200, 5));
    private final BooleanSetting slowSpeed = add(new BooleanSetting("Slow Speed", "Slow the segment growth", false));
    private final ModeSetting color = add(new ModeSetting("Color", "Glyph palette", "Theme",
            "Theme", "Rainbow", "Single"));

    private final Random random = new Random(40506);
    private final List<Glyph> glyphs = new ArrayList<Glyph>();
    private int ticks;
    private boolean placed;
    private double lastX, lastY, lastZ;

    public LineGlyphs() {
        super("Line Glyphs", "Draws animated sharp lines around you");
    }

    @Override
    public void clear() {
        glyphs.clear();
        placed = false;
    }

    @Override
    public void tick(EffectWorld world) {
        PlayerState p = world.player();
        double dx = p.x - lastX;
        double dy = p.y - lastY;
        double dz = p.z - lastZ;
        if (placed && dx * dx + dy * dy + dz * dz > 16 * 16) {
            glyphs.clear();
        }
        placed = true;
        lastX = p.x;
        lastY = p.y;
        lastZ = p.z;
        ticks++;
        float now = ticks * 0.05f;
        for (Iterator<Glyph> it = glyphs.iterator(); it.hasNext(); ) {
            Glyph glyph = it.next();
            if ((glyph.finished && now - glyph.finishedAt >= FADE_OUT) || now - glyph.born > MAX_AGE) {
                it.remove();
            }
        }
        int target = count.intValue();
        while (glyphs.size() > target) {
            glyphs.remove(0);
        }
        for (int i = 0; i < SPAWNS_PER_TICK && glyphs.size() < target; i++) {
            glyphs.add(spawn(p, world.fieldOfView(), now));
        }
        int pauseStep = slowSpeed.isOn() ? 1 : 2;
        for (Glyph glyph : glyphs) {
            glyph.grow(now, pauseStep);
        }
    }

    /** A new glyph 6 to 23 blocks out within a wide cone of where you look, up to 11 blocks above your feet. */
    private Glyph spawn(PlayerState p, float fieldOfView, float now) {
        double yaw = Math.toRadians(p.yaw + (random.nextFloat() - 0.5f) * fieldOfView * 1.5f);
        int distance = 6 + random.nextInt(18);
        int x = (int) p.x - (int) (Math.sin(yaw) * distance);
        int y = (int) p.y + random.nextInt(12);
        int z = (int) p.z + (int) (Math.cos(yaw) * distance);
        return new Glyph(x, y, z, 7 + random.nextInt(6), now, 90 * random.nextInt(4), 90 * (random.nextInt(3) - 1));
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
        float pauseStep = slowSpeed.isOn() ? 1f : 2f;
        float t = (ticks + frame.partialTicks) * 0.05f;
        for (int g = 0; g < glyphs.size(); g++) {
            Glyph glyph = glyphs.get(g);
            int n = glyph.length;
            if (n < 2) {
                continue;
            }
            float envelope = glyph.finished
                    ? Easing.clamp01(1f - (t - glyph.finishedAt) / FADE_OUT)
                    : Easing.clamp01((t - glyph.born) / FADE_IN);
            if (envelope <= 0f) {
                continue;
            }
            double ox = glyph.x[0] - frame.cameraX;
            double oy = glyph.y[0] - frame.cameraY;
            double oz = glyph.z[0] - frame.cameraZ;
            float near = Easing.clamp01(1f - (float) Math.sqrt(ox * ox + oy * oy + oz * oz) / 20f);
            float width = 0.008f * (0.15f + 2.85f * near);
            float headProgress = glyph.finished ? 1f
                    : Easing.clamp01(1f - (glyph.pause - frame.partialTicks * pauseStep) / Math.max(1, glyph.pauseMax));
            for (int j = 0; j + 1 < n; j++) {
                double x0 = glyph.x[j];
                double y0 = glyph.y[j];
                double z0 = glyph.z[j];
                double x1 = glyph.x[j + 1];
                double y1 = glyph.y[j + 1];
                double z1 = glyph.z[j + 1];
                boolean head = j + 2 == n;
                if (head) {
                    x1 = x0 + (x1 - x0) * headProgress;
                    y1 = y0 + (y1 - y0) * headProgress;
                    z1 = z0 + (z1 - z0) * headProgress;
                }
                if (x0 == x1 && y0 == y1 && z0 == z1) {
                    continue;
                }
                int start = pointColor(t, g, j, n, envelope);
                int end = pointColor(t, g, j + 1, n, envelope);
                mesh.line(Mesh.Layer.ADDITIVE_THROUGH_WALLS, Sprite.WHITE, x0, y0, z0, x1, y1, z1, 3f * width, 3f * width,
                        Colors.scaleAlpha(start, 0.35f), Colors.scaleAlpha(end, 0.35f));
                mesh.line(Mesh.Layer.ADDITIVE_THROUGH_WALLS, Sprite.WHITE, x0, y0, z0, x1, y1, z1, width, width,
                        start, end);
                mesh.line(Mesh.Layer.ADDITIVE_THROUGH_WALLS, Sprite.WHITE, x0, y0, z0, x1, y1, z1,
                        0.42f * width, 0.42f * width, Colors.whiten(start, 0.28f), Colors.whiten(end, head ? 0.6f : 0.35f));
            }
        }
    }

    /** Color of a glyph's point: brighter toward its newest end, by the chosen palette. */
    private int pointColor(float t, int glyph, int point, int points, float envelope) {
        float alpha = envelope * (0.25f + (float) point / points / 1.75f);
        float hue = glyph + 180f * (point + 1);
        int shade;
        if (color.is("Rainbow")) {
            shade = Colors.hsb(0.1f * t + hue / 360f, 1f, 1f);
        } else if (color.is("Single")) {
            shade = Colors.THEME_PRIMARY;
        } else {
            shade = Colors.lerp(Colors.THEME_PRIMARY, Colors.THEME_SECONDARY,
                    0.5f + 0.5f * (float) Math.sin(2f * t + 0.02f * hue));
        }
        return Colors.withAlpha(shade, alpha);
    }

    /** A line walking the block grid in straight runs of one or two blocks, turning at right angles. */
    private final class Glyph {
        final int[] x;
        final int[] y;
        final int[] z;
        int length;
        int steps;
        final float born;
        boolean finished;
        float finishedAt;
        int yawDirection;
        int pitch;
        int pause;
        int pauseMax;

        Glyph(int x, int y, int z, int steps, float born, int yawDirection, int pitch) {
            this.x = new int[steps + 1];
            this.y = new int[steps + 1];
            this.z = new int[steps + 1];
            this.x[0] = x;
            this.y[0] = y;
            this.z[0] = z;
            length = 1;
            this.steps = steps;
            this.born = born;
            this.yawDirection = yawDirection;
            this.pitch = pitch;
        }

        void grow(float now, int pauseStep) {
            if (steps == 0) {
                if (!finished) {
                    finished = true;
                    finishedAt = now;
                }
                return;
            }
            if (pause > 0) {
                pause = Math.max(0, pause - pauseStep);
                return;
            }
            int previousPitch = pitch;
            for (int tries = 0; tries < 150 && Math.abs(pitch - previousPitch) != 90; tries++) {
                pitch = 90 * (random.nextInt(4) - 2);
            }
            int previousYaw = yawDirection;
            for (int tries = 0; tries < 5 && Math.abs(yawDirection - previousYaw) != 90; tries++) {
                yawDirection = 90 * random.nextInt(4);
            }
            pause = pauseMax = random.nextInt(3);
            int run = Math.max(1, pause);
            int last = length - 1;
            int dx = 0;
            int dy = 0;
            int dz = 0;
            if (pitch != 0) {
                dy = (int) Math.round(Math.sin(Math.toRadians(pitch)) * run);
            } else {
                dx = (int) Math.round(-Math.sin(Math.toRadians(yawDirection)) * run);
                dz = (int) Math.round(Math.cos(Math.toRadians(yawDirection)) * run);
            }
            x[length] = x[last] + dx;
            y[length] = y[last] + dy;
            z[length] = z[last] + dz;
            length++;
            steps--;
        }
    }
}
