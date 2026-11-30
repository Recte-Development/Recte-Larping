package cc.recte.gui.menu;

import cc.recte.Recte;
import cc.recte.gui.UiScreen;
import cc.recte.gui.menu.MenuLayout.Box;
import cc.recte.gui.render.Canvas;
import cc.recte.platform.FontRole;
import cc.recte.platform.Keys;
import cc.recte.platform.Platform;
import cc.recte.platform.Renderer;
import cc.recte.platform.ScreenBridge;
import cc.recte.platform.Texture;
import cc.recte.platform.VanillaScreen;

import java.util.ArrayList;
import java.util.List;

/**
 * The reference client's title screen: the Recte logo and wordmark over a column of text-only rows on the waving
 * menu backdrop, opened the first time in a session by the ASCII intro, which a click on the logo replays. Realms
 * and the account switcher are left out; Forge versions get a Mods row.
 */
public final class MainMenuScreen extends UiScreen {
    private static final FontRole WORDMARK = FontRole.MENU_WORDMARK;
    /** {@link FontRole#MENU_WORDMARK} is sized for the largest brand scale. */
    private static final float WORDMARK_SCALE = 1.75f;

    private final Platform platform = Recte.platform();
    private final List<MenuButton> buttons = new ArrayList<MenuButton>();
    private MenuLayout layout;
    private boolean initialized;
    private AsciiIntro intro;
    /** Keys that enter the intro, held when it started; they count once released. */
    private final List<Integer> heldAtIntro = new ArrayList<Integer>();

    private String tagline() {
        return "recte for minecraft " + platform.minecraftVersion();
    }

    private void startIntro(AsciiIntro started) {
        intro = started;
        heldAtIntro.clear();
        for (int key : new int[]{Keys.ENTER, Keys.KP_ENTER, Keys.SPACE}) {
            if (platform.input().isKeyDown(key)) {
                heldAtIntro.add(key);
            }
        }
    }

    @Override
    protected void init() {
        if (!initialized) {
            initialized = true;
            startIntro(AsciiIntro.firstOfSession(tagline()));
        }
        ScreenBridge screens = platform.screens();
        List<MenuButton> primary = new ArrayList<MenuButton>();
        primary.add(new MenuButton("Singleplayer", MenuButton.Style.PRIMARY,
                () -> screens.openVanilla(VanillaScreen.SINGLEPLAYER)));
        primary.add(new MenuButton("Multiplayer", MenuButton.Style.PRIMARY,
                () -> screens.openVanilla(VanillaScreen.MULTIPLAYER)));
        List<MenuButton> secondary = new ArrayList<MenuButton>();
        secondary.add(new MenuButton("Minecraft Settings", MenuButton.Style.SECONDARY,
                () -> screens.openVanilla(VanillaScreen.OPTIONS)));
        if (screens.supports(VanillaScreen.MOD_LIST)) {
            secondary.add(new MenuButton("Mods", MenuButton.Style.SECONDARY,
                    () -> screens.openVanilla(VanillaScreen.MOD_LIST)));
        }
        secondary.add(new MenuButton("Client", MenuButton.Style.SECONDARY, () -> screens.open(Recte.createClickGui())));
        MenuButton quit = new MenuButton("Quit Game", MenuButton.Style.QUIET, screens::quitGame);

        int wordmarkWidth = (int) Math.ceil(platform.fonts().width(WORDMARK, Recte.NAME) / WORDMARK_SCALE);
        layout = MenuLayout.calculate(width, height, wordmarkWidth, primary.size(), secondary.size());
        buttons.clear();
        for (int i = 0; i < primary.size(); i++) {
            place(primary.get(i), layout.primary(i));
        }
        for (int i = 0; i < secondary.size(); i++) {
            place(secondary.get(i), layout.secondary(i));
        }
        place(quit, layout.quit(secondary.size()));
    }

    private void place(MenuButton button, Box box) {
        button.setBounds(box.x, box.y, box.width, box.height);
        buttons.add(button);
    }

    @Override
    public void render(Renderer renderer, float mouseX, float mouseY, float partialTicks) {
        Canvas canvas = new Canvas(renderer, platform.fonts());
        if (intro != null && intro.isFinished()) {
            intro = null;
        }
        if (intro == null || intro.isExiting()) {
            MenuBackdrop.render(canvas, width, height, true);
            renderLockup(canvas);
            for (MenuButton button : buttons) {
                button.render(canvas, mouseX, mouseY);
            }
        }
        if (intro != null) {
            heldAtIntro.removeIf(key -> !platform.input().isKeyDown(key));
            intro.render(canvas, width, height);
        }
    }

    /** Enters the intro, or skips its exit when it is already leaving. */
    private void enterIntro() {
        if (!intro.enter()) {
            intro = null;
        }
    }

    /** The logo with a thin black outline (sixteen offset black copies under it), and the outlined wordmark. */
    private void renderLockup(Canvas canvas) {
        Texture logo = platform.textures().get("textures/logo.png");
        Box logoBox = layout.logo();
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8.0;
            canvas.texture(logo, logoBox.x + (float) Math.cos(angle) * 1.1f, logoBox.y + (float) Math.sin(angle) * 1.1f,
                    logoBox.width, logoBox.height, 0xFF000000);
        }
        canvas.texture(logo, logoBox.x, logoBox.y, logoBox.width, logoBox.height, 0xFFF2F2F2);

        Box title = layout.title();
        float scale = layout.brandScale() / WORDMARK_SCALE;
        canvas.pushTransform();
        canvas.translate(title.x, title.y + title.height / 2f - canvas.lineHeight(WORDMARK) * scale / 2f);
        canvas.scale(scale, scale);
        canvas.outlinedText(WORDMARK, Recte.NAME, 0f, 0f, 0xFFE6E6E6, 0xFF000000, 0.45f * 1.375f * WORDMARK_SCALE);
        canvas.popTransform();
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (intro != null) {
            if (button == 0) {
                enterIntro();
            }
            return true;
        }
        if (button == 0 && (layout.logo().contains(mouseX, mouseY) || layout.title().contains(mouseX, mouseY))) {
            AsciiIntro replay = AsciiIntro.replay(tagline());
            if (replay != null) {
                startIntro(replay);
                return true;
            }
        }
        for (MenuButton menuButton : buttons) {
            if (menuButton.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key) {
        boolean entersIntro = key == Keys.ENTER || key == Keys.KP_ENTER || key == Keys.SPACE;
        if (intro == null || !entersIntro || heldAtIntro.contains(key)) {
            return false;
        }
        enterIntro();
        return true;
    }

    @Override
    public boolean closesOnEscape() {
        return false;
    }
}
