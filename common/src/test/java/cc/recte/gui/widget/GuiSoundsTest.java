package cc.recte.gui.widget;

import cc.recte.platform.FontRole;
import cc.recte.platform.Fonts;
import cc.recte.platform.Input;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.Sounds;
import cc.recte.platform.Textures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GuiSoundsTest {
    private final List<String> played = new ArrayList<String>();
    private int asked;

    /** Other test classes in this JVM may have left a platform or the session flag behind. */
    @BeforeEach
    @AfterEach
    void forgetThePlatform() {
        GuiSounds.reset();
    }

    @Test
    void playsOnTheInterfaceChannelAtTheReferenceVolumes() {
        GuiSounds.use(platform(true), () -> true);

        GuiSounds.play(GuiSounds.Sound.CLICK, 0L);
        GuiSounds.play(GuiSounds.Sound.TYPING, 0L);

        assertEquals("[gui.click UI 0.8, gui.typing UI 0.7]", played.toString());
    }

    @Test
    void theSliderSoundPlaysAtMostOnceEvery40Milliseconds() {
        GuiSounds.use(platform(true), () -> true);

        GuiSounds.play(GuiSounds.Sound.SLIDER, 0L);
        GuiSounds.play(GuiSounds.Sound.SLIDER, 39_000_000L);
        GuiSounds.play(GuiSounds.Sound.SLIDER, 40_000_000L);

        assertEquals(2, played.size());
    }

    @Test
    void staysSilentWhileThePreferenceIsOff() {
        GuiSounds.use(platform(true), () -> false);

        GuiSounds.play(GuiSounds.Sound.CLICK, 0L);

        assertEquals(0, played.size());
        assertEquals(0, asked);
    }

    @Test
    void aPlatformWithoutSoundsIsAskedOnceAndThenLeftAlone() {
        GuiSounds.use(platform(false), () -> true);

        GuiSounds.play(GuiSounds.Sound.CLICK, 0L);
        GuiSounds.play(GuiSounds.Sound.ON, 0L);

        assertEquals(1, asked);
        assertEquals(0, played.size());
    }

    private Platform platform(final boolean hasSounds) {
        return new Platform() {
            @Override
            public Sounds sounds() {
                asked++;
                if (!hasSounds) {
                    throw new UnsupportedOperationException("no sounds on this version yet");
                }
                return (event, channel, volume, pitch) -> played.add(event + " " + channel + " " + volume);
            }

            @Override
            public String minecraftVersion() {
                return "1.21.11";
            }

            @Override
            public Path configDir() {
                throw new AssertionError("Sounds read no config");
            }

            @Override
            public Fonts fonts() {
                return new Fonts() {
                    @Override
                    public float width(FontRole font, String text) {
                        return 0f;
                    }

                    @Override
                    public float lineHeight(FontRole font) {
                        return 0f;
                    }
                };
            }

            @Override
            public Textures textures() {
                throw new AssertionError("Sounds draw nothing");
            }

            @Override
            public Input input() {
                throw new AssertionError("Sounds read no input");
            }

            @Override
            public ScreenBridge screens() {
                throw new AssertionError("Sounds open no screens");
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
                return Keys.NONE;
            }
        };
    }
}
