package cc.recte.module.impl.lyrics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Time-synced lyrics from LRC text: one cue per [mm:ss.xx] stamp, sorted by time. A line with a single stamp may
 * also stamp each word, &lt;mm:ss.xx&gt; before it, for karaoke. Immutable.
 */
public final class TimedLyrics {
    /** A line goes off screen this long after its cue at the latest, as in an instrumental break. */
    static final double MAX_LINE_SECONDS = 18;
    private static final int MAX_TEXT_LENGTH = 262144;
    private static final int MAX_CUES = 4096;
    private static final int MAX_LINE_CODE_POINTS = 240;
    private static final int MAX_WORDS = 256;
    private static final Pattern LINE_STAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern WORD_STAMP = Pattern.compile("<(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?>");
    private static final Pattern WORD_TAG = Pattern.compile("<\\d{1,3}:\\d{2}(?:\\.\\d+)?>");
    private static final Pattern OFFSET = Pattern.compile("(?im)^\\[offset:([+-]?\\d+)]\\s*$");
    /** Control characters, and the section sign that Minecraft reads as a formatting code. */
    static final Pattern UNPRINTABLE = Pattern.compile("[\\p{Cntrl}\u00a7]");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final List<Cue> cues;

    private TimedLyrics(List<Cue> cues) {
        this.cues = Collections.unmodifiableList(cues);
    }

    /**
     * Parses LRC. An [offset:ms] tag moves every stamp earlier by that many milliseconds (at most a minute either
     * way). Cues sharing a time merge into one, joined by " / ". Throws {@link IllegalArgumentException} for text
     * over 256 KiB or more than 4096 cues.
     */
    public static TimedLyrics parse(String lrc) {
        if (lrc == null || lrc.length() > MAX_TEXT_LENGTH) {
            throw new IllegalArgumentException("Timed lyrics are missing or longer than " + MAX_TEXT_LENGTH
                    + " characters");
        }
        double offset = 0;
        Matcher offsetTag = OFFSET.matcher(lrc);
        if (offsetTag.find()) {
            offset = Math.max(-60, Math.min(60, Double.parseDouble(offsetTag.group(1)) / 1000));
        }
        List<Cue> cues = new ArrayList<Cue>();
        for (String line : lrc.split("\\R")) {
            Matcher stamp = LINE_STAMP.matcher(line);
            List<Double> times = new ArrayList<Double>();
            int textStart = 0;
            while (stamp.find()) {
                double time = stampSeconds(stamp);
                if (!Double.isNaN(time)) {
                    times.add(time);
                    textStart = stamp.end();
                }
            }
            String raw = line.substring(textStart);
            String text = Strings.limit(Strings.strip(UNPRINTABLE.matcher(WORD_TAG.matcher(raw).replaceAll(""))
                    .replaceAll("")), MAX_LINE_CODE_POINTS);
            List<Double> words = times.size() == 1 ? wordStarts(raw, text, offset) : Collections.<Double>emptyList();
            for (double time : times) {
                if (cues.size() >= MAX_CUES) {
                    throw new IllegalArgumentException("Timed lyrics have more than " + MAX_CUES + " cues");
                }
                cues.add(new Cue(Math.max(0, time - offset), text, words));
            }
        }
        Collections.sort(cues, (a, b) -> Double.compare(a.seconds, b.seconds));
        List<Cue> merged = new ArrayList<Cue>();
        for (Cue cue : cues) {
            Cue last = merged.isEmpty() ? null : merged.get(merged.size() - 1);
            if (last == null || last.seconds != cue.seconds) {
                merged.add(cue);
                continue;
            }
            String text = last.text.isEmpty() ? cue.text
                    : cue.text.isEmpty() ? last.text : last.text + " / " + cue.text;
            merged.set(merged.size() - 1, new Cue(cue.seconds, Strings.limit(text, MAX_LINE_CODE_POINTS),
                    Collections.<Double>emptyList()));
        }
        return new TimedLyrics(merged);
    }

    /** Seconds of an [mm:ss.xx] or &lt;mm:ss.xx&gt; stamp; NaN for 60 or more seconds. */
    private static double stampSeconds(Matcher stamp) {
        int seconds = Integer.parseInt(stamp.group(2));
        if (seconds >= 60) {
            return Double.NaN;
        }
        double fraction = stamp.group(3) == null ? 0 : Double.parseDouble("0." + stamp.group(3));
        return Integer.parseInt(stamp.group(1)) * 60 + seconds + fraction;
    }

    /**
     * Start times of the words of a line, or none unless every word has a stamp before it. {@code raw} is the line
     * after its own stamp, {@code text} the cleaned line.
     */
    static List<Double> wordStarts(String raw, String text, double offset) {
        if (Strings.isBlank(text) || raw.indexOf('<') < 0) {
            return Collections.emptyList();
        }
        List<Double> starts = new ArrayList<Double>();
        Matcher stamp = WORD_STAMP.matcher(raw);
        double pending = Double.NaN;
        boolean inWord = false;
        int i = 0;
        while (i < raw.length()) {
            if (raw.charAt(i) == '<' && stamp.find(i) && stamp.start() == i) {
                pending = stampSeconds(stamp);
                if (Double.isNaN(pending)) {
                    return Collections.emptyList();
                }
                i = stamp.end();
                continue;
            }
            int codePoint = raw.codePointAt(i);
            boolean separator = Character.isWhitespace(codePoint) || Character.isISOControl(codePoint)
                    || codePoint == '\u00a7';
            if (!separator && !inWord) {
                if (Double.isNaN(pending) || starts.size() >= MAX_WORDS) {
                    return Collections.emptyList();
                }
                starts.add(Math.max(0, pending - offset));
                pending = Double.NaN;
            }
            inWord = !separator;
            i += Character.charCount(codePoint);
        }
        return starts.size() == WHITESPACE.split(Strings.strip(text)).length ? starts : Collections.<Double>emptyList();
    }

    public List<Cue> cues() {
        return cues;
    }

    /** Index of the last cue at or before the time; -1 before the first. */
    public int cueAt(double seconds) {
        int low = 0;
        int high = cues.size() - 1;
        int found = -1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            if (cues.get(middle).seconds <= seconds) {
                found = middle;
                low = middle + 1;
            } else {
                high = middle - 1;
            }
        }
        return found;
    }

    /** The cue's text at the time; empty out of range or once the line has been up {@link #MAX_LINE_SECONDS}. */
    public String textAt(int index, double seconds) {
        if (index < 0 || index >= cues.size()) {
            return "";
        }
        Cue cue = cues.get(index);
        return seconds - cue.seconds > MAX_LINE_SECONDS ? "" : cue.text;
    }

    /** Index of the last word started by then; 0 before the first, -1 without words. */
    public static int wordAt(List<Word> words, double seconds) {
        if (words.isEmpty()) {
            return -1;
        }
        int found = 0;
        for (int i = 0; i < words.size(); i++) {
            if (words.get(i).start <= seconds) {
                found = i;
            }
        }
        return found;
    }

    public static final class Cue {
        private final double seconds;
        private final String text;
        private final List<Double> wordStarts;

        Cue(double seconds, String text, List<Double> wordStarts) {
            this.seconds = seconds;
            this.text = text;
            this.wordStarts = wordStarts;
        }

        public double seconds() {
            return seconds;
        }

        public String text() {
            return text;
        }

        /**
         * The line's words with their start times: the stamped ones if the LRC stamped every word, otherwise
         * spread over the line in proportion to their length, taking at most 92% of the time until
         * {@code lineEnd} (when the next line starts).
         */
        public List<Word> words(double lineEnd) {
            String stripped = Strings.strip(text);
            if (stripped.isEmpty()) {
                return Collections.emptyList();
            }
            String[] parts = WHITESPACE.split(stripped);
            List<Word> words = new ArrayList<Word>(parts.length);
            if (wordStarts.size() == parts.length) {
                for (int i = 0; i < parts.length; i++) {
                    words.add(new Word(parts[i], wordStarts.get(i)));
                }
                return words;
            }
            double characters = 0;
            for (String part : parts) {
                characters += part.codePointCount(0, part.length()) + 1;
            }
            double available = Math.max(0.2, lineEnd - seconds);
            double span = Math.min(available * 0.92, Math.max(0.35, characters * 0.075 + parts.length * 0.06));
            double before = 0;
            for (String part : parts) {
                words.add(new Word(part, seconds + span * before / characters));
                before += part.codePointCount(0, part.length()) + 1;
            }
            return words;
        }
    }

    public static final class Word {
        private final String text;
        private final double start;

        Word(String text, double start) {
            this.text = text;
            this.start = start;
        }

        public String text() {
            return text;
        }

        public double start() {
            return start;
        }
    }
}
