package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.setting.BooleanSetting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Stops the particle groups you pick from spawning; particles already on screen finish normally. Versions ask
 * {@link #hides} with the particle's vanilla name, which before 1.13 means {@link #modernName} of its legacy one.
 */
public final class ParticleRemover extends Module {
    /** Legacy names the 1.13 flattening renamed, to their modern names. Unlisted names kept theirs. */
    private static final Map<String, String> MODERN_NAMES = new HashMap<String, String>();

    static {
        String[] renames = {
                "explode", "poof",
                "largeexplode", "explosion",
                "hugeexplosion", "explosion_emitter",
                "fireworksSpark", "firework",
                "wake", "fishing",
                "suspended", "underwater",
                "magicCrit", "enchanted_hit",
                "largesmoke", "large_smoke",
                "spell", "effect",
                "instantSpell", "instant_effect",
                "mobSpell", "entity_effect",
                // 1.20.5 merged the ambient variant into entity_effect.
                "mobSpellAmbient", "entity_effect",
                "witchMagic", "witch",
                "dripWater", "dripping_water",
                "dripLava", "dripping_lava",
                "angryVillager", "angry_villager",
                "happyVillager", "happy_villager",
                "townaura", "mycelium",
                "enchantmenttable", "enchant",
                "reddust", "dust",
                "snowballpoof", "item_snowball",
                "slime", "item_slime",
                "iconcrack", "item",
                "blockcrack", "block",
                "blockdust", "block",
                "droplet", "rain",
                "mobappearance", "elder_guardian",
                "dragonbreath", "dragon_breath",
                "endRod", "end_rod",
                "damageIndicator", "damage_indicator",
                "sweepAttack", "sweep_attack",
                "fallingdust", "falling_dust",
                "totem", "totem_of_undying",
        };
        for (int i = 0; i < renames.length; i += 2) {
            MODERN_NAMES.put(renames[i], renames[i + 1]);
        }
    }

    private final Map<String, BooleanSetting> groupByParticle = new HashMap<String, BooleanSetting>();
    private final List<BooleanSetting> groups = new ArrayList<BooleanSetting>();
    private final BooleanSetting all = add(new BooleanSetting("All",
            "Hide every particle the game spawns. Item pickup animations stay", false));
    private final BooleanSetting blocks;

    public ParticleRemover() {
        super("Particle Remover", "Hides the particles you choose", Category.VISUALS);
        group("Explosions", "Hide explosions, wind charge gusts and the warden sonic boom",
                "explosion", "explosion_emitter", "gust", "small_gust", "gust_emitter_large", "gust_emitter_small",
                "sonic_boom");
        BooleanSetting totem = group("Totem", "Hide totem of undying particles", "totem_of_undying");
        group("Crits", "Hide critical and enchanted hit particles", "crit", "enchanted_hit");
        BooleanSetting sweep = group("Sweep", "Hide sweep attacks and damage hearts",
                "sweep_attack", "damage_indicator");
        group("Potions", "Hide potion swirls, splash effects and witch particles",
                "effect", "entity_effect", "instant_effect", "witch");
        group("Smoke", "Hide smoke, campfire smoke, clouds and mob death puffs",
                "smoke", "large_smoke", "white_smoke", "campfire_cosy_smoke", "campfire_signal_smoke", "poof",
                "cloud");
        group("Fire", "Hide flames and lava pops",
                "flame", "small_flame", "soul_fire_flame", "copper_fire_flame", "lava");
        group("Fireworks", "Hide firework sparks and flashes. Their sounds still play", "firework", "flash");
        group("Portal", "Hide nether portal, ender and respawn anchor particles", "portal", "reverse_portal");
        blocks = group("Blocks", "Hide block breaking, hitting, landing and sprinting dust",
                "block", "falling_dust", "dust_pillar", "block_crumble");
        group("Water", "Hide bubbles, splashes, drips and fishing particles",
                "bubble", "bubble_pop", "bubble_column_up", "current_down", "splash", "fishing", "underwater",
                "dripping_water", "falling_water", "dripping_dripstone_water", "falling_dripstone_water");
        group("Nature", "Hide falling leaves, spores, ash and fireflies",
                "cherry_leaves", "pale_oak_leaves", "tinted_leaves", "falling_spore_blossom", "spore_blossom_air",
                "crimson_spore", "warped_spore", "ash", "white_ash", "mycelium", "firefly");
        group("Redstone Dust", "Hide redstone and colored dust", "dust", "dust_color_transition");
        group("Mob Moods", "Hide hearts, villager reactions and note particles",
                "heart", "angry_villager", "happy_villager", "note");
        // 1.8.9 predates totems, sweep attacks and damage hearts.
        totem.visibleWhen(ParticleRemover::hasCombatUpdateParticles);
        sweep.visibleWhen(ParticleRemover::hasCombatUpdateParticles);
    }

    /**
     * Whether a particle spawning now stays hidden. {@code vanillaName} is a vanilla particle type's name without
     * its namespace, or null for particles of other mods, which only All hides.
     */
    public boolean hides(String vanillaName) {
        if (all.isOn()) {
            return true;
        }
        BooleanSetting group = vanillaName == null ? null : groupByParticle.get(vanillaName);
        return group != null && group.isOn();
    }

    /** Whether block breaking and hitting particles, which versions add without a particle type, stay hidden. */
    public boolean hidesTerrain() {
        return all.isOn() || blocks.isOn();
    }

    /** The modern name of a particle type from before 1.13; 1.8.9 also ends the names of crack particles in "_". */
    public static String modernName(String legacyName) {
        String name = legacyName.endsWith("_") ? legacyName.substring(0, legacyName.length() - 1) : legacyName;
        String modern = MODERN_NAMES.get(name);
        return modern == null ? name : modern;
    }

    @Override
    public String status() {
        if (!isEnabled()) {
            return "";
        }
        if (all.isOn()) {
            return "Hiding all particles";
        }
        int hidden = 0;
        for (BooleanSetting group : groups) {
            if (group.isOn()) {
                hidden++;
            }
        }
        if (hidden == 0) {
            return "Nothing selected";
        }
        return "Hiding " + hidden + (hidden == 1 ? " group" : " groups");
    }

    private BooleanSetting group(String name, String description, String... particles) {
        BooleanSetting group = add(new BooleanSetting(name, description, false));
        groups.add(group);
        for (String particle : particles) {
            groupByParticle.put(particle, group);
        }
        return group;
    }

    private static boolean hasCombatUpdateParticles() {
        return !Recte.platform().minecraftVersion().equals("1.8.9");
    }
}
