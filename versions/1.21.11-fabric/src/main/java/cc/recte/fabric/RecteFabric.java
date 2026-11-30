package cc.recte.fabric;

import cc.recte.Recte;
import cc.recte.fabric.platform.FabricPlatform;
import cc.recte.fabric.platform.GuiGraphicsRenderer;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class RecteFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping clickGui = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.recte.click_gui",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "main"))));
        Recte.init(new FabricPlatform(clickGui));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (clickGui.consumeClick()) {
                if (client.screen == null) {
                    Recte.platform().screens().open(Recte.createClickGui());
                }
            }
            Recte.onTick();
        });

        // Elements added last get no render condition from Fabric, so hiding the HUD is checked here.
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(Recte.MOD_ID, "hud"), (graphics, deltaTracker) -> {
            if (!Minecraft.getInstance().options.hideGui) {
                GuiGraphicsRenderer renderer = new GuiGraphicsRenderer(graphics);
                Recte.onHudRender(renderer, deltaTracker.getGameTimeDeltaPartialTick(false), graphics.guiWidth(),
                        graphics.guiHeight());
                renderer.flush();
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> Recte.shutdown());
    }
}
