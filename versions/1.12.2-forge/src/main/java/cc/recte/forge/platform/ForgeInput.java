package cc.recte.forge.platform;

import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

final class ForgeInput implements Input {
    @Override
    public boolean isKeyDown(int key) {
        return Keyboard.isKeyDown(Keys.toLwjgl2(key));
    }

    @Override
    public String clipboard() {
        return GuiScreen.getClipboardString();
    }

    @Override
    public void setClipboard(String text) {
        GuiScreen.setClipboardString(text);
    }
}
