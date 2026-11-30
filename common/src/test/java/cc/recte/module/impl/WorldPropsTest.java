package cc.recte.module.impl;

import cc.recte.module.impl.anim.EmoteProp;
import cc.recte.module.impl.anim.FakeEmoteHost;
import cc.recte.module.impl.anim.PropFrame;
import cc.recte.module.impl.anim.PropScene;
import cc.recte.module.impl.anim.WorldProps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldPropsTest {
    private final FakeEmoteHost host = new FakeEmoteHost();
    private final Emotes emotes = new Emotes();
    private final PropFrame frame = new PropFrame();
    private final PropScene scene = new PropScene();

    @BeforeEach
    void playFromTheWheelWithoutTheCamera() {
        emotes.setEnabled(true);
        set(emotes, "Third Person", false);
        emotes.tick(host);
        frame.light = (x, y, z) -> 15;
        frame.upY = 1f;
        frame.rightX = 1f;
    }

    @AfterEach
    void turnOff() {
        emotes.setEnabled(false);
    }

    private void tick(int times) {
        for (int i = 0; i < times; i++) {
            emotes.tick(host);
        }
    }

    /** Vertices drawn with textures whose path starts with the prefix. */
    private int solid(String prefix) {
        int count = 0;
        for (Map.Entry<String, PropScene.Vertices> entry : scene.solids()) {
            if (entry.getKey().startsWith(prefix)) {
                count += entry.getValue().count();
            }
        }
        return count;
    }

    @Test
    void theCarArrivesInADustRingAndStandsOnItsShadow() {
        set(emotes, "Slot 1", "Maybach Bounce");
        emotes.play(0);
        tick(3);
        WorldProps.build(emotes, frame, scene);
        assertTrue(scene.shapes().count() > 0);

        scene.clear();
        tick(12);
        WorldProps.build(emotes, frame, scene);
        assertEquals((2114 + 1440) * 3, solid(EmoteProp.MAYBACH.albedo()));
    }

    @Test
    void theRockThrowsCoinsAndDustWhenStruck() {
        set(emotes, "Slot 3", "Crypto Mining");
        emotes.play(2);
        tick(20);

        WorldProps.build(emotes, frame, scene);

        assertTrue(solid(EmoteProp.CRYPTO_ROCK.albedo()) > (824 + 136) * 3, "dust cubes join the rock");
        assertEquals(8 * 1536, solid("emotes/props/coins/"));
        assertTrue(scene.sprites().count() > 0, "the strike sparks");
    }

    @Test
    void emotesWithoutAWorldPropAddNothing() {
        set(emotes, "Slot 1", "Floss");
        emotes.play(0);
        tick(1);

        WorldProps.build(emotes, frame, scene);

        assertTrue(scene.isEmpty());
    }
}
