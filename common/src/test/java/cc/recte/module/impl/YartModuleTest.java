package cc.recte.module.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class YartModuleTest {
    @Test
    void turningOnAtStartupDoesNotReadKeysBeforeTheGameHasAWindow() {
        Yart yart = new Yart(new Emotes());

        assertDoesNotThrow(() -> yart.setEnabled(true));
        assertEquals(0f, yart.weight(0f), 0f);
        yart.setEnabled(false);
    }
}
