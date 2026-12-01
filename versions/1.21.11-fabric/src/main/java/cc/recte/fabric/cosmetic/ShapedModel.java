package cc.recte.fabric.cosmetic;

/**
 * Implemented on every PlayerModel. The player renderer tags its own model and its armor layer's chestplate and
 * leggings models; only tagged models get boobs and a butt, so cape, preview and effect models stay as they are.
 */
public interface ShapedModel {
    void recte$cosmetics$tagShapes(BodyShapes.Kind kind);
}
