package cc.recte.module.impl;

import cc.recte.gui.UiScreen;
import cc.recte.module.impl.guiworld.CameraFrame;
import cc.recte.module.impl.guiworld.Homography;
import cc.recte.module.impl.guiworld.TestCameras;
import cc.recte.module.impl.guiworld.WorldView;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Keys;
import cc.recte.platform.Renderer;
import cc.recte.platform.Texture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldMenuTest {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 270;
    // GLFW key codes, as Keys numbers them.
    private static final int KEY_B = 66;
    private static final int KEY_W = 87;
    private static final Fonts FONTS = new Fonts() {
        @Override
        public float width(FontRole font, String text) {
            return 5f * text.length();
        }

        @Override
        public float lineHeight(FontRole font) {
            return 9f;
        }
    };

    private FakeWorld world;
    private FakeGui gui;
    private WorldMenu menu;

    @BeforeEach
    void setUp() {
        world = new FakeWorld();
        gui = new FakeGui();
        menu = new WorldMenu(world);
        menu.setEnabled(true);
    }

    private WorldMenu.Frame drawFrame() {
        WorldMenu.Frame frame = menu.prepare();
        if (frame != null) {
            menu.draw(frame, new NoRenderer(), FONTS, null, 0f);
        }
        return frame;
    }

    @Test
    void theWindowHeightFollowsTheClickGuiLayout() {
        assertEquals(408 * 0.4, WorldMenu.windowHeight(480, 270, 4), 1.0E-4);
        // A small window: GUI scale 1 units, and 8 units kept free above and below.
        assertEquals(359 * 0.8, WorldMenu.windowHeight(500, 300, 1), 1.0E-4);
    }

    @Test
    void opensInFrontFillingMenuHeightOfTheView() {
        assertTrue(menu.claim(gui));
        assertEquals("resize 480x270", gui.calls.get(0));

        WorldMenu.Frame frame = drawFrame();
        assertNotNull(frame);
        double window = WorldMenu.windowHeight(WIDTH, HEIGHT, 4);
        double[] onScreen = frame.projection.bounds(WIDTH / 2.0 - 1, (HEIGHT - window) / 2.0, WIDTH / 2.0 + 1,
                (HEIGHT + window) / 2.0);
        assertEquals(0.5 * HEIGHT, onScreen[3] - onScreen[1], 0.5);
        assertEquals(HEIGHT / 2.0, (onScreen[1] + onScreen[3]) / 2.0, 0.5);
    }

    @Test
    void doesNotClaimBeforeTheCameraIsKnown() {
        world.camera = null;

        assertFalse(menu.claim(gui));
    }

    @Test
    void theCrosshairClicksTheGuiUnderIt() {
        menu.claim(gui);
        drawFrame();

        assertTrue(menu.mouseButton(0, true));
        assertEquals("click 240,135 0", gui.calls.get(gui.calls.size() - 1));
        assertTrue(menu.mouseButton(0, false));
        assertEquals("release 240,135 0", gui.calls.get(gui.calls.size() - 1));
        assertFalse(menu.mouseButton(1, false));
    }

    @Test
    void clicksPlayAsUsualWhenTheCrosshairIsOffThePanel() {
        menu.claim(gui);
        world.camera = TestCameras.looking(0, 64, 0, 60, 0, 70, 70, WIDTH / (double) HEIGHT);
        drawFrame();

        assertFalse(menu.mouseButton(0, true));
        assertFalse(menu.scroll(1));
    }

    @Test
    void aBlockInFrontOfThePanelTakesTheClick() {
        menu.claim(gui);
        world.crosshair = 0.3;
        drawFrame();

        assertFalse(menu.mouseButton(0, true));
    }

    @Test
    void scrollingOverThePanelScrollsTheGui() {
        menu.claim(gui);
        drawFrame();

        assertTrue(menu.scroll(-2));
        assertEquals("scroll 240,135 -2.0", gui.calls.get(gui.calls.size() - 1));
    }

    @Test
    void keysReachTheGuiOnlyWhileItTakesThem() {
        menu.claim(gui);
        drawFrame();

        assertFalse(menu.keyPressed(KEY_W, Keys.RIGHT_SHIFT));
        assertFalse(menu.charTyped('w'));

        gui.takesKeys = true;
        assertTrue(menu.keyPressed(Keys.A, Keys.RIGHT_SHIFT));
        assertTrue(menu.charTyped('a'));
        assertEquals("char a", gui.calls.get(gui.calls.size() - 1));

        assertFalse(menu.keyPressed(Keys.RIGHT_SHIFT, Keys.RIGHT_SHIFT));
        assertTrue(menu.keyPressed(KEY_B, Keys.RIGHT_SHIFT));
        assertTrue(menu.keyPressed(Keys.ESCAPE, Keys.RIGHT_SHIFT));
        assertEquals("release -10000,-10000 0", gui.calls.get(gui.calls.size() - 1));
        assertFalse(menu.keyPressed(Keys.ESCAPE, Keys.RIGHT_SHIFT));
    }

    @Test
    void theClickGuiKeyClosesAnOpenPanel() throws InterruptedException {
        menu.claim(gui);
        drawFrame();

        assertTrue(menu.claim(new FakeGui()));
        assertFalse(menu.hasOpenMenu());
        assertFalse(menu.mouseButton(0, true));
        Thread.sleep(320);
        assertNull(drawFrame());
        assertEquals(1, gui.count("removed"));
    }

    @Test
    void aPinnedPanelClosesOnceYouWalkAway() {
        menu.claim(gui);
        world.camera = TestCameras.looking(0, 64, -20, 0, 0, 70, 70, WIDTH / (double) HEIGHT);
        menu.onTick();

        assertFalse(menu.hasOpenMenu());
    }

    @Test
    void aFollowingPanelMovesAlong() {
        SettingValues.set(menu, "Placement", "Follow");
        menu.claim(gui);
        drawFrame();
        world.camera = TestCameras.looking(30, 64, 0, 0, 0, 70, 70, WIDTH / (double) HEIGHT);
        menu.onTick();

        assertTrue(menu.hasOpenMenu());
        assertNotNull(drawFrame());
        assertTrue(menu.mouseButton(0, true));
    }

    @Test
    void leavingTheLevelRemovesThePanel() {
        menu.claim(gui);
        world.level = new Object();

        assertNull(drawFrame());
        assertEquals(1, gui.count("removed"));
    }

    @Test
    void nothingDrawsWithTheHudHiddenOrBehindTheCamera() {
        menu.claim(gui);
        world.hudHidden = true;
        assertNull(drawFrame());

        world.hudHidden = false;
        world.camera = TestCameras.looking(0, 64, 0, 180, 0, 70, 70, WIDTH / (double) HEIGHT);
        assertNull(drawFrame());
        assertTrue(menu.hasOpenMenu());
    }

    @Test
    void turningTheModuleOffLetsTheGuiGo() {
        menu.claim(gui);
        menu.setEnabled(false);

        assertEquals(1, gui.count("removed"));
        assertFalse(menu.hasOpenMenu());
    }

    @Test
    void aWallInFrontFadesThePanelOut() throws InterruptedException {
        menu.claim(gui);
        world.clip = 0.5;
        drawFrame();
        Thread.sleep(200);

        assertNull(drawFrame());
    }

    private static final class FakeWorld implements WorldView {
        Object level = new Object();
        CameraFrame camera = TestCameras.looking(0, 64, 0, 0, 0, 70, 70, WIDTH / (double) HEIGHT);
        boolean hudHidden;
        double clip = Double.POSITIVE_INFINITY;
        double crosshair = Double.POSITIVE_INFINITY;

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public Object level() {
            return level;
        }

        @Override
        public boolean isWorldFocused() {
            return true;
        }

        @Override
        public boolean isHudHidden() {
            return hudHidden;
        }

        @Override
        public CameraFrame camera() {
            return camera;
        }

        @Override
        public double clip(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
            return clip;
        }

        @Override
        public double crosshairDistance() {
            return crosshair;
        }

        @Override
        public int guiWidth() {
            return WIDTH;
        }

        @Override
        public int guiHeight() {
            return HEIGHT;
        }

        @Override
        public int guiScale() {
            return 4;
        }
    }

    /** Draws a click GUI sized window and records what it is asked to do. */
    private static final class FakeGui extends UiScreen {
        final List<String> calls = new ArrayList<String>();
        boolean takesKeys;

        int count(String call) {
            int count = 0;
            for (String made : calls) {
                if (made.equals(call)) {
                    count++;
                }
            }
            return count;
        }

        @Override
        protected void init() {
            calls.add("resize " + width + "x" + height);
        }

        @Override
        public void render(Renderer renderer, float mouseX, float mouseY, float partialTicks) {
            float window = (float) WorldMenu.windowHeight(width, height, 4);
            renderer.roundedRect(width * 0.15f, (height - window) / 2f, width * 0.7f, window, 7, 0xE0111115);
        }

        private static String at(float x, float y) {
            return Math.round(x) + "," + Math.round(y);
        }

        @Override
        public boolean mouseClicked(float mouseX, float mouseY, int button) {
            calls.add("click " + at(mouseX, mouseY) + " " + button);
            return true;
        }

        @Override
        public boolean mouseReleased(float mouseX, float mouseY, int button) {
            calls.add("release " + at(mouseX, mouseY) + " " + button);
            return true;
        }

        @Override
        public boolean mouseScrolled(float mouseX, float mouseY, float amount) {
            calls.add("scroll " + at(mouseX, mouseY) + " " + amount);
            return true;
        }

        @Override
        public boolean keyPressed(int key) {
            calls.add("key " + key);
            return takesKeys;
        }

        @Override
        public boolean charTyped(char character) {
            calls.add("char " + character);
            return true;
        }

        @Override
        public void removed() {
            calls.add("removed");
        }
    }

    private static final class NoRenderer implements Renderer {
        @Override
        public void rect(float x, float y, float width, float height, int argb) {
        }

        @Override
        public void verticalGradient(float x, float y, float width, float height, int topArgb, int bottomArgb) {
        }

        @Override
        public void horizontalGradient(float x, float y, float width, float height, int leftArgb, int rightArgb) {
        }

        @Override
        public void roundedRect(float x, float y, float width, float height, float radius, int argb) {
        }

        @Override
        public void roundedOutline(float x, float y, float width, float height, float radius, float thickness,
                                   int argb) {
        }

        @Override
        public void circle(float centerX, float centerY, float radius, int argb) {
        }

        @Override
        public void texture(Texture texture, float x, float y, float width, float height, int tintArgb) {
        }

        @Override
        public void texture(Texture texture, float x, float y, float width, float height, float u0, float v0,
                            float u1, float v1, int tintArgb) {
        }

        @Override
        public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
        }

        @Override
        public void pushClip(float x, float y, float width, float height) {
        }

        @Override
        public void popClip() {
        }

        @Override
        public void pushTransform() {
        }

        @Override
        public void translate(float x, float y) {
        }

        @Override
        public void scale(float x, float y) {
        }

        @Override
        public void rotate(float radians) {
        }

        @Override
        public void popTransform() {
        }
    }
}
