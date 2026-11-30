package cc.recte.fabric.platform;

import cc.recte.Recte;
import cc.recte.gui.UiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Shows a common {@link UiScreen} as a Minecraft screen; closing it returns to {@code parent}. */
public final class HostScreen extends Screen {
    private final UiScreen ui;
    private final @Nullable Screen parent;
    private int uiWidth = -1;
    private int uiHeight = -1;

    public HostScreen(UiScreen ui, @Nullable Screen parent) {
        super(Component.literal(Recte.NAME));
        this.ui = ui;
        this.parent = parent;
    }

    /** Runs when the screen is shown, shown again, or the window resizes. */
    @Override
    protected void init() {
        if (width != uiWidth || height != uiHeight) {
            uiWidth = width;
            uiHeight = height;
            ui.resize(width, height);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GuiGraphicsRenderer renderer = new GuiGraphicsRenderer(graphics);
        ui.render(renderer, mouseX, mouseY, minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        renderer.flush();
    }

    /** No vanilla backdrop or blur; subtitles keep their place under the screen. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        minecraft.gui.renderDeferredSubtitles();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return ui.mouseClicked((float) event.x(), (float) event.y(), event.button());
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return ui.mouseReleased((float) event.x(), (float) event.y(), event.button());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return ui.mouseScrolled((float) mouseX, (float) mouseY, (float) vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ui.keyPressed(event.key())) {
            return true;
        }
        if (event.isEscape() && shouldCloseOnEsc()) {
            onClose();
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        boolean consumed = false;
        for (char character : Character.toChars(event.codepoint())) {
            consumed |= ui.charTyped(character);
        }
        return consumed;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return ui.closesOnEscape();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        ui.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return ui.pausesGame();
    }
}
