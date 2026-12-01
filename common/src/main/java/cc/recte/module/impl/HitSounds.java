package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.module.impl.effect.EffectFrame;
import cc.recte.module.impl.effect.EffectModule;
import cc.recte.module.impl.effect.EffectWorld;
import cc.recte.module.impl.effect.Effects;
import cc.recte.module.impl.effect.HitEvent;
import cc.recte.module.impl.effect.HitSoundOutput;
import cc.recte.module.impl.effect.Mesh;
import cc.recte.module.impl.effect.PlayerState;
import cc.recte.platform.Services;
import cc.recte.platform.Sounds;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Plays a chosen sound, or two, when you hit something, and can mute vanilla's attack sounds meanwhile. Sounds the
 * reference may not hand on (the Rust headshot and the sounds licensed to it alone) play from files you import.
 */
public final class HitSounds extends EffectModule {
    /** The sounds Random Sound picks from, and Second Sound offers after "None". */
    static final String[] SOUNDS = {"Attack Crit", "Attack Strong", "Attack Weak", "Attack Sweep", "Attack Knockback",
            "Orb Pickup", "Level Up", "Totem Use", "Anvil Land", "Bell", "Anime", "Blade Ball", "Chink", "Click",
            "Copper Bell", "Crystal", "Glass 1", "Glass 2", "Metal Bat", "Neverlose", "Punch", "Slice", "Tap", "Water",
            "Rust Headshot"};
    private static final List<String> VANILLA = Arrays.asList("Attack Crit", "Attack Strong", "Attack Weak",
            "Attack Sweep", "Attack Knockback", "Orb Pickup", "Level Up", "Totem Use", "Anvil Land", "Bell");
    /** Bundled sounds, by their sounds.json event. */
    private static final List<String> BUNDLED = Arrays.asList("Glass", "Round Hit", "Crisp Tick");
    /** Vanilla stays muted this long after a hit. */
    private static final long MUTE_NANOS = 800_000_000L;
    private static final Set<String> VANILLA_ATTACK_SOUNDS = new HashSet<String>(Arrays.asList(
            "minecraft:entity.player.attack.strong", "minecraft:entity.player.attack.weak",
            "minecraft:entity.player.attack.crit", "minecraft:entity.player.attack.sweep",
            "minecraft:entity.player.attack.knockback", "minecraft:entity.player.attack.nodamage"));

    private final NumberSetting volume = add(new NumberSetting("Volume",
            "Custom hit sound loudness; 0% is silent, 100% is original volume, 200% boosts playback. "
                    + "Players and Master sliders also apply", 1, 0, 2, 0.05).displayAsPercent());
    private final ModeSetting sound = add(new ModeSetting("Sound", "Choose the hit sound", "Attack Crit",
            withExtras(SOUNDS, false)).aliasOption("Impact", "Rust Headshot"));
    private final NumberSetting pitch = add(new NumberSetting("Pitch",
            "1 is the original sound; lower is deeper and higher is brighter", 1, 0.5, 2, 0.05));
    private final NumberSetting pitchRandom = add(new NumberSetting("Pitch Random",
            "Random pitch variation around the chosen pitch", 0, 0, 1, 0.05));
    private final BooleanSetting randomSound = add(new BooleanSetting("Random Sound", "Choose a random sound on each hit",
            false));
    private final ModeSetting secondSound = add(new ModeSetting("Second Sound", "Layer an additional hit sound", "None",
            withExtras(SOUNDS, true)).aliasOption("Impact", "Rust Headshot"));
    private final BooleanSetting onlyPlayers = add(new BooleanSetting("Only Players",
            "Play feedback only for player targets", false));
    private final BooleanSetting onlyCrit = add(new BooleanSetting("Only Crit", "Play feedback only for critical attacks",
            false));
    private final BooleanSetting muteVanillaSounds = add(new BooleanSetting("Mute normal hit sounds",
            "Mute vanilla attack impacts, critical hits and sweeps locally; other sounds stay audible", true));
    private final BooleanSetting mobSounds = add(new BooleanSetting("Mob Sounds",
            "Also play hit sounds for mobs and other non-player entities", true));

    private final Path imported;
    private final Random random = new Random();
    private HitSoundOutput output;
    private EffectWorld world;
    private int ticks;
    private int lastHitTick = Integer.MIN_VALUE;
    private long muteUntil = System.nanoTime();
    /** Why the last sound did not play, for {@link #status}. */
    private String problem = "";
    private long labelsCheckedAt;
    private boolean labelsStale = true;
    private String missingImport = "";

    public HitSounds() {
        this(Recte.platform().configDir().resolve("imported"));
    }

    /** Imported sounds are read from {@code imported/sounds/hit/}, mirroring the reference's asset folder. */
    HitSounds(Path imported) {
        super("Hit Sounds", "Plays your own sounds when you hit something");
        this.imported = imported;
        add(new ActionSetting("Preview sound", "Play the chosen sounds once", this::preview));
        mobSounds.visibleWhen(() -> !onlyPlayers.isOn());
        sound.visibleWhen(() -> !randomSound.isOn());
    }

    private static String[] withExtras(String[] sounds, boolean none) {
        List<String> options = new ArrayList<String>();
        if (none) {
            options.add("None");
        }
        options.addAll(Arrays.asList(sounds));
        if (!none) {
            options.addAll(BUNDLED);
        }
        return options.toArray(new String[0]);
    }

    /** Whether vanilla should skip a sound: one of its attack sounds, within a moment of your hit. */
    public static boolean mutesVanillaSound(String soundId) {
        HitSounds hitSounds = Effects.find(HitSounds.class);
        return hitSounds != null && hitSounds.isEnabled() && hitSounds.muteVanillaSounds.isOn()
                && System.nanoTime() - hitSounds.muteUntil <= 0 && VANILLA_ATTACK_SOUNDS.contains(soundId);
    }

    /** The file an imported sound plays from, or null for sounds that are not imported. */
    Path importedFile(String name) {
        if (name.equals("Rust Headshot")) {
            return imported.resolve("sounds/hit/impact.ogg");
        }
        if (VANILLA.contains(name) || BUNDLED.contains(name) || name.equals("None")) {
            return null;
        }
        return imported.resolve("sounds/hit/clarity_" + name.toLowerCase(Locale.ROOT).replace(" ", "") + ".ogg");
    }

    @Override
    public String status() {
        refreshImports();
        return !problem.isEmpty() ? problem : missingImport;
    }

    /** Labels sounds whose files are missing, and names the first one the current choice needs. */
    private void refreshImports() {
        long now = System.nanoTime();
        if (!labelsStale && now - labelsCheckedAt < 1_000_000_000L) {
            return;
        }
        labelsStale = false;
        labelsCheckedAt = now;
        missingImport = "";
        for (String name : SOUNDS) {
            Path file = importedFile(name);
            if (file == null) {
                continue;
            }
            boolean present = Files.isRegularFile(file);
            String label = present ? name : name + " (not imported)";
            sound.labelOption(name, label);
            secondSound.labelOption(name, label);
            boolean chosen = (!randomSound.isOn() && sound.is(name)) || secondSound.is(name);
            if (!present && chosen && missingImport.isEmpty()) {
                missingImport = "Import " + imported.relativize(file).toString().replace('\\', '/')
                        + " into config/recte/imported to use " + name;
            }
        }
    }

    @Override
    protected void onEnable() {
        problem = "";
        labelsStale = true;
    }

    @Override
    public void clear() {
        if (output != null) {
            output.stop();
        }
    }

    @Override
    public void tick(EffectWorld world) {
        this.world = world;
        ticks++;
    }

    @Override
    public void render(EffectFrame frame, Mesh mesh) {
    }

    @Override
    public void onAttack(boolean targetIsPlayer, double x, double y, double z) {
        if (world == null || (!targetIsPlayer && (onlyPlayers.isOn() || !mobSounds.isOn()))) {
            return;
        }
        if (onlyCrit.isOn() && !(isLiving(x, y, z) && critical(world.player()))) {
            return;
        }
        if (lastHitTick == ticks) {
            return;
        }
        lastHitTick = ticks;
        muteUntil = System.nanoTime() + MUTE_NANOS;
        if (volume.get() > 0) {
            playChosen();
        }
    }

    private void preview() {
        muteUntil = System.nanoTime() + MUTE_NANOS;
        playChosen();
    }

    /** Attack hooks report living targets as hits before calling onAttack; see {@link EffectWorld#hits}. */
    private boolean isLiving(double x, double y, double z) {
        for (HitEvent hit : world.hits()) {
            if (Math.abs(hit.centerX() - x) < 1e-6 && Math.abs(hit.centerY() - y) < 1e-6
                    && Math.abs(hit.centerZ() - z) < 1e-6) {
                return true;
            }
        }
        return false;
    }

    /** Vanilla's client-side crit conditions: falling, fully charged, and not held up by anything. */
    static boolean critical(PlayerState p) {
        return p.motionY < 0 && p.attackStrength >= 1f && !p.onGround && !p.onLadder && !p.inWater && !p.inLava
                && !p.blind && !p.riding && !p.flying && !p.gliding;
    }

    private void playChosen() {
        problem = "";
        play(randomSound.isOn() ? randomAvailable() : sound.get());
        if (!secondSound.is("None")) {
            play(secondSound.get());
        }
    }

    /** A random sound among those that can play here: imported ones only once their file is in place. */
    private String randomAvailable() {
        List<String> playable = new ArrayList<String>();
        for (String name : SOUNDS) {
            Path file = importedFile(name);
            if (file == null || Files.isRegularFile(file)) {
                playable.add(name);
            }
        }
        return playable.get(random.nextInt(playable.size()));
    }

    /** Above 100%, a second voice plays the excess in step with the first, as vanilla clamps one voice at 100%. */
    private void play(String name) {
        float pitchValue = (float) Math.max(0.5, Math.min(2, pitch.get() + (random.nextDouble() * 2 - 1) * pitchRandom.get()));
        float loudness = volume.floatValue();
        voice(name, Math.min(1f, loudness), pitchValue);
        if (loudness > 1f) {
            voice(name, loudness - 1f, pitchValue);
        }
    }

    private void voice(String name, float loudness, float pitchValue) {
        try {
            if (BUNDLED.contains(name)) {
                Recte.platform().sounds().play("hit." + name.toLowerCase(Locale.ROOT).replace(' ', '_'),
                        Sounds.Channel.PLAYERS, loudness, pitchValue);
                return;
            }
            Path file = importedFile(name);
            if (file != null) {
                if (Files.isRegularFile(file)) {
                    output().playFile(file, loudness, pitchValue);
                } else {
                    problem = "Import " + imported.relativize(file).toString().replace('\\', '/')
                            + " into config/recte/imported to use " + name;
                }
            } else if (!output().playVanilla(name, loudness, pitchValue)) {
                problem = "Minecraft " + Recte.platform().minecraftVersion() + " has no " + name + " sound";
            }
        } catch (UnsupportedOperationException e) {
            problem = name + " cannot play on this version yet";
        } catch (IOException e) {
            problem = "Could not play " + name + ": " + e.getMessage();
        }
    }

    private HitSoundOutput output() {
        if (output == null) {
            output = Services.get(HitSoundOutput.class);
        }
        return output;
    }
}
