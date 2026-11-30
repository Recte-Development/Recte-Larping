package cc.recte.module.impl.lyrics;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TimedLyricsTest {
    private static final double EPSILON = 1e-9;

    @Test
    void cuesAreSortedByTime() {
        TimedLyrics lyrics = TimedLyrics.parse("[00:12.50]Second\n[00:03.20]First");

        assertEquals(2, lyrics.cues().size());
        assertEquals(3.2, lyrics.cues().get(0).seconds(), EPSILON);
        assertEquals("First", lyrics.cues().get(0).text());
        assertEquals(12.5, lyrics.cues().get(1).seconds(), EPSILON);
        assertEquals("Second", lyrics.cues().get(1).text());
    }

    @Test
    void stampsTakeOneToThreeFractionDigitsAfterADotOrColon() {
        TimedLyrics lyrics = TimedLyrics.parse("[01:02]a\n[01:03.5]b\n[01:04.123]c\n[01:05:45]d\n[100:00.00]e");

        assertSeconds(lyrics, 62, 63.5, 64.123, 65.45, 6000);
    }

    @Test
    void aLineWithSeveralStampsRepeatsAtEach() {
        TimedLyrics lyrics = TimedLyrics.parse("[00:10.00][00:40.00]Chorus\n[00:20.00]Verse");

        assertSeconds(lyrics, 10, 20, 40);
        assertEquals("Chorus", lyrics.cues().get(2).text());
    }

    @Test
    void tagsAndStampsWithSixtyOrMoreSecondsAreNotCues() {
        TimedLyrics lyrics = TimedLyrics.parse("[ar:Someone]\n[ti:Something]\n[00:75.00]Bad\n[00:05.00]Good");

        assertEquals(1, lyrics.cues().size());
        assertEquals("Good", lyrics.cues().get(0).text());
    }

    @Test
    void theOffsetTagMovesStampsEarlierInMilliseconds() {
        assertEquals(9.5, TimedLyrics.parse("[offset:+500]\n[00:10.00]Line").cues().get(0).seconds(), EPSILON);
        assertEquals(10.25, TimedLyrics.parse("[offset:-250]\n[00:10.00]Line").cues().get(0).seconds(), EPSILON);
        assertEquals(0, TimedLyrics.parse("[offset:500]\n[00:00.20]Line").cues().get(0).seconds(), EPSILON);
    }

    @Test
    void theOffsetIsAtMostAMinute() {
        TimedLyrics lyrics = TimedLyrics.parse("[offset:-90000]\n[00:10.00]Line");

        assertEquals(70, lyrics.cues().get(0).seconds(), EPSILON);
    }

    @Test
    void cuesAtTheSameTimeMerge() {
        TimedLyrics lyrics = TimedLyrics.parse("[00:05.00]Lead\n[00:05.00]Echo\n[00:06.00]\n[00:06.00]Next");

        assertEquals(2, lyrics.cues().size());
        assertEquals("Lead / Echo", lyrics.cues().get(0).text());
        assertEquals("Next", lyrics.cues().get(1).text());
    }

    @Test
    void textLosesControlCharactersSectionSignsAndSurroundingSpace() {
        TimedLyrics lyrics = TimedLyrics.parse("[00:01.00]  \u00a7cRed\tTab\u3000");

        assertEquals("cRedTab", lyrics.cues().get(0).text());
    }

    @Test
    void textIsCutAt240CodePoints() {
        StringBuilder line = new StringBuilder("[00:01.00]");
        for (int i = 0; i < 300; i++) {
            line.append("\ud83c\udfb5");
        }

        String text = TimedLyrics.parse(line.toString()).cues().get(0).text();

        assertEquals(240, text.codePointCount(0, text.length()));
    }

    @Test
    void wordStampsGiveEachWordItsStart() {
        TimedLyrics.Cue cue = TimedLyrics.parse("[00:01.00]<00:01.00>Hello <00:01.50>big <00:02.25>world").cues().get(0);

        assertEquals("Hello big world", cue.text());
        List<TimedLyrics.Word> words = cue.words(5);
        assertEquals(3, words.size());
        assertEquals("world", words.get(2).text());
        assertEquals(1.0, words.get(0).start(), EPSILON);
        assertEquals(1.5, words.get(1).start(), EPSILON);
        assertEquals(2.25, words.get(2).start(), EPSILON);
    }

    @Test
    void wordStampsFollowTheOffset() {
        TimedLyrics.Cue cue = TimedLyrics.parse("[offset:1000]\n[00:05.00]<00:05.00>Two <00:06.00>words").cues().get(0);

        assertEquals(5.0, cue.words(10).get(1).start(), EPSILON);
    }

    @Test
    void wordsWithoutAStampEachAreSpreadOverTheLineByLength() {
        TimedLyrics.Cue cue = TimedLyrics.parse("[00:10.00]<00:10.00>ab cd").cues().get(0);

        List<TimedLyrics.Word> words = cue.words(20);

        // Six characters counting a space after each word; 0.57 s at 0.075 per character and 0.06 per word.
        assertEquals(10.0, words.get(0).start(), EPSILON);
        assertEquals(10 + 0.57 * 3 / 6, words.get(1).start(), EPSILON);
    }

    @Test
    void spreadWordsTakeAtMost92PercentOfAShortLine() {
        TimedLyrics.Cue cue = TimedLyrics.parse("[00:10.00]one two three four five six seven").cues().get(0);

        List<TimedLyrics.Word> words = cue.words(10.5);

        // 34 characters with a space after each word; "seven" starts after 28 of them.
        assertEquals(10 + 0.5 * 0.92 * 28 / 34, words.get(6).start(), EPSILON);
    }

    @Test
    void wordTimesNeedAValidStampBeforeEveryWord() {
        assertEquals(Collections.emptyList(), TimedLyrics.wordStarts("<00:01.00>Hi <00:61.00>there", "Hi there", 0));
        assertEquals(Collections.emptyList(), TimedLyrics.wordStarts("<00:01.00>Hello world", "Hello world", 0));
        assertEquals(Collections.emptyList(), TimedLyrics.wordStarts("Hello world", "Hello world", 0));
    }

    @Test
    void aLineWithSeveralStampsSpreadsItsWordsFromEachCue() {
        TimedLyrics lyrics = TimedLyrics.parse("[00:01.00][00:09.00]<00:01.00>Hi <00:01.20>there");

        assertEquals("Hi there", lyrics.cues().get(1).text());
        assertEquals(9.0, lyrics.cues().get(1).words(12).get(0).start(), EPSILON);
    }

    @Test
    void cueAtFindsTheLastCueStartedByThen() {
        TimedLyrics lyrics = TimedLyrics.parse("[00:01.00]a\n[00:05.00]b\n[00:09.00]c");

        assertEquals(-1, lyrics.cueAt(0.5));
        assertEquals(0, lyrics.cueAt(1));
        assertEquals(1, lyrics.cueAt(8.99));
        assertEquals(2, lyrics.cueAt(500));
    }

    @Test
    void aLineGoesBlankEighteenSecondsAfterItsCue() {
        TimedLyrics lyrics = TimedLyrics.parse("[00:10.00]Held note");

        assertEquals("Held note", lyrics.textAt(0, 28));
        assertEquals("", lyrics.textAt(0, 28.01));
        assertEquals("", lyrics.textAt(-1, 5));
        assertEquals("", lyrics.textAt(1, 12));
    }

    @Test
    void wordAtIsTheLastWordStarted() {
        List<TimedLyrics.Word> words = TimedLyrics.parse("[00:01.00]<00:01.00>a <00:02.00>b").cues().get(0).words(4);

        assertEquals(-1, TimedLyrics.wordAt(Collections.<TimedLyrics.Word>emptyList(), 3));
        assertEquals(0, TimedLyrics.wordAt(words, 0));
        assertEquals(0, TimedLyrics.wordAt(words, 1.99));
        assertEquals(1, TimedLyrics.wordAt(words, 2));
    }

    @Test
    void oversizedLyricsAreRejected() {
        StringBuilder huge = new StringBuilder();
        while (huge.length() <= 262144) {
            huge.append("[00:01.00]la la la\n");
        }
        StringBuilder manyCues = new StringBuilder();
        for (int i = 0; i <= 4096; i++) {
            manyCues.append("[00:01.00]la\n");
        }

        assertThrows(IllegalArgumentException.class, () -> TimedLyrics.parse(huge.toString()));
        assertThrows(IllegalArgumentException.class, () -> TimedLyrics.parse(manyCues.toString()));
        assertThrows(IllegalArgumentException.class, () -> TimedLyrics.parse(null));
    }

    private static void assertSeconds(TimedLyrics lyrics, double... expected) {
        assertEquals(expected.length, lyrics.cues().size());
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], lyrics.cues().get(i).seconds(), EPSILON, "cue " + i);
        }
    }
}
