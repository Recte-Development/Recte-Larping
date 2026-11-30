package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.event.KeyEvent;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.anim.EmoteCatalog;
import cc.recte.module.impl.anim.EmoteHost;
import cc.recte.module.impl.anim.EmotePlayer;
import cc.recte.module.impl.anim.EmoteSample;
import cc.recte.module.impl.anim.EmoteWheel;
import cc.recte.platform.Keys;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

import java.util.function.Consumer;

/**
 * Hold the wheel key to pick one of eight emotes from a wheel and dance it on your own player, only on your screen.
 * Versions tick it with their {@link EmoteHost} and pose the local player's model from {@link #weight} and
 * {@link #sample} while it emotes.
 */
public final class Emotes extends Module {
    /** Slots in setting order, as the wheel places them. */
    private static final String[] SLOT_PLACES = {
            "Top", "Right", "Bottom", "Left", "Top right", "Bottom right", "Bottom left", "Top left"};

    private final KeySetting wheelKey = add(new KeySetting("Wheel Key",
            "Hold to open the emote wheel, release over an emote to play it", Keys.byName("B")));
    private final ModeSetting[] slots = new ModeSetting[SLOT_PLACES.length];
    private final BooleanSetting thirdPerson;
    private final NumberSetting musicVolume;
    private final EmotePlayer player = new EmotePlayer();
    private final Consumer<KeyEvent> wheelOpener = this::openWheel;
    private IdleEmote idle;
    private EmoteHost host;
    private boolean wheelOpen;

    public Emotes() {
        super("Emotes", "Hold a key to pick an emote from a wheel, like in Fortnite", Category.COSMETICS);
        for (int slot = 0; slot < slots.length; slot++) {
            // The reference fills every slot; of its emotes Recte ships Floss, in the reference's slot 4.
            slots[slot] = add(new ModeSetting("Slot " + (slot + 1), SLOT_PLACES[slot] + " emote on the wheel",
                    slot == 3 ? "Floss" : EmoteCatalog.EMPTY, EmoteCatalog.slotOptions()));
        }
        thirdPerson = add(new BooleanSetting("Third Person",
                "Switch to third person while an emote plays, then switch back", true));
        musicVolume = add(new NumberSetting("Music Volume", "Loudness of your emote songs from the emote music "
                + "resource pack; 0% is silent. Players and Master sliders also apply", 0.3, 0.0, 1.0, 0.05));
    }

    void attachIdle(IdleEmote idle) {
        this.idle = idle;
    }

    @Override
    protected void onEnable() {
        Recte.events().subscribe(KeyEvent.class, wheelOpener);
    }

    @Override
    protected void onDisable() {
        Recte.events().unsubscribe(KeyEvent.class, wheelOpener);
        if (!keepsIdleEmote()) {
            player.end("module disabled", host);
        }
    }

    /** An idle emote outlives this module while Idle Emote is on. */
    private boolean keepsIdleEmote() {
        return player.isIdle() && idle != null && idle.isEnabled();
    }

    /**
     * Every client tick while Emotes or Idle Emote is on. The host is also kept for emotes started from the
     * wheel between ticks.
     */
    public void tick(EmoteHost host) {
        this.host = host;
        if (isEnabled() || keepsIdleEmote()) {
            player.tick(host);
        }
    }

    private void openWheel(KeyEvent event) {
        if (event.isPressed() && event.key() == wheelKey.key() && host != null && host.player() != null
                && host.isAlive()) {
            wheelOpen = true;
            Recte.platform().screens().open(new EmoteWheel(this));
        }
    }

    /** How strongly the local player's emote shows this frame: 0 without one, 1 once it has blended in. */
    public float weight(float partialTicks) {
        return player.weight(partialTicks);
    }

    /** The local player's emote pose this frame; only while {@link #weight} is above 0. */
    public void sample(float partialTicks, EmoteSample out) {
        player.sample(partialTicks, out);
    }

    /** The body keeps facing where the player looked when the emote started, in degrees. */
    public float startYaw() {
        return player.startYaw();
    }

    public boolean isWheelOpen() {
        return wheelOpen;
    }

    public int wheelKey() {
        return wheelKey.key();
    }

    /** The emote name in each slot, or {@link EmoteCatalog#EMPTY}. */
    public String slot(int slot) {
        return slots[slot].get();
    }

    /** Playing an emote that is not blending out. */
    public boolean isPlaying() {
        return player.isPlaying();
    }

    /** The playing emote's name, or "" when none plays. */
    public String playing() {
        return player.isPlaying() ? player.name() : "";
    }

    public void play(int slot) {
        EmoteCatalog.Emote emote = EmoteCatalog.byName(slots[slot].get());
        if (emote != null && isEnabled() && host != null && host.player() != null) {
            player.play(emote, host, thirdPerson.isOn(), () -> musicVolume.get());
        }
    }

    public void stop(String reason) {
        player.stop(reason, host);
    }

    public void wheelClosed() {
        wheelOpen = false;
    }

    boolean isEmoting() {
        return player.isEmoting();
    }

    boolean isPlayingIdle() {
        return player.isPlaying() && player.isIdle();
    }

    boolean startIdle(EmoteCatalog.Emote emote, EmoteHost host) {
        return !player.isEmoting() && player.startIdle(emote, host);
    }

    /** Blends an idle emote out while either module still ticks it, else ends it. */
    void stopIdle(String reason) {
        if (!player.isIdle()) {
            return;
        }
        if (isEnabled() || idle.isEnabled()) {
            player.stop(reason, host);
        } else {
            player.end(reason, host);
        }
    }
}
