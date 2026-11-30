package cc.recte.fabric.lyrics;

import cc.recte.module.impl.lyrics.LyricsHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;

/** Listed in META-INF/services for {@link cc.recte.platform.Services}. */
public final class FabricLyricsHost implements LyricsHost {
    @Override
    public boolean isChatOpen() {
        return Minecraft.getInstance().screen instanceof ChatScreen;
    }
}
