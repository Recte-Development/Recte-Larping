package cc.recte.fabric.platform;

import cc.recte.Recte;
import cc.recte.font.AtlasFonts;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.Textures;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class FabricPlatform implements Platform {
    private final Path configDir = FabricLoader.getInstance().getConfigDir().resolve(Recte.MOD_ID);
    private final Fonts fonts = new AtlasFonts();
    private final Textures textures = new FabricTextures();
    private final Input input = new FabricInput();
    private final ScreenBridge screens = new FabricScreens();
    private final KeyMapping clickGui;

    /** Creates the config folder. */
    public FabricPlatform(KeyMapping clickGui) {
        this.clickGui = clickGui;
        try {
            Files.createDirectories(configDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the config folder " + configDir, e);
        }
    }

    @Override
    public String minecraftVersion() {
        return SharedConstants.getCurrentVersion().name();
    }

    @Override
    public Path configDir() {
        return configDir;
    }

    @Override
    public Fonts fonts() {
        return fonts;
    }

    @Override
    public Textures textures() {
        return textures;
    }

    @Override
    public Input input() {
        return input;
    }

    @Override
    public ScreenBridge screens() {
        return screens;
    }

    @Override
    public int fps() {
        return Minecraft.getInstance().getFps();
    }

    @Override
    public float guiScale() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    @Override
    public int clickGuiKey() {
        InputConstants.Key key = KeyBindingHelper.getBoundKeyOf(clickGui);
        return key.getType() == InputConstants.Type.KEYSYM ? key.getValue() : Keys.NONE;
    }
}
