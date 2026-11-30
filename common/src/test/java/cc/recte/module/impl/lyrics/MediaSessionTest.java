package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MediaSessionTest {
    private static final long SECOND = 1_000_000_000L;

    @Test
    void thePositionRunsOnWhilePlaying() {
        MediaSession session = new MediaSession("", "Song", "Artist", "", 200, 10, true, 5 * SECOND);

        assertEquals(10, session.positionAt(5 * SECOND), 1e-9);
        assertEquals(11.5, session.positionAt(6 * SECOND + SECOND / 2), 1e-9);
    }

    @Test
    void thePositionRunsOnAtMostThreeSecondsAndNeverPastTheEnd() {
        MediaSession session = new MediaSession("", "Song", "Artist", "", 200, 198, true, 0);

        assertEquals(200, session.positionAt(10 * SECOND), 1e-9);
        assertEquals(13, new MediaSession("", "Song", "Artist", "", 0, 10, true, 0).positionAt(60 * SECOND), 1e-9);
        assertEquals(198, session.positionAt(-SECOND), 1e-9);
    }

    @Test
    void aPausedPositionStands() {
        MediaSession session = new MediaSession("", "Song", "Artist", "", 200, 42, false, 0);

        assertEquals(42, session.positionAt(2 * SECOND), 1e-9);
    }

    @Test
    void theKeyNamesTheSongWithItsLengthInWholeSeconds() {
        MediaSession session = new MediaSession("spotify:1", "Song", "Artist", "Album", 200.4, 0, true, 0);

        assertEquals(new MediaSession("other id", "Song", "Artist", "Album", 199.6, 50, false, 9).key(), session.key());
        assertNotEquals(new MediaSession("", "Song", "Artist", "Single", 200, 0, true, 0).key(), session.key());
    }

    @Test
    void impossibleValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new MediaSession("", "Song", "Artist", "", -1, 0, true, 0));
        assertThrows(IllegalArgumentException.class, () -> new MediaSession("", "Song", "Artist", "", Double.NaN, 0, true, 0));
        assertThrows(IllegalArgumentException.class, () -> new MediaSession(null, "Song", "Artist", "", 0, 0, true, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new MediaSession("", new String(new char[513]), "Artist", "", 0, 0, true, 0));
    }
}
