package cc.recte.module.impl;

import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.lyrics.LyricLines;
import cc.recte.module.impl.lyrics.LyricTrail;
import cc.recte.module.impl.lyrics.LyricsFrame;
import cc.recte.module.impl.lyrics.LyricsService;
import cc.recte.module.impl.lyrics.LyricsWorld;
import cc.recte.module.impl.lyrics.MediaPlayer;
import cc.recte.module.impl.lyrics.TextMesh;
import cc.recte.module.impl.lyrics.WorldText;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;
import cc.recte.theme.Theme;

import java.util.List;

/**
 * The lyrics of the song playing in a desktop player, as lines of text floating near the crosshair. Each version
 * calls {@link #frame} from its world pass and draws the mesh it returns.
 */
public final class WorldLyrics extends Module {
    private static final double LINE_REVEAL_SECONDS = 0.75;
    private static final double WORD_REVEAL_SECONDS = 0.22;
    /** How far ahead a line looks for a wall when Through Walls is off, and how far in front of it it stays. */
    private static final double WALL_SEARCH = 7.99;
    private static final double WALL_GAP = 0.35;
    private static WorldLyrics instance;

    private final ModeSetting style = add(new ModeSetting("Style", "Fixed plane tilt for new lyric lines",
            "Calm", "Calm", "Floating", "Dreamy"));
    private final ModeSetting motion = add(new ModeSetting("Motion", "How letters enter, move while sung and leave",
            "Pop", "Pop", "Wave", "Fade"));
    private final NumberSetting density = add(new NumberSetting("Density", "Length and amount of fading lyric trail",
            16, 4, 32, 1));
    private final NumberSetting size = add(new NumberSetting("Size", "World text size", 1, 0.5, 2, 0.1));
    private final ColorSetting color = add(new ColorSetting("Color", "Lyric tint", 0xFFF4EFFF));
    private final BooleanSetting gradient = add(new BooleanSetting("Gradient",
            "Flow the lyric tint into the client accent color", true));
    private final BooleanSetting glow = add(new BooleanSetting("Glow", "Soft text bloom", true));
    private final BooleanSetting throughWalls = add(new BooleanSetting("Through Walls",
            "Keep lyrics visible behind blocks and entities", true));
    private final ModeSetting mediaPlayer = add(new ModeSetting("Player", "Desktop app whose song is shown",
            MediaPlayer.SPOTIFY.label(), MediaPlayer.labels()));
    private final ModeSetting display = add(new ModeSetting("Display",
            "Whole lines, or one word at a time near the crosshair", "Line", "Line", "Word"));
    private final NumberSetting timingOffset = add(new NumberSetting("Timing Offset",
            "Positive shows lyrics earlier, negative later", 0, -3, 3, 0.05).suffix("s"));
    private final LyricLines lines = new LyricLines();
    private final LyricTrail trail = new LyricTrail();
    private WorldText text;
    private LyricsService service;
    private Object world;
    private Object player;
    private long lastFrameNanos;
    private double animationSeconds;

    public WorldLyrics() {
        super("Spotify World Lyrics", "Shows lyrics from Spotify, YouTube Music, Riff or Sonora near your crosshair."
                + " They follow you and type out letter by letter. Lyrics come from lrclib.net, which is sent the"
                + " song's title, artist, album and length", Category.COSMETICS);
        addSearchAliases("WorldLyrics", "World Lyrics", "Lyrics");
        mediaPlayer.onChange(() -> {
            if (service != null) {
                service.setPlayer(this, MediaPlayer.byLabel(mediaPlayer.get()));
            }
        });
        instance = this;
    }

    /** The module while it is enabled, otherwise null, also before {@code Recte.init}. */
    public static WorldLyrics active() {
        WorldLyrics lyrics = instance;
        return lyrics != null && lyrics.isEnabled() ? lyrics : null;
    }

    @Override
    public String status() {
        return service == null ? "Play a song in " + mediaPlayer.get() : service.snapshot().status();
    }

    @Override
    protected void onEnable() {
        release();
        service = LyricsService.acquire(this, MediaPlayer.byLabel(mediaPlayer.get()));
    }

    @Override
    protected void onDisable() {
        release();
    }

    private void release() {
        if (service != null) {
            LyricsService.release(this);
            service = null;
        }
        clear();
    }

    private void clear() {
        lines.reset();
        trail.reset();
        world = null;
        player = null;
        lastFrameNanos = 0;
        animationSeconds = 0;
    }

    /** Advances the lyrics to this frame and lays them out; null while nothing shows. */
    public TextMesh frame(LyricsFrame frame, LyricsWorld blocks) {
        if (!frame.alive) {
            return null;
        }
        if (world != frame.world || player != frame.player) {
            clear();
            world = frame.world;
            player = frame.player;
        }
        long now = System.nanoTime();
        double seconds = lastFrameNanos == 0 || frame.paused ? 0
                : Math.min(0.1, Math.max(0, (now - lastFrameNanos) / 1e9));
        lastFrameNanos = now;
        animationSeconds += seconds;
        trail.setLength(density.intValue());
        boolean words = display.is("Word");
        if (!frame.paused && service != null) {
            boolean changed = lines.update(service.snapshot(), now, words, timingOffset.get());
            if (lines.seeked()) {
                trail.reset();
            }
            if (changed || lines.seeked()) {
                if (!lines.lines().isEmpty()) {
                    trail.setMaxDistance(throughWalls.isOn() ? 8 : roomAhead(frame, blocks));
                }
                trail.show(lines.lines(), lines.revision());
            }
        }
        if (text == null) {
            text = new WorldText();
        }
        double tilt = style.is("Floating") ? 1.5 : style.is("Dreamy") ? 2.2 : 0.65;
        List<LyricTrail.Frame> shown = trail.frames(frame, size.get(), tilt, seconds, text::width);
        WorldText.Motion kind = motion.is("Pop") ? WorldText.Motion.POP
                : motion.is("Wave") ? WorldText.Motion.WAVE : WorldText.Motion.FADE;
        TextMesh mesh = text.layout(shown, frame, kind, color.argb(), gradient.isOn() ? Theme.accent() : 0,
                words ? WORD_REVEAL_SECONDS : LINE_REVEAL_SECONDS, animationSeconds, glow.isOn(), throughWalls.isOn());
        return mesh.isEmpty() ? null : mesh;
    }

    /** Room in front of the camera up to the wall it faces, so a line drawn with depth starts before the wall. */
    private static double roomAhead(LyricsFrame frame, LyricsWorld blocks) {
        double[] forward = frame.forward();
        double hit = blocks.blockDistance(frame.cameraX, frame.cameraY, frame.cameraZ, forward[0], forward[1],
                forward[2], WALL_SEARCH);
        return Double.isNaN(hit) ? 8 : Math.max(0.6, hit - WALL_GAP);
    }
}
