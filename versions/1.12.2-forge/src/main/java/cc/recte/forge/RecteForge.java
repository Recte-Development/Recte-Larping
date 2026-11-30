package cc.recte.forge;

import cc.recte.Recte;
import cc.recte.forge.platform.ForgePlatform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import org.lwjgl.input.Keyboard;

@Mod(modid = Recte.MOD_ID, name = Recte.NAME, useMetadata = true, clientSideOnly = true,
        acceptedMinecraftVersions = "[1.12.2]", acceptableRemoteVersions = "*")
public final class RecteForge {
    private static boolean initialized;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        Minecraft minecraft = Minecraft.getMinecraft();
        // In game only, so typing Right Shift into a text field does not queue a press for later.
        KeyBinding clickGui = new KeyBinding("key.recte.click_gui", KeyConflictContext.IN_GAME, Keyboard.KEY_RSHIFT,
                "key.categories.recte");
        ClientRegistry.registerKeyBinding(clickGui);
        ForgePlatform platform = new ForgePlatform(minecraft, clickGui);
        Recte.init(platform);
        MinecraftForge.EVENT_BUS.register(new ClientEvents(minecraft, platform, clickGui));
        initialized = true;
    }

    /** The game is closing, possibly after failing before mods were initialized. */
    public static void shutdown() {
        if (initialized) {
            Recte.shutdown();
        }
    }
}
