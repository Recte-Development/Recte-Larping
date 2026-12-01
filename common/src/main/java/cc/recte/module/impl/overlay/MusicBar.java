package cc.recte.module.impl.overlay;

import cc.recte.theme.Theme;

import java.util.Locale;

/** The playing song as a card: its title and artist, with the reference's optional progress bar and times. */
public final class MusicBar {
    public static final String SAMPLE_TITLE = "Song title";
    public static final String SAMPLE_ARTIST = "Artist";
    private static final float TITLE_SIZE = 14;
    private static final float DETAIL_SIZE = 12;
    private static final int MIN_WIDTH = 150;
    private static final int MAX_WIDTH = 260;

    private MusicBar() {
    }

    /**
     * Bottom puts the artist under the title and the progress bar along the bottom edge; Compact keeps everything on
     * one line. Positions and durations are in seconds.
     */
    public static void draw(HudCanvas canvas, String title, String artist, double position, double duration,
                            boolean compact, boolean progress, boolean time) {
        String times = time ? clock(position) + " / " + clock(duration) : "";
        String line = compact && !artist.isEmpty() ? title + " - " + artist : title;
        int timesWidth = times.isEmpty() ? 0 : canvas.textWidth(times, DETAIL_SIZE) + 10;
        int textWidth = Math.max(canvas.textWidth(line, TITLE_SIZE),
                compact ? 0 : canvas.textWidth(artist, DETAIL_SIZE) + (time ? timesWidth : 0));
        int width = Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, 16 + textWidth + (compact ? timesWidth : 0)));
        int height = compact ? 24 : 40;
        int barHeight = progress ? 3 : 0;
        canvas.place(HudElement.MUSIC, width, height + barHeight);
        canvas.panel(0, 0, width, height + barHeight, 8, HudCanvas.TILE);
        if (compact) {
            canvas.text(line, 8, 0, height, TITLE_SIZE, HudCanvas.WHITE);
            if (time) {
                canvas.text(times, width - timesWidth, 0, height, DETAIL_SIZE, HudCanvas.VALUE);
            }
        } else {
            canvas.text(title, 8, 3, 18, TITLE_SIZE, HudCanvas.WHITE);
            canvas.text(artist, 8, 20, 16, DETAIL_SIZE, HudCanvas.VALUE);
            if (time) {
                canvas.text(times, width - timesWidth, 20, 16, DETAIL_SIZE, HudCanvas.VALUE);
            }
        }
        if (progress) {
            float share = duration > 0 ? (float) Math.max(0, Math.min(1, position / duration)) : 0;
            canvas.rect(8, height - 2, width - 16, barHeight, HudCanvas.DIVIDER);
            canvas.rect(8, height - 2, (width - 16) * share, barHeight, Theme.accent());
        }
    }

    static String clock(double seconds) {
        long whole = Math.max(0, (long) seconds);
        return String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);
    }
}
