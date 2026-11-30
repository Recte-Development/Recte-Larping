package cc.recte.fabric.platform;

import cc.recte.platform.Texture;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.resources.Identifier;

/**
 * A player's skin where the texture manager holds it. The game converts legacy 64x32 skins when it downloads them,
 * so every skin is 64x64.
 */
record SkinTexture(Identifier path) implements Texture {
    @Override
    public int width() {
        return PlayerFaceRenderer.SKIN_TEX_WIDTH;
    }

    @Override
    public int height() {
        return PlayerFaceRenderer.SKIN_TEX_HEIGHT;
    }
}
