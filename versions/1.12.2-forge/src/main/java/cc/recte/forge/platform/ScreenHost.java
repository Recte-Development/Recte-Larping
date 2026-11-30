package cc.recte.forge.platform;

import cc.recte.gui.UiScreen;
import cc.recte.platform.Keys;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

/** The vanilla screen that shows a {@link UiScreen}: it forwards frames and input and draws nothing itself. */
public final class ScreenHost extends GuiScreen {
    private final UiScreen screen;
    private final GuiScreen parent;
    private final GuiRenderer renderer;
    private int scaleFactor = 1;

    /** {@code parent} is shown again when this screen closes; null returns to the game. */
    public ScreenHost(UiScreen screen, GuiScreen parent, GuiRenderer renderer) {
        this.screen = screen;
        this.parent = parent;
        this.renderer = renderer;
    }

    void close() {
        mc.displayGuiScreen(parent);
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        scaleFactor = new ScaledResolution(mc).getScaleFactor();
        screen.resize(width, height);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        renderer.beginFrame(scaleFactor);
        screen.render(renderer, guiX(Mouse.getX()), guiY(Mouse.getY()), partialTicks);
        renderer.endFrame();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        screen.mouseClicked(guiX(Mouse.getEventX()), guiY(Mouse.getEventY()), button);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int button) {
        screen.mouseReleased(guiX(Mouse.getEventX()), guiY(Mouse.getEventY()), button);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            // LWJGL 2 reports 120 per notch on every platform, as Windows does.
            screen.mouseScrolled(guiX(Mouse.getEventX()), guiY(Mouse.getEventY()), wheel / 120f);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        int key = Keys.fromLwjgl2(keyCode);
        boolean consumed = key != Keys.NONE && screen.keyPressed(key);
        if (typedChar >= ' ' && typedChar != 127) {
            screen.charTyped(typedChar);
        }
        if (key == Keys.ESCAPE && !consumed && screen.closesOnEscape()) {
            close();
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        screen.removed();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return screen.pausesGame();
    }

    private float guiX(int x) {
        return x / (float) scaleFactor;
    }

    /** LWJGL counts framebuffer pixel rows from the bottom. */
    private float guiY(int y) {
        return (mc.displayHeight - 1 - y) / (float) scaleFactor;
    }
}
