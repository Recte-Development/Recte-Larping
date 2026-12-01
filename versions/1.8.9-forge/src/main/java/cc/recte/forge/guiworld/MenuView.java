package cc.recte.forge.guiworld;

import cc.recte.forge.mixin.module.guiworld.GuiContainerAccessor;
import cc.recte.module.impl.Ui3d;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiInventory;

/** Which screens the 3D UI turns, and whether the player's view can be taken for it. */
public final class MenuView {
    private MenuView() {
    }

    public static boolean isMenu(Ui3d ui, GuiScreen screen) {
        return screen instanceof GuiContainer
                && ui.appliesTo(true, screen instanceof GuiInventory || screen instanceof GuiContainerCreative);
    }

    /** False for a dead, sleeping or spectating player, whose camera vanilla places itself. */
    public static boolean isViewAvailable() {
        Minecraft minecraft = Minecraft.getMinecraft();
        EntityPlayerSP player = minecraft.thePlayer;
        return player != null && minecraft.theWorld != null && player.isEntityAlive() && !player.isPlayerSleeping()
                && !player.isSpectator();
    }

    /**
     * The container's own box {left, top, right, bottom}. It is read here rather than in a mixin, where Mixin 0.7
     * cannot resolve a local variable of an accessor's type.
     */
    public static double[] containerBox(GuiContainer screen) {
        GuiContainerAccessor box = (GuiContainerAccessor) screen;
        return new double[]{box.recte$guiworld$left(), box.recte$guiworld$top(),
                box.recte$guiworld$left() + box.recte$guiworld$xSize(), box.recte$guiworld$top() + box.recte$guiworld$ySize()};
    }

    public static boolean isMenuOpen(Ui3d ui) {
        return isViewAvailable() && isMenu(ui, Minecraft.getMinecraft().currentScreen);
    }
}
