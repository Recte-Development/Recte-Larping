package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.anim.EmoteCatalog;
import cc.recte.module.impl.anim.EmoteHost;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/** Loops an emote, through the Emotes module's player, once you have stood still for the delay. */
public final class IdleEmote extends Module {
    // The reference defaults to Sad, which users import; the default here has to play out of the box.
    private final ModeSetting emote = add(new ModeSetting("Emote",
            "Loops after you stand still for the delay and stops when you move", "Floss", EmoteCatalog.names()));
    private final NumberSetting delay = add(new NumberSetting("Delay",
            "Seconds of standing still before the emote starts", 3.0, 1.0, 30.0, 0.5).suffix("s"));
    private final Emotes emotes;
    private final Yart yart;
    private int stillTicks;

    public IdleEmote(Emotes emotes, Yart yart) {
        super("Idle Emote", "Plays an emote on loop when you stand still for a few seconds", Category.COSMETICS);
        this.emotes = emotes;
        this.yart = yart;
        emotes.attachIdle(this);
    }

    @Override
    protected void onEnable() {
        stillTicks = 0;
    }

    @Override
    protected void onDisable() {
        stillTicks = 0;
        emotes.stopIdle("Idle Emote turned off");
    }

    @Override
    public String status() {
        String problem = Emotes.labelUnavailable(emote);
        if (problem != null) {
            return problem;
        }
        return emotes.isPlayingIdle() ? "Playing " + emotes.playing() : emote.get();
    }

    /** Every client tick, after {@link Emotes#tick}. */
    public void tick(EmoteHost host) {
        EmoteCatalog.Emote choice = EmoteCatalog.byName(emote.get());
        boolean wheelEmote = emotes.isEmoting() && !emotes.isPlayingIdle();
        if (!isEnabled() || choice == null || host.player() == null || wheelEmote || !standsStill(host)) {
            stillTicks = 0;
            return;
        }
        if (!emotes.isEmoting() && ++stillTicks >= Math.round(delay.get() * 20)) {
            stillTicks = 0;
            emotes.startIdle(choice, host);
        }
    }

    private boolean standsStill(EmoteHost host) {
        return !host.movementPressed() && !host.jumpPressed() && !host.sneakPressed() && !emotes.isWheelOpen()
                && host.isAlive() && !host.spectator() && host.onGround() && host.hurtTime() == 0
                && host.horizontalSpeedSquared() < 1.0E-4 && !host.swinging() && !host.usingItem()
                && !host.riding() && !host.fallFlying() && !host.swimming() && !host.sleeping() && !host.flying()
                && !yart.isHitActive();
    }
}
