package cc.recte.forge.lyrics;

import cc.recte.module.impl.lyrics.LyricsHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;

/** Listed in META-INF/services for {@link cc.recte.platform.Services}. */
public final class ForgeLyricsHost implements LyricsHost {
    @Override
    public boolean isChatOpen() {
        return Minecraft.getMinecraft().currentScreen instanceof GuiChat;
    }
}
