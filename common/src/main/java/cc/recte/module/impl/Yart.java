package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.gui.widget.KeybindButton;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.anim.EmoteHost;
import cc.recte.module.impl.anim.EmoteProp;
import cc.recte.module.impl.anim.EmoteSample;
import cc.recte.module.impl.anim.Lungs;
import cc.recte.module.impl.anim.Smoke;
import cc.recte.module.impl.anim.YartPlayer;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Keys;
import cc.recte.platform.Renderer;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.KeySetting;
import cc.recte.setting.ModeSetting;
import cc.recte.theme.Colors;
import cc.recte.theme.Theme;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Press the hit key to take a hit from a yart or a vape on your own player and blow out smoke that stays where you
 * blew it; hold the key to draw longer for a bigger cloud. Hit too hard and the lungs collapse. Only you see it.
 * Versions tick it with their {@link EmoteHost}, pose the player from {@link #weight} and {@link #sample} while no
 * emote plays, and draw its prop and smoke.
 */
public final class Yart extends Module {
    private static final int OVERLAY_RGB = 0x4A0000;
    private static final int OVERLAY_BANDS = 12;
    private static final int WARNING = 0xFFE8A33A;
    private static final int DANGER = 0xFFE5484D;
    private static final int SUCCESS = 0xFF46A758;
    private static final Logger LOGGER = LogManager.getLogger(Yart.class);

    private final KeySetting hitKey = add(new KeySetting("Hit Key",
            "Press to take a hit; hold it to keep drawing and blow a bigger cloud", Keys.byName("H")));
    private final ModeSetting model = add(new ModeSetting("Model",
            "What you smoke: a rolled yart with a glowing ember, or a box-mod vape that blows big clouds", "Yart",
            "Yart", "Vape"));
    private final BooleanSetting lungCollapse = add(new BooleanSetting("Lung Collapse",
            "Hit it too hard and your lung collapses: you cough, the screen goes dark red and you wait it out", true));
    private final Emotes emotes;
    private final YartPlayer player = new YartPlayer();
    private final Lungs lungs = new Lungs();
    private boolean keyWasDown;
    /** Whether {@link #keyWasDown} has been read since the module was turned on. */
    private boolean keyKnown;
    private String toastTitle;
    private String toastText;
    private int toastColor;
    private long toastUntil;

    public Yart(Emotes emotes) {
        super("Yart", "Press a key to hit a yart or a vape and blow out real smoke, even while you move",
                Category.COSMETICS);
        this.emotes = emotes;
        lungCollapse.onChange(() -> {
            if (!lungCollapse.isOn()) {
                lungs.reset();
            }
        });
    }

    @Override
    protected void onEnable() {
        // A key held while turning the module on is not a press; it is read on the first tick, as this also runs
        // at startup before the game has a window.
        keyKnown = false;
    }

    @Override
    protected void onDisable() {
        player.clear("module disabled");
        lungs.reset();
    }

    @Override
    public String status() {
        if (!isEnabled()) {
            return "Idle";
        }
        if (lungs.isCollapsed()) {
            return "Lung collapsed, " + secondsLeft() + "s";
        }
        String prop = player.prop() == null ? "" : player.prop().id();
        if (player.isDrawing()) {
            return "Drawing on the " + prop;
        }
        if (player.isActive()) {
            return "Hitting the " + prop;
        }
        String base = hitKey.key() == Keys.NONE ? "Hit key unbound" : "Press " + KeybindButton.keyName(hitKey.key());
        int lungsPercent = Math.round(lungs.fullness() * 100);
        return lungCollapse.isOn() && lungsPercent >= 5 ? base + ", lungs " + lungsPercent + "%" : base;
    }

    private int secondsLeft() {
        return (lungs.collapsedTicks() + 19) / 20;
    }

    private boolean hitKeyDown() {
        return hitKey.key() != Keys.NONE && Recte.platform().input().isKeyDown(hitKey.key());
    }

    /** Every client tick while enabled. */
    public void tick(EmoteHost host) {
        if (!isEnabled()) {
            return;
        }
        boolean down = hitKeyDown();
        if (!keyKnown) {
            keyWasDown = down;
            keyKnown = true;
        }
        boolean canAct = host.canAct();
        if (down && !keyWasDown && canAct && host.player() != null) {
            hit(host);
        }
        keyWasDown = down;
        boolean inhaling = player.tick(host, down && canAct, emotes.isPlaying());
        switch (lungs.step(inhaling, player.isActive(), lungCollapse.isOn())) {
            case WARN:
                toast("Lungs burning", "Ease off or your lung collapses", WARNING, 3000);
                break;
            case COLLAPSE:
                String name = (player.prop() != null ? player.prop() : chosenProp()).id();
                player.collapse();
                LOGGER.info("Lung collapsed on the {} (hit tick {}); hits refused for {} ticks", name,
                        player.isActive() ? player.ticks() : -1, Lungs.COLLAPSE_TICKS);
                toast("Lung collapsed", "You hit the " + name + " too hard. Breathe for 15s", DANGER, 5000);
                break;
            case RECOVERED:
                toast("Lung recovered", "You can hit it again", SUCCESS, 2500);
                break;
            default:
                break;
        }
        lungs.tickCough(player.hasExhaled());
    }

    private void hit(EmoteHost host) {
        if (player.isActive()) {
            return;
        }
        if (lungs.isCollapsed()) {
            toast("Lung collapsed", "Breathe. You can hit it again in " + secondsLeft() + "s", WARNING, 2000);
            return;
        }
        if (host.isAlive()) {
            emotes.stopIdle("Yart hit");
        }
        String refusal = player.start(chosenProp(), host, hitKeyDown(), emotes.isPlaying());
        if (refusal != null) {
            LOGGER.info("Hit refused: {}", refusal);
        }
    }

    private EmoteProp chosenProp() {
        return model.is("Vape") ? EmoteProp.VAPE : EmoteProp.YART;
    }

    private void toast(String title, String text, int color, long millis) {
        toastTitle = title;
        toastText = text;
        toastColor = color;
        toastUntil = System.currentTimeMillis() + millis;
    }

    /** A hit that is not blending out; Idle Emote waits for it. */
    public boolean isHitActive() {
        return isEnabled() && player.isActive();
    }

    /** How strongly the hit poses the player: 0 without one; 1 while only a cough nods the head. */
    public float weight(float partialTicks) {
        if (!isEnabled()) {
            return 0f;
        }
        float weight = player.weight(partialTicks);
        return weight > 0f ? weight : lungs.cough(partialTicks) > 0f ? 1f : 0f;
    }

    /**
     * The pose while {@link #weight} is above 0. {@code headPitch} is the head's vanilla pitch in radians, which a
     * cough without a hit nods from; {@code canNod} is false while sleeping, swimming or gliding.
     */
    public boolean sample(float partialTicks, boolean crouching, float headPitch, boolean canNod, EmoteSample out) {
        float cough = lungs.cough(partialTicks);
        if (player.weight(partialTicks) > 0f) {
            player.sample(partialTicks, crouching, cough, out);
            return true;
        }
        if (cough > 0f && canNod) {
            YartPlayer.coughSample(headPitch, cough, out);
            return true;
        }
        return false;
    }

    /** The hit's prop, or null for a cough alone. */
    public EmoteProp hitProp() {
        return player.prop();
    }

    /** The animation frame, which times the ember and the vape's lights. */
    public float pose(float partialTicks) {
        return player.prop() == null ? 0f : player.pose(partialTicks);
    }

    public float cough(float partialTicks) {
        return isEnabled() ? lungs.cough(partialTicks) : 0f;
    }

    /** How far a first-person prop has gone away at the hit's early end, 0 to 1. */
    public float exit(float partialTicks) {
        return player.prop() == null ? 0f : player.exit(partialTicks);
    }

    /** The playing hit's smoke, or null; {@link #smokeAge} and {@link #lastEmission} time it. */
    public Smoke.Session smoke() {
        return isEnabled() ? player.session() : null;
    }

    public float smokeAge(float partialTicks) {
        return player.smokeAge(partialTicks);
    }

    public int lastEmission() {
        return player.lastEmission();
    }

    public boolean isStopping() {
        return player.isStopping();
    }

    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        float strength = lungs.overlay(partialTicks);
        if (strength > 0.005f) {
            drawOverlay(renderer, strength, width, height);
        }
        long now = System.currentTimeMillis();
        if (toastTitle != null && now < toastUntil) {
            drawToast(renderer, Recte.platform().fonts(), width, Math.min(1f, (toastUntil - now) / 250f));
        }
    }

    /** A dark red tint and a vignette of twelve bands that darken toward the edges. */
    private static void drawOverlay(Renderer renderer, float strength, int width, int height) {
        renderer.rect(0, 0, width, height, overlayColor(0.1f * strength));
        int step = Math.max(1, Math.min(width, height) / 4 / OVERLAY_BANDS);
        for (int band = 0; band < OVERLAY_BANDS; band++) {
            float fade = 1f - band / (float) OVERLAY_BANDS;
            int color = overlayColor(0.62f * strength * fade * fade);
            int inset = band * step;
            int inner = inset + step;
            renderer.rect(inset, inset, width - 2 * inset, step, color);
            renderer.rect(inset, height - inner, width - 2 * inset, step, color);
            renderer.rect(inset, inner, step, height - 2 * inner, color);
            renderer.rect(width - inner, inner, step, height - 2 * inner, color);
        }
    }

    private static int overlayColor(float alpha) {
        return Math.round(Math.max(0f, Math.min(1f, alpha)) * 255) << 24 | OVERLAY_RGB;
    }

    private void drawToast(Renderer renderer, Fonts fonts, int width, float alpha) {
        float textWidth = Math.max(fonts.width(FontRole.SEMIBOLD, toastTitle), fonts.width(FontRole.REGULAR, toastText));
        float cardWidth = textWidth + 22;
        float x = width - cardWidth - 8;
        float y = 8;
        renderer.roundedRect(x, y, cardWidth, 34, 5, Colors.multiplyAlpha(Theme.WINDOW, alpha));
        renderer.roundedRect(x + 5, y + 6, 2, 22, 1, Colors.multiplyAlpha(toastColor, alpha));
        renderer.text(FontRole.SEMIBOLD, toastTitle, x + 13, y + 6, Colors.multiplyAlpha(Theme.TEXT, alpha), false);
        renderer.text(FontRole.REGULAR, toastText, x + 13, y + 19, Colors.multiplyAlpha(Theme.TEXT_SECONDARY, alpha),
                false);
    }
}
