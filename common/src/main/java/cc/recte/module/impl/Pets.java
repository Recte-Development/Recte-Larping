package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.gui.render.Canvas;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.cosmetic.PetCompanion;
import cc.recte.module.impl.cosmetic.PetFinish;
import cc.recte.module.impl.cosmetic.PetMeshes;
import cc.recte.module.impl.cosmetic.PetStyle;
import cc.recte.platform.FontRole;
import cc.recte.platform.Renderer;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;
import cc.recte.theme.Theme;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * A companion that follows the local player and shows notifications in speech bubbles above itself. Versions
 * advance and draw it from their world pass and report where its bubble anchor lands on screen; the bubble is drawn
 * here, on the HUD. Only you see it.
 */
public final class Pets extends Module {
    /** A colour left at this value follows the theme accent. */
    private static final int FOLLOW_THEME = 0xFFE9B949;
    private static final String SAHUR = PetStyle.SAHUR.label();
    private static final long LABEL_FRESH_NANOS = TimeUnit.MILLISECONDS.toNanos(250);
    private static final int MAX_PENDING = 4;
    private static final int BUBBLE = 0xF4F5F4F0;
    private static final float BUBBLE_HEIGHT = 34;
    private static final float TEXT_WIDTH = 220;

    private final ModeSetting pet = add(new ModeSetting("Pet", "Companion style", SAHUR, "Dragon", "Jellyfish",
            "Rune Orb", "Ghost", SAHUR));
    private final BooleanSetting realism = add(new BooleanSetting("Realism",
            "Detailed anatomy, natural finishes and reactive gaze", false));
    private final ModeSetting realisticPet = add(new ModeSetting("Realistic Pet", "Detailed companion style", SAHUR,
            "Dragon", "Jellyfish", "Rune Orb", "Bee", "Ghost", SAHUR));
    private final NumberSetting realisticSize = add(new NumberSetting("Realistic Size", "Detailed companion size",
            1.0, 0.5, 2.5, 0.05));
    private final NumberSetting size = add(new NumberSetting("Size", "Pet size", 1.3, 0.5, 2.5, 0.05));
    private final ModeSetting position = add(new ModeSetting("Position", "Where the companion follows", "Shoulder",
            "Shoulder", "Orbit", "Behind"));
    private final BooleanSetting sparkleTrail = add(new BooleanSetting("Sparkle trail", "Sparks follow the companion",
            true));
    private final BooleanSetting inFirstPerson = add(new BooleanSetting("In first person",
            "Show the companion in first person", true));
    private final BooleanSetting speechBubbles = add(new BooleanSetting("Speech bubbles",
            "Show notifications above an on-screen companion", true));
    private final ModeSetting colorMode = add(new ModeSetting("Color mode", "Realistic companion palette", "Natural",
            "Natural", "Theme", "Custom"));
    private final ColorSetting customColor = add(new ColorSetting("Custom color", "Realistic companion glow",
            FOLLOW_THEME));
    private final Map<PetStyle, StyleSettings> styles = new EnumMap<PetStyle, StyleSettings>(PetStyle.class);

    private final PetCompanion companion = new PetCompanion();
    private final ArrayDeque<Bubble> pending = new ArrayDeque<Bubble>();
    private Bubble current;
    private long currentStart;
    private boolean labelVisible;
    private float labelX;
    private float labelY;
    private long labelSeenAt;
    private boolean shown;
    private long ticks;

    public Pets() {
        super("Pets", "A little pet that follows you around and talks in speech bubbles. Only you can see it",
                Category.COSMETICS);
        styles.put(PetStyle.DRAGON, new StyleSettings(PetStyle.DRAGON, 50, "Scales", "Obsidian", "Gold"));
        styles.put(PetStyle.JELLYFISH, new StyleSettings(PetStyle.JELLYFISH, 70, "Glass", "Energy", "Crystal"));
        styles.put(PetStyle.RUNE_ORB, new StyleSettings(PetStyle.RUNE_ORB, 70, "Glass", "Crystal", "Obsidian"));
        styles.put(PetStyle.GHOST, new StyleSettings(PetStyle.GHOST, 50, "Wisp", "Silk", "Glass"));
        for (Setting<?> companion : new Setting<?>[] {pet, realism, realisticPet,
                realisticSize, size}) {
            companion.inSection("Companion");
        }
        for (Setting<?> follow : new Setting<?>[] {position, sparkleTrail,
                inFirstPerson, speechBubbles}) {
            follow.inSection("Follow");
        }
        colorMode.inSection("Finish");
        customColor.inSection("Finish");
        pet.visibleWhen(() -> !realism.isOn());
        realisticPet.visibleWhen(realism::isOn);
        realisticSize.visibleWhen(realism::isOn);
        size.visibleWhen(() -> !realism.isOn());
        colorMode.visibleWhen(() -> realism.isOn() && !realisticPet.is(SAHUR));
        customColor.visibleWhen(() -> colorMode.isVisible() && colorMode.is("Custom"));
        speechBubbles.onChange(() -> {
            if (!speechBubbles.isOn()) {
                clearBubbles();
            }
        });
    }

    @Override
    protected void onEnable() {
        reset();
    }

    @Override
    protected void onDisable() {
        reset();
    }

    private void reset() {
        companion.reset();
        clearBubbles();
        shown = false;
        labelVisible = false;
    }

    /** Game time stops while the game is paused, and the pet with it. */
    @Override
    public void onTick() {
        ticks++;
    }

    @Override
    public String status() {
        return isEnabled() && style() == PetStyle.SAHUR && PetMeshes.sahur() == null
                ? "The Tung Tung Tung Sahur model failed to load; see the log" : "";
    }

    public PetStyle style() {
        return PetStyle.byLabel(realism.isOn() ? realisticPet.get() : pet.get());
    }

    public boolean isRealistic() {
        return realism.isOn();
    }

    /**
     * Advances the pet to this frame; returns whether it shows. The scene's level and player decide when it starts
     * over.
     */
    public boolean update(float partialTicks, PetCompanion.Scene scene) {
        PetStyle style = style();
        if (style == PetStyle.SAHUR && PetMeshes.sahur() == null) {
            shown = false;
            return false;
        }
        double scale = (realism.isOn() ? realisticSize.get() : size.get()) * (style == PetStyle.SAHUR ? 1.2 : 1);
        shown = companion.update((ticks + partialTicks) * 0.05, scene, style, realism.isOn(), scale,
                PetCompanion.Position.byLabel(position.get()), sparkleTrail.isOn(), inFirstPerson.isOn(), glow());
        if (!shown) {
            labelVisible = false;
        }
        return shown;
    }

    public PetCompanion companion() {
        return companion;
    }

    /** The finish the pet's own settings choose; Realism draws every pet matte regardless. */
    public PetFinish finish() {
        return settingsOf(style()).finish();
    }

    /** The main body color. */
    public int body() {
        PetStyle style = style();
        if (style == PetStyle.SAHUR) {
            return 0xFFFFFFFF;
        }
        if (realism.isOn()) {
            return style.realistic();
        }
        StyleSettings settings = settingsOf(style);
        PetFinish finish = settings.finish();
        return finish.tint(settings.naturalColours.isOn() ? finish.natural() : followTheme(settings.colour.argb()));
    }

    /** The color of the glowing parts and of the sparks. */
    public int glow() {
        PetStyle style = style();
        if (style == PetStyle.SAHUR) {
            return Theme.ACCENT;
        }
        if (realism.isOn()) {
            return colorMode.is("Theme") ? Theme.ACCENT
                    : colorMode.is("Custom") ? customColor.argb() : style.realistic();
        }
        return followTheme(settingsOf(style).glowColour.argb());
    }

    /** How strongly the pet glows, 0..1; it also sets the sparks' alpha. */
    public double glowStrength() {
        PetStyle style = style();
        if (style == PetStyle.SAHUR) {
            return sparkleTrail.isOn() ? 0.5 : 0;
        }
        return realism.isOn() ? 0.6 : settingsOf(style).glow.get() / 100;
    }

    /** Where the bubble anchor landed on screen this frame, in normalized device coordinates (-1..1, +y up). */
    public void label(boolean visible, float ndcX, float ndcY) {
        labelVisible = visible;
        labelX = ndcX;
        labelY = ndcY;
        if (visible) {
            labelSeenAt = System.nanoTime();
        }
    }

    /** The kinds of notification a bubble can carry; each colors the bubble's dot. */
    public enum Notice {
        INFO, SUCCESS, WARNING, DANGER
    }

    /**
     * Shows a notification in the pet's bubble if the pet is on screen to say it; returns whether it took it. A
     * newer notification with the same title replaces an older one; at most four wait, and the oldest is dropped.
     */
    public boolean showNotification(String title, String text, Notice notice, int durationMillis) {
        if (!isEnabled() || !speechBubbles.isOn() || !shown || !labelVisible
                || System.nanoTime() - labelSeenAt > LABEL_FRESH_NANOS) {
            return false;
        }
        for (Iterator<Bubble> it = pending.iterator(); it.hasNext(); ) {
            if (it.next().title.equals(title)) {
                it.remove();
            }
        }
        if (current != null && current.title.equals(title)) {
            current = null;
        }
        int dot = notice == Notice.WARNING ? 0xFFF0C986 : notice == Notice.DANGER ? 0xFFEA6575 : Theme.ACCENT;
        pending.addLast(new Bubble(title, text == null ? "" : text, dot, Math.max(0, durationMillis)));
        while (pending.size() > MAX_PENDING) {
            pending.removeFirst();
        }
        companion.excite(0.6);
        return true;
    }

    /** Drops waiting notifications with this title; the one showing vanishes at once. */
    public void removeNotification(String title) {
        for (Iterator<Bubble> it = pending.iterator(); it.hasNext(); ) {
            if (it.next().title.equals(title)) {
                it.remove();
            }
        }
        if (current != null && current.title.equals(title)) {
            current = null;
        }
    }

    private void clearBubbles() {
        pending.clear();
        current = null;
    }

    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        if (!shown || !labelVisible || !speechBubbles.isOn()) {
            return;
        }
        long now = System.nanoTime();
        if (current != null && (now - currentStart) / 1_000_000 > current.duration + 220) {
            current = null;
        }
        if (current == null && !pending.isEmpty()) {
            current = pending.removeFirst();
            currentStart = now;
        }
        if (current == null) {
            return;
        }
        double age = (now - currentStart) / 1e6;
        double alpha = clamp(age / 120) * (1 - clamp((age - current.duration) / 220));
        double t = clamp(age / 220) - 1;
        float pop = (float) (1 + 2.70158 * t * t * t + 1.70158 * t * t);
        float anchorX = (labelX + 1) * width * 0.5f;
        float anchorY = (1 - labelY) * height * 0.5f;

        Canvas canvas = new Canvas(renderer, Recte.platform().fonts());
        String title = canvas.ellipsize(FontRole.MEDIUM, current.title, TEXT_WIDTH);
        String text = canvas.ellipsize(FontRole.REGULAR, current.text, TEXT_WIDTH);
        float bubbleWidth = Math.max(90, Math.max(Recte.platform().fonts().width(FontRole.MEDIUM, title),
                Recte.platform().fonts().width(FontRole.REGULAR, text)) + 24);
        float x = Math.max(4, Math.min(Math.round(anchorX - bubbleWidth / 2), Math.max(4, width - bubbleWidth - 4)));
        float y = Math.max(4, Math.round(anchorY) - 42);
        int fill = PetFinish.mulAlpha(BUBBLE, alpha);
        canvas.pushTransform();
        canvas.translate(anchorX, anchorY);
        canvas.scale(pop, pop);
        canvas.translate(-anchorX, -anchorY);
        canvas.roundedRect(x, y, bubbleWidth, BUBBLE_HEIGHT, 7, fill);
        float tailX = Math.max(x + 10, Math.min(Math.round(anchorX), x + bubbleWidth - 10));
        for (int row = 0; row < 6; row++) {
            canvas.rect(tailX - 5 + row, y + BUBBLE_HEIGHT + row, 10 - 2 * row, 1, fill);
        }
        canvas.roundedRect(x + 8, y + 9, 3, 3, 1, PetFinish.mulAlpha(current.dot, alpha));
        if (alpha * 255 >= 4) {
            canvas.text(FontRole.MEDIUM, title, x + 16, y + 5, PetFinish.mulAlpha(0xFF22232A, alpha), false);
            canvas.text(FontRole.REGULAR, text, x + 8, y + 19, PetFinish.mulAlpha(0xFF52545D, alpha), false);
        }
        canvas.popTransform();
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private StyleSettings settingsOf(PetStyle style) {
        StyleSettings settings = styles.get(style);
        return settings != null ? settings : styles.get(PetStyle.DRAGON);
    }

    private static int followTheme(int colour) {
        return colour == FOLLOW_THEME ? Theme.ACCENT : colour;
    }

    /** A style's own finish, colour and glow settings. */
    private final class StyleSettings {
        final ModeSetting finish;
        final BooleanSetting naturalColours;
        final ColorSetting colour;
        final NumberSetting glow;
        final ColorSetting glowColour;

        StyleSettings(PetStyle style, double glowDefault, String... finishes) {
            String name = style.label();
            finish = add(new ModeSetting(name + " finish", "Companion surface finish", finishes[0], finishes));
            naturalColours = add(new BooleanSetting(name + " natural colours", "Use the finish palette", false));
            colour = add(new ColorSetting(name + " colour", "Main companion color", FOLLOW_THEME));
            glow = add(new NumberSetting(name + " glow", "Magic glow strength in percent", glowDefault, 0, 100, 5))
                    .suffix("%");
            glowColour = add(new ColorSetting(name + " glow colour", "Companion glow color", FOLLOW_THEME));
            finish.inSection("Finish");
            naturalColours.inSection("Finish");
            colour.inSection("Finish");
            glow.inSection("Glow");
            glowColour.inSection("Glow");
            finish.visibleWhen(() -> pet.is(name) && !realism.isOn());
            naturalColours.visibleWhen(finish::isVisible);
            colour.visibleWhen(() -> finish.isVisible() && !naturalColours.isOn());
            glow.visibleWhen(finish::isVisible);
            glowColour.visibleWhen(() -> finish.isVisible() && glow.get() > 0);
        }

        PetFinish finish() {
            return PetFinish.byLabel(finish.get());
        }
    }

    private static final class Bubble {
        final String title;
        final String text;
        final int dot;
        final int duration;

        Bubble(String title, String text, int dot, int duration) {
            this.title = title;
            this.text = text;
            this.dot = dot;
            this.duration = duration;
        }
    }
}
