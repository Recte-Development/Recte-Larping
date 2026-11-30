package cc.recte.module.impl;

import cc.recte.Recte;
import cc.recte.gui.render.Canvas;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.impl.lyrics.IslandPill;
import cc.recte.module.impl.lyrics.LyricsHost;
import cc.recte.module.impl.lyrics.LyricsService;
import cc.recte.module.impl.lyrics.MediaPlayer;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.platform.Services;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.ColorSetting;
import cc.recte.setting.ModeSetting;
import cc.recte.setting.NumberSetting;

/**
 * The lyric being sung in a desktop player, in a pill on the HUD. The reference client places the pill with its HUD
 * editor; Recte has none, so X, Y and Scale here do that job, with the editor's placement math.
 */
public final class IslandLyrics extends Module {
    private final ModeSetting mediaPlayer = add(new ModeSetting("Player", "Desktop app whose song is shown",
            MediaPlayer.SPOTIFY.label(), MediaPlayer.labels()));
    private final ModeSetting display = add(new ModeSetting("Display",
            "Whole line, one word at a time, or the line with sung words lit", "Line", "Line", "Word", "Karaoke"));
    private final NumberSetting timingOffset = add(new NumberSetting("Timing Offset",
            "Positive shows lyrics earlier, negative later", 0, -3, 3, 0.05).suffix("s"));
    private final ColorSetting lyricColor = add(new ColorSetting("Lyric Color", "Lyric text color", 0xFFECECEC));
    private final BooleanSetting showSong = add(new BooleanSetting("Show Song",
            "Show the song and artist between lyric lines", true));
    private final BooleanSetting logo = add(new BooleanSetting("Logo", "Spinning Recte logo on the left", true));
    private final BooleanSetting equalizer = add(new BooleanSetting("Equalizer", "Moving bars on the right", true));
    private final NumberSetting x = add(new NumberSetting("X",
            "Where the pill sits across the screen, from the left edge", 0.5, 0, 1, 0.005).displayAsPercent());
    private final NumberSetting y = add(new NumberSetting("Y",
            "Where the pill sits down the screen, from the top edge", 0.015, 0, 1, 0.005).displayAsPercent());
    private final NumberSetting scale = add(new NumberSetting("Scale", "Size of the pill", 1, 0.5, 2.5, 0.05));
    private final IslandPill pill = new IslandPill();
    private LyricsService service;

    public IslandLyrics() {
        super("Island Lyrics", "Shows the current lyric from Spotify, YouTube Music, Riff or Sonora in a pill you can"
                + " move. Lyrics come from lrclib.net, which is sent the song's title, artist, album and length",
                Category.VISUALS);
        addSearchAliases("Lyrics", "Spotify");
        mediaPlayer.onChange(() -> {
            if (service != null) {
                service.setPlayer(this, MediaPlayer.byLabel(mediaPlayer.get()));
            }
        });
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
        pill.reset();
    }

    /** Places the 300 by 20 element as the reference's HUD editor does, scaled down to fit small screens. */
    @Override
    public void onHudRender(Renderer renderer, float partialTicks, int width, int height) {
        Platform platform = Recte.platform();
        float fit = Math.max(0.1f, Math.min(4, Math.min(width / (float) IslandPill.WIDTH,
                height / (float) IslandPill.HEIGHT)));
        float elementScale = Math.min(fit, scale.floatValue());
        int left = (int) Math.round(x.get() * Math.max(0, width - Math.round(IslandPill.WIDTH * elementScale)));
        int top = (int) Math.round(y.get() * Math.max(0, height - Math.round(IslandPill.HEIGHT * elementScale)));
        IslandPill.Style style = new IslandPill.Style(IslandPill.Display.byLabel(display.get()), timingOffset.get(),
                showSong.isOn(), logo.isOn(), equalizer.isOn(), lyricColor.argb());
        LyricsService.Snapshot snapshot = service == null ? null : service.snapshot();
        long now = System.nanoTime();
        Canvas canvas = new Canvas(renderer, platform.fonts());
        canvas.pushTransform();
        canvas.translate(left, top);
        canvas.scale(elementScale, elementScale);
        if (!pill.isVisible(snapshot, now, style) && Services.get(LyricsHost.class).isChatOpen()) {
            pill.drawPreview(canvas, 0, 0, platform.textures().get("textures/logo.png"), now, style);
        } else {
            pill.draw(canvas, 0, 0, platform.textures().get("textures/logo.png"), snapshot, now, style);
        }
        canvas.popTransform();
    }
}
