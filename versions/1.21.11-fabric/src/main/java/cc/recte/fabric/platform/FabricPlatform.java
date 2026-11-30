package cc.recte.fabric.platform;

import cc.recte.Recte;
import cc.recte.font.AtlasFonts;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Platform;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.Textures;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;

public final class FabricPlatform implements Platform {
    private final Path configDir = FabricLoader.getInstance().getConfigDir().resolve(Recte.MOD_ID);
    private final Fonts fonts = new AtlasFonts();
    private final Textures textures = new FabricTextures();
    private final Input input = new FabricInput();
    private final ScreenBridge screens = new FabricScreens();

    /** Creates the config folder. */
    public FabricPlatform() {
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
}
