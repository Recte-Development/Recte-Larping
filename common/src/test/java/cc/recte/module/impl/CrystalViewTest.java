package cc.recte.module.impl;

import cc.recte.module.impl.chams.CrystalBuffer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static cc.recte.module.impl.SettingValues.set;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrystalViewTest {
    private static final long MS = 1_000_000L;
    private static final float[] RIGHT = {1, 0, 0};
    private static final float[] UP = {0, 1, 0};

    private final CrystalView view = new CrystalView();
    private final Object world = new Object();
    private final Object crystal = new Object();
    private final List<String> sounds = new ArrayList<String>();

    @Test
    void aCrystalRemovedNearThePlayerPopsOnce() {
        set(view, "Pop Sound", "Chime");
        frame(0, true, false);
        frame(16 * MS, false, false);
        frame(32 * MS, false, false);

        assertEquals(1, sounds.size());
        assertTrue(shapeQuads(64 * MS) > 0, "the afterimage is drawn");
    }

    @Test
    void crystalsThatOnlyUnloadOrVanishFarAwayDoNotPop() {
        set(view, "Pop Sound", "Chime");
        frame(0, true, false);
        frame(16 * MS, false, true);
        assertEquals(0, sounds.size());

        view.beginFrame(world);
        view.track(2, new Object(), 500, 64, 0, 0, 0);
        view.endFrame(32 * MS, 0, 64, 0, entity -> false, this::sound);
        frame(48 * MS, false, false);
        assertEquals(0, sounds.size(), "a crystal 500 blocks away left the tracking range");
    }

    @Test
    void anExplosionAtACrystalPopsIt() {
        set(view, "Pop Sound", "Chime");
        frame(0, true, false);
        view.explosion(0.3, 64, 0.2, 10 * MS);
        frame(16 * MS, true, false);

        assertEquals(1, sounds.size());
        assertFalse(view.hidesModel(1), "a popped crystal shows its vanilla model until it is gone");
    }

    @Test
    void importedPopSoundsStaySilentAndSayWhatToImport() {
        frame(0, true, false);
        frame(16 * MS, false, false);

        assertEquals(0, sounds.size());
        assertEquals("The Shatter pop sound needs imported/sounds/crystal/shatter.ogg, which Recte cannot load yet",
                view.status());
    }

    @Test
    void newCrystalsGrowInButOnesPresentAtTheStartDoNot() {
        view.beginFrame(world);
        view.track(1, crystal, 0, 64, 0, 0, 0);
        view.endFrame(0, 0, 64, 0, entity -> false, this::sound);
        assertEquals(255, shapeAlpha(0), "present when the effect started");

        Object late = new Object();
        view.beginFrame(world);
        view.track(1, crystal, 0, 64, 0, 0, 0);
        view.track(2, late, 5, 64, 0, 0, 0);
        view.endFrame(0, 0, 64, 0, entity -> false, this::sound);
        CrystalBuffer quads = new CrystalBuffer();
        view.drawShapes(quads, 90 * MS, 0, 0, 0, RIGHT, UP);
        int newest = Math.min(quads.color(0) >>> 24, quads.color(4) >>> 24);
        assertEquals(Math.round(0.09f / 0.18f * 255), newest, 1, "half way through its fade in");
    }

    @Test
    void aNewWorldStartsOverWithoutPopping() {
        set(view, "Pop Sound", "Chime");
        frame(0, true, false);
        view.beginFrame(new Object());
        view.endFrame(16 * MS, 0, 64, 0, entity -> false, this::sound);

        assertEquals(0, sounds.size());
        assertFalse(view.hidesModel(1));
    }

    @Test
    void legacyStyleNamesLoadAsTheirReplacements() {
        set(view, "Style", "Molten");
        assertEquals(2, view.variant());
        assertFalse(view.shapeStyle());
    }

    private void frame(long now, boolean present, boolean unloaded) {
        view.beginFrame(world);
        if (present) {
            view.track(1, crystal, 0, 64, 0, now / 50e6f, now);
        }
        view.endFrame(now, 0, 64, 0, entity -> unloaded, this::sound);
    }

    private int shapeQuads(long now) {
        CrystalBuffer quads = new CrystalBuffer();
        view.drawShapes(quads, now, 0, 0, 0, RIGHT, UP);
        return quads.vertexCount() / 4;
    }

    private int shapeAlpha(long now) {
        CrystalBuffer quads = new CrystalBuffer();
        view.drawShapes(quads, now, 0, 0, 0, RIGHT, UP);
        return quads.color(0) >>> 24;
    }

    private void sound(String sound, double x, double y, double z, float volume, float pitch) {
        sounds.add(sound);
    }
}
