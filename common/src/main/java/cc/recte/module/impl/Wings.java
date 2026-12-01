package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.Argb;
import cc.recte.module.impl.cosmetic.DragonWings;
import cc.recte.module.impl.cosmetic.LuminousWings;
import cc.recte.module.impl.cosmetic.WingMotion;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.TextSetting;
import cc.recte.theme.Theme;

import java.util.HashMap;
import java.util.Map;

/**
 * Glowing membrane wings or Ender Dragon wings on the back. Versions draw them from a player render layer, for you
 * in third person and, as a local preview, on other players near you.
 */
public final class Wings extends Module {
    public static final String LUMINOUS = "Luminous";
    public static final String ENDER_DRAGON = "Ender Dragon";
    private static final double PREVIEW_RANGE_SQUARED = 96 * 96;
    /** Wearers not drawn for this many ticks lose their animation state. */
    private static final int FORGET_AFTER_TICKS = 40;

    private final BooleanSetting self = add(new BooleanSetting("Self", "Show your wings in third person", true));
    private final BooleanSetting friends = add(new BooleanSetting("Friends", "Show wings on your friends", true));
    private final TextSetting friendNames = add(new TextSetting("Friend Names",
            "Your friends' player names, separated by commas", "", 512));
    private final BooleanSetting others = add(new BooleanSetting("Others", "Show wings on other players", false));
    private final NumberSetting size = add(new NumberSetting("Size", "Wing size", 1.0, 0.75, 1.35, 0.05));
    private final BooleanSetting customColors = add(new BooleanSetting("Custom Colors",
            "Cycle between your two colors instead of the theme's", true));
    private final ColorSetting color1 = add(new ColorSetting("Color 1", "First wing color", 0xFFFF3296));
    private final ColorSetting color2 = add(new ColorSetting("Color 2", "Second wing color", 0xFF3296FF));
    private final ModeSetting style = add(new ModeSetting("Style", "Wing design", LUMINOUS, LUMINOUS, ENDER_DRAGON));
    private final ColorSetting dragonColor = add(new ColorSetting("Dragon Color",
            "Tints the Ender Dragon texture; white keeps it vanilla and alpha sets opacity", 0xFFFFFFFF));
    private final BooleanSetting replaceElytra = add(new BooleanSetting("Replace Elytra",
            "Wear the wings in place of an elytra, opening, diving and beating with the flight", true));

    private final Map<Integer, WingMotion> motions = new HashMap<Integer, WingMotion>();
    private long ticks;

    public Wings() {
        super("Wings", "Wear glowing wings or Ender Dragon wings", Category.COSMETICS);
        friendNames.visibleWhen(friends::isOn);
        customColors.visibleWhen(() -> style.is(LUMINOUS));
        color1.visibleWhen(() -> style.is(LUMINOUS) && customColors.isOn());
        color2.visibleWhen(() -> style.is(LUMINOUS) && customColors.isOn());
        dragonColor.visibleWhen(() -> style.is(ENDER_DRAGON));
        // 1.8.9 has no elytra.
        replaceElytra.visibleWhen(() -> !"1.8.9".equals(Recte.platform().minecraftVersion()));
    }

    @Override
    public void onTick() {
        ticks++;
        motions.values().removeIf(motion -> ticks - motion.lastSeenTick() > FORGET_AFTER_TICKS);
    }

    @Override
    protected void onDisable() {
        motions.clear();
    }

    /**
     * Whether a player gets wings, before the version's own checks (alive, visible, not spectating, sleeping,
     * swimming in water or crawling). A worn elytra gives way to the wings only with Replace Elytra on.
     */
    public boolean shows(boolean isSelf, String name, boolean wearsElytra, double distanceSquaredToYou) {
        if (!isEnabled()) {
            return false;
        }
        boolean nearby = distanceSquaredToYou <= PREVIEW_RANGE_SQUARED;
        boolean wearer = isSelf ? self.isOn()
                : nearby && (isFriend(name) ? friends.isOn() : others.isOn());
        if (!wearer || wearsElytra && !replaceElytra.isOn()) {
            return false;
        }
        return !isDragon() || Argb.alpha(dragonColor.argb()) > 0;
    }

    /** The wearer's animation state, created on first use; versions update it once per frame before posing. */
    public WingMotion motion(int entityId) {
        WingMotion motion = motions.get(entityId);
        if (motion == null) {
            motion = new WingMotion();
            motions.put(entityId, motion);
        }
        motion.markSeen(ticks);
        return motion;
    }

    /** Friends come from Friend Names; the reference read them from its friends module, which Recte leaves out. */
    boolean isFriend(String name) {
        for (String friend : friendNames.get().split(",")) {
            if (friend.trim().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public boolean isDragon() {
        return style.is(ENDER_DRAGON);
    }

    public int dragonColor() {
        return dragonColor.argb();
    }

    /** Crouching is this frame's pose; the motion keeps its smoothed version. */
    public LuminousWings.Frame luminous(WingMotion motion, float partialTicks, boolean crouching) {
        float seconds = (ticks + partialTicks) * 0.05f;
        int first = customColors.isOn() ? color1.argb() : Theme.accent();
        int second = customColors.isOn() ? color2.argb() : Theme.ACCENT_SECONDARY;
        return LuminousWings.pose(motion, size.floatValue(), first, second, seconds, crouching);
    }

    public DragonWings.Pose dragon(WingMotion motion, int entityId, boolean crouching) {
        return DragonWings.pose(motion, entityId, size.floatValue(), crouching);
    }
}
