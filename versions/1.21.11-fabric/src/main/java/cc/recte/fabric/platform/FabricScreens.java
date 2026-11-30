package cc.recte.fabric.platform;

import cc.recte.gui.UiScreen;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.VanillaScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;

final class FabricScreens implements ScreenBridge {
    @Override
    public void open(UiScreen screen) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new HostScreen(screen, minecraft.screen));
    }

    @Override
    public void close() {
        if (Minecraft.getInstance().screen instanceof HostScreen host) {
            host.onClose();
        }
    }

    @Override
    public void openVanilla(VanillaScreen screen) {
        Minecraft minecraft = Minecraft.getInstance();
        Screen parent = minecraft.screen;
        minecraft.setScreen(switch (screen) {
            case SINGLEPLAYER -> new SelectWorldScreen(parent);
            // As the title screen's button does: the online safety notice until the player skips it.
            case MULTIPLAYER -> minecraft.options.skipMultiplayerWarning
                    ? new JoinMultiplayerScreen(parent)
                    : new SafetyScreen(parent);
            case OPTIONS -> new OptionsScreen(parent, minecraft.options);
            case LANGUAGE -> new LanguageSelectScreen(parent, minecraft.options, minecraft.getLanguageManager());
            case MOD_LIST -> throw new UnsupportedOperationException("Fabric has no mod list screen");
        });
    }

    @Override
    public boolean supports(VanillaScreen screen) {
        return screen != VanillaScreen.MOD_LIST;
    }

    @Override
    public void quitGame() {
        Minecraft.getInstance().stop();
    }

    @Override
    public boolean isInWorld() {
        return Minecraft.getInstance().level != null;
    }
}
