package cc.recte.module.impl.anim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Yart's smoke. A {@link Model} holds, per frame of a hit animation, where the mouth is, which way it blows and
 * where the prop's tip is. A {@link Session} records the player through one hit, so the cloud stays where it was
 * blown while the player walks on, and lists its puffs at any age as a pure function of that record.
 */
public final class Smoke {
    /** Frames 0 to 64 of a hit. */
    static final int FRAMES = 65;
    /** The animation holds its inhale pose while the key is held, up to 60 ticks longer. */
    static final int DRAW_START = 20;
    static final int MAX_DRAW = 60;
    /** The exhale starts at pose 33 and holds pose 38 longer the longer the draw was. */
    private static final int EXHALE_START = 33;
    private static final int EXHALE_HOLD = 38;
    private static final int MAX_EXHALE_HOLD = 26;
    /** Ticks of history kept per hit. */
    private static final int MAX_HISTORY = 150;
    private static final int HISTORY_STRIDE = 9;
    /** Smoke from the tip rises for this long; also the shortest a session's puffs are tracked. */
    private static final float WISP_LIFE = 34f;
    public static final int WISP_COLOR = 0xBFC8D4;

    private Smoke() {
    }

    /** How the smoke of a prop behaves. */
    public static final class Style {
        public static final Style YART = new Style(48f, 26f, 0.065f, 0.012f, 0.45f, 0.5f, 1, 0.085f, 0.35f, true,
                0xD6D8DB, -3.3f);
        public static final Style VAPE = new Style(62f, 30f, 0.085f, 0.02f, 0.7f, 0.55f, 2, 0.12f, 0.5f, false,
                0xE2E5EA, -1.0f);

        final float life;
        final float leakLife;
        final float size;
        final float grow;
        final float maxSize;
        final float alpha;
        final int perTick;
        final float speed;
        final float leak;
        /** Whether the tip smoulders between draws. */
        final boolean wisps;
        public final int color;
        /** How far the tip is from the prop's origin along z, in pixels. */
        final float tipZ;

        private Style(float life, float leakLife, float size, float grow, float maxSize, float alpha, int perTick,
                      float speed, float leak, boolean wisps, int color, float tipZ) {
            this.life = life;
            this.leakLife = leakLife;
            this.size = size;
            this.grow = grow;
            this.maxSize = maxSize;
            this.alpha = alpha;
            this.perTick = perTick;
            this.speed = speed;
            this.leak = leak;
            this.wisps = wisps;
            this.color = color;
            this.tipZ = tipZ;
        }

        public static Style of(EmoteProp prop) {
            return prop == EmoteProp.VAPE ? VAPE : YART;
        }
    }

    /**
     * Mouth, blow direction and tip per frame, in the player's model space before its yaw (blocks, x to the
     * player's left as vanilla's flipped model has it), from a hit animation at rest pivots.
     */
    public static final class Model {
        final EmoteProp prop;
        final Style style;
        final float[] mouths = new float[FRAMES * 3];
        final float[] directions = new float[FRAMES * 3];
        final float[] tips = new float[FRAMES * 3];

        public Model(EmoteProp prop, EmoteAnimation animation) {
            this.prop = prop;
            this.style = Style.of(prop);
            float[] values = new float[EmoteAnimation.TRACKS];
            for (int frame = 0; frame < FRAMES; frame++) {
                animation.sample(frame, 0f, values);
                Affine head = base();
                head.translate(value(values, ModelPose.HEAD, ModelPose.X, 0f) / 16f,
                        value(values, ModelPose.HEAD, ModelPose.Y, 0f) / 16f,
                        value(values, ModelPose.HEAD, ModelPose.Z, 0f) / 16f);
                head.rotateZyx(value(values, ModelPose.HEAD, ModelPose.Z_ROT, 0f),
                        value(values, ModelPose.HEAD, ModelPose.Y_ROT, 0f),
                        value(values, ModelPose.HEAD, ModelPose.X_ROT, 0f));
                put(mouths, frame, head.point(0f, -0.1125f, -0.26875f));
                put(directions, frame, unit(head.direction(0f, -0.15f, -1f)));

                Affine hand = base();
                hand.translate(value(values, ModelPose.RIGHT_ARM, ModelPose.X, -5f) / 16f,
                        value(values, ModelPose.RIGHT_ARM, ModelPose.Y, 2f) / 16f,
                        value(values, ModelPose.RIGHT_ARM, ModelPose.Z, 0f) / 16f);
                hand.rotateZyx(value(values, ModelPose.RIGHT_ARM, ModelPose.Z_ROT, 0f),
                        value(values, ModelPose.RIGHT_ARM, ModelPose.Y_ROT, 0f),
                        value(values, ModelPose.RIGHT_ARM, ModelPose.X_ROT, 0f));
                hand.translate(0f, 0.25f, 0f);
                float[] bend = Affine.axisX(value(values, ModelPose.RIGHT_ARM, EmoteAnimation.BEND, 0f));
                hand.rotate(bend[0], bend[1], bend[2], bend[3]);
                hand.translate(0f, -0.25f, 0f);
                YartProps.place(prop, hand, value(values, EmoteAnimation.PROP, ModelPose.X_ROT, 0f),
                        value(values, EmoteAnimation.PROP, ModelPose.Y_ROT, 0f),
                        value(values, EmoteAnimation.PROP, ModelPose.Z_ROT, 0f),
                        value(values, EmoteAnimation.PROP, EmoteAnimation.SCALE, 1f));
                put(tips, frame, hand.point(0f, 0f, style.tipZ / 16f));
            }
        }

        /** Vanilla's player model space: flipped and scaled, its origin at the feet. */
        private static Affine base() {
            Affine base = new Affine();
            base.scale(-0.9375f, -0.9375f, 0.9375f);
            base.translate(0f, -1.501f, 0f);
            return base;
        }

        private static float value(float[] values, int part, int axis, float fallback) {
            float value = values[part * EmoteAnimation.AXES + axis];
            return Float.isNaN(value) ? fallback : value;
        }

        private static void put(float[] into, int frame, float[] point) {
            System.arraycopy(point, 0, into, frame * 3, 3);
        }

        /** The tip between frames. */
        float[] tip(float pose) {
            float clamped = Math.max(0f, pose);
            int frame = (int) Math.floor(clamped);
            float t = clamped - frame;
            int a = Math.min(frame, FRAMES - 1) * 3;
            int b = Math.min(frame + 1, FRAMES - 1) * 3;
            return new float[]{tips[a] + (tips[b] - tips[a]) * t, tips[a + 1] + (tips[b + 1] - tips[a + 1]) * t,
                    tips[a + 2] + (tips[b + 2] - tips[a + 2]) * t};
        }

        public EmoteProp prop() {
            return prop;
        }
    }

    /** One hit: where it started and, per tick, the player's offset, head yaw, scale, crouch drop and motion. */
    public static final class Session {
        final Model model;
        public final double startX;
        public final double startY;
        public final double startZ;
        private final float[] history = new float[(MAX_HISTORY + 1) * HISTORY_STRIDE];
        private int recorded;
        private int extraDraw;
        private int exhaleHold;
        private boolean drawing;
        private boolean collapsed;

        public Session(Model model, double x, double y, double z) {
            this.model = model;
            startX = x;
            startY = y;
            startZ = z;
        }

        public Model model() {
            return model;
        }

        /** Starts holding the inhale; only right at the start of a hit. */
        public void startDrawing() {
            if (recorded <= DRAW_START) {
                drawing = true;
            }
        }

        /** Holds the draw until this hit tick; false once the 60-tick cap is reached. */
        public boolean extendDraw(int tick) {
            extraDraw = Math.max(0, Math.min(MAX_DRAW, tick - DRAW_START));
            return extraDraw < MAX_DRAW;
        }

        /** Lets go: the longer the draw, the longer the exhale holds. */
        public void endDraw(int tick) {
            extendDraw(tick);
            drawing = false;
            exhaleHold = Math.round(drawFraction() * MAX_EXHALE_HOLD);
        }

        public boolean isDrawing() {
            return drawing;
        }

        public int extraDraw() {
            return extraDraw;
        }

        public int exhaleHold() {
            return exhaleHold;
        }

        /** After a lung collapse the exhale comes out in coughed bursts. */
        public void collapse() {
            collapsed = true;
        }

        float drawFraction() {
            return extraDraw / (float) MAX_DRAW;
        }

        /** The animation frame at a hit tick: held at 20 while drawing and at 38 for the exhale hold. */
        public float pose(float tick) {
            if (tick <= DRAW_START) {
                return tick;
            }
            if (drawing) {
                return DRAW_START;
            }
            float shifted = Math.max(DRAW_START, tick - extraDraw);
            return shifted <= EXHALE_HOLD ? shifted : Math.max(EXHALE_HOLD, shifted - exhaleHold);
        }

        /** Records tick {@code tick} of the hit once, in order. */
        public void record(int tick, double x, double y, double z, float headYaw, float scale, boolean crouching,
                           double motionX, double motionY, double motionZ) {
            if (tick != recorded || tick > MAX_HISTORY) {
                return;
            }
            int at = tick * HISTORY_STRIDE;
            history[at] = (float) (x - startX);
            history[at + 1] = (float) (y - startY);
            history[at + 2] = (float) (z - startZ);
            history[at + 3] = headYaw;
            history[at + 4] = scale;
            history[at + 5] = crouching ? 0.37109375f * scale : 0f;
            history[at + 6] = (float) motionX;
            history[at + 7] = (float) motionY;
            history[at + 8] = (float) motionZ;
            recorded++;
        }

        public int recorded() {
            return recorded;
        }

        int perTick() {
            return model.style.perTick + Math.round(drawFraction() * model.style.perTick);
        }

        float life() {
            return model.style.life * (1f + 0.4f * drawFraction());
        }

        /** How long puffs of this session can live, so a renderer knows when the cloud is gone. */
        public float window() {
            return Math.max(life(), WISP_LIFE);
        }

        /** How hard the player blows at an emission tick, 0 to 1. */
        float exhale(int tick) {
            if (drawing) {
                return 0f;
            }
            float into = tick - extraDraw - EXHALE_START;
            if (into < 0f || into > 13 + exhaleHold) {
                return 0f;
            }
            float strength = envelope(EXHALE_START + into * 13f / (13 + exhaleHold));
            if (collapsed) {
                return Math.floorMod((int) into, 7) < 2 ? Math.max(0.6f, strength) : 0f;
            }
            return strength;
        }

        private static float envelope(float pose) {
            if (pose < EXHALE_START || pose > 46f) {
                return 0f;
            }
            return pose <= 35f ? 0.55f + 0.45f * (pose - EXHALE_START) / 2f : 1f - 0.55f * (pose - 35f) / 11f;
        }

        private int row(int tick) {
            return Math.max(0, Math.min(tick, Math.max(0, recorded - 1))) * HISTORY_STRIDE;
        }

        /** A model-space point at a tick, turned by that tick's head yaw and scale, relative to the start. */
        float[] offset(int tick, float x, float y, float z) {
            int at = row(tick);
            float scale = history[at + 4];
            float[] turned = turn(history[at + 3], x * scale, y * scale, z * scale);
            return new float[]{turned[0] + history[at], turned[1] + history[at + 1] - history[at + 5],
                    turned[2] + history[at + 2]};
        }

        /** The mouth at a tick of the animation, as {@link #offset}. */
        public float[] mouth(int tick, int frame) {
            int f = Math.max(0, Math.min(frame, FRAMES - 1)) * 3;
            return offset(tick, model.mouths[f], model.mouths[f + 1], model.mouths[f + 2]);
        }

        /** Lists the puffs at an age in ticks; emissions after {@code lastEmission} are left out. */
        public List<Puff> puffs(float age, int lastEmission, boolean wisps) {
            List<Puff> puffs = new ArrayList<Puff>();
            int newest = Math.min(Math.min((int) Math.floor(age), lastEmission), recorded - 1);
            float window = window();
            int perTick = perTick();
            float life = life();
            for (int tick = newest; tick >= 0; tick--) {
                float puffAge = age - tick;
                if (puffAge >= window) {
                    break;
                }
                int pose = (int) pose(tick);
                float strength = exhale(tick);
                boolean leak = pose >= 27 && pose <= 28;
                if (strength > 0f || leak) {
                    for (int i = 0; i < perTick; i++) {
                        Puff puff = puff(tick, pose, i, puffAge, leak ? model.style.leak : strength,
                                leak ? model.style.leakLife : life, leak);
                        if (puff != null) {
                            puffs.add(puff);
                        }
                    }
                }
                if (wisps && model.style.wisps && pose >= 6 && pose <= 54 && tick % 2 == 0 && puffAge < WISP_LIFE) {
                    puffs.add(wisp(tick, pose, puffAge));
                }
            }
            for (int i = puffs.size() - 1; i >= 0; i--) {
                if (puffs.get(i).alpha <= 0f) {
                    puffs.remove(i);
                }
            }
            return puffs;
        }

        private Puff puff(int tick, int pose, int index, float age, float strength, float life, boolean leak) {
            if (age >= life) {
                return null;
            }
            Style style = model.style;
            int frame = Math.max(0, Math.min(pose, FRAMES - 1)) * 3;
            int seed = 20 * index;
            float[] dir = unit(new float[]{
                    model.directions[frame] + (hash(tick, 1 + seed) - 0.5f) * 0.25f,
                    model.directions[frame + 1] + (hash(tick, 2 + seed) - 0.5f) * 0.15f,
                    model.directions[frame + 2] + (hash(tick, 3 + seed) - 0.5f) * 0.25f});
            if (collapsed && !leak) {
                dir = unit(new float[]{dir[0] + (hash(tick, 11 + seed) - 0.5f) * 0.5f,
                        dir[1] - 0.25f + (hash(tick, 12 + seed) - 0.5f) * 0.3f,
                        dir[2] + (hash(tick, 13 + seed) - 0.5f) * 0.5f});
            }
            int at = row(Math.min(tick, recorded - 1));
            dir = turn(history[at + 3], dir[0], dir[1], dir[2]);
            float draw = drawFraction();
            float travel = (1f - (float) Math.exp(-0.11f * age)) / 0.11f;
            float distance = leak ? 0.03f * travel
                    : (style.speed * (1f + 0.35f * draw) + 0.025f * hash(tick, 4 + seed)) * strength * travel;
            float rise = 0.0035f * age + 9.0E-5f * age * age;
            float sway = age / 16f;
            float[] mouth = offset(tick, model.mouths[frame], model.mouths[frame + 1], model.mouths[frame + 2]);
            float inherit = 0.35f * (1f - (float) Math.exp(-0.25f * age)) / 0.25f;
            float x = mouth[0] + dir[0] * distance + history[at + 6] * inherit
                    + (float) Math.sin(age * 0.21f + hash(tick, 5 + seed) * 6.283f) * 0.03f * sway;
            float y = mouth[1] + dir[1] * distance + rise + history[at + 7] * inherit * 0.5f;
            float z = mouth[2] + dir[2] * distance + history[at + 8] * inherit
                    + (float) Math.cos(age * 0.17f + hash(tick, 6 + seed) * 6.283f) * 0.025f * sway;
            float size = Math.min(style.size + style.grow * (1f + 0.3f * draw) * age, style.maxSize * (1f + 0.5f * draw))
                    * (0.8f + 0.4f * hash(tick, 7 + seed)) * history[at + 4];
            float alpha = Math.min(1f, age / 1.5f) * (float) Math.pow(Math.max(0f, 1f - age / life), 1.5)
                    * style.alpha * (0.5f + 0.5f * strength);
            float angle = hash(tick, 8 + seed) * 6.283f + age * 0.03f * (hash(tick, 9 + seed) - 0.5f);
            return new Puff(x, y, z, size, alpha, angle, false);
        }

        private Puff wisp(int tick, int pose, float age) {
            int frame = Math.max(0, Math.min(pose, FRAMES - 1)) * 3;
            float[] tip = offset(tick, model.tips[frame], model.tips[frame + 1], model.tips[frame + 2]);
            float reach = age / 8f;
            float x = tip[0] + (float) Math.sin(age * 0.3f + tick * 0.7f) * 0.012f * reach;
            float y = tip[1] + 0.012f * age + 1.0E-4f * age * age;
            float z = tip[2] + (float) Math.cos(age * 0.25f + tick) * 0.012f * reach;
            float size = (0.022f + 0.0045f * age) * history[row(Math.min(tick, recorded - 1)) + 4];
            float alpha = Math.min(1f, age / 2f) * (float) Math.pow(Math.max(0f, 1f - age / WISP_LIFE), 1.4) * 0.32f;
            return new Puff(x, y, z, size, alpha, hash(tick, 10) * 6.283f + age * 0.02f, true);
        }
    }

    /** A camera-facing puff relative to its session's start, in blocks; tip puffs are the paler wisps. */
    public static final class Puff {
        public final float x;
        public final float y;
        public final float z;
        public final float size;
        public float alpha;
        public final float angle;
        public final boolean tip;

        Puff(float x, float y, float z, float size, float alpha, float angle, boolean tip) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
            this.alpha = alpha;
            this.angle = angle;
            this.tip = tip;
        }
    }

    /** Rotation about +y by 180 degrees less the yaw, as vanilla turns a player's body. */
    static float[] turn(float yawDegrees, float x, float y, float z) {
        double angle = Math.toRadians(180f - yawDegrees);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        return new float[]{x * cos + z * sin, y, -x * sin + z * cos};
    }

    /** The shader-style hash both renderers use: frac(sin(a * 12.9898 + b * 78.233) * 43758.5453). */
    static float hash(int a, int b) {
        double value = Math.sin(a * 12.9898 + b * 78.233) * 43758.5453;
        return (float) (value - Math.floor(value));
    }

    private static float[] unit(float[] v) {
        float length = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        return length < 1.0E-12f ? new float[]{0f, 1f, 0f} : new float[]{v[0] / length, v[1] / length, v[2] / length};
    }

    /** Keeps the {@code limit} most opaque puffs, in their order. */
    static List<Puff> strongest(List<Puff> puffs, int limit) {
        if (puffs.size() <= limit) {
            return puffs;
        }
        float[] alphas = new float[puffs.size()];
        for (int i = 0; i < alphas.length; i++) {
            alphas[i] = puffs.get(i).alpha;
        }
        Arrays.sort(alphas);
        float cut = alphas[alphas.length - limit];
        List<Puff> kept = new ArrayList<Puff>(limit);
        int ties = 0;
        for (int i = alphas.length - limit; i < alphas.length && alphas[i] == cut; i++) {
            ties++;
        }
        for (Puff puff : puffs) {
            if (puff.alpha > cut || puff.alpha == cut && ties-- > 0) {
                kept.add(puff);
            }
        }
        return kept;
    }
}
