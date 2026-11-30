package cc.recte.fabric.cosmetic;

/**
 * Implemented on every PlayerModel. The player renderer marks its own model so the head is hidden only there:
 * armor layers pose separate PlayerModels with the same render state, and a helmet must stay when only the head
 * hides.
 */
public interface OwnedPlayerModel {
    void recte$cosmetics$markOwned();
}
