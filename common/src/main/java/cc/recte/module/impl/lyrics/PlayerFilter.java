package cc.recte.module.impl.lyrics;

import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The players the lyrics modules that are on asked for, each by its Player setting; a song from any of them is
 * shown. Changed on the client thread and read on the lyrics worker.
 */
final class PlayerFilter {
    private final Map<Object, MediaPlayer> byUser = new IdentityHashMap<Object, MediaPlayer>();
    private volatile Set<MediaPlayer> players = EnumSet.of(MediaPlayer.SPOTIFY);

    synchronized void set(Object user, MediaPlayer player) {
        byUser.put(user, player);
        refresh();
    }

    /** False if the user had no player set. */
    synchronized boolean remove(Object user) {
        boolean removed = byUser.remove(user) != null;
        refresh();
        return removed;
    }

    synchronized boolean isEmpty() {
        return byUser.isEmpty();
    }

    private void refresh() {
        Set<MediaPlayer> wanted = EnumSet.noneOf(MediaPlayer.class);
        wanted.addAll(byUser.values());
        players = wanted.isEmpty() ? EnumSet.of(MediaPlayer.SPOTIFY) : wanted;
    }

    /** True if one of the names (app id, bus name, identity, desktop entry) belongs to a wanted player. */
    boolean matches(String... names) {
        for (MediaPlayer player : players) {
            for (String name : names) {
                if (name != null && !Strings.isBlank(name) && player.matches(name)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** True if every wanted player can be recognized by its MPRIS bus name alone. */
    boolean busNamesSuffice() {
        Set<MediaPlayer> wanted = players;
        if (wanted.contains(MediaPlayer.ANY)) {
            return true;
        }
        for (MediaPlayer player : wanted) {
            if (!player.namesItsBus()) {
                return false;
            }
        }
        return true;
    }

    boolean onlySpotify() {
        return players.equals(EnumSet.of(MediaPlayer.SPOTIFY));
    }

    /** For example "Spotify or Riff", or "a media player" when any will do. */
    String describe() {
        Set<MediaPlayer> wanted = players;
        if (wanted.contains(MediaPlayer.ANY)) {
            return "a media player";
        }
        StringBuilder names = new StringBuilder();
        for (MediaPlayer player : wanted) {
            if (names.length() > 0) {
                names.append(" or ");
            }
            names.append(player.label());
        }
        return names.toString();
    }
}
