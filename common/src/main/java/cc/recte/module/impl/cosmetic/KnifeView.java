package cc.recte.module.impl.cosmetic;

/**
 * One hand of the local player in first person, as the version's hand renderer sees it this frame. Versions fill it
 * and pass it to {@link cc.recte.module.impl.SwordSkins#firstPerson}.
 */
public final class KnifeView {
    public boolean offhand;
    /** 1 when the hand is drawn as a right arm, -1 as a left arm (the off hand, or the main hand when left-handed). */
    public int side = 1;
    public boolean slimArms;
    /**
     * The arm model's pivot height in model pixels, down from the top of the body: 2 for both arm types on 1.21.11,
     * 2.5 for slim arms on the legacy versions.
     */
    public float armPivotY = 2;
    /** The stack vanilla draws in the hand, which lags the inventory while the swap animation plays. */
    public HeldItem drawn = HeldItem.EMPTY;
    /** What the hand holds right now. */
    public HeldItem held = HeldItem.EMPTY;
    /** Vanilla's attack progress for this hand, 0..1; 0 for the hand that is not swinging. */
    public float attack;
    /** Vanilla's equip lowering, 0 when fully raised and 1 when lowered out of view. */
    public float equip;
    public float partialTick;
    public boolean invisible;
    public boolean usingItem;
    /** The item in use is this hand's. */
    public boolean usingThisHand;
    /** In a riptide spin; always false before 1.13. */
    public boolean riptide;
    /** The stack's attack animation is the whack of a sword; always true on versions without attack animations. */
    public boolean whacks = true;
    public boolean windowFocused = true;
    /** This hand's swing animation is playing. */
    public boolean swinging;
    /** The swing's tick counter, which restarts when a new swing begins. */
    public int swingIndex;
    /** The walk animation's phase and strength at this frame, as the player model's legs use them. */
    public float walkPosition;
    public float walkSpeed;
    /** On the ground, not riding and not in water. */
    public boolean grounded;
    /** The stack has an enchantment glint. */
    public boolean foil;
    /** The local player and its world, only compared by identity. */
    public Object player;
    public Object level;
}
