package cc.recte.platform;

/** An item stack as the HUD shows it; draw it with {@link Renderer#item}. */
public interface ItemView {
    String name();

    int count();

    /** Durability used, 0 when undamaged or not damageable. */
    int damage();

    /** 0 when the item has no durability. */
    int maxDamage();
}
