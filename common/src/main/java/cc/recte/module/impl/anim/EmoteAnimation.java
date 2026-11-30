package cc.recte.module.impl.anim;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * An Emotecraft emote (JSON version 3 or older): keyframe tracks per part and axis, sampled per tick. Positions are
 * model pixels, angles are degrees unless the emote says {@code "degrees": false}. The model parts are those of
 * {@link ModelPose}, where version 3 calls the body part "torso"; "body" moves the whole player. Arms and legs can
 * also bend at the elbow and knee. Two more channels move props: {@link #PROP} (scale, fan spread, and whether it is
 * held) and {@link #TOOL}. Easings other than linear and constant are played as linear and listed by
 * {@link #ignored}.
 */
public final class EmoteAnimation {
    /** The whole player, offset in blocks and turned around a pivot at hip height. */
    public static final int WHOLE_BODY = 6;
    /** The emote's prop: blocks for a prop in the world, angles and the channels below for one in the hands. */
    public static final int PROP = 7;
    /** A second prop, such as Crypto Mining's pickaxe, placed from the model root in pixels. */
    public static final int TOOL = 8;
    /** Elbow or knee angle in radians, for arms and legs; the axis after {@link ModelPose}'s six. */
    public static final int BEND = 6;
    /** Prop and tool size, 1 before its first keyframe. */
    public static final int SCALE = 7;
    /** How far a fan of bills opens, in radians. */
    public static final int SPREAD = 8;
    /** At least 0.5 while the prop is in the hand rather than slung on the body. */
    public static final int HOLD = 9;
    public static final int AXES = 10;
    public static final int TRACKS = 9 * AXES;

    private static final List<String> AXIS_NAMES = Arrays.asList(
            "x", "y", "z", "pitch", "yaw", "roll", "bend", "scale", "spread", "hold");
    /** Pivots of the default player pose, where position tracks start before their first keyframe. */
    private static final float[][] DEFAULT_PIVOTS = {
            {0, 0, 0}, {0, 0, 0}, {-5, 2, 0}, {5, 2, 0}, {-1.9f, 12, 0.1f}, {1.9f, 12, 0.1f}, {0, 0, 0}, {0, 0, 0},
            {0, 0, 0}};

    private final int beginTick;
    private final int endTick;
    private final int stopTick;
    private final int returnTick;
    private final boolean loops;
    private final boolean easeBeforeKeyframe;
    private final Track[] tracks = new Track[TRACKS];
    private final Set<String> ignored = new TreeSet<String>();

    private EmoteAnimation(int beginTick, int endTick, int stopTick, int returnTick, boolean loops,
                           boolean easeBeforeKeyframe) {
        this.beginTick = beginTick;
        this.endTick = endTick;
        this.stopTick = stopTick;
        this.returnTick = returnTick;
        this.loops = loops;
        this.easeBeforeKeyframe = easeBeforeKeyframe;
    }

    /** Throws {@link IllegalArgumentException}, or Gson's exceptions, for a file that is not such an emote. */
    public static EmoteAnimation parse(Reader json) {
        JsonObject root = new JsonParser().parse(json).getAsJsonObject();
        if (!root.has("emote")) {
            throw new IllegalArgumentException("Only Emotecraft JSON emotes are supported");
        }
        int version = integer(root, "version", 1);
        if (version > 3) {
            throw new IllegalArgumentException("Unsupported emote version " + version);
        }
        JsonObject emote = root.getAsJsonObject("emote");
        int endTick = emote.get("endTick").getAsInt();
        if (endTick <= 0) {
            throw new IllegalArgumentException("endTick must be positive, got " + endTick);
        }
        boolean loops = emote.has("isLoop") && emote.has("returnTick") && emote.get("isLoop").getAsBoolean();
        int returnTick = loops ? emote.get("returnTick").getAsInt() : 0;
        if (returnTick < 0 || returnTick > endTick) {
            throw new IllegalArgumentException("returnTick must be within 0.." + endTick + ", got " + returnTick);
        }
        EmoteAnimation animation = new EmoteAnimation(integer(emote, "beginTick", 0), endTick,
                integer(emote, "stopTick", endTick), returnTick, loops, bool(emote, "easeBeforeKeyframe", false));
        boolean degrees = bool(emote, "degrees", true);
        for (JsonElement move : emote.getAsJsonArray("moves")) {
            animation.addMove(move.getAsJsonObject(), version, degrees);
        }
        return animation;
    }

    private void addMove(JsonObject move, int version, boolean degrees) {
        int tick = move.get("tick").getAsInt();
        String easingName = move.has("easing") ? move.get("easing").getAsString() : "linear";
        Easing easing = Easing.named(easingName);
        if (easing == null) {
            ignored.add("easing " + easingName);
            easing = Easing.LINEAR;
        }
        int turn = integer(move, "turn", 0);
        for (Map.Entry<String, JsonElement> partEntry : move.entrySet()) {
            if (!partEntry.getValue().isJsonObject()) {
                continue;
            }
            int part = part(partEntry.getKey(), version);
            if (part < 0) {
                ignored.add(partEntry.getKey());
                continue;
            }
            for (Map.Entry<String, JsonElement> axisEntry : partEntry.getValue().getAsJsonObject().entrySet()) {
                int axis = AXIS_NAMES.indexOf(axisEntry.getKey());
                if (!hasAxis(part, axis)) {
                    ignored.add(partEntry.getKey() + "." + axisEntry.getKey());
                    continue;
                }
                float arrive = axisEntry.getValue().getAsFloat();
                if (Float.isNaN(arrive)) {
                    throw new IllegalArgumentException("Keyframe value is NaN at tick " + tick);
                }
                boolean angle = axis >= ModelPose.X_ROT && axis <= BEND || axis == SPREAD;
                if (angle && degrees) {
                    arrive *= (float) (Math.PI / 180);
                }
                // Turns add whole circles to the angle the track leaves the keyframe with.
                float depart = angle ? arrive + (float) (2 * Math.PI) * turn : arrive;
                track(part, axis).put(new Key(tick, arrive, depart, easing));
            }
        }
    }

    private static int part(String name, int version) {
        switch (name) {
            case "head":
                return ModelPose.HEAD;
            case "torso":
                return version < 3 ? WHOLE_BODY : ModelPose.BODY;
            case "body":
                return WHOLE_BODY;
            case "rightArm":
                return ModelPose.RIGHT_ARM;
            case "leftArm":
                return ModelPose.LEFT_ARM;
            case "rightLeg":
                return ModelPose.RIGHT_LEG;
            case "leftLeg":
                return ModelPose.LEFT_LEG;
            case "prop":
                return PROP;
            case "tool":
                return TOOL;
            default:
                return -1;
        }
    }

    /** Bend is for limbs, scale for the props, spread and hold for the prop alone. */
    private static boolean hasAxis(int part, int axis) {
        if (axis < 0) {
            return false;
        }
        if (axis == BEND) {
            return part >= ModelPose.RIGHT_ARM && part <= ModelPose.LEFT_LEG;
        }
        if (axis == SCALE) {
            return part == PROP || part == TOOL;
        }
        return axis < BEND || part == PROP;
    }

    private Track track(int part, int axis) {
        int index = part * AXES + axis;
        if (tracks[index] == null) {
            tracks[index] = new Track(axis <= ModelPose.Z ? DEFAULT_PIVOTS[part][axis] : axis == SCALE ? 1f : 0f);
        }
        return tracks[index];
    }

    /** Parts, axes and easings the file uses that this player skips, such as prop channels. */
    public Set<String> ignored() {
        return Collections.unmodifiableSet(ignored);
    }

    /** Whether a non-looping emote has played out by this tick. */
    public boolean isFinished(int tick) {
        return !loops && tick >= stopTick;
    }

    /**
     * How far through its loop a looping emote is, from 0 at the return tick to 1 after the end tick; negative on
     * the first pass before the return tick, and 0 for an emote that does not loop. Times prop effects.
     */
    public float loopProgress(int tick, float fraction) {
        if (!loops) {
            return 0f;
        }
        int localTick = tick > endTick ? returnTick + (tick - endTick - 1) % (endTick - returnTick + 1) : tick;
        return (localTick + fraction - returnTick) / (endTick - returnTick + 1);
    }

    /**
     * Writes the pose at the tick plus a fraction of the next into {@code out}, one value per part and axis; NaN
     * for axes the emote never moves. A looping emote replays from its return tick after its end tick.
     */
    void sample(int tick, float fraction, float[] out) {
        boolean looped = loops && tick > endTick;
        int localTick = looped ? returnTick + (tick - endTick - 1) % (endTick - returnTick + 1) : tick;
        for (int i = 0; i < TRACKS; i++) {
            out[i] = tracks[i] == null ? Float.NaN : value(tracks[i], localTick, fraction, looped);
        }
    }

    private float value(Track track, int tick, float fraction, boolean looped) {
        int period = endTick - returnTick + 1;
        Key previous = null;
        int previousTick = 0;
        for (int i = track.keys.size() - 1; i >= 0; i--) {
            Key key = track.keys.get(i);
            if (key.tick <= tick && !(loops && key.tick > endTick) && !(looped && key.tick < returnTick)) {
                previous = key;
                previousTick = key.tick;
                break;
            }
        }
        Key next = null;
        int nextTick = 0;
        for (Key key : track.keys) {
            if (key.tick > tick && !(loops && key.tick > endTick)) {
                next = key;
                nextTick = key.tick;
                break;
            }
        }
        if (loops) {
            // Past the ends of the loop, interpolate with its keyframes from the previous or next lap.
            if (previous == null && looped) {
                previous = lastInLoop(track);
                previousTick = previous == null ? 0 : previous.tick - period;
            }
            if (next == null) {
                next = firstInLoop(track);
                nextTick = next == null ? 0 : next.tick + period;
            }
        }
        float from = previous == null ? track.rest : previous.depart;
        int fromTick = previous == null ? beginTick : previousTick;
        if (next == null || nextTick <= fromTick) {
            return from;
        }
        float progress = Math.max(0f, Math.min(1f, (tick + fraction - fromTick) / (nextTick - fromTick)));
        Easing easing = easeBeforeKeyframe ? next.easing : previous == null ? Easing.LINEAR : previous.easing;
        return from + (next.arrive - from) * easing.apply(progress);
    }

    private Key firstInLoop(Track track) {
        for (Key key : track.keys) {
            if (key.tick >= returnTick && key.tick <= endTick) {
                return key;
            }
        }
        return null;
    }

    private Key lastInLoop(Track track) {
        for (int i = track.keys.size() - 1; i >= 0; i--) {
            Key key = track.keys.get(i);
            if (key.tick >= returnTick && key.tick <= endTick) {
                return key;
            }
        }
        return null;
    }

    private static int integer(JsonObject object, String key, int fallback) {
        return object.has(key) ? object.get(key).getAsInt() : fallback;
    }

    private static boolean bool(JsonObject object, String key, boolean fallback) {
        return object.has(key) ? object.get(key).getAsBoolean() : fallback;
    }

    private enum Easing {
        LINEAR,
        /** Holds the keyframe's value until the next one. */
        CONSTANT;

        static Easing named(String name) {
            String key = name.toUpperCase(Locale.ROOT).replace("_", "");
            if (key.equals("LINEAR")) {
                return LINEAR;
            }
            return key.equals("CONSTANT") || key.equals("STEP") ? CONSTANT : null;
        }

        float apply(float progress) {
            return this == LINEAR ? progress : 0f;
        }
    }

    private static final class Track {
        final float rest;
        final List<Key> keys = new ArrayList<Key>();

        Track(float rest) {
            this.rest = rest;
        }

        /** A second keyframe on a tick keeps the first one's arrival and departs from its own value: a jump. */
        void put(Key key) {
            int index = 0;
            while (index < keys.size() && keys.get(index).tick < key.tick) {
                index++;
            }
            if (index < keys.size() && keys.get(index).tick == key.tick) {
                keys.set(index, new Key(key.tick, keys.get(index).arrive, key.depart, key.easing));
            } else {
                keys.add(index, key);
            }
        }
    }

    private static final class Key {
        final int tick;
        final float arrive;
        final float depart;
        final Easing easing;

        Key(int tick, float arrive, float depart, Easing easing) {
            this.tick = tick;
            this.arrive = arrive;
            this.depart = depart;
            this.easing = easing;
        }
    }
}
