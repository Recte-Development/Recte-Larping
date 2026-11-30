package cc.recte.module.impl.misc;

import cc.recte.font.FontAtlas;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Renderer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatTextTest {
    // Inter has no CJK; the game's font draws it.
    private static final String HAN = "中";
    // Every game-font character is 6 wide, 7 in bold, as the game's font draws most of them.
    private final ChatText text = new ChatText((run, part) -> part.length() * (run.has(ChatText.BOLD) ? 7 : 6));

    @Test
    void legacyCodesSetColorsAndFormatsAndAColorClearsTheFormats() {
        List<ChatText.Run> runs = ChatText.parseLegacy("§7[12:30] §rHi §lbold§c red§ok");

        assertEquals(Arrays.asList("[12:30] |aaaaaa|0", "Hi |-1|0", "bold|-1|1", " red|ff5555|0", "k|ff5555|2"),
                describe(runs));
    }

    @Test
    void anUnknownCodeDrawsWhiteAndATrailingSectionSignIsText() {
        assertEquals(Arrays.asList("x|ffffff|0", "y§|ffffff|0"),
                describe(ChatText.parseLegacy("§zx§Fy§")));
    }

    @Test
    void charactersInterCannotShowGoToTheGameFont() {
        List<ChatText.Segment> segments = text.layout(Collections.singletonList(run("ab" + HAN + HAN + "c", 0)));

        assertEquals(3, segments.size());
        assertEquals("ab", segments.get(0).text());
        assertTrue(segments.get(0).inter());
        assertEquals(HAN + HAN, segments.get(1).text());
        assertFalse(segments.get(1).inter());
        assertEquals(interWidth(FontRole.MEDIUM, "ab"), segments.get(1).x(), 1e-4);
        assertEquals(12, segments.get(1).width(), 1e-4);
        assertEquals(interWidth(FontRole.MEDIUM, "ab") + 12, segments.get(2).x(), 1e-4);
        assertEquals(interWidth(FontRole.MEDIUM, "abc") + 12, ChatText.width(segments), 1e-4);
    }

    @Test
    void boldTextIsSemiboldAndAStyleWithItsOwnFontStaysInTheGameFont() {
        List<ChatText.Segment> segments = text.layout(Arrays.asList(run("ab", ChatText.BOLD),
                new ChatText.Run("cd", -1, 0, true, null)));

        assertEquals(2, segments.size());
        assertEquals(interWidth(FontRole.SEMIBOLD, "ab"), segments.get(0).width(), 1e-4);
        assertFalse(segments.get(1).inter());
        assertEquals(12, segments.get(1).width(), 1e-4);
    }

    @Test
    void theGameFontLayoutKeepsEveryRunWholeInTheGameFont() {
        List<ChatText.Segment> segments = text.layoutInGameFont(Arrays.asList(run("ab", 0), run(HAN, ChatText.BOLD)));

        assertEquals(2, segments.size());
        assertFalse(segments.get(0).inter());
        assertFalse(segments.get(1).inter());
        assertEquals(12, segments.get(1).x(), 1e-4);
        assertEquals(19, ChatText.width(segments), 1e-4);
    }

    @Test
    void theLegacyGameFontMeasuresFormatsAsTheirCodes() {
        List<String> measured = new ArrayList<String>();
        Fonts fonts = new Fonts() {
            @Override
            public float width(FontRole font, String text) {
                measured.add(font + " " + text);
                return text.length();
            }

            @Override
            public float lineHeight(FontRole font) {
                return 9;
            }
        };

        ChatText.legacy(fonts).layoutInGameFont(Collections.singletonList(run("ab", ChatText.BOLD)));

        assertEquals(Collections.singletonList("MINECRAFT §lab"), measured);
    }

    @Test
    void legacyWidthAndTrimAgreeWithTheLayout() {
        String line = "§7[12:30] §rhello " + HAN + " §lworld";
        float width = text.legacyWidth(line);

        assertEquals(ChatText.width(text.layout(ChatText.parseLegacy(line))), width, 1e-3);
        assertEquals(line, text.trimLegacy(line, width));
        String trimmed = text.trimLegacy(line, width - 0.01f);
        assertEquals(line.substring(0, line.length() - 1), trimmed);
        // The codes before the cut stay, so the rest of the line keeps its style when it wraps.
        assertEquals("§7[12:30] §rhello " + HAN + " §l",
                text.trimLegacy(line, text.legacyWidth("§7[12:30] §rhello " + HAN + " ")));
    }

    @Test
    void interTextIsScaledToTheReferenceSizeOnItsBaselineWithAShadow() {
        List<String> calls = new ArrayList<String>();
        List<ChatText.Segment> segments = text.layout(Arrays.asList(new ChatText.Run("Hi", 0x55FF55, 0, false, null),
                run(HAN, 0)));

        text.drawInter(record(calls), segments, 10, 20, 0xFFFFFF, 1, true);

        float top = ChatText.BASELINE - FontAtlas.of(FontRole.MEDIUM).ascent() * ChatText.SCALE;
        String scale = "scale " + number(ChatText.SCALE) + " " + number(ChatText.SCALE);
        assertEquals(Arrays.asList(
                "pushTransform", "translate 11 " + number(21 + top), scale, "text MEDIUM Hi 0 0 #FF153F15 false",
                "popTransform",
                "pushTransform", "translate 10 " + number(20 + top), scale, "text MEDIUM Hi 0 0 #FF55FF55 false",
                "popTransform"), calls);
    }

    @Test
    void underlinedInterTextGetsALineWhereVanillaDrawsIt() {
        List<String> calls = new ArrayList<String>();
        List<ChatText.Segment> segments = text.layout(Collections.singletonList(run("ab", ChatText.UNDERLINED)));

        text.drawInter(record(calls), segments, 0, 0, 0x80FFFFFF, 0.5f, false);

        assertEquals("rect -1 8 " + number(segments.get(0).width() + 1) + " 1 #80FFFFFF", calls.get(calls.size() - 1));
    }

    @Test
    void gameFontSegmentsKeepTheirFormatsAsLegacyCodes() {
        List<String> calls = new ArrayList<String>();
        List<ChatText.Segment> segments = text.layout(Arrays.asList(run("a", 0),
                new ChatText.Run(HAN, 0xFF5555, ChatText.BOLD | ChatText.UNDERLINED, false, null)));

        ChatText.drawGameFont(record(calls), segments, 2, 3, 0xFFFFFF, 1, true);

        assertEquals(Collections.singletonList(
                "text MINECRAFT §l§n" + HAN + " " + number(2 + segments.get(1).x()) + " 3 #FFFF5555 true"),
                calls);
    }

    @Test
    void obfuscatedTextChangesItsLettersButNotItsSpaces() {
        List<String> calls = new ArrayList<String>();
        List<ChatText.Segment> segments = text.layout(Collections.singletonList(run("abcdef ghijkl",
                ChatText.OBFUSCATED)));

        text.drawInter(record(calls), segments, 0, 0, 0xFFFFFF, 1, false);

        String drawn = calls.get(3).split(" ")[2] + " " + calls.get(3).split(" ")[3];
        assertEquals(13, drawn.length());
        assertEquals(' ', drawn.charAt(6));
        assertNotEquals("abcdef ghijkl", drawn);
    }

    private static ChatText.Run run(String text, int formats) {
        return new ChatText.Run(text, -1, formats, false, null);
    }

    private static float interWidth(FontRole face, String text) {
        return FontAtlas.of(face).width(text) * ChatText.SCALE;
    }

    private static List<String> describe(List<ChatText.Run> runs) {
        List<String> described = new ArrayList<String>();
        for (ChatText.Run run : runs) {
            described.add(run.text() + "|" + (run.rgb() < 0 ? "-1" : Integer.toHexString(run.rgb())) + "|"
                    + run.formats);
        }
        return described;
    }

    private static Renderer record(List<String> calls) {
        return (Renderer) Proxy.newProxyInstance(Renderer.class.getClassLoader(), new Class<?>[] {Renderer.class},
                (proxy, method, args) -> {
                    StringBuilder call = new StringBuilder(method.getName());
                    for (Object arg : args == null ? new Object[0] : args) {
                        call.append(' ').append(arg instanceof Integer ? String.format(Locale.ROOT, "#%08X", arg)
                                : arg instanceof Float ? number((Float) arg) : String.valueOf(arg));
                    }
                    calls.add(call.toString());
                    return null;
                });
    }

    private static String number(float value) {
        return value == (int) value ? Integer.toString((int) value) : Float.toString(value);
    }
}
