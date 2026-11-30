package cc.recte.module.impl.misc;

import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.ModuleSettings;
import cc.recte.platform.Renderer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChatFrameTest {
    // Old enough that the entry animation is over.
    private static final float SETTLED = 100;

    @Test
    void aPanelCoversEveryLineWithRoundedCornersAndAnOptionalBorder() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Animation", "None");
        ModuleSettings.set(chat, "Border", true);
        List<String> calls = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 2);

        frame.line(-4, 0, 200, 9, 50, 1, SETTLED, true);
        frame.line(-4, 9, 200, 18, 80, 0.5f, SETTLED, true);
        frame.paint(record(calls));

        // Opacity 0.45 of the brightest line; the border is one screen pixel, half a unit at 2 pixels per unit.
        assertEquals(Arrays.asList("roundedRect -4 0 204 18 6 #73111115",
                "roundedOutline -4 0 204 18 6 0.5 #CC424246"), calls);
    }

    @Test
    void bubblesWrapEachMessageAndItsText() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Background", "Bubbles");
        List<String> calls = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 1);

        frame.line(-4, 0, 200, 9, 60, 1, SETTLED, true);
        frame.line(-4, 9, 200, 18, 30, 1, SETTLED, false);
        frame.line(-4, 18, 200, 27, 300, 1, SETTLED, true);
        frame.paint(record(calls));

        assertEquals(Arrays.asList("roundedRect -4 0.5 64 17 6 #73111115",
                "roundedRect -4 18.5 204 8 4 #73111115"), calls);
    }

    @Test
    void linesSlideInWithTheirEntryAnimation() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Background", "Lines");
        List<String> calls = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 1);

        frame.line(-4, 0, 200, 9, 50, 1, 4, true);
        frame.line(-4, 9, 200, 18, 50, 1, 0, true);
        frame.paint(record(calls));

        // 4 ticks in, the line is 87.5% there: 5 units left of its place at 87.5% of the 0.45 opacity. The newest
        // line is still invisible.
        assertEquals(Arrays.asList("rect -9 0 204 9 #64111115"), calls);
    }

    @Test
    void theVanillaRendererColorsEachLineAndItsAccentStrip() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Renderer", "Vanilla");
        ModuleSettings.set(chat, "Accent Bar", true);
        List<String> calls = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 1);

        frame.line(0, 0, 200, 9, 50, 1, SETTLED, true);
        frame.paint(record(calls));

        assertEquals(Arrays.asList("rect 0 0 200 9 #73111115", "rect 0 0 1 9 #DCEAEAEA"), calls);
    }

    @Test
    void noBackgroundDrawsNothingUnlessThereIsAnAccentBar() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Background", "None");
        List<String> calls = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 1);
        frame.line(-4, 0, 200, 9, 50, 1, SETTLED, true);
        frame.paint(record(calls));
        assertTrue(calls.isEmpty());

        ModuleSettings.set(chat, "Accent Bar", true);
        frame = chat.frame(1, 1);
        frame.line(-4, 0, 200, 9, 50, 1, SETTLED, true);
        frame.paint(record(calls));

        assertEquals(Arrays.asList("roundedRect -3 1 1.5 7 0.75 #E6EAEAEA"), calls);
    }

    /** Records each call as its name and arguments, colors in hex. */
    private static Renderer record(List<String> calls) {
        return (Renderer) Proxy.newProxyInstance(Renderer.class.getClassLoader(), new Class<?>[] {Renderer.class},
                (proxy, method, args) -> {
                    StringBuilder call = new StringBuilder(method.getName());
                    for (Object arg : args) {
                        call.append(' ').append(arg instanceof Integer
                                ? String.format(Locale.ROOT, "#%08X", arg) : number((Float) arg));
                    }
                    calls.add(call.toString());
                    return null;
                });
    }

    private static String number(float value) {
        return value == (int) value ? Integer.toString((int) value) : Float.toString(value);
    }
}
