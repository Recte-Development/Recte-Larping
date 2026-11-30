package cc.recte.fabric.platform;

import cc.recte.gui.UiScreen;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.VanillaScreen;
import com.mojang.authlib.minecraft.BanDetails;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;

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
            case MULTIPLAYER -> multiplayer(minecraft, parent);
            case OPTIONS -> new OptionsScreen(parent, minecraft.options);
            case LANGUAGE -> new LanguageSelectScreen(parent, minecraft.options, minecraft.getLanguageManager());
            case MOD_LIST -> throw new UnsupportedOperationException("Fabric has no mod list screen");
        });
    }

    /**
     * As the title screen's Multiplayer button does: the online safety notice until the player skips it, and the
     * reason instead when this account or launch may not play multiplayer.
     */
    private static Screen multiplayer(Minecraft minecraft, Screen parent) {
        if (!minecraft.allowsMultiplayer()) {
            return new AlertScreen(() -> minecraft.setScreen(parent), Component.translatable("menu.multiplayer"),
                    multiplayerDisabledReason(minecraft));
        }
        return minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(parent) : new SafetyScreen(parent);
    }

    /** The title screen's text for its disabled Multiplayer button. */
    private static Component multiplayerDisabledReason(Minecraft minecraft) {
        if (minecraft.isNameBanned()) {
            return Component.translatable("title.multiplayer.disabled.banned.name");
        }
        BanDetails ban = minecraft.multiplayerBan();
        if (ban != null) {
            return Component.translatable(ban.expires() != null
                    ? "title.multiplayer.disabled.banned.temporary"
                    : "title.multiplayer.disabled.banned.permanent");
        }
        return Component.translatable("title.multiplayer.disabled");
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
