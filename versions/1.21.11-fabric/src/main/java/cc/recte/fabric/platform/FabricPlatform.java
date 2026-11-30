package cc.recte.fabric.platform;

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
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class FabricPlatform implements Platform {
    private final Path configDir = FabricLoader.getInstance().getConfigDir().resolve(Recte.MOD_ID);
    private final Fonts fonts = new FabricFonts();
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

    @Override
    public Sounds sounds() {
        return FabricPlatform::playSound;
    }

    @Override
    public void openFolder(Path folder) {
        Util.getPlatform().openPath(folder);
    }

    @Override
    public @Nullable PlayerView player() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? null : new FabricPlayerView(player);
    }

    @Override
    public @Nullable ItemView previewItem(String id) {
        return BuiltInRegistries.ITEM.getOptional(Identifier.tryParse(id))
                .map(item -> FabricItemView.of(new ItemStack(item)))
                .orElse(null);
    }

    @Override
    public @Nullable EffectView previewEffect(String id, int amplifier, int durationTicks) {
        Identifier key = Identifier.tryParse(id);
        if (key == null) {
            return null;
        }
        return BuiltInRegistries.MOB_EFFECT.get(key)
                .map(effect -> new FabricEffectView(new MobEffectInstance(effect, durationTicks, amplifier)))
                .orElse(null);
    }

    /** As vanilla's SimpleSoundInstance.forUI, with the channel's sound source. */
    private static void playSound(String event, Sounds.Channel channel, float volume, float pitch) {
        SoundSource source = channel == Sounds.Channel.PLAYERS ? SoundSource.PLAYERS : SoundSource.UI;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                Identifier.fromNamespaceAndPath(Recte.MOD_ID, event), source, volume, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }
}
