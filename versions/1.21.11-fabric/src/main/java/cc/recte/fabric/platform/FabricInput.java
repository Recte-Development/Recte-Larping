package cc.recte.fabric.platform;

import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

final class FabricInput implements Input {
    @Override
    public boolean isKeyDown(int key) {
        // GLFW reports an error for the unbound key code instead of answering.
        return key != Keys.NONE && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key);
    }

    @Override
    public String clipboard() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    @Override
    public void setClipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }
}
