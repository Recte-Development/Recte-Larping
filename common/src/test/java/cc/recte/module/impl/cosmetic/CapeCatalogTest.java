package cc.recte.module.impl.cosmetic;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CapeCatalogTest {
    @Test
    void namesAndHashesAreUniqueAndHashesAreTextureIds() {
        Set<String> names = new HashSet<String>();
        Set<String> hashes = new HashSet<String>();
        for (CapeCatalog.Cape cape : CapeCatalog.all()) {
            assertTrue(names.add(cape.name()), cape.name());
            assertTrue(hashes.add(cape.hash()), cape.name());
            assertTrue(cape.hash().matches("[1-9a-f][0-9a-f]{62,63}"), cape.name() + ": " + cape.hash());
        }
        assertEquals(49, names.size());
    }

    @Test
    void looksUpByStoredName() {
        assertEquals("Mojang (Classic)", CapeCatalog.byName("Mojang Classic").label());
        assertEquals("https://textures.minecraft.net/texture/953cac8b779fe41383e675ee2b86071a71658f2180f56fbce8aa315ea70e2ed6",
                CapeCatalog.byName("MineCon 2011").url());
        assertNull(CapeCatalog.byName("Mojang (Classic)"));
    }
}
