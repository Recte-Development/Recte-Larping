package cc.recte.module.impl.anim;

import java.util.Locale;

/** Something an emote brings along, with its files under {@code assets/recte/emotes/props/<id>/}. */
public enum EmoteProp {
    /** A car that drives in under the player; it rides the prop channel. */
    MAYBACH,
    /** A fan of bills in each hand, spread by the prop channel. */
    CASH_FANS,
    /** A rifle held in the right hand or slung on the back. */
    AK47,
    /** A boulder beside the player, mined with a pickaxe on the tool channel. */
    CRYPTO_ROCK,
    /** Yart's rolled one, in the right hand. */
    YART,
    /** Yart's box-mod vape, in the right hand. */
    VAPE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Drawn in the hands in place of the held items. */
    public boolean isHeld() {
        return this == CASH_FANS || this == AK47 || this == YART || this == VAPE;
    }

    /** The texture beside the prop's mesh, a path for the versions' resource loaders under assets/recte. */
    public String albedo() {
        return "emotes/props/" + id() + "/albedo.png";
    }
}
