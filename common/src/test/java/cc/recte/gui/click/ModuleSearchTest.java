package cc.recte.gui.click;

import cc.recte.module.Category;
import cc.recte.module.Module;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModuleSearchTest {
    private final Module capes = new SampleModule("Capes", "Wear a cape from the list", Category.COSMETICS);
    private final Module fog = new SampleModule("Fog", "Thins the fog near the sky", Category.VISUALS);
    private final Module wings = new SampleModule("Wings", "Dragon wings on your back", Category.COSMETICS);
    private final Module customSky = new SampleModule("Custom Sky", "Replaces the sky with a gradient", Category.VISUALS);
    private final List<Module> all = Arrays.asList(capes, fog, wings, customSky);

    private static List<String> names(List<Module> modules) {
        List<String> names = new ArrayList<String>();
        for (Module module : modules) {
            names.add(module.name());
        }
        return names;
    }

    @Test
    void matchesNamesIgnoringCase() {
        assertEquals(Arrays.asList("Capes"), names(ClickGuiScreen.search(all, "CAPE")));
    }

    @Test
    void namesThatMatchComeBeforeDescriptionsThatDo() {
        assertEquals(Arrays.asList("Custom Sky", "Fog"), names(ClickGuiScreen.search(all, "sk")));
    }

    @Test
    void everyWordMustMatchSomewhere() {
        assertEquals(Arrays.asList("Wings"), names(ClickGuiScreen.search(all, " wings   back ")));
        assertEquals(Arrays.asList(), names(ClickGuiScreen.search(all, "wings fog")));
    }

    @Test
    void keepsTheGivenOrderWithinEachGroup() {
        assertEquals(Arrays.asList("Capes", "Wings", "Custom Sky", "Fog"), names(ClickGuiScreen.search(all, "s")));
    }

    @Test
    void searchAliasesCountAsNames() {
        Module hideArmour = new SampleModule("Hide Armour", "Hides worn armour", Category.COSMETICS, "No Armor");
        List<Module> modules = Arrays.asList(fog, hideArmour);

        assertEquals(Arrays.asList("Hide Armour"), names(ClickGuiScreen.search(modules, "armor")));
        assertEquals(Arrays.asList("Hide Armour"), names(ClickGuiScreen.search(modules, "no hide")));
    }

    private static final class SampleModule extends Module {
        SampleModule(String name, String description, Category category, String... aliases) {
            super(name, description, category);
            addSearchAliases(aliases);
        }
    }
}
