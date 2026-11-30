package cc.recte.module.impl.lyrics;

/**
 * Whitespace handling for song titles and lyrics, which often contain non-ASCII spaces (an ideographic space in
 * Japanese lyrics, for one) that Java 8's {@link String#trim} keeps.
 */
final class Strings {
    private Strings() {
    }

    /** The text without leading and trailing code points that {@link Character#isWhitespace} accepts. */
    static String strip(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && Character.isWhitespace(text.codePointAt(start))) {
            start += Character.charCount(text.codePointAt(start));
        }
        while (end > start && Character.isWhitespace(text.codePointBefore(end))) {
            end -= Character.charCount(text.codePointBefore(end));
        }
        return text.substring(start, end);
    }

    static boolean isBlank(String text) {
        return strip(text).isEmpty();
    }

    /** The text cut after at most {@code maxCodePoints} code points. */
    static String limit(String text, int maxCodePoints) {
        return text.codePointCount(0, text.length()) > maxCodePoints
                ? text.substring(0, text.offsetByCodePoints(0, maxCodePoints))
                : text;
    }
}
