package cc.recte.module.impl.lyrics;

import java.util.Locale;

/** The desktop apps whose songs the lyrics modules show, as their Player setting lists them. */
public enum MediaPlayer {
    SPOTIFY("Spotify", "spotify"),
    // The reference client also counts the Pear Desktop app as YouTube Music.
    YOUTUBE_MUSIC("YouTube Music", "youtube", "ytmd", "ytmusic", "pear-desktop", "pear desktop"),
    RIFF("Riff", "riff"),
    SONORA("Sonora", "sonora"),
    ANY("Any Player");

    private final String label;
    private final String[] markers;

    MediaPlayer(String label, String... markers) {
        this.label = label;
        this.markers = markers;
    }

    public String label() {
        return label;
    }

    /** The setting's options, in this order. */
    public static String[] labels() {
        MediaPlayer[] players = values();
        String[] labels = new String[players.length];
        for (int i = 0; i < players.length; i++) {
            labels[i] = players[i].label;
        }
        return labels;
    }

    /** Spotify for a label no player has. */
    public static MediaPlayer byLabel(String label) {
        for (MediaPlayer player : values()) {
            if (player.label.equals(label)) {
                return player;
            }
        }
        return SPOTIFY;
    }

    /** True if an app id, MPRIS bus name, player identity or desktop entry belongs to this player. */
    boolean matches(String name) {
        if (this == ANY) {
            return true;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String marker : markers) {
            if (lower.contains(marker)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True if the player's MPRIS bus name is enough to recognize it; the others are recognized by the identity and
     * desktop entry they report.
     */
    boolean namesItsBus() {
        return this == SPOTIFY || this == SONORA || this == ANY;
    }
}
