package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.player.ChatHandEditor;
import cc.recte.module.impl.player.HandBounds;
import cc.recte.module.impl.player.Transform;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;

/**
 * Moves, turns and resizes the first-person item in each hand, and scales the swing duration. The transform methods
 * append to the transform they get; "left arm" is the side of the screen a hand is drawn on.
 */
public final class ViewModel extends Module {
    private static ViewModel instance;

    private final Hand main = new Hand("Main", "main hand", "Main hand", () -> true);
    // 1.8.9 predates the offhand.
    private final Hand off = new Hand("Off", "offhand", "Offhand",
            () -> !"1.8.9".equals(Recte.platform().minecraftVersion()));
    private final NumberSetting swingSpeed = add(new NumberSetting("Swing Speed",
            "How fast your hits animate. 1 is normal, lower is slower, higher is faster", 1, 0.25, 3, 0.25));
    private final ChatHandEditor chatEditor = new ChatHandEditor(this, new HandBounds(System::nanoTime));
    private boolean chatOpen;

    public ViewModel() {
        super("ViewModel", "Resize, move and rotate the item in each hand and change swing speed. You can drag the "
                + "hands around while chat is open", Category.COSMETICS);
        swingSpeed.displayAs("Speed");
        swingSpeed.inSection("Swing");
        instance = this;
    }

    /** The registered module while it is enabled, else null. */
    public static ViewModel enabled() {
        ViewModel module = instance;
        return module != null && module.isEnabled() ? module : null;
    }

    /** The hand editor while ViewModel is enabled and the chat screen is open, else null. */
    public static ChatHandEditor chatEditor() {
        ViewModel module = enabled();
        return module != null && module.chatOpen ? module.chatEditor : null;
    }

    /**
     * Called by each version's chat screen mixin as the chat opens and closes. The chat in bed counts as closed, as
     * in the reference. Drops any selected hand.
     */
    public static void setChatOpen(boolean open) {
        ViewModel module = instance;
        if (module != null) {
            module.chatOpen = open;
            module.chatEditor.clearSelection();
        }
    }

    @Override
    protected void onDisable() {
        chatEditor.clearSelection();
    }

    /** Moves the hand in camera space, before vanilla places its arm or item. */
    public Transform offset(Transform out, boolean offhand, boolean leftArm) {
        Hand hand = offhand ? off : main;
        float side = leftArm ? -1 : 1;
        return out.translate(side * hand.x.floatValue(), hand.y.floatValue(), hand.z.floatValue());
    }

    /** Turns and resizes the held item about the point vanilla draws it from. */
    public Transform itemPose(Transform out, boolean offhand, boolean leftArm) {
        Hand hand = offhand ? off : main;
        float side = leftArm ? -1 : 1;
        float scale = hand.scale.floatValue();
        return out.rotateX(hand.pitch.floatValue())
                .rotateY(side * hand.yaw.floatValue())
                .rotateZ(side * hand.roll.floatValue())
                .scale(scale, scale, scale);
    }

    /**
     * Gives an empty hand's arm the main hand's turn and size, pivoting on the hand end of the arm model (6 pixels
     * out from the body, 12 down from the shoulder) so the hand stays where vanilla puts it.
     */
    public Transform armPose(Transform out, boolean leftArm) {
        float pivotX = (leftArm ? 6 : -6) / 16f;
        out.translate(pivotX, 0.75f, 0);
        itemPose(out, false, leftArm);
        return out.translate(-pivotX, -0.75f, 0);
    }

    public double scale(boolean offhand) {
        return (offhand ? off : main).scale.get();
    }

    public double offsetX(boolean offhand) {
        return (offhand ? off : main).x.get();
    }

    public double offsetY(boolean offhand) {
        return (offhand ? off : main).y.get();
    }

    /** Sets the hand's sideways and height offsets, clamped to their settings' ranges. */
    public void setOffset(boolean offhand, double x, double y) {
        Hand hand = offhand ? off : main;
        hand.x.set(x);
        hand.y.set(y);
    }

    /** Grows the hand by 0.05 per wheel notch, or shrinks it for negative notches. */
    public void resize(boolean offhand, int notches) {
        NumberSetting scale = (offhand ? off : main).scale;
        scale.set(scale.get() + notches * 0.05);
    }

    /** Puts the hand's size and position back to their defaults; its rotation stays. */
    public void resetPlacement(boolean offhand) {
        Hand hand = offhand ? off : main;
        hand.scale.reset();
        hand.x.reset();
        hand.y.reset();
        hand.z.reset();
    }

    /** Vanilla's swing duration in ticks, at the chosen speed and never shorter than 2. */
    public int swingDuration(int ticks) {
        double speed = swingSpeed.get();
        return speed == 1 ? ticks : Math.max(2, (int) Math.round(ticks / speed));
    }

    private final class Hand {
        final NumberSetting scale;
        final NumberSetting x;
        final NumberSetting y;
        final NumberSetting z;
        final NumberSetting pitch;
        final NumberSetting yaw;
        final NumberSetting roll;
        private final String section;
        private final Setting.Condition visible;

        Hand(String prefix, String name, String section, Setting.Condition visible) {
            this.section = section;
            this.visible = visible;
            scale = number(prefix + " Scale", "Size", "Size of the " + name + " item or arm", 1, 0.1, 2, 0.05);
            x = number(prefix + " X", "Sideways", "Positive moves the " + name + " outward", 0, -2.5, 2.5, 0.01);
            y = number(prefix + " Y", "Height", "Vertical offset of the " + name, 0, -2, 2, 0.01);
            z = number(prefix + " Z", "Depth", "Negative moves the " + name + " away from you", 0, -2, 1, 0.01);
            pitch = number(prefix + " Pitch", "Pitch", "Tilt of the " + name + " item", 0, -180, 180, 1);
            yaw = number(prefix + " Yaw", "Yaw", "Turn of the " + name + " item", 0, -180, 180, 1);
            roll = number(prefix + " Roll", "Roll", "Roll of the " + name + " item", 0, -180, 180, 1);
        }

        private NumberSetting number(String name, String label, String description, double defaultValue, double min,
                                     double max, double step) {
            NumberSetting setting = add(new NumberSetting(name, description, defaultValue, min, max, step));
            setting.displayAs(label);
            setting.visibleWhen(visible);
            setting.inSection(section);
            return setting;
        }
    }
}
