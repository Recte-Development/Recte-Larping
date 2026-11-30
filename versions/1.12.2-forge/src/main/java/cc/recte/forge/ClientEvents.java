package cc.recte.forge;

import cc.recte.Recte;
import cc.recte.forge.platform.ForgePlatform;
import cc.recte.forge.platform.GuiRenderer;
import cc.recte.forge.platform.ScreenHost;
import cc.recte.platform.Keys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

/** Passes Forge's client events on to {@link Recte}. */
public final class ClientEvents {
    private final Minecraft minecraft;
    private final ForgePlatform platform;
    private final KeyBinding clickGui;

    ClientEvents(Minecraft minecraft, ForgePlatform platform, KeyBinding clickGui) {
        this.minecraft = minecraft;
        this.platform = platform;
        this.clickGui = clickGui;
    }

    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        if (event.getGui() instanceof GuiMainMenu) {
            // displayGuiScreen resets F3 and the chat only for a GuiMainMenu, which the replacement no longer is.
            minecraft.gameSettings.showDebugInfo = false;
            minecraft.ingameGUI.getChatGUI().clearChatMessages(true);
            event.setGui(new ScreenHost(Recte.createMainMenu(), null, platform.renderer()));
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Recte.onTick();
        boolean pressed = false;
        while (clickGui.isPressed()) {
            pressed = true;
        }
        if (pressed && minecraft.currentScreen == null) {
            platform.screens().open(Recte.createClickGui());
        }
    }

    /** Forge posts this for every keyboard event, after an open screen has handled it. */
    @SubscribeEvent
    public void onKeyInput(InputEvent.KeyInputEvent event) {
        if (minecraft.currentScreen == null && !Keyboard.isRepeatEvent()) {
            Recte.onKey(Keys.fromLwjgl2(Keyboard.getEventKey()), Keyboard.getEventKeyState());
        }
    }

    @SubscribeEvent
    public void onMouse(MouseEvent event) {
        if (minecraft.currentScreen == null && event.getButton() != -1) {
            Recte.onMouseButton(event.getButton(), event.isButtonstate());
        }
    }

    /** Forge posts the end of the whole HUD even while F1 hides it, if a screen is open. */
    @SubscribeEvent
    public void onHudRender(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL || minecraft.gameSettings.hideGUI) {
            return;
        }
        ScaledResolution resolution = event.getResolution();
        GuiRenderer renderer = platform.renderer();
        renderer.beginFrame(resolution.getScaleFactor());
        Recte.onHudRender(renderer, event.getPartialTicks(), resolution.getScaledWidth(),
                resolution.getScaledHeight());
        renderer.endFrame();
    }
}
