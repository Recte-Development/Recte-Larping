package cc.recte.module.impl.cosmetic;

/**
 * An item stack as Sword Skins' swap rules see it. Versions describe each stack they hold or draw; the stack itself
 * is only compared by identity, so a new stack of the same sword keeps its animation going.
 */
public final class HeldItem {
    /** The registry id of an empty hand's stack. */
    public static final String AIR = "minecraft:air";
    public static final HeldItem EMPTY = new HeldItem(null, AIR, false, false);

    final Object stack;
    /** The registry id, such as "minecraft:diamond_sword". */
    final String item;
    final boolean sword;
    /** Not a sword itself, but drawn with a sword's item model (1.21.11's item_model component). */
    final boolean skinned;

    public HeldItem(Object stack, String item, boolean sword, boolean skinned) {
        this.stack = stack;
        this.item = item;
        this.sword = sword;
        this.skinned = skinned;
    }

    public boolean isSword() {
        return sword || skinned;
    }

    /** Both are swords, of the same item or with one drawn as a skin, so swapping between them keeps the model up. */
    static boolean sameWeapon(HeldItem a, HeldItem b) {
        return a.isSword() && b.isSword() && (a.item.equals(b.item) || a.skinned || b.skinned);
    }
}
