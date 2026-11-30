package cc.recte.module.impl.player;

/** Added to item entities by a mixin on each version, so every dropped item keeps its own motion. */
public interface DroppedItem {
    DroppedItemMotion recte$player$motion();
}
