package cc.recte.module.impl.misc;

import cc.recte.module.impl.CustomChat;
import cc.recte.module.impl.ModuleSettings;
import org.junit.jupiter.api.Test;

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
    void panelCoversEveryLineWithRoundedCorners() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Animation", "None");
        List<String> quads = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 2);

        frame.line(-4, 0, 200, 9, 50, 1, SETTLED, true);
        frame.line(-4, 9, 200, 18, 80, 0.5f, SETTLED, true);
        frame.paint(record(quads));

        // Radius 6 at 2 pixels per unit: four 12 pixel corners, then the three solid bands; alpha 0.45.
        assertEquals(Arrays.asList(
                "mask 12: -4,0 2,6 uv 0,0 1,1 #73111115",
                "mask 12: 194,0 200,6 uv 1,0 0,1 #73111115",
                "mask 12: -4,12 2,18 uv 0,1 1,0 #73111115",
                "mask 12: 194,12 200,18 uv 1,1 0,0 #73111115",
                "solid: 2,0 194,6 #73111115",
                "solid: -4,6 200,12 #73111115",
                "solid: 2,12 194,18 #73111115"), quads);
    }

    @Test
    void bubblesWrapEachMessageAndItsText() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Background", "Bubbles");
        ModuleSettings.set(chat, "Corner Radius", 0.0);
        List<String> quads = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 1);

        frame.line(-4, 0, 200, 9, 60, 1, SETTLED, true);
        frame.line(-4, 9, 200, 18, 30, 1, SETTLED, false);
        frame.line(-4, 18, 200, 27, 300, 1, SETTLED, true);
        frame.paint(record(quads));

        assertEquals(Arrays.asList("solid: -4,0.5 60,17.5 #73111115", "solid: -4,18.5 200,26.5 #73111115"), quads);
    }

    @Test
    void linesSlideInWithTheirEntryAnimation() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Background", "Lines");
        List<String> quads = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 1);

        frame.line(-4, 0, 200, 9, 50, 1, 4, true);
        frame.line(-4, 9, 200, 18, 50, 1, 0, true);
        frame.paint(record(quads));

        // 4 ticks in, the line is 87.5% there: 5 units left of its place at 87.5% of the 0.45 opacity. The newest
        // line is still invisible.
        assertEquals(Arrays.asList("solid: -9,0 195,9 #64111115"), quads);
    }

    @Test
    void theVanillaRendererColorsEachLineAndItsAccentStrip() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Renderer", "Vanilla");
        ModuleSettings.set(chat, "Accent Bar", true);
        List<String> quads = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 1);

        frame.line(0, 0, 200, 9, 50, 1, SETTLED, true);
        frame.paint(record(quads));

        assertEquals(Arrays.asList("solid: 0,0 200,9 #73111115", "solid: 0,0 1,9 #DCEAEAEA"), quads);
    }

    @Test
    void noBackgroundDrawsNothingUnlessThereIsAnAccentBar() {
        CustomChat chat = new CustomChat();
        ModuleSettings.set(chat, "Background", "None");
        List<String> quads = new ArrayList<String>();
        ChatFrame frame = chat.frame(1, 1);
        frame.line(-4, 0, 200, 9, 50, 1, SETTLED, true);
        frame.paint(record(quads));
        assertTrue(quads.isEmpty());

        ModuleSettings.set(chat, "Accent Bar", true);
        // At half a pixel per unit the bar's 0.75 unit rounding is under a pixel, so it is drawn square.
        frame = chat.frame(1, 0.5f);
        frame.line(-4, 0, 200, 9, 50, 1, SETTLED, true);
        frame.paint(record(quads));

        assertEquals(Arrays.asList("solid: -3,1 -1.5,8 #E6EAEAEA"), quads);
    }

    private static ChatCanvas record(List<String> quads) {
        return (mask, x0, y0, x1, y1, u0, v0, u1, v1, argb) -> {
            String color = String.format(Locale.ROOT, "#%08X", argb);
            quads.add(mask == null
                    ? "solid: " + n(x0) + "," + n(y0) + " " + n(x1) + "," + n(y1) + " " + color
                    : "mask " + mask.size() + ": " + n(x0) + "," + n(y0) + " " + n(x1) + "," + n(y1) + " uv "
                            + n(u0) + "," + n(v0) + " " + n(u1) + "," + n(v1) + " " + color);
        };
    }

    private static String n(float value) {
        return value == (int) value ? Integer.toString((int) value) : Float.toString(value);
    }
}
