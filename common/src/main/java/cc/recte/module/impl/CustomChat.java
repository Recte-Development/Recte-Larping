package cc.recte.module.impl;

import cc.recte.gui.anim.Easing;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.misc.ChatEntry;
import cc.recte.module.impl.misc.ChatFrame;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.setting.Setting;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * Restyles the chat, stamps and stacks messages and keeps a longer history. Version hooks call {@link #active()} and
 * do nothing while it is null. Everything here runs on the client thread, where chat messages arrive and render.
 */
public final class CustomChat extends Module {
    private static final String RECTE = "Recte";
    private static final int LONGER_HISTORY = 1000;
    private static final Map<String, DateTimeFormatter> TIME_FORMATS = new HashMap<String, DateTimeFormatter>();
    private static CustomChat instance;

    private final ModeSetting renderer = add(new ModeSetting("Renderer",
            "Recte restyles the layout, font and panel; Vanilla keeps the native layout with these colors",
            RECTE, RECTE, "Vanilla"));
    private final ModeSetting font = add(new ModeSetting("Font", "Chat text face", "Inter", "Inter", "Minecraft"));
    private final NumberSetting textSize = add(new NumberSetting("Text Size",
            "Chat text size in GUI pixels; 9 is the native size", 9, 6, 14, 0.5));
    private final NumberSetting lineHeight = add(new NumberSetting("Line Height",
            "Line spacing as a multiple of the text height", 1.32, 1.1, 1.8, 0.02));
    private final ModeSetting background = add(new ModeSetting("Background",
            "One panel behind the chat, a bubble per message, a strip per line, or none",
            "Panel", "Panel", "Bubbles", "Lines", "None"));
    private final NumberSetting backgroundOpacity = add(new NumberSetting("Background Opacity", "Background opacity",
            0.45, 0, 1, 0.05));
    private final NumberSetting cornerRadius = add(new NumberSetting("Corner Radius",
            "Rounding of the panel and bubbles", 6, 0, 14, 0.5));
    private final BooleanSetting border = add(new BooleanSetting("Border", "Thin outline around the panel", false));
    private final BooleanSetting accentBar = add(new BooleanSetting("Accent Bar",
            "Theme accent strip beside each message", false));
    private final BooleanSetting antiSpam = add(new BooleanSetting("Anti Spam",
            "Stack a repeated message as [x2] instead of adding it again", true));
    private final NumberSetting spamRange = add(new NumberSetting("Spam Range",
            "How many recent messages a repeat may stack with", 5, 1, 20, 1));
    private final BooleanSetting timestamps = add(new BooleanSetting("Timestamps",
            "Show the time each message arrived", false));
    private final ModeSetting timeFormat = add(new ModeSetting("Time Format", "Timestamp format",
            "HH:mm", "HH:mm", "HH:mm:ss", "h:mm a"));
    private final ModeSetting animation = add(new ModeSetting("Animation", "How new messages enter",
            "Slide", "Slide", "Slide + Fade", "Fade", "None"));
    private final NumberSetting animationSpeed = add(new NumberSetting("Animation Speed", "Entry animation speed",
            1, 0.3, 3, 0.1));
    private final NumberSetting width = add(new NumberSetting("Width",
            "Chat width in GUI pixels; 0 uses the Chat Width option", 0, 0, 600, 10));
    private final NumberSetting xOffset = add(new NumberSetting("X Offset", "Move the chat right", 0, 0, 200, 1));
    private final NumberSetting yOffset = add(new NumberSetting("Y Offset", "Move the chat up", 0, -100, 300, 1));
    private final BooleanSetting longerHistory = add(new BooleanSetting("Longer History",
            "Keep 1000 messages instead of 100", true));

    // Weak keys, so an entry goes away with the message or line it describes. Keys compare with equals, so two
    // equal messages (the same text in the same tick, on versions whose messages are records) share an entry.
    private final Map<Object, ChatEntry> entries = new WeakHashMap<Object, ChatEntry>();
    private final ChatFrame.PanelTop panelTop = new ChatFrame.PanelTop();
    private int layoutVersion;

    public CustomChat() {
        super("Custom Chat", "Stacks repeated messages, adds timestamps and entry animations, and restyles the chat",
                Category.VISUALS);
        Setting.Condition restyled = this::restyles;
        font.visibleWhen(restyled);
        textSize.visibleWhen(restyled);
        lineHeight.visibleWhen(restyled);
        backgroundOpacity.visibleWhen(() -> !background.is("None"));
        cornerRadius.visibleWhen(() -> restyles() && !background.is("Lines") && !background.is("None"));
        border.visibleWhen(() -> restyles() && background.is("Panel"));
        spamRange.visibleWhen(antiSpam::isOn);
        timeFormat.visibleWhen(timestamps::isOn);
        animationSpeed.visibleWhen(() -> !animation.is("None"));
        width.visibleWhen(restyled);
        xOffset.visibleWhen(restyled);
        yOffset.visibleWhen(restyled);
        // These change how messages wrap or what they say, so the history is wrapped again. While the module is
        // off nothing is decorated, and turning it on wraps everything anyway.
        Runnable rewrap = () -> {
            if (isEnabled()) {
                layoutVersion++;
            }
        };
        renderer.onChange(rewrap);
        font.onChange(rewrap);
        textSize.onChange(rewrap);
        timestamps.onChange(rewrap);
        timeFormat.onChange(rewrap);
        width.onChange(rewrap);
        instance = this;
    }

    /** The module while it is enabled, otherwise null, also before {@code Recte.init}. */
    public static CustomChat active() {
        CustomChat chat = instance;
        return chat != null && chat.isEnabled() ? chat : null;
    }

    /**
     * Changes whenever wrapped lines go stale, including when the module is turned on or off, so a version hook that
     * remembers the last value can wrap the history again once, even after the module is disabled.
     */
    public static int layoutVersion() {
        CustomChat chat = instance;
        return chat == null ? 0 : chat.layoutVersion;
    }

    @Override
    protected void onEnable() {
        layoutVersion++;
    }

    @Override
    protected void onDisable() {
        layoutVersion++;
        panelTop.forget();
    }

    public boolean restyles() {
        return renderer.is(RECTE);
    }

    /** Whether the restyled chat's text is Inter, which Recte draws, instead of the game's font. */
    public boolean drawsInter() {
        return restyles() && font.is("Inter");
    }

    /** Panel, Bubbles, Lines or None. */
    public String background() {
        return background.get();
    }

    public float backgroundOpacity() {
        return backgroundOpacity.floatValue();
    }

    /** In GUI pixels. */
    public float cornerRadius() {
        return cornerRadius.floatValue();
    }

    public boolean border() {
        return border.isOn();
    }

    public boolean accentBar() {
        return accentBar.isOn();
    }

    public boolean animates() {
        return !animation.is("None");
    }

    /** How many messages, and wrapped lines, the chat keeps instead of vanilla's limit. */
    public int historyLimit(int vanilla) {
        return longerHistory.isOn() ? LONGER_HISTORY : vanilla;
    }

    /**
     * The chat width in GUI pixels before the text scale: the Width setting is the width on screen, so it is divided
     * by the scale the restyled chat is drawn at.
     */
    public int width(int vanilla) {
        if (!restyles() || width.get() < 1) {
            return vanilla;
        }
        return Math.max(40, (int) Math.floor(width.get() / textScale() + 1.0E-4));
    }

    /** Extra space between lines as a fraction of the text height, in place of the Chat Line Spacing option. */
    public double lineSpacing(double vanilla) {
        return restyles() ? Math.max(0, Math.min(1, lineHeight.get() - 1)) : vanilla;
    }

    /** Distance between line bottoms for 9 pixel text at that spacing, as the 1.21.11 chat computes it. */
    public static int linePitch(double spacing) {
        return (int) (9 * (spacing + 1));
    }

    /** Distance from a line's bottom up to its text, as the 1.21.11 chat computes it. */
    public static int textOffset(double spacing) {
        return (int) Math.round(8 * (spacing + 1) - 4 * spacing);
    }

    /** Scale of the restyled chat relative to the Chat Text Size option, applied around its bottom left corner. */
    public float textScale() {
        return restyles() ? textSize.floatValue() / 9 : 1;
    }

    /** GUI pixels to move the restyled chat right. */
    public float offsetX() {
        return restyles() ? xOffset.floatValue() : 0;
    }

    /** GUI pixels to move the restyled chat up. */
    public float offsetY() {
        return restyles() ? yOffset.floatValue() : 0;
    }

    /**
     * Index in a newest-first list of the message that one with this text repeats, or -1. Only the newest Spam Range
     * messages count, and they compare by their text before Custom Chat's decorations.
     */
    public int findRepeat(List<?> newestFirst, String text, Function<Object, String> plainText) {
        if (!antiSpam.isOn() || text.trim().isEmpty()) {
            return -1;
        }
        int range = Math.min(spamRange.intValue(), newestFirst.size());
        for (int i = 0; i < range; i++) {
            Object message = newestFirst.get(i);
            ChatEntry entry = entries.get(message);
            if (text.equals(entry != null ? entry.text() : plainText.apply(message))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The entry for a message arriving now. It counts one more than the repeat it replaces, if any; a repeat that
     * arrived while the module was off counts as one.
     */
    public ChatEntry arrive(String text, Object replacedMessage) {
        int count = 1;
        if (replacedMessage != null) {
            ChatEntry replaced = entries.get(replacedMessage);
            count += replaced == null ? 1 : replaced.count();
        }
        return new ChatEntry(text, count, System.currentTimeMillis());
    }

    /** What Custom Chat knows about a message or wrapped line, or null. */
    public ChatEntry entry(Object key) {
        return entries.get(key);
    }

    public void remember(Object key, ChatEntry entry) {
        entries.put(key, entry);
    }

    /** "[12:30] " for the time the message arrived, or null when timestamps are off or the time is unknown. */
    public String timestamp(ChatEntry entry) {
        if (!timestamps.isOn() || entry == null || !entry.hasArrivalTime()) {
            return null;
        }
        return "[" + timeFormatter(timeFormat.get()).format(Instant.ofEpochMilli(entry.arrivedMillis())) + "] ";
    }

    /** " [x3]" for a message that replaced repeats of itself, otherwise null. */
    public static String repeatSuffix(ChatEntry entry) {
        return entry != null && entry.count() > 1 ? " [x" + entry.count() + "]" : null;
    }

    private static DateTimeFormatter timeFormatter(String pattern) {
        DateTimeFormatter formatter = TIME_FORMATS.get(pattern);
        if (formatter == null) {
            formatter = DateTimeFormatter.ofPattern(pattern, Locale.ROOT).withZone(ZoneId.systemDefault());
            TIME_FORMATS.put(pattern, formatter);
        }
        return formatter;
    }

    /** How far a line's entry animation has run, from 0 to 1, given the line's age in ticks. */
    public float entryProgress(float ageTicks) {
        if (!animates()) {
            return 1;
        }
        float duration = (float) Math.max(1, 8 / Math.max(0.2, animationSpeed.get()));
        return (float) Easing.CUBIC_OUT.apply(ageTicks / duration);
    }

    /** Horizontal offset in chat units of a line whose entry animation is at that progress. */
    public float entrySlide(float progress) {
        return animation.get().startsWith("Slide") ? -(1 - progress) * 40 : 0;
    }

    /** Opacity multiplier of a line whose entry animation is at that progress. */
    public float entryOpacity(float progress) {
        return animates() ? progress : 1;
    }

    /**
     * Starts one chat draw. unitsPerGuiPixel converts GUI pixels to the chat's own units, pixelsPerUnit converts
     * chat units to screen pixels.
     */
    public ChatFrame frame(float unitsPerGuiPixel, float pixelsPerUnit) {
        return new ChatFrame(this, panelTop, unitsPerGuiPixel, pixelsPerUnit);
    }
}
