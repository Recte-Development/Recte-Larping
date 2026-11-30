package cc.recte.gui.menu;

import cc.recte.Recte;
import cc.recte.gui.anim.Easing;
import cc.recte.gui.render.Canvas;
import cc.recte.platform.FontRole;
import cc.recte.theme.Colors;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The reference's launch screen, played the first time the main menu opens in a session: the logo assembles as a
 * spinning, shaded cloud of ASCII characters on black, a tagline types in and "click to enter" pulses. Entering
 * spirals the characters away over the menu. The logo's shape comes from a 180 by 180 mask; without it the menu
 * opens directly.
 */
final class AsciiIntro {
    private static final Logger LOGGER = LogManager.getLogger(Recte.NAME);
    /** 180 lines of 180 '0' or '1' characters, top row first; '1' where the logo covers the pixel. */
    static final String MASK_PATH = "/assets/recte/menu/logo-mask.txt";
    private static final int MASK_SIZE = 180;
    private static final int COLUMNS = 176;
    private static final int ROWS = 112;
    /** The intro is laid out on a 960 by 600 canvas, scaled to fit the screen and centered. */
    private static final float CANVAS_WIDTH = 960f;
    private static final float CANVAS_HEIGHT = 600f;
    private static final float CENTER_X = 480f;
    private static final float CENTER_Y = 236f;
    private static final String RAMP = ".:-=+*#%@";
    private static final double FREEZE_SECONDS = 4.45;
    private static final double BUILD_SECONDS = 4.85;
    private static final double EXIT_SECONDS = 1.16;
    private static final float GLYPH_WIDTH = 3.2096f;
    private static final float GLYPH_HEIGHT = 4.86f;
    private static final double[] LIGHT = normalize(-0.34, -0.48, 0.81);

    private static boolean playedThisSession;
    private static float[] cloud;

    private final String tagline;
    private final long startNanos = System.nanoTime();
    private final float[] depth = new float[COLUMNS * ROWS];
    private final float[] shade = new float[COLUMNS * ROWS];
    private final boolean[] filled = new boolean[COLUMNS * ROWS];
    private boolean frozen;
    private double enteredAt = -1.0;
    private long exitStartNanos;

    private AsciiIntro(String tagline) {
        this.tagline = tagline;
    }

    /** The intro if this session has not shown it yet and the logo mask is available, else null. */
    static AsciiIntro firstOfSession(String tagline) {
        if (playedThisSession) {
            return null;
        }
        playedThisSession = true;
        return replay(tagline);
    }

    /** A fresh intro, or null without the logo mask. */
    static AsciiIntro replay(String tagline) {
        return loadCloud().length == 0 ? null : new AsciiIntro(tagline);
    }

    private static float[] loadCloud() {
        if (cloud == null) {
            boolean[][] mask = readMask();
            cloud = mask == null ? new float[0] : pointCloud(mask);
        }
        return cloud;
    }

    private static boolean[][] readMask() {
        try (InputStream in = AsciiIntro.class.getResourceAsStream(MASK_PATH)) {
            if (in == null) {
                LOGGER.warn("{} is missing, so the main menu opens without its ASCII intro", MASK_PATH);
                return null;
            }
            List<String> lines = new ArrayList<String>();
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (!line.trim().isEmpty()) {
                    lines.add(line.trim());
                }
            }
            return parseMask(lines);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + MASK_PATH, e);
        }
    }

    static boolean[][] parseMask(List<String> lines) {
        if (lines.size() != MASK_SIZE) {
            throw new IllegalStateException(MASK_PATH + " has " + lines.size() + " rows, expected " + MASK_SIZE);
        }
        boolean[][] mask = new boolean[MASK_SIZE][MASK_SIZE];
        for (int y = 0; y < MASK_SIZE; y++) {
            String line = lines.get(y);
            if (line.length() != MASK_SIZE || !line.matches("[01]+")) {
                throw new IllegalStateException(MASK_PATH + " row " + (y + 1) + " is not " + MASK_SIZE + " characters of 0 and 1");
            }
            for (int x = 0; x < MASK_SIZE; x++) {
                mask[y][x] = line.charAt(x) == '1';
            }
        }
        return mask;
    }

    /**
     * Points on the logo's surface as (x, y, z, normal x, normal y, normal z): a front face, a back face and, along
     * the outline, walls between them. Every other pixel in each direction is enough for the 176 by 112 cells.
     */
    static float[] pointCloud(boolean[][] mask) {
        List<float[]> points = new ArrayList<float[]>();
        for (int y = 0; y < MASK_SIZE; y += 2) {
            for (int x = 0; x < MASK_SIZE; x += 2) {
                if (!mask[y][x]) {
                    continue;
                }
                float pointX = (x - 89.5f) * 1.78f;
                float pointY = (y - 89.5f) * 1.78f;
                float normalX = covered(mask, x - 2, y) - covered(mask, x + 2, y);
                float normalY = covered(mask, x, y - 2) - covered(mask, x, y + 2);
                double[] front = normalize(normalX, normalY, 1.0);
                points.add(new float[]{pointX, pointY, 10f, (float) front[0], (float) front[1], (float) front[2]});
                points.add(new float[]{pointX, pointY, -10f, 0f, 0f, -1f});
                boolean edge = covered(mask, x - 1, y) == 0 || covered(mask, x + 1, y) == 0
                        || covered(mask, x, y - 1) == 0 || covered(mask, x, y + 1) == 0;
                if (edge) {
                    float length = (float) Math.max(1.0, Math.hypot(normalX, normalY));
                    for (int z = -8; z <= 8; z += 4) {
                        points.add(new float[]{pointX, pointY, z, normalX / length, normalY / length, 0f});
                    }
                }
            }
        }
        float[] packed = new float[points.size() * 6];
        for (int i = 0; i < points.size(); i++) {
            System.arraycopy(points.get(i), 0, packed, i * 6, 6);
        }
        return packed;
    }

    private static int covered(boolean[][] mask, int x, int y) {
        return x >= 0 && y >= 0 && x < MASK_SIZE && y < MASK_SIZE && mask[y][x] ? 1 : 0;
    }

    boolean isExiting() {
        return enteredAt >= 0.0;
    }

    /** Starts the exit; returns false if it was already running, meaning the caller should skip it. */
    boolean enter() {
        if (isExiting()) {
            return false;
        }
        enteredAt = Math.min(introSeconds(), BUILD_SECONDS + 2.0);
        exitStartNanos = System.nanoTime();
        return true;
    }

    private double introSeconds() {
        return (System.nanoTime() - startNanos) / 1e9;
    }

    /** True once the exit has finished; the caller then drops the intro. */
    boolean isFinished() {
        return isExiting() && (System.nanoTime() - exitStartNanos) / 1e9 >= EXIT_SECONDS;
    }

    /** Draws the intro, or its exit over whatever the caller drew first. */
    void render(Canvas canvas, int width, int height) {
        double exit = isExiting() ? (System.nanoTime() - exitStartNanos) / 1e9 : -1.0;
        double seconds = isExiting() ? enteredAt : introSeconds();
        double backdrop = exit < 0.0 ? 1.0 : 1.0 - Easing.SMOOTHERSTEP.apply((exit - 0.4) / 0.7);
        if (backdrop > 0.0) {
            canvas.rect(0f, 0f, width, height, Colors.withAlpha(0xFF000000, backdrop));
        }
        float scale = Math.min(width / CANVAS_WIDTH, height / CANVAS_HEIGHT);
        canvas.pushTransform();
        canvas.translate((width - CANVAS_WIDTH * scale) / 2f, (height - CANVAS_HEIGHT * scale) / 2f);
        canvas.scale(scale, scale);
        Glyphs glyphs = new Glyphs(canvas, exit);
        drawLogo(glyphs, seconds);
        drawSparkles(glyphs, seconds);
        drawTagline(glyphs, seconds);
        drawPrompt(glyphs, seconds);
        if (exit >= 0.0) {
            double flash = Easing.SMOOTHSTEP.apply((exit - 0.88) / 0.09) * (1.0 - Easing.SMOOTHSTEP.apply((exit - 0.99) / 0.13));
            if (flash > 0.0) {
                glyphs.draw(FontRole.ASCII_GLYPH, '+', CENTER_X, CENTER_Y, 1.0, tone(flash * 0.7, 1.0, 0.15), false);
            }
        }
        canvas.popTransform();
    }

    private void drawLogo(Glyphs glyphs, double seconds) {
        double assembly = Easing.SMOOTHERSTEP.apply((seconds - 0.15) / 2.75);
        double chaos = 1.0 - Easing.SMOOTHERSTEP.apply((seconds - 1.9) / 1.9);
        if (!frozen) {
            project(seconds, assembly, chaos);
            frozen = seconds >= FREEZE_SECONDS || isExiting();
        }
        double fade = Easing.SMOOTHSTEP.apply((seconds - 0.1) / 0.65);
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                int cell = row * COLUMNS + column;
                if (!filled[cell]) {
                    continue;
                }
                double brightness = shade[cell];
                char character = RAMP.charAt((int) Math.round(clamp01((brightness - 0.15) / 0.84) * 8.0));
                double near = 1.0 - clamp01((depth[cell] + 190.0) / 380.0);
                glyphs.draw(FontRole.ASCII_GLYPH, character, CENTER_X + (column + 0.5f - 88f) * 2.72f,
                        CENTER_Y + (row + 0.5f - 56f) * 4.5f, 1.0, tone(fade, 0.56 + 0.44 * brightness,
                                chaos * (0.32 + 0.4 * near)), false);
            }
        }
    }

    /**
     * Rotates the cloud into place and keeps, per cell, the nearest point and its shade. While chaotic the cloud
     * twists and ripples; a light sweeps across it just before it settles.
     */
    private void project(double seconds, double assembly, double chaos) {
        Arrays.fill(filled, false);
        double zoom = 0.012 + 0.988 * assembly + 0.19 * Math.sin(Math.PI * assembly);
        double yaw = 4.9 * (1.0 - Easing.SMOOTHERSTEP.apply((seconds - 0.22) / 3.52));
        double pitch = chaos * (0.4 + 0.17 * Math.sin(1.4 * seconds));
        double roll = chaos * (-0.72 + 0.28 * Math.sin(0.9 * seconds));
        double cosYaw = Math.cos(yaw);
        double sinYaw = Math.sin(yaw);
        double cosPitch = Math.cos(pitch);
        double sinPitch = Math.sin(pitch);
        double cosRoll = Math.cos(roll);
        double sinRoll = Math.sin(roll);
        double sweep = Easing.SMOOTHSTEP.apply((seconds - 3.0) / 0.35) * (1.0 - Easing.SMOOTHSTEP.apply((seconds - 4.1) / 0.3));
        float[] points = cloud;
        for (int i = 0; i < points.length; i += 6) {
            double pointX = points[i];
            double pointY = points[i + 1];
            double angle = Math.atan2(pointY, pointX);
            double radius = Math.hypot(pointX, pointY);
            double wave = 3.0 * angle + 0.85 * seconds;
            double twisted = angle + chaos * 0.5 * radius / 160.0;
            double reach = radius * (1.0 + 0.18 * chaos * Math.cos(wave));
            double x = reach * Math.cos(twisted) * zoom;
            double y = reach * Math.sin(twisted) * zoom;
            double z = (points[i + 2] + chaos * (65.0 * Math.sin(wave) + 24.0 * Math.cos(radius / 48.0 - 0.8 * seconds))) * zoom;
            double yawX = x * cosYaw + z * sinYaw;
            double yawZ = -x * sinYaw + z * cosYaw;
            double pitchY = y * cosPitch - yawZ * sinPitch;
            double pitchZ = y * sinPitch + yawZ * cosPitch;
            double rollX = yawX * cosRoll - pitchY * sinRoll;
            double rollY = yawX * sinRoll + pitchY * cosRoll;
            double perspective = 680.0 / (680.0 - pitchZ);
            double screenX = rollX * perspective;
            double screenY = rollY * perspective;
            int column = (int) Math.floor(screenX / 2.72 + 88.0);
            int row = (int) Math.floor(screenY / 4.5 + 56.0);
            if (column < 0 || row < 0 || column >= COLUMNS || row >= ROWS) {
                continue;
            }
            int cell = row * COLUMNS + column;
            if (filled[cell] && pitchZ <= depth[cell]) {
                continue;
            }
            double ripple = chaos * 0.45 * Math.sin(wave);
            double normalX = points[i + 3] + ripple * Math.cos(angle);
            double normalY = points[i + 4] + ripple * Math.sin(angle);
            double normalZ = points[i + 5];
            double turnedX = normalX * cosYaw + normalZ * sinYaw;
            double turnedZ = -normalX * sinYaw + normalZ * cosYaw;
            double tiltedY = normalY * cosPitch - turnedZ * sinPitch;
            double tiltedZ = normalY * sinPitch + turnedZ * cosPitch;
            double length = Math.max(1e-6, Math.sqrt(turnedX * turnedX + tiltedY * tiltedY + tiltedZ * tiltedZ));
            double lit = (turnedX * LIGHT[0] + tiltedY * LIGHT[1] + tiltedZ * LIGHT[2]) / length;
            double band = 0.23 * (1.0 - Easing.SMOOTHSTEP.apply(Math.abs(screenX + 0.35 * screenY - (seconds - 3.45) * 460.0) / 42.0)) * sweep;
            filled[cell] = true;
            depth[cell] = (float) pitchZ;
            shade[cell] = (float) Math.min(1.0, 0.27 + 0.66 * Math.max(0.0, lit) + band);
        }
    }

    private static void drawSparkles(Glyphs glyphs, double seconds) {
        if (seconds >= 3.3) {
            return;
        }
        double alpha = 0.19 * Easing.SMOOTHSTEP.apply((seconds - 0.35) / 0.7) * (1.0 - Easing.SMOOTHSTEP.apply((seconds - 2.1) / 1.1));
        double spread = Easing.SMOOTHSTEP.apply((seconds - 0.3) / 1.4);
        for (int i = 0; i < 96; i++) {
            double angle = i * 2.3999632297 + 0.21 * seconds;
            double radius = (38.0 + 1.8 * i) * spread;
            glyphs.draw(FontRole.ASCII_GLYPH, i % 4 == 0 ? '+' : '.', CENTER_X + (float) (Math.cos(angle) * radius),
                    CENTER_Y + (float) (Math.sin(angle) * radius * 0.8), 1.0, tone(alpha, 0.67, 0.45), false);
        }
    }

    /** The tagline, each character rising into place a little after the one before. */
    private void drawTagline(Glyphs glyphs, double seconds) {
        FontRole font = FontRole.ASCII_TAGLINE;
        float left = CENTER_X - glyphs.canvas.width(font, tagline) / 2f;
        for (int i = 0; i < tagline.length(); i++) {
            char character = tagline.charAt(i);
            float advance = glyphs.canvas.width(font, tagline.substring(0, i));
            float characterWidth = glyphs.canvas.width(font, String.valueOf(character));
            double shown = Easing.SMOOTHSTEP.apply((seconds - 3.78 - 0.024 * i) / 0.6);
            glyphs.draw(font, character, left + advance + characterWidth / 2f, 438f + (float) (6.0 * (1.0 - shown)), 1.0,
                    tone(shown, 0.93, 0.0), true);
        }
    }

    /** "click to enter", fading in once the logo has settled and then gently pulsing. */
    private static void drawPrompt(Glyphs glyphs, double seconds) {
        String prompt = "click to enter";
        double alpha = Easing.SMOOTHSTEP.apply((seconds - BUILD_SECONDS) / 0.65)
                * (0.57 + 0.07 * Math.sin((seconds - BUILD_SECONDS) * 1.25));
        FontRole font = FontRole.ASCII_PROMPT;
        float left = CENTER_X - glyphs.canvas.width(font, prompt) / 2f;
        for (int i = 0; i < prompt.length(); i++) {
            float advance = glyphs.canvas.width(font, prompt.substring(0, i));
            float characterWidth = glyphs.canvas.width(font, prompt.substring(i, i + 1));
            glyphs.draw(font, prompt.charAt(i), left + advance + characterWidth / 2f, 496f, 1.0,
                    tone(alpha, 0.85, 0.0), true);
        }
    }

    /** White, turning slightly blue as {@code cool} rises toward 1, at the given alpha. */
    static int tone(double alpha, double luminance, double cool) {
        int red = (int) (255.0 * luminance * (1.0 - 0.22 * cool));
        int green = (int) (255.0 * luminance * (1.0 - 0.14 * cool));
        int blue = (int) (255.0 * luminance);
        return Colors.withAlpha(red << 16 | green << 8 | blue, alpha);
    }

    private static double clamp01(double value) {
        return value < 0.0 ? 0.0 : value > 1.0 ? 1.0 : value;
    }

    private static double[] normalize(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / length, y / length, z / length};
    }

    /**
     * Draws characters centered on canvas points. During the exit, logo characters spin, tilt and burst away from
     * the center in six sectors while shrinking and fading; text characters spread, rise and fade.
     */
    private static final class Glyphs {
        final Canvas canvas;
        private final double exit;
        private final double gone;
        private final double pop;
        private final double swirl;
        private final double fade;
        private final double redShift;

        Glyphs(Canvas canvas, double exit) {
            this.canvas = canvas;
            this.exit = exit;
            double t = Math.max(0.0, exit);
            gone = Easing.SMOOTHERSTEP.apply((t - 0.16) / 0.82);
            pop = 0.035 * Math.sin(Math.PI * clamp01(t / 0.22));
            swirl = Easing.SMOOTHSTEP.apply((t - 0.08) / 0.44) * (1.0 - gone);
            fade = 1.0 - Easing.SMOOTHSTEP.apply((t - 0.86) / 0.25);
            redShift = 0.18 * Easing.SMOOTHSTEP.apply((t - 0.15) / 0.55);
        }

        void draw(FontRole font, char character, float centerX, float centerY, double size, int argb, boolean text) {
            if (Colors.alpha(argb) == 0 || character == ' ') {
                return;
            }
            if (exit < 0.0) {
                put(font, character, centerX, centerY, size, argb);
            } else if (text) {
                boolean prompt = centerY > 470f;
                double rise = Easing.SMOOTHSTEP.apply(exit / 0.3);
                double alpha = Colors.alpha(argb) / 255.0 * (1.0 - Easing.SMOOTHSTEP.apply(exit / (prompt ? 0.13 : 0.23)));
                put(font, character, CENTER_X + (centerX - CENTER_X) * (float) (1.0 + rise * 0.055),
                        centerY - (float) (7.0 * rise), size, Colors.withAlpha(argb, alpha));
            } else {
                burst(font, character, centerX, centerY, size, argb);
            }
        }

        private void burst(FontRole font, char character, float centerX, float centerY, double size, int argb) {
            double x = centerX - CENTER_X;
            double y = centerY - CENTER_Y;
            double radius = Math.hypot(x, y);
            double angle = Math.atan2(y, x);
            double sector = Math.floor((angle + Math.PI / 6.0) / (Math.PI / 3.0)) * (Math.PI / 3.0);
            double spin = gone * 2.75 + swirl * 0.1;
            double shrink = (1.0 + pop) * Math.pow(1.0 - gone, 0.87);
            double bulge = swirl * radius * (0.72 * Math.sin(sector) + 0.22 * Math.sin(3.0 * angle));
            double tilt = swirl * 0.82;
            double tiltedX = x * Math.cos(tilt) + bulge * Math.sin(tilt);
            double tiltedZ = -x * Math.sin(tilt) + bulge * Math.cos(tilt);
            double tiltedY = y * (1.0 - swirl * 0.1) - tiltedZ * swirl * 0.2;
            double perspective = 680.0 / (680.0 - tiltedZ);
            double movedX = (tiltedX * Math.cos(spin) - tiltedY * Math.sin(spin)) * shrink * perspective;
            double movedY = (tiltedX * Math.sin(spin) + tiltedY * Math.cos(spin)) * shrink * perspective;
            double push = Math.sin(Math.PI * gone) * swirl * 11.0;
            movedX += Math.cos(sector + spin) * push;
            movedY += Math.sin(sector + spin) * push;
            double alpha = Colors.alpha(argb) / 255.0 * fade;
            int red = (int) ((argb >> 16 & 0xFF) * (1.0 - redShift));
            int green = (int) ((argb >> 8 & 0xFF) * (1.0 - redShift * 0.45));
            int shifted = Colors.withAlpha(red << 16 | green << 8 | argb & 0xFF, alpha);
            double shrunk = size * (1.0 - 0.5 * gone);
            double ghost = Math.sin(Math.PI * gone) * 0.18;
            if (ghost > 0.012) {
                put(font, character, CENTER_X + (float) (movedX + movedY * 0.035), CENTER_Y + (float) (movedY - movedX * 0.035),
                        shrunk, Colors.withAlpha(shifted, alpha * ghost));
            }
            put(font, character, CENTER_X + (float) movedX, CENTER_Y + (float) movedY, shrunk, shifted);
        }

        private void put(FontRole font, char character, float centerX, float centerY, double size, int argb) {
            if (Colors.alpha(argb) == 0) {
                return;
            }
            String glyph = String.valueOf(character);
            float halfWidth = canvas.width(font, glyph) / 2f;
            float halfHeight = canvas.lineHeight(font) / 2f;
            if (size == 1.0) {
                canvas.text(font, glyph, centerX - halfWidth, centerY - halfHeight, argb);
                return;
            }
            canvas.pushTransform();
            canvas.translate(centerX, centerY);
            canvas.scale((float) size, (float) size);
            canvas.text(font, glyph, -halfWidth, -halfHeight, argb);
            canvas.popTransform();
        }
    }
}
