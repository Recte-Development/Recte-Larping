package cc.recte.fabric.guiworld;

import cc.recte.module.impl.Ui3d;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;

/** Which screens the 3D UI turns, and whether the player's view can be taken for it. */
public final class MenuView {
    private MenuView() {
    }

    public static boolean isMenu(Ui3d ui, Screen screen) {
        return screen instanceof AbstractContainerScreen
                && ui.appliesTo(true, screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen);
    }

    /** False for a dead, sleeping or spectating player, whose camera vanilla places itself. */
    public static boolean isViewAvailable() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        return player != null && minecraft.level != null && player.isAlive() && !player.isSleeping()
                && !player.isSpectator();
    }

    public static boolean isMenuOpen(Ui3d ui) {
        return isViewAvailable() && isMenu(ui, Minecraft.getInstance().screen);
    }
}
