package cc.recte.forge.misc;

import cc.recte.Recte;
import cc.recte.module.impl.misc.ChatText;

/** Custom Chat's text on this version: the layout of its lines, and whether wrapping measures with Inter. */
public final class LegacyChat {
    private static ChatText text;
    private static boolean wrappingInter;

    private LegacyChat() {
    }

    public static ChatText text() {
        if (text == null) {
            text = ChatText.legacy(Recte.platform().fonts());
        }
        return text;
    }

    /** While on, vanilla's chat wrapping measures with Inter's widths. */
    public static void wrapInter(boolean on) {
        wrappingInter = on;
    }

    public static boolean wrapsInter() {
        return wrappingInter;
    }
}
