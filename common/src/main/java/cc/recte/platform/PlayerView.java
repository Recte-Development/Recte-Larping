package cc.recte.platform;

import java.util.List;

/** The local player, read on the render thread; see {@link Platform#player}. Lists are fresh copies. */
public interface PlayerView {
    String name();

    double x();

    double y();

    double z();

    float yaw();

    float pitch();

    /** Horizontal speed over the last tick, in blocks per second. */
    double speed();

    float health();

    float maxHealth();

    float absorption();

    /** Food level, 0 to 20. */
    int food();

    /** Armor points, 0 to 20 (more with modded gear). */
    int armorValue();

    /** Helmet, chestplate, leggings, boots; null entries where a slot is empty. */
    List<ItemView> armor();

    /** Null when empty. */
    ItemView mainHand();

    /** Null when empty, and always on versions without an off hand. */
    ItemView offHand();

    /** The 36 main inventory slots, hotbar first; null entries where a slot is empty. */
    List<ItemView> inventory();

    /** Hotbar slot 0 to 8. */
    int selectedSlot();

    List<EffectView> effects();

    /** 0 when the held item is ready, up to 1 right after use; 0 on versions without item cooldowns. */
    float mainHandCooldown();

    /** The biome's display name where the player stands. */
    String biome();

    /** For example "minecraft:overworld". */
    String dimension();

    /** Latency in milliseconds, or -1 in singleplayer. */
    int ping();

    /** Null in singleplayer. */
    String serverAddress();

    boolean isKeyDown(GameKey key);

    /** The player's skin, a 64x64 (or 64x32 legacy) texture, for drawing their head. */
    Texture skin();
}
