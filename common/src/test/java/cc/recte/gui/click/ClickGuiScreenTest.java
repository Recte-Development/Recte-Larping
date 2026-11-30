package cc.recte.gui.click;

import cc.recte.config.Config;
import cc.recte.gui.UiScreen;
import cc.recte.module.Category;
import cc.recte.module.Module;
import cc.recte.module.ModuleManager;
import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.Texture;
import cc.recte.platform.Textures;
import cc.recte.platform.VanillaScreen;
import cc.recte.setting.ActionSetting;
import cc.recte.setting.BooleanSetting;
import cc.recte.setting.TextSetting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClickGuiScreenTest {
    /** Long enough for the open, close and inspector animations to finish. */
    private static final long SETTLE_MILLIS = 350;

    @TempDir
    Path configDir;
    private final List<String> drawnText = new ArrayList<String>();
    private int closes;
    private boolean inWorld = true;
    private Config config;

    @Test
    void escapeClearsASearchThatLostFocusBeforeClosing() throws InterruptedException {
        ClickGuiScreen screen = open();
        type(screen, "zz");
        screen.mouseClicked(2, 2, 0);
        renderFor(screen, 20);
        assertTrue(drawnText.contains("No matches"));

        assertTrue(screen.keyPressed(Keys.ESCAPE));
        renderFor(screen, SETTLE_MILLIS);
        assertFalse(drawnText.contains("No matches"));
        assertTrue(drawnText.contains("Fog"));
        assertEquals(0, closes);

        assertTrue(screen.keyPressed(Keys.ESCAPE));
        renderFor(screen, SETTLE_MILLIS);
        assertEquals(1, closes);
    }

    @Test
    void escapeClearsTheSearchThenTheSelectionThenCloses() throws InterruptedException {
        ClickGuiScreen screen = open();
        type(screen, "fo");
        renderFor(screen, 20);
        // The first card's middle: the window starts 396 units in, its first row 186 down, 0.8 GUI pixels per unit.
        screen.mouseClicked((396 + 100) * 0.8f, (186 + 14) * 0.8f, 0);
        renderFor(screen, SETTLE_MILLIS);
        assertTrue(drawnText.contains("Disabled"));

        screen.keyPressed(Keys.ESCAPE);
        renderFor(screen, SETTLE_MILLIS);
        assertTrue(drawnText.contains("Disabled"));

        screen.keyPressed(Keys.ESCAPE);
        renderFor(screen, SETTLE_MILLIS);
        assertFalse(drawnText.contains("Disabled"));
        assertEquals(0, closes);

        screen.keyPressed(Keys.ESCAPE);
        renderFor(screen, SETTLE_MILLIS);
        assertEquals(1, closes);
    }

    @Test
    void aModulePageShowsItsStatusTextAndActionSettingsButNotHiddenOnes() throws InterruptedException {
        ClickGuiScreen screen = open(new Module("Fog", "Thins the fog", Category.VISUALS) {
            {
                add(new TextSetting("Label", "", "Shown text", 32));
                add(new TextSetting("Drawing", "", "Hidden text", 64)).visibleWhen(() -> false);
                add(new ActionSetting("Refresh images", "", () -> {
                }));
            }

            @Override
            public String status() {
                return "2 images found";
            }
        });
        type(screen, "fo");
        renderFor(screen, 20);
        screen.mouseClicked((396 + 100) * 0.8f, (186 + 14) * 0.8f, 0);
        renderFor(screen, SETTLE_MILLIS);

        assertTrue(drawnText.contains("2 images found"));
        assertTrue(drawnText.contains("Shown text"));
        assertTrue(drawnText.contains("Refresh images"));
        assertFalse(drawnText.contains("Hidden text"));
    }

    @Test
    void aSectionTitleHeadsTheFirstVisibleSettingOfEachSection() throws InterruptedException {
        ClickGuiScreen screen = open(new Module("Fog", "Thins the fog", Category.VISUALS) {
            {
                add(new BooleanSetting("Swing", "", true)).inSection("Main hand");
                add(new BooleanSetting("Scale", "", true)).inSection("Main hand");
                add(new BooleanSetting("Tilt", "", true)).inSection("Offhand");
                add(new BooleanSetting("Spin", "", true)).inSection("Never shown").visibleWhen(() -> false);
            }
        });
        type(screen, "fo");
        renderFor(screen, 20);
        screen.mouseClicked((396 + 100) * 0.8f, (186 + 14) * 0.8f, 0);
        renderFor(screen, SETTLE_MILLIS);

        assertEquals(1, Collections.frequency(drawnText, "Main hand"));
        assertEquals(1, Collections.frequency(drawnText, "Offhand"));
        assertFalse(drawnText.contains("Never shown"));
    }

    @Test
    void aStarredModuleShowsOnTheFavoritesTabAndStaysStarred() throws InterruptedException {
        ClickGuiScreen screen = open();
        click(screen, slotX(), slotY(0));
        renderFor(screen, SETTLE_MILLIS);
        assertTrue(drawnText.contains("Star a module to add it here."));

        click(screen, slotX(), slotY(1));
        renderFor(screen, SETTLE_MILLIS);
        ClickGuiLayout layout = layout();
        click(screen, layout.contentX + layout.cardWidth() - 51f, layout.bodyTop + 3f + 14f);
        click(screen, slotX(), slotY(0));
        renderFor(screen, SETTLE_MILLIS);

        assertTrue(drawnText.contains("Fog"));
        assertEquals("[\"Fog\"]", config.gui().get("moduleFavorites").toString());
    }

    @Test
    void theEditorAsksToJoinAWorldFirst() throws InterruptedException {
        ClickGuiScreen screen = open();
        inWorld = false;
        click(screen, slotX(), slotY(4));
        // Back in a world for drawing: outside one the screen draws the menu backdrop, which needs Recte started.
        inWorld = true;
        renderFor(screen, 20);

        assertTrue(drawnText.contains("Join a world to edit the HUD."));
    }

    @Test
    void theConfigsPageListsTheActiveProfile() throws InterruptedException {
        ClickGuiScreen screen = open();
        click(screen, slotX(), slotY(5));
        renderFor(screen, SETTLE_MILLIS);

        assertTrue(drawnText.contains("Configs"));
        assertTrue(drawnText.contains("Default"));
        assertTrue(drawnText.contains("Active"));
        assertTrue(drawnText.contains("Profile: Default"));
    }

    @Test
    void theSettingsPageSavesAChangedPreference() throws InterruptedException {
        ClickGuiScreen screen = open();
        click(screen, slotX(), slotY(6));
        renderFor(screen, SETTLE_MILLIS);
        assertTrue(drawnText.contains("GUI Settings"));
        assertTrue(drawnText.contains("Style"));

        ClickGuiLayout layout = layout();
        float[][] columns = SettingsPage.columns(layout.right - layout.contentX);
        assertEquals(3, columns.length);
        // Style heads the first column; Accent glow is its sixth row, each row 26 tall with 4 between.
        float accentGlowRow = layout.top + 12f + 26f + 36f + 5 * 30f;
        click(screen, layout.contentX + columns[0][0] + 20f, accentGlowRow + 13f);

        assertFalse(config.gui().getAsJsonObject("interface").get("clickGuiAccentGlow").getAsBoolean());
    }

    @Test
    void openAnimationsStartWhereTheReferenceStartsThemAndEndUnmoved() {
        ClickGuiScreen.Entrance fade = ClickGuiScreen.Entrance.of("Fade", 0.0);
        assertEquals(0.5f, fade.scaleX, 1e-6f);
        ClickGuiScreen.Entrance slide = ClickGuiScreen.Entrance.of("Slide", 0.0);
        assertEquals(8f, slide.dropY, 1e-6f);
        assertEquals(1f, slide.scaleY, 1e-6f);
        ClickGuiScreen.Entrance crt = ClickGuiScreen.Entrance.of("CRT", 0.0);
        assertEquals(0.003f, crt.scaleX, 1e-6f);
        assertEquals(0.01f, crt.scaleY, 1e-6f);
        assertEquals(0.85, crt.flash, 1e-9);
        for (String style : new String[]{"Fade", "Slide", "Pop", "Zoom", "CRT"}) {
            ClickGuiScreen.Entrance done = ClickGuiScreen.Entrance.of(style, 1.0);
            assertEquals(1f, done.scaleX, 1e-6f, style);
            assertEquals(1f, done.scaleY, 1e-6f, style);
            assertEquals(0f, done.dropY, 1e-6f, style);
            assertEquals(0.0, done.flash, 1e-9, style);
        }
    }

    @Test
    void blurLevelsGrowAndTheTopTwoGetTheExtraPass() {
        assertEquals(2.4f, ClickGuiScreen.blurRadius(1), 1e-6f);
        assertEquals(4f, ClickGuiScreen.blurRadius(2), 1e-6f);
        assertEquals(4f * 1.8f * 1.41f, ClickGuiScreen.blurRadius(4), 1e-5f);
    }

    @Test
    void theFooterSwitchTurnsTheRectePresetOn() throws InterruptedException {
        ClickGuiScreen screen = open();
        ClickGuiLayout layout = layout();
        click(screen, layout.left + 20f, layout.bottom + 16f);

        assertTrue(config.gui().has("preset"));
    }

    /** The layout {@link #open} gives: 960 by 540 GUI pixels at GUI scale 2, 0.8 GUI pixels per unit. */
    private static ClickGuiLayout layout() {
        return ClickGuiLayout.calculate(1200, 675, 0.0);
    }

    private static float slotX() {
        return layout().sidebarX() + 60f;
    }

    /** The middle of a sidebar slot: Favorites, the two category tabs, a gap, then Editor, Configs and Settings. */
    private static float slotY(int slot) {
        ClickGuiLayout layout = layout();
        int pitch = layout.navigationPitch(7);
        return layout.navigationTop() + slot * pitch + pitch / 2f;
    }

    private static void click(ClickGuiScreen screen, float unitX, float unitY) {
        screen.mouseClicked(unitX * 0.8f, unitY * 0.8f, 0);
        screen.mouseReleased(unitX * 0.8f, unitY * 0.8f, 0);
    }

    private ClickGuiScreen open() throws InterruptedException {
        return open(new Module("Fog", "Thins the fog", Category.VISUALS) {
        });
    }

    private ClickGuiScreen open(Module module) throws InterruptedException {
        ModuleManager modules = new ModuleManager();
        modules.register(module);
        config = new Config(configDir.resolve("config.json"), modules, () -> 0L);
        ClickGuiScreen screen = new ClickGuiScreen(platform(), config, modules);
        screen.resize(960, 540);
        renderFor(screen, SETTLE_MILLIS);
        return screen;
    }

    private static void type(ClickGuiScreen screen, String text) {
        for (char character : text.toCharArray()) {
            screen.charTyped(character);
        }
    }

    /** Draws frames for about {@code millis} of wall-clock time; {@link #drawnText} keeps the last frame's text. */
    private void renderFor(ClickGuiScreen screen, long millis) throws InterruptedException {
        long end = System.nanoTime() + millis * 1_000_000L;
        do {
            drawnText.clear();
            screen.render(renderer, -1f, -1f, 0f);
            Thread.sleep(10);
        } while (System.nanoTime() < end && closes == 0);
    }

    private final Renderer renderer = new Renderer() {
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
        public void texture(Texture texture, float x, float y, float width, float height,
                            float u0, float v0, float u1, float v1, int tintArgb) {
        }

        @Override
        public void text(FontRole font, String text, float x, float y, int argb, boolean shadow) {
            drawnText.add(text);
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
    };

    private Platform platform() {
        final Texture logo = new Texture() {
            @Override
            public int width() {
                return 64;
            }

            @Override
            public int height() {
                return 64;
            }
        };
        final Fonts fonts = new Fonts() {
            @Override
            public float width(FontRole font, String text) {
                return text.length() * 5f;
            }

            @Override
            public float lineHeight(FontRole font) {
                return 10f;
            }
        };
        final Input input = new Input() {
            @Override
            public boolean isKeyDown(int key) {
                return false;
            }

            @Override
            public String clipboard() {
                return "";
            }

            @Override
            public void setClipboard(String text) {
            }
        };
        final ScreenBridge screens = new ScreenBridge() {
            @Override
            public void open(UiScreen screen) {
            }

            @Override
            public void close() {
                closes++;
            }

            @Override
            public void openVanilla(VanillaScreen screen) {
            }

            @Override
            public boolean supports(VanillaScreen screen) {
                return false;
            }

            @Override
            public void quitGame() {
            }

            /** In a world unless a test says otherwise, so the screen draws no menu backdrop. */
            @Override
            public boolean isInWorld() {
                return inWorld;
            }
        };
        return new Platform() {
            @Override
            public String minecraftVersion() {
                return "1.21.11";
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
                return new Textures() {
                    @Override
                    public Texture get(String path) {
                        return logo;
                    }

                    @Override
                    public Texture create(int width, int height, int[] argb) {
                        throw new AssertionError("The click GUI creates no textures");
                    }

                    @Override
                    public void release(Texture texture) {
                        throw new AssertionError("The click GUI creates no textures");
                    }
                };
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
                return 60;
            }

            @Override
            public float guiScale() {
                return 2f;
            }

            @Override
            public int clickGuiKey() {
                return Keys.RIGHT_SHIFT;
            }
        };
    }
}
