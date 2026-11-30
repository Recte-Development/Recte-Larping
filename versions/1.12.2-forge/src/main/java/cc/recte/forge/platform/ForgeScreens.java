package cc.recte.forge.platform;

import cc.recte.gui.UiScreen;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.VanillaScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiLanguage;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiWorldSelection;
import net.minecraftforge.fml.client.GuiModList;

final class ForgeScreens implements ScreenBridge {
    private final Minecraft minecraft;
    private final GuiRenderer renderer;

    ForgeScreens(Minecraft minecraft, GuiRenderer renderer) {
        this.minecraft = minecraft;
        this.renderer = renderer;
    }

    @Override
    public void open(UiScreen screen) {
        minecraft.displayGuiScreen(new ScreenHost(screen, minecraft.currentScreen, renderer));
    }

    @Override
    public void close() {
        if (!(minecraft.currentScreen instanceof ScreenHost)) {
            throw new IllegalStateException("No Recte screen is open; the current one is " + minecraft.currentScreen);
        }
        ((ScreenHost) minecraft.currentScreen).close();
    }

    @Override
    public void openVanilla(VanillaScreen screen) {
        minecraft.displayGuiScreen(create(screen, minecraft.currentScreen));
    }

    @Override
    public boolean supports(VanillaScreen screen) {
        return true;
    }

    @Override
    public void quitGame() {
        minecraft.shutdown();
    }

    @Override
    public boolean isInWorld() {
        return minecraft.world != null;
    }

    private GuiScreen create(VanillaScreen screen, GuiScreen parent) {
        switch (screen) {
            case SINGLEPLAYER:
                return new GuiWorldSelection(parent);
            case MULTIPLAYER:
                return new GuiMultiplayer(parent);
            case OPTIONS:
                return new GuiOptions(parent, minecraft.gameSettings);
            case LANGUAGE:
                return new GuiLanguage(parent, minecraft.gameSettings, minecraft.getLanguageManager());
            case MOD_LIST:
                return new GuiModList(parent);
        }
        throw new IllegalArgumentException("No 1.12.2 screen for " + screen);
    }
}
