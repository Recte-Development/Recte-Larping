package cc.recte.fabric.misc;

import cc.recte.fabric.mixin.module.misc.StringSplitterAccessor;
import cc.recte.fabric.platform.GuiGraphicsRenderer;
import cc.recte.module.impl.misc.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom Chat's drawing on 1.21.11: the renderer of the chat draw under way, chat lines wrapped by Inter's widths,
 * and Inter lines. Vanilla finds hovered and clicked text by laying out the line in the game's font, so every part
 * of an Inter line also goes to vanilla, invisible and stretched over the place Inter draws it.
 */
public final class ChatRendering {
    private static final ChatText TEXT = new ChatText((run, part) ->
            Minecraft.getInstance().font.getSplitter().stringWidth(FormattedText.of(part, (Style) run.style())));

    private static GuiGraphics graphics;
    private static GuiGraphicsRenderer renderer;
    private static StringSplitter gameSplitter;
    private static StringSplitter interSplitter;
    private static boolean wrappingInter;

    private ChatRendering() {
    }

    /** Vanilla's own drawing and hit test of a line part, as the chat's graphics access does it. */
    @FunctionalInterface
    public interface VanillaLine {
        boolean handleMessage(int y, float opacity, FormattedCharSequence text);
    }

    public static void beginDraw(GuiGraphics drawing) {
        graphics = drawing;
    }

    /** Whether the chat is being drawn, rather than only searched for the text under the mouse. */
    public static boolean drawing() {
        return graphics != null;
    }

    public static void endDraw() {
        if (renderer != null) {
            renderer.flush();
        }
        graphics = null;
        renderer = null;
    }

    /** The renderer of the chat draw under way, or null outside one, as when vanilla only looks for clicked text. */
    public static GuiGraphicsRenderer renderer() {
        if (renderer == null && graphics != null) {
            renderer = new GuiGraphicsRenderer(graphics);
        }
        return renderer;
    }

    /** While on, chat wrapping measures with Inter; vanilla's splitter takes over again once it is off. */
    public static void wrapInter(boolean on) {
        wrappingInter = on;
    }

    public static StringSplitter splitter(StringSplitter vanilla) {
        if (!wrappingInter) {
            return vanilla;
        }
        if (vanilla != gameSplitter) {
            gameSplitter = vanilla;
            StringSplitter.WidthProvider game = ((StringSplitterAccessor) vanilla).recte$misc$widthProvider();
            interSplitter = new StringSplitter((codePoint, style) -> {
                float inter = FontDescription.DEFAULT.equals(style.getFont())
                        ? ChatText.interAdvance(codePoint, style.isBold()) : -1;
                return inter >= 0 ? inter : game.getWidth(codePoint, style);
            });
        }
        return interSplitter;
    }

    public static float width(FormattedCharSequence line) {
        return ChatText.width(TEXT.layout(runs(line)));
    }

    /**
     * Draws a line's Inter parts at (0, y) in the current pose, if a draw is under way, then hands every part to
     * vanilla at its place: the game-font parts to draw, the Inter parts only to find hovered or clicked text.
     */
    public static boolean drawLine(ChatComponent.ChatGraphicsAccess access, int y, float opacity,
                                   FormattedCharSequence line, VanillaLine vanilla) {
        List<ChatText.Segment> segments = TEXT.layout(runs(line));
        GuiGraphicsRenderer interText = renderer();
        if (interText != null) {
            TEXT.drawInter(interText, segments, 0, y, 0xFFFFFF, opacity, true);
            // Before vanilla's parts, which submit their own elements.
            interText.flush();
        }
        StringSplitter splitter = Minecraft.getInstance().font.getSplitter();
        boolean hovered = false;
        Matrix3x2f linePose = new Matrix3x2f();
        for (ChatText.Segment segment : segments) {
            FormattedCharSequence part = FormattedCharSequence.forward(segment.text(), (Style) segment.run().style());
            float gameWidth = splitter.stringWidth(part);
            float stretch = segment.inter() && gameWidth > 0 ? segment.width() / gameWidth : 1;
            access.updatePose(pose -> {
                linePose.set(pose);
                pose.translate(segment.x(), 0).scale(stretch, 1);
            });
            hovered |= vanilla.handleMessage(y, segment.inter() ? 0 : opacity, part);
            access.updatePose(pose -> pose.set(linePose));
        }
        return hovered;
    }

    private static List<ChatText.Run> runs(FormattedCharSequence line) {
        List<ChatText.Run> runs = new ArrayList<ChatText.Run>();
        StringBuilder text = new StringBuilder();
        Style[] runStyle = new Style[1];
        line.accept((index, style, codePoint) -> {
            if (runStyle[0] != null && !style.equals(runStyle[0])) {
                runs.add(run(text.toString(), runStyle[0]));
                text.setLength(0);
            }
            runStyle[0] = style;
            text.appendCodePoint(codePoint);
            return true;
        });
        if (text.length() > 0) {
            runs.add(run(text.toString(), runStyle[0]));
        }
        return runs;
    }

    private static ChatText.Run run(String text, Style style) {
        TextColor color = style.getColor();
        int formats = (style.isBold() ? ChatText.BOLD : 0) | (style.isItalic() ? ChatText.ITALIC : 0)
                | (style.isUnderlined() ? ChatText.UNDERLINED : 0)
                | (style.isStrikethrough() ? ChatText.STRIKETHROUGH : 0)
                | (style.isObfuscated() ? ChatText.OBFUSCATED : 0);
        // Text in a font of its own, such as a server's icons or a player head, keeps it.
        boolean ownFont = !FontDescription.DEFAULT.equals(style.getFont());
        return new ChatText.Run(text, color == null ? -1 : color.getValue(), formats, ownFont, style);
    }
}
