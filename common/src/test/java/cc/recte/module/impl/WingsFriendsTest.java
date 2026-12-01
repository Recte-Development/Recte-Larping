package cc.recte.module.impl;

import cc.recte.setting.Setting;
import cc.recte.setting.TextSetting;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WingsFriendsTest {
    @Test
    void friendsFollowFriendsAndEveryoneElseFollowsOthers() {
        Wings wings = new Wings();
        wings.setEnabled(true);
        for (Setting<?> setting : wings.settings()) {
            if (setting.name().equals("Friend Names")) {
                ((TextSetting) setting).set("Alex, bob");
            }
        }

        assertTrue(wings.shows(false, "BOB", false, 100));
        assertFalse(wings.shows(false, "Steve", false, 100));
        assertFalse(wings.shows(false, "Alex", false, 200 * 200));
    }
}
