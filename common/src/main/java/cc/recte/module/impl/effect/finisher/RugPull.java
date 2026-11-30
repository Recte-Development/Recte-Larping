package cc.recte.module.impl.effect.finisher;

import cc.recte.module.impl.effect.Avatar;
import cc.recte.module.impl.effect.BodyPart;
import cc.recte.module.impl.effect.Colors;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectSound;
import cc.recte.module.impl.effect.HitParticles;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.Sprite;

import java.util.Locale;

/**
 * A trading chart rises on a board behind the victim, who bobs on a rug while the price pumps from $0 to $1,000
 * and bills fly off the line. Then a red candle crashes from the top of the chart through the floor, the rug is
 * yanked away, the victim tips over and sinks, the balance plunges to -$67,000 and a headline falls from the sky to
 * float in front of the chart.
 */
public final class RugPull extends Finisher {
    public static final int PRIMARY = 0xFF35F08A;
    public static final int SECONDARY = 0xFFFF3B48;
    static final float CRASH = 2.6f;
    /** When the red candle reaches the floor and breaks through. */
    private static final float BREAK = 2.82f;
    private static final float DURATION = 6.4f;
    /** The balance turns from gain to loss whatever colors are chosen; the loss also colors the headline. */
    private static final int GAIN = PRIMARY;
    private static final int LOSS = SECONDARY;
    /** What the chart and its candles fade toward once it has crashed. */
    private static final int DEAD = 0xFF5D6673;
    private static final int GRID = 0xFFC9D6E6;
    private static final int AXIS_LABEL = 0xFF9AA6B6;
    private static final int SUBTITLE = 0xFFF2F4F8;
    private static final int RUG = 0xFFE2B24C;
    private static final int RUG_BORDER = 0xFFA1212C;
    private static final int FRINGE = 0xFFF3E6C4;
    private static final int RUBBLE = 0xFF2A2024;
    private static final int EMBER = 0xFFFFD2D2;
    /** The board stands this far behind the victim as the viewer sees it; its chart runs across and up from here. */
    private static final double BOARD_BACK = 0.45;
    private static final double CHART_LEFT = -2.35;
    private static final double CHART_WIDTH = 2.03;
    private static final double CHART_BASE = 0.6;
    private static final double CHART_RISE = 2.7;
    /** The top of the chart, where the red candle starts, and how far below the floor it ends. */
    private static final double PEAK_X = -0.32;
    private static final double PEAK_Y = 3.3;
    private static final double SINK = 1.9;
    private static final int SEGMENTS = 48;
    private static final int CANDLES = 12;
    private static final int BILLS = 16;
    private static final int CRACKS = 7;
    private static final int RUBBLE_PIECES = 18;

    private final double[] chartX = new double[SEGMENTS + 1];
    private final double[] chartY = new double[SEGMENTS + 1];
    private final double[] wickUp = new double[CANDLES];
    private final double[] wickDown = new double[CANDLES];
    private final float[] billLaunch = new float[BILLS];
    private final float[] billDrift = new float[BILLS];
    private final float[] billSpin = new float[BILLS];
    private final float[] crackAngle = new float[CRACKS];
    private final float[] crackLength = new float[CRACKS];
    private final float[] rubbleAngle = new float[RUBBLE_PIECES];
    private final float[] rubbleSpeed = new float[RUBBLE_PIECES];
    private final float[] rubbleLift = new float[RUBBLE_PIECES];
    private final double[] scratch = new double[60];
    private final double[] at = new double[2];
    /** The board turns toward the eye, following it smoothly. */
    private double facing = Double.NaN;
    private float facingAge;
    private float rightX, rightZ;
    private float normalX, normalZ;

    public RugPull(int victimId, Avatar avatar, long seed, int primary, int secondary) {
        super(victimId, avatar, seed, primary, secondary);
        cue(0.7f, EffectSound.NOTE_CHIME, 0.75f);
        cue(1.1f, EffectSound.NOTE_CHIME, 0.9f);
        cue(1.45f, EffectSound.NOTE_CHIME, 1.05f);
        cue(1.75f, EffectSound.NOTE_CHIME, 1.25f);
        cue(2f, EffectSound.NOTE_CHIME, 1.5f);
        cue(2.3f, EffectSound.ORB_PICKUP, 1.6f);
        cue(CRASH, EffectSound.NOTE_BASS, 0.5f);
        cue(2.64f, EffectSound.NOTE_DIDGERIDOO, 0.5f);
        cue(BREAK, EffectSound.MACE_SMASH, 0.8f);
        cue(3.25f, EffectSound.VILLAGER_NO, 0.85f);
        double rise = Math.exp(2.4) - 1;
        double[] phase = {TWO_PI * random(15000), TWO_PI * random(15001), TWO_PI * random(15002)};
        for (int i = 0; i <= SEGMENTS; i++) {
            double u = (double) i / SEGMENTS;
            double wobble = 0.5 * Math.sin(5 * Math.PI * u + phase[0]) + 0.25 * Math.sin(9 * Math.PI * u + phase[1])
                    + 0.17 * Math.sin(15 * Math.PI * u + phase[2]);
            chartX[i] = CHART_LEFT + CHART_WIDTH * u;
            chartY[i] = CHART_BASE + CHART_RISE * (Math.exp(2.4 * u) - 1) / rise
                    + 0.16 * wobble * Math.sin(Math.PI * u);
        }
        for (int c = 0; c < CANDLES; c++) {
            wickUp[c] = 0.03 + 0.07 * random(15100 + c);
            wickDown[c] = 0.03 + 0.07 * random(15200 + c);
        }
        for (int k = 0; k < BILLS; k++) {
            billLaunch[k] = 0.7f + 1.55f * k / (BILLS - 1) + 0.08f * random(15300 + k);
            billDrift[k] = 2 * random(15400 + k) - 1;
            billSpin[k] = TWO_PI * random(15500 + k);
        }
        for (int k = 0; k < CRACKS; k++) {
            crackAngle[k] = (k + 0.6f * random(15600 + k)) * TWO_PI / CRACKS;
            crackLength[k] = 0.9f + 0.8f * random(15700 + k);
        }
        for (int k = 0; k < RUBBLE_PIECES; k++) {
            rubbleAngle[k] = TWO_PI * random(15800 + k);
            rubbleSpeed[k] = 0.9f + 1.4f * random(15900 + k);
            rubbleLift[k] = 2.6f + 2.4f * random(16000 + k);
        }
    }

    @Override
    public float duration() {
        return DURATION;
    }

    @Override
    public EffectSound openingSound() {
        return EffectSound.NOTE_CHIME;
    }

    @Override
    void paint(Paint p, float t) {
        face(p.frame, t);
        drawVictim(p, t);
        float closing = smooth((DURATION - t) / 0.8f);
        float shown = smooth(t / 0.4f) * closing * p.fade;
        if (shown > 0.001f) {
            float crashed = smooth((t - CRASH) / 0.6f);
            int line = Colors.lerp(primary, DEAD, 0.7f * crashed);
            drawGrid(p, shown);
            drawArea(p, t, line, shown * (1f - 0.6f * crashed));
            drawCandles(p, t, crashed, shown);
            drawRug(p, t, p.fade * closing);
            drawRubble(p, t, p.fade * closing);
            drawBills(p, t, p.fade * closing);
            drawLine(p, t, line, shown);
            drawPriceLine(p, t, line, shown);
            drawCrash(p, t, shown);
            drawImpact(p, t, closing);
        }
        drawLabels(p, t, shown);
    }

    /** The balance shown at age {@code t}: up the chart to $1,000, then down to -$67,000 after the crash. */
    static long balance(float t, double chartHeight) {
        if (t < CRASH) {
            return Math.round(1000 * Math.max(0, Math.min(1, (chartHeight - CHART_BASE) / CHART_RISE)));
        }
        float fall = Math.min(1f, (t - CRASH) / 0.65f);
        return Math.round(1000 - 68000 * (1 - Math.pow(1 - fall, 3)));
    }

    /** Dollars with thousands separators, a minus sign before the dollar sign: "-$67,000". */
    static String money(long dollars) {
        return (dollars < 0 ? "-$" : "$") + String.format(Locale.ROOT, "%,d", Math.abs(dollars));
    }

    /**
     * Turns the board about the vertical toward the eye, easing after it as it moves. The board's normal points
     * toward the eye and its right axis across, both level.
     */
    private void face(EffectFrame frame, float t) {
        double dx = frame.cameraX - originX;
        double dz = frame.cameraZ - originZ;
        double toward = dx * dx + dz * dz < 1e-6 ? (Double.isNaN(facing) ? yaw : facing) : Math.atan2(dx, dz);
        if (Double.isNaN(facing) || t < facingAge) {
            facing = toward;
        } else {
            double turn = Math.IEEEremainder(toward - facing, 2 * Math.PI);
            facing += turn * (1 - Math.exp(-Math.min(0.25f, t - facingAge) * 9));
        }
        facingAge = t;
        normalX = (float) Math.sin(facing);
        normalZ = (float) Math.cos(facing);
        rightX = normalZ;
        rightZ = -normalX;
    }

    private double boardX(double across) {
        return originX - normalX * BOARD_BACK + rightX * across;
    }

    private double boardZ(double across) {
        return originZ - normalZ * BOARD_BACK + rightZ * across;
    }

    private float progress(float t) {
        return smooth((t - 0.35f) / 1.95f);
    }

    /** The chart's head at age {@code t}, across and up the board, into {@link #at}. */
    private void head(float t) {
        double reach = progress(t) * SEGMENTS;
        int i = Math.min(SEGMENTS - 1, (int) Math.floor(reach));
        double f = reach - i;
        at[0] = chartX[i] + (chartX[i + 1] - chartX[i]) * f;
        at[1] = chartY[i] + (chartY[i + 1] - chartY[i]) * f;
    }

    private double chartHeightAt(double reach) {
        int i = Math.min(SEGMENTS - 1, (int) Math.floor(reach));
        return chartY[i] + (chartY[i + 1] - chartY[i]) * (reach - i);
    }

    /** How far the red candle has fallen: 0 to 1 from the chart top to the floor, then on to 2 below it. */
    private static float crashDepth(float t) {
        if (t < CRASH) {
            return 0f;
        }
        if (t < BREAK) {
            float f = (t - CRASH) / (BREAK - CRASH);
            return f * f;
        }
        return 1f + Math.min(1f, (t - BREAK) / 0.18f);
    }

    /** The victim bobs on the rug as the price climbs, then tips over backward with the rug and sinks. */
    private void drawVictim(Paint p, float t) {
        float bob = smooth((t - 0.35f) / 0.5f) * smooth((CRASH - t) / 0.15f);
        float hop = 0.035f * Math.abs((float) Math.sin((t - 0.35f) * Math.PI * 2.6f)) * bob;
        float tip = t < CRASH ? 0f : 1.35f * square(Math.min(1f, (t - CRASH) / 0.32f));
        float arms = 0.26f * smooth((t - 0.35f) / 0.5f) + 0.7f * smooth((t - CRASH) / 0.25f);
        float slide = 0.35f * smooth((t - CRASH) / 0.3f);
        float sink = t < BREAK ? 0f : Math.min(2.8f, 6.5f * square(t - BREAK));
        float alpha = 1f - smooth((t - BREAK - 0.3f) / 0.45f);
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            double behind = restY[i] * Math.sin(tip) - slide;
            float raise = part == BodyPart.RIGHT_ARM ? -arms : part == BodyPart.LEFT_ARM ? arms : 0f;
            part(p, part, originX + restX[i] + behind * Math.sin(yaw),
                    originY + restY[i] * Math.cos(tip) + hop - sink, originZ + restZ[i] - behind * Math.cos(yaw),
                    tip, 0f, raise, 1f, alpha, 0f);
        }
    }

    private void drawGrid(Paint p, float shown) {
        float appear = smooth((shown - 0.3f) / 0.7f);
        int faint = Colors.scaleAlpha(GRID, 0.075f * shown * appear);
        for (int k = 0; k <= 4; k++) {
            double y = originY + CHART_BASE + CHART_RISE * k / 4;
            boardStrip(p, -2.58, y, 1.08, y, 0.012f, faint, faint);
        }
        for (int k = 0; k <= 5; k++) {
            double across = CHART_LEFT + 3.47 * k / 5;
            boardStrip(p, across, originY + 0.2, across, originY + 3.5, 0.012f, faint, faint);
        }
        int axis = Colors.scaleAlpha(GRID, 0.22f * shown * appear);
        boardStrip(p, 1.12, originY + 0.2, 1.12, originY + 3.5, 0.016f, axis, axis);
    }

    /** The area under the chart line, fading toward the bottom of the board. */
    private void drawArea(Paint p, float t, int color, float alpha) {
        if (t < 0.35f || alpha <= 0.001f) {
            return;
        }
        double reach = progress(t) * SEGMENTS;
        int top = Colors.scaleAlpha(color, 0.3f * alpha);
        int clear = color & 0x00FFFFFF;
        double floor = originY + 0.16;
        for (int k = 0; k < SEGMENTS && k < reach; k++) {
            double f = Math.min(1, reach - k);
            double x1 = chartX[k] + (chartX[k + 1] - chartX[k]) * f;
            double y1 = chartY[k] + (chartY[k + 1] - chartY[k]) * f;
            p.mesh.quad(Mesh.Layer.ALPHA, boardX(chartX[k]), floor, boardZ(chartX[k]), clear,
                    boardX(x1), floor, boardZ(x1), clear, boardX(x1), originY + y1, boardZ(x1), top,
                    boardX(chartX[k]), originY + chartY[k], boardZ(chartX[k]), top);
        }
    }

    /** Twelve candles, four chart segments each, rising or falling with the chart and graying after the crash. */
    private void drawCandles(Paint p, float t, float crashed, float shown) {
        if (t < 0.35f) {
            return;
        }
        double reach = progress(t) * SEGMENTS;
        double spacing = CHART_WIDTH / CANDLES;
        double half = spacing * 0.31;
        for (int c = 0; c < CANDLES; c++) {
            int first = c * 4;
            if (reach <= first) {
                break;
            }
            int last = Math.min(first + 4, SEGMENTS);
            double upto = Math.min(reach, last);
            double open = chartY[first];
            double close = chartHeightAt(upto);
            double high = Math.max(open, close);
            double low = Math.min(open, close);
            for (int k = first + 1; k < upto; k++) {
                high = Math.max(high, chartY[k]);
                low = Math.min(low, chartY[k]);
            }
            // A finished candle's wicks keep growing a little after the chart moves on.
            double wicks = reach < last ? 1 : smooth((float) ((reach - last) / 2 + 0.5));
            high += wickUp[c] * wicks;
            low -= wickDown[c] * wicks;
            double center = CHART_LEFT + spacing * (c + 0.5);
            int color = Colors.lerp(close >= open ? primary : secondary, DEAD, 0.65f * crashed);
            float alpha = shown * (0.55f + 0.2f * (1f - crashed));
            int wick = Colors.scaleAlpha(color, 0.8f * alpha);
            boardStrip(p, center, originY + low, center, originY + high, 0.018f, wick, wick);
            double bottom = Math.min(open, close);
            double topY = Math.max(Math.max(open, close), bottom + 0.02);
            boardQuad(p, Mesh.Layer.ALPHA, center - half, originY + bottom, center + half, originY + topY,
                    Colors.scaleAlpha(color, alpha), Colors.scaleAlpha(color, alpha));
        }
    }

    /** The rug under the victim: it lies flat, then is yanked away along their facing, rippling as it goes. */
    private void drawRug(Paint p, float t, float visibility) {
        float laid = smooth(t / 0.5f);
        float alpha = visibility * laid * (1f - smooth((t - CRASH - 0.25f) / 0.3f));
        if (alpha <= 0.002f) {
            return;
        }
        float aheadX = (float) -Math.sin(yaw);
        float aheadZ = (float) Math.cos(yaw);
        float acrossX = (float) Math.cos(yaw);
        float acrossZ = (float) Math.sin(yaw);
        float pulled = t < CRASH ? 0f : 11f * square(t - CRASH) + 0.4f * (t - CRASH);
        float ripple = t < CRASH ? 0f : 0.5f * (float) Math.sin(Math.min(1f, (t - CRASH) / 0.45f) * Math.PI);
        float near = -0.775f + pulled;
        float far = near + 1.55f * laid;
        double y = originY + 0.012;
        rugStrip(p, y, aheadX, aheadZ, acrossX, acrossZ, near, far, ripple, 0.525f, Colors.scaleAlpha(RUG, alpha));
        rugStrip(p, y + 0.002, aheadX, aheadZ, acrossX, acrossZ, near + 0.09f, far - 0.09f, ripple, 0.435f,
                Colors.scaleAlpha(Colors.lerp(RUG_BORDER, 0xFF000000, 0.2f), alpha));
        rugStrip(p, y + 0.004, aheadX, aheadZ, acrossX, acrossZ, near + 0.15f, far - 0.15f, ripple, 0.375f,
                Colors.scaleAlpha(RUG_BORDER, alpha));
        float middle = (near + far) * 0.5f;
        float size = 0.22f * laid;
        double cy = y + 0.006 + ripple * 0.675;
        double cx = originX + aheadX * middle;
        double cz = originZ + aheadZ * middle;
        int rug = Colors.scaleAlpha(RUG, alpha);
        p.mesh.quad(Mesh.Layer.ALPHA, cx + aheadX * size, cy, cz + aheadZ * size, rug,
                cx + acrossX * size * 0.7, cy, cz + acrossZ * size * 0.7, rug,
                cx - aheadX * size, cy, cz - aheadZ * size, rug,
                cx - acrossX * size * 0.7, cy, cz - acrossZ * size * 0.7, rug);
        int fringe = Colors.scaleAlpha(FRINGE, 0.9f * alpha);
        for (int end = 0; end < 2; end++) {
            float along = end == 0 ? near : far;
            float lift = end == 0 ? ripple : 0.35f * ripple;
            float out = end == 0 ? -0.1f : 0.1f;
            for (int k = 0; k < 9; k++) {
                float across = (k / 8f - 0.5f) * 0.93f;
                double x0 = originX + aheadX * along + acrossX * across;
                double z0 = originZ + aheadZ * along + acrossZ * across;
                p.mesh.line(Mesh.Layer.ALPHA, Sprite.WHITE, x0, y + lift + 0.008, z0,
                        x0 + aheadX * out, y + lift + 0.008, z0 + aheadZ * out, 0.018f, 0.018f, fringe,
                        fringe & 0x00FFFFFF);
            }
        }
    }

    /** One band of the rug from {@code near} to {@code far} along the facing, its near end lifted by the ripple. */
    private void rugStrip(Paint p, double y, float aheadX, float aheadZ, float acrossX, float acrossZ, float near,
                          float far, float ripple, float half, int argb) {
        if (far - near <= 0.001f) {
            return;
        }
        double nearX = originX + aheadX * near;
        double nearZ = originZ + aheadZ * near;
        double farX = originX + aheadX * far;
        double farZ = originZ + aheadZ * far;
        double nearY = y + ripple;
        double farY = y + 0.35 * ripple;
        p.mesh.quad(Mesh.Layer.ALPHA, nearX - acrossX * half, nearY, nearZ - acrossZ * half, argb,
                nearX + acrossX * half, nearY, nearZ + acrossZ * half, argb,
                farX + acrossX * half, farY, farZ + acrossZ * half, argb,
                farX - acrossX * half, farY, farZ - acrossZ * half, argb);
    }

    /** Chunks of floor thrown up where the candle breaks through. */
    private void drawRubble(Paint p, float t, float visibility) {
        float tau = t - BREAK;
        if (tau < 0f || tau > 1.6f) {
            return;
        }
        for (int k = 0; k < RUBBLE_PIECES; k++) {
            float height = rubbleLift[k] * tau - 4.9f * tau * tau;
            float alpha = height < 0f ? 0f : visibility * smooth((1.6f - tau) / 0.4f);
            if (alpha <= 0.002f) {
                continue;
            }
            float out = rubbleSpeed[k] * tau;
            int color = Colors.lerp(RUBBLE, secondary, 0.35f * random(16300 + k));
            HitParticles.Crystal.draw(p.mesh, Mesh.Layer.ALPHA, scratch, originX + Math.cos(rubbleAngle[k]) * out,
                    originY + height + 0.04, originZ + Math.sin(rubbleAngle[k]) * out,
                    0.06 + 0.05 * random(16400 + k), rubbleAngle[k] + 7 * tau, 9 * tau, 5 * tau,
                    Colors.scaleAlpha(color, alpha));
        }
    }

    /** Bills thrown off the chart as it climbs, drifting out; after the crash they are sucked down under the floor. */
    private void drawBills(Paint p, float t, float visibility) {
        for (int k = 0; k < BILLS; k++) {
            float age = t - billLaunch[k];
            if (age < 0f) {
                continue;
            }
            head(billLaunch[k]);
            float flight = Math.min(age, Math.max(0f, CRASH - billLaunch[k]));
            double across = at[0] + billDrift[k] * 0.35 * flight;
            double out = 0.2 + 0.25 * flight;
            double x = boardX(across) + normalX * out;
            double y = originY + at[1] + 0.45 * flight;
            double z = boardZ(across) + normalZ * out;
            float sucked = t < CRASH ? 0f : smooth((t - CRASH - 0.012f * k) / 0.5f);
            float pull = sucked * sucked;
            x += (originX - x) * pull;
            y += (originY - 0.4 - y) * pull;
            z += (originZ - z) * pull;
            float alpha = visibility * smooth(age / 0.2f) * (1f - smooth((sucked - 0.75f) / 0.25f));
            if (alpha <= 0.002f) {
                continue;
            }
            HitParticles.Bill.draw(p.mesh, Mesh.Layer.ALPHA, scratch, x, y, z, 0.17 * (1 - 0.5 * sucked),
                    billSpin[k] + 2.4 * age + 8 * sucked, 0.4 * Math.sin(3 * age + k), 0.3 * Math.cos(2.3 * age + k),
                    0.6 * Math.sin(6 * age + k), Colors.scaleAlpha(Colors.WHITE, alpha));
        }
    }

    /** The glowing chart line drawn out to its head, which carries a pulsing star until the crash. */
    private void drawLine(Paint p, float t, int color, float alpha) {
        if (t < 0.35f || alpha <= 0.001f) {
            return;
        }
        double reach = progress(t) * SEGMENTS;
        double lastAcross = chartX[0];
        double lastY = originY + chartY[0];
        for (int k = 0; k < SEGMENTS && k < reach; k++) {
            double f = Math.min(1, reach - k);
            double across = chartX[k] + (chartX[k + 1] - chartX[k]) * f;
            double y = originY + chartY[k] + (chartY[k + 1] - chartY[k]) * f;
            p.beam(boardX(lastAcross), lastY, boardZ(lastAcross), boardX(across), y, boardZ(across), 0.055f, 0.055f,
                    alpha, alpha, color, color);
            lastAcross = across;
            lastY = y;
        }
        head(t);
        float pulse = 0.5f + 0.5f * (float) Math.sin(9 * t);
        float lit = t < CRASH ? 1f : 1f - smooth((t - CRASH) / 0.2f);
        double x = boardX(at[0]);
        double y = originY + at[1];
        double z = boardZ(at[0]);
        p.spark(x, y, z, 0.07f + 0.03f * pulse, t, Colors.scaleAlpha(Colors.WHITE, alpha * lit));
        p.spark(x, y, z, 0.16f + 0.05f * pulse, -t, Colors.scaleAlpha(color, 0.55f * alpha * lit));
    }

    /** A dashed line from the price across to the axis: the head's height, then the falling candle's. */
    private void drawPriceLine(Paint p, float t, int color, float shown) {
        if (t < 0.35f) {
            return;
        }
        double from;
        double y;
        if (t < CRASH) {
            head(t);
            from = at[0];
            y = at[1];
        } else {
            from = -0.22;
            y = Math.max(0.18, PEAK_Y * (1 - Math.min(1f, crashDepth(t))));
        }
        int dash = Colors.scaleAlpha(t < CRASH ? color : secondary, 0.45f * shown * smooth((t - 0.35f) / 0.3f));
        for (double across = from + 0.1; across < 1.1; across += 0.18) {
            double end = Math.min(1.1, across + 0.11);
            p.rib(boardX(across), originY + y, boardZ(across), boardX(end), originY + y, boardZ(end), 0.014f, 0.014f,
                    dash, dash);
        }
    }

    /** The red candle: a beam from the chart's top down to the victim and through the floor, its body following. */
    private void drawCrash(Paint p, float t, float shown) {
        if (t < CRASH) {
            return;
        }
        float depth = crashDepth(t);
        double topX = boardX(PEAK_X);
        double topY = originY + PEAK_Y;
        double topZ = boardZ(PEAK_X);
        double markerX;
        double markerY;
        double markerZ;
        if (depth <= 1f) {
            markerX = topX + (originX - topX) * depth;
            markerY = topY + (originY - topY) * depth;
            markerZ = topZ + (originZ - topZ) * depth;
            p.beam(topX, topY, topZ, markerX, markerY, markerZ, 0.085f, 0.085f, shown, shown, secondary, secondary);
        } else {
            markerX = originX;
            markerY = originY - SINK * (depth - 1f);
            markerZ = originZ;
            p.beam(topX, topY, topZ, originX, originY, originZ, 0.085f, 0.085f, shown, shown, secondary, secondary);
            p.beam(originX, originY, originZ, markerX, markerY, markerZ, 0.085f, 0.085f, shown, shown, secondary,
                    secondary);
        }
        // The crash's own candle, a spacing past the chart's end, its body stretching down as the price falls.
        double center = PEAK_X + CHART_WIDTH / CANDLES;
        double half = 0.0609;
        double bottom = Math.max(0.12, PEAK_Y * (1 - Math.min(1f, depth)));
        boardQuad(p, Mesh.Layer.ADDITIVE, center - half, originY + bottom, center + half, topY,
                Colors.scaleAlpha(secondary, 0.55f * shown), Colors.scaleAlpha(secondary, 0.8f * shown));
        if (depth < 1f) {
            p.spark(markerX, markerY, markerZ, 0.14f, 3 * t, Colors.scaleAlpha(Colors.WHITE, shown));
        }
    }

    /** Where the candle breaks through: rings, a lingering glow, cracks running out across the floor and sparks. */
    private void drawImpact(Paint p, float t, float closing) {
        float tau = t - BREAK;
        if (tau < 0f) {
            return;
        }
        float visibility = p.fade * closing;
        double y = originY + 0.03;
        float flash = window(tau, 0f, 0.8f) * visibility;
        p.ring(originX, y, originZ, 0.15f + 3.4f * tau, 0.07f, Colors.scaleAlpha(secondary, flash));
        p.ring(originX, y + 0.005, originZ, 0.1f + 2.2f * tau, 0.02f, Colors.scaleAlpha(Colors.WHITE, 0.6f * flash));
        float glow = smooth(tau / 0.12f) * (1f - smooth((t - 5.2f) / 0.8f)) * visibility;
        p.ring(originX, y, originZ, 0.42f + 0.03f * (float) Math.sin(6 * t), 0.05f,
                Colors.scaleAlpha(secondary, 0.5f * glow));
        float grown = smooth(tau / 0.35f);
        for (int k = 0; glow > 0.001f && k < CRACKS; k++) {
            double lastX = originX;
            double lastZ = originZ;
            for (int j = 1; j <= 4; j++) {
                float f = j / 4f;
                double bend = (random(16200 + k * 8 + j) - 0.5) * 0.5 * f;
                double reach = crackLength[k] * grown * f;
                double x = originX + Math.cos(crackAngle[k] + bend) * reach;
                double z = originZ + Math.sin(crackAngle[k] + bend) * reach;
                float width = 0.05f * (1.2f - f);
                p.beam(lastX, y, lastZ, x, y, z, width, width, 0.85f * glow, 0.85f * glow, secondary, secondary);
                lastX = x;
                lastZ = z;
            }
        }
        burst(p, tau, originX, y + 0.1, originZ, 34, 2.1f, closing, secondary, EMBER);
    }

    /**
     * The axis prices, the balance riding the chart's head and its loss in percent after the crash, and the falling
     * headline in front of the board.
     */
    private void drawLabels(Paint p, float t, float shown) {
        if (shown < 0.01f) {
            return;
        }
        float upX = 0f;
        float upY = 1f;
        float upZ = 0f;
        double front = 0.01;
        String[] axis = {"$0", "$500", "$1K"};
        for (int k = 0; k < 3; k++) {
            float em = 0.26f;
            double across = 1.24 + Glyphs.width(axis[k]) * em * 0.5;
            Glyphs.draw(p.mesh, axis[k], boardX(across) + normalX * front, originY + CHART_BASE + CHART_RISE * k / 2,
                    boardZ(across) + normalZ * front, rightX, 0f, rightZ, upX, upY, upZ, em,
                    Colors.scaleAlpha(AXIS_LABEL, 0.75f * shown));
        }
        head(Math.min(t, CRASH));
        float shake = t < CRASH ? 0f : 0.045f * (1f - smooth((t - 3.25f) / 0.6f));
        double across = at[0] + shake * Math.sin(71 * t);
        double y = originY + at[1] + shake * Math.sin(53 * t + 1.3);
        float crashed = smooth((t - CRASH) / 0.12f);
        float swell = 1f + 0.35f * window(t, CRASH, 3.15f) + 0.06f * crashed;
        long balance = balance(t, at[1]);
        Glyphs.draw(p.mesh, money(balance), boardX(across) + normalX * front, y + 0.48,
                boardZ(across) + normalZ * front, rightX, 0f, rightZ, upX, upY, upZ, 0.62f * swell,
                Colors.scaleAlpha(Colors.lerp(GAIN, LOSS, crashed), shown * smooth((t - 0.35f) / 0.2f)));
        if (t >= CRASH) {
            String loss = "-" + String.format(Locale.ROOT, "%,d", Math.round((1000 - balance) * 100 / 1000.0)) + "%";
            Glyphs.draw(p.mesh, loss, boardX(across) + normalX * front, y + 0.02, boardZ(across) + normalZ * front,
                    rightX, 0f, rightZ, upX, upY, upZ, 0.3f, Colors.scaleAlpha(LOSS, 0.9f * shown * crashed));
        }
        if (t >= 2.7f) {
            double x = originX + normalX * 0.25;
            double z = originZ + normalZ * 0.25;
            float exit = Math.max(0f, Math.min(1f, (t - 5.3f) / 0.7f));
            Glyphs.drawFalling(p.mesh, "YOU JUST GOT RUG PULLED", x, originY + 2.75, z, rightX, 0f, rightZ, upX, upY,
                    upZ, 0.42f, Colors.scaleAlpha(LOSS, p.fade), Math.min(1f, (t - 2.7f) / 0.93f), exit);
            Glyphs.drawFalling(p.mesh, "LOSER.", x, originY + 2.24, z, rightX, 0f, rightZ, upX, upY, upZ, 0.32f,
                    Colors.scaleAlpha(SUBTITLE, p.fade), Math.min(1f, (t - 3.15f) / 0.7f), exit);
        }
    }

    /** A camera-facing strip on the board between two points given across it and at world heights. */
    private void boardStrip(Paint p, double fromAcross, double fromY, double toAcross, double toY, float width,
                            int argbFrom, int argbTo) {
        p.mesh.line(Mesh.Layer.ALPHA, Sprite.WHITE, boardX(fromAcross), fromY,
                boardZ(fromAcross), boardX(toAcross), toY, boardZ(toAcross), width, width, argbFrom, argbTo);
    }

    /** A rectangle on the board, one color along its bottom and another along its top. */
    private void boardQuad(Paint p, Mesh.Layer layer, double left, double bottom, double right, double top,
                           int bottomArgb, int topArgb) {
        p.mesh.quad(layer, boardX(left), bottom, boardZ(left), bottomArgb, boardX(right), bottom, boardZ(right),
                bottomArgb, boardX(right), top, boardZ(right), topArgb, boardX(left), top, boardZ(left), topArgb);
    }

    private static float square(float x) {
        return x * x;
    }
}
