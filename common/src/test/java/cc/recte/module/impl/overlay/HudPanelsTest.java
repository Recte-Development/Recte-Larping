package cc.recte.module.impl.overlay;

import cc.recte.platform.FontRole;
import cc.recte.platform.GameKey;
import cc.recte.platform.ItemView;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// RecordingRenderer's font makes every character as wide as the text size.
class HudPanelsTest {
    private static final ItemView HELMET = item("minecraft:diamond_helmet", 0, 363, 0);
    private static final List<ItemView> ARMOR = Arrays.asList(HELMET, HELMET, HELMET, HELMET);

    @Test
    void keybindsGrowARowPerBoundModuleBelowTheirHeader() {
        HudCanvas canvas = canvas(new RecordingRenderer());

        new KeybindsPanel().draw(canvas, Arrays.asList(new KeybindsPanel.Row("HUD", "H", true, true),
                new KeybindsPanel.Row("Click Pulse", "V", false, true)), 0, true);

        // "Click Pulse" and "V" are 143 and 13 units, with 54 around them; 48 of header and padding, 22 a row.
        assertSize(210, 92, canvas, HudElement.KEYBINDS);
    }

    @Test
    void activeOnlyLeavesOutDisabledModules() {
        HudCanvas canvas = canvas(new RecordingRenderer());

        new KeybindsPanel().draw(canvas, Arrays.asList(new KeybindsPanel.Row("HUD", "H", true, true),
                new KeybindsPanel.Row("Click Pulse", "V", false, false)), 0, true);

        assertSize(168, 70, canvas, HudElement.KEYBINDS);
    }

    @Test
    void effectsShowTheirLevelInNumeralsAndTheirTimeInMinutes() {
        assertEquals("Speed", PotionsPanel.label("Speed", 0));
        assertEquals("Speed 2", PotionsPanel.label("Speed", 1));
        assertEquals("0:45", PotionsPanel.time(45 * 20));
        assertEquals("62:05", PotionsPanel.time(3725 * 20 + 19));
        assertEquals("∞", PotionsPanel.time(-1));
    }

    @Test
    void armorSitsInARowWithRoomForTheWarning() {
        assertSize(125, 43, armor(new ArmorPanel.Look(false, 5, ArmorPanel.Durability.PERCENT, true, false),
                ArmorPanel.Warning.OFF), HudElement.ARMOR);
        assertSize(151, 43, armor(new ArmorPanel.Look(false, 5, ArmorPanel.Durability.PERCENT, true, false),
                ArmorPanel.Warning.HIDDEN), HudElement.ARMOR);
        assertSize(90, 125, armor(new ArmorPanel.Look(true, 5, ArmorPanel.Durability.REMAINING, true, false),
                ArmorPanel.Warning.OFF), HudElement.ARMOR);
        assertSize(125, 33, armor(new ArmorPanel.Look(false, 5, ArmorPanel.Durability.OFF, true, false),
                ArmorPanel.Warning.OFF), HudElement.ARMOR);
    }

    @Test
    void armorDurabilityRoundsThePercentageUp() {
        RecordingRenderer renderer = new RecordingRenderer();

        ArmorPanel.draw(canvas(renderer), Collections.singletonList(item("minecraft:diamond_helmet", 182, 363, 0)),
                new ArmorPanel.Look(false, 5, ArmorPanel.Durability.PERCENT, true, false), ArmorPanel.Warning.OFF);

        assertEquals(1, renderer.texts("50%").size());
        assertEquals(1, renderer.calls("item").size());
    }

    @Test
    void theInventoryShrinksWithoutItsHeader() {
        HudCanvas withHeader = canvas(new RecordingRenderer());
        HudCanvas without = canvas(new RecordingRenderer());
        List<ItemView> empty = Collections.nCopies(27, null);

        InventoryPanel.draw(withHeader, empty, true);
        InventoryPanel.draw(without, empty, false);

        assertSize(207, 94, withHeader, HudElement.INVENTORY);
        assertSize(207, 75, without, HudElement.INVENTORY);
    }

    @Test
    void keystrokesLoseRowsWithoutMouseOrSpace() {
        HudCanvas full = canvas(new RecordingRenderer());
        HudCanvas keysOnly = canvas(new RecordingRenderer());

        new Keystrokes().draw(full, new Keystrokes.Look(true, true, true, false, 5, 150),
                EnumSet.noneOf(GameKey.class), 0);
        new Keystrokes().draw(keysOnly, new Keystrokes.Look(false, false, true, false, 5, 150),
                EnumSet.noneOf(GameKey.class), 0);

        assertSize(81, 98, full, HudElement.KEYSTROKES);
        assertSize(81, 56, keysOnly, HudElement.KEYSTROKES);
    }

    @Test
    void clicksPerSecondCountTheLastSecond() {
        Keystrokes keystrokes = new Keystrokes();
        keystrokes.click(0, 0);
        keystrokes.click(0, 600_000_000L);
        keystrokes.click(0, 650_000_000L);
        keystrokes.click(1, 700_000_000L);
        RecordingRenderer renderer = new RecordingRenderer();

        keystrokes.draw(canvas(renderer), new Keystrokes.Look(true, true, true, false, 5, 150),
                EnumSet.noneOf(GameKey.class), 1_500_000_000L);

        assertEquals(1, renderer.texts("2 CPS").size(), "the first left click is older than a second");
        assertEquals(1, renderer.texts("1 CPS").size());
    }

    @Test
    void cooldownsKeepTheFirstStackOfEachItemAndCombatKeepsCombatItems() {
        List<ItemView> items = Arrays.asList(item("minecraft:ender_pearl", 0, 0, 0.6f), null,
                item("minecraft:ender_pearl", 0, 0, 0.3f), item("minecraft:diamond_sword", 0, 1561, 0.5f),
                item("minecraft:golden_apple", 0, 0, 0));

        List<CooldownsPanel.Row> combat = CooldownsPanel.rows(items, true);
        List<CooldownsPanel.Row> all = CooldownsPanel.rows(items, false);

        assertEquals(1, combat.size());
        assertEquals("1.8s", combat.get(0).time);
        assertEquals(2, all.size());
        assertEquals("minecraft:diamond_sword", all.get(1).item.id());
    }

    @Test
    void theSpeedCurvePassesThroughSamplesWithoutOvershooting() {
        assertEquals(2.5, SpeedGraph.curve(Arrays.asList(0.0, 5.0, 10.0), 0.5), 1e-9);
        assertEquals(10, SpeedGraph.curve(Arrays.asList(0.0, 10.0, 10.0, 0.0), 1.5), 1e-9);
        // Flat at the peak, so the rise toward it bulges up but stays between the samples.
        assertEquals(6.25, SpeedGraph.curve(Arrays.asList(0.0, 10.0, 0.0), 0.5), 1e-9);
    }

    @Test
    void aTeleportStartsTheSpeedHistoryOver() {
        SpeedGraph graph = new SpeedGraph();
        SpeedGraph.Look look = new SpeedGraph.Look(0, 0, 0xFFFFFFFF, true);
        RecordingRenderer before = new RecordingRenderer();
        RecordingRenderer after = new RecordingRenderer();

        graph.sample(4.256);
        graph.draw(canvas(before), look, 0, false);
        graph.sample(400);
        graph.draw(canvas(after), look, 1, false);

        assertEquals(1, before.texts("4.26").size());
        assertEquals(1, after.texts("0.00").size());
        assertTrue(after.calls("verticalGradient").isEmpty(), "no curve without two samples");
    }

    private static HudCanvas armor(ArmorPanel.Look look, ArmorPanel.Warning warning) {
        HudCanvas canvas = canvas(new RecordingRenderer());
        ArmorPanel.draw(canvas, ARMOR, look, warning);
        return canvas;
    }

    private static void assertSize(int width, int height, HudCanvas canvas, HudElement element) {
        HudLayout.Bounds bounds = canvas.placed().get(element);
        assertEquals(width, bounds.unitsWide, "width");
        assertEquals(height, bounds.unitsHigh, "height");
    }

    private static HudCanvas canvas(RecordingRenderer renderer) {
        return new HudCanvas(renderer, RecordingRenderer.FONTS, new HudLayout(), 480, 270, 0, FontRole.MEDIUM, false,
                false, false);
    }

    private static ItemView item(final String id, final int damage, final int maxDamage, final float cooldown) {
        return new ItemView() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public String name() {
                return id;
            }

            @Override
            public int count() {
                return 1;
            }

            @Override
            public int damage() {
                return damage;
            }

            @Override
            public int maxDamage() {
                return maxDamage;
            }

            @Override
            public float cooldown() {
                return cooldown;
            }
        };
    }
}
