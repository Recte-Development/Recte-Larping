package cc.recte.platform;

/** An item stack as the HUD shows it; draw it with {@link Renderer#item}. */
public interface ItemView {
    /** Registry id, for example "minecraft:ender_pearl"; stable where the display name is localized or renamed. */
    String id();

    String name();

    int count();

    /** Durability used, 0 when undamaged or not damageable. */
    int damage();

    /** 0 when the item has no durability. */
    int maxDamage();

    /** The share of this item's use cooldown left, from 1 right after use to 0 when ready; always 0 on 1.8.9. */
    float cooldown();
}
