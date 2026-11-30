package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.KorbloxLeg;
import cc.recte.module.impl.cosmetic.LitQuadSink;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * Hides the head, like Roblox's Headless Horseman, and swaps a leg for the Korblox Deathspeaker bone spike. Versions
 * hide the model parts and draw the spike from a player render layer.
 */
public final class HeadlessKorblox extends Module {
    /** Nothing hidden. */
    public static final int HEAD_SHOWN = 0;
    /** Head and hat layer hidden; helmets and skulls still float where the head was. */
    public static final int HEAD_HIDDEN = 1;
    /** Head, hat layer, helmets, pumpkins and skulls hidden. */
    public static final int HEAD_AND_HELMET_HIDDEN = 2;
    private static final String RIGHT = "Right";
    private static final String LEFT = "Left";
    private static final String BOTH = "Both";

    private final BooleanSetting self = add(new BooleanSetting("Self", "Wear it on your own player", true));
    private final BooleanSetting otherPlayers = add(new BooleanSetting("Other Players",
            "Local preview on nearby players; only you see it", false));
    private final BooleanSetting headless = add(new BooleanSetting("Headless",
            "Hide the head and hat layer like Roblox's Headless Horseman", true));
    private final BooleanSetting hideHelmets = add(new BooleanSetting("Hide Helmets",
            "Also hide helmets, carved pumpkins and skulls so no head shows; off lets them float like Roblox hats",
            true));
    private final BooleanSetting korblox = add(new BooleanSetting("Korblox",
            "Swap a leg for the Korblox Deathspeaker bone spike", true));
    private final ModeSetting leg = add(new ModeSetting("Leg", "Which leg becomes the bone spike; Roblox's is the right",
            RIGHT, RIGHT, LEFT, BOTH));
    // The longest step that does not pass the foot.
    private final NumberSetting length = add(new NumberSetting("Length",
            "Spike length; 1 matches the Roblox leg, the longest reaches the foot", 1.0, 0.6,
            Math.floor(KorbloxLeg.FOOT_LENGTH * 20) / 20, 0.05));
    private final NumberSetting thickness = add(new NumberSetting("Thickness", "Spike and hip knob width",
            1.0, 0.6, 1.5, 0.05));
    private final ColorSetting hipColor = add(new ColorSetting("Hip Color", "Color at the hip knob", 0xFF1C1B18));
    private final ColorSetting tipColor = add(new ColorSetting("Tip Color", "Color the bone fades to at its point",
            0xFF64AFB4));
    private final NumberSetting tipGlow = add(new NumberSetting("Tip Glow", "How brightly the point glows in the dark",
            0.3, 0.0, 1.0, 0.05));

    public HeadlessKorblox() {
        super("Headless Korblox", "Makes you headless and swaps a leg for the Korblox bone leg, like the Roblox combo",
                Category.COSMETICS);
        hideHelmets.visibleWhen(headless::isOn);
        leg.visibleWhen(korblox::isOn);
        length.visibleWhen(korblox::isOn);
        thickness.visibleWhen(korblox::isOn);
        hipColor.visibleWhen(korblox::isOn);
        tipColor.visibleWhen(korblox::isOn);
        tipGlow.visibleWhen(korblox::isOn);
    }

    /** How much of a player's head to hide; other players never count while spectating. */
    public int headLevel(boolean isSelf, boolean isSpectator) {
        if (!wears(isSelf, isSpectator) || !headless.isOn()) {
            return HEAD_SHOWN;
        }
        return hideHelmets.isOn() ? HEAD_AND_HELMET_HIDDEN : HEAD_HIDDEN;
    }

    /** Whether the player's right leg is a spike. */
    public boolean spikesRightLeg(boolean isSelf, boolean isSpectator) {
        return wearsSpike(isSelf, isSpectator) && !leg.is(LEFT);
    }

    public boolean spikesLeftLeg(boolean isSelf, boolean isSpectator) {
        return wearsSpike(isSelf, isSpectator) && !leg.is(RIGHT);
    }

    /** Emits the spike for one leg in leg-part space; see {@link KorbloxLeg#emit}. */
    public void emitSpike(LitQuadSink sink, boolean leftLeg, boolean glow) {
        KorbloxLeg.emit(sink, length.floatValue(), thickness.floatValue(), leftLeg, glow, hipColor.argb(),
                tipColor.argb(), tipGlow.floatValue());
    }

    /** Whether the spike gets its glowing second pass. */
    public boolean glows() {
        return tipGlow.get() > 0;
    }

    private boolean wearsSpike(boolean isSelf, boolean isSpectator) {
        return wears(isSelf, isSpectator) && korblox.isOn();
    }

    private boolean wears(boolean isSelf, boolean isSpectator) {
        return isEnabled() && (isSelf ? self.isOn() : otherPlayers.isOn() && !isSpectator);
    }
}
