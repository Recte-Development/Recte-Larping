package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.JigglePhysics;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.NumberSetting;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Gives player models boobs and a butt cut from their own skin, on springs. Versions add the shapes to the player
 * renderer's model and to its chestplate and leggings models, so armor covers them with its own texture.
 */
public final class BoobsAndButt extends Module {
    private final BooleanSetting self = add(new BooleanSetting("Self", "Show them on your own player", true));
    private final BooleanSetting otherPlayers = add(new BooleanSetting("Other Players",
            "Local preview on nearby players; only you see it", false));
    private final BooleanSetting boobs = add(new BooleanSetting("Boobs", "Two chest blobs made from your skin", true));
    private final NumberSetting boobsSize = add(new NumberSetting("Size",
            "How big the boobs are: taller and further out as it grows", 1.0, 0.5, 2.5, 0.05));
    private final BooleanSetting butt = add(new BooleanSetting("Butt",
            "Two round cheeks on your lower back, made from your pants", true));
    private final NumberSetting buttSize = add(new NumberSetting("Butt Size", "How big the butt is",
            1.0, 0.5, 2.5, 0.05));
    private final BooleanSetting jiggle = add(new BooleanSetting("Jiggle Physics",
            "They bounce and sway when you walk, jump, land, crouch or get hit", true));
    private final NumberSetting jiggleStrength = add(new NumberSetting("Jiggle Strength",
            "How far they bounce and sway", 1.0, 0.25, 2.5, 0.05));
    /** Keyed by entity, so a player's springs go when the game drops the entity. Render thread only. */
    private final Map<Object, JigglePhysics> physics = new WeakHashMap<Object, JigglePhysics>();

    public BoobsAndButt() {
        super("Boobs & Butt", "Gives player models boobs and a butt using their own skin, and they jiggle",
                Category.COSMETICS);
        addSearchAliases("Boobs", "Breasts", "Chest", "Butt", "Booty", "Jiggle", "Female Model");
        // The reference keeps this setting's config key "Size".
        boobsSize.displayAs("Boobs Size");
        boobsSize.visibleWhen(boobs::isOn);
        buttSize.visibleWhen(butt::isOn);
        jiggleStrength.visibleWhen(jiggle::isOn);
    }

    /** The boobs size for a player, or 0 when they get none. Other players never get them while spectating. */
    public float boobsSize(boolean isSelf, boolean isSpectator) {
        return boobs.isOn() && shows(isSelf, isSpectator) ? boobsSize.floatValue() : 0f;
    }

    public float buttSize(boolean isSelf, boolean isSpectator) {
        return butt.isOn() && shows(isSelf, isSpectator) ? buttSize.floatValue() : 0f;
    }

    /** How far the shapes bounce and sway, or 0 while they hold still. */
    public float jiggleStrength() {
        return isEnabled() && jiggle.isOn() ? jiggleStrength.floatValue() : 0f;
    }

    /** One player's springs, made on first use. */
    public JigglePhysics physics(Object entity) {
        return physics.computeIfAbsent(entity, key -> new JigglePhysics());
    }

    private boolean shows(boolean isSelf, boolean isSpectator) {
        return isEnabled() && (isSelf ? self.isOn() : otherPlayers.isOn() && !isSpectator);
    }
}
