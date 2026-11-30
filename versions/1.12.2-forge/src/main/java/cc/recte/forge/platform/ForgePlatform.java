package cc.recte.forge.platform;

import cc.recte.Recte;
import cc.recte.font.AtlasFonts;
import cc.recte.platform.EffectView;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.ItemView;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.PlayerView;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.Sounds;
import cc.recte.platform.Textures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Minecraft 1.12.2 for common code. Create it on the client thread once the game has started loading mods. */
public final class ForgePlatform implements Platform {
    private final Path configDir = Loader.instance().getConfigDir().toPath().resolve(Recte.MOD_ID);
    private final Fonts fonts = new AtlasFonts();
    private final ForgeTextures textures;
    private final ForgeInput input = new ForgeInput();
    private final GuiRenderer renderer = new GuiRenderer();
    private final ForgeScreens screens;
    private final ForgeSounds sounds;
    private final Minecraft minecraft;
    private final KeyBinding clickGui;

    public ForgePlatform(Minecraft minecraft, KeyBinding clickGui) {
        this.minecraft = minecraft;
        this.clickGui = clickGui;
        try {
            Files.createDirectories(configDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the config folder " + configDir, e);
        }
        textures = new ForgeTextures(minecraft.getTextureManager());
        screens = new ForgeScreens(minecraft, renderer);
        sounds = new ForgeSounds(minecraft);
    }

    /** The renderer for screens and the HUD, valid on the client thread. */
    public GuiRenderer renderer() {
        return renderer;
    }

    @Override
    public String minecraftVersion() {
        return Loader.MC_VERSION;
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
        return Minecraft.getDebugFPS();
    }

    @Override
    public float guiScale() {
        return new ScaledResolution(minecraft).getScaleFactor();
    }

    @Override
    public int clickGuiKey() {
        return Keys.fromLwjgl2(clickGui.getKeyCode());
    }

    @Override
    public Sounds sounds() {
        return sounds;
    }

    @Override
    public void openFolder(Path folder) {
        OpenGlHelper.openFile(folder.toFile());
    }

    @Override
    public PlayerView player() {
        return minecraft.player == null || minecraft.world == null ? null
                : new ForgePlayerView(minecraft, minecraft.player);
    }

    @Override
    public ItemView previewItem(String id) {
        ResourceLocation location = new ResourceLocation(id);
        if (!ForgeRegistries.ITEMS.containsKey(location)) {
            return null;
        }
        return ForgeItemView.of(new ItemStack(ForgeRegistries.ITEMS.getValue(location)));
    }

    @Override
    public EffectView previewEffect(String id, int amplifier, int durationTicks) {
        ResourceLocation location = new ResourceLocation(id);
        if (!ForgeRegistries.POTIONS.containsKey(location)) {
            return null;
        }
        return new ForgeEffectView(new PotionEffect(ForgeRegistries.POTIONS.getValue(location), durationTicks,
                amplifier));
    }
}
