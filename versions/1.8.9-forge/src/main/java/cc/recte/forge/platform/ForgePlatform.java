package cc.recte.forge.platform;

import cc.recte.Recte;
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
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Util;
import net.minecraftforge.fml.common.Loader;
import org.lwjgl.Sys;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Minecraft 1.8.9 for common code. Create it on the client thread once the game has started loading mods. */
public final class ForgePlatform implements Platform {
    private final Path configDir = Loader.instance().getConfigDir().toPath().resolve(Recte.MOD_ID);
    private final ForgeFonts fonts;
    private final ForgeSounds sounds;
    private final ForgeTextures textures;
    private final ForgeInput input = new ForgeInput();
    private final GuiRenderer renderer = new GuiRenderer();
    private final ForgeScreens screens;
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
        fonts = new ForgeFonts(minecraft);
        sounds = new ForgeSounds(minecraft);
        textures = new ForgeTextures(minecraft.getTextureManager());
        screens = new ForgeScreens(minecraft, renderer);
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

    /** Explorer and Finder directly; other systems through LWJGL's URL handler, as vanilla's pack button does. */
    @Override
    public void openFolder(Path folder) {
        if (!Files.isDirectory(folder)) {
            throw new IllegalArgumentException("Cannot open " + folder + " in a file manager: it is not a folder");
        }
        String path = folder.toAbsolutePath().toString();
        try {
            switch (Util.getOSType()) {
                case WINDOWS:
                    new ProcessBuilder("explorer.exe", path).start();
                    return;
                case OSX:
                    new ProcessBuilder("/usr/bin/open", path).start();
                    return;
                default:
                    break;
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot open " + folder + " in a file manager", e);
        }
        if (!Sys.openURL(folder.toUri().toString())) {
            throw new IllegalStateException("No file manager opened " + folder);
        }
    }

    @Override
    public PlayerView player() {
        EntityPlayerSP player = minecraft.thePlayer;
        return player == null || minecraft.theWorld == null ? null : new ForgePlayerView(minecraft, player);
    }

    @Override
    public ItemView previewItem(String id) {
        Item item = Item.itemRegistry.getObject(new ResourceLocation(id));
        return item == null ? null : ForgeItemView.of(new ItemStack(item));
    }

    /** 1.8.9 names potions like "speed", which reads the same as "minecraft:speed". */
    @Override
    public EffectView previewEffect(String id, int amplifier, int durationTicks) {
        Potion potion = Potion.getPotionFromResourceLocation(id);
        if (potion == null) {
            return null;
        }
        PotionEffect effect = new PotionEffect(potion.getId(), Math.max(durationTicks, 0), amplifier);
        effect.setPotionDurationMax(durationTicks < 0);
        return new ForgeEffectView(effect);
    }
}
