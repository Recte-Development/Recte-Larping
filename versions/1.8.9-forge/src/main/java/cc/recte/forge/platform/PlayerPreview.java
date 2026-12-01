package cc.recte.forge.platform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiInventory;

/**
 * The entity calls of {@link GuiRenderer#player}, kept apart so GuiRenderer's unit tests load without the entity
 * classes the verifier would need for them.
 */
final class PlayerPreview {
    private PlayerPreview() {
    }

    static boolean isInWorld() {
        return Minecraft.getMinecraft().thePlayer != null;
    }

    /** Vanilla stands the feet at the origin and turns the body by atan(lookX / 40) * 20 degrees. */
    static void draw(float lookX) {
        GuiInventory.drawEntityOnScreen(0, 0, 1, lookX, 0, Minecraft.getMinecraft().thePlayer);
    }
}
